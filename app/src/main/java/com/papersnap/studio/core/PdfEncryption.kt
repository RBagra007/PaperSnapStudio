package com.papersnap.studio.core

import java.security.MessageDigest
import java.security.SecureRandom

/**
 * Standard ISO 32000-1 PDF-1.4 RC4 128-bit encryption (`/V 2 /R 3 /Length 128`).
 * Allows real PDF viewers (Adobe, Chrome, Android Drive PDF viewer) to require [userPassword].
 */
object PdfEncryption {

    private val PADDING = byteArrayOf(
        0x28, 0xBF.toByte(), 0x4E, 0x5E, 0x4E, 0x75, 0x8A.toByte(), 0x41,
        0x64, 0x00, 0x4E, 0x56, 0xFF.toByte(), 0xFA.toByte(), 0x01, 0x08,
        0x2E, 0x2E, 0x00, 0xB6.toByte(), 0xD0.toByte(), 0x68, 0x3E, 0x80.toByte(),
        0x2F, 0x0C, 0xA9.toByte(), 0xFE.toByte(), 0x64, 0x53, 0x69, 0x7A
    )

    // Allow printing & copying once user opens document with password (bits 1-2 must be 0)
    private const val PERMISSIONS = -4 // 0xFFFFFFFC

    data class EncryptContext(
        val fileKey: ByteArray,
        val fileIdHex: String,
        val encryptDict: String
    )

    fun createContext(userPassword: String, ownerPassword: String = userPassword, seedId: ByteArray? = null): EncryptContext {
        val fileId = seedId?.copyOf(16) ?: ByteArray(16).also { SecureRandom().nextBytes(it) }
        val oEntry = computeOwnerEntry(userPassword, ownerPassword)
        val fileKey = computeFileKey(userPassword, oEntry, PERMISSIONS, fileId)
        val uEntry = computeUserEntry(fileKey, fileId)
        val oHex = SecurityLock.bytesToHex(oEntry).uppercase()
        val uHex = SecurityLock.bytesToHex(uEntry).uppercase()
        val idHex = SecurityLock.bytesToHex(fileId).uppercase()
        val dict = "<< /Filter /Standard /V 2 /R 3 /Length 128 /P $PERMISSIONS /O <$oHex> /U <$uHex> >>"
        return EncryptContext(fileKey, idHex, dict)
    }

    /** Encrypts raw stream bytes for object [objectId] (generation 0) using Algorithm 1. */
    fun encryptObjectData(ctx: EncryptContext, objectId: Int, data: ByteArray): ByteArray {
        val objKey = computeObjectKey(ctx.fileKey, objectId, generation = 0)
        return rc4(objKey, data)
    }

    /** Creates a stateful RC4 encryptor for streaming object [objectId] in fixed-size chunks. */
    fun createStreamEncryptor(ctx: EncryptContext, objectId: Int): StreamEncryptor =
        StreamEncryptor(computeObjectKey(ctx.fileKey, objectId, generation = 0))

    class StreamEncryptor internal constructor(key: ByteArray) {
        private val s = IntArray(256) { it }
        private var i = 0
        private var j = 0

        init {
            var k = 0
            for (idx in 0 until 256) {
                k = (k + s[idx] + (key[idx % key.size].toInt() and 0xFF)) and 0xFF
                val tmp = s[idx]; s[idx] = s[k]; s[k] = tmp
            }
        }

        fun transform(input: ByteArray, length: Int, output: ByteArray) {
            for (pos in 0 until length) {
                i = (i + 1) and 0xFF
                j = (j + s[i]) and 0xFF
                val tmp = s[i]; s[i] = s[j]; s[j] = tmp
                val keyByte = s[(s[i] + s[j]) and 0xFF]
                output[pos] = ((input[pos].toInt() and 0xFF) xor keyByte).toByte()
            }
        }
    }

    /** Verifies whether [candidatePassword] unlocks [ctx] (used in unit tests). */
    fun verifyUserPassword(candidatePassword: String, oEntry: ByteArray, uEntry: ByteArray, fileId: ByteArray): Boolean {
        val key = computeFileKey(candidatePassword, oEntry, PERMISSIONS, fileId)
        val expectedU = computeUserEntry(key, fileId)
        // Rev 3 checks first 16 bytes of /U
        for (i in 0 until 16) {
            if (expectedU[i] != uEntry[i]) return false
        }
        return true
    }

    internal fun computeOwnerEntry(userPassword: String, ownerPassword: String): ByteArray {
        val effectiveOwner = ownerPassword.ifEmpty { userPassword }
        val md5 = MessageDigest.getInstance("MD5")
        var hash = md5.digest(padPassword(effectiveOwner))
        repeat(50) {
            md5.reset()
            hash = md5.digest(hash)
        }
        val key = hash.copyOf(16)
        var out = rc4(key, padPassword(userPassword))
        val derived = ByteArray(16)
        for (i in 1..19) {
            for (j in 0 until 16) {
                derived[j] = (key[j].toInt() xor i).toByte()
            }
            out = rc4(derived, out)
        }
        return out
    }

    internal fun computeFileKey(userPassword: String, oEntry: ByteArray, permissions: Int, fileId: ByteArray): ByteArray {
        val md5 = MessageDigest.getInstance("MD5")
        md5.update(padPassword(userPassword))
        md5.update(oEntry)
        md5.update(byteArrayOf(
            (permissions and 0xFF).toByte(),
            ((permissions ushr 8) and 0xFF).toByte(),
            ((permissions ushr 16) and 0xFF).toByte(),
            ((permissions ushr 24) and 0xFF).toByte()
        ))
        md5.update(fileId)
        var hash = md5.digest()
        repeat(50) {
            md5.reset()
            hash = md5.digest(hash.copyOf(16))
        }
        return hash.copyOf(16)
    }

    internal fun computeUserEntry(fileKey: ByteArray, fileId: ByteArray): ByteArray {
        val md5 = MessageDigest.getInstance("MD5")
        md5.update(PADDING)
        md5.update(fileId)
        var out = rc4(fileKey, md5.digest())
        val derived = ByteArray(16)
        for (i in 1..19) {
            for (j in 0 until 16) {
                derived[j] = (fileKey[j].toInt() xor i).toByte()
            }
            out = rc4(derived, out)
        }
        val full = ByteArray(32)
        System.arraycopy(out, 0, full, 0, 16)
        // Remaining 16 bytes are arbitrary padding per ISO 32000-1 Algorithm 5
        System.arraycopy(PADDING, 0, full, 16, 16)
        return full
    }

    private fun computeObjectKey(fileKey: ByteArray, objectId: Int, generation: Int): ByteArray {
        val md5 = MessageDigest.getInstance("MD5")
        md5.update(fileKey)
        md5.update(byteArrayOf(
            (objectId and 0xFF).toByte(),
            ((objectId ushr 8) and 0xFF).toByte(),
            ((objectId ushr 16) and 0xFF).toByte(),
            (generation and 0xFF).toByte(),
            ((generation ushr 8) and 0xFF).toByte()
        ))
        return md5.digest().copyOf((fileKey.size + 5).coerceAtMost(16))
    }

    private fun padPassword(password: String): ByteArray {
        val raw = password.toByteArray(Charsets.ISO_8859_1)
        val out = ByteArray(32)
        val copyLen = raw.size.coerceAtMost(32)
        System.arraycopy(raw, 0, out, 0, copyLen)
        if (copyLen < 32) {
            System.arraycopy(PADDING, 0, out, copyLen, 32 - copyLen)
        }
        return out
    }

    internal fun rc4(key: ByteArray, input: ByteArray): ByteArray {
        val s = IntArray(256) { it }
        var j = 0
        for (i in 0 until 256) {
            j = (j + s[i] + (key[i % key.size].toInt() and 0xFF)) and 0xFF
            val tmp = s[i]; s[i] = s[j]; s[j] = tmp
        }
        val out = ByteArray(input.size)
        var i = 0
        j = 0
        for (k in input.indices) {
            i = (i + 1) and 0xFF
            j = (j + s[i]) and 0xFF
            val tmp = s[i]; s[i] = s[j]; s[j] = tmp
            val keyByte = s[(s[i] + s[j]) and 0xFF]
            out[k] = ((input[k].toInt() and 0xFF) xor keyByte).toByte()
        }
        return out
    }
}
