package dev.hub.extensions.calculator

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.hub.sdk.HubContext
import dev.hub.sdk.HubExtension

/** A calculator extension. It asks for no permissions and works fully offline. */
class CalculatorExtension : HubExtension {

    private lateinit var hub: HubContext

    override fun onCreate(ctx: HubContext) {
        hub = ctx
    }

    @Composable
    override fun Content() {
        CalculatorScreen(hub)
    }
}

/** Maps a key label from the on-screen pad to the engine. Kept pure so tests can press keys too. */
internal fun pressKey(state: CalculatorState, key: String): CalculatorState = when (key) {
    "C" -> CalculatorEngine.clear()
    "⌫" -> CalculatorEngine.backspace(state)
    "%" -> CalculatorEngine.percent(state)
    "÷" -> CalculatorEngine.operator(state, '/')
    "×" -> CalculatorEngine.operator(state, '*')
    "−" -> CalculatorEngine.operator(state, '-')
    "+" -> CalculatorEngine.operator(state, '+')
    "=" -> CalculatorEngine.equals(state)
    "±" -> CalculatorEngine.toggleSign(state)
    "." -> CalculatorEngine.dot(state)
    else -> if (key.length == 1 && key[0] in '0'..'9') CalculatorEngine.digit(state, key[0]) else state
}

@Composable
private fun CalculatorScreen(hub: HubContext) {
    var state by remember { mutableStateOf(CalculatorState()) }
    val colors = MaterialTheme.colorScheme
    // Spacing comes from Hub's active theme snapshot, so a theme pack's spacing scale applies.
    val theme = hub.theme
    val gap = theme.spacing.small.dp
    val pad = theme.spacing.large.dp

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .padding(pad),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.28f),
            verticalArrangement = Arrangement.Bottom,
            horizontalAlignment = Alignment.End,
        ) {
            Text(
                text = state.expression,
                color = colors.onSurfaceVariant,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = state.display,
                color = if (state.error) colors.error else colors.onBackground,
                style = MaterialTheme.typography.displayMedium,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.End,
            )
        }
        Spacer(Modifier.height(gap))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.72f),
            verticalArrangement = Arrangement.spacedBy(gap),
        ) {
            PAD_ROWS.forEach { row ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(gap),
                ) {
                    row.forEach { key ->
                        val isEquals = key == "="
                        val isOperator = key in setOf("÷", "×", "−", "+")
                        val isFunction = key in setOf("C", "⌫", "%", "±")
                        val container = when {
                            isEquals -> colors.primary
                            isOperator -> colors.primaryContainer
                            isFunction -> colors.secondaryContainer
                            else -> colors.surfaceVariant
                        }
                        val content = when {
                            isEquals -> colors.onPrimary
                            isOperator -> colors.onPrimaryContainer
                            isFunction -> colors.onSecondaryContainer
                            else -> colors.onSurfaceVariant
                        }
                        Button(
                            onClick = { state = pressKey(state, key) },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            shape = MaterialTheme.shapes.medium,
                            contentPadding = PaddingValues(4.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = container,
                                contentColor = content,
                            ),
                        ) {
                            Text(
                                text = key,
                                style = MaterialTheme.typography.titleLarge,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

private val PAD_ROWS = listOf(
    listOf("C", "⌫", "%", "÷"),
    listOf("7", "8", "9", "×"),
    listOf("4", "5", "6", "−"),
    listOf("1", "2", "3", "+"),
    listOf("±", "0", ".", "="),
)
