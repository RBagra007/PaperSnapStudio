package com.papersnap.studio.ui.components

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhonelinkLock
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.papersnap.studio.core.LocalAppStrings
import com.papersnap.studio.core.LockSecretType
import com.papersnap.studio.core.SecurityLock
import com.papersnap.studio.ui.theme.PaperSnapColors

/**
 * Full-screen or modal unlock gate supporting:
 * 1) Phone's own screen lock (PIN / Pattern / Password / Biometric via Android system credential)
 * 2) Custom PaperSnap PIN (4-6 digits) or alphanumeric Password + BiometricPrompt.
 */
@Composable
fun AppLockOverlay(
    title: String? = null,
    subtitle: String? = null,
    pinHash: String?,
    secretType: LockSecretType = LockSecretType.PIN,
    pinLength: Int = 4,
    useBiometric: Boolean,
    useDeviceCredential: Boolean = false,
    showCancel: Boolean = false,
    onUnlocked: () -> Unit,
    onCancel: () -> Unit = {}
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    var entered by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val hasCustomSecret = !pinHash.isNullOrBlank()
    val targetPinLen = pinLength.coerceIn(4, 6)
    val deviceLockAvailable = remember(context) { isDeviceScreenLockSet(context) }
    val biometricAvailable = remember(context, useBiometric) {
        useBiometric && isPlatformBiometricAvailable(context)
    }
    val canUseDeviceLock = useDeviceCredential && deviceLockAvailable

    val confirmCredentialLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            onUnlocked()
        } else {
            errorMsg = "Phone unlock cancelled"
        }
    }

    fun triggerAuth() {
        val lockTitle = title ?: strings.appLockTitle
        val lockSubtitle = subtitle ?: if (canUseDeviceLock) "Use your phone PIN, pattern, password, or fingerprint" else strings.unlockWithBiometric
        if (canUseDeviceLock) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                showDeviceOrBiometricPromptApi30(
                    context = context,
                    title = lockTitle,
                    subtitle = lockSubtitle,
                    onSuccess = onUnlocked,
                    onError = { msg -> errorMsg = msg }
                )
            } else {
                val km = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
                @Suppress("DEPRECATION")
                val intent = km?.createConfirmDeviceCredentialIntent(lockTitle, lockSubtitle)
                if (intent != null) {
                    runCatching { confirmCredentialLauncher.launch(intent) }
                        .onFailure { errorMsg = "Unable to open phone lock screen" }
                } else {
                    errorMsg = "No phone screen lock configured"
                }
            }
        } else if (biometricAvailable) {
            showBiometricOnlyPrompt(
                context = context,
                title = lockTitle,
                subtitle = lockSubtitle,
                onSuccess = onUnlocked,
                onError = { msg -> errorMsg = msg }
            )
        }
    }

    LaunchedEffect(canUseDeviceLock, biometricAvailable) {
        if (canUseDeviceLock || biometricAvailable) {
            triggerAuth()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PaperSnapColors.ForestDark)
            .systemBarsPadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF1A423B)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (canUseDeviceLock) Icons.Rounded.PhonelinkLock else Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = Color(0xFF27D99A),
                    modifier = Modifier.size(32.dp)
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = title ?: strings.appLockTitle,
                color = Color.White,
                fontSize = 22.sp,
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = when {
                    subtitle != null -> subtitle
                    canUseDeviceLock && !hasCustomSecret -> "Unlock with your phone screen lock"
                    useDeviceCredential && !deviceLockAvailable && !hasCustomSecret -> "No phone lock found in Android Settings"
                    hasCustomSecret && secretType == LockSecretType.PASSWORD -> "Enter password to unlock"
                    else -> strings.enterPin
                },
                color = Color(0xFFA8C8BC),
                fontSize = 13.sp,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = errorMsg.orEmpty(),
                color = Color(0xFFF97066),
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.height(18.dp),
                textAlign = TextAlign.Center
            )

            if (hasCustomSecret && secretType == LockSecretType.PASSWORD) {
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = entered,
                    onValueChange = { entered = it.take(64); errorMsg = null },
                    singleLine = true,
                    label = { Text("Password", color = Color(0xFFA8C8BC)) },
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showPassword = !showPassword }) {
                            Icon(
                                imageVector = if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = if (showPassword) "Hide password" else "Show password",
                                tint = Color(0xFFA8C8BC)
                            )
                        }
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color(0xFF27D99A),
                        unfocusedBorderColor = Color(0xFF285950),
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        cursorColor = Color(0xFF27D99A)
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(14.dp))
                Button(
                    onClick = {
                        if (SecurityLock.verifySecret(entered, pinHash)) {
                            onUnlocked()
                        } else {
                            errorMsg = "Wrong password — try again"
                            entered = ""
                        }
                    },
                    enabled = entered.isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1F9A7B)),
                    shape = RoundedCornerShape(11.dp),
                    modifier = Modifier.fillMaxWidth().height(46.dp)
                ) {
                    Text("Unlock", fontWeight = FontWeight.Bold, color = Color.White)
                }
            } else if (hasCustomSecret) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    repeat(targetPinLen) { idx ->
                        val filled = idx < entered.length
                        Box(
                            modifier = Modifier
                                .size(16.dp)
                                .clip(CircleShape)
                                .background(if (filled) Color(0xFF27D99A) else Color(0x33FFFFFF))
                        )
                    }
                }
                Spacer(modifier = Modifier.height(22.dp))

                val rows = listOf(
                    listOf("1", "2", "3"),
                    listOf("4", "5", "6"),
                    listOf("7", "8", "9"),
                    listOf("AUTH", "0", "DEL")
                )
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    rows.forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                            row.forEach { key ->
                                when (key) {
                                    "AUTH" -> {
                                        val authEnabled = canUseDeviceLock || biometricAvailable
                                        Box(
                                            modifier = Modifier
                                                .size(66.dp)
                                                .clip(CircleShape)
                                                .background(if (authEnabled) Color(0xFF173D36) else Color.Transparent)
                                                .clickable(enabled = authEnabled) { triggerAuth() },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (authEnabled) {
                                                Icon(
                                                    imageVector = if (canUseDeviceLock) Icons.Rounded.PhonelinkLock else Icons.Rounded.Fingerprint,
                                                    contentDescription = "Unlock",
                                                    tint = Color(0xFF27D99A),
                                                    modifier = Modifier.size(28.dp)
                                                )
                                            }
                                        }
                                    }
                                    "DEL" -> {
                                        Box(
                                            modifier = Modifier
                                                .size(66.dp)
                                                .clip(CircleShape)
                                                .clickable {
                                                    if (entered.isNotEmpty()) {
                                                        entered = entered.dropLast(1)
                                                        errorMsg = null
                                                    }
                                                },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                Icons.AutoMirrored.Rounded.Backspace,
                                                contentDescription = "Delete",
                                                tint = Color(0xFFA8C8BC),
                                                modifier = Modifier.size(24.dp)
                                            )
                                        }
                                    }
                                    else -> {
                                        Surface(
                                            modifier = Modifier
                                                .size(66.dp)
                                                .clip(CircleShape)
                                                .clickable {
                                                    if (entered.length < targetPinLen) {
                                                        val next = entered + key
                                                        entered = next
                                                        errorMsg = null
                                                        if (next.length == targetPinLen) {
                                                            if (SecurityLock.verifySecret(next, pinHash)) {
                                                                onUnlocked()
                                                            } else {
                                                                errorMsg = strings.wrongPin
                                                                entered = ""
                                                            }
                                                        }
                                                    }
                                                },
                                            shape = CircleShape,
                                            color = Color(0xFF173D36),
                                            border = BorderStroke(1.dp, Color(0xFF285950))
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(key, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (canUseDeviceLock || biometricAvailable) {
                Spacer(modifier = Modifier.height(20.dp))
                Button(
                    onClick = ::triggerAuth,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF146B57)),
                    shape = RoundedCornerShape(11.dp),
                    modifier = Modifier.height(46.dp)
                ) {
                    Icon(
                        imageVector = if (canUseDeviceLock) Icons.Rounded.PhonelinkLock else Icons.Rounded.Fingerprint,
                        contentDescription = null,
                        modifier = Modifier.size(19.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (canUseDeviceLock) "Unlock with Phone Lock" else strings.unlockWithBiometric,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            } else if (!hasCustomSecret) {
                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = onUnlocked,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF146B57)),
                    shape = RoundedCornerShape(11.dp)
                ) {
                    Text("Continue", fontWeight = FontWeight.Bold, color = Color.White)
                }
            }

            if (showCancel) {
                Spacer(modifier = Modifier.height(12.dp))
                TextButton(onClick = onCancel) {
                    Text("Cancel", color = Color(0xFFA8C8BC), fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

fun isDeviceScreenLockSet(context: Context): Boolean = runCatching {
    val km = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager ?: return false
    km.isDeviceSecure
}.getOrDefault(false)

private fun isPlatformBiometricAvailable(context: Context): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false
    return runCatching {
        val mgr = context.getSystemService(BiometricManager::class.java) ?: return false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            mgr.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK) == BiometricManager.BIOMETRIC_SUCCESS
        } else {
            @Suppress("DEPRECATION")
            mgr.canAuthenticate() == BiometricManager.BIOMETRIC_SUCCESS
        }
    }.getOrDefault(false)
}

private fun showDeviceOrBiometricPromptApi30(
    context: Context,
    title: String,
    subtitle: String,
    onSuccess: () -> Unit,
    onError: (String) -> Unit
) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
    runCatching {
        val executor = ContextCompat.getMainExecutor(context)
        // Note: Do NOT call setNegativeButton when DEVICE_CREDENTIAL is enabled on BiometricPrompt.
        val prompt = BiometricPrompt.Builder(context)
            .setTitle(title)
            .setSubtitle(subtitle)
            .setAllowedAuthenticators(
                BiometricManager.Authenticators.BIOMETRIC_WEAK or
                    BiometricManager.Authenticators.DEVICE_CREDENTIAL
            )
            .build()
        prompt.authenticate(
            CancellationSignal(),
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) {
                    onSuccess()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) {
                    if (errorCode != BiometricPrompt.BIOMETRIC_ERROR_USER_CANCELED &&
                        errorCode != BiometricPrompt.BIOMETRIC_ERROR_CANCELED
                    ) {
                        onError(errString?.toString() ?: "Unlock cancelled")
                    }
                }
            }
        )
    }.onFailure {
        onError("Unable to open phone lock")
    }
}

private fun showBiometricOnlyPrompt(
    context: Context,
    title: String,
    subtitle: String,
    onSuccess: () -> Unit,
    onError: (String) -> Unit
) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return
    runCatching {
        val executor = ContextCompat.getMainExecutor(context)
        val prompt = BiometricPrompt.Builder(context)
            .setTitle(title)
            .setSubtitle(subtitle)
            .setNegativeButton("Use PIN", executor) { _, _ -> }
            .build()
        prompt.authenticate(
            CancellationSignal(),
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) {
                    onSuccess()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) {
                    if (errorCode != BiometricPrompt.BIOMETRIC_ERROR_USER_CANCELED &&
                        errorCode != BiometricPrompt.BIOMETRIC_ERROR_CANCELED
                    ) {
                        onError(errString?.toString() ?: "Biometric check cancelled")
                    }
                }
            }
        )
    }.onFailure {
        onError("Biometric unavailable — use PIN")
    }
}
