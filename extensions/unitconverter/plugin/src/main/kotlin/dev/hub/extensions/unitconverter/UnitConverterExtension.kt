package dev.hub.extensions.unitconverter

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.hub.sdk.HubContext
import dev.hub.sdk.HubExtension

/** A unit converter extension. It asks for no permissions and works fully offline. */
class UnitConverterExtension : HubExtension {

    private lateinit var hub: HubContext

    override fun onCreate(ctx: HubContext) {
        hub = ctx
    }

    @Composable
    override fun Content() {
        UnitConverterScreen(hub)
    }
}

@Composable
private fun UnitConverterScreen(hub: HubContext) {
    val colors = MaterialTheme.colorScheme
    // Spacing comes from Hub's active theme snapshot, so a theme pack's spacing scale applies.
    val theme = hub.theme
    val gap = theme.spacing.medium.dp
    val pad = theme.spacing.large.dp

    var category by remember { mutableStateOf(UnitCategory.LENGTH) }
    var fromId by remember { mutableStateOf(UnitCategory.LENGTH.units[0].id) }
    var toId by remember { mutableStateOf(UnitCategory.LENGTH.units[2].id) }
    var input by remember { mutableStateOf("1") }

    val from = category.unit(fromId)
    val to = category.unit(toId)
    val value = UnitConverterEngine.parseInput(input)
    val result = value?.let { UnitConverterEngine.format(UnitConverterEngine.convert(it, from, to)) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .verticalScroll(rememberScrollState())
            .padding(pad),
        verticalArrangement = Arrangement.spacedBy(gap),
    ) {
        Text(
            text = "Unit Converter",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold,
            color = colors.onBackground,
        )

        // Category chips scroll sideways so all four fit on any screen width.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(gap / 2),
        ) {
            UnitCategory.entries.forEach { option ->
                FilterChip(
                    selected = option == category,
                    onClick = {
                        category = option
                        fromId = option.units[0].id
                        toId = option.units.getOrElse(2) { option.units[0] }.id
                    },
                    shape = MaterialTheme.shapes.small,
                    label = { Text(option.label, maxLines = 1) },
                )
            }
        }

        OutlinedTextField(
            value = input,
            onValueChange = { raw ->
                input = raw.filter { it.isDigit() || it == '.' || it == ',' || it == '-' }.take(16)
            },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Value") },
            singleLine = true,
            shape = MaterialTheme.shapes.medium,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        )

        Text(
            text = "From (${from.label})",
            style = MaterialTheme.typography.titleSmall,
            color = colors.onSurfaceVariant,
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(gap / 2),
        ) {
            category.units.forEach { unit ->
                FilterChip(
                    selected = unit.id == fromId,
                    onClick = { fromId = unit.id },
                    shape = MaterialTheme.shapes.small,
                    label = { Text(unit.symbol, maxLines = 1) },
                )
            }
        }

        OutlinedButton(
            onClick = { val swap = fromId; fromId = toId; toId = swap },
            shape = MaterialTheme.shapes.medium,
        ) {
            Text("Swap units")
        }

        Text(
            text = "To (${to.label})",
            style = MaterialTheme.typography.titleSmall,
            color = colors.onSurfaceVariant,
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(gap / 2),
        ) {
            category.units.forEach { unit ->
                FilterChip(
                    selected = unit.id == toId,
                    onClick = { toId = unit.id },
                    shape = MaterialTheme.shapes.small,
                    label = { Text(unit.symbol, maxLines = 1) },
                )
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(
                containerColor = colors.surfaceVariant,
                contentColor = colors.onSurfaceVariant,
            ),
        ) {
            Column(
                modifier = Modifier.padding(gap),
                verticalArrangement = Arrangement.spacedBy(gap / 2),
            ) {
                Text(
                    text = "${from.symbol} → ${to.symbol}",
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.onSurfaceVariant,
                )
                Text(
                    text = if (result == null) "Enter a number" else "$result ${to.symbol}",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (result == null) colors.onSurfaceVariant else colors.onBackground,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
