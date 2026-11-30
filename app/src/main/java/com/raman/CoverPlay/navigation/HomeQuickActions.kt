@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.raman.CoverPlay.navigation

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.raman.CoverPlay.R
import com.raman.CoverPlay.ui.theme.CoverPlayMotion
import com.raman.CoverPlay.ui.theme.LocalAppUiSettings
import com.raman.CoverPlay.util.rememberCoverPlayHaptic

object NavChrome {
    var collapsed by mutableStateOf(false)

    var fold by androidx.compose.runtime.mutableFloatStateOf(0f)

    val foldSpring = androidx.compose.animation.core.spring<Float>(dampingRatio = 1f, stiffness = 380f)
}

/**
 * Home quick actions (open file / rescan), styled as a pair with the bottom bar:
 *  - "Open" is a small tonal rounded square on the same surface as the bar.
 *  - "Rescan" is the primary action, a larger rounded square in the bar's active-indicator tone.
 * Both are M3E rounded squares that morph toward a circle while pressed, and sit a fixed gap above the bar.
 */
@Composable
fun CoverPlayHomeQuickActions(
    visible: Boolean,
    rescanning: Boolean,
    onOpenVideo: (Uri) -> Unit,
    onRescan: () -> Unit,
    modifier: Modifier = Modifier,
    bottomInset: Dp? = null,
) {
    val ui = LocalAppUiSettings.current
    val context = LocalContext.current
    val palette = ui.palette

    // Scaffold already lifts the FAB slot above the system bar (+16dp). Add the bar's own height,
    // its floating margin and a gap so the stack always clears the bar by the same distance.
    val gap = 14.dp
    val scaffoldFabSpacing = 16.dp
    val lift = bottomInset ?: (NavBarHeight + (if (ui.floatingNav) NavBarFloatingMargin else 0.dp) + gap - scaffoldFabSpacing)

    val surfaceTone = navSurfaceTone(palette.containerHigh, ui.accent)
    val indicator = navIndicatorColor(surfaceTone, ui.accent)
    val indicatorInk = navIndicatorInk(ui.accent, palette.isDark)

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: Exception) {}
            onOpenVideo(uri)
        }
    }

    val spin = rememberInfiniteTransition(label = "rescanSpin")
    val angle by spin.animateFloat(
        0f, 360f, infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Restart), label = "rescanAngle"
    )

    AnimatedVisibility(
        visible = visible && !NavChrome.collapsed,
        modifier = modifier,
        enter = slideInVertically(CoverPlayMotion.spatialDefault()) { it / 2 } + fadeIn(CoverPlayMotion.effects(200)),
        exit = slideOutVertically(CoverPlayMotion.spatialDefault()) { it / 2 } + fadeOut(CoverPlayMotion.effects(150)),
    ) {
        Column(
            modifier = Modifier.padding(bottom = lift),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            QuickActionButton(
                onClick = { picker.launch(arrayOf("video/*")) },
                size = 48.dp,
                restCorner = 16.dp,
                container = surfaceTone,
                elevation = 8.dp,
            ) {
                Icon(painterResource(R.drawable.ic_open_video_custom), "Open a video file", tint = palette.textPrimary, modifier = Modifier.size(22.dp))
            }
            QuickActionButton(
                onClick = { if (!rescanning) onRescan() },
                size = 56.dp,
                restCorner = 20.dp,
                container = indicator,
                elevation = 10.dp,
            ) {
                Icon(
                    painterResource(R.drawable.ic_rescan_custom),
                    "Rescan libraries",
                    tint = indicatorInk,
                    modifier = Modifier
                        .size(26.dp)
                        .graphicsLayer { rotationZ = if (rescanning) angle else 0f }
                )
            }
        }
    }
}

@Composable
private fun QuickActionButton(
    onClick: () -> Unit,
    size: Dp,
    restCorner: Dp,
    container: Color,
    elevation: Dp,
    content: @Composable () -> Unit,
) {
    val haptic = rememberCoverPlayHaptic()
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val motion = MaterialTheme.motionScheme

    // M3E shape morph: the rounded square relaxes toward a circle while pressed.
    val corner by animateDpAsState(if (pressed) size / 2 else restCorner, motion.fastSpatialSpec(), label = "qaCorner")
    val scale by animateFloatAsState(if (pressed) 0.94f else 1f, motion.fastSpatialSpec(), label = "qaScale")
    val shape = RoundedCornerShape(corner)

    Box(
        modifier = Modifier
            .size(size)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .shadow(
                elevation = elevation,
                shape = shape,
                clip = false,
                ambientColor = Color.Black.copy(alpha = 0.22f),
                spotColor = Color.Black.copy(alpha = 0.42f)
            )
            .clip(shape)
            .background(container)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = { haptic(); onClick() }
            ),
        contentAlignment = Alignment.Center
    ) { content() }
}