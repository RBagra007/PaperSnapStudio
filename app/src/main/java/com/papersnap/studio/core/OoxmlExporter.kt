package com.papersnap.studio.core

import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Pure-Kotlin minimal valid OOXML exporters for offline `.docx` (Word) and `.xlsx` (Excel)
 * files using only `java.util.zip`. Zero external dependencies.
 */
object OoxmlExporter {

    /** Builds a valid Word `.docx` document from page titles and OCR text blocks. */
    fun exportDocx(title: String, pageSections: List<Pair<String, String>>): ByteArray {
        val body = buildString {
            append(wordParagraph(title, bold = true, sizeHalfPts = 32))
            pageSections.forEach { (sectionTitle, text) ->
                append(wordParagraph(sectionTitle, bold = true, sizeHalfPts = 24))
                val lines = text.lines()
                if (lines.all { it.isBlank() }) {
                    append(wordParagraph("(No recognized text on this page)", bold = false, sizeHalfPts = 20))
                } else {
                    lines.forEach { line ->
                        append(wordParagraph(line, bold = false, sizeHalfPts = 22))
                    }
                }
                append(wordParagraph("", bold = false, sizeHalfPts = 20))
            }
            append("<w:sectPr><w:pgSz w:w=\"11906\" w:h=\"16838\"/></w:sectPr>")
        }

        val documentXml = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
            "<w:document xmlns:w=\"http://schemas.openxmlformats.org/wordprocessingml/2006/main\">" +
            "<w:body>$body</w:body></w:document>"

        val contentTypes = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
            "<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">" +
            "<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>" +
            "<Default Extension=\"xml\" ContentType=\"application/xml\"/>" +
            "<Override PartName=\"/word/document.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml\"/>" +
            "</Types>"

        val rootRels = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
            "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">" +
            "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument\" Target=\"word/document.xml\"/>" +
            "</Relationships>"

        return buildZip(
            listOf(
                "[Content_Types].xml" to contentTypes,
                "_rels/.rels" to rootRels,
                "word/document.xml" to documentXml
            )
        )
    }

    /** Builds a valid Excel `.xlsx` workbook from tabular string rows (uses inline strings for simplicity & Unicode safety). */
    fun exportXlsx(sheetName: String, rows: List<List<String>>): ByteArray {
        val safeSheetName = xmlEscape(sheetName.take(31).ifBlank { "Scan" })
        val sheetData = buildString {
            rows.forEachIndexed { rIdx, row ->
                val rowNum = rIdx + 1
                append("<row r=\"$rowNum\">")
                row.forEachIndexed { cIdx, cellValue ->
                    val colRef = columnLetters(cIdx) + rowNum
                    append("<c r=\"$colRef\" t=\"inlineStr\"><is><t xml:space=\"preserve\">")
                    append(xmlEscape(cellValue))
                    append("</t></is></c>")
                }
                append("</row>")
            }
        }

        val sheetXml = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
            "<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">" +
            "<sheetData>$sheetData</sheetData></worksheet>"

        val workbookXml = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
            "<workbook xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\" " +
            "xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\">" +
            "<sheets><sheet name=\"$safeSheetName\" sheetId=\"1\" r:id=\"rId1\"/></sheets></workbook>"

        val workbookRels = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
            "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">" +
            "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet\" Target=\"worksheets/sheet1.xml\"/>" +
            "</Relationships>"

        val rootRels = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
            "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">" +
            "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument\" Target=\"xl/workbook.xml\"/>" +
            "</Relationships>"

        val contentTypes = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
            "<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">" +
            "<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>" +
            "<Default Extension=\"xml\" ContentType=\"application/xml\"/>" +
            "<Override PartName=\"/xl/workbook.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml\"/>" +
            "<Override PartName=\"/xl/worksheets/sheet1.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/>" +
            "</Types>"

        return buildZip(
            listOf(
                "[Content_Types].xml" to contentTypes,
                "_rels/.rels" to rootRels,
                "xl/workbook.xml" to workbookXml,
                "xl/_rels/workbook.xml.rels" to workbookRels,
                "xl/worksheets/sheet1.xml" to sheetXml
            )
        )
    }

    /** Splits OCR lines into tabular rows using tabs, pipes, or runs of 2+ spaces. */
    fun textToTableRows(pageSections: List<Pair<String, String>>): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        rows.add(listOf("Page", "Column 1", "Column 2", "Column 3", "Column 4"))
        for ((pageName, text) in pageSections) {
            val lines = text.lines().map { it.trim() }.filter { it.isNotEmpty() }
            if (lines.isEmpty()) continue
            for (line in lines) {
                val cols = line.split(Regex("\\t+|\\|+\\s*|\\s{2,}"))
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                if (cols.isNotEmpty()) {
                    rows.add(listOf(pageName) + cols.take(8))
                }
            }
        }
        return rows
    }

    private fun wordParagraph(text: String, bold: Boolean, sizeHalfPts: Int): String {
        val bTag = if (bold) "<w:b/>" else ""
        return "<w:p><w:r><w:rPr>$bTag<w:sz w:val=\"$sizeHalfPts\"/></w:rPr>" +
            "<w:t xml:space=\"preserve\">${xmlEscape(text)}</w:t></w:r></w:p>"
    }

    private fun columnLetters(indexZeroBased: Int): String {
        var n = indexZeroBased + 1
        val sb = StringBuilder()
        while (n > 0) {
            val rem = (n - 1) % 26
            sb.append(('A'.code + rem).toChar())
            n = (n - 1) / 26
        }
        return sb.reverse().toString()
    }

    private fun xmlEscape(s: String): String = buildString(s.length + 8) {
        for (ch in s) {
            when (ch) {
                '&' -> append("&amp;")
                '<' -> append("&lt;")
                '>' -> append("&gt;")
                '"' -> append("&quot;")
                '\'' -> append("&apos;")
                '\n', '\r', '\t' -> append(' ')
                else -> if (ch.code >= 0x20 || ch == '\t') append(ch)
            }
        }
    }

    private fun buildZip(entries: List<Pair<String, String>>): ByteArray {
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            for ((name, content) in entries) {
                zos.putNextEntry(ZipEntry(name))
                zos.write(content.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }
        }
        return baos.toByteArray()
    }
}
