@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.raman.CoverPlay.navigation

import com.raman.CoverPlay.ui.theme.NoEnter
import com.raman.CoverPlay.ui.theme.NoExit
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
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.animation.core.spring
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.activity.compose.BackHandler
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.raman.CoverPlay.ui.theme.onFill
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
 * Home quick actions as a Material 3 Expressive expandable button.
 * A single rounded-square toggle morphs to a circle and turns its "+" into a "x" when opened; two pill
 * buttons (icon + name) spring out above it, staggered, for "Pick a file" and "Rescan".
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

    val gap = 14.dp
    val scaffoldFabSpacing = 16.dp
    val lift = bottomInset ?: (NavBarHeight + (if (ui.floatingNav) NavBarFloatingMargin else 0.dp) + gap - scaffoldFabSpacing)

    val surfaceTone = navSurfaceTone(palette.containerHigh, ui.accent)
    val indicator = navIndicatorColor(surfaceTone, ui.accent)
    val indicatorInk = navIndicatorInk(ui.accent, palette.isDark)

    var expanded by rememberSaveable { mutableStateOf(false) }
    val shown = visible && !NavChrome.collapsed
    LaunchedEffect(shown) { if (!shown) expanded = false }
    // The menu is only "open" while the whole button is on screen, so the pills fold back into the
    // toggle (and the + turns back) as part of the outro instead of being cut off with the button.
    val menuOpen = expanded && shown
    BackHandler(enabled = menuOpen) { expanded = false }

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

    val smooth = CoverPlayMotion.isSmooth
    val corner = TransformOrigin(1f, 1f)
    AnimatedVisibility(
        visible = shown,
        modifier = modifier,
        // Intro: springs up from the nav bar. Outro: a quick, tidy retreat - it shrinks into its own
        // corner, drops a little and fades, with no spring overshoot.
        enter = scaleIn(spring(0.75f, 700f), initialScale = 0.6f, transformOrigin = corner) +
                slideInVertically(CoverPlayMotion.spatialDefault()) { it / 2 } +
                fadeIn(tween(CoverPlayMotion.ms(140))),
        exit = if (smooth)
            scaleOut(tween(220, easing = CoverPlayMotion.EmphasizedAccelerate), targetScale = 0.55f, transformOrigin = corner) +
                    slideOutVertically(tween(220, easing = CoverPlayMotion.EmphasizedAccelerate)) { it / 3 } +
                    fadeOut(tween(150, delayMillis = 40, easing = LinearEasing))
        else
            scaleOut(tween(110, easing = CoverPlayMotion.EmphasizedAccelerate), targetScale = 0.8f, transformOrigin = corner) +
                    fadeOut(tween(90, easing = LinearEasing)),
    ) {
        Column(
            modifier = Modifier.padding(bottom = lift),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Menu pills (top item appears last so the stack grows out of the toggle).
            AnimatedVisibility(
                visible = menuOpen,
                enter = fadeIn(tween(120, delayMillis = 60)) + scaleIn(spring(0.7f, 600f), initialScale = 0.4f, transformOrigin = TransformOrigin(1f, 1f)) +
                        slideInVertically(spring(0.75f, 600f)) { it / 2 },
                exit = fadeOut(tween(80, easing = LinearEasing)) + scaleOut(tween(150, easing = CoverPlayMotion.EmphasizedAccelerate), targetScale = 0.4f, transformOrigin = TransformOrigin(1f, 1f)) +
                        slideOutVertically(tween(150, easing = CoverPlayMotion.EmphasizedAccelerate)) { it / 2 }
            ) {
                QuickPill(
                    label = "Pick a file",
                    container = surfaceTone,
                    ink = palette.textPrimary,
                    onClick = { expanded = false; picker.launch(arrayOf("video/*")) }
                ) {
                    Icon(painterResource(R.drawable.ic_open_video_custom), null, tint = palette.textPrimary, modifier = Modifier.size(22.dp))
                }
            }
            AnimatedVisibility(
                visible = menuOpen,
                enter = fadeIn(tween(120)) + scaleIn(spring(0.7f, 600f), initialScale = 0.4f, transformOrigin = TransformOrigin(1f, 1f)) +
                        slideInVertically(spring(0.75f, 600f)) { it / 2 },
                exit = fadeOut(tween(80, delayMillis = 30, easing = LinearEasing)) + scaleOut(tween(150, delayMillis = 30, easing = CoverPlayMotion.EmphasizedAccelerate), targetScale = 0.4f, transformOrigin = TransformOrigin(1f, 1f)) +
                        slideOutVertically(tween(150, delayMillis = 30, easing = CoverPlayMotion.EmphasizedAccelerate)) { it / 2 }
            ) {
                QuickPill(
                    label = if (rescanning) "Scanning" else "Rescan",
                    container = indicator,
                    ink = indicatorInk,
                    onClick = { if (!rescanning) onRescan(); expanded = false }
                ) {
                    Icon(
                        painterResource(R.drawable.ic_rescan_custom),
                        null,
                        tint = indicatorInk,
                        modifier = Modifier.size(22.dp).graphicsLayer { rotationZ = if (rescanning) angle else 0f }
                    )
                }
            }

            ToggleQuickButton(
                expanded = menuOpen,
                container = if (menuOpen) ui.accent else indicator,
                ink = if (menuOpen) ui.accent.onFill() else indicatorInk,
                onClick = { expanded = !expanded }
            )
        }
    }
}

@Composable
private fun ToggleQuickButton(expanded: Boolean, container: Color, ink: Color, onClick: () -> Unit) {
    val haptic = rememberCoverPlayHaptic()
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()

    // Rounded square when closed, circle when open; relaxes further while pressed.
    val corner by animateDpAsState(
        if (expanded || pressed) 28.dp else 20.dp, spring(0.7f, 700f), label = "toggleCorner"
    )
    val scale by animateFloatAsState(if (pressed) 0.92f else 1f, spring(0.6f, 900f), label = "toggleScale")
    val turn by animateFloatAsState(if (expanded) 135f else 0f, spring(0.65f, 500f), label = "toggleTurn")
    val fill by animateColorAsState(container, spring(1f, 1600f), label = "toggleFill")
    val shape = RoundedCornerShape(corner)

    Box(
        modifier = Modifier
            .size(56.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .shadow(10.dp, shape, clip = false, ambientColor = Color.Black.copy(alpha = 0.22f), spotColor = Color.Black.copy(alpha = 0.42f))
            .clip(shape)
            .background(fill)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = { haptic(); onClick() }),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painterResource(R.drawable.ic_plus_custom),
            if (expanded) "Close menu" else "Open menu",
            tint = ink,
            modifier = Modifier.size(26.dp).graphicsLayer { rotationZ = turn }
        )
    }
}

@Composable
private fun QuickPill(
    label: String,
    container: Color,
    ink: Color,
    onClick: () -> Unit,
    icon: @Composable () -> Unit,
) {
    val haptic = rememberCoverPlayHaptic()
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.94f else 1f, spring(0.6f, 900f), label = "pillScale")
    val shape = RoundedCornerShape(percent = 50)

    Row(
        modifier = Modifier
            .height(52.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale; transformOrigin = TransformOrigin(1f, 0.5f) }
            .shadow(8.dp, shape, clip = false, ambientColor = Color.Black.copy(alpha = 0.2f), spotColor = Color.Black.copy(alpha = 0.38f))
            .clip(shape)
            .background(container)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = { haptic(); onClick() })
            .padding(start = 18.dp, end = 22.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        icon()
        Spacer(Modifier.width(10.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = ink,
            maxLines = 1,
            overflow = TextOverflow.Clip,
            softWrap = false
        )
    }
}