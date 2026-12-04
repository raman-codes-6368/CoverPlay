package com.raman.CoverPlay.player

import android.content.Context
import com.raman.CoverPlay.ui.theme.SmoothCornerShape
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.view.TextureView
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.SeekParameters
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.sample
import com.raman.CoverPlay.formatDuration
import com.raman.CoverPlay.ui.theme.CoverPlayMaterialShapes
import com.raman.CoverPlay.ui.theme.LocalAppUiSettings
import com.raman.CoverPlay.ui.theme.SeekbarStyle
import com.raman.CoverPlay.ui.theme.SeekbarThumb
import com.raman.CoverPlay.ui.theme.onFill
import com.raman.CoverPlay.util.rememberCoverPlayHaptic
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

data class VideoChapter(val startMs: Long, val title: String)

object ChapterReader {
    fun read(context: Context, uri: Uri): List<VideoChapter> {
        val out = mutableListOf<VideoChapter>()
        runCatching {
            val pfd = context.contentResolver.openFileDescriptor(uri, "r") ?: return emptyList()
            ParcelFileDescriptor.AutoCloseInputStream(pfd).use { ins ->
                val ch = ins.channel
                val size = ch.size()
                val head = ByteBuffer.allocate(4)
                ch.read(head, 0)
                if ((head.get(0).toInt() and 0xFF) == 0x1A && (head.get(1).toInt() and 0xFF) == 0x45) {
                    readMkv(ch, size, out)
                } else {
                    readMp4(ch, size, out)
                }
            }
        }
        return out.filter { it.startMs >= 0L }.sortedBy { it.startMs }.distinctBy { it.startMs }
    }

    private fun readMp4(ch: FileChannel, size: Long, out: MutableList<VideoChapter>) {
        val moov = findBox(ch, 0L, size, "moov") ?: return
        val udta = findBox(ch, moov.first, moov.second, "udta") ?: return
        val chpl = findBox(ch, udta.first, udta.second, "chpl") ?: return
        var p = chpl.first + 8L
        val count = readBytes(ch, p, 1).get(0).toInt() and 0xFF
        p += 1
        repeat(count) {
            if (p + 9 > chpl.second) return
            val t = readBytes(ch, p, 8).getLong(0)
            p += 8
            val len = readBytes(ch, p, 1).get(0).toInt() and 0xFF
            p += 1
            val title = String(readBytes(ch, p, len).array(), Charsets.UTF_8)
            p += len
            out.add(VideoChapter(t / 10_000L, title))
        }
    }

    private fun findBox(ch: FileChannel, start: Long, end: Long, type: String): Pair<Long, Long>? {
        var p = start
        while (p + 8 <= end) {
            val hdr = readBytes(ch, p, 8)
            var sz = hdr.getInt(0).toLong() and 0xFFFFFFFFL
            val t = String(hdr.array(), 4, 4, Charsets.ISO_8859_1)
            var hs = 8
            if (sz == 1L) { sz = readBytes(ch, p + 8, 8).getLong(0); hs = 16 }
            else if (sz == 0L) sz = end - p
            if (sz < hs) return null
            if (t == type) return Pair(p + hs, minOf(p + sz, end))
            p += sz
        }
        return null
    }

    private fun readMkv(ch: FileChannel, size: Long, out: MutableList<VideoChapter>) {
        var p = 0L
        while (p < size) {
            val id = readVint(ch, p, true) ?: return
            val sz = readVint(ch, p + id[1], false) ?: return
            val ds = p + id[1] + sz[1]
            val de = if (sz[0] < 0) size else minOf(size, ds + sz[0])
            if (id[0] == 0x18538067L) { walkSegment(ch, ds, de, out); return }
            p = de
        }
    }

    private fun walkSegment(ch: FileChannel, s: Long, e: Long, out: MutableList<VideoChapter>) {
        var found = false
        children(ch, s, e) { id, ds, de ->
            if (!found && id == 0x1043A770L) {
                found = true
                children(ch, ds, de) { eid, eds, ede ->
                    if (eid == 0x45B9L) children(ch, eds, ede) { aid, ads, ade ->
                        if (aid == 0xB6L) parseAtom(ch, ads, ade, out)
                    }
                }
            }
        }
    }

    private fun parseAtom(ch: FileChannel, s: Long, e: Long, out: MutableList<VideoChapter>) {
        var startNs = -1L
        var title = ""
        children(ch, s, e) { id, ds, de ->
            when (id) {
                0x91L -> { startNs = readUInt(ch, ds, (de - ds).toInt()) }
                0x80L -> children(ch, ds, de) { cid, cds, cde ->
                    if (cid == 0x85L && title.isEmpty()) {
                        title = String(readBytes(ch, cds, (cde - cds).toInt().coerceIn(0, 200)).array(), Charsets.UTF_8)
                    }
                }
                0xB6L -> { parseAtom(ch, ds, de, out) }
                else -> {}
            }
        }
        if (startNs >= 0L) out.add(VideoChapter(startNs / 1_000_000L, title))
    }

    private fun children(ch: FileChannel, s: Long, e: Long, f: (id: Long, ds: Long, de: Long) -> Unit) {
        var p = s
        while (p < e) {
            val id = readVint(ch, p, true) ?: return
            val sz = readVint(ch, p + id[1], false) ?: return
            val ds = p + id[1] + sz[1]
            val de = if (sz[0] < 0) e else minOf(e, ds + sz[0])
            f(id[0], ds, de)
            if (de <= p) return
            p = de
        }
    }

    private fun readBytes(ch: FileChannel, pos: Long, n: Int): ByteBuffer {
        val b = ByteBuffer.allocate(maxOf(n, 1))
        var read = 0
        while (read < n) {
            val r = ch.read(b, pos + read)
            if (r <= 0) break
            read += r
        }
        return b
    }

    private fun readUInt(ch: FileChannel, pos: Long, n: Int): Long {
        val b = readBytes(ch, pos, n.coerceIn(1, 8))
        var v = 0L
        for (i in 0 until n.coerceIn(1, 8)) v = (v shl 8) or (b.get(i).toLong() and 0xFF)
        return v
    }

    private fun readVint(ch: FileChannel, pos: Long, keepMarker: Boolean): LongArray? {
        val first = readBytes(ch, pos, 1).get(0).toInt() and 0xFF
        if (first == 0) return null
        val len = Integer.numberOfLeadingZeros(first) - 24 + 1
        val b = readBytes(ch, pos, len)
        var v = if (keepMarker) first.toLong() else (first and ((1 shl (8 - len)) - 1)).toLong()
        for (i in 1 until len) v = (v shl 8) or (b.get(i).toLong() and 0xFF)
        if (!keepMarker && v == (1L shl (7 * len)) - 1L) v = -1L
        return longArrayOf(v, len.toLong())
    }
}

private val SeekbarHeight = 44.dp

/** Half the widest the handle ever gets (while dragging). The handle's travel is inset by this much so it never pokes out of the bar. */
private fun handleInset(thumb: SeekbarThumb) = when (thumb) {
    SeekbarThumb.CIRCLE -> 10.dp
    SeekbarThumb.BAR -> 4.dp
    SeekbarThumb.DIAMOND, SeekbarThumb.COOKIE -> 12.dp
}

/** Filled track segment with independent radii for its left and right ends (large outside, small next to the handle). */
private fun DrawScope.drawTrackSegment(color: Color, left: Float, right: Float, top: Float, h: Float, leftR: Float, rightR: Float) {
    val w = right - left
    if (w <= 0.5f) return
    val maxR = minOf(h / 2f, w / 2f)
    val lr = CornerRadius(minOf(leftR, maxR))
    val rr = CornerRadius(minOf(rightR, maxR))
    val path = Path().apply { addRoundRect(RoundRect(left, top, right, top + h, lr, rr, rr, lr)) }
    drawPath(path, color)
}

private fun buildWave(x0: Float, x1: Float, step: Float, y: (Float) -> Float): Path {
    val path = Path()
    var x = x0
    path.moveTo(x, y(x))
    if (x1 <= x0) { path.lineTo(x, y(x)); return path }
    while (x < x1) {
        x = minOf(x + step, x1)
        path.lineTo(x, y(x))
    }
    return path
}

/**
 * Material 3 Expressive seekbar.
 *
 * - The track is split around the handle with a gap on both sides: a thick active segment, then the handle,
 *   then the inactive segment. Segment ends next to the handle are tight, the outer ends fully round, and a
 *   stop-indicator dot marks the end of the inactive segment.
 * - The handle follows the "Handle" setting in every track style (Circle, Bar, Diamond, Cookie). It never
 *   leaves the bar: its travel is inset by its own half-width.
 * - Grabbing the handle drags it without a jump; touching the track elsewhere seeks to that point and keeps
 *   dragging. While scrubbing the handle swells, the track thickens and a preview (or a time bubble) rides above it.
 * - Playback position is eased between the player's 200ms ticks so the handle glides instead of stepping.
 */
@OptIn(UnstableApi::class)
@Composable
fun CoverPlaySeekbar(
    position: Long,
    duration: Long,
    videoUri: Uri? = null,
    bufferedPosition: Long = 0L,
    chapters: List<VideoChapter> = emptyList(),
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    onSeek: (Long) -> Unit = {},
    onDragStart: () -> Unit = {},
    onDragEnd: () -> Unit = {},
    isPlaying: Boolean = false,
    onSurface: Boolean = false,
    styleOverride: SeekbarStyle? = null,
    thumbOverride: SeekbarThumb? = null,
    interactive: Boolean = true,
    modifier: Modifier = Modifier
) {
    val settings = LocalAppUiSettings.current
    val accent = settings.accent
    val ink = if (onSurface) settings.palette.textPrimary else Color.White
    val haptic = rememberCoverPlayHaptic(HapticFeedbackType.TextHandleMove)
    val density = androidx.compose.ui.platform.LocalDensity.current

    val seekStyle = styleOverride ?: settings.seekbarStyle
    val seekThumb = thumbOverride ?: settings.seekbarThumb
    val handleShape: Shape? = when (seekThumb) {
        SeekbarThumb.COOKIE -> CoverPlayMaterialShapes.cookie9()
        SeekbarThumb.DIAMOND -> CoverPlayMaterialShapes.diamond()
        else -> null
    }

    var isDragging by remember { mutableStateOf(false) }
    var widthPx by remember { mutableIntStateOf(1) }
    var dragFraction by remember { mutableFloatStateOf(0f) }

    val playFraction = if (duration > 0) (position.toFloat() / duration.toFloat()).coerceIn(0f, 1f) else 0f
    val bufferedFraction = if (duration > 0) (bufferedPosition.toFloat() / duration.toFloat()).coerceIn(0f, 1f) else 0f
    val fraction = if (isDragging) dragFraction else playFraction
    val marks = remember(chapters, duration) { chapters.filter { it.startMs > 0L && it.startMs < duration } }

    // The player reports its position every ~200ms. Ease between reports so the handle glides; while
    // scrubbing, follow the finger exactly (snap) so letting go never snaps backwards.
    val smoothFraction = remember { Animatable(playFraction) }
    LaunchedEffect(playFraction, isDragging) {
        if (isDragging) smoothFraction.snapTo(playFraction)
        else smoothFraction.animateTo(playFraction, tween(if (isPlaying) 240 else 140, easing = LinearEasing))
    }

    val hpPx = with(density) { handleInset(seekThumb).toPx() }
    val hpState by rememberUpdatedState(hpPx)
    val curOnValueChange by rememberUpdatedState(onValueChange)
    val curOnValueChangeFinished by rememberUpdatedState(onValueChangeFinished)
    val curOnSeek by rememberUpdatedState(onSeek)
    val curOnDragStart by rememberUpdatedState(onDragStart)
    val curOnDragEnd by rememberUpdatedState(onDragEnd)

    val trackHeight by animateDpAsState(
        when (seekStyle) {
            // Slim tracks so the handle reads clearly: Thin 3dp, Line 6dp, Bold 12dp, waves 5dp.
            SeekbarStyle.THIN -> 3.dp
            SeekbarStyle.FLAT -> 6.dp
            SeekbarStyle.THICK -> 12.dp
            SeekbarStyle.SQUIGGLY, SeekbarStyle.WAVY -> 5.dp
            SeekbarStyle.DOTTED -> 4.dp
        },
        spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMedium), label = "trackH"
    )
    val dragAnim = animateFloatAsState(
        if (isDragging) 1f else 0f,
        spring(dampingRatio = 0.62f, stiffness = 420f), label = "drag"
    )

    val wavyTrack = seekStyle == SeekbarStyle.WAVY || seekStyle == SeekbarStyle.SQUIGGLY
    val waveAmp by animateFloatAsState(
        targetValue = if (isPlaying && !isDragging && wavyTrack) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 140f), label = "waveAmp"
    )
    val wavePhase = remember { mutableFloatStateOf(0f) }
    val waving = waveAmp > 0.01f
    LaunchedEffect(waving) {
        if (waving) {
            var last = 0L
            val twoPi = 2f * PI.toFloat()
            while (true) {
                withFrameNanos { now ->
                    if (last != 0L) {
                        wavePhase.floatValue = (wavePhase.floatValue + (now - last) / 1_000_000_000f * twoPi * 0.8f) % twoPi
                    }
                    last = now
                }
            }
        }
    }

    val targetMs = (fraction * duration).toLong().coerceIn(0L, maxOf(0L, duration))
    val chapterIdx = marks.indexOfLast { it.startMs <= targetMs }
    LaunchedEffect(chapterIdx, isDragging) { if (isDragging && marks.isNotEmpty()) haptic() }
    val chapterTitle = if (marks.isEmpty()) null else
        (chapters.lastOrNull { it.startMs <= targetMs }?.title?.takeIf { it.isNotBlank() })

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(SeekbarHeight)
            .onSizeChanged { widthPx = it.width }
            .semantics {
                contentDescription = "Seek bar"
                progressBarRangeInfo = ProgressBarRangeInfo(fraction, 0f..1f)
            }
            .pointerInput(duration, interactive) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    // Preview tiles (settings pickers) are not draggable and must let taps through.
                    if (!interactive || duration <= 0L) return@awaitEachGesture
                    down.consume()

                    val w = widthPx.coerceAtLeast(1)
                    val hp = hpState
                    val travel = (w - 2f * hp).coerceAtLeast(1f)
                    val shown = if (isDragging) dragFraction else smoothFraction.value
                    val handleX = hp + shown * travel
                    // Grab the handle itself: keep the finger's offset so nothing jumps.
                    // Touch anywhere else: seek there and carry on dragging from that point.
                    val grabOffset = if (abs(down.position.x - handleX) <= 28.dp.toPx()) down.position.x - handleX else 0f
                    fun fractionAt(x: Float) = ((x - grabOffset - hp) / travel).coerceIn(0f, 1f)

                    isDragging = true
                    curOnDragStart()
                    dragFraction = fractionAt(down.position.x)
                    var lastSeekMs = (dragFraction * duration).toLong()
                    curOnValueChange(lastSeekMs.toFloat())
                    curOnSeek(lastSeekMs)

                    var finished = false
                    while (!finished) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id }
                        if (change == null) break
                        change.consume()
                        val f = fractionAt(change.position.x)
                        dragFraction = f
                        val ms = (f * duration).toLong()
                        curOnValueChange(ms.toFloat())
                        if (!change.pressed) {
                            curOnSeek(ms)
                            finished = true
                        } else if (abs(ms - lastSeekMs) > 40L) {
                            curOnSeek(ms)
                            lastSeekMs = ms
                        }
                    }
                    // Commit the scrub whether the finger lifted or the gesture was cancelled.
                    curOnValueChangeFinished()
                    isDragging = false
                    curOnDragEnd()
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.fillMaxWidth().height(SeekbarHeight)) {
            val totalW = size.width
            val cy = size.height / 2f
            val hp = hpState
            val travel = (totalW - 2f * hp).coerceAtLeast(1f)
            val drag = dragAnim.value
            val shownFraction = if (isDragging) dragFraction else smoothFraction.value
            val hx = hp + shownFraction * travel
            val trackH = trackHeight.toPx()
            val top = cy - trackH / 2f
            val capR = trackH / 2f
            val outerR = capR
            val innerR = minOf(2.dp.toPx() + 1.dp.toPx() * drag, outerR)

            // Handle geometry. Short bar, a clearly visible circle, and bigger Diamond / Cookie shapes;
            // every handle grows a little while it is pressed.
            val barW = (4f - 1f * drag).dp.toPx()
            val barH = (22f + 6f * drag).dp.toPx()
            val circleD = (16f + 4f * drag).dp.toPx()
            val shapeS = (20f + 4f * drag).dp.toPx()
            val halfExtent = when (seekThumb) {
                SeekbarThumb.CIRCLE -> circleD / 2f
                SeekbarThumb.BAR -> barW / 2f
                SeekbarThumb.DIAMOND, SeekbarThumb.COOKIE -> shapeS / 2f
            }
            val gap = halfExtent + (6f - 2f * drag).dp.toPx()
            val activeEnd = hx - gap
            val inactiveStart = hx + gap
            // Body is theme coloured: bright accent for progress, a tonal accent for the rest.
            val inactiveColor = accent.copy(alpha = 0.30f)
            val bufferedColor = accent.copy(alpha = 0.50f)
            // White over video; the theme accent on in-app surfaces, where white would vanish on light backgrounds.
            val headColor = if (onSurface) accent else Color.White
            val bufferedX = hp + bufferedFraction * travel

            when (seekStyle) {
                SeekbarStyle.DOTTED -> {
                    val dr = (2.4f + 0.8f * drag).dp.toPx()
                    val step = 11.dp.toPx()
                    var dx = dr
                    while (dx <= totalW - dr + 0.5f) {
                        if (abs(dx - hx) >= gap) {
                            val c = when {
                                dx < hx -> accent
                                dx <= bufferedX -> bufferedColor
                                else -> inactiveColor
                            }
                            drawCircle(c, dr, Offset(dx, cy))
                        }
                        dx += step
                    }
                }

                SeekbarStyle.SQUIGGLY, SeekbarStyle.WAVY -> {
                    val squiggly = seekStyle == SeekbarStyle.SQUIGGLY
                    val waveLen = (if (squiggly) 32f else 30f).dp.toPx()
                    val k = 2f * PI.toFloat() / waveLen
                    val ampPx = waveAmp * 2.6.dp.toPx()
                    val phase = wavePhase.floatValue
                    val taper = 18.dp.toPx()
                    val fade = waveLen * 1.5f
                    val step = 2.dp.toPx()
                    val stroke = Stroke(width = trackH, cap = StrokeCap.Round, join = StrokeJoin.Round)

                    // Active wave: eases to a flat line where it meets the gap.
                    val a0 = capR
                    val a1 = activeEnd - capR
                    if (a1 >= a0) {
                        val wave = buildWave(a0, a1, step) { x ->
                            val edge = minOf((x - a0) / taper, (a1 - x) / taper).coerceIn(0f, 1f)
                            cy + ampPx * edge * sin(k * x - phase)
                        }
                        drawPath(wave, accent, style = stroke)
                    }

                    // Inactive part: a flat groove for Wavy, a fading ripple for Squiggly.
                    val i0 = inactiveStart + capR
                    val i1 = totalW - capR
                    if (i1 >= i0) {
                        if (squiggly) {
                            val wave = buildWave(i0, i1, step) { x ->
                                val coeff = ((hx + fade / 2f - x) / fade).coerceIn(0f, 1f)
                                cy + ampPx * coeff * sin(k * x - phase)
                            }
                            drawPath(wave, accent.copy(alpha = 0.32f), style = stroke)
                        } else {
                            drawTrackSegment(inactiveColor, inactiveStart, totalW, top, trackH, innerR, outerR)
                            if (bufferedX > inactiveStart) {
                                drawTrackSegment(bufferedColor, inactiveStart, bufferedX, top, trackH, innerR, outerR)
                            }
                        }
                    }
                }

                else -> {
                    drawTrackSegment(accent, 0f, activeEnd, top, trackH, outerR, innerR)
                    drawTrackSegment(inactiveColor, inactiveStart, totalW, top, trackH, innerR, outerR)
                    if (bufferedX > inactiveStart) {
                        drawTrackSegment(bufferedColor, inactiveStart, bufferedX, top, trackH, innerR, outerR)
                    }
                }
            }

            // Chapter marks.
            marks.forEachIndexed { i, ch ->
                val x = hp + travel * (ch.startMs.toFloat() / duration.toFloat())
                if (abs(x - hx) < gap) return@forEachIndexed
                val near = drag > 0.01f && i == chapterIdx
                val r = (1.8f + 0.8f * drag + if (near) 1.2f * drag else 0f).dp.toPx()
                drawCircle(Color.Black.copy(alpha = 0.35f), r + 1.dp.toPx(), Offset(x, cy))
                drawCircle(if (near) accent else ink.copy(alpha = if (x <= hx) 1f else 0.85f), r, Offset(x, cy))
            }

            // Hairline halo so the head stays visible over bright frames and next to the track.
            val halo = Color.Black.copy(alpha = if (onSurface) 0.10f else 0.28f)
            val haloPx = 1.dp.toPx()
            when (seekThumb) {
                SeekbarThumb.CIRCLE -> {
                    drawCircle(halo, circleD / 2f + haloPx, Offset(hx, cy))
                    drawCircle(headColor, circleD / 2f, Offset(hx, cy))
                }
                SeekbarThumb.BAR -> {
                    drawRoundRect(halo, Offset(hx - barW / 2f - haloPx, cy - barH / 2f - haloPx), Size(barW + 2f * haloPx, barH + 2f * haloPx), CornerRadius(barW / 2f + haloPx))
                    drawRoundRect(headColor, Offset(hx - barW / 2f, cy - barH / 2f), Size(barW, barH), CornerRadius(barW / 2f))
                }
                SeekbarThumb.DIAMOND, SeekbarThumb.COOKIE -> {
                    if (handleShape != null) {
                        val roll = hx / (shapeS / 2f) * (180f / PI.toFloat())
                        val pivot = Offset(shapeS / 2f, shapeS / 2f)
                        val outline = handleShape.createOutline(Size(shapeS, shapeS), layoutDirection, this)
                        val haloS = shapeS + 2f * haloPx
                        val haloOutline = handleShape.createOutline(Size(haloS, haloS), layoutDirection, this)
                        translate(left = hx - haloS / 2f, top = cy - haloS / 2f) {
                            rotate(roll, Offset(haloS / 2f, haloS / 2f)) { drawOutline(haloOutline, halo) }
                        }
                        translate(left = hx - shapeS / 2f, top = cy - shapeS / 2f) {
                            rotate(roll, pivot) { drawOutline(outline, headColor) }
                        }
                    }
                }
            }
        }

        // Plain, non-bouncy easing: a spring here overshoots and makes the card flicker in and out.
        val canPreviewVideo = videoUri != null && videoUri.scheme?.lowercase() in setOf("file", "content", "http", "https")
        var previewEverShown by remember { mutableStateOf(false) }
        LaunchedEffect(isDragging) { if (isDragging) previewEverShown = true }
        val previewAlpha by animateFloatAsState(
            if (isDragging) 1f else 0f,
            tween(if (isDragging) 110 else 140, easing = FastOutSlowInEasing), label = "pvA"
        )
        val previewY by animateDpAsState(
            if (isDragging) -(SeekbarHeight + 6.dp) else -(SeekbarHeight - 2.dp),
            tween(140, easing = FastOutSlowInEasing), label = "pvY"
        )
        // The preview player is created on the first scrub and then kept (hidden) for the lifetime of the
        // seekbar, so later scrubs show a frame immediately instead of rebuilding a decoder every time.
        if (previewAlpha > 0.01f || (canPreviewVideo && previewEverShown)) {
            val cardW = if (canPreviewVideo) 144.dp else 60.dp
            val cardH = if (canPreviewVideo) 81.dp else 30.dp
            val cardShape: Shape = if (canPreviewVideo) RectangleShape else RoundedCornerShape(15.dp)
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .offset {
                        val travel = (widthPx - 2f * hpState).coerceAtLeast(1f)
                        val cx = hpState + fraction * travel
                        IntOffset(
                            x = (cx - cardW.toPx() / 2f).toInt()
                                .coerceIn(0, (widthPx - cardW.toPx()).toInt().coerceAtLeast(0)),
                            y = previewY.roundToPx()
                        )
                    }
                    .graphicsLayer {
                        alpha = previewAlpha.coerceIn(0f, 1f)
                        val sc = 0.94f + 0.06f * previewAlpha.coerceIn(0f, 1f)
                        scaleX = sc; scaleY = sc
                        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 1f)
                    }
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    if (canPreviewVideo && videoUri != null) {
                        Box(
                            modifier = Modifier
                                .size(cardW, cardH)
                                .clip(cardShape)
                                .background(Color.Black)
                        ) {
                            CoverPlaySeekPreviewFrame(videoUri, targetMs, cardW, cardH, isDragging)
                            Box(
                                Modifier.fillMaxWidth().height(cardH / 2).align(Alignment.BottomCenter)
                                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.65f))))
                            )
                            Text(
                                formatDuration(targetMs),
                                color = Color.White,
                                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 4.dp),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum")
                            )
                        }
                    } else {
                        // No video to preview (e.g. the settings demo): an M3E value indicator bubble instead.
                        Box(
                            modifier = Modifier
                                .size(cardW, cardH)
                                .clip(cardShape)
                                .background(accent),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                formatDuration(targetMs),
                                color = accent.onFill(),
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum")
                            )
                        }
                    }
                    if (chapterTitle != null) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            chapterTitle,
                            color = accent.onFill(),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier
                                .widthIn(max = cardW + 40.dp)
                                .clip(SmoothCornerShape(8.dp))
                                .background(accent)
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(UnstableApi::class, FlowPreview::class)
@Composable
private fun CoverPlaySeekPreviewFrame(videoUri: Uri, targetMs: Long, w: androidx.compose.ui.unit.Dp, h: androidx.compose.ui.unit.Dp, active: Boolean) {
    val context = LocalContext.current
    var aspect by remember { mutableFloatStateOf(16f / 9f) }
    val player = remember(videoUri) {
        // Video only: no audio/text renderers to wait for, so the first frame arrives faster.
        val selector = DefaultTrackSelector(context).apply {
            parameters = buildUponParameters()
                .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, true)
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                .build()
        }
        ExoPlayer.Builder(context, DefaultRenderersFactory(context).setEnableDecoderFallback(true))
            .setTrackSelector(selector)
            .build().apply {
                volume = 0f
                setSeekParameters(SeekParameters.CLOSEST_SYNC)
                setMediaItem(MediaItem.fromUri(videoUri))
                playWhenReady = false
                prepare()
            }
    }
    DisposableEffect(player) {
        val l = object : Player.Listener {
            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (videoSize.width > 0 && videoSize.height > 0) {
                    aspect = videoSize.width * videoSize.pixelWidthHeightRatio / videoSize.height
                }
            }
        }
        player.addListener(l)
        onDispose { player.removeListener(l); player.release() }
    }
    // Seek the preview at most ~12 times a second; hammering it with every pixel of finger travel stalls
    // the decoder and makes the frame stutter and lag behind the handle.
    val latestTarget by rememberUpdatedState(targetMs)
    val isActive by rememberUpdatedState(active)
    LaunchedEffect(player) {
        player.seekTo(latestTarget)
        snapshotFlow { latestTarget }
            .sample(80)
            .collect { if (isActive) player.seekTo(it) }
    }
    // Settle on the exact final position when the finger stops moving.
    LaunchedEffect(targetMs, active) { if (active) { kotlinx.coroutines.delay(90); player.seekTo(targetMs) } }

    val cardA = w.value / h.value
    val dw = if (aspect >= cardA) h * aspect else w
    val dh = if (aspect >= cardA) h else w / aspect
    Box(Modifier.fillMaxSize().clipToBounds(), contentAlignment = Alignment.Center) {
        AndroidView(
            factory = { ctx -> TextureView(ctx).also { player.setVideoTextureView(it) } },
            modifier = Modifier.requiredSize(dw, dh)
        )
    }
}