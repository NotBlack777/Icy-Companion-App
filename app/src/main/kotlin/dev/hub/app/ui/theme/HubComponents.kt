package dev.hub.app.ui.theme

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Hub's shared themed components. Every screen uses these instead of plain Material components so
 * a built-in palette or a format v1/v2 theme pack controls every element through one token set:
 * top bar, bottom bar, cards, buttons, FAB, chips, switches, checkboxes, sliders, text fields,
 * dialogs, bottom sheets, menus, snackbars, progress, lists, dividers, icons and badges.
 */

/** Shrinks a button slightly while pressed. Follows the theme's motion tokens. */
@Composable
fun Modifier.hubPressEffect(interactionSource: MutableInteractionSource, enabled: Boolean = true): Modifier {
    val tokens = hubTokens()
    val pressed by interactionSource.collectIsPressedAsState()
    val target = if (pressed && enabled && tokens.motion.enabled) tokens.motion.pressScale else 1f
    val scale by animateFloatAsState(
        targetValue = target,
        animationSpec = tween(durationMillis = tokens.motion.pressMs),
        label = "hub-press-scale",
    )
    return this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HubTopBar(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val t = hubTokens()
    TopAppBar(
        title = {
            Text(
                text = title,
                style = TextStyle(
                    fontFamily = t.typography.fontFamily,
                    fontSize = t.sizes.topBarTitleSize,
                    fontWeight = FontWeight.SemiBold,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.semantics { heading() },
            )
        },
        modifier = modifier.heightIn(min = t.sizes.topBarHeight),
        navigationIcon = {
            if (onBack != null) {
                IconButton(onClick = onBack) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = t.colors.onTopBar,
                    )
                }
            }
        },
        actions = actions,
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = t.colors.topBar,
            titleContentColor = t.colors.onTopBar,
            navigationIconContentColor = t.colors.onTopBar,
            actionIconContentColor = t.colors.onTopBar,
        ),
    )
}

@Composable
fun HubBottomBar(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    val t = hubTokens()
    androidx.compose.material3.NavigationBar(
        modifier = modifier.heightIn(min = t.sizes.bottomBarHeight),
        containerColor = t.colors.bottomBar,
        contentColor = t.colors.onBottomBar,
        tonalElevation = 0.dp,
        content = content,
    )
}

@Composable
fun RowScope.HubBottomItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    badge: Boolean = false,
) {
    val t = hubTokens()
    NavigationBarItem(
        selected = selected,
        onClick = onClick,
        icon = {
            androidx.compose.material3.BadgedBox(
                badge = {
                    if (badge) {
                        androidx.compose.material3.Badge(
                            containerColor = t.colors.badge,
                            contentColor = t.colors.onBadge,
                        )
                    }
                },
            ) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(t.sizes.bottomBarIconSize))
            }
        },
        label = { Text(label, fontSize = t.sizes.bottomBarLabelSize) },
        colors = NavigationBarItemDefaults.colors(
            selectedIconColor = t.colors.bottomBarSelected,
            selectedTextColor = t.colors.bottomBarSelected,
            indicatorColor = t.colors.chip,
            unselectedIconColor = t.colors.onBottomBar.copy(alpha = t.opacity.disabled + 0.22f),
            unselectedTextColor = t.colors.onBottomBar.copy(alpha = t.opacity.disabled + 0.22f),
        ),
    )
}

/**
 * A themed card. The shape, colors, border and elevation always come from tokens; the optional
 * [shape], [colors] and [border] parameters exist only so older call sites compile and are
 * ignored on purpose, so no screen can pin its own card look.
 */
@Suppress("UNUSED_PARAMETER")
@Composable
fun HubCard(
    modifier: Modifier = Modifier,
    shape: androidx.compose.ui.graphics.Shape? = null,
    colors: androidx.compose.material3.CardColors? = null,
    border: BorderStroke? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val t = hubTokens()
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(t.radii.card),
        colors = CardDefaults.cardColors(
            containerColor = t.colors.card,
            contentColor = t.colors.onCard,
        ),
        border = if (t.borders.width > 0.dp) BorderStroke(t.borders.width, t.borders.color) else null,
        elevation = CardDefaults.cardElevation(defaultElevation = t.elevation.card),
        content = { Column(content = content) },
    )
}

@Composable
private fun buttonTextStyle(): TextStyle {
    val t = hubTokens()
    return TextStyle(
        fontFamily = t.typography.fontFamily,
        fontSize = t.sizes.buttonTextSize,
        fontWeight = FontWeight.Medium,
    )
}

@Suppress("UNUSED_PARAMETER")
@Composable
fun HubButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: androidx.compose.ui.graphics.Shape? = null,
    content: @Composable RowScope.() -> Unit,
) {
    val t = hubTokens()
    val interaction = remember { MutableInteractionSource() }
    Button(
        onClick = onClick,
        modifier = modifier
            .heightIn(min = t.sizes.buttonHeight)
            .hubPressEffect(interaction, enabled),
        enabled = enabled,
        shape = RoundedCornerShape(t.radii.button),
        colors = ButtonDefaults.buttonColors(
            containerColor = t.colors.button,
            contentColor = t.colors.onButton,
            disabledContainerColor = t.colors.button.copy(alpha = t.opacity.disabled),
            disabledContentColor = t.colors.onButton.copy(alpha = t.opacity.disabled),
        ),
        contentPadding = PaddingValues(horizontal = t.sizes.buttonPaddingH, vertical = t.sizes.buttonPaddingV),
        interactionSource = interaction,
        content = content,
    )
}

@Composable
fun HubOutlinedButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) {
    val t = hubTokens()
    val interaction = remember { MutableInteractionSource() }
    OutlinedButton(
        onClick = onClick,
        modifier = modifier
            .heightIn(min = t.sizes.buttonHeight)
            .hubPressEffect(interaction, enabled),
        enabled = enabled,
        shape = RoundedCornerShape(t.radii.button),
        border = BorderStroke(
            width = maxOf(t.borders.width, 1.dp),
            color = if (enabled) t.colors.button else t.colors.button.copy(alpha = t.opacity.disabled),
        ),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = t.colors.button),
        contentPadding = PaddingValues(horizontal = t.sizes.buttonPaddingH, vertical = t.sizes.buttonPaddingV),
        content = content,
    )
}

@Composable
fun HubTextButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentPadding: PaddingValues? = null,
    content: @Composable RowScope.() -> Unit,
) {
    val t = hubTokens()
    TextButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        contentPadding = contentPadding ?: PaddingValues(
            horizontal = t.sizes.buttonPaddingH,
            vertical = t.sizes.buttonPaddingV,
        ),
        colors = ButtonDefaults.textButtonColors(
            contentColor = t.colors.button,
            disabledContentColor = t.colors.button.copy(alpha = t.opacity.disabled),
        ),
        content = content,
    )
}

@Composable
fun HubIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    IconButton(onClick = onClick, modifier = modifier, enabled = enabled, content = content)
}

@Composable
fun HubExtendedFab(
    onClick: () -> Unit,
    icon: ImageVector,
    text: String,
    modifier: Modifier = Modifier,
) {
    val t = hubTokens()
    ExtendedFloatingActionButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = t.sizes.fabHeight),
        icon = { Icon(icon, contentDescription = null, modifier = Modifier.size(t.sizes.fabIconSize)) },
        text = {
            Text(
                text = text,
                style = TextStyle(
                    fontFamily = t.typography.fontFamily,
                    fontSize = t.sizes.fabTextSize,
                    fontWeight = FontWeight.Medium,
                ),
            )
        },
        shape = RoundedCornerShape(t.radii.fab),
        containerColor = t.colors.fab,
        contentColor = t.colors.onFab,
        elevation = FloatingActionButtonDefaults.elevation(
            defaultElevation = t.elevation.fab,
            pressedElevation = t.elevation.fab,
            focusedElevation = t.elevation.fab,
            hoveredElevation = t.elevation.fab,
        ),
    )
}

@Composable
fun HubFilterChip(
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    label: @Composable () -> Unit,
    leadingIcon: @Composable (() -> Unit)? = null,
) {
    val t = hubTokens()
    FilterChip(
        selected = selected,
        onClick = onClick,
        modifier = modifier.heightIn(min = t.sizes.chipHeight),
        enabled = enabled,
        shape = RoundedCornerShape(t.radii.chip),
        label = label,
        leadingIcon = leadingIcon,
        colors = FilterChipDefaults.filterChipColors(
            containerColor = t.colors.chip,
            labelColor = t.colors.onChip,
            selectedContainerColor = t.colors.selectedChip,
            selectedLabelColor = t.colors.onSelectedChip,
            disabledContainerColor = t.colors.chip.copy(alpha = t.opacity.disabled),
            disabledLabelColor = t.colors.onChip.copy(alpha = t.opacity.disabled),
        ),
    )
}

@Composable
fun HubAssistChip(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    label: @Composable () -> Unit,
    leadingIcon: @Composable (() -> Unit)? = null,
) {
    val t = hubTokens()
    AssistChip(
        onClick = onClick,
        modifier = modifier,
        label = label,
        leadingIcon = leadingIcon,
        shape = RoundedCornerShape(t.radii.chip),
        colors = AssistChipDefaults.assistChipColors(
            containerColor = t.colors.chip,
            labelColor = t.colors.onChip,
            leadingIconContentColor = t.colors.onChip,
        ),
    )
}

@Composable
fun HubSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val t = hubTokens()
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier = modifier,
        enabled = enabled,
        colors = SwitchDefaults.colors(
            checkedThumbColor = t.colors.onCheckbox,
            checkedTrackColor = t.colors.switchOn,
            checkedBorderColor = t.colors.switchOn,
            uncheckedThumbColor = t.colors.switchThumb,
            uncheckedTrackColor = t.colors.switchOff,
            uncheckedBorderColor = t.colors.textFieldBorder,
            disabledCheckedTrackColor = t.colors.switchOn.copy(alpha = t.opacity.disabled),
            disabledUncheckedTrackColor = t.colors.switchOff.copy(alpha = t.opacity.disabled),
        ),
    )
}

@Composable
fun HubCheckbox(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val t = hubTokens()
    Checkbox(
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier = modifier,
        enabled = enabled,
        colors = CheckboxDefaults.colors(
            checkedColor = t.colors.checkbox,
            uncheckedColor = t.colors.textFieldBorder,
            checkmarkColor = t.colors.onCheckbox,
            disabledCheckedColor = t.colors.checkbox.copy(alpha = t.opacity.disabled),
            disabledUncheckedColor = t.colors.textFieldBorder.copy(alpha = t.opacity.disabled),
        ),
    )
}

@Composable
fun HubSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    onValueChangeFinished: (() -> Unit)? = null,
) {
    val t = hubTokens()
    Slider(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        enabled = enabled,
        valueRange = valueRange,
        steps = steps,
        onValueChangeFinished = onValueChangeFinished,
        colors = SliderDefaults.colors(
            thumbColor = t.colors.sliderThumb,
            activeTrackColor = t.colors.sliderActive,
            inactiveTrackColor = t.colors.sliderInactive,
            disabledThumbColor = t.colors.sliderThumb.copy(alpha = t.opacity.disabled),
            disabledActiveTrackColor = t.colors.sliderActive.copy(alpha = t.opacity.disabled / 2),
            disabledInactiveTrackColor = t.colors.sliderInactive.copy(alpha = t.opacity.disabled / 2),
        ),
    )
}

@Suppress("UNUSED_PARAMETER")
@Composable
fun HubTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: @Composable (() -> Unit)? = null,
    placeholder: @Composable (() -> Unit)? = null,
    leadingIcon: @Composable (() -> Unit)? = null,
    trailingIcon: @Composable (() -> Unit)? = null,
    singleLine: Boolean = true,
    enabled: Boolean = true,
    shape: androidx.compose.ui.graphics.Shape? = null,
    visualTransformation: androidx.compose.ui.text.input.VisualTransformation = androidx.compose.ui.text.input.VisualTransformation.None,
) {
    val t = hubTokens()
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.heightIn(min = t.sizes.fieldMinHeight),
        enabled = enabled,
        label = label,
        placeholder = placeholder,
        leadingIcon = leadingIcon,
        trailingIcon = trailingIcon,
        singleLine = singleLine,
        visualTransformation = visualTransformation,
        shape = RoundedCornerShape(t.radii.field),
        textStyle = TextStyle(
            fontFamily = t.typography.fontFamily,
            fontSize = t.sizes.fieldTextSize,
            color = t.colors.onTextField,
        ),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = t.colors.onTextField,
            unfocusedTextColor = t.colors.onTextField,
            disabledTextColor = t.colors.onTextField.copy(alpha = t.opacity.disabled),
            focusedContainerColor = t.colors.textField,
            unfocusedContainerColor = t.colors.textField,
            disabledContainerColor = t.colors.textField,
            focusedBorderColor = t.colors.textFieldFocusedBorder,
            unfocusedBorderColor = t.colors.textFieldBorder,
            disabledBorderColor = t.colors.textFieldBorder.copy(alpha = t.opacity.disabled),
            cursorColor = t.colors.accent,
            focusedPlaceholderColor = t.colors.textFieldPlaceholder,
            unfocusedPlaceholderColor = t.colors.textFieldPlaceholder,
            focusedLabelColor = t.colors.textFieldFocusedBorder,
            unfocusedLabelColor = t.colors.textFieldPlaceholder,
            focusedLeadingIconColor = t.colors.icon,
            unfocusedLeadingIconColor = t.colors.icon,
            focusedTrailingIconColor = t.colors.icon,
            unfocusedTrailingIconColor = t.colors.icon,
        ),
    )
}

@Composable
fun HubDialog(
    onDismissRequest: () -> Unit,
    title: @Composable () -> Unit,
    text: @Composable () -> Unit,
    confirmButton: @Composable () -> Unit,
    dismissButton: (@Composable () -> Unit)? = null,
) {
    val t = hubTokens()
    AlertDialog(
        onDismissRequest = onDismissRequest,
        title = {
            CompositionLocalProvider(LocalContentColor provides t.colors.onDialog) {
                ProvideHubTextSize(t.sizes.dialogTitleSize, FontWeight.SemiBold) { title() }
            }
        },
        text = {
            CompositionLocalProvider(LocalContentColor provides t.colors.onDialog) {
                ProvideHubTextSize(t.sizes.dialogBodySize) { text() }
            }
        },
        confirmButton = confirmButton,
        dismissButton = dismissButton,
        shape = RoundedCornerShape(t.radii.dialog),
        containerColor = t.colors.dialog,
        titleContentColor = t.colors.onDialog,
        textContentColor = t.colors.onDialog,
        tonalElevation = t.elevation.dialog,
    )
}

@Suppress("UNUSED_PARAMETER")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HubBottomSheet(
    onDismissRequest: () -> Unit,
    containerColor: Color? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val t = hubTokens()
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        containerColor = t.colors.bottomSheet,
        contentColor = t.colors.onBottomSheet,
        shape = RoundedCornerShape(topStart = t.radii.sheet, topEnd = t.radii.sheet),
        tonalElevation = t.elevation.sheet,
        dragHandle = {
            Box(Modifier.padding(vertical = t.spacing.small)) {
                Box(
                    Modifier
                        .width(t.sizes.sheetHandleWidth)
                        .height(t.sizes.sheetHandleHeight)
                        .background(t.colors.sheetHandle, RoundedCornerShape(50)),
                )
            }
        },
        content = content,
    )
}

@Composable
fun HubSnackbarHost(hostState: SnackbarHostState, modifier: Modifier = Modifier) {
    val t = hubTokens()
    SnackbarHost(hostState = hostState, modifier = modifier) { data ->
        Snackbar(
            snackbarData = data,
            containerColor = t.colors.snackbar,
            contentColor = t.colors.onSnackbar,
            shape = RoundedCornerShape(t.radii.button),
        )
    }
}

@Composable
fun HubLinearProgress(progress: (() -> Float)?, modifier: Modifier = Modifier) {
    val t = hubTokens()
    if (progress == null) {
        LinearProgressIndicator(
            modifier = modifier.height(t.sizes.progressHeight),
            color = t.colors.progress,
            trackColor = t.colors.progressTrack,
        )
    } else {
        LinearProgressIndicator(
            progress = progress,
            modifier = modifier.height(t.sizes.progressHeight),
            color = t.colors.progress,
            trackColor = t.colors.progressTrack,
        )
    }
}

@Suppress("UNUSED_PARAMETER")
@Composable
fun HubCircularProgress(
    modifier: Modifier = Modifier,
    color: Color? = null,
    strokeWidth: Dp = 2.dp,
    trackColor: Color? = null,
) {
    val t = hubTokens()
    CircularProgressIndicator(
        modifier = modifier,
        color = t.colors.progress,
        trackColor = t.colors.progressTrack,
        strokeWidth = strokeWidth,
    )
}

@Suppress("UNUSED_PARAMETER")
@Composable
fun HubDivider(modifier: Modifier = Modifier, color: Color? = null) {
    val t = hubTokens()
    HorizontalDivider(
        modifier = modifier,
        thickness = if (t.sizes.dividerWidth > 0.dp) t.sizes.dividerWidth else 1.dp,
        color = t.colors.divider,
    )
}

@Composable
fun HubIcon(
    imageVector: ImageVector,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = hubTokens().colors.icon,
) {
    Icon(imageVector, contentDescription, modifier, tint)
}

@Composable
fun HubBadge(
    text: String,
    modifier: Modifier = Modifier,
    background: Color = hubTokens().colors.badge,
    content: Color = hubTokens().colors.onBadge,
) {
    val t = hubTokens()
    Surface(color = background, contentColor = content, shape = RoundedCornerShape(t.radii.badge), modifier = modifier) {
        Text(
            text = text,
            fontSize = t.sizes.badgeTextSize,
            fontWeight = FontWeight.Bold,
            color = content,
            modifier = Modifier.padding(horizontal = t.sizes.badgePaddingH, vertical = t.sizes.badgePaddingV),
        )
    }
}

/** Applies the dialog body/title size inside [HubDialog] without touching each Text call. */
@Composable
private fun ProvideHubTextSize(
    size: androidx.compose.ui.unit.TextUnit,
    weight: FontWeight? = null,
    content: @Composable () -> Unit,
) {
    val current = LocalTextStyle.current
    CompositionLocalProvider(
        LocalTextStyle provides current.copy(
            fontSize = size,
            fontWeight = weight ?: current.fontWeight,
        ),
    ) { content() }
}

// Keeps the compiler aware that these tokens are part of the public component contract.
@Composable
fun hubDisabledAlpha(): Float = hubTokens().opacity.disabled

@Composable
fun HubContainer(alpha: Float = 1f, content: @Composable () -> Unit) {
    Box(Modifier.alpha(alpha)) { content() }
}
