package com.raman.CoverPlay.player

import com.raman.CoverPlay.ui.theme.NoEnter
import com.raman.CoverPlay.ui.theme.NoExit
import com.raman.CoverPlay.ui.theme.playerControlsEnter
import com.raman.CoverPlay.ui.theme.playerControlsExit
import com.raman.CoverPlay.ui.theme.playerPanelEnter
import com.raman.CoverPlay.ui.theme.playerPanelExit
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.rememberTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.imePadding
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import kotlinx.coroutines.delay
import com.raman.CoverPlay.ui.theme.springIn
import com.raman.CoverPlay.ui.theme.springOut
import android.content.res.Configuration
import com.raman.CoverPlay.ui.theme.SmoothCornerShape
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.raman.CoverPlay.R
import com.raman.CoverPlay.components.CoverPlaySwitch
import com.raman.CoverPlay.ui.theme.CoverPlayMotion
import com.raman.CoverPlay.ui.theme.CoverPlayTokens
import com.raman.CoverPlay.ui.theme.LocalAppUiSettings
import com.raman.CoverPlay.ui.theme.onFill
import com.raman.CoverPlay.ui.theme.rememberCoverPlayMorphingShape

private object PlayerPanelStyle {
    // Material 3 sheet roles: sheet = surfaceContainerLow, cards = surfaceContainerHigh, chips/badges = Highest.
    val surface get() = CoverPlayTokens.Palette.backgroundSecondary
    val card get() = CoverPlayTokens.Palette.elevated
    val raised get() = CoverPlayTokens.Palette.highest
    val hairline get() = CoverPlayTokens.Palette.border
    val textPrimary get() = CoverPlayTokens.Palette.textPrimary
    val textSecondary get() = CoverPlayTokens.Palette.textSecondary
    val textMuted get() = CoverPlayTokens.Palette.textMuted

    // Shape scale (M3E): extra-large sheet corner, large card corner, medium row corner.
    val sheetRadius = 28.dp
    val cardRadius = 20.dp
    val rowRadius = 16.dp

    // One standard size for every player window, so audio / subtitles / speed / controls all feel the same.
    // Portrait: a bottom sheet at 58% of the screen height. Landscape: a 340dp side sheet.
    const val PORTRAIT_HEIGHT_FRACTION = 0.58f
    const val PORTRAIT_MIN_HEIGHT_DP = 380f
    const val PORTRAIT_MAX_HEIGHT_DP = 580f
    val portraitMaxWidth = 560.dp
    val landscapeWidth = 340.dp
}

/**
 * Kept for source compatibility. Every player window now uses the same standard size, so this no longer
 * changes anything.
 */
@Deprecated("All player panels share one standard size.")
enum class PlayerPanelSize { Compact, Large }

/**
 * Player overlay sheet, one standard size for every window.
 *
 * Portrait: a bottom sheet (58% of the screen height, up to 560dp wide). Landscape: a 340dp side sheet.
 * Content scrolls inside it. The header can be dragged down (portrait) or to the right (landscape) to dismiss.
 */
@Suppress("UNUSED_PARAMETER", "DEPRECATION")
@Composable
fun CoverPlayPlayerPanel(
    visible: Boolean,
    onDismiss: () -> Unit,
    title: String,
    subtitle: String? = null,
    scrollable: Boolean = true,
    size: PlayerPanelSize = PlayerPanelSize.Compact,
    content: @Composable ColumnScope.() -> Unit
) {
    if (visible) {
        BackHandler { onDismiss() }
    }

    // One transition drives both the scrim and the sheet, so they can never get out of step (the old nested
    // AnimatedVisibility pair is what made panels flash: hide, show, hide). The state starts hidden, so a
    // panel that is composed already visible still plays its slide-in, and the content stays composed until
    // the slide-out has finished.
    val visibleState = remember { MutableTransitionState(false) }
    visibleState.targetState = visible
    val transition = rememberTransition(visibleState, label = "playerPanel")

    if (visibleState.currentState || visibleState.targetState) {
        val config = LocalConfiguration.current
        val isLandscape = config.orientation == Configuration.ORIENTATION_LANDSCAPE
        val sheetHeight = (config.screenHeightDp * PlayerPanelStyle.PORTRAIT_HEIGHT_FRACTION)
            .coerceIn(PlayerPanelStyle.PORTRAIT_MIN_HEIGHT_DP, PlayerPanelStyle.PORTRAIT_MAX_HEIGHT_DP)
            .dp

        Box(modifier = Modifier.fillMaxSize().imePadding()) {
            transition.AnimatedVisibility(
                visible = { it },
                enter = fadeIn(tween(200)),
                exit = fadeOut(tween(180))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.32f))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onDismiss() }
                )
            }

            transition.AnimatedVisibility(
                visible = { it },
                // The sheet slides in from its edge and slides back out; no fade.
                enter = playerPanelEnter(isLandscape),
                exit = playerPanelExit(isLandscape),
                modifier = if (isLandscape) {
                    Modifier
                        .align(Alignment.CenterEnd)
                        .fillMaxHeight()
                        .width(PlayerPanelStyle.landscapeWidth)
                } else {
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .widthIn(max = PlayerPanelStyle.portraitMaxWidth)
                        .height(sheetHeight)
                }
            ) {
                val panelShape = if (isLandscape) {
                    RoundedCornerShape(topStart = PlayerPanelStyle.sheetRadius, bottomStart = PlayerPanelStyle.sheetRadius)
                } else {
                    RoundedCornerShape(topStart = PlayerPanelStyle.sheetRadius, topEnd = PlayerPanelStyle.sheetRadius)
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        // Swallow taps on the sheet so they never fall through to the scrim.
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                        .clip(panelShape)
                        .background(PlayerPanelStyle.surface)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp)
                            .padding(top = 8.dp, bottom = if (isLandscape) 6.dp else 10.dp)
                    ) {
                        // Header: drag handle + title + close. Dragging it dismisses the sheet.
                        Column(
                            modifier = Modifier.pointerInput(isLandscape) {
                                var total = 0f
                                if (isLandscape) {
                                    detectHorizontalDragGestures(
                                        onDragStart = { total = 0f },
                                        onDragEnd = { if (total > 120f) onDismiss() },
                                        onDragCancel = { total = 0f }
                                    ) { change, dx -> total += dx; change.consume() }
                                } else {
                                    detectVerticalDragGestures(
                                        onDragStart = { total = 0f },
                                        onDragEnd = { if (total > 120f) onDismiss() },
                                        onDragCancel = { total = 0f }
                                    ) { change, dy -> total += dy; change.consume() }
                                }
                            }
                        ) {
                            if (!isLandscape) {
                                Box(
                                    Modifier
                                        .align(Alignment.CenterHorizontally)
                                        .padding(bottom = 6.dp)
                                        .size(width = 32.dp, height = 4.dp)
                                        .clip(CircleShape)
                                        .background(PlayerPanelStyle.textMuted.copy(alpha = 0.45f))
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(start = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                    Text(
                                        title,
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = PlayerPanelStyle.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (!subtitle.isNullOrBlank()) {
                                        Text(
                                            subtitle,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = PlayerPanelStyle.textMuted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(top = 1.dp)
                                        )
                                    }
                                }

                                CoverPlayPlayerPanelCloseButton(onClick = onDismiss)
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .then(if (scrollable) Modifier.verticalScroll(rememberScrollState()) else Modifier),
                            content = content
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CoverPlayPlayerPanelCloseButton(onClick: () -> Unit) {
    val haptic = LocalHapticFeedback.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.88f else 1f, CoverPlayMotion.spatialFast(), label = "closeScale")
    // Morphs from a circle to a rounded square while pressed (M3E icon-button behaviour).
    val shape = rememberCoverPlayMorphingShape(active = pressed, restPercent = 50f, activePercent = 30f)

    // 36dp tonal button inside a 44dp hit area.
    Box(
        Modifier
            .size(44.dp)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClickLabel = "Close") {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onClick()
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier
                .size(36.dp)
                .graphicsLayer { scaleX = scale; scaleY = scale }
                .clip(shape)
                .background(PlayerPanelStyle.raised),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painterResource(R.drawable.ic_close_custom),
                "Close",
                tint = PlayerPanelStyle.textSecondary,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
fun CoverPlayPlayerPanelSection(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(Modifier.fillMaxWidth().padding(top = 18.dp)) {
        Text(
            title.uppercase(),
            color = LocalAppUiSettings.current.accent,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp),
            modifier = Modifier.padding(start = 8.dp, bottom = 10.dp)
        )
        content()
    }
}

/**
 * A grouped list container. Rows inside are separated by [CoverPlayPlayerPanelDivider], which cuts a thin
 * gap through the card, so a card reads as a stack of separate segments with large outer corners (the
 * Material 3 Expressive segmented-list look).
 */
@Composable
fun CoverPlayPlayerPanelCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(PlayerPanelStyle.cardRadius)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(PlayerPanelStyle.card),
        content = content
    )
}

/** A 2dp gap in the sheet colour: it splits a [CoverPlayPlayerPanelCard] into segments. */
@Composable
fun CoverPlayPlayerPanelDivider() {
    Box(
        Modifier
            .fillMaxWidth()
            .height(2.dp)
            .background(PlayerPanelStyle.surface)
    )
}

@Composable
fun CoverPlayPlayerPanelChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val accent = LocalAppUiSettings.current.accent
    val haptic = LocalHapticFeedback.current

    val fill by animateColorAsState(
        targetValue = if (selected) accent else PlayerPanelStyle.raised,
        animationSpec = CoverPlayMotion.effectsDefault(),
        label = "panelChipFill"
    )

    val ink by animateColorAsState(
        targetValue = if (selected) accent.onFill() else PlayerPanelStyle.textSecondary,
        animationSpec = CoverPlayMotion.effectsDefault(),
        label = "panelChipInk"
    )

    Box(
        Modifier
            .clip(SmoothCornerShape(CoverPlayTokens.Radius.full))
            .background(fill)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onClick()
            }
            .heightIn(min = 34.dp)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            color = ink,
            maxLines = 1,
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                fontFeatureSettings = "tnum"
            )
        )
    }
}

@Composable
private fun CoverPlayPlayerPanelIconTile(icon: Painter, @Suppress("UNUSED_PARAMETER") active: Boolean) {
    val accent = LocalAppUiSettings.current.accent
    com.raman.CoverPlay.ui.theme.CoverPlayShapeBadge(
        shape = com.raman.CoverPlay.ui.theme.CoverPlayMaterialShapes.cookie9(),
        size = 38.dp,
        container = accent.copy(alpha = 0.22f)
    ) {
        Icon(icon, null, tint = accent, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun CoverPlayPlayerPanelRow(
    icon: Painter?,
    title: String,
    subtitle: String?,
    active: Boolean,
    onClick: () -> Unit,
    trailing: @Composable () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()

    val press by animateFloatAsState(
        targetValue = if (pressed) 1f else 0f,
        animationSpec = CoverPlayMotion.spatialFast(),
        label = "rowPress"
    )

    val haptic = LocalHapticFeedback.current

    Row(
        Modifier
            .fillMaxWidth()
            .background(PlayerPanelStyle.textPrimary.copy(alpha = 0.07f * press))
            .clickable(
                interactionSource = interaction,
                indication = null
            ) {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onClick()
            }
            .heightIn(min = 48.dp)
            .padding(horizontal = 14.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (icon != null) {
            CoverPlayPlayerPanelIconTile(icon, active)
        }

        Column(Modifier.weight(1f)) {
            Text(
                title,
                color = PlayerPanelStyle.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = FontWeight.Medium
                )
            )

            if (!subtitle.isNullOrBlank()) {
                Text(
                    subtitle,
                    color = PlayerPanelStyle.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 12.sp,
                        lineHeight = 15.sp
                    )
                )
            }
        }

        trailing()
    }
}

@Composable
fun CoverPlayPlayerPanelNavRow(
    icon: Painter?,
    title: String,
    value: String? = null,
    active: Boolean = false,
    showChevron: Boolean = true,
    onClick: () -> Unit
) {
    val accent = LocalAppUiSettings.current.accent

    CoverPlayPlayerPanelRow(icon, title, null, active, onClick) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (value != null) {
                Text(
                    value,
                    color = if (active) accent else PlayerPanelStyle.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 13.sp,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium
                    ),
                    modifier = Modifier.widthIn(max = 110.dp)
                )
            }

            if (showChevron) {
                Icon(
                    painterResource(R.drawable.ic_chevron_right_custom),
                    null,
                    tint = PlayerPanelStyle.textMuted,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
fun CoverPlayPlayerPanelToggleRow(
    icon: Painter?,
    title: String,
    checked: Boolean,
    subtitle: String? = null,
    onCheckedChange: (Boolean) -> Unit
) {
    CoverPlayPlayerPanelRow(icon, title, subtitle, checked, { onCheckedChange(!checked) }) {
        CoverPlaySwitch(checked, null, compact = true)
    }
}

/**
 * Single-choice row for track pickers. The selected row turns into an accent-tinted pill and shows a filled
 * check; unselected rows are quieter rounded rectangles with an empty ring. The shape morph and the tint are
 * both animated, and the state is also carried by the check icon, never by colour alone.
 */
@Composable
fun CoverPlayPlayerPanelOptionRow(
    title: String,
    subtitle: String? = null,
    selected: Boolean,
    onClick: () -> Unit
) {
    val accent = LocalAppUiSettings.current.accent
    val haptic = LocalHapticFeedback.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.98f else 1f, CoverPlayMotion.spatialFast(), label = "optScale")

    val fill by animateColorAsState(
        targetValue = if (selected) lerp(PlayerPanelStyle.card, accent, 0.22f) else PlayerPanelStyle.card,
        animationSpec = CoverPlayMotion.effectsDefault(),
        label = "optFill"
    )
    val shape = rememberCoverPlayMorphingShape(active = selected, restPercent = 30f, activePercent = 50f)

    Row(
        Modifier
            .fillMaxWidth()
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(shape)
            .background(fill)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.RadioButton
            ) {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onClick()
            }
            .heightIn(min = 52.dp)
            .padding(start = 18.dp, end = 14.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                title,
                color = if (selected) PlayerPanelStyle.textPrimary else PlayerPanelStyle.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                )
            )

            if (!subtitle.isNullOrBlank()) {
                Text(
                    subtitle,
                    color = PlayerPanelStyle.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 12.sp,
                        lineHeight = 15.sp
                    )
                )
            }
        }

        if (selected) {
            Box(
                Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(accent),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painterResource(R.drawable.ic_check_custom),
                    null,
                    tint = accent.onFill(),
                    modifier = Modifier.size(14.dp)
                )
            }
        } else {
            Box(
                Modifier
                    .size(24.dp)
                    .border(1.5.dp, PlayerPanelStyle.textMuted.copy(alpha = 0.55f), CircleShape)
            )
        }
    }
}

/**
 * Keeps a player sheet composed while it slides out. Show the sheet with `show`, build it from `content(visible)`
 * and pass `visible` straight to [CoverPlayPlayerPanel]; the sheet's own state (search text, results...) is created
 * when it opens and dropped shortly after it has finished sliding away.
 */
@Composable
fun PlayerSheetPresence(show: Boolean, content: @Composable (visible: Boolean) -> Unit) {
    var present by remember { mutableStateOf(show) }
    if (show && !present) present = true
    LaunchedEffect(show) {
        if (!show) {
            delay(380)
            present = false
        }
    }
    if (present) content(show)
}
