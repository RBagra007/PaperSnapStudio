package com.papersnap.studio.core

import kotlin.math.hypot

/**
 * Pure-Kotlin quadratic Bezier smoothing for handwritten vector signatures.
 * Turns jagged touch points into fluid calligraphy curves usable on both
 * Android Canvas and Compose Path renderers.
 */
object SignatureSmoothing {

    /**
     * Subdivides a raw polyline stroke using midpoint quadratic Bezier interpolation.
     * Drops tiny duplicate touch samples within [minStep] normalized distance first.
     */
    fun smoothStroke(
        points: List<NormPoint>,
        minStep: Float = 0.004f,
        segmentsPerCurve: Int = 5
    ): List<NormPoint> {
        if (points.size <= 2) return points
        val filtered = ArrayList<NormPoint>(points.size)
        filtered.add(points.first())
        for (i in 1 until points.lastIndex) {
            val prev = filtered.last()
            val cur = points[i]
            if (hypot((cur.x - prev.x).toDouble(), (cur.y - prev.y).toDouble()) >= minStep) {
                filtered.add(cur)
            }
        }
        filtered.add(points.last())
        if (filtered.size <= 2) return filtered

        val out = ArrayList<NormPoint>(filtered.size * segmentsPerCurve)
        out.add(filtered.first())
        val steps = segmentsPerCurve.coerceIn(2, 12)

        for (i in 1 until filtered.lastIndex) {
            val p0 = if (i == 1) filtered[0] else midpoint(filtered[i - 1], filtered[i])
            val control = filtered[i]
            val p1 = midpoint(filtered[i], filtered[i + 1])
            for (s in 1..steps) {
                val t = s.toFloat() / steps
                val inv = 1f - t
                val x = inv * inv * p0.x + 2f * inv * t * control.x + t * t * p1.x
                val y = inv * inv * p0.y + 2f * inv * t * control.y + t * t * p1.y
                out.add(NormPoint(x.coerceIn(0f, 1f), y.coerceIn(0f, 1f)))
            }
        }
        out.add(filtered.last())
        return out
    }

    fun smoothAll(strokes: List<List<NormPoint>>): List<List<NormPoint>> =
        strokes.map { smoothStroke(it) }

    private fun midpoint(a: NormPoint, b: NormPoint): NormPoint =
        NormPoint((a.x + b.x) * 0.5f, (a.y + b.y) * 0.5f)
}
