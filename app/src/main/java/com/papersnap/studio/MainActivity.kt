package com.papersnap.studio

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import android.provider.Settings
import android.view.KeyEvent
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.FolderCopy
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import com.papersnap.studio.core.DocumentLibraryCodec
import com.papersnap.studio.core.ExpiryReminderHelper
import com.papersnap.studio.core.ExportFormat
import com.papersnap.studio.core.LocalAppStrings
import com.papersnap.studio.core.LocalizedStrings
import com.papersnap.studio.core.SavedDocument
import com.papersnap.studio.core.SignatureKind
import com.papersnap.studio.core.sanitizeFileName
import android.app.DatePickerDialog
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import java.util.Calendar
import com.papersnap.studio.ui.PaperSnapViewModel
import com.papersnap.studio.ui.StudioTab
import com.papersnap.studio.ui.components.AboutDialog
import com.papersnap.studio.ui.components.AppLockOverlay
import com.papersnap.studio.ui.components.BatchWatermarkDialog
import com.papersnap.studio.ui.components.BusinessCardDialog
import com.papersnap.studio.ui.components.CameraScanMode
import com.papersnap.studio.ui.components.CropStraightenDialog
import com.papersnap.studio.ui.components.DocumentDiffDialog
import com.papersnap.studio.ui.components.DocumentViewerDialog
import com.papersnap.studio.ui.components.EditFolderDialog
import com.papersnap.studio.ui.components.ExpenseDashboardDialog
import com.papersnap.studio.ui.components.ExpiryChecklistDialog
import com.papersnap.studio.ui.components.ExportActionSheetOverlay
import com.papersnap.studio.ui.components.ExportSheetMode
import com.papersnap.studio.ui.components.FolderColorPalette
import androidx.core.content.FileProvider
import com.papersnap.studio.ui.components.IdCardPreviewDialog
import com.papersnap.studio.ui.components.ImageSourcePickerModal
import com.papersnap.studio.ui.components.InAppCameraDialog
import com.papersnap.studio.ui.components.LanTransferDialog
import com.papersnap.studio.ui.components.LocalSavedSignatures
import com.papersnap.studio.ui.components.ManageFoldersDialog
import com.papersnap.studio.ui.components.MarginTrimDialog
import com.papersnap.studio.ui.components.PageCompareDialog
import com.papersnap.studio.ui.components.PageMarkupDialog
import com.papersnap.studio.ui.components.PageVersionHistoryDialog
import com.papersnap.studio.ui.components.PaperSnapTopBar
import com.papersnap.studio.ui.components.PassportPhotoDialog
import com.papersnap.studio.ui.components.PdfCompressorDialog
import com.papersnap.studio.ui.components.PdfPageExtractorDialog
import com.papersnap.studio.ui.components.ProofCollageDialog
import com.papersnap.studio.ui.components.QrGeneratorDialog
import com.papersnap.studio.ui.components.QrLogDialog
import com.papersnap.studio.ui.components.ReorderPagesDialog
import com.papersnap.studio.ui.components.RgbColorPickerDialog
import com.papersnap.studio.ui.components.RgbSwatchButton
import com.papersnap.studio.ui.components.SettingsDialog
import com.papersnap.studio.ui.components.SignatureStampManagerDialog
import com.papersnap.studio.ui.components.SplitDocumentDialog
import com.papersnap.studio.ui.screens.DocsScreen
import com.papersnap.studio.ui.screens.EditScreen
import com.papersnap.studio.ui.screens.ExportScreen
import com.papersnap.studio.ui.screens.PagesScreen
import com.papersnap.studio.ui.screens.textFieldColors
import com.papersnap.studio.ui.theme.PaperSnapColors
import com.papersnap.studio.ui.theme.PaperSnapTheme
import com.papersnap.studio.widget.ExpenseWidgetProvider
import com.papersnap.studio.widget.PaperSnapWidgetProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class MainActivity : ComponentActivity() {

    private val viewModel: PaperSnapViewModel by viewModels()
    private var showCameraPermissionDialog by mutableStateOf(false)
    private var cameraVolumeShutterTick by mutableIntStateOf(0)
    private var pendingCameraNewDoc = false
    private var pendingCameraMode = CameraScanMode.DOCUMENT
    private var pendingCameraAction = PendingCameraAction.SCANNER
    private var imageSourcePickerTarget by mutableStateOf<ImageSourceTarget?>(null)
    private var pendingSignatureCameraUri: Uri? = null
    private var pendingPhotoPickerNewDoc = false
    private var pendingSignatureUploadKind = SignatureKind.SIGNATURE
    private var pendingBackupPassword: String? = null
    private var pendingRestorePassword: String? = null
    private var pendingSaveMimeType: String = "*/*"
    private var pendingSaveSourceFile: File? = null
    private var pendingSaveMultiFiles: List<File> = emptyList()
    private var pendingSaveMultiMimeType: String = "image/jpeg"

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) {
            viewModel.showToast("Enable notifications in Android Settings to receive reminders")
        }
    }

    private val cameraPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            if (pendingCameraAction == PendingCameraAction.SIGNATURE_IMAGE) {
                launchSignatureCameraInternal(pendingSignatureUploadKind)
            } else {
                viewModel.openInAppCamera(createNewDocument = pendingCameraNewDoc, scanMode = pendingCameraMode)
            }
        } else if (!shouldShowRequestPermissionRationale(Manifest.permission.CAMERA)) {
            showCameraPermissionDialog = true
        } else {
            viewModel.showToast("Camera permission is needed to capture photos inside PaperSnap")
        }
    }

    private val takeSignaturePictureLauncher = registerForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingSignatureCameraUri
        pendingSignatureCameraUri = null
        if (success && uri != null) {
            viewModel.loadPendingSignatureFromUri(uri, pendingSignatureUploadKind)
        }
    }

    private val pickPhotosLauncher = registerForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(maxItems = 30)
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.addPhotosFromUris(uris, createNewDoc = pendingPhotoPickerNewDoc)
        }
    }

    private val importPdfLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val stream = contentResolver.openInputStream(uri)
            if (stream != null) {
                val name = resolveDisplayName(uri) ?: "Imported PDF"
                viewModel.importPdfFromStream(stream, name)
            } else {
                Toast.makeText(this, "Could not open selected PDF", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private val mergeExternalPdfsLauncher = registerForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            val items = uris.map { uri -> uri to (resolveDisplayName(uri) ?: "PDF") }
            viewModel.mergeExternalPdfsFromUris(items)
        }
    }

    private val extractPdfLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val stream = contentResolver.openInputStream(uri)
            if (stream != null) {
                val name = resolveDisplayName(uri) ?: "Selected PDF"
                viewModel.openPdfExtractor(stream, name)
            } else {
                Toast.makeText(this, "Could not open selected PDF", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private val compressPdfLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val stream = contentResolver.openInputStream(uri)
            if (stream != null) {
                val name = resolveDisplayName(uri) ?: "Selected PDF"
                viewModel.openPdfCompressor(stream, name)
            } else {
                Toast.makeText(this, "Could not open selected PDF", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private val recordAudioPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.toggleRecordVoiceMemo()
        } else {
            viewModel.showToast("Microphone permission is required to record voice memos")
        }
    }

    private val pickSignatureImageLauncher = registerForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.loadPendingSignatureFromUri(uri, pendingSignatureUploadKind)
        }
    }

    private val pickDefaultSaveFolderLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        if (treeUri == null) return@registerForActivityResult
        runCatching {
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            contentResolver.takePersistableUriPermission(treeUri, flags)
        }
        val label = runCatching {
            DocumentLibraryCodec.formatTreeFolderLabel(DocumentsContract.getTreeDocumentId(treeUri))
        }.getOrElse { "Selected folder" }
        viewModel.setDefaultSaveFolder(treeUri.toString(), label)
    }

    private val importProjectLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val stream = contentResolver.openInputStream(uri)
            if (stream != null) {
                viewModel.importProjectFromStream(stream)
            } else {
                Toast.makeText(this, "Could not open selected file", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private val saveProjectLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            val stream = contentResolver.openOutputStream(uri)
            if (stream != null) {
                viewModel.saveProjectToStream(stream)
            } else {
                Toast.makeText(this, "Could not create project file", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private val saveBackupLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        val pw = pendingBackupPassword
        pendingBackupPassword = null
        if (uri != null && !pw.isNullOrEmpty()) {
            val stream = contentResolver.openOutputStream(uri)
            if (stream != null) {
                viewModel.createEncryptedBackup(pw, stream)
            } else {
                Toast.makeText(this, "Could not create backup file", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private val openBackupLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        val pw = pendingRestorePassword
        pendingRestorePassword = null
        if (uri != null && !pw.isNullOrEmpty()) {
            val stream = contentResolver.openInputStream(uri)
            if (stream != null) {
                viewModel.restoreEncryptedBackup(pw, stream)
            } else {
                Toast.makeText(this, "Could not open backup file", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private val savePdfLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) {
            val stream = contentResolver.openOutputStream(uri)
            if (stream != null) {
                viewModel.saveLastPdfToStream(stream)
            } else {
                Toast.makeText(this, "Could not create PDF file", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private val saveGenericFileLauncher = registerForActivityResult(
        object : ActivityResultContracts.CreateDocument("*/*") {
            override fun createIntent(context: Context, input: String): Intent =
                super.createIntent(context, input).apply { type = pendingSaveMimeType }
        }
    ) { uri ->
        val source = pendingSaveSourceFile
        pendingSaveSourceFile = null
        if (uri != null && source != null && source.exists()) {
            val stream = contentResolver.openOutputStream(uri)
            if (stream != null) {
                viewModel.saveFileToStream(source, stream)
            } else {
                Toast.makeText(this, "Could not create destination file", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private val saveFolderLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        val files = pendingSaveMultiFiles
        val mimeType = pendingSaveMultiMimeType
        pendingSaveMultiFiles = emptyList()
        if (treeUri == null || files.isEmpty()) return@registerForActivityResult
        lifecycleScope.launch {
            val savedCount = writeFilesToTreeUri(treeUri, files, mimeType)
            if (savedCount > 0) {
                Toast.makeText(this@MainActivity, "Saved $savedCount file(s) to folder", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(this@MainActivity, "Could not save files to selected folder", Toast.LENGTH_SHORT).show()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIncomingIntent(intent)

        setContent {
            val state by viewModel.uiState.collectAsState()
            androidx.compose.runtime.LaunchedEffect(state.appSettings.blockScreenshots) {
                if (state.appSettings.blockScreenshots) {
                    window.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
                } else {
                    window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
                }
            }
            val appStrings = remember(state.appSettings.language) {
                LocalizedStrings.forLanguage(state.appSettings.language)
            }
            val sigMap = state.signaturesMap

            PaperSnapTheme(
                themeMode = state.appSettings.themeMode,
                accentTheme = state.appSettings.accentTheme
            ) {
                CompositionLocalProvider(
                    LocalAppStrings provides appStrings,
                    LocalSavedSignatures provides sigMap
                ) {
                    PaperSnapApp(
                        lifecycleOwner = this@MainActivity,
                        viewModel = viewModel,
                        volumeShutterSignal = cameraVolumeShutterTick,
                        showCameraPermissionDialog = showCameraPermissionDialog,
                        onDismissCameraPermissionDialog = { showCameraPermissionDialog = false },
                        onOpenAppSettings = ::openAppSettings,
                        onLaunchCamera = { createNew -> launchCamera(createNew, CameraScanMode.DOCUMENT) },
                        onLaunchIdCardCamera = { launchCamera(createNewDocument = true, scanMode = CameraScanMode.ID_CARD) },
                        onLaunchQrCamera = { launchCamera(createNewDocument = true, scanMode = CameraScanMode.QR_SCAN) },
                        onPickPhotos = { createNew -> launchPhotoPicker(createNew) },
                        onPickPhotosDirect = ::launchPhotosGalleryDirect,
                        onPickSignatureImage = ::launchSignatureImagePicker,
                        onPickDefaultSaveFolder = { pickDefaultSaveFolderLauncher.launch(null) },
                        onPinDocToHome = ::pinDocumentToHomeScreen,
                        onEnsureNotificationPermission = ::ensureNotificationPermissionIfNeeded,
                        onImportPdf = { importPdfLauncher.launch(arrayOf("application/pdf")) },
                        onMergePdfFiles = { mergeExternalPdfsLauncher.launch(arrayOf("application/pdf")) },
                        onExtractPdfPages = { extractPdfLauncher.launch(arrayOf("application/pdf")) },
                        onCompressPdf = { compressPdfLauncher.launch(arrayOf("application/pdf")) },
                        onRequestVoiceMemoRecord = ::requestVoiceMemoRecord,
                        onInsertContact = ::openContactsInsert,
                        onOpenExternalUrl = ::openExternalUrl,
                        onImportProject = ::launchProjectImport,
                        onSaveProject = ::launchProjectSave,
                        onLaunchEncryptedBackup = { pw ->
                            val fileName = com.papersnap.studio.core.BackupFileNaming.formatBackupFileName(
                                viewModel.uiState.value.appSettings.backupFileNameTemplate
                            )
                            val hasDefaultFolder = resolveWritableDefaultFolder() != null
                            if (hasDefaultFolder) {
                                viewModel.createEncryptedBackupForDefaultFolder(pw, fileName)
                            } else {
                                pendingBackupPassword = pw
                                saveBackupLauncher.launch(fileName)
                            }
                        },
                        onLaunchRestoreBackup = { pw ->
                            pendingRestorePassword = pw
                            openBackupLauncher.launch(arrayOf("*/*"))
                        },
                        onSharePdfPath = ::sharePdfFile,
                        onShareImages = ::shareImageFiles,
                        onPrintPdf = { path, name -> viewModel.repository.printPdfFile(this, path, name) },
                        onOpenPdf = ::openLastPdf,
                        onSavePdfCopy = ::launchPdfSave,
                        onSaveSingleFile = ::saveSingleFileWithDefaultFolder,
                        onSaveMultipleFiles = ::saveMultipleFilesWithDefaultFolder
                    )

                    imageSourcePickerTarget?.let { target ->
                        val (modalTitle, modalSubtitle) = when (target) {
                            is ImageSourceTarget.Photos ->
                                "Add photo" to "Capture a page with Camera or pick from Gallery"
                            is ImageSourceTarget.SignatureImage ->
                                (if (target.kind == SignatureKind.STAMP) "Add stamp / logo" else "Add signature") to
                                    "Capture with Camera or choose an image (bg removed & crop before saving)"
                        }
                        ImageSourcePickerModal(
                            title = modalTitle,
                            subtitle = modalSubtitle,
                            onPickCamera = {
                                imageSourcePickerTarget = null
                                when (target) {
                                    is ImageSourceTarget.Photos -> launchCamera(target.createNewDoc, CameraScanMode.DOCUMENT)
                                    is ImageSourceTarget.SignatureImage -> launchSignatureCamera(target.kind)
                                }
                            },
                            onPickGallery = {
                                imageSourcePickerTarget = null
                                when (target) {
                                    is ImageSourceTarget.Photos -> launchPhotosGalleryDirect(target.createNewDoc)
                                    is ImageSourceTarget.SignatureImage -> launchSignatureGalleryDirect(target.kind)
                                }
                            },
                            onDismiss = { imageSourcePickerTarget = null }
                        )
                    }
                }
            }
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        val snap = viewModel.uiState.value
        if (snap.showInAppCamera && snap.isAppUnlocked && snap.appSettings.volumeShutterEnabled &&
            (keyCode == KeyEvent.KEYCODE_VOLUME_UP || keyCode == KeyEvent.KEYCODE_VOLUME_DOWN)
        ) {
            cameraVolumeShutterTick++
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingIntent(intent)
    }

    override fun onStart() {
        super.onStart()
        viewModel.onAppForegrounded()
    }

    override fun onStop() {
        super.onStop()
        viewModel.onAppBackgrounded()
        viewModel.flushLibrarySave()
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        when (intent.action) {
            ACTION_OPEN_DOC -> {
                val docId = intent.getStringExtra(EXTRA_DOC_ID) ?: return
                viewModel.openDocumentFromShortcut(docId)
            }
            PaperSnapWidgetProvider.ACTION_QUICK_SCAN -> {
                launchCamera(createNewDocument = true, scanMode = CameraScanMode.DOCUMENT)
            }
            PaperSnapWidgetProvider.ACTION_SCAN_ID -> {
                launchCamera(createNewDocument = true, scanMode = CameraScanMode.ID_CARD)
            }
            PaperSnapWidgetProvider.ACTION_SCAN_QR -> {
                launchCamera(createNewDocument = true, scanMode = CameraScanMode.QR_SCAN)
            }
            ExpenseWidgetProvider.ACTION_OPEN_EXPENSES -> {
                viewModel.openExpenseDashboardDialog()
            }
            Intent.ACTION_VIEW -> {
                val uri = intent.data ?: return
                val mime = intent.type?.takeIf { it.isNotBlank() }
                    ?: contentResolver.getType(uri).orEmpty()
                val name = resolveDisplayName(uri) ?: "Opened document"
                if (mime == "application/pdf" || name.endsWith(".pdf", ignoreCase = true)) {
                    contentResolver.openInputStream(uri)?.let { stream ->
                        viewModel.importPdfFromStream(stream, name)
                    }
                } else if (mime.startsWith("image/")) {
                    viewModel.addPhotosFromUris(listOf(uri), createNewDoc = true)
                }
            }
            Intent.ACTION_SEND -> {
                val type = intent.type.orEmpty()
                val uri = getStreamParcelable(intent) ?: return
                if (type.startsWith("image/")) {
                    viewModel.addPhotosFromUris(listOf(uri), createNewDoc = true)
                } else if (type == "application/pdf") {
                    contentResolver.openInputStream(uri)?.let { stream ->
                        viewModel.importPdfFromStream(stream, resolveDisplayName(uri) ?: "Shared PDF")
                    }
                }
            }
            Intent.ACTION_SEND_MULTIPLE -> {
                val uris = getStreamParcelableList(intent)
                if (uris.isNotEmpty()) {
                    viewModel.addPhotosFromUris(uris, createNewDoc = true)
                }
            }
        }
    }

    private fun ensureNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    private fun pinDocumentToHomeScreen(doc: SavedDocument) {
        if (!ShortcutManagerCompat.isRequestPinShortcutSupported(this)) {
            viewModel.showToast("Your launcher does not support pinned shortcuts")
            return
        }
        val shortcutIntent = Intent(this, MainActivity::class.java).apply {
            action = ACTION_OPEN_DOC
            putExtra(EXTRA_DOC_ID, doc.id)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val label = doc.title.take(24).ifBlank { "PaperSnap Doc" }
        val info = ShortcutInfoCompat.Builder(this, "doc_${doc.id}")
            .setShortLabel(label)
            .setLongLabel(doc.title.ifBlank { "PaperSnap Document" })
            .setIcon(IconCompat.createWithResource(this, R.mipmap.ic_launcher))
            .setIntent(shortcutIntent)
            .build()
        val ok = runCatching {
            ShortcutManagerCompat.requestPinShortcut(this, info, null)
        }.getOrDefault(false)
        viewModel.showToast(
            if (ok) "Home screen shortcut requested for \"$label\"" else "Could not create shortcut"
        )
    }

    @Suppress("DEPRECATION")
    private fun getStreamParcelable(intent: Intent): Uri? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
        } else {
            intent.getParcelableExtra(Intent.EXTRA_STREAM)
        }

    @Suppress("DEPRECATION")
    private fun getStreamParcelableList(intent: Intent): List<Uri> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java).orEmpty()
        } else {
            intent.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM).orEmpty()
        }

    private fun resolveDisplayName(uri: Uri): String? = runCatching {
        contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull()

    private fun launchCamera(createNewDocument: Boolean, scanMode: CameraScanMode = CameraScanMode.DOCUMENT) {
        pendingCameraAction = PendingCameraAction.SCANNER
        pendingCameraNewDoc = createNewDocument
        pendingCameraMode = scanMode
        val granted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            viewModel.openInAppCamera(createNewDocument = createNewDocument, scanMode = scanMode)
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    private fun openAppSettings() {
        showCameraPermissionDialog = false
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", packageName, null)
        }
        startActivity(intent)
    }

    private fun launchPhotoPicker(createNewDocument: Boolean) {
        imageSourcePickerTarget = ImageSourceTarget.Photos(createNewDocument)
    }

    private fun launchPhotosGalleryDirect(createNewDocument: Boolean) {
        pendingPhotoPickerNewDoc = createNewDocument
        runCatching {
            pickPhotosLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        }.onFailure {
            Toast.makeText(this, "Photo picker unavailable", Toast.LENGTH_SHORT).show()
        }
    }

    private fun launchSignatureImagePicker(kind: SignatureKind) {
        imageSourcePickerTarget = ImageSourceTarget.SignatureImage(kind)
    }

    private fun launchSignatureGalleryDirect(kind: SignatureKind) {
        pendingSignatureUploadKind = kind
        runCatching {
            pickSignatureImageLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        }.onFailure {
            Toast.makeText(this, "Photo picker unavailable", Toast.LENGTH_SHORT).show()
        }
    }

    private fun launchSignatureCamera(kind: SignatureKind) {
        pendingCameraAction = PendingCameraAction.SIGNATURE_IMAGE
        pendingSignatureUploadKind = kind
        val granted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            launchSignatureCameraInternal(kind)
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    private fun launchSignatureCameraInternal(kind: SignatureKind) {
        pendingSignatureUploadKind = kind
        runCatching {
            val dir = File(cacheDir, "camera").apply { mkdirs() }
            val file = File(dir, "capture_sig_${System.currentTimeMillis()}.jpg")
            val uri = FileProvider.getUriForFile(this, "${packageName}.fileprovider", file)
            pendingSignatureCameraUri = uri
            takeSignaturePictureLauncher.launch(uri)
        }.onFailure {
            pendingSignatureCameraUri = null
            Toast.makeText(this, "Camera unavailable", Toast.LENGTH_SHORT).show()
        }
    }

    private suspend fun writeFilesToTreeUri(treeUri: Uri, files: List<File>, mimeType: String): Int =
        withContext(Dispatchers.IO) {
            val parentUri = DocumentsContract.buildDocumentUriUsingTree(
                treeUri,
                DocumentsContract.getTreeDocumentId(treeUri)
            )
            var count = 0
            for (file in files) {
                if (!file.exists()) continue
                runCatching {
                    val docUri = DocumentsContract.createDocument(contentResolver, parentUri, mimeType, file.name)
                        ?: return@runCatching
                    contentResolver.openOutputStream(docUri)?.use { out ->
                        file.inputStream().use { input -> input.copyTo(out) }
                    }
                    count++
                }
            }
            count
        }

    private fun resolveWritableDefaultFolder(): Pair<Uri, String>? {
        val settings = viewModel.uiState.value.appSettings
        val raw = settings.defaultSaveFolderUri ?: return null
        val uri = runCatching { Uri.parse(raw) }.getOrNull() ?: return null
        val hasPerm = contentResolver.persistedUriPermissions.any {
            it.uri == uri && it.isWritePermission
        }
        return if (hasPerm) uri to (settings.defaultSaveFolderLabel ?: "default folder") else null
    }

    private fun saveSingleFileWithDefaultFolder(file: File, suggestedName: String, mimeType: String) {
        val defaultFolder = resolveWritableDefaultFolder()
        if (defaultFolder != null) {
            val (treeUri, label) = defaultFolder
            lifecycleScope.launch {
                val ok = withContext(Dispatchers.IO) {
                    runCatching {
                        val parentUri = DocumentsContract.buildDocumentUriUsingTree(
                            treeUri,
                            DocumentsContract.getTreeDocumentId(treeUri)
                        )
                        val docUri = DocumentsContract.createDocument(contentResolver, parentUri, mimeType, suggestedName)
                            ?: return@runCatching false
                        contentResolver.openOutputStream(docUri)?.use { out ->
                            file.inputStream().use { input -> input.copyTo(out) }
                        } ?: return@runCatching false
                        true
                    }.getOrDefault(false)
                }
                if (ok) {
                    viewModel.showToast("Saved $suggestedName to $label")
                } else {
                    Toast.makeText(this@MainActivity, "Default folder unavailable — pick location", Toast.LENGTH_SHORT).show()
                    pendingSaveSourceFile = file
                    pendingSaveMimeType = mimeType
                    saveGenericFileLauncher.launch(suggestedName)
                }
            }
            return
        }
        if (viewModel.uiState.value.appSettings.defaultSaveFolderUri != null) {
            Toast.makeText(this, "Folder permission expired — pick location", Toast.LENGTH_SHORT).show()
        }
        pendingSaveSourceFile = file
        pendingSaveMimeType = mimeType
        saveGenericFileLauncher.launch(suggestedName)
    }

    private fun saveMultipleFilesWithDefaultFolder(files: List<File>, mimeType: String) {
        val defaultFolder = resolveWritableDefaultFolder()
        if (defaultFolder != null) {
            val (treeUri, label) = defaultFolder
            lifecycleScope.launch {
                val savedCount = writeFilesToTreeUri(treeUri, files, mimeType)
                if (savedCount > 0) {
                    viewModel.showToast("Saved $savedCount file(s) to $label")
                } else {
                    Toast.makeText(this@MainActivity, "Default folder unavailable — pick folder", Toast.LENGTH_SHORT).show()
                    pendingSaveMultiFiles = files
                    pendingSaveMultiMimeType = mimeType
                    saveFolderLauncher.launch(null)
                }
            }
            return
        }
        if (viewModel.uiState.value.appSettings.defaultSaveFolderUri != null) {
            Toast.makeText(this, "Folder permission expired — pick folder", Toast.LENGTH_SHORT).show()
        }
        pendingSaveMultiFiles = files
        pendingSaveMultiMimeType = mimeType
        saveFolderLauncher.launch(null)
    }

    private fun launchProjectImport() {
        importProjectLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
    }

    private fun launchProjectSave() {
        val name = "${sanitizeFileName(viewModel.uiState.value.pdfSettings.fileName)}.papersnap.json"
        saveProjectLauncher.launch(name)
    }

    private fun launchPdfSave() {
        val last = viewModel.uiState.value.lastExport ?: return
        val file = File(last.absolutePath)
        if (!file.exists()) {
            savePdfLauncher.launch(last.fileName)
            return
        }
        saveSingleFileWithDefaultFolder(file, last.fileName, "application/pdf")
    }

    private fun sharePdfFile(absolutePath: String, fileName: String) {
        val file = File(absolutePath)
        if (!file.exists()) return
        val uri = viewModel.repository.fileProviderUri(file)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, fileName)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        startActivity(Intent.createChooser(shareIntent, "Share PDF"))
    }

    private fun shareImageFiles(files: List<File>, mimeType: String) {
        if (files.isEmpty()) return
        val uris = ArrayList(files.map { viewModel.repository.fileProviderUri(it) })
        val intent = if (uris.size == 1) {
            Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, uris[0])
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        } else {
            Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = mimeType
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
        startActivity(Intent.createChooser(intent, "Share file"))
    }

    private fun openLastPdf() {
        val last = viewModel.uiState.value.lastExport ?: return
        val file = File(last.absolutePath)
        if (!file.exists()) return
        val uri = viewModel.repository.fileProviderUri(file)
        val viewIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/pdf")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        try {
            startActivity(viewIntent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, "No PDF viewer app installed", Toast.LENGTH_SHORT).show()
        }
    }

    private fun requestVoiceMemoRecord() {
        if (viewModel.uiState.value.isRecordingVoiceMemo) {
            viewModel.toggleRecordVoiceMemo()
            return
        }
        val granted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            viewModel.toggleRecordVoiceMemo()
        } else {
            recordAudioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    private fun openContactsInsert(card: com.papersnap.studio.core.ParsedBusinessCard) {
        val intent = Intent(android.provider.ContactsContract.Intents.Insert.ACTION).apply {
            type = android.provider.ContactsContract.RawContacts.CONTENT_TYPE
            if (card.name.isNotBlank()) putExtra(android.provider.ContactsContract.Intents.Insert.NAME, card.name)
            if (card.company.isNotBlank()) putExtra(android.provider.ContactsContract.Intents.Insert.COMPANY, card.company)
            if (card.jobTitle.isNotBlank()) putExtra(android.provider.ContactsContract.Intents.Insert.JOB_TITLE, card.jobTitle)
            card.phones.firstOrNull()?.let { putExtra(android.provider.ContactsContract.Intents.Insert.PHONE, it) }
            card.phones.getOrNull(1)?.let { putExtra(android.provider.ContactsContract.Intents.Insert.SECONDARY_PHONE, it) }
            card.emails.firstOrNull()?.let { putExtra(android.provider.ContactsContract.Intents.Insert.EMAIL, it) }
            if (card.address.isNotBlank()) putExtra(android.provider.ContactsContract.Intents.Insert.POSTAL, card.address)
            if (card.website.isNotBlank()) putExtra(android.provider.ContactsContract.Intents.Insert.NOTES, "Website: ${card.website}")
        }
        runCatching { startActivity(intent) }.onFailure {
            Toast.makeText(this, "No Contacts app available", Toast.LENGTH_SHORT).show()
        }
    }

    private fun openExternalUrl(url: String) {
        val parsed = runCatching { Uri.parse(url) }.getOrNull() ?: return
        runCatching { startActivity(Intent(Intent.ACTION_VIEW, parsed)) }.onFailure {
            Toast.makeText(this, "Could not open link", Toast.LENGTH_SHORT).show()
        }
    }

    companion object {
        const val ACTION_OPEN_DOC = "com.papersnap.studio.ACTION_OPEN_DOC"
        const val EXTRA_DOC_ID = "extra_doc_id"
    }
}

private enum class PendingCameraAction { SCANNER, SIGNATURE_IMAGE }

private sealed class ImageSourceTarget {
    data class Photos(val createNewDoc: Boolean) : ImageSourceTarget()
    data class SignatureImage(val kind: SignatureKind) : ImageSourceTarget()
}

@Composable
private fun PaperSnapApp(
    lifecycleOwner: LifecycleOwner,
    viewModel: PaperSnapViewModel,
    volumeShutterSignal: Int = 0,
    showCameraPermissionDialog: Boolean,
    onDismissCameraPermissionDialog: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onLaunchCamera: (createNewDoc: Boolean) -> Unit,
    onLaunchIdCardCamera: () -> Unit,
    onLaunchQrCamera: () -> Unit,
    onPickPhotos: (createNewDoc: Boolean) -> Unit,
    onPickPhotosDirect: (createNewDoc: Boolean) -> Unit = onPickPhotos,
    onPickSignatureImage: (SignatureKind) -> Unit,
    onPickDefaultSaveFolder: () -> Unit,
    onPinDocToHome: (SavedDocument) -> Unit,
    onEnsureNotificationPermission: () -> Unit,
    onImportPdf: () -> Unit,
    onMergePdfFiles: () -> Unit,
    onExtractPdfPages: () -> Unit,
    onCompressPdf: () -> Unit,
    onRequestVoiceMemoRecord: () -> Unit,
    onInsertContact: (com.papersnap.studio.core.ParsedBusinessCard) -> Unit,
    onOpenExternalUrl: (String) -> Unit,
    onImportProject: () -> Unit,
    onSaveProject: () -> Unit,
    onLaunchEncryptedBackup: (password: String) -> Unit,
    onLaunchRestoreBackup: (password: String) -> Unit,
    onSharePdfPath: (absolutePath: String, fileName: String) -> Unit,
    onShareImages: (files: List<File>, mimeType: String) -> Unit,
    onPrintPdf: (absolutePath: String, jobName: String) -> Unit,
    onOpenPdf: () -> Unit,
    onSavePdfCopy: () -> Unit,
    onSaveSingleFile: (file: File, suggestedName: String, mimeType: String) -> Unit,
    onSaveMultipleFiles: (files: List<File>, mimeType: String) -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    val strings = LocalAppStrings.current
    val snackbarHostState = remember { SnackbarHostState() }

    var showBackupPasswordPrompt by remember { mutableStateOf(false) }
    var showRestorePasswordPrompt by remember { mutableStateOf(false) }

    LaunchedEffect(state.toastMessage) {
        val msg = state.toastMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.consumeToast()
    }

    LaunchedEffect(state.sharePdfRequest) {
        val req = state.sharePdfRequest ?: return@LaunchedEffect
        onSharePdfPath(req.absolutePath, req.fileName)
        viewModel.consumeSharePdfRequest()
    }

    val localContext = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(state.openPdfRequest) {
        val req = state.openPdfRequest ?: return@LaunchedEffect
        val file = File(req.absolutePath)
        if (file.exists()) {
            val uri = viewModel.repository.fileProviderUri(file)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/pdf")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { localContext.startActivity(intent) }
                .onFailure { viewModel.showToast("No PDF viewer app installed") }
        }
        viewModel.consumeOpenPdfRequest()
    }

    LaunchedEffect(state.shareImagesRequest) {
        val req = state.shareImagesRequest ?: return@LaunchedEffect
        onShareImages(req.files, req.mimeType)
        viewModel.consumeShareImagesRequest()
    }

    LaunchedEffect(state.saveFileRequest) {
        val req = state.saveFileRequest ?: return@LaunchedEffect
        onSaveSingleFile(req.file, req.suggestedName, req.mimeType)
        viewModel.consumeSaveFileRequest()
    }

    LaunchedEffect(state.saveMultipleFilesRequest) {
        val req = state.saveMultipleFilesRequest ?: return@LaunchedEffect
        onSaveMultipleFiles(req.files, req.mimeType)
        viewModel.consumeSaveMultipleFilesRequest()
    }

    LaunchedEffect(state.printPdfRequest) {
        val req = state.printPdfRequest ?: return@LaunchedEffect
        onPrintPdf(req.absolutePath, req.jobName)
        viewModel.consumePrintPdfRequest()
    }

    Box(modifier = Modifier.fillMaxSize()) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(PaperSnapColors.BgCanvas)
        ) {
            val isWide = maxWidth >= 840.dp

            Scaffold(
                containerColor = PaperSnapColors.BgCanvas,
                topBar = {
                    PaperSnapTopBar(
                        onOpenAbout = viewModel::openAbout,
                        onOpenSettings = viewModel::openSettings
                    )
                },
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                floatingActionButton = {
                    if (!isWide && (state.activeTab == StudioTab.DOCS || (state.activeTab == StudioTab.PAGES && state.pages.isNotEmpty()))) {
                        FloatingActionButton(
                            onClick = { onLaunchCamera(state.activeTab == StudioTab.DOCS) },
                            containerColor = PaperSnapColors.BrandGreen,
                            contentColor = Color.White,
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Icon(Icons.Rounded.CameraAlt, contentDescription = "Scan page")
                        }
                    }
                },
                bottomBar = {
                    if (!isWide) {
                        val activeIcon = when (state.activeTab) {
                            StudioTab.DOCS -> Icons.Rounded.FolderCopy
                            StudioTab.PAGES -> Icons.Rounded.Description
                            StudioTab.EDIT -> Icons.Rounded.Tune
                            StudioTab.EXPORT -> Icons.Rounded.PictureAsPdf
                        }
                        val activeLabel = when (state.activeTab) {
                            StudioTab.DOCS -> strings.tabDocs
                            StudioTab.PAGES -> strings.tabPages
                            StudioTab.EDIT -> strings.tabEdit
                            StudioTab.EXPORT -> strings.tabExport
                        }
                        val activeBadge = when (state.activeTab) {
                            StudioTab.DOCS -> state.liveDocumentsCount
                            StudioTab.PAGES -> state.pages.size
                            else -> 0
                        }
                        val activeHint = when (state.activeTab) {
                            StudioTab.DOCS -> strings.hintDocs
                            StudioTab.PAGES -> strings.hintPages
                            StudioTab.EDIT -> if (state.selectedIndex >= 0) "Page ${state.selectedIndex + 1} / ${state.pages.size}" else ""
                            StudioTab.EXPORT -> if (state.exportablePages.isNotEmpty()) "${state.exportablePages.size} page(s) ready" else strings.hintSelectPages
                        }
                        val onBackTab: (() -> Unit)? = when (state.activeTab) {
                            StudioTab.DOCS -> null
                            StudioTab.PAGES -> { { viewModel.setTab(StudioTab.DOCS) } }
                            StudioTab.EDIT -> { { viewModel.setTab(StudioTab.PAGES) } }
                            StudioTab.EXPORT -> { { viewModel.setTab(if (state.pages.isNotEmpty()) StudioTab.PAGES else StudioTab.DOCS) } }
                        }

                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            color = PaperSnapColors.CardWhite,
                            shadowElevation = 6.dp
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .navigationBarsPadding()
                            ) {
                                HorizontalDivider(thickness = 1.dp, color = PaperSnapColors.LineHairline)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(58.dp)
                                        .padding(horizontal = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (onBackTab != null) {
                                        IconButton(
                                            onClick = onBackTab,
                                            modifier = Modifier.size(38.dp)
                                        ) {
                                            Icon(
                                                Icons.AutoMirrored.Rounded.ArrowBack,
                                                contentDescription = "Back",
                                                tint = PaperSnapColors.InkPrimary
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(4.dp))
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = PaperSnapColors.MintSoft,
                                        border = BorderStroke(1.dp, PaperSnapColors.BrandGreen.copy(alpha = 0.35f))
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                                        ) {
                                            Icon(
                                                activeIcon,
                                                contentDescription = null,
                                                tint = PaperSnapColors.BrandGreen,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Text(
                                                activeLabel,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = PaperSnapColors.MintInk
                                            )
                                            if (activeBadge > 0) {
                                                Badge(
                                                    containerColor = if (state.activeTab == StudioTab.DOCS) PaperSnapColors.ForestDark else PaperSnapColors.BrandGreen,
                                                    contentColor = Color.White
                                                ) {
                                                    Text("$activeBadge")
                                                }
                                            }
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    if (activeHint.isNotBlank()) {
                                        Text(
                                            activeHint,
                                            fontSize = 11.sp,
                                            lineHeight = 14.sp,
                                            color = PaperSnapColors.InkMuted,
                                            textAlign = TextAlign.End,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                HorizontalDivider(thickness = 1.dp, color = PaperSnapColors.LineHairline.copy(alpha = 0.65f))
                            }
                        }
                    }
                }
            ) { innerPadding ->
                BackHandler(enabled = state.activeTab != StudioTab.DOCS) {
                    val target = when (state.activeTab) {
                        StudioTab.PAGES -> StudioTab.DOCS
                        StudioTab.EDIT -> StudioTab.PAGES
                        StudioTab.EXPORT -> if (state.pages.isNotEmpty()) StudioTab.PAGES else StudioTab.DOCS
                        StudioTab.DOCS -> StudioTab.DOCS
                    }
                    viewModel.setTab(target)
                }
                if (isWide) {
                    PaperSnapWideWorkspace(
                        state = state,
                        viewModel = viewModel,
                        innerPadding = innerPadding,
                        onLaunchCamera = onLaunchCamera,
                        onLaunchIdCardCamera = onLaunchIdCardCamera,
                        onLaunchQrCamera = onLaunchQrCamera,
                        onPickPhotos = onPickPhotos,
                        onPinDocToHome = onPinDocToHome,
                        onImportPdf = onImportPdf,
                        onMergePdfFiles = onMergePdfFiles,
                        onExtractPdfPages = onExtractPdfPages,
                        onCompressPdf = onCompressPdf,
                        onRequestVoiceMemoRecord = onRequestVoiceMemoRecord,
                        onImportProject = onImportProject,
                        onSaveProject = onSaveProject,
                        onSharePdfPath = onSharePdfPath,
                        onOpenPdf = onOpenPdf,
                        onSavePdfCopy = onSavePdfCopy,
                        onRequestEncryptedBackup = { showBackupPasswordPrompt = true },
                        onRequestRestoreBackup = { showRestorePasswordPrompt = true }
                    )
                } else if (state.activeTab == StudioTab.EDIT) {
                    // Keep scanned photo pinned at the top while sliders & controls scroll beneath it.
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .imePadding()
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        EditScreen(
                            state = state,
                            repository = viewModel.repository,
                            showLargePreview = true,
                            pinPreview = true,
                            onSelectAdjacent = viewModel::selectAdjacentPage,
                            onNameChange = viewModel::updatePageName,
                            onFilterChange = viewModel::updateFilter,
                            onContrastChange = viewModel::updateContrast,
                            onBrightnessChange = viewModel::updateBrightness,
                            onSaturationChange = viewModel::updateSaturation,
                            onSharpnessChange = viewModel::updateSharpness,
                            onAntiGlareChange = viewModel::updateAntiGlare,
                            onBwThresholdChange = viewModel::updateBwThreshold,
                            onSliderCommit = viewModel::commitEditCheckpoint,
                            onApplyFilterToAll = viewModel::applyEnhancementToAllPages,
                            onUndoEdit = viewModel::undoSelectedPageEdit,
                            onRedoEdit = viewModel::redoSelectedPageEdit,
                            onRotate = viewModel::rotateSelectedPage,
                            onCrop = { viewModel.openCropModal(autoDetect = false) },
                            onDetectCorners = { viewModel.openCropModal(autoDetect = true) },
                            onOpenMarkup = viewModel::openMarkupDialog,
                            onAutoMaskPrivacy = viewModel::autoMaskPrivacyOnSelected,
                            onSplitBook = viewModel::splitSelectedPageAsBook,
                            onRevertCrop = viewModel::revertSelectedPageCrop,
                            onOcrLanguageChange = viewModel::updateOcrLanguage,
                            onRunOcr = viewModel::runOcrOnSelected,
                            onRunOcrAll = viewModel::runOcrOnAllPages,
                            onApplySuggestedTitle = viewModel::applySuggestedDocTitle,
                            onExportThisPage = {
                                state.selectedPage?.let { viewModel.exportOnlySelectedPages(setOf(it.id)) }
                            },
                            onToggleReadAloud = viewModel::toggleReadAloud,
                            onExtractReceipt = viewModel::extractReceiptFromSelected,
                            onTextChange = viewModel::updatePageText,
                            onCopyText = { viewModel.showToast("Text copied to clipboard") },
                            onOpenExport = { viewModel.setTab(StudioTab.EXPORT) },
                            onBookmarkTitleChange = viewModel::updatePageBookmarkTitle,
                            onRemoveFingers = viewModel::removeFingersOnSelected,
                            onDewarpBook = viewModel::dewarpSelectedBookPage,
                            onOpenPassportSheet = viewModel::openPassportDialog,
                            onOpenBusinessCard = viewModel::openBusinessCardDialog,
                            onOpenReader = viewModel::openDocumentViewer,
                            onOpenMarginTrim = viewModel::openMarginTrimDialog,
                            onCleanOcrText = viewModel::cleanSelectedPageOcrText,
                            onResetToDefault = viewModel::resetSelectedPageToDefault,
                            onToggleHandwritingOcr = viewModel::toggleOcrHandwritingMode,
                            onAutoWhiteBalanceChange = viewModel::updateAutoWhiteBalance,
                            onOpenComparePages = viewModel::openComparePagesDialog,
                            onOpenSplitDoc = viewModel::openSplitDocDialog,
                            onSelectPageIndex = viewModel::selectPageByIndex,
                            onAutoDeskew = viewModel::deskewSelectedPage,
                            onOpenVersionHistory = viewModel::openVersionHistoryDialog
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .imePadding()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                    ) {
                        when (state.activeTab) {
                            StudioTab.DOCS -> DocsScreen(
                                state = state,
                                repository = viewModel.repository,
                                gridColumns = 2,
                                onSearchChange = viewModel::updateSearchQuery,
                                onSortChange = viewModel::updateSortOrder,
                                onFilterChange = viewModel::selectLibraryFilterWithVaultGuard,
                                onCreateFolder = viewModel::openCreateFolderDialog,
                                onToggleViewMode = viewModel::toggleDocsViewMode,
                                onScanNewDoc = { onLaunchCamera(true) },
                                onScanIdCard = onLaunchIdCardCamera,
                                onScanQr = onLaunchQrCamera,
                                onOpenQrLog = viewModel::openQrLogDialog,
                                onImportPhotosNewDoc = { onPickPhotos(true) },
                                onImportPdf = onImportPdf,
                                onMergePdfFiles = onMergePdfFiles,
                                onExtractPdfPages = onExtractPdfPages,
                                onImportProject = onImportProject,
                                onMergeDocs = viewModel::openMergeDialog,
                                onCreateSampleDoc = { viewModel.addSamplePage(createNewDoc = true) },
                                onOpenDocument = { viewModel.openDocument(it.id, StudioTab.PAGES) },
                                onExportDocument = { viewModel.openDocument(it.id, StudioTab.EXPORT) },
                                onShareDocumentPdf = viewModel::shareDocumentPdf,
                                onToggleFavorite = { viewModel.toggleFavorite(it.id) },
                                onTogglePin = { viewModel.togglePinDocument(it.id) },
                                onToggleVaultLock = { viewModel.toggleVaultLock(it.id) },
                                onManageTags = viewModel::openTagsDialog,
                                onSetExpiry = viewModel::openExpiryDialog,
                                onPinDocToHome = onPinDocToHome,
                                onTriggerBackup = { showBackupPasswordPrompt = true },
                                onMoveToFolder = viewModel::requestMoveToFolder,
                                onRenameDocument = viewModel::requestRenameDocument,
                                onDeleteDocument = {
                                    if (it.isTrashed) viewModel.requestDeleteDocument(it) else viewModel.moveDocumentToTrash(it.id)
                                },
                                onRestoreDocument = { viewModel.restoreDocument(it.id) },
                                onEmptyTrash = viewModel::requestEmptyTrash,
                                onBulkMoveToFolder = viewModel::requestBulkMoveToFolder,
                                onBulkMerge = viewModel::openMergeDialogWithSelection,
                                onBulkAddTag = viewModel::bulkAddTagToDocs,
                                onBulkOcr = viewModel::bulkRunOcrOnDocs,
                                onSelectScanProfile = viewModel::updateActiveScanProfile,
                                onSelectQuickScanFolder = viewModel::updateQuickScanFolder,
                                onBulkToggleVaultLock = viewModel::bulkToggleVaultLock,
                                onBulkTrash = viewModel::bulkTrashDocuments,
                                onBulkRestore = viewModel::bulkRestoreDocuments,
                                onBulkDeleteForever = viewModel::bulkDeleteDocumentsForever,
                                onCompressPdf = onCompressPdf,
                                onOpenQrGenerator = viewModel::openQrGeneratorDialog,
                                onOpenExpenseDashboard = viewModel::openExpenseDashboardDialog,
                                onOpenDiffDialog = viewModel::openDiffDialog,
                                onOpenCollageDialog = viewModel::openCollageDialog,
                                onOpenExpiryChecklist = viewModel::openExpiryChecklistDialog,
                                onBulkWatermark = viewModel::openBatchWatermarkDialog,
                                onManageFolders = viewModel::openManageFoldersDialog,
                                onEditFolder = viewModel::openEditFolderDialog
                            )

                            StudioTab.PAGES -> PagesScreen(
                                state = state,
                                repository = viewModel.repository,
                                gridColumns = 2,
                                onBackToDocs = { viewModel.setTab(StudioTab.DOCS) },
                                onOpenExport = { viewModel.setTab(StudioTab.EXPORT) },
                                onRenameActiveDoc = { state.activeDocument?.let(viewModel::requestRenameDocument) },
                                onOpenCamera = { onLaunchCamera(false) },
                                onAddPhotos = { onPickPhotos(false) },
                                onImportProject = onImportProject,
                                onTrySample = { viewModel.addSamplePage(createNewDoc = false) },
                                onSplitRange = viewModel::openSplitRangeDialog,
                                onDismissNotice = viewModel::dismissNotice,
                                onSelectPage = { viewModel.selectPage(it, navigateToEdit = false) },
                                onEditPage = { viewModel.selectPage(it, navigateToEdit = true) },
                                onDuplicatePage = viewModel::duplicatePage,
                                onMovePageToDoc = viewModel::requestMovePageToDoc,
                                onMovePage = viewModel::movePage,
                                onDeletePage = viewModel::deletePage,
                                onBulkExportSelected = viewModel::exportOnlySelectedPages,
                                onBulkShareSelected = viewModel::shareSelectedPagesAsPdf,
                                onBulkSplitSelected = viewModel::bulkSplitPagesToNewDoc,
                                onBulkMoveSelectedToDoc = viewModel::requestBulkMovePagesToDoc,
                                onBulkDeleteSelected = viewModel::bulkDeletePages,
                                onSaveProject = onSaveProject,
                                onClearAll = viewModel::requestClearAll,
                                onRemoveDuplicatePages = viewModel::removeDuplicatePagesInActiveDoc,
                                onToggleRecordVoiceMemo = onRequestVoiceMemoRecord,
                                onTogglePlayVoiceMemo = viewModel::togglePlayVoiceMemo,
                                onDeleteVoiceMemo = viewModel::deleteVoiceMemo,
                                onOpenCollageDialog = viewModel::openCollageDialog,
                                onOpenDiffDialog = viewModel::openDiffDialog,
                                onOpenExpenseDashboard = viewModel::openExpenseDashboardDialog,
                                onOpenReorderDialog = viewModel::openReorderDialog,
                                onOpenReader = viewModel::openDocumentViewer,
                                onOpenMarginTrim = viewModel::openMarginTrimDialog
                            )

                            StudioTab.EXPORT -> ExportScreen(
                                state = state,
                                repository = viewModel.repository,
                                savedSignatures = state.savedSignatures,
                                onToggleExportPage = viewModel::toggleExportPageSelection,
                                onSelectAllExportPages = viewModel::setExportAllPages,
                                onClearExportPageSelection = viewModel::setExportNoPages,
                                onApplyPreset = viewModel::applyExportPreset,
                                onOpenExportSheet = viewModel::openExportSheet,
                                onFileNameChange = viewModel::updatePdfFileName,
                                onPaperSizeChange = viewModel::updatePaperSize,
                                onOrientationChange = viewModel::updateOrientation,
                                onQualityChange = viewModel::updatePdfQuality,
                                onMarginChange = viewModel::updateMargin,
                                onPagesPerSheetChange = viewModel::updatePagesPerSheet,
                                onTargetMaxKbChange = viewModel::updateTargetMaxSizeKb,
                                onWatermarkTextChange = viewModel::updateWatermarkText,
                                onWatermarkSignatureChange = viewModel::updateWatermarkSignatureId,
                                onWatermarkPositionChange = viewModel::updateWatermarkPosition,
                                onWatermarkOpacityChange = viewModel::updateWatermarkOpacity,
                                onWatermarkAngleChange = viewModel::updateWatermarkAngleDeg,
                                onAddBookmarksChange = viewModel::updateAddBookmarks,
                                onDarkReadingModeChange = viewModel::updateDarkReadingMode,
                                onBookletModeChange = viewModel::updateBookletMode,
                                onHeaderChange = viewModel::updateHeaderText,
                                onFooterChange = viewModel::updateFooterText,
                                onDateStampChange = viewModel::updateAddDateStamp,
                                onPageNumbersChange = viewModel::updateAddPageNumbers,
                                onTextLayerChange = viewModel::updateAddTextLayer,
                                onExportPdf = viewModel::exportPdf,
                                onExportImages = viewModel::exportImagesAndShare,
                                onExportLongImage = viewModel::exportLongImageAndShare,
                                onExportDocx = viewModel::exportDocxAndShare,
                                onExportXlsx = viewModel::exportXlsxAndShare,
                                onExportReceiptCsv = viewModel::exportReceiptsCsvAndShare,
                                onExportTableCsv = viewModel::exportStructuredTableCsvAndShare,
                                onExportText = viewModel::exportTxtOrMd,
                                onPrint = viewModel::printCurrentDocument,
                                onSharePdf = { state.lastExport?.let { onSharePdfPath(it.absolutePath, it.fileName) } },
                                onOpenPdf = onOpenPdf,
                                onSavePdfCopy = onSavePdfCopy,
                                onOpenOrBuildPdf = { viewModel.exportAndPerformPdfAction("open") },
                                onSaveOrBuildPdf = { viewModel.exportAndPerformPdfAction("save") },
                                onShareOrBuildPdf = { viewModel.exportAndPerformPdfAction("share") },
                                onLanTransferPdf = viewModel::prepareLanTransferForActivePdf,
                                onExportZipBundle = viewModel::exportZipBundleAndShare,
                                onSaveProject = onSaveProject,
                                onImportProject = onImportProject,
                                onRequestEncryptedBackup = { showBackupPasswordPrompt = true },
                                onRequestRestoreBackup = { showRestorePasswordPrompt = true }
                            )

                            StudioTab.EDIT -> Unit
                        }
                        Spacer(modifier = Modifier.height(if (state.activeTab == StudioTab.EXPORT) 34.dp else 86.dp))
                    }
                }
            }

            // Create Folder Dialog
            if (state.showCreateFolderDialog) {
                var name by remember { mutableStateOf("") }
                var selectedColor by remember { mutableLongStateOf(FolderColorPalette.first()) }
                var showFolderRgbPicker by remember { mutableStateOf(false) }
                val trimmed = name.trim()
                val isDuplicate = DocumentLibraryCodec.folderNameExists(state.folders, trimmed)
                val canCreate = trimmed.isNotEmpty() && !isDuplicate
                if (showFolderRgbPicker) {
                    RgbColorPickerDialog(
                        title = "Folder Color (RGB)",
                        initialColorArgb = selectedColor,
                        onConfirm = { picked ->
                            selectedColor = picked
                            showFolderRgbPicker = false
                        },
                        onDismiss = { showFolderRgbPicker = false }
                    )
                }
                AlertDialog(
                    onDismissRequest = viewModel::dismissCreateFolderDialog,
                    containerColor = PaperSnapColors.CardWhite,
                    title = { Text("New folder", fontWeight = FontWeight.Bold, color = PaperSnapColors.InkPrimary) },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            OutlinedTextField(
                                value = name,
                                onValueChange = { name = it.take(30) },
                                singleLine = true,
                                label = { Text("Folder name") },
                                isError = isDuplicate,
                                supportingText = if (isDuplicate) {
                                    { Text("A folder with this name already exists") }
                                } else null,
                                shape = RoundedCornerShape(10.dp),
                                colors = textFieldColors(),
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                FolderColorPalette.forEach { hex ->
                                    Box(modifier = Modifier.size(30.dp).clip(CircleShape).background(Color(hex)).clickable { selectedColor = hex }, contentAlignment = Alignment.Center) {
                                        if (selectedColor == hex) Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                    }
                                }
                                RgbSwatchButton(
                                    selectedColorArgb = selectedColor,
                                    onClick = { showFolderRgbPicker = true }
                                )
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(enabled = canCreate, onClick = { viewModel.createFolder(trimmed, selectedColor) }) {
                            Text("Create", color = if (canCreate) PaperSnapColors.BrandGreen else PaperSnapColors.InkMuted, fontWeight = FontWeight.Bold)
                        }
                    },
                    dismissButton = { TextButton(onClick = viewModel::dismissCreateFolderDialog) { Text("Cancel", color = PaperSnapColors.InkPrimary) } }
                )
            }

            // Manage Folders Dialog (rename, recolor, delete, create)
            if (state.showManageFoldersDialog) {
                ManageFoldersDialog(
                    folders = state.folders,
                    documents = state.documents,
                    onCreateFolder = viewModel::openCreateFolderDialog,
                    onEditFolder = viewModel::openEditFolderDialog,
                    onDeleteFolder = { viewModel.deleteFolder(it.id) },
                    onDismiss = viewModel::dismissManageFoldersDialog
                )
            }

            // Edit Folder Dialog (from Manage Folders or long-press on any folder chip)
            state.editFolderTarget?.let { target ->
                val liveFolder = state.folders.firstOrNull { it.id == target.id } ?: target
                val docCount = state.documents.count { !it.isTrashed && it.folderId == liveFolder.id }
                EditFolderDialog(
                    folder = liveFolder,
                    allFolders = state.folders,
                    docCount = docCount,
                    currentNamingTemplate = state.appSettings.folderNamingTemplates[liveFolder.id].orEmpty(),
                    onSaveNamingTemplate = { tpl -> viewModel.updateFolderNamingTemplate(liveFolder.id, tpl) },
                    onSave = { newName, colorHex -> viewModel.updateFolder(liveFolder.id, newName, colorHex) },
                    onDelete = { viewModel.deleteFolder(liveFolder.id) },
                    onDismiss = viewModel::dismissEditFolderDialog
                )
            }

            // Move to Folder Dialog
            state.moveFolderTargetDoc?.let { target ->
                AlertDialog(
                    onDismissRequest = viewModel::dismissMoveToFolder,
                    containerColor = PaperSnapColors.CardWhite,
                    title = { Text("Move to folder", fontWeight = FontWeight.Bold, color = PaperSnapColors.InkPrimary) },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            FolderPickerRow("No folder", null, target.folderId == null) { viewModel.moveDocumentToFolder(target.id, null) }
                            state.folders.forEach { folder ->
                                FolderPickerRow(folder.name, Color(folder.colorHex), target.folderId == folder.id) { viewModel.moveDocumentToFolder(target.id, folder.id) }
                            }
                        }
                    },
                    confirmButton = {},
                    dismissButton = { TextButton(onClick = viewModel::dismissMoveToFolder) { Text("Close", color = PaperSnapColors.InkPrimary) } }
                )
            }

            // Bulk Move Documents to Folder Dialog
            state.bulkMoveFolderTargetIds?.let { targetIds ->
                AlertDialog(
                    onDismissRequest = viewModel::dismissBulkMoveToFolder,
                    containerColor = PaperSnapColors.CardWhite,
                    title = { Text("Move ${targetIds.size} doc(s) to folder", fontWeight = FontWeight.Bold, color = PaperSnapColors.InkPrimary) },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            FolderPickerRow("No folder", null, false) { viewModel.bulkMoveDocsToFolder(targetIds, null) }
                            state.folders.forEach { folder ->
                                FolderPickerRow(folder.name, Color(folder.colorHex), false) { viewModel.bulkMoveDocsToFolder(targetIds, folder.id) }
                            }
                        }
                    },
                    confirmButton = {},
                    dismissButton = { TextButton(onClick = viewModel::dismissBulkMoveToFolder) { Text("Close", color = PaperSnapColors.InkPrimary) } }
                )
            }

            // Tags Editor Dialog
            state.tagsTargetDoc?.let { target ->
                val selectedTags = remember(target.id) { mutableStateListOf<String>().apply { addAll(target.tags) } }
                var customTag by remember(target.id) { mutableStateOf("") }
                AlertDialog(
                    onDismissRequest = viewModel::dismissTagsDialog,
                    containerColor = PaperSnapColors.CardWhite,
                    title = { Text("Document tags", fontWeight = FontWeight.Bold, color = PaperSnapColors.InkPrimary) },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                (DocumentLibraryCodec.suggestedTags + selectedTags).distinct().forEach { tag ->
                                    val chosen = selectedTags.any { it.equals(tag, ignoreCase = true) }
                                    Surface(
                                        modifier = Modifier.clip(RoundedCornerShape(999.dp)).clickable {
                                            if (chosen) selectedTags.removeAll { it.equals(tag, ignoreCase = true) } else selectedTags.add(tag)
                                        },
                                        shape = RoundedCornerShape(999.dp),
                                        color = if (chosen) PaperSnapColors.MintSoft else PaperSnapColors.CardAlt,
                                        border = BorderStroke(1.dp, if (chosen) PaperSnapColors.BrandGreen else PaperSnapColors.LineHairline)
                                    ) {
                                        Text("#$tag", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = if (chosen) PaperSnapColors.MintInk else PaperSnapColors.InkPrimary, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                                    }
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(value = customTag, onValueChange = { customTag = it }, singleLine = true, label = { Text("Custom tag") }, colors = textFieldColors(), modifier = Modifier.weight(1f))
                                TextButton(onClick = {
                                    val clean = customTag.trim()
                                    if (clean.isNotEmpty() && selectedTags.none { it.equals(clean, ignoreCase = true) }) {
                                        selectedTags.add(clean)
                                    }
                                    customTag = ""
                                }) { Text("Add", fontWeight = FontWeight.Bold, color = PaperSnapColors.BrandGreen) }
                            }
                        }
                    },
                    dismissButton = { TextButton(onClick = viewModel::dismissTagsDialog) { Text("Cancel", color = PaperSnapColors.InkPrimary) } },
                    confirmButton = {
                        Button(onClick = { viewModel.saveDocumentTags(target.id, selectedTags.toList()) }, colors = ButtonDefaults.buttonColors(containerColor = PaperSnapColors.BrandGreen)) {
                            Text("Save", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                )
            }

            // Merge Documents Dialog
            if (state.showMergeDialog) {
                val mergeCandidates = state.documents.filter { !it.isTrashed && !it.isLocked }
                val pickedIds = remember(state.preselectedMergeDocIds) {
                    mutableStateListOf<String>().apply {
                        addAll(state.preselectedMergeDocIds.filter { id -> mergeCandidates.any { it.id == id } })
                    }
                }
                var mergeTitle by remember { mutableStateOf("Merged Scan") }
                val rangeDrafts = remember(state.preselectedMergeDocIds) { androidx.compose.runtime.mutableStateMapOf<String, String>() }
                AlertDialog(
                    onDismissRequest = viewModel::dismissMergeDialog,
                    containerColor = PaperSnapColors.CardWhite,
                    title = { Text("Merge documents", fontWeight = FontWeight.Bold, color = PaperSnapColors.InkPrimary) },
                    text = {
                        Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    viewModel.dismissMergeDialog()
                                    onMergePdfFiles()
                                },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, PaperSnapColors.BrandGreen.copy(alpha = 0.6f))
                            ) {
                                Text("Pick multiple PDF files from phone", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.BrandGreen)
                            }
                            HorizontalDivider(thickness = 1.dp, color = PaperSnapColors.LineHairline)
                            OutlinedTextField(value = mergeTitle, onValueChange = { mergeTitle = it }, singleLine = true, label = { Text("New merged title") }, colors = textFieldColors(), modifier = Modifier.fillMaxWidth())
                            mergeCandidates.forEach { doc ->
                                val checked = doc.id in pickedIds
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().clickable { if (checked) pickedIds.remove(doc.id) else pickedIds.add(doc.id) }.padding(vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Checkbox(checked = checked, onCheckedChange = { if (it) pickedIds.add(doc.id) else pickedIds.remove(doc.id) })
                                        Text("${doc.title} (${doc.pageCount}p)", fontSize = 13.sp, color = PaperSnapColors.InkPrimary)
                                    }
                                    if (checked && doc.pageCount > 1) {
                                        OutlinedTextField(
                                            value = rangeDrafts[doc.id].orEmpty(),
                                            onValueChange = { rangeDrafts[doc.id] = it.take(30) },
                                            singleLine = true,
                                            label = { Text("Pages (blank = all, e.g. 1-2, 4)", fontSize = 10.5.sp) },
                                            colors = textFieldColors(),
                                            modifier = Modifier.fillMaxWidth().padding(start = 40.dp, bottom = 4.dp)
                                        )
                                    }
                                }
                            }
                        }
                    },
                    dismissButton = { TextButton(onClick = viewModel::dismissMergeDialog) { Text("Cancel", color = PaperSnapColors.InkPrimary) } },
                    confirmButton = {
                        Button(enabled = pickedIds.size >= 2, onClick = { viewModel.mergeDocuments(pickedIds.toList(), mergeTitle, rangeDrafts.toMap()) }, colors = ButtonDefaults.buttonColors(containerColor = PaperSnapColors.BrandGreen)) {
                            Text("Merge (${pickedIds.size})", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                )
            }

            // Split Page Range Dialog
            if (state.showSplitRangeDialog) {
                var rangeInput by remember { mutableStateOf("1-${(state.pages.size / 2).coerceAtLeast(1)}") }
                AlertDialog(
                    onDismissRequest = viewModel::dismissSplitRangeDialog,
                    containerColor = PaperSnapColors.CardWhite,
                    title = { Text("Split / extract pages", fontWeight = FontWeight.Bold, color = PaperSnapColors.InkPrimary) },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Enter page numbers or ranges (1 to ${state.pages.size}), e.g. 1-2, 4", fontSize = 12.sp, color = PaperSnapColors.InkMuted)
                            OutlinedTextField(value = rangeInput, onValueChange = { rangeInput = it }, singleLine = true, label = { Text("Pages") }, colors = textFieldColors(), modifier = Modifier.fillMaxWidth())
                        }
                    },
                    dismissButton = { TextButton(onClick = viewModel::dismissSplitRangeDialog) { Text("Cancel", color = PaperSnapColors.InkPrimary) } },
                    confirmButton = {
                        Button(onClick = { viewModel.splitDocumentByRange(rangeInput) }, colors = ButtonDefaults.buttonColors(containerColor = PaperSnapColors.BrandGreen)) {
                            Text("Create split doc", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                )
            }

            // Move Page to Another Document Dialog
            state.movePageTargetId?.let { pageId ->
                val targets = state.documents.filter { !it.isTrashed && it.id != state.activeDocumentId }
                AlertDialog(
                    onDismissRequest = viewModel::dismissMovePageToDoc,
                    containerColor = PaperSnapColors.CardWhite,
                    title = { Text("Move page to document", fontWeight = FontWeight.Bold, color = PaperSnapColors.InkPrimary) },
                    text = {
                        if (targets.isEmpty()) {
                            Text("Create another document first to move pages across documents.", fontSize = 12.5.sp, color = PaperSnapColors.InkMuted)
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                targets.forEach { doc ->
                                    FolderPickerRow("${doc.title} (${doc.pageCount}p)", null, false) {
                                        viewModel.movePageToDocument(pageId, doc.id)
                                    }
                                }
                            }
                        }
                    },
                    confirmButton = {},
                    dismissButton = { TextButton(onClick = viewModel::dismissMovePageToDoc) { Text("Close", color = PaperSnapColors.InkPrimary) } }
                )
            }

            // Bulk Move Pages to Another Document Dialog
            state.bulkMovePageTargetIds?.let { pageIds ->
                val targets = state.documents.filter { !it.isTrashed && it.id != state.activeDocumentId }
                AlertDialog(
                    onDismissRequest = viewModel::dismissBulkMovePagesToDoc,
                    containerColor = PaperSnapColors.CardWhite,
                    title = { Text("Move ${pageIds.size} page(s) to document", fontWeight = FontWeight.Bold, color = PaperSnapColors.InkPrimary) },
                    text = {
                        if (targets.isEmpty()) {
                            Text("Create another document first to move pages across documents.", fontSize = 12.5.sp, color = PaperSnapColors.InkMuted)
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                targets.forEach { doc ->
                                    FolderPickerRow("${doc.title} (${doc.pageCount}p)", null, false) {
                                        viewModel.bulkMovePagesToDoc(pageIds, doc.id)
                                    }
                                }
                            }
                        }
                    },
                    confirmButton = {},
                    dismissButton = { TextButton(onClick = viewModel::dismissBulkMovePagesToDoc) { Text("Close", color = PaperSnapColors.InkPrimary) } }
                )
            }

            // Extracted Receipt Summary Dialog
            state.extractedReceipt?.let { receipt ->
                AlertDialog(
                    onDismissRequest = viewModel::dismissReceiptDialog,
                    containerColor = PaperSnapColors.CardWhite,
                    title = { Text("Extracted receipt data", fontWeight = FontWeight.Bold, color = PaperSnapColors.InkPrimary) },
                    text = { Text(receipt.rawSummary, fontSize = 13.5.sp, lineHeight = 20.sp, color = PaperSnapColors.InkPrimary) },
                    dismissButton = { TextButton(onClick = viewModel::dismissReceiptDialog) { Text("Close", color = PaperSnapColors.InkPrimary) } },
                    confirmButton = {
                        Button(onClick = { viewModel.dismissReceiptDialog(); viewModel.openExportSheet(ExportFormat.CSV) }, colors = ButtonDefaults.buttonColors(containerColor = PaperSnapColors.BrandGreen)) {
                            Text("Export CSV", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                )
            }

            // Backup & Restore Password Dialogs
            if (showBackupPasswordPrompt) {
                PasswordInputDialog(
                    title = "Encrypt backup (AES-256)",
                    description = "Choose a password (min 4 chars) to lock your .papersnap.backup archive.",
                    confirmLabel = "Save Backup",
                    onConfirm = { pw -> showBackupPasswordPrompt = false; onLaunchEncryptedBackup(pw) },
                    onDismiss = { showBackupPasswordPrompt = false }
                )
            }
            if (showRestorePasswordPrompt) {
                PasswordInputDialog(
                    title = "Restore encrypted backup",
                    description = "Enter the password used when creating your .papersnap.backup file.",
                    confirmLabel = "Choose File",
                    onConfirm = { pw -> showRestorePasswordPrompt = false; onLaunchRestoreBackup(pw) },
                    onDismiss = { showRestorePasswordPrompt = false }
                )
            }

            if (showCameraPermissionDialog) {
                AlertDialog(
                    onDismissRequest = onDismissCameraPermissionDialog,
                    containerColor = PaperSnapColors.CardWhite,
                    title = { Text("Camera permission required", fontWeight = FontWeight.Bold, color = PaperSnapColors.InkPrimary) },
                    text = { Text("Allow camera access in Settings to scan directly inside PaperSnap Studio.", color = PaperSnapColors.InkMuted) },
                    confirmButton = { TextButton(onClick = onOpenAppSettings) { Text("Open Settings", color = PaperSnapColors.BrandGreen, fontWeight = FontWeight.Bold) } },
                    dismissButton = { TextButton(onClick = { onDismissCameraPermissionDialog(); onPickPhotosDirect(state.activeTab == StudioTab.DOCS) }) { Text("Choose photos", color = PaperSnapColors.InkPrimary) } }
                )
            }

            state.renameTargetDoc?.let { target ->
                var draftTitle by remember(target.id) { mutableStateOf(target.title) }
                AlertDialog(
                    onDismissRequest = viewModel::dismissRenameDialog,
                    containerColor = PaperSnapColors.CardWhite,
                    title = { Text("Rename document", fontWeight = FontWeight.Bold, color = PaperSnapColors.InkPrimary) },
                    text = { OutlinedTextField(value = draftTitle, onValueChange = { draftTitle = it }, singleLine = true, label = { Text("Document name") }, shape = RoundedCornerShape(10.dp), colors = textFieldColors(), modifier = Modifier.fillMaxWidth()) },
                    confirmButton = { TextButton(onClick = { viewModel.confirmRenameDocument(target.id, draftTitle) }) { Text("Save", color = PaperSnapColors.BrandGreen, fontWeight = FontWeight.Bold) } },
                    dismissButton = { TextButton(onClick = viewModel::dismissRenameDialog) { Text("Cancel", color = PaperSnapColors.InkPrimary) } }
                )
            }

            state.deleteTargetDoc?.let { target ->
                AlertDialog(
                    onDismissRequest = viewModel::dismissDeleteDocumentDialog,
                    containerColor = PaperSnapColors.CardWhite,
                    title = { Text("Delete forever?", fontWeight = FontWeight.Bold, color = PaperSnapColors.InkPrimary) },
                    text = { Text("Permanently delete \"${target.title}\" and all ${target.pageCount} page(s)? This cannot be undone.", color = PaperSnapColors.InkMuted) },
                    confirmButton = { TextButton(onClick = viewModel::confirmDeleteDocument) { Text("Delete forever", color = PaperSnapColors.DangerRed, fontWeight = FontWeight.Bold) } },
                    dismissButton = { TextButton(onClick = viewModel::dismissDeleteDocumentDialog) { Text("Cancel", color = PaperSnapColors.InkPrimary) } }
                )
            }

            if (state.showEmptyTrashConfirm) {
                AlertDialog(
                    onDismissRequest = viewModel::dismissEmptyTrashConfirm,
                    containerColor = PaperSnapColors.CardWhite,
                    title = { Text("Empty Trash?", fontWeight = FontWeight.Bold, color = PaperSnapColors.InkPrimary) },
                    text = { Text("Permanently remove all ${state.trashedDocumentsCount} item(s) in Trash?", color = PaperSnapColors.InkMuted) },
                    confirmButton = { TextButton(onClick = viewModel::confirmEmptyTrash) { Text("Empty Trash", color = PaperSnapColors.DangerRed, fontWeight = FontWeight.Bold) } },
                    dismissButton = { TextButton(onClick = viewModel::dismissEmptyTrashConfirm) { Text("Cancel", color = PaperSnapColors.InkPrimary) } }
                )
            }

            if (state.showClearConfirm) {
                AlertDialog(
                    onDismissRequest = viewModel::dismissClearConfirm,
                    containerColor = PaperSnapColors.CardWhite,
                    title = { Text("Remove all pages?", fontWeight = FontWeight.Bold, color = PaperSnapColors.InkPrimary) },
                    text = { Text("This deletes all pages inside the current document.", color = PaperSnapColors.InkMuted) },
                    confirmButton = { TextButton(onClick = viewModel::confirmClearAll) { Text("Clear all", color = PaperSnapColors.DangerRed, fontWeight = FontWeight.Bold) } },
                    dismissButton = { TextButton(onClick = viewModel::dismissClearConfirm) { Text("Cancel", color = PaperSnapColors.InkPrimary) } }
                )
            }

            state.busyMessage?.let { msg ->
                Dialog(onDismissRequest = {}, properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false)) {
                    Surface(shape = RoundedCornerShape(14.dp), color = PaperSnapColors.CardWhite) {
                        Row(modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.4.dp, color = PaperSnapColors.BrandGreen)
                            Spacer(modifier = Modifier.width(14.dp))
                            Text(msg, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = PaperSnapColors.InkPrimary)
                        }
                    }
                }
            }
        }

        // Full-screen CameraX Scanner overlay inside the Activity window so system bar insets match every screen.
        if (state.showInAppCamera) {
            InAppCameraDialog(
                lifecycleOwner = lifecycleOwner,
                repository = viewModel.repository,
                sessionScanCount = state.cameraSessionCount,
                lastPage = state.pages.lastOrNull(),
                initialAutoCapture = state.appSettings.autoCaptureEnabled,
                volumeShutterEnabled = state.appSettings.volumeShutterEnabled,
                volumeShutterSignal = volumeShutterSignal,
                cropSensitivity = state.appSettings.cropSensitivity,
                scanMode = state.cameraScanMode,
                onPhotoCaptured = { file -> viewModel.onCameraCaptured(file, keepCameraOpen = true) },
                onPhotoCapturedWithMode = { file, mode -> viewModel.onCameraCapturedWithMode(file, mode, keepCameraOpen = true) },
                onQrSavedToNotes = viewModel::onQrSavedToNotes,
                onSaveQrToTextFile = viewModel::saveQrToTextFile,
                savedQrLogText = state.qrLogText,
                onIdCardComplete = viewModel::onIdCardCaptured,
                onOpenGallery = { onPickPhotosDirect(state.cameraCreatesNewDoc) },
                onError = { msg -> viewModel.showToast(msg) },
                onDismiss = viewModel::dismissInAppCamera
            )
        }

        // Page Markup / Sign / Redact / Eraser / Logo & Stamp overlay
        state.markupDialog?.let { markup ->
            PageMarkupDialog(
                pageBitmap = markup.bitmap,
                initialAnnotations = markup.page.annotations,
                savedSignatures = state.savedSignatures,
                signatureBitmaps = state.signatureBitmaps,
                defaultSignatureId = state.appSettings.defaultSignatureId,
                defaultStampId = state.appSettings.defaultStampId,
                pendingUploadedSignatureBitmap = state.pendingUploadedSignatureBitmap,
                pendingUploadSignatureKind = state.pendingUploadSignatureKind,
                appSettings = state.appSettings,
                onPickSignatureImage = onPickSignatureImage,
                onProcessSignatureImage = viewModel.repository::processSignatureBitmap,
                onSaveUploadedSignature = viewModel::saveUploadedSignature,
                onClearPendingSignatureBitmap = viewModel::clearPendingSignatureBitmap,
                onDeleteSignature = viewModel::deleteSavedSignature,
                onRemoveItemBackground = viewModel::recleanSignatureBackground,
                onSaveFormTemplate = viewModel::saveFormTemplate,
                onDeleteFormTemplate = viewModel::deleteFormTemplate,
                onSaveSignature = viewModel::saveNewSignature,
                onApply = viewModel::applyMarkupAnnotations,
                onDismiss = viewModel::dismissMarkupDialog
            )
        }

        // ID Card A4 Sheet Studio Preview overlay
        state.idCardStudio?.let { studioState ->
            if (state.cropDialog == null) {
                IdCardPreviewDialog(
                    state = studioState,
                    repository = viewModel.repository,
                    onConfigChange = viewModel::updateIdCardConfig,
                    onRecropFront = { viewModel.recropIdCardSide(0) },
                    onRecropBack = { viewModel.recropIdCardSide(1) },
                    onSave = viewModel::saveIdCardDocument,
                    onDismiss = viewModel::discardIdCardStudio
                )
            }
        }

        // Crop & Perspective Rectification overlay (kept above ID Card studio when re-cropping)
        state.cropDialog?.let { cropState ->
            CropStraightenDialog(
                state = cropState,
                magnifierSensitivity = state.appSettings.magnifierSensitivity,
                onQuadChange = viewModel::updateCropQuad,
                onSuggest = viewModel::suggestCropCorners,
                onFullFrame = viewModel::setFullFrameCrop,
                onRotate90 = viewModel::rotateCropDialog90,
                onReset = viewModel::resetCropCorners,
                onRevertOriginal = viewModel::revertSelectedPageCrop,
                onSkip = viewModel::skipCropInQueue,
                onAutoCropAll = viewModel::autoCropRemainingInQueue,
                onDismiss = viewModel::dismissCrop,
                onApply = viewModel::applyCrop
            )
        }

        // Settings overlay inside the Activity window so Done button never clips under system bars.
        if (state.showSettingsDialog) {
            val sigItems = remember(state.savedSignatures) {
                state.savedSignatures.filter { it.kind == SignatureKind.SIGNATURE }
            }
            val stampItems = remember(state.savedSignatures) {
                state.savedSignatures.filter { it.kind == SignatureKind.STAMP }
            }
            val defSigName = state.appSettings.defaultSignatureId?.let { id ->
                sigItems.firstOrNull { it.id == id }?.name
            }
            val defStampName = state.appSettings.defaultStampId?.let { id ->
                stampItems.firstOrNull { it.id == id }?.name
            }
            LaunchedEffect(Unit) {
                viewModel.refreshStorageBreakdown()
            }
            SettingsDialog(
                settings = state.appSettings,
                folders = state.folders,
                storageBreakdown = state.storageBreakdown,
                hasAutoBackupPassword = state.hasAutoBackupPassword,
                signaturesCount = sigItems.size,
                stampsCount = stampItems.size,
                defaultSignatureName = defSigName,
                defaultStampName = defStampName,
                onSettingsChange = { updated ->
                    if ((updated.backupReminderDays > 0 && state.appSettings.backupReminderDays == 0) ||
                        (updated.autoBackupEnabled && !state.appSettings.autoBackupEnabled)
                    ) {
                        onEnsureNotificationPermission()
                    }
                    viewModel.updateAppSettings(updated)
                },
                onSelectScanProfile = viewModel::updateActiveScanProfile,
                onApplyNamingTemplateNow = viewModel::applyNamingTemplateToActiveDoc,
                onCleanTempFiles = viewModel::cleanupTempFiles,
                onCleanOriginalBackups = viewModel::cleanupOriginalBackups,
                onEmptyTrash = viewModel::requestEmptyTrash,
                onSaveAutoBackupPassword = { pw ->
                    onEnsureNotificationPermission()
                    viewModel.saveAutoBackupPassword(pw, enableAutoBackup = true)
                },
                onClearAutoBackupPassword = viewModel::clearAutoBackupPassword,
                onRunAutoBackupNow = { viewModel.runAutoBackupIfDue(force = true) },
                onManageSignaturesAndStamps = viewModel::openSignatureManager,
                onPickDefaultSaveFolder = onPickDefaultSaveFolder,
                onRequestEncryptedBackup = { showBackupPasswordPrompt = true },
                onRequestRestoreBackup = { showRestorePasswordPrompt = true },
                onCheckForUpdates = viewModel::checkForAppUpdates,
                updateCheckStatus = state.updateCheckStatus,
                updateChecking = state.updateChecking,
                updateReleaseUrl = state.updateReleaseUrl,
                onOpenUpdateUrl = onOpenExternalUrl,
                onOpenAbout = viewModel::openAbout,
                onDismiss = viewModel::dismissSettings
            )
        }

        // Digital Signatures & Stamps Manager overlay (opened from Settings)
        if (state.showSignatureManager) {
            SignatureStampManagerDialog(
                savedSignatures = state.savedSignatures,
                signatureBitmaps = state.signatureBitmaps,
                defaultSignatureId = state.appSettings.defaultSignatureId,
                defaultStampId = state.appSettings.defaultStampId,
                pendingUploadedSignatureBitmap = state.pendingUploadedSignatureBitmap,
                pendingUploadSignatureKind = state.pendingUploadSignatureKind,
                onPickSignatureImage = onPickSignatureImage,
                onProcessSignatureImage = viewModel.repository::processSignatureBitmap,
                onSaveUploadedSignature = viewModel::saveUploadedSignature,
                onClearPendingSignatureBitmap = viewModel::clearPendingSignatureBitmap,
                onSaveDrawnSignature = viewModel::saveNewSignature,
                onUpdateSignature = viewModel::updateSavedSignatureDetails,
                onSetDefaultSignature = viewModel::setDefaultSignature,
                onDeleteSignature = viewModel::deleteSavedSignature,
                onExportSignaturePng = viewModel::exportSignaturePng,
                onDismiss = viewModel::dismissSignatureManager
            )
        }

        // Single-PDF visual page extractor (with reorder, rotate, and unlocked badge)
        state.pdfExtractor?.let { extractor ->
            PdfPageExtractorDialog(
                pdfFile = extractor.pdfFile,
                displayTitle = extractor.displayTitle,
                pageCount = extractor.pageCount,
                wasUnlocked = extractor.wasUnlocked,
                repository = viewModel.repository,
                onSaveNewPdf = viewModel::extractPdfToNewPdf,
                onOpenAsDoc = viewModel::extractPdfToNewDocument,
                onDismiss = viewModel::dismissPdfExtractor
            )
        }

        // Visiting / Business Card Contact Extractor (F1)
        state.businessCardDialog?.let { parsed ->
            BusinessCardDialog(
                initialCard = parsed,
                onDismiss = viewModel::dismissBusinessCardDialog,
                onSaveToContacts = { card ->
                    viewModel.dismissBusinessCardDialog()
                    onInsertContact(card)
                },
                onShareVCard = viewModel::shareBusinessCardVCard
            )
        }

        // Passport / Visa Photo Print Sheet (F2)
        if (state.showPassportDialog) {
            PassportPhotoDialog(
                pageName = state.selectedPage?.name ?: "Photo",
                isBusy = state.busyMessage != null,
                lastPassportExport = state.lastPassportExport,
                onDismiss = viewModel::dismissPassportDialog,
                onCreateSheet = { preset, sheet, tint, copies ->
                    viewModel.createPassportSheet(preset, sheet, tint, copies, openAfter = false)
                },
                onCreateAndOpenPdf = { preset, sheet, tint, copies ->
                    viewModel.createPassportSheet(preset, sheet, tint, copies, openAfter = true)
                },
                onOpenLastPdf = viewModel::openLastPassportPdf
            )
        }

        // A4 Multi-Document Proof Collage Sheet (F5)
        if (state.showCollageDialog) {
            val available = remember(state.documents) {
                state.documents
                    .filter { !it.isTrashed && !it.isLocked }
                    .flatMap { d -> d.pages.map { p -> d.title to p } }
            }
            ProofCollageDialog(
                availablePages = available,
                isBusy = state.busyMessage != null,
                onDismiss = viewModel::dismissCollageDialog,
                onCreateCollage = viewModel::createProofCollage
            )
        }

        // External PDF Size Compressor (F6)
        state.pdfCompressor?.let { comp ->
            PdfCompressorDialog(
                sourceFileName = comp.displayName,
                sourceSizeBytes = comp.sourceSizeBytes,
                needsPassword = comp.needsPassword,
                resultFileName = comp.resultFileName,
                resultSizeBytes = comp.resultSizeBytes,
                isBusy = comp.compressing,
                onDismiss = viewModel::dismissPdfCompressor,
                onCompress = viewModel::compressActivePdf,
                onShareResult = viewModel::shareCompressedPdf,
                onSaveResult = viewModel::saveCompressedPdf
            )
        }

        // Offline Document OCR Diff Viewer (F9)
        if (state.showDiffDialog) {
            DocumentDiffDialog(
                documents = state.documents,
                initialLeftId = state.activeDocumentId,
                onDismiss = viewModel::dismissDiffDialog
            )
        }

        // Offline QR Code Generator (F11)
        if (state.showQrGeneratorDialog) {
            QrGeneratorDialog(
                onDismiss = viewModel::dismissQrGeneratorDialog,
                onShareQr = viewModel::shareGeneratedQr,
                onSaveQrAsStamp = viewModel::saveGeneratedQrAsStamp
            )
        }

        // Expense & GST Analytics Dashboard (F14)
        if (state.showExpenseDashboardDialog) {
            val summary = remember(state.documents) {
                com.papersnap.studio.core.ExpenseAnalytics.summarize(state.documents)
            }
            ExpenseDashboardDialog(
                summary = summary,
                onDismiss = viewModel::dismissExpenseDashboardDialog,
                onExportCsv = viewModel::exportExpenseDashboardCsv
            )
        }

        // Long-press drag-and-drop page reorder dialog
        if (state.showReorderDialog && state.pages.size >= 2) {
            ReorderPagesDialog(
                pages = state.pages,
                repository = viewModel.repository,
                onApply = viewModel::applyReorderedPages,
                onDismiss = viewModel::dismissReorderDialog
            )
        }

        // Full-screen pinch-to-zoom reader with night reading mode
        if (state.showDocumentViewer && state.pages.isNotEmpty()) {
            val initialIdx = state.pages.indexOfFirst { it.id == state.selectedPageId }.coerceAtLeast(0)
            Dialog(
                onDismissRequest = viewModel::dismissDocumentViewer,
                properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
            ) {
                DocumentViewerDialog(
                    pages = state.pages,
                    initialIndex = initialIdx,
                    signatures = state.signaturesMap,
                    repository = viewModel.repository,
                    ocrLineBoxesByPage = viewModel.ocrLineBoxesSnapshot(),
                    onDismiss = viewModel::dismissDocumentViewer
                )
            }
        }

        // Side-by-side visual document/page comparator
        if (state.showComparePagesDialog && state.pages.size >= 2) {
            val initIdx = state.pages.indexOfFirst { it.id == state.selectedPageId }.coerceAtLeast(0)
            Dialog(
                onDismissRequest = viewModel::dismissComparePagesDialog,
                properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
            ) {
                PageCompareDialog(
                    pages = state.pages,
                    initialLeftIndex = initIdx,
                    signatures = state.signaturesMap,
                    repository = viewModel.repository,
                    onDismiss = viewModel::dismissComparePagesDialog
                )
            }
        }

        // Auto-split document by blank divider pages or PDF bookmarks
        if (state.showSplitDocDialog && state.pages.size >= 2) {
            val bmChunks = com.papersnap.studio.core.PdfSplitPlanner.planByBookmarks(state.activeDocument?.title.orEmpty(), state.pages).size
            SplitDocumentDialog(
                pageCount = state.pages.size,
                bookmarkChunkCount = bmChunks,
                onSplitByBlankPages = viewModel::splitActiveDocByBlankPages,
                onSplitByBookmarks = viewModel::splitActiveDocByBookmarks,
                onDismiss = viewModel::dismissSplitDocDialog
            )
        }

        // Offline Wi-Fi LAN Transfer QR server dialog
        state.lanTransferTarget?.let { (path, fname) ->
            LanTransferDialog(
                filePath = path,
                fileName = fname,
                onCopied = { viewModel.showToast("Copied Wi-Fi link") },
                onDismiss = viewModel::dismissLanTransfer
            )
        }

        // Local page version history / snapshot restore dialog
        if (state.showVersionHistoryDialog && state.selectedPage != null) {
            val targetPage = state.selectedPage!!
            PageVersionHistoryDialog(
                pageName = targetPage.name,
                snapshots = state.pageSnapshots.filter { it.pageId == targetPage.id },
                onSaveSnapshotNow = viewModel::saveCurrentPageSnapshot,
                onRestoreSnapshot = viewModel::restoreSnapshotOnSelected,
                onDismiss = viewModel::dismissVersionHistoryDialog
            )
        }

        // Non-destructive page margin trimmer
        if (state.showMarginTrimDialog && state.pages.isNotEmpty()) {
            MarginTrimDialog(
                pageCount = state.pages.size,
                onDismiss = viewModel::dismissMarginTrimDialog,
                onApply = viewModel::applyMarginTrim
            )
        }

        // Batch watermark dialog across selected docs
        state.batchWatermarkTargetIds?.let { targetIds ->
            BatchWatermarkDialog(
                docCount = targetIds.size,
                savedSignatures = state.savedSignatures,
                onDismiss = viewModel::dismissBatchWatermarkDialog,
                onApply = { text, sigId, position ->
                    viewModel.applyBatchWatermark(targetIds, text, sigId, position)
                }
            )
        }

        // Expiry renewal checklist & offline .ics export
        if (state.showExpiryChecklistDialog) {
            ExpiryChecklistDialog(
                documents = state.documents,
                onToggleRenewed = viewModel::toggleDocumentRenewed,
                onSnooze = viewModel::snoozeDocumentExpiry,
                onToggleRepeatYearly = viewModel::toggleDocumentRepeatYearly,
                onExportIcs = viewModel::exportExpiryCalendarIcs,
                onDismiss = viewModel::dismissExpiryChecklistDialog
            )
        }

        // Password prompt for encrypted PDFs
        state.pdfPasswordPrompt?.let { prompt ->
            var pdfPw by remember(prompt.pdfFile) { mutableStateOf("") }
            AlertDialog(
                onDismissRequest = viewModel::dismissPdfPasswordPrompt,
                containerColor = PaperSnapColors.CardWhite,
                title = { Text("Unlock protected PDF", fontWeight = FontWeight.Bold, color = PaperSnapColors.InkPrimary) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "\"${prompt.displayTitle}\" is password-protected. Enter the PDF password to view, extract, or import it offline.",
                            fontSize = 12.sp,
                            color = PaperSnapColors.InkMuted
                        )
                        OutlinedTextField(
                            value = pdfPw,
                            onValueChange = { pdfPw = it },
                            singleLine = true,
                            label = { Text("PDF password") },
                            visualTransformation = PasswordVisualTransformation(),
                            colors = textFieldColors(),
                            modifier = Modifier.fillMaxWidth()
                        )
                        prompt.errorMessage?.let { err ->
                            Text(err, fontSize = 11.5.sp, color = PaperSnapColors.DangerRed)
                        }
                    }
                },
                dismissButton = {
                    TextButton(onClick = viewModel::dismissPdfPasswordPrompt) {
                        Text("Cancel", color = PaperSnapColors.InkPrimary)
                    }
                },
                confirmButton = {
                    Button(
                        enabled = pdfPw.isNotEmpty(),
                        colors = ButtonDefaults.buttonColors(containerColor = PaperSnapColors.BrandGreen),
                        onClick = { viewModel.submitPdfPassword(pdfPw) }
                    ) {
                        Text("Unlock", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            )
        }

        // Document expiry reminder picker dialog
        state.expiryTargetDoc?.let { target ->
            val context = androidx.compose.ui.platform.LocalContext.current
            var selectedMillis by remember(target.id) { mutableStateOf(target.expiryDateMillis) }
            AlertDialog(
                onDismissRequest = viewModel::dismissExpiryDialog,
                containerColor = PaperSnapColors.CardWhite,
                title = { Text("Expiry reminder", fontWeight = FontWeight.Bold, color = PaperSnapColors.InkPrimary) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "PaperSnap will notify you offline 30 days before, 7 days before, and on expiry day for \"${target.title}\".",
                            fontSize = 12.sp,
                            color = PaperSnapColors.InkMuted
                        )
                        Surface(
                            color = PaperSnapColors.MintSoft,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, PaperSnapColors.MintBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = selectedMillis?.let { "Selected: ${ExpiryReminderHelper.formatDate(it)}" } ?: "No expiry date set",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = PaperSnapColors.MintInk,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                val cal = Calendar.getInstance().apply {
                                    timeInMillis = selectedMillis ?: System.currentTimeMillis()
                                }
                                DatePickerDialog(
                                    context,
                                    { _, y, m, d ->
                                        val picked = Calendar.getInstance().apply {
                                            set(y, m, d, 9, 0, 0)
                                            set(Calendar.MILLISECOND, 0)
                                        }.timeInMillis
                                        selectedMillis = picked
                                    },
                                    cal.get(Calendar.YEAR),
                                    cal.get(Calendar.MONTH),
                                    cal.get(Calendar.DAY_OF_MONTH)
                                ).show()
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, PaperSnapColors.BrandGreen)
                        ) {
                            Text("Choose date from calendar", fontWeight = FontWeight.Bold, color = PaperSnapColors.BrandGreen)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("+1m" to 30, "+6m" to 180, "+1y" to 365).forEach { (label, days) ->
                                OutlinedButton(
                                    onClick = {
                                        selectedMillis = Calendar.getInstance().apply {
                                            add(Calendar.DAY_OF_YEAR, days)
                                            set(Calendar.HOUR_OF_DAY, 9)
                                            set(Calendar.MINUTE, 0)
                                            set(Calendar.SECOND, 0)
                                            set(Calendar.MILLISECOND, 0)
                                        }.timeInMillis
                                    },
                                    modifier = Modifier.weight(1f).height(34.dp),
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, PaperSnapColors.LineHairline),
                                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)
                                ) {
                                    Text(label, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.InkPrimary)
                                }
                            }
                        }
                    }
                },
                dismissButton = {
                    Row {
                        if (target.expiryDateMillis != null || selectedMillis != null) {
                            TextButton(onClick = { viewModel.saveDocumentExpiry(target.id, null) }) {
                                Text("Clear", color = PaperSnapColors.DangerRed)
                            }
                        }
                        TextButton(onClick = viewModel::dismissExpiryDialog) {
                            Text("Cancel", color = PaperSnapColors.InkPrimary)
                        }
                    }
                },
                confirmButton = {
                    Button(
                        colors = ButtonDefaults.buttonColors(containerColor = PaperSnapColors.BrandGreen),
                        onClick = {
                            if (selectedMillis != null) onEnsureNotificationPermission()
                            viewModel.saveDocumentExpiry(target.id, selectedMillis)
                        }
                    ) {
                        Text("Save", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            )
        }

        // About / Developer info overlay
        if (state.showAboutDialog) {
            AboutDialog(onDismiss = viewModel::dismissAbout)
        }

        // Saved QR Text File viewer/export overlay
        if (state.showQrLogDialog) {
            QrLogDialog(
                logText = state.qrLogText,
                entryCount = state.qrLogCount,
                onSaveToDevice = viewModel::saveQrLogToDevice,
                onExportCsv = viewModel::exportQrInventoryCsv,
                onExportXlsx = viewModel::exportQrInventoryXlsx,
                onShare = viewModel::shareQrLogFile,
                onCopyAll = { viewModel.showToast("Copied all saved QR details") },
                onClear = viewModel::clearQrLog,
                onDismiss = viewModel::dismissQrLogDialog
            )
        }

        // Activity-hosted Save-or-Share Export format sheet overlay
        state.exportSheetFormat?.let { initialFormat ->
            ExportActionSheetOverlay(
                initialFormat = initialFormat,
                mode = state.exportSheetMode,
                selectedPageCount = state.exportablePages.size,
                totalPageCount = state.pages.size,
                hasLibraryDocs = state.documents.any { !it.isTrashed && !it.isLocked },
                onSave = { format, password ->
                    viewModel.performExportAction(format = format, saveToDevice = true, userPassword = password)
                },
                onShare = { format, password ->
                    viewModel.performExportAction(format = format, saveToDevice = false, userPassword = password)
                },
                onDismiss = viewModel::dismissExportSheet
            )
        }

        // Full-screen App Lock overlay on startup when enabled
        if (state.loaded && !state.isAppUnlocked) {
            AppLockOverlay(
                pinHash = state.appSettings.appPinHash,
                secretType = state.appSettings.appLockSecretType,
                pinLength = state.appSettings.appPinLength,
                useBiometric = state.appSettings.useBiometricLock,
                useDeviceCredential = state.appSettings.useDeviceCredential,
                onUnlocked = viewModel::unlockApp
            )
        } else if (state.showVaultAuthDialog) {
            val useSeparateVault = state.appSettings.vaultSeparateLockEnabled &&
                (!state.appSettings.vaultSecretHash.isNullOrBlank() || state.appSettings.vaultUseDeviceCredential)
            val vPinHash = if (useSeparateVault) state.appSettings.vaultSecretHash else state.appSettings.appPinHash
            val vType = if (useSeparateVault) state.appSettings.vaultSecretType else state.appSettings.appLockSecretType
            val vLen = if (useSeparateVault) state.appSettings.vaultPinLength else state.appSettings.appPinLength
            val vBio = if (useSeparateVault) state.appSettings.vaultUseBiometric else state.appSettings.useBiometricLock
            val vDevice = if (useSeparateVault) state.appSettings.vaultUseDeviceCredential else state.appSettings.useDeviceCredential
            val vSubtitle = if (useSeparateVault) {
                "Enter your separate Vault ${vType.label}${if (vBio) ", fingerprint," else ""} or phone lock"
            } else {
                "Verify Phone Lock, ${vType.label}, or fingerprint to view locked IDs"
            }
            AppLockOverlay(
                title = "Secret ID Vault",
                subtitle = vSubtitle,
                pinHash = vPinHash,
                secretType = vType,
                pinLength = vLen,
                useBiometric = vBio,
                useDeviceCredential = vDevice,
                showCancel = true,
                onUnlocked = viewModel::onVaultUnlocked,
                onCancel = viewModel::dismissVaultAuthDialog
            )
        }
    }
}

@Composable
private fun PasswordInputDialog(
    title: String,
    description: String,
    confirmLabel: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var pw by remember { mutableStateOf("") }
    var err by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PaperSnapColors.CardWhite,
        title = { Text(title, fontWeight = FontWeight.Bold, color = PaperSnapColors.InkPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(description, fontSize = 12.sp, color = PaperSnapColors.InkMuted)
                OutlinedTextField(
                    value = pw,
                    onValueChange = { pw = it; err = null },
                    singleLine = true,
                    label = { Text("Password") },
                    visualTransformation = PasswordVisualTransformation(),
                    colors = textFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                err?.let { Text(it, fontSize = 11.5.sp, color = PaperSnapColors.DangerRed) }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = PaperSnapColors.InkPrimary) } },
        confirmButton = {
            Button(
                colors = ButtonDefaults.buttonColors(containerColor = PaperSnapColors.BrandGreen),
                onClick = {
                    if (pw.length < 4) err = "Enter at least 4 characters." else onConfirm(pw)
                }
            ) { Text(confirmLabel, color = Color.White, fontWeight = FontWeight.Bold) }
        }
    )
}

@Composable
private fun FolderPickerRow(
    label: String,
    dotColor: Color?,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable(onClick = onClick),
        color = if (selected) PaperSnapColors.MintSoft else PaperSnapColors.CardAlt,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, if (selected) PaperSnapColors.BrandGreen else PaperSnapColors.LineHairline)
    ) {
        Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            if (dotColor != null) {
                Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(dotColor))
                Spacer(modifier = Modifier.width(8.dp))
            }
            Text(label, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = PaperSnapColors.InkPrimary, modifier = Modifier.weight(1f))
            if (selected) Icon(Icons.Rounded.Check, contentDescription = null, tint = PaperSnapColors.BrandGreen, modifier = Modifier.size(16.dp))
        }
    }
}


@Composable
private fun PaperSnapWideWorkspace(
    state: com.papersnap.studio.ui.PaperSnapUiState,
    viewModel: PaperSnapViewModel,
    innerPadding: androidx.compose.foundation.layout.PaddingValues,
    onLaunchCamera: (createNewDoc: Boolean) -> Unit,
    onLaunchIdCardCamera: () -> Unit,
    onLaunchQrCamera: () -> Unit,
    onPickPhotos: (createNewDoc: Boolean) -> Unit,
    onPinDocToHome: (SavedDocument) -> Unit,
    onImportPdf: () -> Unit,
    onMergePdfFiles: () -> Unit,
    onExtractPdfPages: () -> Unit,
    onCompressPdf: () -> Unit,
    onRequestVoiceMemoRecord: () -> Unit,
    onImportProject: () -> Unit,
    onSaveProject: () -> Unit,
    onSharePdfPath: (absolutePath: String, fileName: String) -> Unit,
    onOpenPdf: () -> Unit,
    onSavePdfCopy: () -> Unit,
    onRequestEncryptedBackup: () -> Unit,
    onRequestRestoreBackup: () -> Unit
) {
    val strings = LocalAppStrings.current
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .imePadding()
                            .padding(horizontal = 20.dp, vertical = 14.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(bottom = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (state.activeTab == StudioTab.DOCS) {
                                WideModeChip("${strings.tabDocs} (${state.liveDocumentsCount})", true) {}
                            } else {
                                IconButton(
                                    onClick = { viewModel.setTab(StudioTab.DOCS) },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Rounded.ArrowBack,
                                        contentDescription = "Back to Docs",
                                        tint = PaperSnapColors.InkPrimary
                                    )
                                }
                                WideModeChip(state.activeDocument?.title ?: "Active workspace", true) {}
                            }
                        }

                        if (state.activeTab == StudioTab.DOCS) {
                            Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                                DocsScreen(
                                    state = state,
                                    repository = viewModel.repository,
                                    gridColumns = 4,
                                    onSearchChange = viewModel::updateSearchQuery,
                                    onSortChange = viewModel::updateSortOrder,
                                    onFilterChange = viewModel::selectLibraryFilterWithVaultGuard,
                                    onCreateFolder = viewModel::openCreateFolderDialog,
                                    onToggleViewMode = viewModel::toggleDocsViewMode,
                                    onScanNewDoc = { onLaunchCamera(true) },
                                    onScanIdCard = onLaunchIdCardCamera,
                                    onScanQr = onLaunchQrCamera,
                                    onOpenQrLog = viewModel::openQrLogDialog,
                                    onImportPhotosNewDoc = { onPickPhotos(true) },
                                    onImportPdf = onImportPdf,
                                    onMergePdfFiles = onMergePdfFiles,
                                    onExtractPdfPages = onExtractPdfPages,
                                    onImportProject = onImportProject,
                                    onMergeDocs = viewModel::openMergeDialog,
                                    onCreateSampleDoc = { viewModel.addSamplePage(createNewDoc = true) },
                                    onOpenDocument = { viewModel.openDocument(it.id, StudioTab.PAGES) },
                                    onExportDocument = { viewModel.openDocument(it.id, StudioTab.EXPORT) },
                                    onShareDocumentPdf = viewModel::shareDocumentPdf,
                                    onToggleFavorite = { viewModel.toggleFavorite(it.id) },
                                    onTogglePin = { viewModel.togglePinDocument(it.id) },
                                    onToggleVaultLock = { viewModel.toggleVaultLock(it.id) },
                                    onManageTags = viewModel::openTagsDialog,
                                    onSetExpiry = viewModel::openExpiryDialog,
                                    onPinDocToHome = onPinDocToHome,
                                    onTriggerBackup = { onRequestEncryptedBackup() },
                                    onMoveToFolder = viewModel::requestMoveToFolder,
                                    onRenameDocument = viewModel::requestRenameDocument,
                                    onDeleteDocument = {
                                        if (it.isTrashed) viewModel.requestDeleteDocument(it) else viewModel.moveDocumentToTrash(it.id)
                                    },
                                    onRestoreDocument = { viewModel.restoreDocument(it.id) },
                                    onEmptyTrash = viewModel::requestEmptyTrash,
                                    onBulkMoveToFolder = viewModel::requestBulkMoveToFolder,
                                    onBulkMerge = viewModel::openMergeDialogWithSelection,
                                    onBulkAddTag = viewModel::bulkAddTagToDocs,
                                    onBulkOcr = viewModel::bulkRunOcrOnDocs,
                                    onSelectScanProfile = viewModel::updateActiveScanProfile,
                                    onSelectQuickScanFolder = viewModel::updateQuickScanFolder,
                                    onBulkToggleVaultLock = viewModel::bulkToggleVaultLock,
                                    onBulkTrash = viewModel::bulkTrashDocuments,
                                    onBulkRestore = viewModel::bulkRestoreDocuments,
                                    onBulkDeleteForever = viewModel::bulkDeleteDocumentsForever,
                                    onCompressPdf = onCompressPdf,
                                    onOpenQrGenerator = viewModel::openQrGeneratorDialog,
                                    onOpenExpenseDashboard = viewModel::openExpenseDashboardDialog,
                                    onOpenDiffDialog = viewModel::openDiffDialog,
                                    onOpenCollageDialog = viewModel::openCollageDialog,
                                    onOpenExpiryChecklist = viewModel::openExpiryChecklistDialog,
                                    onBulkWatermark = viewModel::openBatchWatermarkDialog,
                                    onManageFolders = viewModel::openManageFoldersDialog,
                                    onEditFolder = viewModel::openEditFolderDialog
                                )
                                Spacer(modifier = Modifier.height(24.dp))
                            }
                        } else {
                            Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                Column(modifier = Modifier.weight(1.45f).verticalScroll(rememberScrollState())) {
                                    PagesScreen(
                                        state = state,
                                        repository = viewModel.repository,
                                        gridColumns = 3,
                                        onBackToDocs = { viewModel.setTab(StudioTab.DOCS) },
                                        onRenameActiveDoc = { state.activeDocument?.let(viewModel::requestRenameDocument) },
                                        onOpenCamera = { onLaunchCamera(false) },
                                        onAddPhotos = { onPickPhotos(false) },
                                        onImportProject = onImportProject,
                                        onTrySample = { viewModel.addSamplePage(createNewDoc = false) },
                                        onSplitRange = viewModel::openSplitRangeDialog,
                                        onDismissNotice = viewModel::dismissNotice,
                                        onSelectPage = { viewModel.selectPage(it, navigateToEdit = false) },
                                        onEditPage = { viewModel.selectPage(it, navigateToEdit = false) },
                                        onDuplicatePage = viewModel::duplicatePage,
                                        onMovePageToDoc = viewModel::requestMovePageToDoc,
                                        onMovePage = viewModel::movePage,
                                        onDeletePage = viewModel::deletePage,
                                        onBulkExportSelected = viewModel::exportOnlySelectedPages,
                                        onBulkShareSelected = viewModel::shareSelectedPagesAsPdf,
                                        onBulkSplitSelected = viewModel::bulkSplitPagesToNewDoc,
                                        onBulkMoveSelectedToDoc = viewModel::requestBulkMovePagesToDoc,
                                        onBulkDeleteSelected = viewModel::bulkDeletePages,
                                        onSaveProject = onSaveProject,
                                        onClearAll = viewModel::requestClearAll,
                                        onRemoveDuplicatePages = viewModel::removeDuplicatePagesInActiveDoc,
                                        onToggleRecordVoiceMemo = onRequestVoiceMemoRecord,
                                        onTogglePlayVoiceMemo = viewModel::togglePlayVoiceMemo,
                                        onDeleteVoiceMemo = viewModel::deleteVoiceMemo,
                                        onOpenCollageDialog = viewModel::openCollageDialog,
                                        onOpenDiffDialog = viewModel::openDiffDialog,
                                        onOpenExpenseDashboard = viewModel::openExpenseDashboardDialog,
                                        onOpenReorderDialog = viewModel::openReorderDialog,
                                        onOpenReader = viewModel::openDocumentViewer,
                                        onOpenMarginTrim = viewModel::openMarginTrimDialog
                                    )
                                    Spacer(modifier = Modifier.height(24.dp))
                                }
                                Column(
                                    modifier = Modifier.weight(0.95f).verticalScroll(rememberScrollState()),
                                    verticalArrangement = Arrangement.spacedBy(16.dp)
                                ) {
                                    EditScreen(
                                        state = state,
                                        repository = viewModel.repository,
                                        showLargePreview = true,
                                        pinPreview = false,
                                        onSelectAdjacent = viewModel::selectAdjacentPage,
                                        onNameChange = viewModel::updatePageName,
                                        onFilterChange = viewModel::updateFilter,
                                        onContrastChange = viewModel::updateContrast,
                                        onBrightnessChange = viewModel::updateBrightness,
                                        onSaturationChange = viewModel::updateSaturation,
                                        onSharpnessChange = viewModel::updateSharpness,
                                        onAntiGlareChange = viewModel::updateAntiGlare,
                                        onBwThresholdChange = viewModel::updateBwThreshold,
                                        onSliderCommit = viewModel::commitEditCheckpoint,
                                        onApplyFilterToAll = viewModel::applyEnhancementToAllPages,
                                        onUndoEdit = viewModel::undoSelectedPageEdit,
                                        onRedoEdit = viewModel::redoSelectedPageEdit,
                                        onRotate = viewModel::rotateSelectedPage,
                                        onCrop = { viewModel.openCropModal(autoDetect = false) },
                                        onDetectCorners = { viewModel.openCropModal(autoDetect = true) },
                                        onOpenMarkup = viewModel::openMarkupDialog,
                                        onAutoMaskPrivacy = viewModel::autoMaskPrivacyOnSelected,
                                        onSplitBook = viewModel::splitSelectedPageAsBook,
                                        onRevertCrop = viewModel::revertSelectedPageCrop,
                                        onOcrLanguageChange = viewModel::updateOcrLanguage,
                                        onRunOcr = viewModel::runOcrOnSelected,
                                        onRunOcrAll = viewModel::runOcrOnAllPages,
                                        onApplySuggestedTitle = viewModel::applySuggestedDocTitle,
                                        onExportThisPage = {
                                            state.selectedPage?.let { viewModel.exportOnlySelectedPages(setOf(it.id)) }
                                        },
                                        onToggleReadAloud = viewModel::toggleReadAloud,
                                        onExtractReceipt = viewModel::extractReceiptFromSelected,
                                        onTextChange = viewModel::updatePageText,
                                        onCopyText = { viewModel.showToast("Text copied to clipboard") },
                                        onBookmarkTitleChange = viewModel::updatePageBookmarkTitle,
                                        onRemoveFingers = viewModel::removeFingersOnSelected,
                                        onDewarpBook = viewModel::dewarpSelectedBookPage,
                                        onOpenPassportSheet = viewModel::openPassportDialog,
                                        onOpenBusinessCard = viewModel::openBusinessCardDialog,
                                        onOpenReader = viewModel::openDocumentViewer,
                                        onOpenMarginTrim = viewModel::openMarginTrimDialog,
                                        onCleanOcrText = viewModel::cleanSelectedPageOcrText,
                                        onResetToDefault = viewModel::resetSelectedPageToDefault,
                                        onToggleHandwritingOcr = viewModel::toggleOcrHandwritingMode,
                                        onAutoWhiteBalanceChange = viewModel::updateAutoWhiteBalance,
                                        onOpenComparePages = viewModel::openComparePagesDialog,
                                        onOpenSplitDoc = viewModel::openSplitDocDialog,
                                        onSelectPageIndex = viewModel::selectPageByIndex,
                                        onAutoDeskew = viewModel::deskewSelectedPage,
                                        onOpenVersionHistory = viewModel::openVersionHistoryDialog
                                    )
                                    ExportScreen(
                                        state = state,
                                        repository = viewModel.repository,
                                        savedSignatures = state.savedSignatures,
                                        onToggleExportPage = viewModel::toggleExportPageSelection,
                                        onSelectAllExportPages = viewModel::setExportAllPages,
                                        onClearExportPageSelection = viewModel::setExportNoPages,
                                        onApplyPreset = viewModel::applyExportPreset,
                                        onOpenExportSheet = viewModel::openExportSheet,
                                        onFileNameChange = viewModel::updatePdfFileName,
                                        onPaperSizeChange = viewModel::updatePaperSize,
                                        onOrientationChange = viewModel::updateOrientation,
                                        onQualityChange = viewModel::updatePdfQuality,
                                        onMarginChange = viewModel::updateMargin,
                                        onPagesPerSheetChange = viewModel::updatePagesPerSheet,
                                        onTargetMaxKbChange = viewModel::updateTargetMaxSizeKb,
                                        onWatermarkTextChange = viewModel::updateWatermarkText,
                                        onWatermarkSignatureChange = viewModel::updateWatermarkSignatureId,
                                        onWatermarkPositionChange = viewModel::updateWatermarkPosition,
                                        onWatermarkOpacityChange = viewModel::updateWatermarkOpacity,
                                        onWatermarkAngleChange = viewModel::updateWatermarkAngleDeg,
                                        onAddBookmarksChange = viewModel::updateAddBookmarks,
                                        onDarkReadingModeChange = viewModel::updateDarkReadingMode,
                                        onBookletModeChange = viewModel::updateBookletMode,
                                        onHeaderChange = viewModel::updateHeaderText,
                                        onFooterChange = viewModel::updateFooterText,
                                        onDateStampChange = viewModel::updateAddDateStamp,
                                        onPageNumbersChange = viewModel::updateAddPageNumbers,
                                        onTextLayerChange = viewModel::updateAddTextLayer,
                                        onExportPdf = viewModel::exportPdf,
                                        onExportImages = viewModel::exportImagesAndShare,
                                        onExportLongImage = viewModel::exportLongImageAndShare,
                                        onExportDocx = viewModel::exportDocxAndShare,
                                        onExportXlsx = viewModel::exportXlsxAndShare,
                                        onExportReceiptCsv = viewModel::exportReceiptsCsvAndShare,
                                        onExportTableCsv = viewModel::exportStructuredTableCsvAndShare,
                                        onExportText = viewModel::exportTxtOrMd,
                                        onPrint = viewModel::printCurrentDocument,
                                        onSharePdf = { state.lastExport?.let { onSharePdfPath(it.absolutePath, it.fileName) } },
                                        onOpenPdf = onOpenPdf,
                                        onSavePdfCopy = onSavePdfCopy,
                                        onOpenOrBuildPdf = { viewModel.exportAndPerformPdfAction("open") },
                                        onSaveOrBuildPdf = { viewModel.exportAndPerformPdfAction("save") },
                                        onShareOrBuildPdf = { viewModel.exportAndPerformPdfAction("share") },
                                        onLanTransferPdf = viewModel::prepareLanTransferForActivePdf,
                                        onExportZipBundle = viewModel::exportZipBundleAndShare,
                                        onSaveProject = onSaveProject,
                                        onImportProject = onImportProject,
                                        onRequestEncryptedBackup = { onRequestEncryptedBackup() },
                                        onRequestRestoreBackup = { onRequestRestoreBackup() }
                                    )
                                    Spacer(modifier = Modifier.height(24.dp))
                                }
                            }
                        }
                    }
}

@Composable
private fun WideModeChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable(onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        color = if (selected) PaperSnapColors.MintSoft else PaperSnapColors.CardWhite,
        border = BorderStroke(1.dp, if (selected) PaperSnapColors.BrandGreen else PaperSnapColors.LineHairline)
    ) {
        Text(
            text = label,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Bold,
            color = if (selected) PaperSnapColors.MintInk else PaperSnapColors.InkPrimary,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
        )
    }
}
