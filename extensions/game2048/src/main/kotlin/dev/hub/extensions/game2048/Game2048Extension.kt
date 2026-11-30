package dev.hub.extensions.game2048

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.hub.sdk.HubContext
import dev.hub.sdk.HubExtension
import java.io.File
import kotlin.math.abs
import kotlin.random.Random
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** A complete 2048 game in a plugin: swipe to merge, score, best score, restart. */
class Game2048Extension : HubExtension {

    private lateinit var hub: HubContext

    override fun onCreate(ctx: HubContext) {
        hub = ctx
    }

    @Composable
    override fun Content() {
        GameScreen(hub)
    }
}

private enum class Direction { UP, DOWN, LEFT, RIGHT }

private const val SIZE = 4

private class Game2048 {
    var tiles by mutableStateOf(IntArray(SIZE * SIZE))
        private set
    var score by mutableIntStateOf(0)
        private set
    var over by mutableStateOf(false)
        private set
    var won by mutableStateOf(false)
        private set

    fun reset() {
        tiles = IntArray(SIZE * SIZE)
        score = 0
        over = false
        won = false
        spawn()
        spawn()
    }

    fun move(direction: Direction) {
        if (over) return
        val before = tiles
        val next = IntArray(before.size)
        var gained = 0

        for (line in 0 until SIZE) {
            val values = when (direction) {
                Direction.LEFT, Direction.RIGHT -> {
                    val row = IntArray(SIZE) { col -> before[line * SIZE + col] }
                    if (direction == Direction.RIGHT) row.reversedArray() else row
                }
                Direction.UP, Direction.DOWN -> {
                    val column = IntArray(SIZE) { row -> before[row * SIZE + line] }
                    if (direction == Direction.DOWN) column.reversedArray() else column
                }
            }

            // Compact first: equal tiles separated by gaps ([2,0,2,0]) must still merge, and
            // each tile may take part in at most one merge per move.
            val compacted = values.filter { it != 0 }
            val merged = IntArray(SIZE)
            var write = 0
            var index = 0
            while (index < compacted.size) {
                val current = compacted[index]
                if (index + 1 < compacted.size && compacted[index + 1] == current) {
                    val combined = current * 2
                    merged[write] = combined
                    gained += combined
                    if (combined >= 2048) won = true
                    index += 2
                } else {
                    merged[write] = current
                    index++
                }
                write++
            }

            val oriented = when (direction) {
                Direction.LEFT, Direction.RIGHT ->
                    if (direction == Direction.RIGHT) merged.reversedArray() else merged
                Direction.UP, Direction.DOWN ->
                    if (direction == Direction.DOWN) merged.reversedArray() else merged
            }

            for (offset in 0 until SIZE) {
                when (direction) {
                    Direction.LEFT, Direction.RIGHT -> next[line * SIZE + offset] = oriented[offset]
                    Direction.UP, Direction.DOWN -> next[offset * SIZE + line] = oriented[offset]
                }
            }
        }

        if (next.contentEquals(before)) return

        tiles = next
        score += gained
        spawn()
        over = !movesAvailable(tiles)
    }

    private fun spawn() {
        val empty = tiles.indices.filter { tiles[it] == 0 }
        if (empty.isEmpty()) return
        val position = empty[Random.nextInt(empty.size)]
        val updated = tiles.copyOf()
        updated[position] = if (Random.nextInt(10) == 0) 4 else 2
        tiles = updated
    }

    private fun movesAvailable(board: IntArray): Boolean {
        if (board.any { it == 0 }) return true
        for (row in 0 until SIZE) {
            for (col in 0 until SIZE) {
                val value = board[row * SIZE + col]
                if (col + 1 < SIZE && board[row * SIZE + col + 1] == value) return true
                if (row + 1 < SIZE && board[(row + 1) * SIZE + col] == value) return true
            }
        }
        return false
    }
}

@Composable
private fun GameScreen(hub: HubContext) {
    val game = remember { Game2048().apply { reset() } }
    val bestFile = remember { File(hub.filesDir, "best.txt") }
    var best by remember { mutableIntStateOf(0) }

    // Reading and writing the best score happens on a background thread; doing it inline would
    // touch the disk on every frame where the score changes and can jank the swipe animation.
    LaunchedEffect(bestFile) {
        val saved = withContext(Dispatchers.IO) { readBest(bestFile) }
        if (saved > best) best = saved
    }

    LaunchedEffect(game.score) {
        if (game.score > best) {
            best = game.score
            withContext(Dispatchers.IO) { runCatching { bestFile.writeText(game.score.toString()) } }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "2048",
                fontSize = 40.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ScoreChip("SCORE", game.score)
                ScoreChip("BEST", best)
            }
        }

        Spacer(Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = when {
                    game.won -> "You reached 2048. Keep going?"
                    game.over -> "No moves left."
                    else -> "Swipe to merge equal tiles."
                },
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 13.sp,
            )
            TextButton(onClick = { game.reset() }) { Text("New game") }
        }

        Spacer(Modifier.height(12.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(16.dp))
                .padding(10.dp)
                .pointerInput(Unit) {
                    var drag = Offset.Zero
                    detectDragGestures(
                        onDragStart = { drag = Offset.Zero },
                        onDragEnd = {
                            val threshold = 40f
                            if (abs(drag.x) > abs(drag.y)) {
                                if (drag.x > threshold) game.move(Direction.RIGHT)
                                else if (drag.x < -threshold) game.move(Direction.LEFT)
                            } else {
                                if (drag.y > threshold) game.move(Direction.DOWN)
                                else if (drag.y < -threshold) game.move(Direction.UP)
                            }
                            drag = Offset.Zero
                        },
                        onDrag = { change, amount ->
                            change.consume()
                            drag += amount
                        },
                    )
                },
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for (row in 0 until SIZE) {
                    Row(
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        for (col in 0 until SIZE) {
                            Tile(
                                value = game.tiles[row * SIZE + col],
                                modifier = Modifier.weight(1f).fillMaxSize(),
                            )
                        }
                    }
                }
            }

            if (game.over) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background.copy(alpha = 0.86f),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text("Game over", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
                        Text("Score ${game.score}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(16.dp))
                        Button(onClick = { game.reset() }) { Text("Play again") }
                    }
                }
            }
        }

        Spacer(Modifier.height(20.dp))

        Text(
            text = "Your best score is saved inside this extension's private storage.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 12.sp,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun ScoreChip(label: String, value: Int) {
    Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(10.dp)) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(label, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.SemiBold)
            Text("$value", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

@Composable
private fun Tile(value: Int, modifier: Modifier = Modifier) {
    val color = tileColor(value)
    val textColor = if (value <= 4) Color(0xFF2B2B2B) else Color(0xFFF7F7F7)
    Box(
        modifier = modifier.background(color, RoundedCornerShape(10.dp)),
        contentAlignment = Alignment.Center,
    ) {
        if (value > 0) {
            Text(
                text = "$value",
                color = textColor,
                fontSize = when {
                    value < 100 -> 26.sp
                    value < 1000 -> 22.sp
                    else -> 18.sp
                },
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

private fun tileColor(value: Int): Color = when (value) {
    0 -> Color(0xFF1B242B)
    2 -> Color(0xFFEEE4DA)
    4 -> Color(0xFFEDE0C8)
    8 -> Color(0xFFF2B179)
    16 -> Color(0xFFF59563)
    32 -> Color(0xFFF67C5F)
    64 -> Color(0xFFF65E3B)
    128 -> Color(0xFFEDCF72)
    256 -> Color(0xFFEDCC61)
    512 -> Color(0xFFEDC850)
    1024 -> Color(0xFFEDC53F)
    2048 -> Color(0xFFEDC22E)
    else -> Color(0xFF3C3A32)
}

private fun readBest(file: File): Int = runCatching {
    if (file.isFile) file.readText().trim().toIntOrNull() ?: 0 else 0
}.getOrDefault(0)
