package dev.hub.extensions.notes

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.hub.sdk.HubContext
import dev.hub.sdk.HubExtension
import java.io.File

/** A simple offline notes extension. It asks for no permissions. */
class NotesExtension : HubExtension {

    private lateinit var hub: HubContext
    private lateinit var storage: NotesStorage

    override fun onCreate(ctx: HubContext) {
        hub = ctx
        // Hub's private folder for this extension: no storage permission is needed.
        storage = NotesStorage(File(ctx.filesDir, "notes.txt"))
    }

    @Composable
    override fun Content() {
        NotesScreen(hub, storage)
    }
}

@Composable
private fun NotesScreen(hub: HubContext, storage: NotesStorage) {
    val colors = MaterialTheme.colorScheme
    // Spacing comes from Hub's active theme snapshot, so a theme pack's spacing scale applies.
    val theme = hub.theme
    val gap = theme.spacing.medium.dp
    val pad = theme.spacing.large.dp
    val smallGap = theme.spacing.small.dp

    var notes by remember { mutableStateOf(storage.load()) }
    var editing by remember { mutableStateOf(false) }
    var editingId by remember { mutableStateOf<Long?>(null) }
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }

    fun openNew() {
        editingId = null
        title = ""
        body = ""
        editing = true
    }

    fun open(note: Note) {
        editingId = note.id
        title = note.title
        body = note.body
        editing = true
    }

    fun close() {
        editing = false
        editingId = null
    }

    fun persist(next: List<Note>) {
        notes = next
        storage.save(next)
    }

    fun save() {
        val now = System.currentTimeMillis()
        val id = editingId
        if (title.isBlank() && body.isBlank()) {
            // Saving an empty note removes an existing one and does not create a new empty one.
            if (id != null) persist(NotesEditor.delete(notes, id))
            close()
            return
        }
        if (id == null) {
            persist(NotesEditor.create(notes, title, body, now).notes)
        } else {
            val result = NotesEditor.update(notes, id, title, body, now)
            persist(result?.notes ?: notes)
        }
        close()
    }

    if (editing) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.background)
                .padding(pad),
            verticalArrangement = Arrangement.spacedBy(gap),
        ) {
            OutlinedTextField(
                value = title,
                onValueChange = { title = it.take(NotesCodec.MAX_TITLE) },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Title") },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
            )
            OutlinedTextField(
                value = body,
                onValueChange = { body = it.take(NotesCodec.MAX_BODY) },
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                label = { Text("Note") },
                shape = MaterialTheme.shapes.medium,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(smallGap),
            ) {
                if (editingId != null) {
                    OutlinedButton(
                        onClick = {
                            val id = editingId
                            if (id != null) persist(NotesEditor.delete(notes, id))
                            close()
                        },
                        shape = MaterialTheme.shapes.medium,
                    ) {
                        Text("Delete")
                    }
                }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = { close() }) {
                    Text("Cancel")
                }
                Button(onClick = { save() }, shape = MaterialTheme.shapes.medium) {
                    Text("Save")
                }
            }
        }
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .padding(horizontal = pad, vertical = pad),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Notes",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
                color = colors.onBackground,
                modifier = Modifier.weight(1f),
            )
            Button(onClick = { openNew() }, shape = MaterialTheme.shapes.medium) {
                Text("New note")
            }
        }
        if (notes.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "No notes yet.\nTap New note to write one.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.onSurfaceVariant,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(top = gap, bottom = gap),
                verticalArrangement = Arrangement.spacedBy(gap),
            ) {
                items(notes, key = { it.id }) { note ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { open(note) },
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(
                            containerColor = colors.surfaceVariant,
                            contentColor = colors.onSurfaceVariant,
                        ),
                    ) {
                        Column(
                            modifier = Modifier.padding(gap),
                            verticalArrangement = Arrangement.spacedBy(smallGap),
                        ) {
                            Text(
                                text = note.displayTitle,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val preview = note.preview
                            if (preview.isNotBlank()) {
                                Text(
                                    text = preview,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
