package com.raman.CoverPlay.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/**
 * Continuous-curvature ("squircle") rounded rectangle, the signature silhouette of PixelPlayer's UI.
 * Same idea as iOS / Figma corner smoothing: the corner eases into the straight edge instead of meeting it
 * at an abrupt arc, so large radii look softer and more premium than [androidx.compose.foundation.shape.RoundedCornerShape].
 *
 * [smoothing] 0f = plain circular corner, 0.6f = Figma's "iOS" smoothing (default).
 * A radius that exceeds half the shortest side is clamped, so pills stay perfect pills.
 */
@Immutable
data class SmoothCornerShape(
    val topStart: Dp,
    val topEnd: Dp,
    val bottomEnd: Dp,
    val bottomStart: Dp,
    val smoothing: Float = 0.6f
) : Shape {

    constructor(radius: Dp, smoothing: Float = 0.6f) : this(radius, radius, radius, radius, smoothing)

    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return Outline.Rectangle(Rect(Offset.Zero, size))
        val budget = min(w, h) / 2f
        val rtl = layoutDirection == LayoutDirection.Rtl
        fun px(d: Dp) = with(density) { d.toPx() }.coerceIn(0f, budget)
        val tl = px(if (rtl) topEnd else topStart)
        val tr = px(if (rtl) topStart else topEnd)
        val br = px(if (rtl) bottomStart else bottomEnd)
        val bl = px(if (rtl) bottomEnd else bottomStart)
        if (tl == 0f && tr == 0f && br == 0f && bl == 0f) return Outline.Rectangle(Rect(Offset.Zero, size))

        // Clockwise from the top-right corner.
        val corners = arrayOf(
            corner(tr, smoothing, budget), corner(br, smoothing, budget),
            corner(bl, smoothing, budget), corner(tl, smoothing, budget)
        )
        val vx = floatArrayOf(w, w, 0f, 0f)
        val vy = floatArrayOf(0f, h, h, 0f)

        val path = Path()
        var first = true
        for (k in 0 until 4) {
            val cn = corners[k]
            fun pt(x: Float, y: Float): Offset {
                val (rx, ry) = when (k) {
                    0 -> x to y
                    1 -> -y to x
                    2 -> -x to -y
                    else -> y to -x
                }
                return Offset(vx[k] + rx, vy[k] + ry)
            }
            if (cn.r <= 0f) {
                val o = pt(0f, 0f)
                if (first) path.moveTo(o.x, o.y) else path.lineTo(o.x, o.y)
                first = false
                continue
            }
            val start = pt(-cn.p, 0f)
            if (first) path.moveTo(start.x, start.y) else path.lineTo(start.x, start.y)
            first = false

            val e1x = -cn.p + cn.a + cn.b + cn.c
            val e1y = cn.d
            val c1 = pt(-cn.p + cn.a, 0f)
            val c2 = pt(-cn.p + cn.a + cn.b, 0f)
            val e1 = pt(e1x, e1y)
            path.cubicTo(c1.x, c1.y, c2.x, c2.y, e1.x, e1.y)

            val theta0 = -90f + cn.alpha
            val cx = e1x - cn.r * cos(rad(theta0))
            val cy = e1y - cn.r * sin(rad(theta0))
            val ctr = pt(cx, cy)
            if (cn.arcMeasure > 0.01f) {
                path.arcTo(
                    Rect(ctr.x - cn.r, ctr.y - cn.r, ctr.x + cn.r, ctr.y + cn.r),
                    theta0 + 90f * k, cn.arcMeasure, false
                )
            }
            val e2x = e1x + cn.arcLen
            val e2y = e1y + cn.arcLen
            val d1 = pt(e2x + cn.d, e2y + cn.c)
            val d2 = pt(e2x + cn.d, e2y + cn.b + cn.c)
            val e3 = pt(e2x + cn.d, e2y + cn.a + cn.b + cn.c)
            path.cubicTo(d1.x, d1.y, d2.x, d2.y, e3.x, e3.y)
        }
        path.close()
        return Outline.Generic(path)
    }

    private class Corner(
        val r: Float, val p: Float, val a: Float, val b: Float, val c: Float, val d: Float,
        val arcLen: Float, val arcMeasure: Float, val alpha: Float
    )

    private fun rad(deg: Float) = Math.toRadians(deg.toDouble()).toFloat()

    private fun corner(r: Float, smoothing: Float, budget: Float): Corner {
        if (r <= 0f) return Corner(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f)
        var s = smoothing.coerceIn(0f, 1f)
        s = min(s, max(budget / r - 1f, 0f))
        val p = min((1f + s) * r, budget)
        val arcMeasure = 90f * (1f - s)
        val arcLen = sin(rad(arcMeasure / 2f)) * r * sqrt(2f)
        val alpha = (90f - arcMeasure) / 2f
        val p3p4 = r * tan(rad(alpha / 2f))
        val beta = 45f * s
        val c = p3p4 * cos(rad(beta))
        val d = c * tan(rad(beta))
        val b = (p - arcLen - c - d) / 3f
        val a = 2f * b
        return Corner(r, p, a, b, c, d, arcLen, arcMeasure, alpha)
    }
}
