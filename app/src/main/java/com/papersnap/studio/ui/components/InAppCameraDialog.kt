package com.papersnap.studio.ui.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.Surface
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FlashAuto
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.Highlight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.LifecycleOwner
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.asImageBitmap
import com.papersnap.studio.core.DocumentPage
import com.papersnap.studio.core.GeometryProcessor
import com.papersnap.studio.core.IdCardLayoutEngine
import com.papersnap.studio.core.IdCardSideMode
import com.papersnap.studio.core.PointD
import com.papersnap.studio.data.PageRepository
import com.papersnap.studio.ui.theme.PaperSnapColors
import kotlinx.coroutines.delay
import java.io.File
import android.content.Intent
import android.net.Uri
import android.view.KeyEvent
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Timer
import com.papersnap.studio.data.QrScannerHelper
import com.papersnap.studio.data.ScannedBarcode
import androidx.compose.runtime.rememberUpdatedState
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.max
import kotlin.math.min

enum class CameraScanMode(val shortLabel: String) {
    DOCUMENT("Doc"),
    BOOK_SPLIT("Book"),
    ID_CARD("ID Card"),
    PASSPORT("Passport"),
    BUSINESS_CARD("Card"),
    RECEIPT("Receipt"),
    WHITEBOARD("Board"),
    QR_SCAN("QR")
}

private data class LiveOverlayQuad(
    val normalizedPoints: List<PointD>,
    val confidence: Float,
    val analysisWidth: Int,
    val analysisHeight: Int
)

private class LumaScratch {
    var buffer: ByteArray = ByteArray(0)
    val workspace = GeometryProcessor.QuadDetectionWorkspace()
    fun ensure(size: Int): ByteArray {
        if (buffer.size != size) {
            buffer = ByteArray(size)
        }
        return buffer
    }
}

@Composable
fun InAppCameraDialog(
    lifecycleOwner: LifecycleOwner,
    repository: PageRepository,
    sessionScanCount: Int,
    lastPage: DocumentPage?,
    initialAutoCapture: Boolean = false,
    volumeShutterEnabled: Boolean = true,
    volumeShutterSignal: Int = 0,
    cropSensitivity: Int = 50,
    scanMode: CameraScanMode = CameraScanMode.DOCUMENT,
    onPhotoCaptured: (File) -> Unit,
    onPhotoCapturedWithMode: ((File, CameraScanMode) -> Unit)? = null,
    onQrSavedToNotes: (String) -> Unit = {},
    onSaveQrToTextFile: (typeLabel: String, value: String, displayValue: String) -> Unit = { _, v, _ -> onQrSavedToNotes(v) },
    savedQrLogText: String = "",
    onIdCardComplete: (frontFile: File, backFile: File?) -> Unit = { _, _ -> },
    onOpenGallery: () -> Unit,
    onError: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val mainExecutor = remember(context) { ContextCompat.getMainExecutor(context) }
    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }

    var activeMode by remember(scanMode) { mutableStateOf(scanMode) }
    val isIdMode = activeMode == CameraScanMode.ID_CARD
    val isQrMode = activeMode == CameraScanMode.QR_SCAN
    val isBookMode = activeMode == CameraScanMode.BOOK_SPLIT
    var idSideMode by remember { mutableStateOf(IdCardSideMode.TWO_SIDE) }
    var idFrontFile by remember { mutableStateOf<File?>(null) }

    var timerEnabled by remember { mutableStateOf(false) }
    var timerCountdown by remember { mutableIntStateOf(0) }
    var scannedBarcode by remember { mutableStateOf<ScannedBarcode?>(null) }
    var dismissedQrValue by remember { mutableStateOf<String?>(null) }
    var inlineStatus by remember { mutableStateOf<String?>(null) }

    var lensFacing by remember { mutableIntStateOf(CameraSelector.LENS_FACING_BACK) }
    var flashMode by remember { mutableIntStateOf(ImageCapture.FLASH_MODE_OFF) }
    var torchEnabled by remember { mutableStateOf(false) }
    var autoCaptureEnabled by remember { mutableStateOf(!isIdMode && !isQrMode && initialAutoCapture) }
    var hasFrontCamera by remember { mutableStateOf(false) }
    var hasBackCamera by remember { mutableStateOf(true) }
    var hasFlash by remember { mutableStateOf(false) }
    var zoomRatio by remember { mutableFloatStateOf(1f) }
    var minZoomRatio by remember { mutableFloatStateOf(1f) }
    var maxZoomRatio by remember { mutableFloatStateOf(4f) }
    var cameraError by remember { mutableStateOf<String?>(null) }
    var isCapturing by remember { mutableStateOf(false) }
    var showShutterFlash by remember { mutableStateOf(false) }
    var focusPoint by remember { mutableStateOf<Offset?>(null) }
    var boundCamera by remember { mutableStateOf<Camera?>(null) }
    var cameraProviderRef by remember { mutableStateOf<ProcessCameraProvider?>(null) }

    var targetQuad by remember { mutableStateOf<LiveOverlayQuad?>(null) }
    var pendingOutlierQuad by remember { mutableStateOf<LiveOverlayQuad?>(null) }
    var smoothedPoints by remember { mutableStateOf<List<PointD>?>(null) }
    var overlayAlpha by remember { mutableFloatStateOf(0f) }
    var consecutiveHits by remember { mutableIntStateOf(0) }
    var lastHitAtMs by remember { mutableLongStateOf(0L) }
    var lastStableQuad by remember { mutableStateOf<List<PointD>?>(null) }
    var autoProgress by remember { mutableFloatStateOf(0f) }
    var lastAutoShotAt by remember { mutableLongStateOf(0L) }
    var lastAnalysisAt by remember { mutableLongStateOf(0L) }
    var lastQrAnalysisAt by remember { mutableLongStateOf(0L) }
    val qrInFlight = remember { AtomicBoolean(false) }
    val currentActiveMode by rememberUpdatedState(activeMode)
    val currentIsCapturing by rememberUpdatedState(isCapturing)
    val currentAutoCaptureEnabled by rememberUpdatedState(autoCaptureEnabled)
    val currentCropSensitivity by rememberUpdatedState(cropSensitivity)
    val currentDismissedQrValue by rememberUpdatedState(dismissedQrValue)
    val lumaScratch = remember { LumaScratch() }
    val overlayPath = remember { Path() }
    val idScrimPath = remember { Path() }

    val previewView = remember(context) {
        PreviewView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            scaleType = PreviewView.ScaleType.FILL_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }

    val imageCapture = remember {
        ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
            .build()
    }

    fun triggerCapture() {
        if (isCapturing || cameraError != null || isQrMode) return
        isCapturing = true
        showShutterFlash = true
        autoProgress = 0f
        lastAutoShotAt = System.currentTimeMillis()
        imageCapture.targetRotation = previewView.display?.rotation ?: Surface.ROTATION_0
        val outputFile = repository.createTempCameraFile()
        val outputOptions = ImageCapture.OutputFileOptions.Builder(outputFile).build()
        val modeSnapshot = activeMode
        imageCapture.takePicture(
            outputOptions,
            mainExecutor,
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                    isCapturing = false
                    if (modeSnapshot == CameraScanMode.ID_CARD) {
                        val existingFront = idFrontFile
                        if (existingFront == null) {
                            if (idSideMode == IdCardSideMode.ONE_SIDE) {
                                onIdCardComplete(outputFile, null)
                            } else {
                                idFrontFile = outputFile
                            }
                        } else {
                            idFrontFile = null
                            onIdCardComplete(existingFront, outputFile)
                        }
                    } else if (onPhotoCapturedWithMode != null) {
                        onPhotoCapturedWithMode(outputFile, modeSnapshot)
                    } else {
                        onPhotoCaptured(outputFile)
                    }
                }

                override fun onError(exception: ImageCaptureException) {
                    isCapturing = false
                    outputFile.delete()
                    onError("Capture failed: ${exception.message ?: "try again"}")
                }
            }
        )
    }

    fun requestShutterClick() {
        if (isCapturing || cameraError != null || isQrMode) return
        if (timerEnabled && timerCountdown == 0) {
            timerCountdown = 3
        } else {
            timerCountdown = 0
            triggerCapture()
        }
    }

    LaunchedEffect(timerCountdown) {
        if (timerCountdown > 0) {
            delay(1000)
            val next = timerCountdown - 1
            timerCountdown = next
            if (next == 0) {
                triggerCapture()
            }
        }
    }

    LaunchedEffect(flashMode) {
        imageCapture.flashMode = flashMode
    }

    LaunchedEffect(torchEnabled, boundCamera) {
        runCatching { boundCamera?.cameraControl?.enableTorch(torchEnabled && hasFlash) }
    }

    LaunchedEffect(showShutterFlash) {
        if (showShutterFlash) {
            delay(110)
            showShutterFlash = false
        }
    }

    LaunchedEffect(focusPoint) {
        if (focusPoint != null) {
            delay(900)
            focusPoint = null
        }
    }

    LaunchedEffect(inlineStatus) {
        if (inlineStatus != null) {
            delay(1800)
            inlineStatus = null
        }
    }

    // Clear tracking state when switching camera lens or scan mode
    LaunchedEffect(lensFacing, activeMode) {
        targetQuad = null
        pendingOutlierQuad = null
        smoothedPoints = null
        overlayAlpha = 0f
        consecutiveHits = 0
        lastHitAtMs = 0L
        lastStableQuad = null
        autoProgress = 0f
        timerCountdown = 0
        scannedBarcode = null
        dismissedQrValue = null
    }

    // Smooth 60fps corner interpolation + hold-over fade when targetQuad is active or fading out
    LaunchedEffect(isIdMode, isQrMode, targetQuad != null) {
        if (isIdMode || isQrMode) return@LaunchedEffect
        var lastFrameNanos = 0L
        while (targetQuad != null || overlayAlpha > 0.01f) {
            withFrameNanos { frameNanos ->
                val dt = if (lastFrameNanos == 0L) 1.0 / 60.0 else ((frameNanos - lastFrameNanos) / 1_000_000_000.0).coerceIn(1.0 / 240.0, 0.06)
                lastFrameNanos = frameNanos
                val nowMs = System.currentTimeMillis()
                val ageMs = if (lastHitAtMs > 0L) nowMs - lastHitAtMs else Long.MAX_VALUE
                val currentTarget = targetQuad

                if (currentTarget != null) {
                    val prev = smoothedPoints
                    smoothedPoints = if (prev == null) {
                        currentTarget.normalizedPoints
                    } else {
                        GeometryProcessor.smoothQuad(
                            prev = prev,
                            target = currentTarget.normalizedPoints,
                            deltaSeconds = dt,
                            responsiveness = 15.0,
                            deadzoneDelta = 0.0045,
                            snapThreshold = 0.24
                        )
                    }
                    // Smoothly ramp in while fresh; hold & fade out softly across transient misses
                    val desiredAlpha = when {
                        ageMs <= 260L -> 1f
                        ageMs <= 680L -> (1f - (ageMs - 260L) / 420f).coerceIn(0f, 1f)
                        else -> 0f
                    }
                    val fadeRate = (dt * if (desiredAlpha > overlayAlpha) 10.0 else 5.5).toFloat().coerceIn(0.05f, 1f)
                    overlayAlpha += (desiredAlpha - overlayAlpha) * fadeRate

                    if (ageMs > 680L) {
                        targetQuad = null
                        pendingOutlierQuad = null
                        consecutiveHits = 0
                        lastStableQuad = null
                        autoProgress = (autoProgress - (dt * 1.4).toFloat()).coerceAtLeast(0f)
                    }
                } else {
                    overlayAlpha = (overlayAlpha - (dt * 4.5).toFloat()).coerceAtLeast(0f)
                    autoProgress = (autoProgress - (dt * 1.6).toFloat()).coerceAtLeast(0f)
                    if (overlayAlpha <= 0.01f) {
                        smoothedPoints = null
                    }
                }
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose { analysisExecutor.shutdown() }
    }

    DisposableEffect(lifecycleOwner, lensFacing) {
        var disposed = false
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener(
            {
                if (disposed) return@addListener
                runCatching {
                    val provider = future.get()
                    cameraProviderRef = provider

                    hasBackCamera = provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA)
                    hasFrontCamera = provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)

                    val effectiveFacing = when {
                        lensFacing == CameraSelector.LENS_FACING_BACK && hasBackCamera -> CameraSelector.LENS_FACING_BACK
                        lensFacing == CameraSelector.LENS_FACING_FRONT && hasFrontCamera -> CameraSelector.LENS_FACING_FRONT
                        hasBackCamera -> CameraSelector.LENS_FACING_BACK
                        hasFrontCamera -> CameraSelector.LENS_FACING_FRONT
                        else -> {
                            cameraError = "No camera found on this device."
                            return@runCatching
                        }
                    }

                    val selector = CameraSelector.Builder()
                        .requireLensFacing(effectiveFacing)
                        .build()

                    val preview = Preview.Builder().build().also {
                        it.surfaceProvider = previewView.surfaceProvider
                    }

                    val analysis = ImageAnalysis.Builder()
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .build()

                    analysis.setAnalyzer(analysisExecutor) { imageProxy ->
                        val now = System.currentTimeMillis()
                        val modeNow = currentActiveMode
                        val qrModeNow = modeNow == CameraScanMode.QR_SCAN
                        val idModeNow = modeNow == CameraScanMode.ID_CARD
                        val bookModeNow = modeNow == CameraScanMode.BOOK_SPLIT
                        val capturingNow = currentIsCapturing

                        if (qrModeNow) {
                            if (now - lastQrAnalysisAt < 180L || !qrInFlight.compareAndSet(false, true)) {
                                imageProxy.close()
                                return@setAnalyzer
                            }
                            lastQrAnalysisAt = now
                            try {
                                QrScannerHelper.scanFrame(imageProxy) { hit ->
                                    qrInFlight.set(false)
                                    mainExecutor.execute {
                                        if (hit != null && currentActiveMode == CameraScanMode.QR_SCAN && hit.value != currentDismissedQrValue) {
                                            scannedBarcode = hit
                                        }
                                    }
                                    imageProxy.close()
                                }
                            } catch (_: Throwable) {
                                qrInFlight.set(false)
                                imageProxy.close()
                            }
                            return@setAnalyzer
                        }

                        if (idModeNow || bookModeNow || capturingNow) {
                            imageProxy.close()
                            return@setAnalyzer
                        }

                        val shouldRunDoc = now - lastAnalysisAt >= 105L
                        val shouldRunQr = now - lastQrAnalysisAt >= 420L && qrInFlight.compareAndSet(false, true)
                        if (!shouldRunDoc && !shouldRunQr) {
                            imageProxy.close()
                            return@setAnalyzer
                        }

                        if (shouldRunDoc) {
                            lastAnalysisAt = now
                            try {
                                val result = analyzeDocumentBounds(imageProxy, lumaScratch, currentCropSensitivity)
                                mainExecutor.execute {
                                    if (result != null) {
                                        val prevTarget = targetQuad
                                        val accept = if (prevTarget == null || now - lastHitAtMs > 520L) {
                                            pendingOutlierQuad = null
                                            consecutiveHits = 1
                                            true
                                        } else {
                                            val jump = GeometryProcessor.averageCornerDelta(prevTarget.normalizedPoints, result.normalizedPoints)
                                            if (jump > 0.20) {
                                                // Outlier guard: require 2 consistent frames before snapping far away
                                                val pending = pendingOutlierQuad
                                                if (pending != null && GeometryProcessor.averageCornerDelta(pending.normalizedPoints, result.normalizedPoints) < 0.10) {
                                                    pendingOutlierQuad = null
                                                    consecutiveHits = 2
                                                    true
                                                } else {
                                                    pendingOutlierQuad = result
                                                    false
                                                }
                                            } else {
                                                pendingOutlierQuad = null
                                                consecutiveHits = (consecutiveHits + 1).coerceAtMost(20)
                                                true
                                            }
                                        }

                                        if (accept) {
                                            targetQuad = result
                                            lastHitAtMs = now
                                            val autoNow = currentAutoCaptureEnabled
                                            if (autoNow && !currentIsCapturing && now - lastAutoShotAt > 2000L && consecutiveHits >= 2) {
                                                val prevStable = lastStableQuad
                                                if (prevStable != null && GeometryProcessor.averageCornerDelta(prevStable, result.normalizedPoints) < 0.038) {
                                                    autoProgress = (autoProgress + 0.17f).coerceAtMost(1f)
                                                    if (autoProgress >= 1f) {
                                                        lastStableQuad = null
                                                        triggerCapture()
                                                    }
                                                } else {
                                                    autoProgress = (autoProgress - 0.10f).coerceAtLeast(0.08f)
                                                }
                                                lastStableQuad = result.normalizedPoints
                                            } else if (!autoNow) {
                                                autoProgress = 0f
                                            }
                                        }
                                    } else {
                                        pendingOutlierQuad = null
                                        // Hold over brief transient misses (< 520ms) to avoid flicker
                                        if (now - lastHitAtMs > 520L) {
                                            consecutiveHits = 0
                                            lastStableQuad = null
                                            autoProgress = (autoProgress - 0.18f).coerceAtLeast(0f)
                                        }
                                    }
                                }
                            } catch (_: Throwable) {
                                // Ignore transient analysis failures; hold-over loop will expire cleanly
                            }
                        }

                        if (shouldRunQr) {
                            lastQrAnalysisAt = now
                            try {
                                QrScannerHelper.scanFrame(imageProxy) { hit ->
                                    qrInFlight.set(false)
                                    mainExecutor.execute {
                                        val liveMode = currentActiveMode
                                        if (hit != null &&
                                            liveMode != CameraScanMode.ID_CARD &&
                                            liveMode != CameraScanMode.BOOK_SPLIT &&
                                            hit.value != currentDismissedQrValue
                                        ) {
                                            scannedBarcode = hit
                                        }
                                    }
                                    imageProxy.close()
                                }
                            } catch (_: Throwable) {
                                qrInFlight.set(false)
                                imageProxy.close()
                            }
                        } else {
                            imageProxy.close()
                        }
                    }

                    imageCapture.targetRotation = previewView.display?.rotation ?: Surface.ROTATION_0
                    imageCapture.flashMode = flashMode

                    provider.unbindAll()
                    val camera = provider.bindToLifecycle(
                        lifecycleOwner,
                        selector,
                        preview,
                        imageCapture,
                        analysis
                    )
                    boundCamera = camera
                    hasFlash = camera.cameraInfo.hasFlashUnit()
                    torchEnabled = false
                    cameraError = null
                }.onFailure { err ->
                    cameraError = err.message ?: "Unable to start camera preview."
                }
            },
            mainExecutor
        )

        onDispose {
            disposed = true
            qrInFlight.set(false)
            runCatching { boundCamera?.cameraControl?.enableTorch(false) }
            runCatching { cameraProviderRef?.unbindAll() }
            boundCamera = null
        }
    }

    val view = LocalView.current
    var lastVolumeSignal by remember { mutableIntStateOf(volumeShutterSignal) }
    LaunchedEffect(volumeShutterSignal) {
        if (volumeShutterSignal != lastVolumeSignal) {
            lastVolumeSignal = volumeShutterSignal
            if (volumeShutterEnabled && !isQrMode) {
                requestShutterClick()
            }
        }
    }

    // Use light (white) system navigation icons over the dark camera control bar, restoring on exit.
    DisposableEffect(view, context) {
        val window = context.findActivity()?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        val prevLightNav = controller?.isAppearanceLightNavigationBars
        controller?.isAppearanceLightNavigationBars = false
        onDispose {
            if (prevLightNav != null) {
                controller.isAppearanceLightNavigationBars = prevLightNav
            }
        }
    }

    BackHandler {
        if (isIdMode) {
            idFrontFile?.delete()
            idFrontFile = null
        }
        onDismiss()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF071512))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
            .onPreviewKeyEvent { keyEvent ->
                if (volumeShutterEnabled && !isQrMode && keyEvent.nativeKeyEvent.action == KeyEvent.ACTION_DOWN) {
                    val code = keyEvent.nativeKeyEvent.keyCode
                    if (code == KeyEvent.KEYCODE_VOLUME_UP || code == KeyEvent.KEYCODE_VOLUME_DOWN) {
                        requestShutterClick()
                        return@onPreviewKeyEvent true
                    }
                }
                false
            }
    ) {
    // Live CameraX Preview
            LaunchedEffect(boundCamera) {
                val info = boundCamera?.cameraInfo?.zoomState?.value
                if (info != null) {
                    minZoomRatio = info.minZoomRatio
                    maxZoomRatio = info.maxZoomRatio.coerceAtMost(8f)
                    zoomRatio = info.zoomRatio.coerceIn(minZoomRatio, maxZoomRatio)
                }
            }

            AndroidView(
                factory = { previewView },
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(boundCamera, minZoomRatio, maxZoomRatio) {
                        detectTransformGestures { _, _, zoom, _ ->
                            val camera = boundCamera ?: return@detectTransformGestures
                            if (kotlin.math.abs(zoom - 1f) > 0.005f) {
                                val nextZoom = (zoomRatio * zoom).coerceIn(minZoomRatio, maxZoomRatio)
                                zoomRatio = nextZoom
                                runCatching { camera.cameraControl.setZoomRatio(nextZoom) }
                            }
                        }
                    }
                    .pointerInput(boundCamera) {
                        detectTapGestures { offset ->
                            val camera = boundCamera ?: return@detectTapGestures
                            focusPoint = offset
                            val meteringPoint = previewView.meteringPointFactory.createPoint(offset.x, offset.y)
                            val action = FocusMeteringAction.Builder(
                                meteringPoint,
                                FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE
                            )
                                .setAutoCancelDuration(3, TimeUnit.SECONDS)
                                .build()
                            runCatching { camera.cameraControl.startFocusAndMetering(action) }
                        }
                    }
            )

            // Real-time document boundary, ISO ID-1 card cutout, Book spine guide, or QR frame
            val drawPoints = smoothedPoints
            val activeTarget = targetQuad
            val alpha = overlayAlpha
            val isLockedSteady = consecutiveHits >= 3 && (activeTarget?.confidence ?: 0f) >= 0.45f
            val isTrackingVisible = drawPoints != null && drawPoints.size == 4 && alpha > 0.03f
            val mirrorPreview = lensFacing == CameraSelector.LENS_FACING_FRONT

            Canvas(modifier = Modifier.fillMaxSize()) {
                if (isIdMode) {
                    val cardW = (size.width * 0.86f).coerceAtMost(size.height * 0.48f * IdCardLayoutEngine.ID1_ASPECT.toFloat())
                    val cardH = (cardW / IdCardLayoutEngine.ID1_ASPECT.toFloat())
                    val left = (size.width - cardW) / 2f
                    val top = (size.height - cardH) / 2f - 18.dp.toPx()
                    val radius = 14.dp.toPx()

                    idScrimPath.reset()
                    idScrimPath.fillType = PathFillType.EvenOdd
                    idScrimPath.addRect(Rect(0f, 0f, size.width, size.height))
                    idScrimPath.addRoundRect(
                        androidx.compose.ui.geometry.RoundRect(
                            left = left,
                            top = top,
                            right = left + cardW,
                            bottom = top + cardH,
                            cornerRadius = CornerRadius(radius, radius)
                        )
                    )
                    drawPath(idScrimPath, color = Color(0x9E040E0C))
                    drawRoundRect(
                        color = Color(0xAAFFFFFF),
                        topLeft = Offset(left, top),
                        size = Size(cardW, cardH),
                        cornerRadius = CornerRadius(radius, radius),
                        style = Stroke(width = 1.6.dp.toPx())
                    )
                    val bLen = 28.dp.toPx()
                    val sw = 4.dp.toPx()
                    val c = Color(0xFF27D99A)
                    val r = left + cardW
                    val b = top + cardH
                    drawLine(c, Offset(left, top + 6f), Offset(left, top + bLen), sw, StrokeCap.Round)
                    drawLine(c, Offset(left + 6f, top), Offset(left + bLen, top), sw, StrokeCap.Round)
                    drawLine(c, Offset(r - 6f, top), Offset(r - bLen, top), sw, StrokeCap.Round)
                    drawLine(c, Offset(r, top + 6f), Offset(r, top + bLen), sw, StrokeCap.Round)
                    drawLine(c, Offset(left, b - 6f), Offset(left, b - bLen), sw, StrokeCap.Round)
                    drawLine(c, Offset(left + 6f, b), Offset(left + bLen, b), sw, StrokeCap.Round)
                    drawLine(c, Offset(r - 6f, b), Offset(r - bLen, b), sw, StrokeCap.Round)
                    drawLine(c, Offset(r, b - 6f), Offset(r, b - bLen), sw, StrokeCap.Round)
                } else if (isBookMode) {
                    val midX = size.width / 2f
                    val topY = 108.dp.toPx()
                    val botY = size.height - 190.dp.toPx()
                    drawRect(
                        color = Color(0x9927D99A),
                        topLeft = Offset(22.dp.toPx(), topY),
                        size = Size(size.width - 44.dp.toPx(), (botY - topY).coerceAtLeast(10f)),
                        style = Stroke(width = 2.dp.toPx())
                    )
                    drawLine(
                        color = Color(0xFF27D99A),
                        start = Offset(midX, topY),
                        end = Offset(midX, botY),
                        strokeWidth = 3.dp.toPx(),
                        pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(18f, 12f), 0f)
                    )
                } else if (isQrMode) {
                    val boxSize = (size.width * 0.66f).coerceAtMost(size.height * 0.42f)
                    val left = (size.width - boxSize) / 2f
                    val top = (size.height - boxSize) / 2f - 28.dp.toPx()
                    idScrimPath.reset()
                    idScrimPath.fillType = PathFillType.EvenOdd
                    idScrimPath.addRect(Rect(0f, 0f, size.width, size.height))
                    idScrimPath.addRoundRect(
                        androidx.compose.ui.geometry.RoundRect(left, top, left + boxSize, top + boxSize, CornerRadius(18.dp.toPx(), 18.dp.toPx()))
                    )
                    drawPath(idScrimPath, color = Color(0x9A040E0C))
                    drawRoundRect(
                        color = Color(0xFF27D99A),
                        topLeft = Offset(left, top),
                        size = Size(boxSize, boxSize),
                        cornerRadius = CornerRadius(18.dp.toPx(), 18.dp.toPx()),
                        style = Stroke(width = 3.dp.toPx())
                    )
                } else {
                    if (isTrackingVisible) {
                        val srcW = activeTarget?.analysisWidth ?: 0
                        val srcH = activeTarget?.analysisHeight ?: 0
                        val mapped = Array(4) { idx ->
                            val (mx, my) = GeometryProcessor.mapNormalizedFillCenter(
                                pt = drawPoints[idx],
                                srcW = srcW,
                                srcH = srcH,
                                viewW = size.width,
                                viewH = size.height,
                                mirrorX = mirrorPreview
                            )
                            Offset(mx, my)
                        }

                        overlayPath.reset()
                        overlayPath.moveTo(mapped[0].x, mapped[0].y)
                        overlayPath.lineTo(mapped[1].x, mapped[1].y)
                        overlayPath.lineTo(mapped[2].x, mapped[2].y)
                        overlayPath.lineTo(mapped[3].x, mapped[3].y)
                        overlayPath.close()

                        val accent = if (isLockedSteady) Color(0xFF27D99A) else Color(0xFF6AE8B8)
                        drawPath(
                            path = overlayPath,
                            color = accent.copy(alpha = (if (isLockedSteady) 0.18f else 0.11f) * alpha)
                        )
                        // Subtle outer glow when locked steady on the page
                        if (isLockedSteady) {
                            drawPath(
                                path = overlayPath,
                                color = accent.copy(alpha = 0.28f * alpha),
                                style = Stroke(width = 7.dp.toPx(), join = StrokeJoin.Round)
                            )
                        }
                        drawPath(
                            path = overlayPath,
                            color = accent.copy(alpha = 0.96f * alpha),
                            style = Stroke(width = (if (isLockedSteady) 3.dp else 2.4.dp).toPx(), join = StrokeJoin.Round)
                        )
                        val dotRadius = (if (isLockedSteady) 6.dp else 5.dp).toPx()
                        for (pt in mapped) {
                            drawCircle(
                                color = Color.White.copy(alpha = alpha),
                                radius = dotRadius,
                                center = pt
                            )
                            drawCircle(
                                color = Color(0xFF146B57).copy(alpha = alpha),
                                radius = dotRadius,
                                center = pt,
                                style = Stroke(width = 2.dp.toPx())
                            )
                        }
                    }

                    // Smoothly cross-fade fallback framing guide brackets when no page is locked
                    val guideAlpha = (1f - alpha * 1.15f).coerceIn(0f, 1f) * 0.68f
                    if (guideAlpha > 0.02f) {
                        val padH = 34.dp.toPx()
                        val padV = 132.dp.toPx()
                        val len = 28.dp.toPx()
                        val strokeW = 2.6.dp.toPx()
                        val color = Color(0xFF27D99A).copy(alpha = guideAlpha)
                        val l = padH; val t = padV
                        val r = size.width - padH; val b = size.height - padV
                        drawLine(color, Offset(l, t), Offset(l + len, t), strokeW, StrokeCap.Round)
                        drawLine(color, Offset(l, t), Offset(l, t + len), strokeW, StrokeCap.Round)
                        drawLine(color, Offset(r, t), Offset(r - len, t), strokeW, StrokeCap.Round)
                        drawLine(color, Offset(r, t), Offset(r, t + len), strokeW, StrokeCap.Round)
                        drawLine(color, Offset(l, b), Offset(l + len, b), strokeW, StrokeCap.Round)
                        drawLine(color, Offset(l, b), Offset(l, b - len), strokeW, StrokeCap.Round)
                        drawLine(color, Offset(r, b), Offset(r - len, b), strokeW, StrokeCap.Round)
                        drawLine(color, Offset(r, b), Offset(r, b - len), strokeW, StrokeCap.Round)
                    }
                }
            }

            // Focus ring
            focusPoint?.let { pt ->
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawCircle(
                        color = Color(0xFF27D99A),
                        radius = 28.dp.toPx(),
                        center = pt,
                        style = Stroke(width = 2.dp.toPx())
                    )
                }
            }

            // Shutter flash
            AnimatedVisibility(visible = showShutterFlash, enter = fadeIn(), exit = fadeOut()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.White.copy(alpha = 0.55f))
                )
            }

            // Camera error fallback
            cameraError?.let { message ->
                Surface(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(24.dp),
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFF102B27),
                    border = BorderStroke(1.dp, Color(0x44C6E5D9))
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("Camera unavailable", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(message, color = Color(0xFFA8C8BC), fontSize = 13.sp, textAlign = TextAlign.Center)
                        Spacer(modifier = Modifier.height(14.dp))
                        Button(
                            onClick = { onDismiss(); onOpenGallery() },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF146B57)),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("Choose from gallery", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Top bar overlay
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .background(Color(0xA6071512))
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(
                        onClick = {
                            if (isIdMode) {
                                idFrontFile?.delete()
                                idFrontFile = null
                            }
                            onDismiss()
                        }
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close camera", tint = Color.White)
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                        Text(
                            text = when {
                                isIdMode && idFrontFile == null -> "ID Card · Front side"
                                isIdMode -> "ID Card · Back side"
                                isQrMode -> "QR & Barcode Scanner"
                                else -> "PaperSnap Camera"
                            },
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = when {
                                isIdMode && idFrontFile != null -> "Flip card over & capture back"
                                isIdMode && idSideMode == IdCardSideMode.ONE_SIDE -> "Fit card inside frame (1-side)"
                                isIdMode -> "Fit front of card inside frame"
                                isQrMode && scannedBarcode != null -> "Code detected · Tap Copy, Open or Save"
                                isQrMode -> "Point camera at any QR or barcode"
                                sessionScanCount > 0 -> "$sessionScanCount page(s) · Tap Done to crop"
                                isLockedSteady && autoCaptureEnabled -> "Document locked · Hold steady…"
                                isTrackingVisible && autoCaptureEnabled -> "Refining corners · Hold steady…"
                                isLockedSteady -> "Edges locked · Tap shutter"
                                isTrackingVisible -> "Edges detected · Tap shutter"
                                autoCaptureEnabled -> "Auto mode · Frame document"
                                else -> "Align document · Tap to focus"
                            },
                            color = if (isIdMode || isQrMode || isTrackingVisible) Color(0xFF7FF0C3) else Color(0xFFBFE2D3),
                            fontSize = 11.sp
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        // Torch toggle
                        IconButton(enabled = hasFlash, onClick = { torchEnabled = !torchEnabled }) {
                            Icon(
                                imageVector = Icons.Rounded.Highlight,
                                contentDescription = "Torch",
                                tint = if (torchEnabled && hasFlash) Color(0xFF27D99A) else Color.White.copy(alpha = if (hasFlash) 0.9f else 0.3f)
                            )
                        }
                        // Flash mode toggle
                        IconButton(
                            enabled = hasFlash && !torchEnabled,
                            onClick = {
                                flashMode = when (flashMode) {
                                    ImageCapture.FLASH_MODE_OFF -> ImageCapture.FLASH_MODE_ON
                                    ImageCapture.FLASH_MODE_ON -> ImageCapture.FLASH_MODE_AUTO
                                    else -> ImageCapture.FLASH_MODE_OFF
                                }
                            }
                        ) {
                            val (icon, desc) = when (flashMode) {
                                ImageCapture.FLASH_MODE_ON -> Icons.Rounded.FlashOn to "Flash on"
                                ImageCapture.FLASH_MODE_AUTO -> Icons.Rounded.FlashAuto to "Flash auto"
                                else -> Icons.Rounded.FlashOff to "Flash off"
                            }
                            Icon(
                                imageVector = icon,
                                contentDescription = desc,
                                tint = if (hasFlash && !torchEnabled) {
                                    if (flashMode == ImageCapture.FLASH_MODE_OFF) Color.White else Color(0xFF27D99A)
                                } else {
                                    Color.White.copy(alpha = 0.3f)
                                }
                            )
                        }
                    }
                }
            }

            // Live Timer Countdown Badge
            if (timerCountdown > 0) {
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(110.dp)
                        .clip(CircleShape)
                        .background(Color(0xAA071512)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "$timerCountdown",
                        color = Color(0xFF27D99A),
                        fontSize = 54.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }

            // Live QR / Barcode Result Card (dedicated QR mode: centered card; Doc/Receipt/Card modes: compact top banner)
            scannedBarcode?.let { code ->
                if (!isIdMode && !isBookMode) {
                    val alignment = if (isQrMode) Alignment.Center else Alignment.TopCenter
                    val outerPadding = if (isQrMode) {
                        Modifier.padding(horizontal = 22.dp)
                    } else {
                        Modifier.statusBarsPadding().padding(top = 76.dp, start = 14.dp, end = 14.dp)
                    }
                    Surface(
                        modifier = Modifier
                            .align(alignment)
                            .then(outerPadding)
                            .fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0xF0102B27),
                        border = BorderStroke(1.5.dp, Color(0xFF27D99A))
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.QrCodeScanner,
                                        contentDescription = null,
                                        tint = Color(0xFF27D99A),
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = code.typeLabel,
                                        color = Color(0xFF7FF0C3),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        dismissedQrValue = code.value
                                        scannedBarcode = null
                                    },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.Close,
                                        contentDescription = "Dismiss QR result",
                                        tint = Color(0xFFBFE2D3),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Text(
                                text = code.displayValue,
                                color = Color.White,
                                fontSize = if (isQrMode) 14.sp else 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = if (isQrMode) 6 else 3
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(code.value))
                                        inlineStatus = "Copied QR value"
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF146B57)),
                                    shape = RoundedCornerShape(9.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp),
                                    modifier = Modifier.weight(1f).height(38.dp)
                                ) {
                                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Copy", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1)
                                }
                                if (code.isOpenable) {
                                    Button(
                                        onClick = {
                                            runCatching {
                                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(code.value)))
                                            }.onFailure {
                                                inlineStatus = "No app found to open this link"
                                            }
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1F9A7B)),
                                        shape = RoundedCornerShape(9.dp),
                                        contentPadding = PaddingValues(horizontal = 8.dp),
                                        modifier = Modifier.weight(1f).height(38.dp)
                                    ) {
                                        Text(code.openLabel, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1)
                                    }
                                }
                                Button(
                                    onClick = {
                                        val isDup = com.papersnap.studio.core.QrTextLogFormatter.containsValue(savedQrLogText, code.value)
                                        onSaveQrToTextFile(code.typeLabel, code.value, code.displayValue)
                                        inlineStatus = if (isDup) {
                                            "Already saved in ${com.papersnap.studio.core.QrTextLogFormatter.LOG_FILE_NAME}"
                                        } else {
                                            "Saved to ${com.papersnap.studio.core.QrTextLogFormatter.LOG_FILE_NAME}"
                                        }
                                        dismissedQrValue = code.value
                                        scannedBarcode = null
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF285950)),
                                    shape = RoundedCornerShape(9.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp),
                                    modifier = Modifier.weight(1f).height(38.dp)
                                ) {
                                    Text("Save .txt", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }

            // Inline confirmation pill inside camera overlay (above Scaffold SnackbarHost)
            inlineStatus?.let { statusMsg ->
                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(bottom = 176.dp, start = 20.dp, end = 20.dp),
                    shape = RoundedCornerShape(999.dp),
                    color = Color(0xEE102B27),
                    border = BorderStroke(1.dp, Color(0xFF27D99A))
                ) {
                    Text(
                        text = statusMsg,
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
            }

            // Bottom shutter & controls overlay — transparent over the camera preview with minimal bottom clearance.
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Scrollable Scan Mode Selector Strip
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CameraScanMode.entries.forEach { mode ->
                            val selected = activeMode == mode
                            Surface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .clickable(enabled = !isCapturing) {
                                        if (activeMode == CameraScanMode.ID_CARD && mode != CameraScanMode.ID_CARD) {
                                            idFrontFile?.delete()
                                            idFrontFile = null
                                        }
                                        activeMode = mode
                                        if (mode == CameraScanMode.ID_CARD || mode == CameraScanMode.QR_SCAN || mode == CameraScanMode.BOOK_SPLIT) {
                                            autoCaptureEnabled = false
                                        }
                                    },
                                shape = RoundedCornerShape(999.dp),
                                color = if (selected) Color(0xE61F9A7B) else Color(0x5C071512),
                                border = BorderStroke(1.dp, if (selected) Color(0xFF27D99A) else Color(0x55FFFFFF))
                            ) {
                                Text(
                                    text = mode.shortLabel,
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }

                    if (isIdMode) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = Color(0x5C071512),
                            border = BorderStroke(1.dp, Color(0x55FFFFFF))
                        ) {
                            Row(modifier = Modifier.padding(3.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                IdCardSideMode.entries.forEach { mode ->
                                    val selected = idSideMode == mode
                                    Surface(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(999.dp))
                                            .clickable(enabled = !isCapturing) {
                                                idSideMode = mode
                                                if (mode == IdCardSideMode.ONE_SIDE && idFrontFile != null) {
                                                    val f = idFrontFile!!
                                                    idFrontFile = null
                                                    onIdCardComplete(f, null)
                                                }
                                            },
                                        shape = RoundedCornerShape(999.dp),
                                        color = if (selected) Color(0xFF146B57) else Color.Transparent
                                    ) {
                                        Text(
                                            text = mode.label,
                                            color = if (selected) Color.White else Color(0xFFD1DDD8),
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 13.dp, vertical = 5.dp)
                                        )
                                    }
                                }
                            }
                        }
                    } else if (!isQrMode) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (!isBookMode) {
                                Surface(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .clickable {
                                            autoCaptureEnabled = !autoCaptureEnabled
                                            autoProgress = 0f
                                        },
                                    shape = RoundedCornerShape(999.dp),
                                    color = if (autoCaptureEnabled) Color(0xE6146B57) else Color(0x5C071512),
                                    border = BorderStroke(1.dp, if (autoCaptureEnabled) Color(0xFF27D99A) else Color(0x55FFFFFF))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            Icons.Rounded.AutoAwesome,
                                            contentDescription = null,
                                            tint = if (autoCaptureEnabled) Color(0xFF27D99A) else Color.White,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Text(
                                            text = if (autoCaptureEnabled) "Auto ON" else "Manual",
                                            color = Color.White,
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                            Surface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .clickable { timerEnabled = !timerEnabled; timerCountdown = 0 },
                                shape = RoundedCornerShape(999.dp),
                                color = if (timerEnabled) Color(0xE6146B57) else Color(0x5C071512),
                                border = BorderStroke(1.dp, if (timerEnabled) Color(0xFF27D99A) else Color(0x55FFFFFF))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Rounded.Timer,
                                        contentDescription = null,
                                        tint = if (timerEnabled) Color(0xFF27D99A) else Color.White,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = if (timerEnabled) "3s" else "Off",
                                        color = Color.White,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            if (maxZoomRatio >= 1.5f) {
                                val isZoomed = zoomRatio >= 1.5f
                                Surface(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .clickable {
                                            val next = if (isZoomed) minZoomRatio else 2f.coerceAtMost(maxZoomRatio)
                                            zoomRatio = next
                                            runCatching { boundCamera?.cameraControl?.setZoomRatio(next) }
                                        },
                                    shape = RoundedCornerShape(999.dp),
                                    color = if (isZoomed) Color(0xE6146B57) else Color(0x5C071512),
                                    border = BorderStroke(1.dp, if (isZoomed) Color(0xFF27D99A) else Color(0x55FFFFFF))
                                ) {
                                    Text(
                                        text = "${"%.1f".format(zoomRatio).removeSuffix(".0")}x",
                                        color = Color.White,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }
                    } else if (isQrMode && maxZoomRatio >= 1.5f) {
                        val isZoomed = zoomRatio >= 1.5f
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .clickable {
                                    val next = if (isZoomed) minZoomRatio else 2f.coerceAtMost(maxZoomRatio)
                                    zoomRatio = next
                                    runCatching { boundCamera?.cameraControl?.setZoomRatio(next) }
                                },
                            shape = RoundedCornerShape(999.dp),
                            color = if (isZoomed) Color(0xE6146B57) else Color(0x5C071512),
                            border = BorderStroke(1.dp, if (isZoomed) Color(0xFF27D99A) else Color(0x55FFFFFF))
                        ) {
                            Text(
                                text = "${"%.1f".format(zoomRatio).removeSuffix(".0")}x",
                                color = Color.White,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        if (hasFrontCamera && hasBackCamera) {
                            Surface(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        lensFacing = if (lensFacing == CameraSelector.LENS_FACING_BACK) {
                                            CameraSelector.LENS_FACING_FRONT
                                        } else {
                                            CameraSelector.LENS_FACING_BACK
                                        }
                                    },
                                shape = CircleShape,
                                color = Color(0x5C071512),
                                border = BorderStroke(1.dp, Color(0x55FFFFFF))
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Rounded.Cameraswitch, contentDescription = "Switch camera", tint = Color.White, modifier = Modifier.size(24.dp))
                                }
                            }
                        } else {
                            Surface(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .clickable { onDismiss(); onOpenGallery() },
                                shape = CircleShape,
                                color = Color(0x5C071512),
                                border = BorderStroke(1.dp, Color(0x55FFFFFF))
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = "Pick photos", tint = Color.White, modifier = Modifier.size(23.dp))
                                }
                            }
                        }

                        // Shutter button with auto-capture stability countdown arc
                        Box(
                            modifier = Modifier.size(82.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            if (!isIdMode && !isQrMode && autoCaptureEnabled && autoProgress > 0f) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    drawArc(
                                        color = Color(0xFF27D99A),
                                        startAngle = -90f,
                                        sweepAngle = 360f * autoProgress,
                                        useCenter = false,
                                        style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round),
                                        size = Size(size.width - 4.dp.toPx(), size.height - 4.dp.toPx()),
                                        topLeft = Offset(2.dp.toPx(), 2.dp.toPx())
                                    )
                                }
                            }
                            Surface(
                                modifier = Modifier
                                    .size(72.dp)
                                    .clip(CircleShape)
                                    .clickable(enabled = !isCapturing && !isQrMode && cameraError == null) { requestShutterClick() },
                                shape = CircleShape,
                                color = Color(0x45071512),
                                border = BorderStroke(1.5.dp, Color(0x88FFFFFF))
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(5.dp)
                                        .clip(CircleShape)
                                        .background(if (isCapturing || isQrMode) Color(0xFF27D99A) else Color.White),
                                    contentAlignment = Alignment.Center
                                ) {
                                if (isCapturing) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(25.dp),
                                        strokeWidth = 2.8.dp,
                                        color = Color(0xFF102B27)
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(50.dp)
                                            .clip(CircleShape)
                                            .background(Color.White)
                                            .padding(3.dp)
                                    ) {
                                        Canvas(modifier = Modifier.fillMaxSize()) {
                                            drawCircle(color = Color(0xFF146B57), style = Stroke(width = 2.dp.toPx()))
                                        }
                                    }
                                }
                                }
                            }
                        }

                        if (isIdMode && idFrontFile != null) {
                            Surface(
                                modifier = Modifier
                                    .height(44.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        idFrontFile?.delete()
                                        idFrontFile = null
                                    },
                                shape = RoundedCornerShape(12.dp),
                                color = Color(0xFF146B57),
                                border = BorderStroke(1.2.dp, Color(0xFF27D99A))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Rounded.Check, contentDescription = null, tint = Color(0xFF27D99A), modifier = Modifier.size(15.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Retake 1", color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        } else if (!isIdMode && sessionScanCount > 0 && lastPage != null) {
                            Surface(
                                modifier = Modifier
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable(onClick = onDismiss),
                                shape = RoundedCornerShape(14.dp),
                                color = Color(0xFF146B57),
                                border = BorderStroke(1.5.dp, Color(0xFF27D99A))
                            ) {
                                Row(
                                    modifier = Modifier.padding(start = 5.dp, end = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(RoundedCornerShape(9.dp))
                                            .background(Color(0xFF102B27))
                                    ) {
                                        TransformedPageImage(
                                            page = lastPage,
                                            repository = repository,
                                            maxSide = 160,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(2.dp))
                                    Text("$sessionScanCount", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
                                }
                            }
                        } else {
                            Surface(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        if (isIdMode) {
                                            idFrontFile?.delete()
                                            idFrontFile = null
                                        }
                                        onDismiss()
                                        onOpenGallery()
                                    },
                                shape = CircleShape,
                                color = Color(0x5C071512),
                                border = BorderStroke(1.dp, Color(0x55FFFFFF))
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = "Choose photos", tint = Color.White, modifier = Modifier.size(23.dp))
                                }
                            }
                        }
                    }
                }
                HorizontalDivider(thickness = 1.dp, color = Color(0x24FFFFFF))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0x22071512))
                        .navigationBarsPadding()
                )
            }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/**
 * Downsamples the Y luminance plane of CameraX ImageProxy respecting sensor rotation
 * across the full frame (avoiding border clipping), reusing [scratch] to minimize GC churn,
 * and runs pure-Kotlin multi-strategy document corner detection.
 */
private fun analyzeDocumentBounds(proxy: ImageProxy, scratch: LumaScratch, cropSensitivity: Int = 50): LiveOverlayQuad? {
    val plane = proxy.planes.firstOrNull() ?: return null
    val srcW = proxy.width
    val srcH = proxy.height
    if (srcW < 24 || srcH < 24) return null

    val rowStride = plane.rowStride
    val pixelStride = plane.pixelStride
    val buffer = plane.buffer
    val limit = buffer.limit()
    buffer.rewind()

    val rot = ((proxy.imageInfo.rotationDegrees % 360) + 360) % 360
    val rotW = if (rot == 90 || rot == 270) srcH else srcW
    val rotH = if (rot == 90 || rot == 270) srcW else srcH
    val targetLong = 180.0
    val scale = min(1.0, targetLong / max(rotW, rotH))
    val dstW = (rotW * scale).toInt().coerceAtLeast(24)
    val dstH = (rotH * scale).toInt().coerceAtLeast(24)

    val luma = scratch.ensure(dstW * dstH)
    val maxSx = (srcW - 1).toDouble()
    val maxSy = (srcH - 1).toDouble()
    val denomX = (dstW - 1).coerceAtLeast(1).toDouble()
    val denomY = (dstH - 1).coerceAtLeast(1).toDouble()

    for (dy in 0 until dstH) {
        val v = dy / denomY
        val dstRow = dy * dstW
        for (dx in 0 until dstW) {
            val u = dx / denomX
            val sx: Int
            val sy: Int
            when (rot) {
                90 -> {
                    sx = (v * maxSx).toInt()
                    sy = ((1.0 - u) * maxSy).toInt()
                }
                180 -> {
                    sx = ((1.0 - u) * maxSx).toInt()
                    sy = ((1.0 - v) * maxSy).toInt()
                }
                270 -> {
                    sx = ((1.0 - v) * maxSx).toInt()
                    sy = (u * maxSy).toInt()
                }
                else -> {
                    sx = (u * maxSx).toInt()
                    sy = (v * maxSy).toInt()
                }
            }
            val pos = sy.coerceIn(0, srcH - 1) * rowStride + sx.coerceIn(0, srcW - 1) * pixelStride
            luma[dstRow + dx] = if (pos in 0 until limit) buffer.get(pos) else 0
        }
    }
    buffer.rewind()

    val detected = GeometryProcessor.detectDocumentQuadFromLuma(luma, dstW, dstH, scratch.workspace, sensitivity = cropSensitivity)
    if (!detected.foundDocument || detected.confidence < 0.30f) return null

    val normalized = detected.quad.map { pt ->
        PointD(
            (pt.x / dstW.toDouble()).coerceIn(0.0, 1.0),
            (pt.y / dstH.toDouble()).coerceIn(0.0, 1.0)
        )
    }
    return LiveOverlayQuad(
        normalizedPoints = normalized,
        confidence = detected.confidence,
        analysisWidth = rotW,
        analysisHeight = rotH
    )
}
