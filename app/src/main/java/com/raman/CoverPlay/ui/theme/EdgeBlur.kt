package com.raman.CoverPlay.ui.theme

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.ExperimentalHazeApi
import dev.chrisbanes.haze.HazeInputScale
import dev.chrisbanes.haze.HazeProgressive
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect

/**
 * Progressive blur on the top (status bar) and bottom (navigation bar) margins.
 *
 * It exists for the "hide top bar on scroll" mode: with no pinned bar, list content would otherwise
 * run sharp and un-faded under the status bar and the bottom edge. The blur is strongest at the very
 * edge and fades to nothing towards the content, so it never looks like a hard band.
 */
@OptIn(ExperimentalHazeApi::class)
@Composable
fun BoxScope.CoverPlayEdgeBlur(topVisible: Boolean, bottomVisible: Boolean) {
    val haze = LocalGlassHaze.current
    val bg = LocalAppUiSettings.current.palette.bg
    val topAlpha by animateFloatAsState(if (topVisible) 1f else 0f, CoverPlayMotion.effects(260), label = "edgeBlurTop")
    val bottomAlpha by animateFloatAsState(if (bottomVisible) 1f else 0f, CoverPlayMotion.effects(260), label = "edgeBlurBottom")
    val topHeight = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 30.dp
    val bottomHeight = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 40.dp
    val live = haze != null && GlassWarmup.ready

    if (topAlpha > 0.01f) {
        Box(
            Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(topHeight)
                .graphicsLayer { alpha = topAlpha }
                .then(
                    if (live) Modifier.hazeEffect(
                        state = haze!!,
                        style = HazeStyle(
                            backgroundColor = bg,
                            tint = HazeTint(bg.copy(alpha = 0.28f)),
                            blurRadius = 22.dp,
                            noiseFactor = 0.02f,
                            fallbackTint = HazeTint(bg.copy(alpha = 0.85f))
                        )
                    ) {
                        inputScale = HazeInputScale.Fixed(0.33f)
                        progressive = HazeProgressive.verticalGradient(startIntensity = 1f, endIntensity = 0f)
                    } else Modifier.background(
                        Brush.verticalGradient(listOf(bg.copy(alpha = 0.92f), Color.Transparent))
                    )
                )
        )
    }
    if (bottomAlpha > 0.01f) {
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(bottomHeight)
                .offset(y = 1.dp)
                .graphicsLayer { alpha = bottomAlpha }
                .then(
                    if (live) Modifier.hazeEffect(
                        state = haze!!,
                        style = HazeStyle(
                            backgroundColor = bg,
                            tint = HazeTint(bg.copy(alpha = 0.28f)),
                            blurRadius = 22.dp,
                            noiseFactor = 0.02f,
                            fallbackTint = HazeTint(bg.copy(alpha = 0.85f))
                        )
                    ) {
                        inputScale = HazeInputScale.Fixed(0.33f)
                        progressive = HazeProgressive.verticalGradient(startIntensity = 0f, endIntensity = 1f)
                    } else Modifier.background(
                        Brush.verticalGradient(listOf(Color.Transparent, bg.copy(alpha = 0.92f)))
                    )
                )
        )
    }
}