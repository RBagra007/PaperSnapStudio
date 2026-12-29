package com.papersnap.studio.data

import android.graphics.Bitmap
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import com.google.mlkit.vision.text.devanagari.DevanagariTextRecognizerOptions
import com.google.mlkit.vision.text.japanese.JapaneseTextRecognizerOptions
import com.google.mlkit.vision.text.korean.KoreanTextRecognizerOptions
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.papersnap.studio.core.OcrLanguage
import com.papersnap.studio.core.OcrTextHelper
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Offline on-device OCR powered by bundled Google ML Kit v2 script models:
 * Latin (English/European), Devanagari (Hindi/Marathi/Nepali), Chinese, Japanese, and Korean.
 * Requires no internet connection and keeps scanned images strictly on the device.
 */
object OcrEngine {

    private val latinRecognizer by lazy {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }

    private val devanagariRecognizer by lazy {
        TextRecognition.getClient(DevanagariTextRecognizerOptions.Builder().build())
    }

    private val chineseRecognizer by lazy {
        TextRecognition.getClient(ChineseTextRecognizerOptions.Builder().build())
    }

    private val japaneseRecognizer by lazy {
        TextRecognition.getClient(JapaneseTextRecognizerOptions.Builder().build())
    }

    private val koreanRecognizer by lazy {
        TextRecognition.getClient(KoreanTextRecognizerOptions.Builder().build())
    }

    suspend fun recognizeText(
        bitmap: Bitmap,
        language: OcrLanguage = OcrLanguage.LATIN
    ): String {
        val inputImage = InputImage.fromBitmap(bitmap, 0)
        return when (language) {
            OcrLanguage.AUTO -> {
                val latin = runCatching { runRecognizer(latinRecognizer, inputImage) }.getOrDefault("")
                val dev = runCatching { runRecognizer(devanagariRecognizer, inputImage) }.getOrDefault("")
                OcrTextHelper.chooseAutoOcrText(latin, dev)
            }
            OcrLanguage.LATIN -> runRecognizer(latinRecognizer, inputImage)
            OcrLanguage.DEVANAGARI -> runRecognizer(devanagariRecognizer, inputImage)
            OcrLanguage.CHINESE -> runRecognizer(chineseRecognizer, inputImage)
            OcrLanguage.JAPANESE -> runRecognizer(japaneseRecognizer, inputImage)
            OcrLanguage.KOREAN -> runRecognizer(koreanRecognizer, inputImage)
        }
    }

    private suspend fun runRecognizer(
        client: TextRecognizer,
        inputImage: InputImage
    ): String = suspendCancellableCoroutine { cont ->
        client.process(inputImage)
            .addOnSuccessListener { result ->
                if (cont.isActive) cont.resume(result.text.trim())
            }
            .addOnFailureListener { error ->
                if (cont.isActive) cont.resumeWithException(error)
            }
            .addOnCanceledListener {
                if (cont.isActive) cont.cancel()
            }
    }
}
