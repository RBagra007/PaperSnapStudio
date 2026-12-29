package com.papersnap.studio.core

import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.EOFException
import java.io.InputStream
import java.io.OutputStream
import java.nio.ByteBuffer
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Password-encrypted local backup envelope using PBKDF2WithHmacSHA256 + AES-256-GCM.
 *
 * - Legacy `PSB1` (in-memory single AEAD block): `PSB1` (4B) | salt (16B) | iv (12B) | ct+tag.
 * - Streaming `PSB2` (low-RAM chunked AEAD): `PSB2` (4B) | salt (16B) | baseNonce (8B) |
 *   chunkSize (4B BE) | repeated [ isFinal (1B) | ctLen (4B BE) | AES-GCM(chunk, AAD) ].
 */
object BackupCrypto {

    private val MAGIC_V1 = "PSB1".toByteArray(Charsets.US_ASCII)
    private val MAGIC_V2 = "PSB2".toByteArray(Charsets.US_ASCII)
    private const val SALT_LEN = 16
    private const val IV_LEN = 12
    private const val BASE_NONCE_LEN = 8
    private const val DEFAULT_CHUNK_SIZE = 64 * 1024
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

        return ByteBuffer.allocate(MAGIC_V1.size + SALT_LEN + IV_LEN + ct.size)
            .put(MAGIC_V1)
            .put(salt)
            .put(iv)
            .put(ct)
            .array()
    }

    fun decrypt(envelope: ByteArray, password: String): ByteArray {
        require(envelope.size > MAGIC_V1.size + SALT_LEN + IV_LEN + 16) { "Invalid backup file" }
        for (i in MAGIC_V1.indices) {
            require(envelope[i] == MAGIC_V1[i]) { "Not a PaperSnap encrypted backup" }
        }
        val salt = envelope.copyOfRange(MAGIC_V1.size, MAGIC_V1.size + SALT_LEN)
        val iv = envelope.copyOfRange(MAGIC_V1.size + SALT_LEN, MAGIC_V1.size + SALT_LEN + IV_LEN)
        val ct = envelope.copyOfRange(MAGIC_V1.size + SALT_LEN + IV_LEN, envelope.size)
        val key = deriveKey(password, salt)

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
        return cipher.doFinal(ct)
    }

    /** Streams plaintext from [inputStream] into an authenticated chunked `PSB2` archive in [outputStream]. */
    fun encryptStream(
        inputStream: InputStream,
        password: String,
        outputStream: OutputStream,
        chunkSize: Int = DEFAULT_CHUNK_SIZE
    ) {
        require(password.length >= 4) { "Backup password must be at least 4 characters" }
        val safeChunk = chunkSize.coerceIn(4096, 256 * 1024)
        val rng = SecureRandom()
        val salt = ByteArray(SALT_LEN).also { rng.nextBytes(it) }
        val baseNonce = ByteArray(BASE_NONCE_LEN).also { rng.nextBytes(it) }
        val key = deriveKey(password, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")

        val dos = DataOutputStream(outputStream)
        dos.write(MAGIC_V2)
        dos.write(salt)
        dos.write(baseNonce)
        dos.writeInt(safeChunk)

        val buf = ByteArray(safeChunk)
        var chunkIndex = 0
        var pendingCount = readUpTo(inputStream, buf)
        if (pendingCount < 0) pendingCount = 0

        while (true) {
            val nextBuf = if (pendingCount == safeChunk) ByteArray(safeChunk) else null
            val nextCount = if (nextBuf != null) readUpTo(inputStream, nextBuf) else -1
            val isFinal = nextCount <= 0

            val iv = chunkNonce(baseNonce, chunkIndex)
            val aad = chunkAad(chunkIndex, isFinal)
            cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(128, iv))
            cipher.updateAAD(aad)
            val ct = cipher.doFinal(buf, 0, pendingCount)

            dos.writeByte(if (isFinal) 1 else 0)
            dos.writeInt(ct.size)
            dos.write(ct)

            if (isFinal) break
            System.arraycopy(nextBuf!!, 0, buf, 0, nextCount)
            pendingCount = nextCount
            chunkIndex++
        }
        dos.flush()
    }

    /** Auto-detects `PSB2` (streaming) or legacy `PSB1` and decrypts into [outputStream]. */
    fun decryptStream(
        inputStream: InputStream,
        password: String,
        outputStream: OutputStream
    ) {
        val dis = DataInputStream(inputStream)
        val magic = ByteArray(4)
        try {
            dis.readFully(magic)
        } catch (_: EOFException) {
            throw IllegalArgumentException("Invalid backup file")
        }

        if (magic.contentEquals(MAGIC_V1)) {
            val rest = ByteArrayOutputStream()
            rest.write(magic)
            dis.copyTo(rest)
            outputStream.write(decrypt(rest.toByteArray(), password))
            outputStream.flush()
            return
        }

        require(magic.contentEquals(MAGIC_V2)) { "Not a PaperSnap encrypted backup" }
        val salt = ByteArray(SALT_LEN)
        val baseNonce = ByteArray(BASE_NONCE_LEN)
        val chunkSize = try {
            dis.readFully(salt)
            dis.readFully(baseNonce)
            dis.readInt()
        } catch (_: EOFException) {
            throw IllegalArgumentException("Backup archive is truncated")
        }
        require(chunkSize in 1024..(1024 * 1024)) { "Corrupt backup chunk size" }

        val key = deriveKey(password, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        var chunkIndex = 0
        var sawFinal = false

        while (!sawFinal) {
            val flagByte: Int
            val ctLen: Int
            val ct: ByteArray
            try {
                flagByte = dis.readUnsignedByte()
                require(flagByte == 0 || flagByte == 1) { "Corrupt backup chunk header" }
                ctLen = dis.readInt()
                require(ctLen in 16..(chunkSize + 64)) { "Corrupt backup chunk length" }
                ct = ByteArray(ctLen)
                dis.readFully(ct)
            } catch (_: EOFException) {
                throw IllegalArgumentException("Backup archive is truncated")
            }
            val isFinal = flagByte == 1

            val iv = chunkNonce(baseNonce, chunkIndex)
            val aad = chunkAad(chunkIndex, isFinal)
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
            cipher.updateAAD(aad)
            val plain = cipher.doFinal(ct)
            outputStream.write(plain)

            sawFinal = isFinal
            chunkIndex++
        }
        outputStream.flush()
    }

    private fun readUpTo(input: InputStream, dest: ByteArray): Int {
        var total = 0
        while (total < dest.size) {
            val n = input.read(dest, total, dest.size - total)
            if (n < 0) break
            total += n
        }
        return if (total == 0) -1 else total
    }

    private fun chunkNonce(baseNonce: ByteArray, chunkIndex: Int): ByteArray =
        ByteBuffer.allocate(IV_LEN)
            .put(baseNonce)
            .putInt(chunkIndex)
            .array()

    private fun chunkAad(chunkIndex: Int, isFinal: Boolean): ByteArray =
        ByteBuffer.allocate(MAGIC_V2.size + 4 + 1)
            .put(MAGIC_V2)
            .putInt(chunkIndex)
            .put(if (isFinal) 1.toByte() else 0.toByte())
            .array()

    private fun deriveKey(password: String, salt: ByteArray): SecretKeySpec {
        val spec = PBEKeySpec(password.toCharArray(), salt, ITERATIONS, KEY_BITS)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val keyBytes = factory.generateSecret(spec).encoded
        spec.clearPassword()
        return SecretKeySpec(keyBytes, "AES")
    }
}

