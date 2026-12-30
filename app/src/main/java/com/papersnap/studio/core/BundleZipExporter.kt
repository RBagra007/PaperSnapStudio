package com.papersnap.studio.core

import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Pure-Kotlin ZIP bundle builder packing a document's PDF, extracted OCR text,
 * optional CSV data, and enhanced JPEG pages into one shareable `.zip` archive.
 */
object BundleZipExporter {

    data class MemoryEntry(val entryName: String, val bytes: ByteArray)
    data class FileEntry(val entryName: String, val file: File)

    fun buildZip(
        fileEntries: List<FileEntry> = emptyList(),
        memoryEntries: List<MemoryEntry> = emptyList()
    ): ByteArray {
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            val seenNames = mutableSetOf<String>()
            fun uniqueName(raw: String): String {
                val base = raw.trim().trimStart('/')
                if (seenNames.add(base)) return base
                var n = 2
                while (true) {
                    val dot = base.lastIndexOf('.')
                    val candidate = if (dot > 0) "${base.substring(0, dot)}_$n${base.substring(dot)}" else "${base}_$n"
                    if (seenNames.add(candidate)) return candidate
                    n++
                }
            }

            fileEntries.forEach { fe ->
                if (!fe.file.exists()) return@forEach
                zos.putNextEntry(ZipEntry(uniqueName(fe.entryName)))
                FileInputStream(fe.file).use { fis ->
                    fis.copyTo(zos)
                }
                zos.closeEntry()
            }
            memoryEntries.forEach { me ->
                zos.putNextEntry(ZipEntry(uniqueName(me.entryName)))
                zos.write(me.bytes)
                zos.closeEntry()
            }
        }
        return baos.toByteArray()
    }
}
