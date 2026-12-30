package com.papersnap.studio.data

import android.graphics.Bitmap
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.devanagari.DevanagariTextRecognizerOptions
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.papersnap.studio.core.HandwritingOcrPreprocessor
import com.papersnap.studio.core.OcrLanguage
import com.papersnap.studio.core.OcrTextCleaner
import com.papersnap.studio.core.OcrTextHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.max
import kotlin.math.roundToInt

data class OcrLineBox(
    val text: String,
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float
)

data class OcrScanResult(
    val text: String,
    val lines: List<OcrLineBox> = emptyList(),
    val fallbackNote: String? = null
)

/**
 * Offline on-device OCR powered by bundled Google ML Kit v2 script models.
 * - `full` flavor bundles Latin, Devanagari, Chinese, Japanese, and Korean.
 * - `lite` flavor bundles Latin (English) + Devanagari (Hindi) for a much smaller APK.
 * `OcrLanguage.AUTO` runs Latin and Devanagari concurrently for ~1.6-2x faster bilingual scans.
 * Enhanced Handwriting mode runs adaptive background normalization + soft stroke contrast
 * and compares standard vs enhanced passes, picking whichever yields higher text quality.
 */
object OcrEngine {

    val isCjkSupported: Boolean get() = CjkOcrDelegate.isBundled

    private val latinRecognizer by lazy {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }

    private val devanagariRecognizer by lazy {
        TextRecognition.getClient(DevanagariTextRecognizerOptions.Builder().build())
    }

    suspend fun recognizeText(
        bitmap: Bitmap,
        language: OcrLanguage = OcrLanguage.LATIN,
        handwritingMode: Boolean = false
    ): String = recognizeWithBoxes(bitmap, language, handwritingMode).text

    suspend fun recognizeWithBoxes(
        bitmap: Bitmap,
        language: OcrLanguage = OcrLanguage.LATIN,
        handwritingMode: Boolean = false
    ): OcrScanResult {
        val primary = runSinglePass(bitmap, language)
        val shouldTryEnhanced = handwritingMode || HandwritingOcrPreprocessor.scoreOcrText(primary.text) < 28.0
        if (!shouldTryEnhanced) {
            return primary
        }

        val enhancedBmp = withContext(Dispatchers.Default) {
            buildHandwritingEnhancedBitmap(bitmap)
        } ?: return primary

        val secondary = try {
            runSinglePass(enhancedBmp, language)
        } finally {
            if (enhancedBmp !== bitmap && !enhancedBmp.isRecycled) enhancedBmp.recycle()
        }

        val primaryScore = HandwritingOcrPreprocessor.scoreOcrText(primary.text)
        val secondaryScore = HandwritingOcrPreprocessor.scoreOcrText(secondary.text)
        val winner = if (secondaryScore > primaryScore) secondary else primary
        val finalText = if (handwritingMode && winner.text.isNotBlank()) {
            OcrTextCleaner.clean(winner.text)
        } else {
            winner.text
        }
        val modeNote = when {
            handwritingMode && secondaryScore > primaryScore ->
                "Handwriting+ enhanced pass selected"
            !handwritingMode && secondaryScore > primaryScore ->
                "Auto-enhanced pass improved text readability"
            else -> null
        }
        val combinedNote = listOfNotNull(winner.fallbackNote, modeNote).joinToString(" · ").ifBlank { null }
        return winner.copy(text = finalText, fallbackNote = combinedNote)
    }

    private fun buildHandwritingEnhancedBitmap(source: Bitmap): Bitmap? = runCatching {
        if (source.isRecycled) return null
        val longest = max(source.width, source.height).coerceAtLeast(1)
        // Gently upscale small handwriting photos so thin cursive strokes remain crisp for ML Kit
        val working = if (longest < 1600) {
            val scale = (1800f / longest).coerceAtMost(2.2f)
            val nw = (source.width * scale).roundToInt().coerceAtLeast(1)
            val nh = (source.height * scale).roundToInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(source, nw, nh, true)
        } else {
            source
        }
        val w = working.width
        val h = working.height
        val pixels = IntArray(w * h)
        working.getPixels(pixels, 0, w, 0, 0, w, h)
        if (working !== source && !working.isRecycled) working.recycle()
        val enhanced = HandwritingOcrPreprocessor.enhancePixels(pixels, w, h)
        Bitmap.createBitmap(enhanced, w, h, Bitmap.Config.ARGB_8888)
    }.getOrNull()

    private suspend fun runSinglePass(bitmap: Bitmap, language: OcrLanguage): OcrScanResult {
        val inputImage = InputImage.fromBitmap(bitmap, 0)
        val w = bitmap.width.coerceAtLeast(1).toFloat()
        val h = bitmap.height.coerceAtLeast(1).toFloat()
        return when (language) {
            OcrLanguage.AUTO -> recognizeAutoParallel(inputImage, w, h)
            OcrLanguage.LATIN -> runRecognizerResult(latinRecognizer, inputImage, w, h)
            OcrLanguage.DEVANAGARI -> runRecognizerResult(devanagariRecognizer, inputImage, w, h)
            OcrLanguage.CHINESE,
            OcrLanguage.JAPANESE,
            OcrLanguage.KOREAN -> {
                val cjk = CjkOcrDelegate.recognize(inputImage, language, w, h)
                if (cjk != null) {
                    cjk
                } else {
                    recognizeAutoParallel(inputImage, w, h).copy(
                        fallbackNote = "${language.shortLabel} OCR requires the Full APK; used EN+HI instead"
                    )
                }
            }
        }
    }

    private suspend fun recognizeAutoParallel(
        inputImage: InputImage,
        imgW: Float,
        imgH: Float
    ): OcrScanResult = coroutineScope {
        val latinDeferred = async {
            runCatching { runRecognizerResult(latinRecognizer, inputImage, imgW, imgH) }
                .getOrDefault(OcrScanResult(""))
        }
        val devDeferred = async {
            runCatching { runRecognizerResult(devanagariRecognizer, inputImage, imgW, imgH) }
                .getOrDefault(OcrScanResult(""))
        }
        val latin = latinDeferred.await()
        val dev = devDeferred.await()
        val chosen = OcrTextHelper.chooseAutoOcrText(latin.text, dev.text)
        if (chosen == dev.text.trim() && dev.text.isNotBlank()) dev else latin
    }

    internal suspend fun runRecognizerResult(
        client: TextRecognizer,
        inputImage: InputImage,
        imgW: Float,
        imgH: Float
    ): OcrScanResult = suspendCancellableCoroutine { cont ->
        client.process(inputImage)
            .addOnSuccessListener { result ->
                if (cont.isActive) {
                    cont.resume(toOcrScanResult(result, imgW, imgH))
                }
            }
            .addOnFailureListener { error ->
                if (cont.isActive) cont.resumeWithException(error)
            }
            .addOnCanceledListener {
                if (cont.isActive) cont.cancel()
            }
    }

    private fun toOcrScanResult(result: Text, imgW: Float, imgH: Float): OcrScanResult {
        val boxes = mutableListOf<OcrLineBox>()
        result.textBlocks.forEach { block ->
            block.lines.forEach { line ->
                val rect = line.boundingBox ?: return@forEach
                boxes.add(
                    OcrLineBox(
                        text = line.text,
                        left = (rect.left / imgW).coerceIn(0f, 1f),
                        top = (rect.top / imgH).coerceIn(0f, 1f),
                        right = (rect.right / imgW).coerceIn(0f, 1f),
                        bottom = (rect.bottom / imgH).coerceIn(0f, 1f)
                    )
                )
            }
        }
        return OcrScanResult(text = result.text.trim(), lines = boxes)
    }
}
