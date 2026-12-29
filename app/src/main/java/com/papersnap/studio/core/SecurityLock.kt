package com.papersnap.studio.core

import java.security.MessageDigest
import java.security.SecureRandom
import kotlin.math.ceil

/**
 * Pure-Kotlin salted SHA-256 PIN hashing and Trash auto-empty retention helpers.
 * Never persists raw PIN digits to disk.
 */
object SecurityLock {

    private const val DAY_MS = 86_400_000L

    fun isValidPin(pin: String): Boolean = pin.length == 4 && pin.all { it.isDigit() }

    fun hashPin(pin: String, saltHex: String? = null): String {
        val saltBytes = if (saltHex != null) {
            hexToBytes(saltHex)
        } else {
            ByteArray(16).also { SecureRandom().nextBytes(it) }
        }
        val digest = sha256(saltBytes, pin.toByteArray(Charsets.UTF_8))
        return "${bytesToHex(saltBytes)}:${bytesToHex(digest)}"
    }

    fun verifyPin(pin: String, storedHash: String?): Boolean {
        if (storedHash.isNullOrBlank()) return false
        val parts = storedHash.split(":")
        if (parts.size != 2) return false
        val expected = runCatching { hexToBytes(parts[1]) }.getOrNull() ?: return false
        val salt = runCatching { hexToBytes(parts[0]) }.getOrNull() ?: return false
        val actual = sha256(salt, pin.toByteArray(Charsets.UTF_8))
        return constantTimeEquals(expected, actual)
    }

    /** Returns trashed documents eligible for permanent purge under [retentionDays]. */
    fun findExpiredTrashedDocs(
        documents: List<SavedDocument>,
        retentionDays: Int,
        nowMillis: Long = System.currentTimeMillis()
    ): List<SavedDocument> {
        if (retentionDays <= 0) return emptyList()
        val cutoff = nowMillis - retentionDays.toLong() * DAY_MS
        return documents.filter { doc ->
            val deleted = doc.deletedAtMillis
            deleted != null && deleted <= cutoff
        }
    }

    fun daysUntilTrashPurge(
        deletedAtMillis: Long,
        retentionDays: Int,
        nowMillis: Long = System.currentTimeMillis()
    ): Int? {
        if (retentionDays <= 0) return null
        val expiresAt = deletedAtMillis + retentionDays.toLong() * DAY_MS
        val remainingMs = (expiresAt - nowMillis).coerceAtLeast(0L)
        return ceil(remainingMs.toDouble() / DAY_MS.toDouble()).toInt()
    }

    private fun sha256(salt: ByteArray, input: ByteArray): ByteArray {
        val md = MessageDigest.getInstance("SHA-256")
        md.update(salt)
        md.update(input)
        var hash = md.digest()
        // Light key stretching (256 rounds) keeps check instant on mobile while slowing brute force
        repeat(255) {
            md.reset()
            md.update(salt)
            md.update(hash)
            hash = md.digest()
        }
        return hash
    }

    private fun constantTimeEquals(a: ByteArray, b: ByteArray): Boolean {
        if (a.size != b.size) return false
        var diff = 0
        for (i in a.indices) {
            diff = diff or (a[i].toInt() xor b[i].toInt())
        }
        return diff == 0
    }

    internal fun bytesToHex(bytes: ByteArray): String = buildString(bytes.size * 2) {
        for (b in bytes) {
            val v = b.toInt() and 0xFF
            append("0123456789abcdef"[v ushr 4])
            append("0123456789abcdef"[v and 0x0F])
        }
    }

    internal fun hexToBytes(hex: String): ByteArray {
        require(hex.length % 2 == 0) { "Invalid hex length" }
        return ByteArray(hex.length / 2) { i ->
            hex.substring(i * 2, i * 2 + 2).toInt(16).toByte()
        }
    }
}
