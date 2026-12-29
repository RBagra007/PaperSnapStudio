package com.papersnap.studio.data

import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import com.google.mlkit.vision.text.japanese.JapaneseTextRecognizerOptions
import com.google.mlkit.vision.text.korean.KoreanTextRecognizerOptions
import com.papersnap.studio.core.OcrLanguage

internal object CjkOcrDelegate {
    val isBundled: Boolean = true

    private val chineseRecognizer by lazy {
        TextRecognition.getClient(ChineseTextRecognizerOptions.Builder().build())
    }
    private val japaneseRecognizer by lazy {
        TextRecognition.getClient(JapaneseTextRecognizerOptions.Builder().build())
    }
    private val koreanRecognizer by lazy {
        TextRecognition.getClient(KoreanTextRecognizerOptions.Builder().build())
    }

    suspend fun recognize(
        inputImage: InputImage,
        language: OcrLanguage,
        imgW: Float,
        imgH: Float
    ): OcrScanResult? = when (language) {
        OcrLanguage.CHINESE -> OcrEngine.runRecognizerResult(chineseRecognizer, inputImage, imgW, imgH)
        OcrLanguage.JAPANESE -> OcrEngine.runRecognizerResult(japaneseRecognizer, inputImage, imgW, imgH)
        OcrLanguage.KOREAN -> OcrEngine.runRecognizerResult(koreanRecognizer, inputImage, imgW, imgH)
        else -> null
    }
}
