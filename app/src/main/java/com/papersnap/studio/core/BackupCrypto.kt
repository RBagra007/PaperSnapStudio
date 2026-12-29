package com.papersnap.studio.core

import java.nio.ByteBuffer
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Password-encrypted local backup envelope using PBKDF2WithHmacSHA256 + AES-256-GCM.
 * Format: `PSB1` (4B) | salt (16B) | iv (12B) | ciphertext + 128-bit GCM tag.
 */
object BackupCrypto {

    private val MAGIC = "PSB1".toByteArray(Charsets.US_ASCII)
    private const val SALT_LEN = 16
    private const val IV_LEN = 12
    private const val ITERATIONS = 30_000
    private const val KEY_BITS = 256

    fun encrypt(plainBytes: ByteArray, password: String): ByteArray {
        require(password.length >= 4) { "Backup password must be at least 4 characters" }
        val rng = SecureRandom()
        val salt = ByteArray(SALT_LEN).also { rng.nextBytes(it) }
        val iv = ByteArray(IV_LEN).also { rng.nextBytes(it) }
        val key = deriveKey(password, salt)

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(128, iv))
        val ct = cipher.doFinal(plainBytes)

        return ByteBuffer.allocate(MAGIC.size + SALT_LEN + IV_LEN + ct.size)
            .put(MAGIC)
            .put(salt)
            .put(iv)
            .put(ct)
            .array()
    }

    fun decrypt(envelope: ByteArray, password: String): ByteArray {
        require(envelope.size > MAGIC.size + SALT_LEN + IV_LEN + 16) { "Invalid backup file" }
        for (i in MAGIC.indices) {
            require(envelope[i] == MAGIC[i]) { "Not a PaperSnap encrypted backup" }
        }
        val salt = envelope.copyOfRange(MAGIC.size, MAGIC.size + SALT_LEN)
        val iv = envelope.copyOfRange(MAGIC.size + SALT_LEN, MAGIC.size + SALT_LEN + IV_LEN)
        val ct = envelope.copyOfRange(MAGIC.size + SALT_LEN + IV_LEN, envelope.size)
        val key = deriveKey(password, salt)

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
        return cipher.doFinal(ct)
    }

    private fun deriveKey(password: String, salt: ByteArray): SecretKeySpec {
        val spec = PBEKeySpec(password.toCharArray(), salt, ITERATIONS, KEY_BITS)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val keyBytes = factory.generateSecret(spec).encoded
        spec.clearPassword()
        return SecretKeySpec(keyBytes, "AES")
    }
}
