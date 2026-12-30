package com.papersnap.studio.core

import java.io.ByteArrayOutputStream
import java.io.FileInputStream
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.min

/**
 * Pure Kotlin local PDF-1.4 writer embedding JPEG image streams directly (DCTDecode).
 * Supports 1/2/4 pages per sheet (N-up), margins, headers/footers, page numbers, date stamps,
 * diagonal watermarks, searchable text layers, and real ISO 32000-1 RC4 128-bit password encryption.
 */
object PdfGenerator {

    private val BINARY_COMMENT = byteArrayOf(
        '%'.code.toByte(),
        0xE2.toByte(),
        0xE3.toByte(),
        0xCF.toByte(),
        0xD3.toByte(),
        '\n'.code.toByte()
    )

    private sealed class PdfObjectBody {
        data class Plain(val bytes: ByteArray) : PdfObjectBody()
        data class Stream(val dictHeader: String, val rawStream: ByteArray, val trailingNewline: Boolean = false) : PdfObjectBody()
    }

    fun generate(
        items: List<PdfPageImage>,
        settings: PdfExportSettings,
        userPassword: String? = null
    ): ByteArray {
        require(items.isNotEmpty()) { "At least one page is required to export a PDF" }

        val objects = mutableListOf<PdfObjectBody?>()
        fun put(id: Int, body: PdfObjectBody) {
            while (objects.size < id) objects.add(null)
            objects[id - 1] = body
        }
        fun putAscii(id: Int, content: String) = put(id, PdfObjectBody.Plain(content.toByteArray(Charsets.ISO_8859_1)))

        var nextId = 4
        val sheetIds = mutableListOf<Int>()

        val perSheet = settings.pagesPerSheet.count
        val batches = items.chunked(perSheet)
        val totalSheets = batches.size
        val dateStamp = if (settings.addDateStamp) {
            SimpleDateFormat("dd MMM yyyy", Locale.US).format(Date())
        } else {
            ""
        }

        val baseW = if (settings.paperSize == PaperSize.LETTER) 612.0 else 595.28
        val baseH = if (settings.paperSize == PaperSize.LETTER) 792.0 else 841.89

        var globalImageIdx = 1

        batches.forEachIndexed { sheetIndex, batch ->
            val first = batch.first()
            require(first.width > 0 && first.height > 0) { "Page has invalid dimensions" }

            var pageW = baseW
            var pageH = baseH
            if (perSheet == 1 && settings.paperSize == PaperSize.FIT_IMAGE) {
                pageW = (first.width * 0.75).coerceAtLeast(16.0)
                pageH = (first.height * 0.75).coerceAtLeast(16.0)
            } else {
                val effectiveOrient = when (settings.orientation) {
                    PageOrientation.AUTO -> when {
                        perSheet == 2 -> PageOrientation.LANDSCAPE
                        first.width > first.height -> PageOrientation.LANDSCAPE
                        else -> PageOrientation.PORTRAIT
                    }
                    else -> settings.orientation
                }
                if ((effectiveOrient == PageOrientation.LANDSCAPE && pageW < pageH) ||
                    (effectiveOrient == PageOrientation.PORTRAIT && pageW > pageH)
                ) {
                    val tmp = pageW
                    pageW = pageH
                    pageH = tmp
                }
            }

            val margin = min(settings.margin.points, min(pageW, pageH) * 0.25)
            val cols: Int
            val rows: Int
            when (perSheet) {
                2 -> {
                    if (pageW >= pageH) {
                        cols = 2; rows = 1
                    } else {
                        cols = 1; rows = 2
                    }
                }
                4 -> {
                    cols = 2; rows = 2
                }
                else -> {
                    cols = 1; rows = 1
                }
            }

            val gutter = if (perSheet > 1) 12.0 else 0.0
            val cellW = ((pageW - 2.0 * margin - gutter * (cols - 1)) / cols).coerceAtLeast(1.0)
            val cellH = ((pageH - 2.0 * margin - gutter * (rows - 1)) / rows).coerceAtLeast(1.0)

            val xObjectRefs = mutableListOf<String>()
            val contentBuilder = StringBuilder()
            val sheetTexts = mutableListOf<String>()

            batch.forEachIndexed { cellIdx, item ->
                val imageId = nextId++
                val imName = "Im$globalImageIdx"
                globalImageIdx++

                val header = "<< /Type /XObject /Subtype /Image /Width ${item.width} /Height ${item.height} " +
                    "/ColorSpace /DeviceRGB /BitsPerComponent 8 /Filter /DCTDecode " +
                    "/Length ${item.jpegBytes.size} >>"
                put(imageId, PdfObjectBody.Stream(header, item.jpegBytes, trailingNewline = true))
                xObjectRefs.add("/$imName $imageId 0 R")

                val col = cellIdx % cols
                val rowFromTop = cellIdx / cols
                val cellX = margin + col * (cellW + gutter)
                val cellY = pageH - margin - (rowFromTop + 1) * cellH - rowFromTop * gutter

                val scale = min(cellW / item.width, cellH / item.height)
                val drawW = item.width * scale
                val drawH = item.height * scale
                val drawX = cellX + (cellW - drawW) / 2.0
                val drawY = cellY + (cellH - drawH) / 2.0

                contentBuilder.append("q\n")
                contentBuilder.append("${fmt(drawW)} 0 0 ${fmt(drawH)} ${fmt(drawX)} ${fmt(drawY)} cm\n")
                contentBuilder.append("/$imName Do\n")
                contentBuilder.append("Q\n")
                appendVectorAnnotations(contentBuilder, drawX, drawY, drawW, drawH, item.vectorStamps, item.vectorStrokes)

                if (item.text.isNotBlank()) sheetTexts.add(item.text)
            }

            // Optional ASCII PDF header & footer
            val cleanHeader = settings.headerText.trim()
            if (cleanHeader.isNotEmpty() && cleanHeader.any { it.code in 0x21..0x7E }) {
                val safe = escapePdfLiteral(cleanHeader.take(90))
                contentBuilder.append("BT /F1 9 Tf 0.35 g 1 0 0 1 18 ${fmt((pageH - 14.0).coerceAtLeast(8.0))} Tm ($safe) Tj ET\n")
            }

            val footerParts = buildList {
                val f = settings.footerText.trim()
                if (f.isNotEmpty()) add(f.take(60))
                if (dateStamp.isNotEmpty()) add(dateStamp)
            }
            if (footerParts.isNotEmpty()) {
                val safe = escapePdfLiteral(footerParts.joinToString("  |  "))
                contentBuilder.append("BT /F1 9 Tf 0.38 g 1 0 0 1 18 14 Tm ($safe) Tj ET\n")
            }

            if (settings.addPageNumbers) {
                val label = "${sheetIndex + 1} / $totalSheets"
                val labelX = if (footerParts.isEmpty()) {
                    (pageW / 2.0 - label.length * 2.5).coerceAtLeast(8.0)
                } else {
                    (pageW - 18.0 - label.length * 5.2).coerceAtLeast(100.0)
                }
                contentBuilder.append("BT /F1 10 Tf 0.35 g 1 0 0 1 ${fmt(labelX)} 14 Tm ($label) Tj ET\n")
            }

            // Optional subtle diagonal watermark overlay when ASCII (non-ASCII/Hindi baked on bitmap)
            val wm = settings.watermarkText.trim()
            if (wm.isNotEmpty() && wm.all { it.code in 0x20..0x7E }) {
                val wmLabel = if (dateStamp.isNotEmpty()) "$wm · $dateStamp" else wm
                val safeWm = escapePdfLiteral(wmLabel.take(48))
                val fontSize = if (wmLabel.length > 22) 26 else 36
                val tx = (pageW * 0.20).coerceAtLeast(24.0)
                val ty = (pageH * 0.30).coerceAtLeast(48.0)
                // 35° rotation matrix in light gray
                contentBuilder.append("q 0.72 g BT /F1 $fontSize Tf 0.819 0.574 -0.574 0.819 ${fmt(tx)} ${fmt(ty)} Tm ($safeWm) Tj ET Q\n")
            }

            if (settings.addTextLayer && sheetTexts.isNotEmpty()) {
                val combined = sheetTexts.joinToString("\n\n")
                val wrappedLines = wrapPdfText(combined, maxCharsPerLine = 90, maxTotalChars = 4000)
                if (wrappedLines.isNotEmpty()) {
                    contentBuilder.append("BT /F1 8 Tf 3 Tr 10 TL 16 ${fmt((pageH - 24.0).coerceAtLeast(16.0))} Td\n")
                    wrappedLines.forEachIndexed { lineIdx, line ->
                        if (lineIdx > 0) contentBuilder.append("T* ")
                        contentBuilder.append("(${escapePdfLiteral(line)}) Tj\n")
                    }
                    contentBuilder.append("0 Tr ET\n")
                }
            }

            val contentId = nextId++
            val pageId = nextId++
            val contentBytes = contentBuilder.toString().toByteArray(Charsets.ISO_8859_1)
            put(contentId, PdfObjectBody.Stream("<< /Length ${contentBytes.size} >>", contentBytes, trailingNewline = false))

            val pageDict = "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 ${fmt(pageW)} ${fmt(pageH)}] " +
                "/Resources << /XObject << ${xObjectRefs.joinToString(" ")} >> /Font << /F1 3 0 R >> >> " +
                "/Contents $contentId 0 R >>"
            putAscii(pageId, pageDict)
            sheetIds.add(pageId)
        }

        val encryptCtx = userPassword?.takeIf { it.isNotEmpty() }?.let { PdfEncryption.createContext(it) }
        val bookmarkEntries = if (settings.addBookmarks) {
            val hasCustom = batches.any { batch -> batch.any { it.bookmarkTitle.isNotBlank() } }
            if (hasCustom || totalSheets >= 2) {
                batches.mapIndexed { idx, batch ->
                    val raw = batch.firstOrNull { it.bookmarkTitle.isNotBlank() }?.bookmarkTitle
                        ?.trim()
                        ?.ifBlank { null }
                        ?: "Page ${idx + 1}"
                    sheetIds[idx] to raw.take(80)
                }
            } else {
                emptyList()
            }
        } else {
            emptyList()
        }

        val outlinesRootId = if (bookmarkEntries.isNotEmpty()) {
            val rootId = nextId++
            val itemIds = bookmarkEntries.map { nextId++ }
            putAscii(
                rootId,
                "<< /Type /Outlines /First ${itemIds.first()} 0 R /Last ${itemIds.last()} 0 R /Count ${itemIds.size} >>"
            )
            bookmarkEntries.forEachIndexed { idx, (targetPageId, title) ->
                val itemId = itemIds[idx]
                val titleToken = formatPdfTitle(title, encryptCtx, itemId)
                val prevPart = if (idx > 0) " /Prev ${itemIds[idx - 1]} 0 R" else ""
                val nextPart = if (idx < itemIds.lastIndex) " /Next ${itemIds[idx + 1]} 0 R" else ""
                putAscii(
                    itemId,
                    "<< /Title $titleToken /Parent $rootId 0 R /Dest [$targetPageId 0 R /Fit]$prevPart$nextPart >>"
                )
            }
            rootId
        } else {
            null
        }

        val catalogOutlinesPart = if (outlinesRootId != null) " /Outlines $outlinesRootId 0 R /PageMode /UseOutlines" else ""
        putAscii(1, "<< /Type /Catalog /Pages 2 0 R$catalogOutlinesPart >>")
        putAscii(2, "<< /Type /Pages /Count ${sheetIds.size} /Kids [${sheetIds.joinToString(" ") { "$it 0 R" }}] >>")
        putAscii(3, "<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>")

        val encryptId = if (encryptCtx != null) {
            val id = nextId++
            putAscii(id, encryptCtx.encryptDict)
            id
        } else {
            null
        }

        val out = ByteArrayOutputStream()
        out.write("%PDF-1.4\n".toByteArray(Charsets.ISO_8859_1))
        out.write(BINARY_COMMENT)

        val offsets = LongArray(objects.size + 1)
        for (i in objects.indices) {
            val objId = i + 1
            offsets[objId] = out.size().toLong()
            out.write("$objId 0 obj\n".toByteArray(Charsets.ISO_8859_1))
            when (val body = objects[i]) {
                is PdfObjectBody.Plain -> out.write(body.bytes)
                is PdfObjectBody.Stream -> {
                    val streamBytes = if (encryptCtx != null) {
                        PdfEncryption.encryptObjectData(encryptCtx, objId, body.rawStream)
                    } else {
                        body.rawStream
                    }
                    out.write("${body.dictHeader}\nstream\n".toByteArray(Charsets.ISO_8859_1))
                    out.write(streamBytes)
                    if (body.trailingNewline) out.write("\n".toByteArray(Charsets.ISO_8859_1))
                    out.write("endstream".toByteArray(Charsets.ISO_8859_1))
                }
                null -> out.write("null".toByteArray(Charsets.ISO_8859_1))
            }
            out.write("\nendobj\n".toByteArray(Charsets.ISO_8859_1))
        }

        val xrefStart = out.size().toLong()
        val trailer = StringBuilder().apply {
            append("xref\n")
            append("0 ${objects.size + 1}\n")
            append("0000000000 65535 f \n")
            for (i in 1..objects.size) {
                append(String.format(Locale.US, "%010d 00000 n \n", offsets[i]))
            }
            append("trailer\n")
            append("<< /Size ${objects.size + 1} /Root 1 0 R")
            if (encryptCtx != null && encryptId != null) {
                append(" /Encrypt $encryptId 0 R /ID [<${encryptCtx.fileIdHex}> <${encryptCtx.fileIdHex}>]")
            }
            append(" >>\n")
            append("startxref\n")
            append("$xrefStart\n")
            append("%%EOF")
        }.toString()
        out.write(trailer.toByteArray(Charsets.ISO_8859_1))

        return out.toByteArray()
    }

    /**
     * Streams a PDF-1.4 document straight to [outputStream], reading at most one JPEG chunk
     * (32 KB) into memory at a time. Returns the total number of bytes written.
     */
    fun generateToStream(
        items: List<PdfFilePageImage>,
        settings: PdfExportSettings,
        outputStream: OutputStream,
        userPassword: String? = null
    ): Long {
        require(items.isNotEmpty()) { "At least one page is required to export a PDF" }

        val perSheet = settings.pagesPerSheet.count
        val batches = items.chunked(perSheet)
        val totalSheets = batches.size
        val dateStamp = if (settings.addDateStamp) {
            SimpleDateFormat("dd MMM yyyy", Locale.US).format(Date())
        } else {
            ""
        }
        val baseW = if (settings.paperSize == PaperSize.LETTER) 612.0 else 595.28
        val baseH = if (settings.paperSize == PaperSize.LETTER) 792.0 else 841.89

        val encryptCtx = userPassword?.takeIf { it.isNotEmpty() }?.let { PdfEncryption.createContext(it) }
        val encryptId = if (encryptCtx != null) 4 else null
        var nextPlannedId = if (encryptId != null) 5 else 4

        class SheetPlan(
            val batch: List<PdfFilePageImage>,
            val imageIds: List<Int>,
            val contentId: Int,
            val pageId: Int
        )
        val plans = batches.map { batch ->
            val imgIds = batch.map { nextPlannedId++ }
            val cId = nextPlannedId++
            val pId = nextPlannedId++
            SheetPlan(batch, imgIds, cId, pId)
        }
        val streamBookmarks = if (settings.addBookmarks) {
            val hasCustom = plans.any { p -> p.batch.any { it.bookmarkTitle.isNotBlank() } }
            if (hasCustom || totalSheets >= 2) {
                plans.mapIndexed { idx, plan ->
                    val raw = plan.batch.firstOrNull { it.bookmarkTitle.isNotBlank() }?.bookmarkTitle
                        ?.trim()
                        ?.ifBlank { null }
                        ?: "Page ${idx + 1}"
                    Triple(nextPlannedId++, plan.pageId, raw.take(80))
                }
            } else {
                emptyList()
            }
        } else {
            emptyList()
        }
        val outlinesRootId = if (streamBookmarks.isNotEmpty()) nextPlannedId++ else null
        val totalObjects = nextPlannedId - 1
        val offsets = LongArray(totalObjects + 1)

        var bytesWritten = 0L
        fun writeRaw(data: ByteArray, length: Int = data.size) {
            outputStream.write(data, 0, length)
            bytesWritten += length
        }
        fun writeAscii(text: String) = writeRaw(text.toByteArray(Charsets.ISO_8859_1))

        fun writePlainObject(id: Int, body: String) {
            offsets[id] = bytesWritten
            writeAscii("$id 0 obj\n$body\nendobj\n")
        }

        fun writeStreamBytes(id: Int, dictHeader: String, raw: ByteArray, trailingNewline: Boolean) {
            offsets[id] = bytesWritten
            val streamBytes = if (encryptCtx != null) {
                PdfEncryption.encryptObjectData(encryptCtx, id, raw)
            } else {
                raw
            }
            writeAscii("$id 0 obj\n$dictHeader\nstream\n")
            writeRaw(streamBytes)
            if (trailingNewline) writeAscii("\n")
            writeAscii("endstream\nendobj\n")
        }

        writeAscii("%PDF-1.4\n")
        writeRaw(BINARY_COMMENT)

        val catalogOutlines = if (outlinesRootId != null) " /Outlines $outlinesRootId 0 R /PageMode /UseOutlines" else ""
        writePlainObject(1, "<< /Type /Catalog /Pages 2 0 R$catalogOutlines >>")
        writePlainObject(
            2,
            "<< /Type /Pages /Count ${plans.size} /Kids [${plans.joinToString(" ") { "${it.pageId} 0 R" }}] >>"
        )
        writePlainObject(3, "<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>")
        if (encryptCtx != null && encryptId != null) {
            writePlainObject(encryptId, encryptCtx.encryptDict)
        }
        if (outlinesRootId != null && streamBookmarks.isNotEmpty()) {
            streamBookmarks.forEachIndexed { idx, (itemId, targetPageId, title) ->
                val titleToken = formatPdfTitle(title, encryptCtx, itemId)
                val prevPart = if (idx > 0) " /Prev ${streamBookmarks[idx - 1].first} 0 R" else ""
                val nextPart = if (idx < streamBookmarks.lastIndex) " /Next ${streamBookmarks[idx + 1].first} 0 R" else ""
                writePlainObject(
                    itemId,
                    "<< /Title $titleToken /Parent $outlinesRootId 0 R /Dest [$targetPageId 0 R /Fit]$prevPart$nextPart >>"
                )
            }
            writePlainObject(
                outlinesRootId,
                "<< /Type /Outlines /First ${streamBookmarks.first().first} 0 R /Last ${streamBookmarks.last().first} 0 R /Count ${streamBookmarks.size} >>"
            )
        }

        val inBuf = ByteArray(32 * 1024)
        val encBuf = ByteArray(32 * 1024)
        var globalImageIdx = 1

        plans.forEachIndexed { sheetIndex, plan ->
            val first = plan.batch.first()
            require(first.width > 0 && first.height > 0) { "Page has invalid dimensions" }

            var pageW = baseW
            var pageH = baseH
            if (perSheet == 1 && settings.paperSize == PaperSize.FIT_IMAGE) {
                pageW = (first.width * 0.75).coerceAtLeast(16.0)
                pageH = (first.height * 0.75).coerceAtLeast(16.0)
            } else {
                val effectiveOrient = when (settings.orientation) {
                    PageOrientation.AUTO -> when {
                        perSheet == 2 -> PageOrientation.LANDSCAPE
                        first.width > first.height -> PageOrientation.LANDSCAPE
                        else -> PageOrientation.PORTRAIT
                    }
                    else -> settings.orientation
                }
                if ((effectiveOrient == PageOrientation.LANDSCAPE && pageW < pageH) ||
                    (effectiveOrient == PageOrientation.PORTRAIT && pageW > pageH)
                ) {
                    val tmp = pageW
                    pageW = pageH
                    pageH = tmp
                }
            }

            val margin = min(settings.margin.points, min(pageW, pageH) * 0.25)
            val cols: Int
            val rows: Int
            when (perSheet) {
                2 -> {
                    if (pageW >= pageH) { cols = 2; rows = 1 } else { cols = 1; rows = 2 }
                }
                4 -> { cols = 2; rows = 2 }
                else -> { cols = 1; rows = 1 }
            }

            val gutter = if (perSheet > 1) 12.0 else 0.0
            val cellW = ((pageW - 2.0 * margin - gutter * (cols - 1)) / cols).coerceAtLeast(1.0)
            val cellH = ((pageH - 2.0 * margin - gutter * (rows - 1)) / rows).coerceAtLeast(1.0)

            val xObjectRefs = mutableListOf<String>()
            val contentBuilder = StringBuilder()
            val sheetTexts = mutableListOf<String>()

            plan.batch.forEachIndexed { cellIdx, item ->
                val imageId = plan.imageIds[cellIdx]
                val imName = "Im$globalImageIdx"
                globalImageIdx++
                val fileLen = item.jpegFile.length()
                val header = "<< /Type /XObject /Subtype /Image /Width ${item.width} /Height ${item.height} " +
                    "/ColorSpace /DeviceRGB /BitsPerComponent 8 /Filter /DCTDecode " +
                    "/Length $fileLen >>"

                offsets[imageId] = bytesWritten
                writeAscii("$imageId 0 obj\n$header\nstream\n")
                val streamEnc = encryptCtx?.let { PdfEncryption.createStreamEncryptor(it, imageId) }
                FileInputStream(item.jpegFile).use { fis ->
                    while (true) {
                        val read = fis.read(inBuf)
                        if (read <= 0) break
                        if (streamEnc != null) {
                            streamEnc.transform(inBuf, read, encBuf)
                            writeRaw(encBuf, read)
                        } else {
                            writeRaw(inBuf, read)
                        }
                    }
                }
                writeAscii("\nendstream\nendobj\n")

                xObjectRefs.add("/$imName $imageId 0 R")

                val col = cellIdx % cols
                val rowFromTop = cellIdx / cols
                val cellX = margin + col * (cellW + gutter)
                val cellY = pageH - margin - (rowFromTop + 1) * cellH - rowFromTop * gutter

                val scale = min(cellW / item.width, cellH / item.height)
                val drawW = item.width * scale
                val drawH = item.height * scale
                val drawX = cellX + (cellW - drawW) / 2.0
                val drawY = cellY + (cellH - drawH) / 2.0

                contentBuilder.append("q\n")
                contentBuilder.append("${fmt(drawW)} 0 0 ${fmt(drawH)} ${fmt(drawX)} ${fmt(drawY)} cm\n")
                contentBuilder.append("/$imName Do\n")
                contentBuilder.append("Q\n")
                appendVectorAnnotations(contentBuilder, drawX, drawY, drawW, drawH, item.vectorStamps, item.vectorStrokes)
                if (item.text.isNotBlank()) sheetTexts.add(item.text)
            }

            appendOverlays(
                contentBuilder = contentBuilder,
                settings = settings,
                sheetIndex = sheetIndex,
                totalSheets = totalSheets,
                pageW = pageW,
                pageH = pageH,
                dateStamp = dateStamp,
                sheetTexts = sheetTexts
            )

            val contentBytes = contentBuilder.toString().toByteArray(Charsets.ISO_8859_1)
            writeStreamBytes(
                plan.contentId,
                "<< /Length ${contentBytes.size} >>",
                contentBytes,
                trailingNewline = false
            )
            val pageDict = "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 ${fmt(pageW)} ${fmt(pageH)}] " +
                "/Resources << /XObject << ${xObjectRefs.joinToString(" ")} >> /Font << /F1 3 0 R >> >> " +
                "/Contents ${plan.contentId} 0 R >>"
            writePlainObject(plan.pageId, pageDict)
        }

        val xrefStart = bytesWritten
        val trailer = StringBuilder().apply {
            append("xref\n")
            append("0 ${totalObjects + 1}\n")
            append("0000000000 65535 f \n")
            for (i in 1..totalObjects) {
                append(String.format(Locale.US, "%010d 00000 n \n", offsets[i]))
            }
            append("trailer\n")
            append("<< /Size ${totalObjects + 1} /Root 1 0 R")
            if (encryptCtx != null && encryptId != null) {
                append(" /Encrypt $encryptId 0 R /ID [<${encryptCtx.fileIdHex}> <${encryptCtx.fileIdHex}>]")
            }
            append(" >>\n")
            append("startxref\n")
            append("$xrefStart\n")
            append("%%EOF")
        }.toString()
        writeAscii(trailer)
        outputStream.flush()
        return bytesWritten
    }

    private fun appendOverlays(
        contentBuilder: StringBuilder,
        settings: PdfExportSettings,
        sheetIndex: Int,
        totalSheets: Int,
        pageW: Double,
        pageH: Double,
        dateStamp: String,
        sheetTexts: List<String>
    ) {
        val cleanHeader = settings.headerText.trim()
        if (cleanHeader.isNotEmpty() && cleanHeader.any { it.code in 0x21..0x7E }) {
            val safe = escapePdfLiteral(cleanHeader.take(90))
            contentBuilder.append("BT /F1 9 Tf 0.35 g 1 0 0 1 18 ${fmt((pageH - 14.0).coerceAtLeast(8.0))} Tm ($safe) Tj ET\n")
        }

        val footerParts = buildList {
            val f = settings.footerText.trim()
            if (f.isNotEmpty()) add(f.take(60))
            if (dateStamp.isNotEmpty()) add(dateStamp)
        }
        if (footerParts.isNotEmpty()) {
            val safe = escapePdfLiteral(footerParts.joinToString("  |  "))
            contentBuilder.append("BT /F1 9 Tf 0.38 g 1 0 0 1 18 14 Tm ($safe) Tj ET\n")
        }

        if (settings.addPageNumbers) {
            val label = "${sheetIndex + 1} / $totalSheets"
            val labelX = if (footerParts.isEmpty()) {
                (pageW / 2.0 - label.length * 2.5).coerceAtLeast(8.0)
            } else {
                (pageW - 18.0 - label.length * 5.2).coerceAtLeast(100.0)
            }
            contentBuilder.append("BT /F1 10 Tf 0.35 g 1 0 0 1 ${fmt(labelX)} 14 Tm ($label) Tj ET\n")
        }

        val wm = settings.watermarkText.trim()
        if (wm.isNotEmpty() && wm.all { it.code in 0x20..0x7E }) {
            val wmLabel = if (dateStamp.isNotEmpty()) "$wm · $dateStamp" else wm
            val safeWm = escapePdfLiteral(wmLabel.take(48))
            val fontSize = if (wmLabel.length > 22) 26 else 36
            val tx = (pageW * 0.20).coerceAtLeast(24.0)
            val ty = (pageH * 0.30).coerceAtLeast(48.0)
            contentBuilder.append("q 0.72 g BT /F1 $fontSize Tf 0.819 0.574 -0.574 0.819 ${fmt(tx)} ${fmt(ty)} Tm ($safeWm) Tj ET Q\n")
        }

        if (settings.addTextLayer && sheetTexts.isNotEmpty()) {
            val combined = sheetTexts.joinToString("\n\n")
            val wrappedLines = wrapPdfText(combined, maxCharsPerLine = 90, maxTotalChars = 4000)
            if (wrappedLines.isNotEmpty()) {
                contentBuilder.append("BT /F1 8 Tf 3 Tr 10 TL 16 ${fmt((pageH - 24.0).coerceAtLeast(16.0))} Td\n")
                wrappedLines.forEachIndexed { lineIdx, line ->
                    if (lineIdx > 0) contentBuilder.append("T* ")
                    contentBuilder.append("(${escapePdfLiteral(line)}) Tj\n")
                }
                contentBuilder.append("0 Tr ET\n")
            }
        }
    }

    private fun formatPdfTitle(title: String, encryptCtx: PdfEncryption.EncryptContext?, objectId: Int): String {
        val asciiSafe = title.map { if (it.code in 0x20..0x7E) it else ' ' }.joinToString("").trim().ifEmpty { "Page" }
        return if (encryptCtx != null) {
            val encrypted = PdfEncryption.encryptObjectData(encryptCtx, objectId, asciiSafe.toByteArray(Charsets.ISO_8859_1))
            "<${SecurityLock.bytesToHex(encrypted).uppercase()}>"
        } else {
            "(${escapePdfLiteral(asciiSafe)})"
        }
    }

    /** True when all characters can be encoded cleanly using PDF Standard-14 Helvetica ASCII. */
    fun isAsciiPrintable(text: String): Boolean =
        text.isNotBlank() && text.all { it == '\n' || it == '\r' || it.code in 0x20..0x7E }

    private fun appendVectorAnnotations(
        out: StringBuilder,
        drawX: Double,
        drawY: Double,
        drawW: Double,
        drawH: Double,
        stamps: List<PdfVectorStamp>,
        strokes: List<PdfVectorStroke>
    ) {
        if (stamps.isEmpty() && strokes.isEmpty()) return
        val minDim = min(drawW, drawH)

        // Vector strokes (pen notes & drawn vector signatures)
        if (strokes.isNotEmpty()) {
            out.append("q 1 J 1 j\n")
            for (st in strokes) {
                if (st.points.size < 2) continue
                val r = ((st.colorArgb ushr 16) and 0xFFL) / 255.0
                val g = ((st.colorArgb ushr 8) and 0xFFL) / 255.0
                val b = (st.colorArgb and 0xFFL) / 255.0
                val sw = (st.strokeWidthNorm * minDim).coerceIn(0.6, 8.0)
                out.append("${fmt(r)} ${fmt(g)} ${fmt(b)} RG ${fmt(sw)} w\n")
                val p0 = st.points[0]
                out.append("${fmt(drawX + p0.x * drawW)} ${fmt(drawY + (1.0 - p0.y) * drawH)} m\n")
                for (i in 1 until st.points.size) {
                    val pi = st.points[i]
                    out.append("${fmt(drawX + pi.x * drawW)} ${fmt(drawY + (1.0 - pi.y) * drawH)} l\n")
                }
                out.append("S\n")
            }
            out.append("Q\n")
        }

        // Crisp vector text stamps & borders (ASCII Standard-14 Helvetica)
        for (s in stamps) {
            val label = s.text.trim()
            if (!isAsciiPrintable(label)) continue
            val l = min(s.left, s.right).toDouble()
            val t = min(s.top, s.bottom).toDouble()
            val rNorm = kotlin.math.max(s.left, s.right).toDouble()
            val bNorm = kotlin.math.max(s.top, s.bottom).toDouble()
            val bx = drawX + l * drawW
            val bw = ((rNorm - l) * drawW).coerceAtLeast(minDim * 0.08)
            val bh = ((bNorm - t) * drawH).coerceAtLeast(minDim * 0.04)
            val by = drawY + (1.0 - bNorm) * drawH

            val cr = ((s.colorArgb ushr 16) and 0xFFL) / 255.0
            val cg = ((s.colorArgb ushr 8) and 0xFFL) / 255.0
            val cb = (s.colorArgb and 0xFFL) / 255.0

            out.append("q\n")
            if (!s.transparentBg) {
                val borderW = (minDim * 0.004).coerceIn(0.8, 2.8)
                out.append("1 1 1 rg ${fmt(bx)} ${fmt(by)} ${fmt(bw)} ${fmt(bh)} re f\n")
                out.append("${fmt(cr)} ${fmt(cg)} ${fmt(cb)} RG ${fmt(borderW)} w ${fmt(bx)} ${fmt(by)} ${fmt(bw)} ${fmt(bh)} re S\n")
            }
            val lines = label.lines().map { it.trim() }.filter { it.isNotEmpty() }.ifEmpty { listOf(label) }
            val maxLineLen = lines.maxOfOrNull { it.length }?.coerceAtLeast(1) ?: 1
            val maxFontH = (bh * 0.72 / lines.size).coerceAtLeast(5.0)
            val maxFontW = (bw * 0.88) / (maxLineLen * 0.56)
            val fs = min(maxFontH, maxFontW).coerceIn(5.0, (minDim * 0.065).coerceAtLeast(8.0))
            val lineStep = fs * 1.18
            val totalTextH = lineStep * lines.size
            val startY = by + (bh + totalTextH) * 0.5 - fs * 0.92
            out.append("${fmt(cr)} ${fmt(cg)} ${fmt(cb)} rg\n")
            lines.forEachIndexed { idx, line ->
                val estW = line.length * fs * 0.52
                val tx = (bx + (bw - estW) * 0.5).coerceAtLeast(bx + 2.0)
                val ty = startY - idx * lineStep
                out.append("BT /F1 ${fmt(fs)} Tf 1 0 0 1 ${fmt(tx)} ${fmt(ty)} Tm (${escapePdfLiteral(line)}) Tj ET\n")
            }
            out.append("Q\n")
        }
    }

    internal fun escapePdfLiteral(input: String): String = buildString(input.length + 8) {
        for (ch in input) {
            val safe = if (ch.code in 0x20..0x7E) ch else ' '
            when (safe) {
                '\\', '(', ')' -> {
                    append('\\')
                    append(safe)
                }
                else -> append(safe)
            }
        }
    }

    private fun wrapPdfText(raw: String, maxCharsPerLine: Int, maxTotalChars: Int): List<String> {
        val limited = raw.take(maxTotalChars)
        val lines = mutableListOf<String>()
        for (paragraph in limited.split(Regex("\\r?\\n"))) {
            val clean = paragraph.replace(Regex("\\s+"), " ").trim()
            if (clean.isEmpty()) continue
            var start = 0
            while (start < clean.length && lines.size < 65) {
                val end = (start + maxCharsPerLine).coerceAtMost(clean.length)
                lines.add(clean.substring(start, end))
                start = end
            }
        }
        return lines
    }

    private fun fmt(value: Double): String {
        val rounded = String.format(Locale.US, "%.2f", value)
        return rounded.trimEnd('0').trimEnd('.').ifEmpty { "0" }
    }

    fun sheetCountFor(pageCount: Int, perSheet: PagesPerSheet): Int =
        if (pageCount <= 0) 0 else ceil(pageCount.toDouble() / perSheet.count).toInt()
}
