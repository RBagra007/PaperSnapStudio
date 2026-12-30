package com.papersnap.studio.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhonelinkLock
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.papersnap.studio.core.AppLanguage
import com.papersnap.studio.core.AppSettings
import com.papersnap.studio.core.BackupFileNaming
import com.papersnap.studio.core.BackupRetentionHelper
import com.papersnap.studio.core.DocumentFolder
import com.papersnap.studio.core.DocumentNamingHelper
import com.papersnap.studio.core.EnhancementFilter
import com.papersnap.studio.core.LockSecretType
import com.papersnap.studio.core.OcrLanguage
import com.papersnap.studio.core.ScanProfile
import com.papersnap.studio.core.SecurityLock
import com.papersnap.studio.core.StorageBreakdown
import com.papersnap.studio.core.ThemeMode
import com.papersnap.studio.ui.screens.textFieldColors
import com.papersnap.studio.ui.theme.PaperSnapColors
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun SettingsDialog(
    settings: AppSettings,
    folders: List<DocumentFolder> = emptyList(),
    storageBreakdown: StorageBreakdown = StorageBreakdown(),
    hasAutoBackupPassword: Boolean = false,
    signaturesCount: Int = 0,
    stampsCount: Int = 0,
    defaultSignatureName: String? = null,
    defaultStampName: String? = null,
    onSettingsChange: (AppSettings) -> Unit,
    onSelectScanProfile: (ScanProfile) -> Unit = { onSettingsChange(settings.copy(activeScanProfile = it, defaultFilter = it.defaultFilter)) },
    onApplyNamingTemplateNow: () -> Unit = {},
    onCleanTempFiles: () -> Unit = {},
    onCleanOriginalBackups: () -> Unit = {},
    onEmptyTrash: () -> Unit = {},
    onSaveAutoBackupPassword: (String) -> Unit = {},
    onClearAutoBackupPassword: () -> Unit = {},
    onRunAutoBackupNow: () -> Unit = {},
    onManageSignaturesAndStamps: () -> Unit = {},
    onPickDefaultSaveFolder: () -> Unit = {},
    onRequestEncryptedBackup: () -> Unit = {},
    onRequestRestoreBackup: () -> Unit = {},
    onCheckForUpdates: () -> Unit = {},
    updateCheckStatus: String = "",
    updateChecking: Boolean = false,
    updateReleaseUrl: String? = null,
    onOpenUpdateUrl: (String) -> Unit = {},
    onOpenAbout: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var secretSetupTarget by remember { mutableStateOf<Pair<Boolean, LockSecretType>?>(null) }
    var showAutoBackupPwDialog by remember { mutableStateOf(false) }
    var confirmCleanOriginals by remember { mutableStateOf(false) }
    var phoneLockWarning by remember { mutableStateOf<String?>(null) }
    var vaultLockWarning by remember { mutableStateOf<String?>(null) }

    BackHandler {
        when {
            showAutoBackupPwDialog -> showAutoBackupPwDialog = false
            secretSetupTarget != null -> secretSetupTarget = null
            else -> onDismiss()
        }
    }

    // Activity-hosted overlay guarantees accurate system bar insets on Android 15 edge-to-edge.
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x99000000))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            )
            .systemBarsPadding()
            .imePadding()
            .padding(horizontal = 14.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                ),
            shape = RoundedCornerShape(20.dp),
            color = PaperSnapColors.CardWhite,
            border = BorderStroke(1.dp, PaperSnapColors.LineHairline)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 6.dp, top = 12.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("Settings", fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = PaperSnapColors.InkPrimary)
                        Text("Language, security, backup & scan defaults", fontSize = 12.sp, color = PaperSnapColors.InkMuted)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = PaperSnapColors.InkPrimary)
                    }
                }
                HorizontalDivider(thickness = 1.dp, color = PaperSnapColors.LineHairline)

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // UI Language EN / HI
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("App Language / भाषा", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.InkLabel)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AppLanguage.entries.forEach { lang ->
                                val selected = settings.language == lang
                                ChoicePill(lang.label, selected, Modifier.weight(1f)) {
                                    onSettingsChange(settings.copy(language = lang))
                                }
                            }
                        }
                    }

                    // Default OCR Language
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Offline OCR language", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.InkLabel)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            OcrLanguage.entries.forEach { lang ->
                                val selected = settings.ocrLanguage == lang
                                ChoicePill(lang.label, selected, horizontalPad = 12) {
                                    onSettingsChange(settings.copy(ocrLanguage = lang))
                                }
                            }
                        }
                        Text(
                            text = "Offline on-device scripts: Auto (EN + हिंदी), Latin (EN/FR/ES/DE…), Devanagari (HI/MR/NE), Chinese, Japanese & Korean.",
                            fontSize = 10.5.sp,
                            lineHeight = 14.sp,
                            color = PaperSnapColors.InkMuted
                        )
                    }

                    // Theme & Accent color selector
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Appearance", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.InkLabel)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ThemeMode.entries.forEach { mode ->
                                ChoicePill(mode.label, settings.themeMode == mode, Modifier.weight(1f)) {
                                    onSettingsChange(settings.copy(themeMode = mode))
                                }
                            }
                        }
                        Text("Accent color theme", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = PaperSnapColors.InkMuted)
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            com.papersnap.studio.core.AccentTheme.entries.forEach { accent ->
                                val selected = settings.accentTheme == accent
                                Surface(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(9.dp))
                                        .clickable { onSettingsChange(settings.copy(accentTheme = accent)) },
                                    color = if (selected) PaperSnapColors.MintSoft else PaperSnapColors.CardAlt,
                                    shape = RoundedCornerShape(9.dp),
                                    border = BorderStroke(if (selected) 1.5.dp else 1.dp, if (selected) PaperSnapColors.BrandGreen else PaperSnapColors.LineHairline)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(12.dp)
                                                .clip(androidx.compose.foundation.shape.CircleShape)
                                                .background(Color(accent.lightPrimary))
                                        )
                                        Text(
                                            accent.label,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (selected) PaperSnapColors.MintInk else PaperSnapColors.InkPrimary
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // App Lock (Whole App: PIN / Password / Fingerprint / Phone Lock)
                    Surface(
                        color = PaperSnapColors.CardAlt,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, PaperSnapColors.LineHairline)
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Lock, contentDescription = null, tint = PaperSnapColors.BrandGreen, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("App Lock (Whole App)", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.InkPrimary)
                            }
                            val appSecretLabel = if (settings.appLockSecretType == LockSecretType.PASSWORD) "Password" else "${settings.appPinLength}-digit PIN"
                            SettingsSwitchRow(
                                title = "Enable App Lock",
                                subtitle = when {
                                    settings.appLockEnabled && settings.useDeviceCredential && settings.appPinHash != null -> "Protected by Phone Lock + $appSecretLabel."
                                    settings.appLockEnabled && settings.useDeviceCredential -> "Uses phone screen lock (PIN/Pattern/Password/Fingerprint)."
                                    settings.appLockEnabled && settings.appPinHash != null -> "Locked with custom $appSecretLabel${if (settings.useBiometricLock) " + Fingerprint" else ""}."
                                    else -> "Lock the entire app with PIN, Password, Fingerprint, or Phone Lock."
                                },
                                checked = settings.appLockEnabled,
                                onCheckedChange = { enable ->
                                    phoneLockWarning = null
                                    if (!enable) {
                                        onSettingsChange(settings.copy(appLockEnabled = false))
                                    } else if (settings.appPinHash != null || settings.useDeviceCredential) {
                                        onSettingsChange(settings.copy(appLockEnabled = true))
                                    } else if (isDeviceScreenLockSet(context)) {
                                        onSettingsChange(settings.copy(appLockEnabled = true, useDeviceCredential = true))
                                    } else {
                                        secretSetupTarget = false to LockSecretType.PIN
                                    }
                                }
                            )
                            SettingsSwitchRow(
                                title = "Use Phone Lock",
                                subtitle = "Unlock with Android PIN, Pattern, Password, or Fingerprint/Face.",
                                checked = settings.useDeviceCredential && settings.appLockEnabled,
                                onCheckedChange = { enable ->
                                    if (enable) {
                                        if (isDeviceScreenLockSet(context)) {
                                            phoneLockWarning = null
                                            onSettingsChange(settings.copy(appLockEnabled = true, useDeviceCredential = true))
                                        } else {
                                            phoneLockWarning = "Set a phone lock (PIN, Pattern, or Password) in Android Settings first."
                                        }
                                    } else {
                                        phoneLockWarning = null
                                        val keepEnabled = settings.appLockEnabled && !settings.appPinHash.isNullOrBlank()
                                        onSettingsChange(
                                            settings.copy(
                                                useDeviceCredential = false,
                                                appLockEnabled = keepEnabled
                                            )
                                        )
                                    }
                                }
                            )
                            phoneLockWarning?.let { warning ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.PhonelinkLock, contentDescription = null, tint = PaperSnapColors.DangerRed, modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(warning, fontSize = 11.sp, lineHeight = 15.sp, color = PaperSnapColors.DangerRed)
                                }
                            }
                            if (settings.appPinHash != null && !settings.useDeviceCredential) {
                                SettingsSwitchRow(
                                    title = "Fingerprint / Face unlock",
                                    subtitle = "Allow biometric fingerprint/face unlock alongside your $appSecretLabel.",
                                    checked = settings.useBiometricLock,
                                    onCheckedChange = { onSettingsChange(settings.copy(useBiometricLock = it)) }
                                )
                            }
                            if (settings.appLockEnabled) {
                                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                    Text("Auto-lock timeout", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.InkLabel)
                                    Row(
                                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        com.papersnap.studio.core.AppLockTimeout.entries.forEach { t ->
                                            ChoicePill(
                                                label = t.label,
                                                selected = settings.appLockTimeout == t,
                                                modifier = Modifier.padding(0.dp),
                                                horizontalPad = 10
                                            ) {
                                                onSettingsChange(settings.copy(appLockTimeout = t))
                                            }
                                        }
                                    }
                                }
                            }
                            SettingsSwitchRow(
                                title = "Block screenshots & app previews",
                                subtitle = "Enables Android FLAG_SECURE to hide sensitive IDs and Vault docs in Recent Apps.",
                                checked = settings.blockScreenshots,
                                onCheckedChange = { onSettingsChange(settings.copy(blockScreenshots = it)) }
                            )
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                OutlinedButton(
                                    onClick = { secretSetupTarget = false to LockSecretType.PIN },
                                    modifier = Modifier.weight(1f).height(36.dp),
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, PaperSnapColors.LineHairline),
                                    contentPadding = PaddingValues(horizontal = 6.dp)
                                ) {
                                    Text(
                                        text = if (settings.appPinHash != null && settings.appLockSecretType == LockSecretType.PIN) "Change PIN" else "Set PIN",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = PaperSnapColors.InkPrimary,
                                        maxLines = 1
                                    )
                                }
                                OutlinedButton(
                                    onClick = { secretSetupTarget = false to LockSecretType.PASSWORD },
                                    modifier = Modifier.weight(1f).height(36.dp),
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, PaperSnapColors.LineHairline),
                                    contentPadding = PaddingValues(horizontal = 6.dp)
                                ) {
                                    Text(
                                        text = if (settings.appPinHash != null && settings.appLockSecretType == LockSecretType.PASSWORD) "Change Password" else "Set Password",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = PaperSnapColors.InkPrimary,
                                        maxLines = 1
                                    )
                                }
                            }
                            if (settings.appPinHash != null && settings.useDeviceCredential) {
                                TextButton(
                                    onClick = { onSettingsChange(settings.copy(appPinHash = null)) },
                                    modifier = Modifier.align(Alignment.End)
                                ) {
                                    Text("Remove custom $appSecretLabel", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.DangerRed)
                                }
                            }
                        }
                    }

                    // Separate Secret ID Vault Lock (Independent PIN / Password / Fingerprint / Phone Lock)
                    Surface(
                        color = PaperSnapColors.CardAlt,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, PaperSnapColors.LineHairline)
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Lock, contentDescription = null, tint = Color(0xFF6D28D9), modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Secret ID Vault Lock (Separate)", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.InkPrimary)
                            }
                            val vaultSecretLabel = if (settings.vaultSecretType == LockSecretType.PASSWORD) "Password" else "${settings.vaultPinLength}-digit PIN"
                            SettingsSwitchRow(
                                title = "Separate Vault Password / PIN",
                                subtitle = when {
                                    settings.vaultSeparateLockEnabled && settings.vaultSecretHash != null ->
                                        "Vault uses its own $vaultSecretLabel${if (settings.vaultUseBiometric) " + Fingerprint" else ""}."
                                    settings.vaultSeparateLockEnabled && settings.vaultUseDeviceCredential ->
                                        "Vault uses Phone Lock independently."
                                    else ->
                                        "Set a separate PIN or Password exclusively for locked IDs in Vault."
                                },
                                checked = settings.vaultSeparateLockEnabled,
                                onCheckedChange = { enable ->
                                    vaultLockWarning = null
                                    if (!enable) {
                                        onSettingsChange(settings.copy(vaultSeparateLockEnabled = false))
                                    } else if (settings.vaultSecretHash != null || settings.vaultUseDeviceCredential) {
                                        onSettingsChange(settings.copy(vaultSeparateLockEnabled = true))
                                    } else {
                                        secretSetupTarget = true to LockSecretType.PASSWORD
                                    }
                                }
                            )
                            if (settings.vaultSeparateLockEnabled) {
                                SettingsSwitchRow(
                                    title = "Vault Fingerprint / Face",
                                    subtitle = "Allow biometric unlock for Vault documents.",
                                    checked = settings.vaultUseBiometric,
                                    onCheckedChange = { onSettingsChange(settings.copy(vaultUseBiometric = it)) }
                                )
                                SettingsSwitchRow(
                                    title = "Vault Phone Lock",
                                    subtitle = "Also allow Android screen lock to open Vault.",
                                    checked = settings.vaultUseDeviceCredential,
                                    onCheckedChange = { enable ->
                                        if (enable) {
                                            if (isDeviceScreenLockSet(context)) {
                                                vaultLockWarning = null
                                                onSettingsChange(settings.copy(vaultUseDeviceCredential = true))
                                            } else {
                                                vaultLockWarning = "Set a phone lock in Android Settings first."
                                            }
                                        } else {
                                            vaultLockWarning = null
                                            val keepOn = !settings.vaultSecretHash.isNullOrBlank()
                                            onSettingsChange(settings.copy(vaultUseDeviceCredential = false, vaultSeparateLockEnabled = keepOn))
                                        }
                                    }
                                )
                            }
                            vaultLockWarning?.let { warning ->
                                Text(warning, fontSize = 11.sp, color = PaperSnapColors.DangerRed)
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                OutlinedButton(
                                    onClick = { secretSetupTarget = true to LockSecretType.PIN },
                                    modifier = Modifier.weight(1f).height(36.dp),
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, PaperSnapColors.LineHairline),
                                    contentPadding = PaddingValues(horizontal = 6.dp)
                                ) {
                                    Text(
                                        text = if (settings.vaultSecretHash != null && settings.vaultSecretType == LockSecretType.PIN) "Change PIN" else "Vault PIN",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = PaperSnapColors.InkPrimary,
                                        maxLines = 1
                                    )
                                }
                                OutlinedButton(
                                    onClick = { secretSetupTarget = true to LockSecretType.PASSWORD },
                                    modifier = Modifier.weight(1f).height(36.dp),
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, PaperSnapColors.LineHairline),
                                    contentPadding = PaddingValues(horizontal = 6.dp)
                                ) {
                                    Text(
                                        text = if (settings.vaultSecretHash != null && settings.vaultSecretType == LockSecretType.PASSWORD) "Change Pass" else "Vault Password",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = PaperSnapColors.InkPrimary,
                                        maxLines = 1
                                    )
                                }
                            }
                            if (settings.vaultSeparateLockEnabled || settings.vaultSecretHash != null) {
                                TextButton(
                                    onClick = {
                                        onSettingsChange(
                                            settings.copy(
                                                vaultSeparateLockEnabled = false,
                                                vaultSecretHash = null,
                                                vaultUseDeviceCredential = false
                                            )
                                        )
                                    },
                                    modifier = Modifier.align(Alignment.End)
                                ) {
                                    Text("Remove separate Vault lock", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.DangerRed)
                                }
                            }
                        }
                    }

                    // Default filter for new scans
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Default filter for new scans", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.InkLabel)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            EnhancementFilter.entries.forEach { filter ->
                                ChoicePill(filter.label, settings.defaultFilter == filter, Modifier.padding(0.dp), horizontalPad = 12) {
                                    onSettingsChange(settings.copy(defaultFilter = filter))
                                }
                            }
                        }
                    }

                    SettingsSwitchRow(
                        title = "Auto-capture by default",
                        subtitle = "Automatically click when 4 edges lock steady in camera.",
                        checked = settings.autoCaptureEnabled,
                        onCheckedChange = { onSettingsChange(settings.copy(autoCaptureEnabled = it)) }
                    )

                    SettingsSwitchRow(
                        title = "Open crop review after scanning",
                        subtitle = "Step through newly clicked pages to straighten/crop them right away.",
                        checked = settings.promptCropAfterCapture,
                        onCheckedChange = { onSettingsChange(settings.copy(promptCropAfterCapture = it)) }
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Auto-crop sensitivity", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.InkLabel)
                            Text("${settings.cropSensitivity}%", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, color = PaperSnapColors.BrandGreen)
                        }
                        Text(
                            "Higher values catch faint white paper on light tables; lower values prevent false crops.",
                            fontSize = 10.5.sp,
                            color = PaperSnapColors.InkMuted
                        )
                        androidx.compose.material3.Slider(
                            value = settings.cropSensitivity.toFloat(),
                            onValueChange = { onSettingsChange(settings.copy(cropSensitivity = it.toInt().coerceIn(0, 100))) },
                            valueRange = 0f..100f
                        )
                    }

                    SettingsSwitchRow(
                        title = "Volume button shutter",
                        subtitle = "Press Volume Up or Down inside camera to capture.",
                        checked = settings.volumeShutterEnabled,
                        onCheckedChange = { onSettingsChange(settings.copy(volumeShutterEnabled = it)) }
                    )

                    SettingsSwitchRow(
                        title = "Strip EXIF metadata on export",
                        subtitle = "Exports re-encode clean images without camera/GPS tags.",
                        checked = settings.stripExifOnExport,
                        onCheckedChange = { onSettingsChange(settings.copy(stripExifOnExport = it)) }
                    )

                    // Auto-Empty Trash retention
                    val trashOptions = listOf(0 to "Never", 7 to "7d", 30 to "30d", 90 to "90d")
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Auto-empty Trash", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.InkLabel)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            trashOptions.forEach { (days, label) ->
                                ChoicePill(label, settings.autoEmptyTrashDays == days, Modifier.weight(1f)) {
                                    onSettingsChange(settings.copy(autoEmptyTrashDays = days))
                                }
                            }
                        }
                    }

                    // Magnifier drag sensitivity
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Corner drag precision", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.InkLabel)
                            Text(
                                text = "${(settings.magnifierSensitivity * 100).roundToInt()}%",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = PaperSnapColors.BrandGreen
                            )
                        }
                        Slider(
                            value = settings.magnifierSensitivity,
                            onValueChange = { onSettingsChange(settings.copy(magnifierSensitivity = it.coerceIn(0.45f, 1.0f))) },
                            valueRange = 0.45f..1.0f,
                            colors = SliderDefaults.colors(
                                thumbColor = PaperSnapColors.BrandGreen,
                                activeTrackColor = PaperSnapColors.BrandGreen,
                                inactiveTrackColor = PaperSnapColors.LineHairline
                            )
                        )
                    }

                    // Document naming template
                    val patterns = listOf(
                        "dd MMM, HH:mm" to "25 Dec, 17:30",
                        "yyyy-MM-dd HH-mm" to "2026-12-25 17-30",
                        "dd-MM-yyyy" to "25-12-2026"
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Default scan naming format", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.InkLabel)
                        patterns.forEach { (pattern, example) ->
                            val selected = settings.namingDatePattern == pattern
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(9.dp))
                                    .clickable { onSettingsChange(settings.copy(namingDatePattern = pattern)) },
                                color = if (selected) PaperSnapColors.MintSoft else PaperSnapColors.CardAlt,
                                shape = RoundedCornerShape(9.dp),
                                border = BorderStroke(1.dp, if (selected) PaperSnapColors.BrandGreen else PaperSnapColors.LineHairline)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(pattern, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = if (selected) PaperSnapColors.MintInk else PaperSnapColors.InkPrimary)
                                    Text("e.g. Scan $example", fontSize = 11.sp, color = PaperSnapColors.InkMuted)
                                }
                            }
                        }
                    }

                    // Digital Signatures & Stamps Manager entry
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = onManageSignaturesAndStamps),
                        color = PaperSnapColors.CardAlt,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, PaperSnapColors.LineHairline)
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f).padding(end = 8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(RoundedCornerShape(9.dp))
                                        .background(PaperSnapColors.MintSoft),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.Verified, contentDescription = null, tint = PaperSnapColors.BrandGreen, modifier = Modifier.size(18.dp))
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text("Digital Signatures & Stamps", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.InkPrimary)
                                    val summaryText = buildString {
                                        append("$signaturesCount sign · $stampsCount stamp")
                                        if (!defaultSignatureName.isNullOrBlank()) append(" · Def: $defaultSignatureName")
                                        if (!defaultStampName.isNullOrBlank()) append(" · Stamp: $defaultStampName")
                                    }
                                    Text(summaryText, fontSize = 11.sp, color = PaperSnapColors.InkMuted, maxLines = 1)
                                    Text("View, upload, edit details, set defaults & delete", fontSize = 10.5.sp, color = PaperSnapColors.MintInk)
                                }
                            }
                            Icon(Icons.Rounded.ChevronRight, contentDescription = "Manage", tint = PaperSnapColors.BrandGreen, modifier = Modifier.size(20.dp))
                        }
                    }

                    // Default File Save Location (Always ask vs Persistent Folder)
                    Surface(
                        color = PaperSnapColors.CardAlt,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, PaperSnapColors.LineHairline)
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.FolderOpen, contentDescription = null, tint = PaperSnapColors.BrandGreen, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("File save location", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.InkPrimary)
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ChoicePill(
                                    label = "Always ask",
                                    selected = settings.defaultSaveFolderUri == null,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    onSettingsChange(
                                        settings.copy(
                                            defaultSaveFolderUri = null,
                                            defaultSaveFolderLabel = null
                                        )
                                    )
                                }
                                ChoicePill(
                                    label = "Default folder",
                                    selected = settings.defaultSaveFolderUri != null,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    onPickDefaultSaveFolder()
                                }
                            }
                            if (settings.defaultSaveFolderUri != null) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                        Text(
                                            text = settings.defaultSaveFolderLabel ?: "Selected folder",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = PaperSnapColors.MintInk
                                        )
                                        Text(
                                            text = "Saved exports go here automatically without asking each time.",
                                            fontSize = 10.5.sp,
                                            lineHeight = 14.sp,
                                            color = PaperSnapColors.InkMuted
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = onPickDefaultSaveFolder,
                                        shape = RoundedCornerShape(8.dp),
                                        border = BorderStroke(1.dp, PaperSnapColors.BrandGreen.copy(alpha = 0.5f)),
                                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                        modifier = Modifier.height(32.dp)
                                    ) {
                                        Text("Change", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.BrandGreen)
                                    }
                                }
                            } else {
                                Text(
                                    text = "You will be prompted where to save each exported PDF, image, DOCX, XLSX, CSV, or QR log.",
                                    fontSize = 11.sp,
                                    lineHeight = 15.sp,
                                    color = PaperSnapColors.InkMuted
                                )
                            }
                        }
                    }

                    // Encrypted Local Backup & Restore (AES-256-GCM)
                    val backupOptions = listOf(0 to "Off", 1 to "Daily", 7 to "Weekly", 30 to "Monthly")
                    val autoIntervalOptions = listOf(1 to "Daily", 7 to "Weekly", 30 to "Monthly")
                    Surface(
                        color = PaperSnapColors.CardAlt,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, PaperSnapColors.LineHairline)
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Encrypted Local Backup (AES-256)", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.InkPrimary)
                            }
                            Text(
                                text = "Last backup: ${com.papersnap.studio.core.ExpiryReminderHelper.formatLastBackup(settings.lastBackupMillis)}",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = PaperSnapColors.MintInk
                            )
                            Text(
                                text = if (settings.defaultSaveFolderUri != null) {
                                    "Saves timestamped .papersnap.backup directly into ${settings.defaultSaveFolderLabel ?: "your default folder"}."
                                } else {
                                    "Save a password-protected .papersnap.backup archive to device storage or any cloud folder."
                                },
                                fontSize = 11.sp,
                                color = PaperSnapColors.InkMuted
                            )
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = { onDismiss(); onRequestEncryptedBackup() },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(9.dp),
                                    border = BorderStroke(1.dp, PaperSnapColors.LineHairline)
                                ) {
                                    Icon(Icons.Rounded.Backup, contentDescription = null, modifier = Modifier.size(15.dp), tint = PaperSnapColors.BrandGreen)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Backup", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.InkPrimary)
                                }
                                OutlinedButton(
                                    onClick = { onDismiss(); onRequestRestoreBackup() },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(9.dp),
                                    border = BorderStroke(1.dp, PaperSnapColors.LineHairline)
                                ) {
                                    Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(15.dp), tint = PaperSnapColors.BrandGreen)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Restore", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.InkPrimary)
                                }
                            }

                            HorizontalDivider(thickness = 1.dp, color = PaperSnapColors.LineHairline)

                            // Timestamped Backup Filename Format
                            Text("Backup filename format", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.InkLabel)
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                BackupFileNaming.presetTemplates.forEach { (tpl, label) ->
                                    ChoicePill(label, settings.backupFileNameTemplate == tpl, horizontalPad = 10) {
                                        onSettingsChange(settings.copy(backupFileNameTemplate = tpl))
                                    }
                                }
                            }
                            OutlinedTextField(
                                value = settings.backupFileNameTemplate,
                                onValueChange = { next ->
                                    onSettingsChange(settings.copy(backupFileNameTemplate = next.take(64)))
                                },
                                label = { Text("Custom pattern ({timestamp}, {date}, {time})", fontSize = 10.5.sp) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(9.dp),
                                colors = textFieldColors()
                            )
                            val backupPreview = remember(settings.backupFileNameTemplate) {
                                BackupFileNaming.formatBackupFileName(settings.backupFileNameTemplate)
                            }
                            Text(
                                text = "Preview: $backupPreview",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = PaperSnapColors.MintInk
                            )

                            HorizontalDivider(thickness = 1.dp, color = PaperSnapColors.LineHairline)

                            // Scheduled Automatic Backup (Android Keystore-wrapped password)
                            SettingsSwitchRow(
                                title = "Automatic encrypted backup",
                                subtitle = when {
                                    settings.autoBackupEnabled && settings.defaultSaveFolderUri == null ->
                                        "Pick a Default Save Folder above so auto-backup can write files."
                                    settings.autoBackupEnabled && !hasAutoBackupPassword ->
                                        "Set an auto-backup password to start saving automatically."
                                    settings.autoBackupEnabled ->
                                        "Saves automatically every ${settings.autoBackupDays} day(s) using the timestamp format above."
                                    else ->
                                        "Automatically create timestamped encrypted backups into your default folder."
                                },
                                checked = settings.autoBackupEnabled,
                                onCheckedChange = { enabled ->
                                    if (enabled && settings.defaultSaveFolderUri == null) {
                                        onPickDefaultSaveFolder()
                                    } else if (enabled && !hasAutoBackupPassword) {
                                        showAutoBackupPwDialog = true
                                    } else {
                                        onSettingsChange(settings.copy(autoBackupEnabled = enabled))
                                    }
                                }
                            )
                            if (settings.autoBackupEnabled || hasAutoBackupPassword) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                    autoIntervalOptions.forEach { (days, label) ->
                                        ChoicePill(label, settings.autoBackupDays == days, Modifier.weight(1f)) {
                                            onSettingsChange(settings.copy(autoBackupDays = days))
                                        }
                                    }
                                }
                                Text("Keep last backups (auto-prune)", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.InkLabel)
                                Row(
                                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    BackupRetentionHelper.keepCountOptions.forEach { (count, label) ->
                                        ChoicePill(label, settings.autoBackupKeepCount == count, Modifier) {
                                            onSettingsChange(settings.copy(autoBackupKeepCount = count))
                                        }
                                    }
                                }
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                    OutlinedButton(
                                        onClick = { showAutoBackupPwDialog = true },
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(9.dp),
                                        border = BorderStroke(1.dp, PaperSnapColors.LineHairline)
                                    ) {
                                        Text(
                                            if (hasAutoBackupPassword) "Change key" else "Set password",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = PaperSnapColors.InkPrimary,
                                            maxLines = 1
                                        )
                                    }
                                    if (hasAutoBackupPassword && settings.defaultSaveFolderUri != null) {
                                        OutlinedButton(
                                            onClick = onRunAutoBackupNow,
                                            modifier = Modifier.weight(1f),
                                            shape = RoundedCornerShape(9.dp),
                                            border = BorderStroke(1.dp, PaperSnapColors.BrandGreen.copy(alpha = 0.5f))
                                        ) {
                                            Text("Run now", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.BrandGreen, maxLines = 1)
                                        }
                                    }
                                    if (hasAutoBackupPassword) {
                                        OutlinedButton(
                                            onClick = onClearAutoBackupPassword,
                                            modifier = Modifier.weight(1f),
                                            shape = RoundedCornerShape(9.dp),
                                            border = BorderStroke(1.dp, PaperSnapColors.LineHairline)
                                        ) {
                                            Text("Clear key", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.DangerRed, maxLines = 1)
                                        }
                                    }
                                }
                            } else {
                                Text("Backup reminder", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.InkLabel)
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                    backupOptions.forEach { (days, label) ->
                                        ChoicePill(label, settings.backupReminderDays == days, Modifier.weight(1f)) {
                                            onSettingsChange(settings.copy(backupReminderDays = days))
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Workflow Profile & Smart Naming Template
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = PaperSnapColors.CardAlt,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, PaperSnapColors.LineHairline)
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Workflow Profile & Smart Naming", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.InkPrimary)
                            Text(
                                settings.activeScanProfile.description,
                                fontSize = 11.sp,
                                color = PaperSnapColors.InkMuted
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                ScanProfile.entries.forEach { profile ->
                                    ChoicePill(profile.shortLabel, settings.activeScanProfile == profile, horizontalPad = 10) {
                                        onSelectScanProfile(profile)
                                    }
                                }
                            }
                            if (folders.isNotEmpty()) {
                                Text("Quick scan target folder", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.InkLabel)
                                Row(
                                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                                ) {
                                    ChoicePill("Auto", settings.quickScanFolderId == null, horizontalPad = 10) {
                                        onSettingsChange(settings.copy(quickScanFolderId = null))
                                    }
                                    folders.forEach { f ->
                                        ChoicePill(f.name, settings.quickScanFolderId == f.id, horizontalPad = 10) {
                                            onSettingsChange(settings.copy(quickScanFolderId = f.id))
                                        }
                                    }
                                }
                            }
                            Text("Export filename template", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.InkLabel)
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                DocumentNamingHelper.presetTemplates.forEach { (tpl, label) ->
                                    ChoicePill(label, settings.namingTemplate == tpl, horizontalPad = 10) {
                                        onSettingsChange(settings.copy(namingTemplate = tpl))
                                    }
                                }
                            }
                            val previewName = remember(settings.namingTemplate, settings.activeScanProfile) {
                                DocumentNamingHelper.formatFileName(
                                    template = settings.namingTemplate,
                                    title = "Electric-Bill",
                                    category = settings.activeScanProfile.shortLabel,
                                    ocrText = "Invoice No: INV-2026-42",
                                    sequenceNumber = 1
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Preview: $previewName.pdf",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = PaperSnapColors.MintInk,
                                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                                    maxLines = 1
                                )
                                TextButton(onClick = onApplyNamingTemplateNow) {
                                    Text("Apply to active", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.BrandGreen)
                                }
                            }
                            SettingsSwitchRow(
                                title = "Smart auto-classify after OCR",
                                subtitle = "Auto-suggest folders, tags, and Vault lock for bills, IDs & receipts.",
                                checked = settings.smartAutoClassify,
                                onCheckedChange = { onSettingsChange(settings.copy(smartAutoClassify = it)) }
                            )
                        }
                    }

                    // Quick Form Filler Profile (used in Markup Studio)
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = PaperSnapColors.CardAlt,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, PaperSnapColors.LineHairline)
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Quick Form Filler Profile", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.InkPrimary)
                            Text("Stamp saved details onto scanned forms with 1 tap inside Markup Studio.", fontSize = 11.sp, color = PaperSnapColors.InkMuted)
                            OutlinedTextField(
                                value = settings.formFullName,
                                onValueChange = { onSettingsChange(settings.copy(formFullName = it.take(80))) },
                                label = { Text("Full Name", fontSize = 11.sp) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(9.dp),
                                colors = textFieldColors()
                            )
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = settings.formPhone,
                                    onValueChange = { onSettingsChange(settings.copy(formPhone = it.take(24))) },
                                    label = { Text("Phone", fontSize = 11.sp) },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(9.dp),
                                    colors = textFieldColors()
                                )
                                OutlinedTextField(
                                    value = settings.formGstin,
                                    onValueChange = { onSettingsChange(settings.copy(formGstin = it.take(24))) },
                                    label = { Text("GSTIN (optional)", fontSize = 11.sp) },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(9.dp),
                                    colors = textFieldColors()
                                )
                            }
                            OutlinedTextField(
                                value = settings.formEmail,
                                onValueChange = { onSettingsChange(settings.copy(formEmail = it.take(80))) },
                                label = { Text("Email", fontSize = 11.sp) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(9.dp),
                                colors = textFieldColors()
                            )
                            OutlinedTextField(
                                value = settings.formAddress,
                                onValueChange = { onSettingsChange(settings.copy(formAddress = it.take(160))) },
                                label = { Text("Address", fontSize = 11.sp) },
                                maxLines = 2,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(9.dp),
                                colors = textFieldColors()
                            )
                        }
                    }

                    // Storage Analyzer & Orphan Cleanup
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = PaperSnapColors.CardAlt,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, PaperSnapColors.LineHairline)
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Storage Analyzer", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.InkPrimary)
                                Text(
                                    formatStorageMb(storageBreakdown.totalBytes),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = PaperSnapColors.MintInk
                                )
                            }
                            Text(
                                text = "Scans: ${formatStorageMb(storageBreakdown.scanBytes)} · Originals: ${formatStorageMb(storageBreakdown.originalBackupBytes)} (${storageBreakdown.originalBackupCount}) · Signatures: ${formatStorageMb(storageBreakdown.signatureBytes)} · Temp: ${formatStorageMb(storageBreakdown.tempBytes)}",
                                fontSize = 11.sp,
                                lineHeight = 15.sp,
                                color = PaperSnapColors.InkMuted
                            )
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                OutlinedButton(
                                    onClick = onCleanTempFiles,
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(9.dp),
                                    border = BorderStroke(1.dp, PaperSnapColors.LineHairline)
                                ) {
                                    Text("Clean temp", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.InkPrimary, maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = { confirmCleanOriginals = true },
                                    enabled = storageBreakdown.originalBackupCount > 0,
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(9.dp),
                                    border = BorderStroke(1.dp, PaperSnapColors.LineHairline)
                                ) {
                                    Text("Drop backups", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.InkPrimary, maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = onEmptyTrash,
                                    enabled = storageBreakdown.trashDocCount > 0,
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(9.dp),
                                    border = BorderStroke(1.dp, PaperSnapColors.LineHairline)
                                ) {
                                    Text("Empty trash", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.DangerRed, maxLines = 1)
                                }
                            }
                            if (confirmCleanOriginals) {
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    color = Color(0xFFFFF7ED),
                                    shape = RoundedCornerShape(9.dp),
                                    border = BorderStroke(1.dp, Color(0xFFFDBA74))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            "Remove ${storageBreakdown.originalBackupCount} pre-crop backup(s)?",
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color(0xFF9A3412),
                                            modifier = Modifier.weight(1f)
                                        )
                                        TextButton(onClick = { confirmCleanOriginals = false }) {
                                            Text("Cancel", fontSize = 11.sp, color = PaperSnapColors.InkPrimary)
                                        }
                                        TextButton(onClick = {
                                            confirmCleanOriginals = false
                                            onCleanOriginalBackups()
                                        }) {
                                            Text("Delete", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.DangerRed)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Manual GitHub Releases Update Checker
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = PaperSnapColors.CardAlt,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, PaperSnapColors.LineHairline)
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("App Updates (GitHub)", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.InkPrimary)
                                    Text(
                                        updateCheckStatus.ifBlank { "Checks GitHub Releases only when you tap below." },
                                        fontSize = 11.sp,
                                        color = PaperSnapColors.InkMuted
                                    )
                                }
                                OutlinedButton(
                                    onClick = onCheckForUpdates,
                                    enabled = !updateChecking,
                                    shape = RoundedCornerShape(9.dp),
                                    border = BorderStroke(1.dp, PaperSnapColors.BrandGreen.copy(alpha = 0.5f))
                                ) {
                                    Text(
                                        if (updateChecking) "Checking…" else "Check",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = PaperSnapColors.BrandGreen
                                    )
                                }
                            }
                            updateReleaseUrl?.let { url ->
                                TextButton(onClick = { onOpenUpdateUrl(url) }) {
                                    Text("Download latest release on GitHub →", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.BrandGreen)
                                }
                            }
                        }
                    }

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                onDismiss()
                                onOpenAbout()
                            },
                        color = PaperSnapColors.MintSoft,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, PaperSnapColors.MintBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Info, contentDescription = null, tint = PaperSnapColors.BrandGreen, modifier = Modifier.size(18.dp))
                                Column(modifier = Modifier.padding(start = 8.dp)) {
                                    Text("App info & developer", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.MintInk)
                                    Text("Made by Raman Mehta", fontSize = 11.sp, color = PaperSnapColors.NoticeText)
                                }
                            }
                            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = PaperSnapColors.MintInk, modifier = Modifier.size(18.dp))
                        }
                    }

                }

                HorizontalDivider(thickness = 1.dp, color = PaperSnapColors.LineHairline)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 14.dp)
                ) {
                    Button(
                        onClick = onDismiss,
                        modifier = Modifier.fillMaxWidth().height(44.dp),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PaperSnapColors.BrandGreen)
                    ) {
                        Text("Done", fontWeight = FontWeight.Bold, color = Color.White)
                    }
                }
            }
        }
    }

    secretSetupTarget?.let { (isVault, initialType) ->
        var chosenType by remember(isVault, initialType) { mutableStateOf(initialType) }
        var secret1 by remember(isVault, chosenType) { mutableStateOf("") }
        var secret2 by remember(isVault, chosenType) { mutableStateOf("") }
        var err by remember(isVault, chosenType) { mutableStateOf<String?>(null) }
        val targetLabel = if (isVault) "Vault" else "App Lock"
        AlertDialog(
            onDismissRequest = { secretSetupTarget = null },
            containerColor = PaperSnapColors.CardWhite,
            title = { Text("Set $targetLabel ${chosenType.label}", fontWeight = FontWeight.Bold, color = PaperSnapColors.InkPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        ChoicePill("PIN (4–6)", chosenType == LockSecretType.PIN, Modifier.weight(1f)) {
                            chosenType = LockSecretType.PIN
                        }
                        ChoicePill("Password", chosenType == LockSecretType.PASSWORD, Modifier.weight(1f)) {
                            chosenType = LockSecretType.PASSWORD
                        }
                    }
                    OutlinedTextField(
                        value = secret1,
                        onValueChange = { raw ->
                            secret1 = if (chosenType == LockSecretType.PIN) {
                                raw.filter(Char::isDigit).take(6)
                            } else {
                                raw.take(64)
                            }
                            err = null
                        },
                        singleLine = true,
                        label = {
                            Text(if (chosenType == LockSecretType.PIN) "New PIN (4–6 digits)" else "New Password (min 4 chars)")
                        },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = if (chosenType == LockSecretType.PIN) KeyboardType.NumberPassword else KeyboardType.Password
                        ),
                        colors = textFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = secret2,
                        onValueChange = { raw ->
                            secret2 = if (chosenType == LockSecretType.PIN) {
                                raw.filter(Char::isDigit).take(6)
                            } else {
                                raw.take(64)
                            }
                            err = null
                        },
                        singleLine = true,
                        label = { Text("Confirm ${chosenType.label}") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = if (chosenType == LockSecretType.PIN) KeyboardType.NumberPassword else KeyboardType.Password
                        ),
                        colors = textFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    err?.let { Text(it, fontSize = 11.5.sp, color = PaperSnapColors.DangerRed) }
                }
            },
            dismissButton = {
                TextButton(onClick = { secretSetupTarget = null }) { Text("Cancel", color = PaperSnapColors.InkPrimary) }
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = PaperSnapColors.BrandGreen),
                    onClick = {
                        when {
                            !SecurityLock.isValidSecret(secret1, chosenType) -> {
                                err = if (chosenType == LockSecretType.PIN) {
                                    "Enter 4 to 6 numeric digits."
                                } else {
                                    "Enter 4 to 64 characters."
                                }
                            }
                            secret1 != secret2 -> err = "${chosenType.label}s do not match."
                            else -> {
                                val hashed = SecurityLock.hashSecret(secret1)
                                val updated = if (isVault) {
                                    settings.copy(
                                        vaultSeparateLockEnabled = true,
                                        vaultSecretHash = hashed,
                                        vaultSecretType = chosenType,
                                        vaultPinLength = if (chosenType == LockSecretType.PIN) secret1.length else settings.vaultPinLength
                                    )
                                } else {
                                    settings.copy(
                                        appLockEnabled = true,
                                        appPinHash = hashed,
                                        appLockSecretType = chosenType,
                                        appPinLength = if (chosenType == LockSecretType.PIN) secret1.length else settings.appPinLength
                                    )
                                }
                                onSettingsChange(updated)
                                secretSetupTarget = null
                            }
                        }
                    }
                ) { Text("Save ${chosenType.label}", color = Color.White, fontWeight = FontWeight.Bold) }
            }
        )
    }

    if (showAutoBackupPwDialog) {
        var pw1 by remember { mutableStateOf("") }
        var pw2 by remember { mutableStateOf("") }
        var err by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showAutoBackupPwDialog = false },
            containerColor = PaperSnapColors.CardWhite,
            title = { Text("Auto-Backup Password", fontWeight = FontWeight.Bold, color = PaperSnapColors.InkPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Stored securely on this device using Android Keystore (AES-256-GCM) to encrypt scheduled backups automatically. Remember this password to restore on another phone.",
                        fontSize = 12.sp,
                        color = PaperSnapColors.InkMuted
                    )
                    OutlinedTextField(
                        value = pw1,
                        onValueChange = { pw1 = it },
                        singleLine = true,
                        label = { Text("Password (min 4 chars)") },
                        visualTransformation = PasswordVisualTransformation(),
                        colors = textFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = pw2,
                        onValueChange = { pw2 = it },
                        singleLine = true,
                        label = { Text("Confirm password") },
                        visualTransformation = PasswordVisualTransformation(),
                        colors = textFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    err?.let { Text(it, fontSize = 11.5.sp, color = PaperSnapColors.DangerRed) }
                }
            },
            dismissButton = {
                TextButton(onClick = { showAutoBackupPwDialog = false }) { Text("Cancel", color = PaperSnapColors.InkPrimary) }
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = PaperSnapColors.BrandGreen),
                    onClick = {
                        when {
                            pw1.trim().length < 4 -> err = "Enter at least 4 characters."
                            pw1 != pw2 -> err = "Passwords do not match."
                            else -> {
                                onSaveAutoBackupPassword(pw1.trim())
                                showAutoBackupPwDialog = false
                            }
                        }
                    }
                ) { Text("Save & Enable", color = Color.White, fontWeight = FontWeight.Bold) }
            }
        )
    }
}

@Composable
private fun ChoicePill(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    horizontalPad: Int = 6,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .height(36.dp)
            .clip(RoundedCornerShape(9.dp))
            .clickable(onClick = onClick),
        color = if (selected) PaperSnapColors.MintSoft else PaperSnapColors.CardAlt,
        shape = RoundedCornerShape(9.dp),
        border = BorderStroke(1.dp, if (selected) PaperSnapColors.BrandGreen else PaperSnapColors.LineHairline)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = horizontalPad.dp)) {
            Text(
                text = label,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                color = if (selected) PaperSnapColors.MintInk else PaperSnapColors.InkPrimary,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = PaperSnapColors.InkPrimary)
            Text(subtitle, fontSize = 11.sp, lineHeight = 15.sp, color = PaperSnapColors.InkMuted)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = PaperSnapColors.BrandGreen,
                uncheckedThumbColor = Color.White,
                uncheckedTrackColor = PaperSnapColors.LineHairline
            )
        )
    }
}

private fun formatStorageMb(bytes: Long): String = when {
    bytes >= 1024L * 1024L * 1024L -> String.format(Locale.US, "%.1f GB", bytes / (1024.0 * 1024.0 * 1024.0))
    bytes >= 1024L * 1024L -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
    bytes >= 1024L -> "${bytes / 1024L} KB"
    else -> "$bytes B"
}
