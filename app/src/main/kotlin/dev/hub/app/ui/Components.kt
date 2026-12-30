package dev.hub.app.ui

import dev.hub.app.ui.theme.*

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.hub.app.ui.theme.LocalHubBorderWidth

/**
 * The outline a theme pack asks for, drawn with Hub's one shape and outline colors. Packs with no
 * border (the default) leave the surface exactly as it was.
 */
@Composable
fun Modifier.hubCardBorder(shape: Shape): Modifier {
    val width = LocalHubBorderWidth.current
    return if (width > hubDp(0)) border(width, MaterialTheme.colorScheme.outline, shape) else this
}

/**
 * The icon tile used on the home grid and in the store: the emoji sits on a palette-tinted
 * gradient so the screens read as part of the theme instead of a plain card list.
 */
@Composable
fun ExtensionGlyph(icon: String, size: Dp = hubDp(46), fontSize: Int = 24) {
    Box(
        modifier = Modifier
            .size(size)
            .background(
                brush = Brush.linearGradient(
                    listOf(
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.9f),
                        MaterialTheme.colorScheme.surfaceVariant,
                    ),
                ),
                shape = RoundedCornerShape(size / 3),
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(icon.ifBlank { "🧩" }, fontSize = fontSize.sp)
    }
}
