package com.papersnap.studio.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Stores the user's auto-backup encryption password locally, wrapped by a non-exportable
 * AES-256-GCM key in AndroidKeyStore inside `noBackupFilesDir` (excluded from cloud backups
 * and from `.papersnap.backup` archives).
 */
object AutoBackupKeystore {

    private const val KEY_ALIAS = "papersnap_auto_backup_key"
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val FILE_NAME = "autobackup_pw.bin"
    private const val IV_LEN = 12

    private fun tokenFile(context: Context): File = File(context.noBackupFilesDir, FILE_NAME)

    fun hasPassword(context: Context): Boolean = tokenFile(context).let { it.exists() && it.length() > IV_LEN + 16 }

    fun savePassword(context: Context, password: String) {
        require(password.length >= 4) { "Backup password must be at least 4 characters" }
        val key = getOrCreateKey()
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val iv = cipher.iv
        val ct = cipher.doFinal(password.toByteArray(Charsets.UTF_8))
        val out = ByteArray(iv.size + ct.size)
        System.arraycopy(iv, 0, out, 0, iv.size)
        System.arraycopy(ct, 0, out, iv.size, ct.size)
        tokenFile(context).writeBytes(out)
    }

    fun loadPassword(context: Context): String? = runCatching {
        val file = tokenFile(context)
        if (!file.exists()) return null
        val blob = file.readBytes()
        if (blob.size <= IV_LEN + 16) return null
        val iv = blob.copyOfRange(0, IV_LEN)
        val ct = blob.copyOfRange(IV_LEN, blob.size)
        val key = getExistingKey() ?: return null
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
        String(cipher.doFinal(ct), Charsets.UTF_8).takeIf { it.length >= 4 }
    }.getOrNull()

    fun clearPassword(context: Context) {
        runCatching { tokenFile(context).delete() }
    }

    private fun getExistingKey(): SecretKey? {
        val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        return (ks.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry)?.secretKey
    }

    private fun getOrCreateKey(): SecretKey {
        getExistingKey()?.let { return it }
        val keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        keyGen.init(spec)
        return keyGen.generateKey()
    }
}
