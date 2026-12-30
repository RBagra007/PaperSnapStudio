package com.papersnap.studio.core

import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

data class WarpResult(
    val pixels: IntArray,
    val width: Int,
    val height: Int
)

data class QuadDetectionResult(
    val quad: List<PointD>,
    val confidence: Float,
    val foundDocument: Boolean
)

object GeometryProcessor {

    /** Default 4% inset quadrilateral ordered clockwise: TL, TR, BR, BL. */
    fun defaultQuad(width: Double, height: Double): List<PointD> {
        val ix = width * 0.04
        val iy = height * 0.04
        return listOf(
            PointD(ix, iy),
            PointD(width - ix, iy),
            PointD(width - ix, height - iy),
            PointD(ix, height - iy)
        )
    }

    /** Exact full-frame quadrilateral (no crop). */
    fun fullFrameQuad(width: Double, height: Double): List<PointD> = listOf(
        PointD(0.0, 0.0),
        PointD(width, 0.0),
        PointD(width, height),
        PointD(0.0, height)
    )

    /** Convenience wrapper returning only the 4 ordered corners. */
    fun suggestDocumentQuad(pixels: IntArray, width: Int, height: Int): List<PointD> =
        detectDocumentQuad(pixels, width, height).quad

    /**
     * Detects a tilted 4-corner document quadrilateral from ARGB pixels using a multi-strategy
     * pure-Kotlin pipeline:
     * separable Gaussian blur -> Sobel gradient field -> noise-suppressed Sobel contour +
     * dual-polarity Otsu/shifted connected-component contours -> convex hull & max-area quad ->
     * IRLS directional gradient edge-line fitting & corner intersection -> multi-signal scoring.
     */
    fun detectDocumentQuad(
        pixels: IntArray,
        width: Int,
        height: Int,
        sensitivity: Int = 50
    ): QuadDetectionResult {
        if (width < 24 || height < 24 || pixels.size < width * height) {
            return QuadDetectionResult(defaultQuad(width.toDouble(), height.toDouble()), 0f, false)
        }
        val gray = ByteArray(width * height)
        for (i in 0 until width * height) {
            val argb = pixels[i]
            val r = (argb ushr 16) and 0xFF
            val g = (argb ushr 8) and 0xFF
            val b = argb and 0xFF
            gray[i] = ((77 * r + 150 * g + 29 * b) ushr 8).toByte()
        }
        return detectDocumentQuadFromLuma(gray, width, height, sensitivity = sensitivity)
    }

    /**
     * Reusable scratch buffers for real-time CameraX edge detection so per-frame analysis
     * avoids repeated ByteArray/FloatArray/IntArray allocations and GC stalls.
     */
    class QuadDetectionWorkspace {
        internal var capacity: Int = 0
        internal var blurTemp: IntArray = IntArray(0)
        internal var smoothed: ByteArray = ByteArray(0)
        internal var gxArr: FloatArray = FloatArray(0)
        internal var gyArr: FloatArray = FloatArray(0)
        internal var mags: FloatArray = FloatArray(0)
        internal val hist: IntArray = IntArray(256)
        internal var maskCapacity: Int = 0
        internal var mask: BooleanArray = BooleanArray(0)
        internal var visited: BooleanArray = BooleanArray(0)
        internal var queue: IntArray = IntArray(0)

        internal fun ensure(total: Int) {
            if (capacity < total) {
                blurTemp = IntArray(total)
                smoothed = ByteArray(total)
                gxArr = FloatArray(total)
                gyArr = FloatArray(total)
                mags = FloatArray(total)
                capacity = total
            }
            hist.fill(0)
        }

        internal fun ensureMask(mTotal: Int) {
            if (maskCapacity < mTotal) {
                mask = BooleanArray(mTotal)
                visited = BooleanArray(mTotal)
                queue = IntArray(mTotal)
                maskCapacity = mTotal
            } else {
                mask.fill(false, 0, mTotal)
                visited.fill(false, 0, mTotal)
            }
        }
    }

    /**
     * Fast direct Y-plane / grayscale detector suitable for real-time CameraX ImageAnalysis
     * and still-photo corner initialization. Pass a thread-local [workspace] to avoid per-frame GC.
     * [sensitivity] (`0..100`, default `50`) tunes Sobel/Otsu/confidence thresholds so white
     * documents on light backgrounds can be caught more aggressively when needed.
     */
    fun detectDocumentQuadFromLuma(
        luma: ByteArray,
        width: Int,
        height: Int,
        workspace: QuadDetectionWorkspace? = null,
        sensitivity: Int = 50
    ): QuadDetectionResult {
        if (width < 24 || height < 24 || luma.size < width * height) {
            return QuadDetectionResult(defaultQuad(width.toDouble(), height.toDouble()), 0f, false)
        }

        val total = width * height
        workspace?.ensure(total)
        val smoothed = gaussianBlur5x5Separable(luma, width, height, workspace)
        val gxArr = workspace?.gxArr ?: FloatArray(total)
        val gyArr = workspace?.gyArr ?: FloatArray(total)
        val mags = workspace?.mags ?: FloatArray(total)

        val border = max(2, min(width, height) / 60)
        var sumMag = 0.0
        var countMag = 0
        val hist = workspace?.hist ?: IntArray(256)

        for (y in border until height - border) {
            val row = y * width
            for (x in border until width - border) {
                val tl = smoothed[row - width + x - 1].toInt() and 0xFF
                val tc = smoothed[row - width + x].toInt() and 0xFF
                val tr = smoothed[row - width + x + 1].toInt() and 0xFF
                val ml = smoothed[row + x - 1].toInt() and 0xFF
                val mc = smoothed[row + x].toInt() and 0xFF
                val mr = smoothed[row + x + 1].toInt() and 0xFF
                val bl = smoothed[row + width + x - 1].toInt() and 0xFF
                val bc = smoothed[row + width + x].toInt() and 0xFF
                val br = smoothed[row + width + x + 1].toInt() and 0xFF

                val gx = (-tl + tr - 2 * ml + 2 * mr - bl + br).toFloat()
                val gy = (-tl - 2 * tc - tr + bl + 2 * bc + br).toFloat()
                val mag = sqrt(gx * gx + gy * gy)
                val idx = row + x
                gxArr[idx] = gx
                gyArr[idx] = gy
                mags[idx] = mag
                sumMag += mag
                countMag++
                hist[mc]++
            }
        }

        if (countMag < 100) {
            return QuadDetectionResult(defaultQuad(width.toDouble(), height.toDouble()), 0f, false)
        }

        val meanMag = sumMag / countMag
        var sumSqMag = 0.0
        for (y in border until height - border) {
            val row = y * width
            for (x in border until width - border) {
                val d = mags[row + x] - meanMag
                sumSqMag += d * d
            }
        }
        val stdMag = sqrt(sumSqMag / countMag)

        // Bail early on completely flat/uniform frames
        if (stdMag < 6.0 && meanMag < 8.0) {
            return QuadDetectionResult(defaultQuad(width.toDouble(), height.toDouble()), 0f, false)
        }

        val candidates = ArrayList<List<PointD>>(10)

        // Strategy 1 & 2: Noise-suppressed Sobel outer boundary scans (strong + sensitive tiers)
        val sensFactor = (1.0 - ((sensitivity.coerceIn(0, 100) - 50) / 100.0) * 0.55).coerceIn(0.68, 1.32)
        val strongThresh = max(30.0, (meanMag + 1.60 * stdMag) * sensFactor)
        val softThresh = max(18.0, (meanMag + 1.05 * stdMag) * sensFactor)
        extractSupportedSobelQuad(mags, width, height, border, strongThresh, minNeighbors = 2)?.let {
            candidates.add(it)
        }
        extractSupportedSobelQuad(mags, width, height, border, softThresh, minNeighbors = 2)?.let {
            candidates.add(it)
        }

        // Strategy 3..6: Dual-polarity Otsu + shadow-tolerant shifted luminance connected components
        val otsu = computeOtsuThreshold(hist, countMag)
        val minSep = (0.20 * sensFactor).coerceIn(0.11, 0.28)
        if (otsu.separability >= minSep) {
            val maskLong = 150
            val maskScale = max(1, max(width, height) / maskLong)
            val mw = width / maskScale
            val mh = height / maskScale
            if (mw >= 20 && mh >= 20) {
                val tMain = otsu.threshold
                // Bright document on darker desk (plus slightly relaxed threshold for corner shadows)
                extractComponentQuad(smoothed, width, height, mw, mh, maskScale, tMain, keepBright = true, workspace = workspace)?.let {
                    candidates.add(it)
                }
                val shiftedBright = (tMain - max(10, (otsu.lumaStd * 0.35).roundToInt())).coerceIn(12, 240)
                if (abs(shiftedBright - tMain) >= 8) {
                    extractComponentQuad(smoothed, width, height, mw, mh, maskScale, shiftedBright, keepBright = true, workspace = workspace)?.let {
                        candidates.add(it)
                    }
                }
                // Dark document/ID card on lighter background
                extractComponentQuad(smoothed, width, height, mw, mh, maskScale, tMain, keepBright = false, workspace = workspace)?.let {
                    candidates.add(it)
                }
                val shiftedDark = (tMain + max(10, (otsu.lumaStd * 0.35).roundToInt())).coerceIn(15, 243)
                if (abs(shiftedDark - tMain) >= 8) {
                    extractComponentQuad(smoothed, width, height, mw, mh, maskScale, shiftedDark, keepBright = false, workspace = workspace)?.let {
                        candidates.add(it)
                    }
                }
            }
        }

        if (candidates.isEmpty()) {
            return QuadDetectionResult(defaultQuad(width.toDouble(), height.toDouble()), 0f, false)
        }

        val edgeFloor = max(14.0, (meanMag + 0.55 * stdMag) * sensFactor).toFloat()
        var bestQuad: List<PointD>? = null
        var bestScore = Double.NEGATIVE_INFINITY
        var bestConfidence = 0f

        for (raw in candidates) {
            if (!isAcceptableCandidateQuad(raw, width, height)) continue
            val rawEval = scoreQuadCandidate(raw, smoothed, gxArr, gyArr, mags, width, height, border, edgeFloor)
            if (rawEval.score > bestScore) {
                bestScore = rawEval.score
                bestQuad = raw
                bestConfidence = rawEval.confidence
            }

            // Refine each side by IRLS fitting to directional Sobel peaks, reconstructing rounded/occluded corners
            val refined = refineQuadWithGradients(raw, smoothed, gxArr, gyArr, mags, width, height, edgeFloor)
            if (refined != null && isAcceptableCandidateQuad(refined, width, height)) {
                val refEval = scoreQuadCandidate(refined, smoothed, gxArr, gyArr, mags, width, height, border, edgeFloor)
                if (refEval.score >= rawEval.score - 0.02 && refEval.score > bestScore) {
                    bestScore = refEval.score
                    bestQuad = refined
                    bestConfidence = refEval.confidence
                }
            }
        }

        val minScore = (0.36 * sensFactor).coerceIn(0.24, 0.45)
        val minConfidence = (0.28f * sensFactor.toFloat()).coerceIn(0.16f, 0.36f)
        val winner = bestQuad
        if (winner == null || bestScore < minScore || bestConfidence < minConfidence) {
            return QuadDetectionResult(defaultQuad(width.toDouble(), height.toDouble()), 0f, false)
        }

        val clamped = orderCornersClockwise(winner).map {
            PointD(it.x.coerceIn(0.0, width.toDouble()), it.y.coerceIn(0.0, height.toDouble()))
        }
        return QuadDetectionResult(clamped, bestConfidence.coerceIn(0.28f, 1.0f), true)
    }

    /** Computes average movement distance between two quads (used for auto-capture stability). */
    fun averageCornerDelta(a: List<PointD>, b: List<PointD>): Double {
        if (a.size != 4 || b.size != 4) return Double.MAX_VALUE
        var total = 0.0
        for (i in 0 until 4) {
            total += hypot(a[i].x - b[i].x, a[i].y - b[i].y)
        }
        return total / 4.0
    }

    /**
     * Frame-rate-independent exponential smoothing for live normalized camera quads.
     * Applies stronger damping to tiny sub-pixel jitter so steady documents feel locked in place,
     * while snapping cleanly when [target] jumps beyond [snapThreshold].
     */
    fun smoothQuad(
        prev: List<PointD>,
        target: List<PointD>,
        deltaSeconds: Double = 1.0 / 60.0,
        responsiveness: Double = 14.0,
        deadzoneDelta: Double = 0.0045,
        snapThreshold: Double = 0.22
    ): List<PointD> {
        if (prev.size != 4 || target.size != 4) return target
        val avgDelta = averageCornerDelta(prev, target)
        if (avgDelta >= snapThreshold) return target

        val dt = deltaSeconds.coerceIn(1.0 / 240.0, 0.12)
        val baseAlpha = 1.0 - exp(-responsiveness * dt)
        val gain = when {
            avgDelta < deadzoneDelta -> 0.24
            avgDelta < deadzoneDelta * 3.0 -> {
                val t = (avgDelta - deadzoneDelta) / (deadzoneDelta * 2.0)
                0.24 + 0.76 * t
            }
            else -> 1.0 + ((avgDelta - deadzoneDelta * 3.0) * 3.0).coerceAtMost(0.6)
        }
        val alpha = (baseAlpha * gain).coerceIn(0.05, 0.92)
        return List(4) { i ->
            PointD(
                prev[i].x + (target[i].x - prev[i].x) * alpha,
                prev[i].y + (target[i].y - prev[i].y) * alpha
            )
        }
    }

    /**
     * Maps a normalized `(0..1, 0..1)` point from a rotated camera analysis buffer
     * `(srcW x srcH)` into a `PreviewView.ScaleType.FILL_CENTER` canvas `(viewW x viewH)`.
     */
    fun mapNormalizedFillCenter(
        pt: PointD,
        srcW: Int,
        srcH: Int,
        viewW: Float,
        viewH: Float,
        mirrorX: Boolean = false
    ): Pair<Float, Float> {
        val nx = (if (mirrorX) 1.0 - pt.x else pt.x).toFloat()
        val ny = pt.y.toFloat()
        if (srcW <= 0 || srcH <= 0 || viewW <= 0f || viewH <= 0f) {
            return (nx * viewW) to (ny * viewH)
        }
        val srcAspect = srcW.toFloat() / srcH.toFloat()
        val viewAspect = viewW / viewH
        return if (srcAspect > viewAspect) {
            val scaledW = viewH * srcAspect
            val offsetX = (scaledW - viewW) * 0.5f
            (nx * scaledW - offsetX) to (ny * viewH)
        } else {
            val scaledH = viewW / srcAspect
            val offsetY = (scaledH - viewH) * 0.5f
            (nx * viewW) to (ny * scaledH - offsetY)
        }
    }

    /**
     * Moves both endpoints of edge [edgeIndex] (0=top, 1=right, 2=bottom, 3=left) by `(dx, dy)`
     * clamped inside `[0..maxW] x [0..maxH]`.
     */
    fun moveEdge(
        quad: List<PointD>,
        edgeIndex: Int,
        dx: Double,
        dy: Double,
        maxW: Double,
        maxH: Double
    ): List<PointD> {
        if (quad.size != 4) return quad
        val i0 = edgeIndex.mod(4)
        val i1 = (edgeIndex + 1).mod(4)
        val next = quad.toMutableList()
        next[i0] = PointD((quad[i0].x + dx).coerceIn(0.0, maxW), (quad[i0].y + dy).coerceIn(0.0, maxH))
        next[i1] = PointD((quad[i1].x + dx).coerceIn(0.0, maxW), (quad[i1].y + dy).coerceIn(0.0, maxH))
        return next
    }

    /** Rotates a 4-point quad clockwise by 90 degrees inside a `(srcW x srcH)` frame. */
    fun rotateQuad90Clockwise(quad: List<PointD>, srcW: Double, srcH: Double): List<PointD> {
        if (quad.size != 4) return quad
        val rotated = quad.map { pt -> PointD(srcH - pt.y, pt.x) }
        return orderCornersClockwise(rotated)
    }

    private data class OtsuStats(
        val threshold: Int,
        val separability: Double,
        val lumaStd: Double
    )

    private data class QuadScore(
        val score: Double,
        val confidence: Float
    )

    /** Fast separable 5-tap Gaussian blur (`[1, 4, 6, 4, 1] / 16`) for noise/grain suppression. */
    private fun gaussianBlur5x5Separable(
        src: ByteArray,
        width: Int,
        height: Int,
        workspace: QuadDetectionWorkspace? = null
    ): ByteArray {
        val temp = workspace?.blurTemp ?: IntArray(width * height)
        val dst = workspace?.smoothed ?: ByteArray(width * height)
        for (y in 0 until height) {
            val row = y * width
            for (x in 0 until width) {
                val p0 = src[row + (x - 2).coerceIn(0, width - 1)].toInt() and 0xFF
                val p1 = src[row + (x - 1).coerceIn(0, width - 1)].toInt() and 0xFF
                val p2 = src[row + x].toInt() and 0xFF
                val p3 = src[row + (x + 1).coerceIn(0, width - 1)].toInt() and 0xFF
                val p4 = src[row + (x + 2).coerceIn(0, width - 1)].toInt() and 0xFF
                temp[row + x] = p0 + (p1 shl 2) + p2 * 6 + (p3 shl 2) + p4
            }
        }
        for (y in 0 until height) {
            val r0 = (y - 2).coerceIn(0, height - 1) * width
            val r1 = (y - 1).coerceIn(0, height - 1) * width
            val r2 = y * width
            val r3 = (y + 1).coerceIn(0, height - 1) * width
            val r4 = (y + 2).coerceIn(0, height - 1) * width
            for (x in 0 until width) {
                val v = temp[r0 + x] + (temp[r1 + x] shl 2) + temp[r2 + x] * 6 + (temp[r3 + x] shl 2) + temp[r4 + x]
                dst[r2 + x] = ((v + 128) ushr 8).coerceIn(0, 255).toByte()
            }
        }
        return dst
    }

    private fun computeOtsuThreshold(hist: IntArray, total: Int): OtsuStats {
        var sumAll = 0.0
        for (i in 0..255) {
            sumAll += i.toDouble() * hist[i]
        }
        val meanAll = sumAll / total
        var varTotal = 0.0
        for (i in 0..255) {
            val d = i - meanAll
            varTotal += d * d * hist[i]
        }
        if (varTotal < 1e-6) return OtsuStats(128, 0.0, 0.0)

        var wBg = 0
        var sumBg = 0.0
        var maxVar = -1.0
        var bestT = 128
        for (t in 0..254) {
            wBg += hist[t]
            if (wBg == 0) continue
            val wFg = total - wBg
            if (wFg == 0) break
            sumBg += t.toDouble() * hist[t]
            val mBg = sumBg / wBg
            val mFg = (sumAll - sumBg) / wFg
            val between = wBg.toDouble() * wFg.toDouble() * (mBg - mFg) * (mBg - mFg)
            if (between > maxVar) {
                maxVar = between
                bestT = t
            }
        }
        val varBetweenNormalized = maxVar / (total.toDouble() * total.toDouble())
        val totalVariance = varTotal / total.toDouble()
        val sep = if (totalVariance > 1e-6) (varBetweenNormalized / totalVariance).coerceIn(0.0, 1.0) else 0.0
        return OtsuStats(bestT, sep, sqrt(totalVariance))
    }

    /**
     * Scans rows and columns from outside in, accepting only edge pixels supported by neighboring
     * edge pixels so stray specks or dust never pull the convex hull outward.
     */
    private fun extractSupportedSobelQuad(
        mags: FloatArray,
        width: Int,
        height: Int,
        border: Int,
        threshold: Double,
        minNeighbors: Int
    ): List<PointD>? {
        val t = threshold.toFloat()
        val nFloor = t * 0.72f
        val edgePoints = ArrayList<PointD>(512)
        val step = if (max(width, height) > 280) 2 else 1

        fun isSupported(x: Int, y: Int): Boolean {
            if (mags[y * width + x] < t) return false
            var count = 0
            val y0 = max(border, y - 1)
            val y1 = min(height - border - 1, y + 1)
            val x0 = max(border, x - 1)
            val x1 = min(width - border - 1, x + 1)
            for (yy in y0..y1) {
                val r = yy * width
                for (xx in x0..x1) {
                    if (xx == x && yy == y) continue
                    if (mags[r + xx] >= nFloor) {
                        count++
                        if (count >= minNeighbors) return true
                    }
                }
            }
            return false
        }

        var y = border
        while (y < height - border) {
            var firstX = -1
            var lastX = -1
            var x = border
            while (x < width - border) {
                if (isSupported(x, y)) {
                    firstX = x
                    break
                }
                x += step
            }
            if (firstX != -1) {
                x = width - border - 1
                while (x >= firstX) {
                    if (isSupported(x, y)) {
                        lastX = x
                        break
                    }
                    x -= step
                }
                edgePoints.add(PointD(firstX.toDouble(), y.toDouble()))
                if (lastX > firstX) {
                    edgePoints.add(PointD(lastX.toDouble(), y.toDouble()))
                }
            }
            y += step
        }

        var x = border
        while (x < width - border) {
            var firstY = -1
            var lastY = -1
            var yy = border
            while (yy < height - border) {
                if (isSupported(x, yy)) {
                    firstY = yy
                    break
                }
                yy += step
            }
            if (firstY != -1) {
                yy = height - border - 1
                while (yy >= firstY) {
                    if (isSupported(x, yy)) {
                        lastY = yy
                        break
                    }
                    yy -= step
                }
                edgePoints.add(PointD(x.toDouble(), firstY.toDouble()))
                if (lastY > firstY) {
                    edgePoints.add(PointD(x.toDouble(), lastY.toDouble()))
                }
            }
            x += step
        }

        return hullToQuad(edgePoints)
    }

    /**
     * Finds the largest non-background connected component at luminance threshold [threshold]
     * and extracts its outer contour convex hull -> max-area quad. Completely ignores interior
     * text, tables, logos, and detached background clutter.
     */
    private fun extractComponentQuad(
        smoothed: ByteArray,
        width: Int,
        height: Int,
        mw: Int,
        mh: Int,
        maskScale: Int,
        threshold: Int,
        keepBright: Boolean,
        workspace: QuadDetectionWorkspace? = null
    ): List<PointD>? {
        val mTotal = mw * mh
        workspace?.ensureMask(mTotal)
        val mask = workspace?.mask ?: BooleanArray(mTotal)
        var fgCount = 0
        val half = maskScale / 2
        for (my in 0 until mh) {
            val sy = (my * maskScale + half).coerceIn(0, height - 1)
            val sRow = sy * width
            val mRow = my * mw
            for (mx in 0 until mw) {
                val sx = (mx * maskScale + half).coerceIn(0, width - 1)
                val v = smoothed[sRow + sx].toInt() and 0xFF
                val hit = if (keepBright) v >= threshold else v < threshold
                if (hit) {
                    mask[mRow + mx] = true
                    fgCount++
                }
            }
        }
        val fgRatio = fgCount.toDouble() / mTotal
        if (fgRatio < 0.08 || fgRatio > 0.90) return null

        val visited = workspace?.visited ?: BooleanArray(mTotal)
        val queue = workspace?.queue ?: IntArray(mTotal)
        val borderPerimeter = 2 * (mw + mh) - 4

        var bestArea = 0
        var bestComponentIdxs: IntArray? = null
        var bestLen = 0
        val minArea = (mTotal * 0.09).toInt()
        val maxArea = (mTotal * 0.92).toInt()

        for (i in 0 until mTotal) {
            if (!mask[i] || visited[i]) continue
            var head = 0
            var tail = 0
            queue[tail++] = i
            visited[i] = true
            var borderHits = 0

            while (head < tail) {
                val curr = queue[head++]
                val cy = curr / mw
                val cx = curr - cy * mw
                if (cx == 0 || cy == 0 || cx == mw - 1 || cy == mh - 1) {
                    borderHits++
                }
                if (cx > 0) {
                    val ni = curr - 1
                    if (mask[ni] && !visited[ni]) {
                        visited[ni] = true
                        queue[tail++] = ni
                    }
                }
                if (cx + 1 < mw) {
                    val ni = curr + 1
                    if (mask[ni] && !visited[ni]) {
                        visited[ni] = true
                        queue[tail++] = ni
                    }
                }
                if (cy > 0) {
                    val ni = curr - mw
                    if (mask[ni] && !visited[ni]) {
                        visited[ni] = true
                        queue[tail++] = ni
                    }
                }
                if (cy + 1 < mh) {
                    val ni = curr + mw
                    if (mask[ni] && !visited[ni]) {
                        visited[ni] = true
                        queue[tail++] = ni
                    }
                }
            }

            if (tail < minArea || tail > maxArea) continue
            // Reject background regions that wrap around most of the frame border
            if (borderHits.toDouble() / borderPerimeter > 0.62) continue

            if (tail > bestArea) {
                bestArea = tail
                bestLen = tail
                bestComponentIdxs = queue.copyOf(tail)
            }
        }

        val comp = bestComponentIdxs ?: return null
        val inBest = BooleanArray(mTotal)
        for (k in 0 until bestLen) {
            inBest[comp[k]] = true
        }

        val contour = ArrayList<PointD>(bestLen / 4 + 32)
        val scaleX = width.toDouble() / mw.toDouble()
        val scaleY = height.toDouble() / mh.toDouble()
        for (k in 0 until bestLen) {
            val idx = comp[k]
            val cy = idx / mw
            val cx = idx - cy * mw
            val isBoundary = cx == 0 || cy == 0 || cx == mw - 1 || cy == mh - 1 ||
                !inBest[idx - 1] || !inBest[idx + 1] || !inBest[idx - mw] || !inBest[idx + mw]
            if (isBoundary) {
                contour.add(PointD((cx + 0.5) * scaleX, (cy + 0.5) * scaleY))
            }
        }

        return hullToQuad(contour)
    }

    private fun hullToQuad(points: List<PointD>): List<PointD>? {
        if (points.size < 12) return null
        val hull = convexHull(points)
        if (hull.size < 4) return null
        val raw = findMaxAreaQuad(hull) ?: return null
        return orderCornersClockwise(raw)
    }

    private fun isAcceptableCandidateQuad(quad: List<PointD>, width: Int, height: Int): Boolean {
        if (!isValidConvexQuad(quad)) return false
        val frameArea = width.toDouble() * height.toDouble()
        val areaRatio = polygonArea(quad) / frameArea
        return areaRatio in 0.10..0.985 && hasReasonableAngles(quad)
    }

    /**
     * Refines each of the 4 quad sides by finding directional Sobel gradient peaks along inward/outward
     * normals (avoiding corner ends), fitting a robust IRLS line, and intersecting adjacent lines to
     * recover crisp tilted corners even with rounded cards or partial corner occlusion.
     */
    private fun refineQuadWithGradients(
        quad: List<PointD>,
        smoothed: ByteArray,
        gxArr: FloatArray,
        gyArr: FloatArray,
        mags: FloatArray,
        width: Int,
        height: Int,
        edgeFloor: Float
    ): List<PointD>? {
        val ordered = orderCornersClockwise(quad)
        // Determine dominant interior polarity (bright sheet = +1, dark sheet = -1)
        val cx = ordered.sumOf { it.x } / 4.0
        val cy = ordered.sumOf { it.y } / 4.0
        var polarityVote = 0.0
        for (i in 0 until 4) {
            val a = ordered[i]
            val b = ordered[(i + 1) % 4]
            val mx = (a.x + b.x) * 0.5
            val my = (a.y + b.y) * 0.5
            val ex = b.x - a.x
            val ey = b.y - a.y
            val len = hypot(ex, ey)
            if (len < 12.0) return null
            var nx = -ey / len
            var ny = ex / len
            if (nx * (cx - mx) + ny * (cy - my) < 0.0) {
                nx = -nx; ny = -ny
            }
            val inLum = sampleBilinearLuma(smoothed, width, height, mx + nx * 4.0, my + ny * 4.0)
            val outLum = sampleBilinearLuma(smoothed, width, height, mx - nx * 4.0, my - ny * 4.0)
            polarityVote += (inLum - outLum)
        }
        val expectedSign = if (polarityVote >= 0.0) 1.0 else -1.0

        val lineOrigins = Array(4) { PointD(0.0, 0.0) }
        val lineDirs = Array(4) { PointD(0.0, 0.0) }
        val sampleCount = 26

        for (i in 0 until 4) {
            val a = ordered[i]
            val b = ordered[(i + 1) % 4]
            val ex = b.x - a.x
            val ey = b.y - a.y
            val len = hypot(ex, ey)
            if (len < 18.0) return null
            val tx = ex / len
            val ty = ey / len
            var nx = -ty
            var ny = tx
            if (nx * (cx - a.x) + ny * (cy - a.y) < 0.0) {
                nx = -nx; ny = -ny
            }

            val searchR = (len * 0.065).coerceIn(4.0, 12.0).roundToInt()
            val obsS = ArrayList<Double>(sampleCount)
            val obsD = ArrayList<Double>(sampleCount)
            val obsW = ArrayList<Double>(sampleCount)

            for (k in 0 until sampleCount) {
                val u = 0.11 + (0.78 * k) / (sampleCount - 1)
                val bx = a.x + ex * u
                val by = a.y + ey * u

                var bestD = 0.0
                var bestPeak = edgeFloor * 0.85f
                for (d in -searchR..searchR) {
                    val sx = (bx + nx * d).roundToInt()
                    val sy = (by + ny * d).roundToInt()
                    if (sx < 1 || sx >= width - 1 || sy < 1 || sy >= height - 1) continue
                    val idx = sy * width + sx
                    val directional = ((gxArr[idx] * nx + gyArr[idx] * ny) * expectedSign).toFloat()
                    // Slightly favor smaller displacements to avoid jumping to adjacent text borders
                    val distPenalty = 1.0f - (abs(d).toFloat() / (searchR + 2f)) * 0.18f
                    val score = directional * distPenalty
                    if (score > bestPeak && mags[idx] >= edgeFloor * 0.75f) {
                        bestPeak = score
                        bestD = d.toDouble()
                    }
                }
                if (bestPeak > edgeFloor * 0.85f) {
                    obsS.add((u - 0.5) * len)
                    obsD.add(bestD)
                    obsW.add(bestPeak.toDouble())
                }
            }

            if (obsS.size >= 8) {
                val fitted = fitRobustLinearOffset(obsS, obsD, obsW)
                val midX = (a.x + b.x) * 0.5
                val midY = (a.y + b.y) * 0.5
                val slope = fitted.first.coerceIn(-0.28, 0.28)
                val intercept = fitted.second
                lineOrigins[i] = PointD(midX + nx * intercept, midY + ny * intercept)
                val dx = tx + nx * slope
                val dy = ty + ny * slope
                val dLen = hypot(dx, dy)
                lineDirs[i] = PointD(dx / dLen, dy / dLen)
            } else {
                // Keep original side if insufficient strong edge evidence
                lineOrigins[i] = a
                lineDirs[i] = PointD(tx, ty)
            }
        }

        val refined = ArrayList<PointD>(4)
        for (i in 0 until 4) {
            val prev = (i + 3) % 4
            val hit = intersectLines(lineOrigins[prev], lineDirs[prev], lineOrigins[i], lineDirs[i]) ?: return null
            val maxShift = max(width, height) * 0.14
            if (hypot(hit.x - ordered[i].x, hit.y - ordered[i].y) > maxShift) return null
            refined.add(
                PointD(
                    hit.x.coerceIn(0.0, width.toDouble()),
                    hit.y.coerceIn(0.0, height.toDouble())
                )
            )
        }

        val origArea = polygonArea(ordered)
        val refArea = polygonArea(refined)
        if (origArea < 1.0 || refArea / origArea !in 0.65..1.45) return null
        return orderCornersClockwise(refined)
    }

    /**
     * Weighted IRLS linear fit for `d = slope * s + intercept` in local edge coordinates.
     * Down-weights outliers (e.g. a thumb covering part of an edge or a rounded corner).
     */
    private fun fitRobustLinearOffset(s: List<Double>, d: List<Double>, initW: List<Double>): Pair<Double, Double> {
        val n = s.size
        val weights = DoubleArray(n) { initW[it] }
        var slope = 0.0
        var intercept = 0.0

        for (iter in 0 until 3) {
            var sw = 0.0
            var ss = 0.0
            var sd = 0.0
            for (i in 0 until n) {
                val w = weights[i]
                sw += w
                ss += w * s[i]
                sd += w * d[i]
            }
            if (sw < 1e-6) break
            val meanS = ss / sw
            val meanD = sd / sw
            var num = 0.0
            var den = 0.0
            for (i in 0 until n) {
                val ds = s[i] - meanS
                num += weights[i] * ds * (d[i] - meanD)
                den += weights[i] * ds * ds
            }
            slope = if (abs(den) > 1e-6) num / den else 0.0
            intercept = meanD - slope * meanS

            // Huber-style reweighting for outlier rejection
            val delta = 1.6
            for (i in 0 until n) {
                val resid = abs(d[i] - (slope * s[i] + intercept))
                weights[i] = if (resid <= delta) initW[i] else initW[i] * (delta / resid)
            }
        }
        return slope to intercept
    }

    private fun intersectLines(p1: PointD, d1: PointD, p2: PointD, d2: PointD): PointD? {
        val det = d1.x * d2.y - d1.y * d2.x
        if (abs(det) < 1e-5) return null
        val rx = p2.x - p1.x
        val ry = p2.y - p1.y
        val t = (rx * d2.y - ry * d2.x) / det
        return PointD(p1.x + t * d1.x, p1.y + t * d1.y)
    }

    /**
     * Scores a candidate quad by 4-side directional gradient support, weakest-side integrity,
     * consistent inside/outside luminance polarity, area ratio, and border-hug penalty.
     */
    private fun scoreQuadCandidate(
        quad: List<PointD>,
        smoothed: ByteArray,
        gxArr: FloatArray,
        gyArr: FloatArray,
        mags: FloatArray,
        width: Int,
        height: Int,
        border: Int,
        edgeFloor: Float
    ): QuadScore {
        val ordered = orderCornersClockwise(quad)
        val cx = ordered.sumOf { it.x } / 4.0
        val cy = ordered.sumOf { it.y } / 4.0
        val samplesPerSide = 22
        val sideSupports = DoubleArray(4)
        val sideContrasts = DoubleArray(4)
        var posPolaritySides = 0
        var negPolaritySides = 0
        var borderHugSamples = 0
        var totalSamples = 0

        for (i in 0 until 4) {
            val a = ordered[i]
            val b = ordered[(i + 1) % 4]
            val ex = b.x - a.x
            val ey = b.y - a.y
            val len = hypot(ex, ey)
            if (len < 12.0) return QuadScore(0.0, 0f)
            var nx = -ey / len
            var ny = ex / len
            if (nx * (cx - a.x) + ny * (cy - a.y) < 0.0) {
                nx = -nx; ny = -ny
            }

            var hits = 0.0
            var contrastSum = 0.0
            var validContrast = 0
            for (k in 0 until samplesPerSide) {
                val u = 0.08 + (0.84 * k) / (samplesPerSide - 1)
                val px = a.x + ex * u
                val py = a.y + ey * u
                totalSamples++
                if (px <= border + 2 || px >= width - border - 2 || py <= border + 2 || py >= height - border - 2) {
                    borderHugSamples++
                }

                var bestLocalGrad = 0f
                for (d in -2..2) {
                    val sx = (px + nx * d).roundToInt()
                    val sy = (py + ny * d).roundToInt()
                    if (sx < 1 || sx >= width - 1 || sy < 1 || sy >= height - 1) continue
                    val idx = sy * width + sx
                    val dirGrad = abs(gxArr[idx] * nx + gyArr[idx] * ny).toFloat()
                    if (dirGrad > bestLocalGrad && mags[idx] >= edgeFloor * 0.72f) {
                        bestLocalGrad = dirGrad
                    }
                }
                if (bestLocalGrad >= edgeFloor * 0.85f) {
                    hits += 1.0
                } else if (bestLocalGrad >= edgeFloor * 0.55f) {
                    hits += 0.45
                }

                val ix = px + nx * 4.0
                val iy = py + ny * 4.0
                val ox = px - nx * 4.0
                val oy = py - ny * 4.0
                if (ix in 1.0..(width - 2).toDouble() && iy in 1.0..(height - 2).toDouble() &&
                    ox in 1.0..(width - 2).toDouble() && oy in 1.0..(height - 2).toDouble()
                ) {
                    val inL = sampleBilinearLuma(smoothed, width, height, ix, iy)
                    val outL = sampleBilinearLuma(smoothed, width, height, ox, oy)
                    contrastSum += (inL - outL)
                    validContrast++
                }
            }
            sideSupports[i] = hits / samplesPerSide
            val meanContrast = if (validContrast > 0) contrastSum / validContrast else 0.0
            sideContrasts[i] = meanContrast
            if (meanContrast >= 6.0) posPolaritySides++
            if (meanContrast <= -6.0) negPolaritySides++
        }

        val avgSupport = sideSupports.average()
        val minSupport = sideSupports.minOrNull() ?: 0.0
        val samePolarityCount = max(posPolaritySides, negPolaritySides)
        val polarityConsistency = samePolarityCount / 4.0
        val avgAbsContrast = sideContrasts.sumOf { abs(it) } / 4.0
        val contrastScore = (avgAbsContrast / 55.0).coerceIn(0.0, 1.0)

        val frameArea = width.toDouble() * height.toDouble()
        val areaRatio = polygonArea(ordered) / frameArea
        val areaScore = when {
            areaRatio < 0.10 -> 0.0
            areaRatio < 0.18 -> (areaRatio - 0.10) / 0.08 * 0.65
            areaRatio <= 0.88 -> 0.65 + ((areaRatio - 0.18) / 0.70) * 0.35
            areaRatio <= 0.96 -> 1.0 - ((areaRatio - 0.88) / 0.08) * 0.35
            else -> 0.25
        }

        val borderHugRatio = if (totalSamples > 0) borderHugSamples.toDouble() / totalSamples else 1.0
        val borderPenalty = if (borderHugRatio > 0.68) (borderHugRatio - 0.68) * 1.4 else 0.0

        val rawScore = (
            avgSupport * 0.38 +
                minSupport * 0.22 +
                polarityConsistency * 0.18 +
                contrastScore * 0.12 +
                areaScore * 0.10
            ) - borderPenalty

        // Require all sides to carry some genuine boundary evidence so random desk edges don't lock
        val weakSidePenalty = if (minSupport < 0.22) 0.35 else 0.0
        val finalScore = (rawScore - weakSidePenalty).coerceIn(0.0, 1.0)
        val confidence = ((avgSupport * 0.50 + minSupport * 0.25 + contrastScore * 0.15 + areaScore * 0.10) - borderPenalty * 0.5)
            .coerceIn(0.0, 1.0)
            .toFloat()
        return QuadScore(finalScore, confidence)
    }

    private fun sampleBilinearLuma(buf: ByteArray, width: Int, height: Int, x: Double, y: Double): Double {
        val cx = x.coerceIn(0.0, (width - 1).toDouble())
        val cy = y.coerceIn(0.0, (height - 1).toDouble())
        val x0 = floor(cx).toInt()
        val y0 = floor(cy).toInt()
        val x1 = min(x0 + 1, width - 1)
        val y1 = min(y0 + 1, height - 1)
        val dx = cx - x0
        val dy = cy - y0
        val c00 = buf[y0 * width + x0].toInt() and 0xFF
        val c10 = buf[y0 * width + x1].toInt() and 0xFF
        val c01 = buf[y1 * width + x0].toInt() and 0xFF
        val c11 = buf[y1 * width + x1].toInt() and 0xFF
        val top = c00 * (1.0 - dx) + c10 * dx
        val bot = c01 * (1.0 - dx) + c11 * dx
        return top * (1.0 - dy) + bot * dy
    }

    /** Andrew's monotone chain convex hull (returns vertices in CCW order). */
    internal fun convexHull(points: List<PointD>): List<PointD> {
        if (points.size <= 3) return points
        val sorted = points.sortedWith(compareBy<PointD> { it.x }.thenBy { it.y })
        val lower = mutableListOf<PointD>()
        for (p in sorted) {
            while (lower.size >= 2 && cross(lower[lower.size - 2], lower.last(), p) <= 0.0) {
                lower.removeAt(lower.lastIndex)
            }
            lower.add(p)
        }
        val upper = mutableListOf<PointD>()
        for (i in sorted.lastIndex downTo 0) {
            val p = sorted[i]
            while (upper.size >= 2 && cross(upper[upper.size - 2], upper.last(), p) <= 0.0) {
                upper.removeAt(upper.lastIndex)
            }
            upper.add(p)
        }
        lower.removeAt(lower.lastIndex)
        upper.removeAt(upper.lastIndex)
        return simplifyHull(lower + upper, maxPoints = 32)
    }

    private fun simplifyHull(hull: List<PointD>, maxPoints: Int): List<PointD> {
        if (hull.size <= maxPoints) return hull
        val out = hull.toMutableList()
        while (out.size > maxPoints) {
            var removeIdx = 0
            var smallestContrib = Double.MAX_VALUE
            for (i in out.indices) {
                val prev = out[(i - 1 + out.size) % out.size]
                val curr = out[i]
                val next = out[(i + 1) % out.size]
                val area = abs(cross(prev, curr, next))
                if (area < smallestContrib) {
                    smallestContrib = area
                    removeIdx = i
                }
            }
            out.removeAt(removeIdx)
        }
        return out
    }

    private fun findMaxAreaQuad(hull: List<PointD>): List<PointD>? {
        val n = hull.size
        if (n < 4) return null
        if (n == 4) return hull

        var bestArea = -1.0
        var bestQuad: List<PointD>? = null
        // O(n^3) rotating-calipers style: fix i, k; sweep best j in (i,k) and best l in (k,i+n)
        for (i in 0 until n) {
            var j = (i + 1) % n
            for (k in i + 2 until n) {
                val pI = hull[i]
                val pK = hull[k]
                while ((j + 1) % n != k && abs(cross(pI, hull[(j + 1) % n], pK)) >= abs(cross(pI, hull[j], pK))) {
                    j = (j + 1) % n
                }
                var bestL = (k + 1) % n
                var bestRight = -1.0
                var l = (k + 1) % n
                while (l != i) {
                    val rightArea = abs(cross(pK, hull[l], pI))
                    if (rightArea > bestRight) {
                        bestRight = rightArea
                        bestL = l
                    }
                    l = (l + 1) % n
                }
                val totalArea = abs(cross(pI, hull[j], pK)) + bestRight
                if (totalArea > bestArea) {
                    bestArea = totalArea
                    bestQuad = listOf(pI, hull[j], pK, hull[bestL])
                }
            }
        }
        return bestQuad
    }

    fun orderCornersClockwise(points: List<PointD>): List<PointD> {
        if (points.size != 4) return points
        val cx = points.sumOf { it.x } / 4.0
        val cy = points.sumOf { it.y } / 4.0
        val byAngle = points.sortedBy { kotlin.math.atan2(it.y - cy, it.x - cx) }
        // Rotate so the top-left corner (smallest x + y) is index 0
        val tlIdx = byAngle.indices.minByOrNull { byAngle[it].x + byAngle[it].y } ?: 0
        return List(4) { byAngle[(tlIdx + it) % 4] }
    }

    private fun polygonArea(quad: List<PointD>): Double {
        var sum = 0.0
        for (i in quad.indices) {
            val a = quad[i]
            val b = quad[(i + 1) % quad.size]
            sum += a.x * b.y - b.x * a.y
        }
        return abs(sum) * 0.5
    }

    private fun hasReasonableAngles(quad: List<PointD>): Boolean {
        for (i in 0 until 4) {
            val prev = quad[(i + 3) % 4]
            val curr = quad[i]
            val next = quad[(i + 1) % 4]
            val v1x = prev.x - curr.x
            val v1y = prev.y - curr.y
            val v2x = next.x - curr.x
            val v2y = next.y - curr.y
            val len1 = hypot(v1x, v1y)
            val len2 = hypot(v2x, v2y)
            if (len1 < 1e-4 || len2 < 1e-4) return false
            val cosTheta = ((v1x * v2x + v1y * v2y) / (len1 * len2)).coerceIn(-1.0, 1.0)
            val deg = Math.toDegrees(acos(cosTheta))
            if (deg < 35.0 || deg > 150.0) return false
        }
        return true
    }

    private fun cross(o: PointD, a: PointD, b: PointD): Double =
        (a.x - o.x) * (b.y - o.y) - (a.y - o.y) * (b.x - o.x)

    /** Returns true when [quad] is a strictly convex, non-degenerate 4-point polygon. */
    fun isValidConvexQuad(quad: List<PointD>): Boolean {
        if (quad.size != 4) return false
        var sign = 0.0
        for (i in 0 until 4) {
            val a = quad[i]
            val b = quad[(i + 1) % 4]
            val c = quad[(i + 2) % 4]
            val cr = (b.x - a.x) * (c.y - b.y) - (b.y - a.y) * (c.x - b.x)
            if (abs(cr) < 1e-4) return false
            if (sign == 0.0) {
                sign = cr
            } else if ((sign > 0 && cr < 0) || (sign < 0 && cr > 0)) {
                return false
            }
        }
        val (w, h) = computeRectifiedDimensions(quad, maxSide = Int.MAX_VALUE)
        return w >= 16 && h >= 16
    }

    /**
     * Solves the 8x8 linear system for the projective homography matrix H mapping
     * each destination point [dst]`[i]` to source point [src]`[i]`.
     */
    fun solveHomography(dst: List<PointD>, src: List<PointD>): DoubleArray {
        require(dst.size == 4 && src.size == 4) { "Homography requires exactly 4 point pairs" }

        val matrix = Array(8) { DoubleArray(9) }
        for (i in 0 until 4) {
            val x = dst[i].x
            val y = dst[i].y
            val u = src[i].x
            val v = src[i].y

            val r0 = matrix[i * 2]
            r0[0] = x; r0[1] = y; r0[2] = 1.0
            r0[6] = -u * x; r0[7] = -u * y; r0[8] = u

            val r1 = matrix[i * 2 + 1]
            r1[3] = x; r1[4] = y; r1[5] = 1.0
            r1[6] = -v * x; r1[7] = -v * y; r1[8] = v
        }

        for (col in 0 until 8) {
            var pivot = col
            for (row in col + 1 until 8) {
                if (abs(matrix[row][col]) > abs(matrix[pivot][col])) {
                    pivot = row
                }
            }
            if (abs(matrix[pivot][col]) < 1e-10) {
                throw IllegalArgumentException("Invalid corner geometry")
            }
            if (pivot != col) {
                val tmp = matrix[col]
                matrix[col] = matrix[pivot]
                matrix[pivot] = tmp
            }

            val diag = matrix[col][col]
            for (j in col until 9) {
                matrix[col][j] /= diag
            }
            for (row in 0 until 8) {
                if (row == col) continue
                val factor = matrix[row][col]
                for (j in col until 9) {
                    matrix[row][j] -= factor * matrix[col][j]
                }
            }
        }

        return DoubleArray(8) { matrix[it][8] }
    }

    /**
     * Uses the longer opposite edge weighted against average edge length to avoid
     * shrinking or stretching text on steeply tilted captures.
     */
    fun computeRectifiedDimensions(quad: List<PointD>, maxSide: Int = 2200): Pair<Int, Int> {
        val topW = hypot(quad[1].x - quad[0].x, quad[1].y - quad[0].y)
        val botW = hypot(quad[2].x - quad[3].x, quad[2].y - quad[3].y)
        val leftH = hypot(quad[3].x - quad[0].x, quad[3].y - quad[0].y)
        val rightH = hypot(quad[2].x - quad[1].x, quad[2].y - quad[1].y)

        val estW = max(topW, botW) * 0.7 + ((topW + botW) * 0.5) * 0.3
        val estH = max(leftH, rightH) * 0.7 + ((leftH + rightH) * 0.5) * 0.3
        val longest = max(estW, estH).coerceAtLeast(1.0)
        val scale = if (longest > maxSide) maxSide / longest else 1.0

        val outW = max(1, (estW * scale).roundToInt())
        val outH = max(1, (estH * scale).roundToInt())
        return outW to outH
    }

    fun perspectiveWarpPixels(
        srcPixels: IntArray,
        srcWidth: Int,
        srcHeight: Int,
        quad: List<PointD>,
        maxSide: Int = 2200
    ): WarpResult {
        require(isValidConvexQuad(quad)) { "Corners must form a convex quadrilateral" }
        require(srcWidth >= 2 && srcHeight >= 2 && srcPixels.size >= srcWidth * srcHeight) {
            "Invalid source image buffer"
        }

        val ordered = orderCornersClockwise(quad)
        val (outW, outH) = computeRectifiedDimensions(ordered, maxSide)
        val dstCorners = listOf(
            PointD(0.0, 0.0),
            PointD((outW - 1).toDouble(), 0.0),
            PointD((outW - 1).toDouble(), (outH - 1).toDouble()),
            PointD(0.0, (outH - 1).toDouble())
        )
        val h = solveHomography(dstCorners, ordered)
        val a = h[0]; val b = h[1]; val c = h[2]
        val d = h[3]; val e = h[4]; val f = h[5]
        val g = h[6]; val k = h[7]

        val outPixels = IntArray(outW * outH)
        val maxX = (srcWidth - 1).toDouble()
        val maxY = (srcHeight - 1).toDouble()

        for (y in 0 until outH) {
            val rowOffset = y * outW
            for (x in 0 until outW) {
                val den = g * x + k * y + 1.0
                if (abs(den) < 1e-9) {
                    outPixels[rowOffset + x] = 0xFFFFFFFF.toInt()
                    continue
                }
                val u = ((a * x + b * y + c) / den).coerceIn(0.0, maxX)
                val v = ((d * x + e * y + f) / den).coerceIn(0.0, maxY)

                val x0 = floor(u).toInt()
                val y0 = floor(v).toInt()
                val x1 = min(x0 + 1, srcWidth - 1)
                val y1 = min(y0 + 1, srcHeight - 1)
                val dx = u - x0
                val dy = v - y0

                val p00 = srcPixels[y0 * srcWidth + x0]
                val p10 = srcPixels[y0 * srcWidth + x1]
                val p01 = srcPixels[y1 * srcWidth + x0]
                val p11 = srcPixels[y1 * srcWidth + x1]

                val r = bilinearChannel((p00 ushr 16) and 0xFF, (p10 ushr 16) and 0xFF, (p01 ushr 16) and 0xFF, (p11 ushr 16) and 0xFF, dx, dy)
                val gr = bilinearChannel((p00 ushr 8) and 0xFF, (p10 ushr 8) and 0xFF, (p01 ushr 8) and 0xFF, (p11 ushr 8) and 0xFF, dx, dy)
                val bl = bilinearChannel(p00 and 0xFF, p10 and 0xFF, p01 and 0xFF, p11 and 0xFF, dx, dy)

                outPixels[rowOffset + x] = (0xFF shl 24) or (r shl 16) or (gr shl 8) or bl
            }
        }

        return WarpResult(outPixels, outW, outH)
    }

    private fun bilinearChannel(c00: Int, c10: Int, c01: Int, c11: Int, dx: Double, dy: Double): Int {
        val top = c00 * (1.0 - dx) + c10 * dx
        val bot = c01 * (1.0 - dx) + c11 * dx
        return (top * (1.0 - dy) + bot * dy).roundToInt().coerceIn(0, 255)
    }

    /**
     * Locates the darkest vertical book-binding gutter inside `[40% .. 60%]` of a 2-page spread
     * so Book Scan Mode can cleanly split left and right facing pages.
     */
    fun findBookSpineSplitX(pixels: IntArray, width: Int, height: Int): Int {
        if (width < 20 || height < 20 || pixels.size < width * height) return width / 2
        val xStart = (width * 0.40).toInt().coerceAtLeast(1)
        val xEnd = (width * 0.60).toInt().coerceAtMost(width - 2)
        val yStart = (height * 0.10).toInt()
        val yEnd = (height * 0.90).toInt()
        val stepY = max(1, (yEnd - yStart) / 80)

        var bestX = width / 2
        var lowestScore = Double.MAX_VALUE
        for (x in xStart..xEnd) {
            var sumLum = 0.0
            var cnt = 0
            var y = yStart
            while (y < yEnd) {
                val p = pixels[y * width + x]
                val lum = (77 * ((p ushr 16) and 0xFF) + 150 * ((p ushr 8) and 0xFF) + 29 * (p and 0xFF)) ushr 8
                sumLum += lum
                cnt++
                y += stepY
            }
            val meanLum = if (cnt > 0) sumLum / cnt else 255.0
            // Slight bias toward geometric center so uniform white pages split right down the middle
            val distFromMid = abs(x - width * 0.5) / width
            val score = meanLum + distFromMid * 35.0
            if (score < lowestScore) {
                lowestScore = score
                bestX = x
            }
        }
        return bestX
    }

    /**
     * Computes a compact 64-bit average perceptual hash (8x8 hex string) for duplicate page detection.
     */
    fun computeAverageHash(pixels: IntArray, width: Int, height: Int): String {
        if (width < 8 || height < 8 || pixels.size < width * height) return ""
        val grid = IntArray(64)
        var sum = 0
        for (gy in 0 until 8) {
            val y0 = (gy * height) / 8
            val y1 = max(y0 + 1, ((gy + 1) * height) / 8)
            for (gx in 0 until 8) {
                val x0 = (gx * width) / 8
                val x1 = max(x0 + 1, ((gx + 1) * width) / 8)
                var acc = 0L
                var cnt = 0
                for (y in y0 until y1) {
                    val row = y * width
                    for (x in x0 until x1) {
                        val p = pixels[row + x]
                        acc += (77 * ((p ushr 16) and 0xFF) + 150 * ((p ushr 8) and 0xFF) + 29 * (p and 0xFF)) ushr 8
                        cnt++
                    }
                }
                val avg = if (cnt > 0) (acc / cnt).toInt() else 0
                grid[gy * 8 + gx] = avg
                sum += avg
            }
        }
        val mean = sum / 64.0
        var bits = 0UL
        for (i in 0 until 64) {
            if (grid[i] >= mean) {
                bits = bits or (1UL shl i)
            }
        }
        return bits.toString(16).padStart(16, '0')
    }

    fun hashHammingDistance(a: String, b: String): Int {
        if (a.length != 16 || b.length != 16) return 64
        val va = a.toULongOrNull(16) ?: return 64
        val vb = b.toULongOrNull(16) ?: return 64
        return (va xor vb).countOneBits()
    }
}
