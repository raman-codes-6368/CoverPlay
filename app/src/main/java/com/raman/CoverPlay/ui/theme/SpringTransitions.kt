package com.raman.CoverPlay.ui.theme

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.graphics.TransformOrigin
import kotlin.math.roundToInt

/**
 * CoverPlay uses no alpha fades for appearing / disappearing content. Things pop in on a bouncy
 * Material 3 Expressive spatial spring (scale + position) and leave on a quick, tight spring.
 */
fun springIn(initialScale: Float = 0.86f, origin: TransformOrigin = TransformOrigin.Center): EnterTransition =
    scaleIn(
        animationSpec = if (CoverPlayMotion.isSmooth) spring(0.8f, 750f) else spring(Spring.DampingRatioNoBouncy, 1400f),
        initialScale = initialScale,
        transformOrigin = origin
    )

fun springOut(targetScale: Float = 0.9f, origin: TransformOrigin = TransformOrigin.Center): ExitTransition =
    scaleOut(
        animationSpec = if (CoverPlayMotion.isSmooth) spring(1f, 1200f) else spring(Spring.DampingRatioNoBouncy, 2000f),
        targetScale = targetScale,
        transformOrigin = origin
    )

/** Bouncy spring for shapes, buttons and pop-in content (M3E "spatial expressive"). */
fun <T> bouncySpring(): FiniteAnimationSpec<T> =
    if (CoverPlayMotion.isSmooth) spring(0.7f, 700f) else spring(Spring.DampingRatioNoBouncy, 1500f)

/**
 * Collapses a child's width to `fraction` (0..1) of its natural width. The layout is driven by ONE
 * progress value so the neighbours (e.g. a weighted search field) resize in a single motion
 * instead of jumping once per AnimatedVisibility.
 */
fun Modifier.collapseWidth(fraction: () -> Float): Modifier = layout { measurable, constraints ->
    val f = fraction().coerceIn(0f, 1f)
    val placeable = measurable.measure(constraints.copy(minWidth = 0, maxWidth = Constraints.Infinity))
    val w = (placeable.width * f).roundToInt()
    layout(w, placeable.height) { placeable.place(((w - placeable.width) / 2f).roundToInt(), 0) }
}

/** "Nothing extra" operands for transitions that already move/scale on their own. */
val NoEnter: EnterTransition get() = EnterTransition.None
val NoExit: ExitTransition get() = ExitTransition.None

/**
 * Page transition used by screens and settings pages. The old page always leaves BEFORE the new one
 * arrives, so the two never show on top of each other.
 *
 *  - Simple & fast: a crisp fade-through (about 190 ms in total).
 *  - Smooth premium: the old page softly shrinks and fades, then the new page settles in with an
 *    emphasized-decelerate fade, a gentle scale and, for drill-downs (direction != 0), a small slide.
 *
 * @param direction 1 = going deeper, -1 = going back, 0 = no horizontal movement.
 */
fun <S> AnimatedContentTransitionScope<S>.coverPlayPageTransition(direction: Int = 0): ContentTransform {
    if (!CoverPlayMotion.isSmooth) {
        return fadeIn(tween(120, delayMillis = 70, easing = CoverPlayMotion.Standard)) togetherWith
                fadeOut(tween(70, easing = LinearEasing))
    }
    val outMs = 130
    val inMs = 340
    val decel = CoverPlayMotion.EmphasizedDecelerate
    val accel = CoverPlayMotion.EmphasizedAccelerate
    val enter = fadeIn(tween(inMs, delayMillis = outMs, easing = decel)) +
            scaleIn(tween(inMs, delayMillis = outMs, easing = decel), initialScale = 0.95f) +
            (if (direction != 0) slideInHorizontally(tween(inMs, delayMillis = outMs, easing = decel)) { direction * it / 14 } else NoEnter)
    val exit = fadeOut(tween(outMs, easing = accel)) +
            scaleOut(tween(outMs, easing = accel), targetScale = 0.98f) +
            (if (direction != 0) slideOutHorizontally(tween(outMs, easing = accel)) { -direction * it / 20 } else NoExit)
    return enter togetherWith exit
}

/**
 * Player controls (top bar, seekbar, buttons) and the player's panels and dialogs: one plain, short fade.
 * No scale, no slide, no spring, so the busy controls layer comes and goes instantly and never lags.
 */
fun playerControlsEnter(): EnterTransition = fadeIn(tween(160, easing = LinearEasing))

fun playerControlsExit(): ExitTransition = fadeOut(tween(120, easing = LinearEasing))

/**
 * Player panels and dialogs (audio, subtitles, speed, customise...): a plain slide, no fade, no bounce.
 * Portrait sheets rise from the bottom edge, landscape side sheets come in from the right edge.
 */
fun playerPanelEnter(landscape: Boolean): EnterTransition =
    if (landscape) slideInHorizontally(tween(260, easing = FastOutSlowInEasing)) { it }
    else slideInVertically(tween(260, easing = FastOutSlowInEasing)) { it }

fun playerPanelExit(landscape: Boolean): ExitTransition =
    if (landscape) slideOutHorizontally(tween(210, easing = FastOutLinearInEasing)) { it }
    else slideOutVertically(tween(210, easing = FastOutLinearInEasing)) { it }
