@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.raman.CoverPlay.ui.theme

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.raman.CoverPlay.util.rememberCoverPlayHaptic

/*
 * M3 Expressive dialog kit, ported from Kuroha's ExpressiveDialog.kt and fitted to CoverPlay's palette.
 *
 * The anatomy is Kuroha's:
 *  - one flat tonal card, radius concentric with the corner button (button radius + card padding)
 *  - pinned header: bare accent icon, left-aligned title, one round tonal corner action on the end edge
 *  - scrollable body with hairline dividers that fade in only while content overflows
 *  - pinned footer of 56dp pill buttons whose shape morphs on press (ButtonDefaults.shapes())
 *  - option lists as segmented rows: 16dp outer / 4dp inner corners, 2dp apart
 */

private val CornerButtonSize = 46.dp
private val HeaderIconSize = 32.dp
private val CornerIconSize = 22.dp
private val PillButtonHeight = 56.dp
private val DialogHorizontalMargin = 24.dp
private val DialogMaxWidth = 420.dp
private val CardPadding = 24.dp

/** Circular tonal action pinned to the card's top-end corner (close, confirm, ...). */
class DialogCornerAction(
    val icon: Painter,
    val label: String,
    val enabled: Boolean = true,
    val onClick: () -> Unit,
)

/** One footer button for [ExpressiveButtonGrid]. */
class DialogButtonSpec(
    val label: String,
    val icon: Painter? = null,
    val primary: Boolean = false,
    val destructive: Boolean = false,
    val enabled: Boolean = true,
    val onClick: () -> Unit,
)

/** Card colour: sits one step above the screen so it reads as a flat M3 surface, never as glass. */
@Composable
fun expressiveDialogContainer(): Color {
    val p = LocalAppUiSettings.current.palette
    return if (p.isDark) p.containerHigh else p.container
}

/** Option-row colour: the inverse of the card, same trick Kuroha uses (rows = page background tone). */
@Composable
fun expressiveDialogRowColor(): Color {
    val p = LocalAppUiSettings.current.palette
    return if (p.isDark) p.containerHighest else p.containerLow
}

/**
 * Flat Expressive dialog card.
 *
 * [cornerAction] is the round tonal button on the header's end edge. [footer] stays pinned below
 * the scrolling body. Pass [onOutsideTap] so a tap on the scrim beside the card dismisses it.
 */
@Composable
fun ExpressiveDialogCard(
    title: String,
    modifier: Modifier = Modifier,
    icon: Painter? = null,
    message: String? = null,
    destructive: Boolean = false,
    cornerAction: DialogCornerAction? = null,
    headerTrailing: (@Composable RowScope.() -> Unit)? = null,
    pinnedTopContent: (@Composable ColumnScope.() -> Unit)? = null,
    footer: (@Composable ColumnScope.() -> Unit)? = null,
    onOutsideTap: (() -> Unit)? = null,
    content: (@Composable ColumnScope.() -> Unit)? = null,
) {
    val ui = LocalAppUiSettings.current
    val tone = if (destructive) BrandRed else ui.accent
    val scrollState = rememberScrollState()
    val hasBody = message != null || content != null
    val topDivider by animateFloatAsState(
        targetValue = if (hasBody && scrollState.canScrollBackward) 0.65f else 0f,
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "dlgTopDivider",
    )
    val bottomDivider by animateFloatAsState(
        targetValue = if (hasBody && footer != null && scrollState.canScrollForward) 0.65f else 0f,
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "dlgBottomDivider",
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (onOutsideTap != null) Modifier.pointerInput(Unit) { detectTapGestures { onOutsideTap() } }
                else Modifier
            )
            .padding(horizontal = DialogHorizontalMargin, vertical = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            // Concentric with the round corner button: its radius plus the card padding.
            shape = RoundedCornerShape(CornerButtonSize / 2 + CardPadding),
            color = expressiveDialogContainer(),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = DialogMaxWidth)
                // Taps on the card itself stop here instead of reaching the outside handler.
                .pointerInput(Unit) { detectTapGestures { } },
        ) {
            Column(Modifier.padding(CardPadding)) {
                val titleStyle = MaterialTheme.typography.titleLarge.copy(
                    fontSize = 23.sp,
                    lineHeight = 30.sp,
                    fontWeight = FontWeight.SemiBold,
                    lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
                )
                val titleTopPadding = with(LocalDensity.current) {
                    ((CornerButtonSize - titleStyle.lineHeight.toDp()) / 2).coerceAtLeast(0.dp)
                }
                Row(Modifier.fillMaxWidth().zIndex(2f), verticalAlignment = Alignment.Top) {
                    if (icon != null) {
                        Icon(
                            painter = icon,
                            contentDescription = null,
                            tint = tone,
                            modifier = Modifier
                                .padding(top = (CornerButtonSize - HeaderIconSize) / 2)
                                .size(HeaderIconSize),
                        )
                        Spacer(Modifier.width(12.dp))
                    }
                    Text(
                        text = title,
                        style = titleStyle,
                        color = ui.palette.textPrimary,
                        modifier = Modifier.weight(1f).padding(top = titleTopPadding),
                    )
                    if (headerTrailing != null || cornerAction != null) {
                        Spacer(Modifier.width(12.dp))
                        headerTrailing?.invoke(this)
                        if (cornerAction != null) DialogCornerButton(cornerAction, destructive = destructive)
                    }
                }

                if (pinnedTopContent != null) {
                    Spacer(Modifier.height(16.dp))
                    pinnedTopContent()
                }

                if (hasBody) {
                    Spacer(Modifier.height(16.dp))
                    val dividerColor = ui.palette.outlineFaint
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            // Dividers are drawn over the viewport edge, never added as layout nodes,
                            // so reaching either end can't change the scroll container's height.
                            .drawWithContent {
                                drawContent()
                                val stroke = 1.dp.toPx()
                                if (topDivider > 0.01f) {
                                    drawLine(
                                        dividerColor.copy(alpha = topDivider),
                                        Offset(0f, stroke / 2f), Offset(size.width, stroke / 2f), stroke,
                                    )
                                }
                                if (bottomDivider > 0.01f) {
                                    val y = size.height - stroke / 2f
                                    drawLine(
                                        dividerColor.copy(alpha = bottomDivider),
                                        Offset(0f, y), Offset(size.width, y), stroke,
                                    )
                                }
                            },
                    ) {
                        Column(Modifier.fillMaxWidth().verticalScroll(scrollState)) {
                            if (message != null) {
                                Text(
                                    text = message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = ui.palette.textSecondary,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                if (content != null) Spacer(Modifier.height(16.dp))
                            }
                            content?.invoke(this)
                        }
                    }
                }

                if (footer != null) {
                    Spacer(Modifier.height(20.dp))
                    footer()
                }
            }
        }
    }
}

/** 46dp round tonal button that stays circular and springs bigger while pressed. */
@Composable
fun DialogCornerButton(
    action: DialogCornerAction,
    modifier: Modifier = Modifier,
    destructive: Boolean = false,
) {
    val ui = LocalAppUiSettings.current
    val haptic = rememberCoverPlayHaptic()
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && action.enabled) 1.3f else 1f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "dlgCornerScale",
    )
    val container = if (destructive) BrandRed.copy(alpha = 0.18f) else ui.accent.copy(alpha = 0.18f)
    val content = if (destructive) BrandRed else ui.accent
    FilledTonalIconButton(
        onClick = { haptic(); action.onClick() },
        shape = CircleShape,
        enabled = action.enabled,
        colors = IconButtonDefaults.filledTonalIconButtonColors(
            containerColor = container,
            contentColor = content,
            disabledContainerColor = ui.palette.containerHighest.copy(alpha = 0.5f),
            disabledContentColor = ui.palette.textTertiary,
        ),
        interactionSource = source,
        modifier = modifier
            .size(CornerButtonSize)
            .graphicsLayer { scaleX = scale; scaleY = scale },
    ) {
        Icon(action.icon, action.label, modifier = Modifier.size(CornerIconSize))
    }
}

/** Full-width 56dp pill with spring-morphing press shapes: filled, tonal, outlined or destructive. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ExpressivePillButton(
    text: String,
    modifier: Modifier = Modifier,
    icon: Painter? = null,
    primary: Boolean = true,
    destructive: Boolean = false,
    outlined: Boolean = false,
    enabled: Boolean = true,
    colors: ButtonColors? = null,
    onClick: () -> Unit,
) {
    val ui = LocalAppUiSettings.current
    val haptic = rememberCoverPlayHaptic()
    val label: @Composable RowScope.() -> Unit = {
        if (icon != null) {
            Icon(icon, null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
    val buttonModifier = modifier.fillMaxWidth().height(PillButtonHeight)
    val click = { haptic(); onClick() }
    when {
        outlined -> OutlinedButton(
            onClick = click, enabled = enabled, shapes = ButtonDefaults.shapes(),
            colors = colors ?: ButtonDefaults.outlinedButtonColors(contentColor = ui.accent),
            modifier = buttonModifier, content = label,
        )
        primary || destructive -> {
            val fill = if (destructive) BrandRed else ui.accent
            Button(
                onClick = click, enabled = enabled, shapes = ButtonDefaults.shapes(),
                colors = colors ?: ButtonDefaults.buttonColors(
                    containerColor = fill,
                    contentColor = fill.onFill(),
                    disabledContainerColor = ui.palette.containerHighest,
                    disabledContentColor = ui.palette.textTertiary,
                ),
                modifier = buttonModifier, content = label,
            )
        }
        else -> FilledTonalButton(
            onClick = click, enabled = enabled, shapes = ButtonDefaults.shapes(),
            colors = colors ?: ButtonDefaults.filledTonalButtonColors(
                containerColor = ui.palette.containerHighest,
                contentColor = ui.palette.textPrimary,
            ),
            modifier = buttonModifier, content = label,
        )
    }
}

/** Lays [buttons] out two per row when both labels fit on one line, otherwise full width. */
@Composable
fun ExpressiveButtonGrid(buttons: List<DialogButtonSpec>, modifier: Modifier = Modifier) {
    if (buttons.isEmpty()) return
    if (buttons.size == 1) {
        val b = buttons[0]
        ExpressivePillButton(b.label, modifier, b.icon, b.primary, b.destructive, enabled = b.enabled, onClick = b.onClick)
        return
    }
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val gap = 8.dp
        val halfWidth = (maxWidth - gap) / 2
        // Roughly 8.5dp per character at labelLarge plus the pill's side padding.
        fun fitsHalf(b: DialogButtonSpec): Boolean {
            val chars = b.label.length * 8.5f + 48f + if (b.icon != null) 28f else 0f
            return chars.dp <= halfWidth
        }
        val rows = mutableListOf<List<DialogButtonSpec>>()
        var i = 0
        while (i < buttons.size) {
            val a = buttons[i]
            val next = buttons.getOrNull(i + 1)
            if (next != null && fitsHalf(a) && fitsHalf(next)) { rows += listOf(a, next); i += 2 }
            else { rows += listOf(a); i += 1 }
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            rows.forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                    row.forEach { b ->
                        Box(Modifier.weight(1f)) {
                            ExpressivePillButton(
                                b.label, icon = b.icon, primary = b.primary, destructive = b.destructive,
                                enabled = b.enabled, onClick = b.onClick,
                            )
                        }
                    }
                }
            }
        }
    }
}

fun expressiveGroupItemShape(index: Int, count: Int): Shape {
    val outer = 16.dp
    val inner = 4.dp
    return when {
        count <= 1 -> RoundedCornerShape(outer)
        index == 0 -> RoundedCornerShape(outer, outer, inner, inner)
        index == count - 1 -> RoundedCornerShape(inner, inner, outer, outer)
        else -> RoundedCornerShape(inner)
    }
}

/**
 * Segmented option row for radio/checkbox/choice lists: 16dp outer corners, 4dp inner corners,
 * 2dp between rows. A lone row ([count] = 1) drops its container.
 */
@Composable
fun ExpressiveOptionGroupItem(
    index: Int,
    count: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    content: @Composable RowScope.() -> Unit,
) {
    val single = count <= 1
    val shape = expressiveGroupItemShape(index, count)
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.985f else 1f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "dlgOptionScale",
    )
    val ui = LocalAppUiSettings.current
    Row(
        modifier
            .fillMaxWidth()
            .padding(top = if (index > 0) 2.dp else 0.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(shape)
            .background(if (single) Color.Transparent else expressiveDialogRowColor())
            .background(if (selected && !single) ui.accent.copy(alpha = 0.10f) else Color.Transparent)
            .selectable(selected = selected, interactionSource = source, indication = null, role = Role.RadioButton, onClick = onClick)
            .heightIn(min = 52.dp)
            .padding(horizontal = if (single) 0.dp else 14.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}
