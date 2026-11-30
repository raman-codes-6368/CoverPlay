@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.raman.CoverPlay.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.raman.CoverPlay.ui.theme.CoverPlayDimens
import com.raman.CoverPlay.ui.theme.CoverPlayMotion
import com.raman.CoverPlay.ui.theme.CoverPlayUiPrefs
import com.raman.CoverPlay.ui.theme.LocalAppUiSettings
import com.raman.CoverPlay.ui.theme.rememberCoverPlayHasLiveBlur
import com.raman.CoverPlay.ui.theme.surfaceBlur
import com.raman.CoverPlay.util.rememberCoverPlayHaptic
import kotlin.math.roundToInt

/** Shared geometry: the quick-action buttons above the bar position themselves from these. */
internal val NavBarTabHeight: Dp = 52.dp
internal val NavBarVerticalPad: Dp = 8.dp
internal val NavBarHeight: Dp = NavBarTabHeight + NavBarVerticalPad * 2
internal val NavBarFloatingMargin: Dp = 12.dp

/** Tonal surface shared by the bar and the quick actions: one step above the page, with a breath of accent. */
internal fun navSurfaceTone(surface: Color, accent: Color): Color = lerp(surface, accent, 0.05f)

/** Active indicator: an accent-tinted container (M3 "secondary container" role), not a loud solid fill. */
internal fun navIndicatorColor(surfaceTone: Color, accent: Color): Color = lerp(surfaceTone, accent, 0.26f)

/** Icon / label colour on the active indicator. */
internal fun navIndicatorInk(accent: Color, isDark: Boolean): Color =
    if (isDark) lerp(accent, Color.White, 0.55f) else lerp(accent, Color.Black, 0.35f)

internal class NavBarItem(
    val label: String,
    val selected: Boolean,
    val onClick: () -> Unit,
    val filledIcon: Int,
    val outlineIcon: Int,
)

/**
 * Material 3 Expressive floating navigation bar.
 *
 *  - A tonal pill (one surface step above the page, lightly tinted by the accent) lifted by a soft
 *    layered shadow, so it separates from the background without any outline.
 *  - Only the selected destination shows its label. The active indicator is an accent-tinted pill that
 *    hugs icon + label with an equal 8dp gap to the bar on every side.
 *  - The indicator is elastic: its leading edge races ahead of the trailing edge before settling.
 *  - Press, hold and slide along the bar to scrub through destinations; each step ticks.
 *  - On scroll the bar slides away with the same motion as the Home quick actions.
 */
@Composable
internal fun CoverPlayAppNavBar(
    items: List<NavBarItem>,
    accent: Color,
    idleTint: Color,
    modifier: Modifier = Modifier,
    labelsVisible: Boolean = true,
    floating: Boolean = false,
    fold: () -> Float = { NavChrome.fold },
) {
    if (items.isEmpty()) return
    val palette = LocalAppUiSettings.current.palette
    val barShape: Shape =
        if (floating) RoundedCornerShape(percent = 50)
        else RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)

    val live = rememberCoverPlayHasLiveBlur()
    val blurDp = CoverPlayUiPrefs.navGlassBlur
    val blurOn = live && blurDp > 0.5f
    val opacity = CoverPlayUiPrefs.navGlassOpacity
    // Without a blur behind it the bar needs to stay readable, so it never drops below a mostly solid fill.
    val surfaceTone = navSurfaceTone(palette.containerHigh, accent)
    val surfaceFill = surfaceTone.copy(alpha = if (blurOn) opacity else maxOf(opacity, 0.94f))

    val pillColor = navIndicatorColor(surfaceTone, accent)
    val selectedInk = navIndicatorInk(accent, palette.isDark)

    val selectedIndex = items.indexOfFirst { it.selected }.coerceAtLeast(0)
    val density = androidx.compose.ui.platform.LocalDensity.current
    val vPadRest = with(density) { NavBarVerticalPad.toPx() }

    // Measured item bounds, in the tab row's own coordinates. The pill is drawn from these.
    val starts = remember(items.size) { FloatArray(items.size) }
    val widths = remember(items.size) { FloatArray(items.size) }
    val boundsTick = remember(items.size) { mutableIntStateOf(0) }

    val prevIndex = remember { intArrayOf(selectedIndex) }
    val movingRight = remember(selectedIndex) { selectedIndex >= prevIndex[0] }
    SideEffect { prevIndex[0] = selectedIndex }

    // Elastic pill: leading edge fast, trailing edge slow.
    val smooth = CoverPlayMotion.isSmooth
    val damping = if (smooth) 0.78f else 1f
    val k = if (smooth) 1f else 2.4f
    val leftTarget = boundsTick.intValue.let { starts.getOrElse(selectedIndex) { 0f } }
    val rightTarget = boundsTick.intValue.let { starts.getOrElse(selectedIndex) { 0f } + widths.getOrElse(selectedIndex) { 0f } }
    val pillLeft by animateFloatAsState(
        targetValue = leftTarget,
        animationSpec = spring(damping, (if (movingRight) 380f else 700f) * k),
        label = "navPillLeft"
    )
    val pillRight by animateFloatAsState(
        targetValue = rightTarget,
        animationSpec = spring(damping, (if (movingRight) 700f else 380f) * k),
        label = "navPillRight"
    )

    val haptic = rememberCoverPlayHaptic()
    val currentItems by rememberUpdatedState(items)
    val currentSelected by rememberUpdatedState(selectedIndex)

    AnimatedVisibility(
        visible = !NavChrome.collapsed,
        modifier = modifier,
        enter = slideInVertically(CoverPlayMotion.spatialDefault()) { it } + fadeIn(CoverPlayMotion.effects(200)),
        exit = slideOutVertically(CoverPlayMotion.spatialDefault()) { it } + fadeOut(CoverPlayMotion.effects(150)),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .then(
                    if (floating) Modifier
                        .navigationBarsPadding()
                        .padding(start = CoverPlayDimens.navHorizontalPadding, end = CoverPlayDimens.navHorizontalPadding, bottom = NavBarFloatingMargin)
                    else Modifier
                ),
            contentAlignment = Alignment.BottomCenter
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .then(if (!floating) Modifier.navigationBarsPadding() else Modifier)
                    .shadow(
                        elevation = if (floating) 12.dp else 8.dp,
                        shape = barShape,
                        clip = false,
                        ambientColor = Color.Black.copy(alpha = 0.22f),
                        spotColor = Color.Black.copy(alpha = 0.42f)
                    )
                    .clip(barShape)
                    .then(
                        if (blurOn) Modifier.surfaceBlur(blurDp.dp, surfaceFill)
                        else Modifier.background(surfaceFill)
                    )
            ) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp)
                        .layout { measurable, constraints ->
                            val vp = vPadRest.roundToInt()
                            val p = measurable.measure(constraints)
                            layout(p.width, p.height + 2 * vp) { p.placeRelative(0, vp) }
                        }
                        .drawBehind {
                            if (pillRight > pillLeft) {
                                // The indicator hugs the tab, not the padded row, so the gap to the bar is
                                // the same on every side (top, bottom and around the round ends).
                                val h = size.height - 2f * vPadRest
                                val r = h / 2f
                                drawRoundRect(
                                    color = pillColor,
                                    topLeft = Offset(pillLeft, vPadRest),
                                    size = Size(pillRight - pillLeft, h),
                                    cornerRadius = CornerRadius(r, r)
                                )
                            }
                        }
                        .pointerInput(items.size) {
                            // Slide along the bar to scrub; every new destination ticks once.
                            var lastPicked = -1
                            fun pick(x: Float) {
                                val n = currentItems.size
                                var hit = -1
                                for (i in 0 until n) if (x >= starts[i] && x <= starts[i] + widths[i]) { hit = i; break }
                                if (hit < 0) {
                                    hit = if (x < starts[0]) 0 else n - 1
                                }
                                if (hit != lastPicked && hit != currentSelected) {
                                    lastPicked = hit
                                    haptic()
                                    currentItems[hit].onClick()
                                } else if (hit == currentSelected) lastPicked = hit
                            }
                            detectHorizontalDragGestures(
                                onDragStart = { lastPicked = currentSelected; pick(it.x) },
                                onDragEnd = { lastPicked = -1 },
                                onDragCancel = { lastPicked = -1 },
                                onHorizontalDrag = { change, _ -> pick(change.position.x) }
                            )
                        }
                        .selectableGroup(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    items.forEachIndexed { index, item ->
                        CoverPlayNavBarTab(
                            item = item,
                            selectedInk = selectedInk,
                            idleTint = idleTint,
                            showLabel = labelsVisible,
                            modifier = Modifier.onPlaced { c ->
                                val x = c.positionInParent().x
                                val w = c.size.width.toFloat()
                                if (starts[index] != x || widths[index] != w) {
                                    starts[index] = x
                                    widths[index] = w
                                    boundsTick.intValue++
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CoverPlayNavBarTab(
    item: NavBarItem,
    selectedInk: Color,
    idleTint: Color,
    showLabel: Boolean,
    modifier: Modifier = Modifier,
) {
    val haptic = rememberCoverPlayHaptic()
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val motion = MaterialTheme.motionScheme

    val press by animateFloatAsState(if (pressed) 0.92f else 1f, motion.fastSpatialSpec(), label = "navPress")
    val pop by animateFloatAsState(if (item.selected) 1f else 0.94f, motion.fastSpatialSpec(), label = "navPop")
    val stateLayer by animateFloatAsState(if (pressed && !item.selected) 1f else 0f, motion.fastEffectsSpec(), label = "navState")
    val tint by animateColorAsState(if (item.selected) selectedInk else idleTint, motion.defaultEffectsSpec(), label = "navTint")

    Row(
        modifier
            .height(NavBarTabHeight)
            .clip(CircleShape)
            .drawBehind {
                if (stateLayer > 0.01f) {
                    val r = size.height / 2f
                    drawRoundRect(
                        color = idleTint.copy(alpha = 0.14f * stateLayer),
                        size = size,
                        cornerRadius = CornerRadius(r, r)
                    )
                }
            }
            .selectable(
                selected = item.selected,
                interactionSource = interaction,
                indication = null,
                role = Role.Tab,
                onClick = { haptic(); item.onClick() }
            )
            .graphicsLayer { scaleX = press; scaleY = press }
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(
            painter = painterResource(if (item.selected) item.filledIcon else item.outlineIcon),
            contentDescription = item.label,
            tint = tint,
            modifier = Modifier
                .size(24.dp)
                .graphicsLayer { scaleX = pop; scaleY = pop }
        )
        AnimatedVisibility(
            visible = showLabel && item.selected,
            enter = expandHorizontally(motion.defaultSpatialSpec<IntSize>(), expandFrom = Alignment.Start) +
                    fadeIn(motion.defaultEffectsSpec()),
            exit = shrinkHorizontally(motion.defaultSpatialSpec<IntSize>(), shrinkTowards = Alignment.Start) +
                    fadeOut(motion.fastEffectsSpec())
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Spacer(Modifier.width(8.dp))
                Text(
                    text = item.label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = tint,
                    maxLines = 1,
                    overflow = TextOverflow.Clip,
                    softWrap = false
                )
            }
        }
    }
}