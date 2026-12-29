package com.papersnap.studio.data

import com.google.mlkit.vision.common.InputImage
import com.papersnap.studio.core.OcrLanguage

internal object CjkOcrDelegate {
    val isBundled: Boolean = false

    suspend fun recognize(
        inputImage: InputImage,
        language: OcrLanguage,
        imgW: Float,
        imgH: Float
    ): OcrScanResult? = null
}
