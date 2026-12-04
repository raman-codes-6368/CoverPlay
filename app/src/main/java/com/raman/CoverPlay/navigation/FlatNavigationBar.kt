@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.raman.CoverPlay.navigation

import com.raman.CoverPlay.ui.theme.NoEnter
import com.raman.CoverPlay.ui.theme.NoExit
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandHorizontally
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
internal val NavBarTabHeight: Dp
    get() = CoverPlayUiPrefs.navSize.tabDp.dp.let {
        if (CoverPlayUiPrefs.navLabelMode == com.raman.CoverPlay.ui.theme.NavLabelMode.ALWAYS) maxOf(it, 64.dp) else it
    }
internal val NavBarVerticalPad: Dp = 8.dp
internal val NavBarHeight: Dp get() = NavBarTabHeight + NavBarVerticalPad * 2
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
    val squircle = CoverPlayUiPrefs.navIndicatorShape == com.raman.CoverPlay.ui.theme.NavIndicatorShape.SQUIRCLE
    val labelMode = CoverPlayUiPrefs.navLabelMode
    val barShape: Shape =
        if (floating) (if (squircle) RoundedCornerShape(30.dp) else RoundedCornerShape(percent = 50))
        else androidx.compose.ui.graphics.RectangleShape

    val live = rememberCoverPlayHasLiveBlur()
    val blurDp = CoverPlayUiPrefs.navGlassBlur
    val blurOn = live && blurDp > 0.5f
    val opacity = CoverPlayUiPrefs.navGlassOpacity
    // Without a blur behind it the bar needs to stay readable, so it never drops below a mostly solid fill.
    val surfaceTone = navSurfaceTone(palette.containerHigh, accent)
    // Blur off (default): a solid tonal container. Blur on: translucent so the blurred content shows.
    val surfaceFill = surfaceTone.copy(alpha = if (blurOn) opacity else 1f)
    val hairline = palette.textTertiary.copy(alpha = 0.16f)
    val stackedBar = labelsVisible && labelMode == com.raman.CoverPlay.ui.theme.NavLabelMode.ALWAYS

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
    val damping = 1f // critically damped: the indicator glides and settles, it never wobbles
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
        enter = slideInVertically(spring(1f, 700f)) { it } + NoEnter,
        exit = slideOutVertically(spring(1f, 900f)) { it } + NoExit,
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
                    // A shadow behind a translucent bar shows through it, so only a solid floating bar gets one.
                    .then(
                        if (floating && surfaceFill.alpha >= 0.95f) Modifier.shadow(
                            elevation = 6.dp,
                            shape = barShape,
                            clip = false,
                            ambientColor = Color.Black.copy(alpha = 0.12f),
                            spotColor = Color.Black.copy(alpha = 0.24f)
                        ) else Modifier
                    )
                    .clip(barShape)
                    .then(
                        if (blurOn) Modifier.surfaceBlur(blurDp.dp, surfaceFill)
                        else Modifier.background(surfaceFill)
                    )
                    .then(
                        if (!floating) Modifier.drawBehind {
                            drawLine(hairline, Offset(0f, 0f), Offset(size.width, 0f), 1.dp.toPx())
                        } else Modifier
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
                            if (!stackedBar && pillRight > pillLeft) {
                                // The indicator hugs the tab, not the padded row, so the gap to the bar is
                                // the same on every side (top, bottom and around the round ends).
                                val h = size.height - 2f * vPadRest
                                val r = if (squircle) minOf(h / 2f, 20.dp.toPx()) else h / 2f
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
                            indicator = pillColor,
                            labelMode = if (labelsVisible) labelMode else com.raman.CoverPlay.ui.theme.NavLabelMode.HIDDEN,
                            squircle = squircle,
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
    indicator: Color,
    labelMode: com.raman.CoverPlay.ui.theme.NavLabelMode,
    squircle: Boolean,
    modifier: Modifier = Modifier,
) {
    val haptic = rememberCoverPlayHaptic()
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val motion = MaterialTheme.motionScheme
    val stacked = labelMode == com.raman.CoverPlay.ui.theme.NavLabelMode.ALWAYS

    // Calm, critically damped press feedback: no overshoot, no wobble.
    val press by animateFloatAsState(if (pressed) 0.96f else 1f, spring(1f, 1200f), label = "navPress")
    val stateLayer by animateFloatAsState(if (pressed && !item.selected) 1f else 0f, motion.fastEffectsSpec(), label = "navState")
    val tint by animateColorAsState(if (item.selected) selectedInk else idleTint, motion.defaultEffectsSpec(), label = "navTint")
    val tabShape: Shape = if (stacked) RoundedCornerShape(16.dp) else if (squircle) RoundedCornerShape(20.dp) else CircleShape

    val icon: @Composable () -> Unit = {
        Icon(
            painter = painterResource(if (item.selected) item.filledIcon else item.outlineIcon),
            contentDescription = item.label,
            tint = tint,
            modifier = Modifier
                .size(24.dp)
        )
    }

    val baseMod = modifier
        .height(NavBarTabHeight)
        .clip(tabShape)
        .drawBehind {
            if (stateLayer > 0.01f) {
                val r = if (stacked) 16.dp.toPx() else if (squircle) minOf(size.height / 2f, 20.dp.toPx()) else size.height / 2f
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

    if (stacked) {
        // Material 3 Expressive navigation item: a 56x32 pill grows from the centre behind the icon,
        // with the label always underneath.
        val reveal by animateFloatAsState(if (item.selected) 1f else 0f, spring(1f, 800f), label = "navIndicator")
        androidx.compose.foundation.layout.Column(
            baseMod.padding(horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                Modifier
                    .size(width = 56.dp, height = 32.dp)
                    .drawBehind {
                        if (reveal > 0.01f) {
                            val w = size.width * reveal
                            drawRoundRect(
                                color = indicator,
                                topLeft = Offset((size.width - w) / 2f, 0f),
                                size = Size(w, size.height),
                                cornerRadius = CornerRadius(size.height / 2f, size.height / 2f)
                            )
                        }
                    },
                contentAlignment = Alignment.Center
            ) { icon() }
            Text(
                text = item.label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (item.selected) FontWeight.Bold else FontWeight.Medium,
                color = tint,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
        return
    }

    Row(
        baseMod.padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        icon()
        AnimatedVisibility(
            visible = labelMode == com.raman.CoverPlay.ui.theme.NavLabelMode.SELECTED && item.selected,
            enter = expandHorizontally(spring(1f, 600f), expandFrom = Alignment.Start) +
                    androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(180, delayMillis = 40)),
            exit = shrinkHorizontally(spring(1f, 700f), shrinkTowards = Alignment.Start) +
                    androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(90))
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