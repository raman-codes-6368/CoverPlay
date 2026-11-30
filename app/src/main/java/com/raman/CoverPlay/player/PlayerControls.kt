package com.raman.CoverPlay.player

import android.content.res.Configuration
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.raman.CoverPlay.ui.theme.CoverPlayMotion
import com.raman.CoverPlay.ui.theme.CoverPlayTokens
import com.raman.CoverPlay.ui.theme.LocalAppUiSettings
import com.raman.CoverPlay.ui.theme.onFill
import com.raman.CoverPlay.ui.theme.rememberCoverPlayMorphingShape

/**
 * Quick-control tile for the Player controls sheet.
 *
 * Material 3 Expressive behaviour: the tile itself is the toggle. Switching it on tints it with the accent
 * and morphs it to a rounder shape; pressing it squishes it with a spring. The state is always spelled out in
 * text ("On"/"Off", "1.5x", ...), so it never relies on colour alone. [compact] is the dense landscape variant.
 */
@Composable
fun CoverPlayControlTile(
    icon: Painter,
    label: String,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    value: String = "",
    compact: Boolean = false,
    onClick: () -> Unit
) {
    val ui = LocalAppUiSettings.current
    val accent = ui.accent
    val haptic = LocalHapticFeedback.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.93f else 1f, CoverPlayMotion.spatialFast(), label = "tileScale")

    // Rest = quiet tonal container. Active = solid accent with on-accent ink, so state reads at a glance.
    val restFill = CoverPlayTokens.Palette.elevated
    val activeInk = accent.onFill()
    val fill by animateColorAsState(if (active) accent else restFill, CoverPlayMotion.effects(200), label = "tileFill")
    val ink by animateColorAsState(if (active) activeInk else CoverPlayTokens.Palette.textPrimary, CoverPlayMotion.effects(200), label = "tileInk")
    val shape = rememberCoverPlayMorphingShape(active = active || pressed, restPercent = 30f, activePercent = 42f)
    // Only values that carry information ("1.5x", "All", "10 min") are shown; plain On/Off is just the fill.
    val detail = value.takeIf { it.isNotBlank() && it != "On" && it != "Off" }

    Column(
        modifier = modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(shape)
            .background(fill)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button) {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onClick()
            }
            .heightIn(min = if (compact) 64.dp else 76.dp)
            .padding(horizontal = 4.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(icon, null, tint = ink, modifier = Modifier.size(if (compact) 22.dp else 24.dp))
        Spacer(Modifier.size(4.dp))
        Text(
            if (detail != null && active) detail else label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontSize = 11.sp, lineHeight = 14.sp,
                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
            ),
            color = ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

/**
 * Lays tiles out in equal-width rows. [columns] is the minimum (portrait) count; on wider space such as a
 * landscape side sheet the grid fits up to six per row so the 12 quick controls take two rows, not three.
 */
@Composable
fun CoverPlayControlGrid(
    columns: Int,
    tiles: List<@Composable (Modifier) -> Unit>,
    spacing: Dp = 8.dp
) {
    val land = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val minTile = if (land) 62.dp else 68.dp
        val fit = ((maxWidth + spacing) / (minTile + spacing)).toInt()
        val cols = fit.coerceIn(columns, 6)
        Column(verticalArrangement = Arrangement.spacedBy(spacing)) {
            tiles.chunked(cols).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(spacing)) {
                    row.forEach { tile -> tile(Modifier.weight(1f)) }
                    repeat(cols - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

/** Big readable speed value, one-tap presets, reset, and a link to the fine-tune panel. */
@Composable
fun CoverPlaySpeedControl(
    speed: Float,
    speeds: List<Float>,
    speedLabel: (Float) -> String,
    onSpeed: (Float) -> Unit,
    onFineTune: () -> Unit
) {
    val accent = LocalAppUiSettings.current.accent
    CoverPlayPlayerPanelCard {
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 12.dp, top = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text("Current speed", style = MaterialTheme.typography.labelSmall, color = CoverPlayTokens.Palette.textMuted)
                Text(
                    speedLabel(speed),
                    style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                    color = if (kotlin.math.abs(speed - 1f) < 0.01f) CoverPlayTokens.Palette.textPrimary else accent
                )
            }
            if (kotlin.math.abs(speed - 1f) >= 0.01f) {
                CoverPlayPlayerPanelChip("Reset", false) { onSpeed(1f) }
            }
        }
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            speeds.forEach { s ->
                CoverPlayPlayerPanelChip(speedLabel(s), kotlin.math.abs(speed - s) < 0.01f) { onSpeed(s) }
            }
        }
        CoverPlayPlayerPanelDivider()
        CoverPlayPlayerPanelNavRow(
            icon = null,
            title = "Fine-tune speed and pitch",
            value = null
        ) { onFineTune() }
    }
}

/**
 * Two connected buttons (previous / next frame), the Material 3 Expressive connected button group: outer
 * ends are fully round, the facing ends are tight, and the pressed button's facing corners swell.
 */
@Composable
fun CoverPlayControlPair(
    leftIcon: Painter, leftLabel: String, onLeft: () -> Unit,
    rightIcon: Painter, rightLabel: String, onRight: () -> Unit
) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        PillAction(leftIcon, leftLabel, Modifier.weight(1f), leading = true, onClick = onLeft)
        PillAction(rightIcon, rightLabel, Modifier.weight(1f), leading = false, onClick = onRight)
    }
}

@Composable
private fun PillAction(icon: Painter, label: String, modifier: Modifier, leading: Boolean, onClick: () -> Unit) {
    val haptic = LocalHapticFeedback.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.96f else 1f, CoverPlayMotion.spatialFast(), label = "pillScale")
    val inner by animateDpAsState(if (pressed) 24.dp else 6.dp, CoverPlayMotion.spatialFast(), label = "pillInner")
    val shape = if (leading) {
        RoundedCornerShape(topStart = 24.dp, bottomStart = 24.dp, topEnd = inner, bottomEnd = inner)
    } else {
        RoundedCornerShape(topStart = inner, bottomStart = inner, topEnd = 24.dp, bottomEnd = 24.dp)
    }
    Row(
        modifier = modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .heightIn(min = 48.dp)
            .clip(shape)
            .background(CoverPlayTokens.Palette.elevated)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button) {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onClick()
            }
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(icon, null, tint = CoverPlayTokens.Palette.textSecondary, modifier = Modifier.size(18.dp))
        Spacer(Modifier.size(8.dp))
        Text(label, style = MaterialTheme.typography.labelLarge, color = CoverPlayTokens.Palette.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}