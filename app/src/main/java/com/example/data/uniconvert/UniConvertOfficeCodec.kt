package com.example.data.uniconvert

import com.example.security.SecurityUtils
import java.io.File
import java.io.FileOutputStream
import java.nio.charset.StandardCharsets
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

/**
 * Pure-Kotlin ECMA-376 OpenXML (.xlsx, .docx, .pptx) and HTML/SpreadsheetML codec.
 * Generates standards-compliant Office Open XML zip archives so Excel, Word, PowerPoint,
 * and Google Sheets open every exported file cleanly with zero corruption.
 */
object UniConvertOfficeCodec {

    // ---- Shared XML Escaping & Sanitization ----

    fun sanitizeXmlText(raw: String): String = buildString(raw.length) {
        for (ch in raw) {
            val code = ch.code
            if (code == 0x9 || code == 0xA || code == 0xD ||
                (code in 0x20..0xD7FF) || (code in 0xE000..0xFFFD)
            ) {
                append(ch)
            }
        }
    }

    fun escapeXml(raw: String): String = sanitizeXmlText(raw)
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")

    fun escapeHtml(raw: String): String = raw
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")

    fun excelColName(zeroBasedIndex: Int): String {
        var idx = zeroBasedIndex + 1
        val sb = StringBuilder()
        while (idx > 0) {
            val rem = (idx - 1) % 26
            sb.append(('A'.code + rem).toChar())
            idx = (idx - 1) / 26
        }
        return sb.reverse().toString()
    }

    fun excelColIndex(cellRef: String): Int {
        var col = 0
        for (c in cellRef) {
            if (c in 'A'..'Z') {
                col = col * 26 + (c - 'A' + 1)
            } else if (c in 'a'..'z') {
                col = col * 26 + (c - 'a' + 1)
            } else break
        }
        return (col - 1).coerceAtLeast(0)
    }

    // ---- OOXML ZIP Package & Safety Helpers ----

    private fun ZipOutputStream.writeTextEntry(path: String, xml: String) {
        putNextEntry(ZipEntry(path))
        write(xml.toByteArray(StandardCharsets.UTF_8))
        closeEntry()
    }

    private fun readZipEntryUtf8Safe(
        zip: ZipFile,
        entry: ZipEntry,
        maxBytes: Int = SecurityUtils.MAX_OOXML_ENTRY_BYTES.toInt()
    ): String {
        SecurityUtils.validateZipEntryName(entry.name)
        val declaredSize = entry.size
        if (declaredSize > maxBytes.toLong()) {
            throw IllegalArgumentException("Archive entry exceeds safe size limit.")
        }
        return zip.getInputStream(entry).use { ins ->
            SecurityUtils.readStreamUtf8Limited(ins, maxBytes)
        }
    }

    private fun collectSafeZipEntries(zip: ZipFile): List<ZipEntry> {
        val list = mutableListOf<ZipEntry>()
        val enumeration = zip.entries()
        while (enumeration.hasMoreElements()) {
            if (list.size >= SecurityUtils.MAX_ZIP_ENTRIES_SCAN) {
                throw IllegalArgumentException("Archive contains too many entries.")
            }
            val entry = enumeration.nextElement()
            SecurityUtils.validateZipEntryName(entry.name)
            list.add(entry)
        }
        return list
    }

    // ---- XLSX Writer (ECMA-376 SpreadsheetML) ----

    fun writeXlsx(rows: List<List<String>>, outFile: File) {
        val safeRows = if (rows.isEmpty()) listOf(listOf("")) else rows
        val contentTypes = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
              <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
              <Default Extension="xml" ContentType="application/xml"/>
              <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
              <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
              <Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
            </Types>
        """.trimIndent()

        val rootRels = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
              <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
            </Relationships>
        """.trimIndent()

        val workbook = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
              <sheets>
                <sheet name="Sheet1" sheetId="1" r:id="rId1"/>
              </sheets>
            </workbook>
        """.trimIndent()

        val workbookRels = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
              <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
              <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
            </Relationships>
        """.trimIndent()

        val styles = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
              <fonts count="2">
                <font><sz val="11"/><name val="Calibri"/></font>
                <font><b/><sz val="11"/><name val="Calibri"/></font>
              </fonts>
              <fills count="2">
                <fill><patternFill patternType="none"/></fill>
                <fill><patternFill patternType="gray125"/></fill>
              </fills>
              <borders count="1">
                <border><left/><right/><top/><bottom/><diagonal/></border>
              </borders>
              <cellStyleXfs count="1">
                <xf numFmtId="0" fontId="0" fillId="0" borderId="0"/>
              </cellStyleXfs>
              <cellXfs count="2">
                <xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>
                <xf numFmtId="0" fontId="1" fillId="0" borderId="0" xfId="0" applyFont="1"/>
              </cellXfs>
            </styleSheet>
        """.trimIndent()

        val sheetXml = buildString(safeRows.size * 96) {
            append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
            append('\n')
            append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""")
            append("<sheetData>")
            safeRows.forEachIndexed { rIdx, row ->
                val rowNum = rIdx + 1
                append("<row r=\"").append(rowNum).append("\">")
                row.forEachIndexed { cIdx, rawVal ->
                    val ref = "${excelColName(cIdx)}$rowNum"
                    val trimmed = rawVal.trim()
                    val numVal = if (rIdx > 0 && trimmed.matches(Regex("^-?(?:0|[1-9]\\d*)(?:\\.\\d+)?$"))) {
                        trimmed.toDoubleOrNull()
                    } else null
                    val styleAttr = if (rIdx == 0) """ s="1"""" else ""
                    if (numVal != null && numVal.isFinite()) {
                        append("""<c r="$ref"$styleAttr><v>$trimmed</v></c>""")
                    } else {
                        append("""<c r="$ref" t="inlineStr"$styleAttr><is><t xml:space="preserve">${escapeXml(rawVal)}</t></is></c>""")
                    }
                }
                append("</row>")
            }
            append("</sheetData></worksheet>")
        }

        ZipOutputStream(FileOutputStream(outFile)).use { zip ->
            zip.writeTextEntry("[Content_Types].xml", contentTypes)
            zip.writeTextEntry("_rels/.rels", rootRels)
            zip.writeTextEntry("xl/workbook.xml", workbook)
            zip.writeTextEntry("xl/_rels/workbook.xml.rels", workbookRels)
            zip.writeTextEntry("xl/styles.xml", styles)
            zip.writeTextEntry("xl/worksheets/sheet1.xml", sheetXml)
        }
    }

    // ---- XLSX / XLS Reader ----

    fun readXlsxRows(file: File): List<List<String>> {
        ZipFile(file).use { zip ->
            val allEntries = collectSafeZipEntries(zip)
            val sharedStrings = zip.getEntry("xl/sharedStrings.xml")?.let { entry ->
                val xml = readZipEntryUtf8Safe(zip, entry)
                parseSharedStrings(xml)
            }.orEmpty()

            val sheetEntries = allEntries
                .filter { it.name.startsWith("xl/worksheets/sheet") && it.name.endsWith(".xml") }
                .sortedBy { it.name }
            val firstSheet = sheetEntries.firstOrNull()
                ?: throw IllegalArgumentException("No worksheet found inside Excel file.")
            val sheetXml = readZipEntryUtf8Safe(zip, firstSheet)
            return parseWorksheetXml(sheetXml, sharedStrings)
        }
    }

    fun readLegacyXlsRows(file: File): List<List<String>> {
        val header = ByteArray(512)
        val n = file.inputStream().use { it.read(header) }.coerceAtLeast(0)
        val prefix = String(header, 0, n, StandardCharsets.UTF_8).trimStart()
        if (prefix.startsWith("<")) {
            val full = file.inputStream().use {
                SecurityUtils.readStreamUtf8Limited(it, SecurityUtils.MAX_OOXML_ENTRY_BYTES.toInt())
            }
            val htmlRows = extractHtmlTableRows(full)
            if (htmlRows.isNotEmpty()) return htmlRows
            val xmlRows = parseSpreadsheetMlRows(full)
            if (xmlRows.isNotEmpty()) return xmlRows
        }
        // Check CSV disguised as .xls
        if (!UniConvertStructuredParser.isMostlyBinary(header.copyOf(n))) {
            val text = file.inputStream().use {
                SecurityUtils.readStreamUtf8Limited(it, SecurityUtils.MAX_OOXML_ENTRY_BYTES.toInt())
            }
            val parsed = UniConvertStructuredParser.parseCsv(text)
            if (parsed.isNotEmpty()) return parsed
        }
        // Fallback: extract printable ASCII/UTF-16LE runs from BIFF8 binary stream cleanly
        val bytes = file.inputStream().use {
            SecurityUtils.readStreamBytesLimited(it, SecurityUtils.MAX_OOXML_ENTRY_BYTES)
        }
        val lines = extractPrintableStringsFromBinary(bytes)
        if (lines.isEmpty()) {
            throw IllegalArgumentException("This legacy binary .xls file could not be decoded. Export it as .xlsx or .csv first.")
        }
        return lines.map { line ->
            if (line.contains('\t')) line.split('\t').map { it.trim() } else listOf(line)
        }
    }

    private fun parseSharedStrings(xml: String): List<String> {
        val result = mutableListOf<String>()
        val siRegex = Regex("<si\\b[^>]*>(.*?)</si>", RegexOption.DOT_MATCHES_ALL)
        val tRegex = Regex("<t\\b[^>]*>(.*?)</t>", RegexOption.DOT_MATCHES_ALL)
        for (m in siRegex.findAll(xml)) {
            val inner = m.groupValues[1]
            val combined = tRegex.findAll(inner).joinToString("") { unescapeXml(it.groupValues[1]) }
            result.add(combined)
        }
        return result
    }

    private fun parseWorksheetXml(xml: String, sharedStrings: List<String>): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        val rowRegex = Regex("<row\\b[^>]*>(.*?)</row>", RegexOption.DOT_MATCHES_ALL)
        val cellRegex = Regex("<c\\b([^>]*)>(.*?)</c>", RegexOption.DOT_MATCHES_ALL)
        val attrR = Regex("""\br\s*=\s*"([^"]+)"""")
        val attrT = Regex("""\bt\s*=\s*"([^"]+)"""")
        val vRegex = Regex("<v\\b[^>]*>(.*?)</v>", RegexOption.DOT_MATCHES_ALL)
        val inlineTRegex = Regex("<t\\b[^>]*>(.*?)</t>", RegexOption.DOT_MATCHES_ALL)

        for (rMatch in rowRegex.findAll(xml)) {
            val rowInner = rMatch.groupValues[1]
            val rowCells = sortedMapOf<Int, String>()
            var fallbackCol = 0
            for (cMatch in cellRegex.findAll(rowInner)) {
                val attrs = cMatch.groupValues[1]
                val body = cMatch.groupValues[2]
                val ref = attrR.find(attrs)?.groupValues?.get(1)
                val colIdx = if (ref != null) excelColIndex(ref) else fallbackCol
                fallbackCol = colIdx + 1
                val cellType = attrT.find(attrs)?.groupValues?.get(1).orEmpty()

                val cellText = when (cellType) {
                    "s" -> {
                        val sIdx = vRegex.find(body)?.groupValues?.get(1)?.trim()?.toIntOrNull()
                        if (sIdx != null && sIdx in sharedStrings.indices) sharedStrings[sIdx] else ""
                    }
                    "inlineStr" -> {
                        inlineTRegex.findAll(body).joinToString("") { unescapeXml(it.groupValues[1]) }
                    }
                    else -> {
                        val rawV = vRegex.find(body)?.groupValues?.get(1)
                            ?: inlineTRegex.find(body)?.groupValues?.get(1)
                            ?: ""
                        unescapeXml(rawV)
                    }
                }
                rowCells[colIdx] = cellText
            }
            if (rowCells.isNotEmpty()) {
                val maxCol = rowCells.lastKey()
                val fullRow = (0..maxCol).map { rowCells[it].orEmpty() }
                if (fullRow.any { it.isNotBlank() }) rows.add(fullRow)
            }
        }
        return rows
    }

    private fun parseSpreadsheetMlRows(xml: String): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        val rowRegex = Regex("<Row\\b[^>]*>(.*?)</Row>", RegexOption.DOT_MATCHES_ALL)
        val dataRegex = Regex("<Data\\b[^>]*>(.*?)</Data>", RegexOption.DOT_MATCHES_ALL)
        for (r in rowRegex.findAll(xml)) {
            val cols = dataRegex.findAll(r.groupValues[1]).map { unescapeXml(it.groupValues[1].trim()) }.toList()
            if (cols.isNotEmpty()) rows.add(cols)
        }
        return rows
    }

    private fun extractHtmlTableRows(html: String): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        val trRegex = Regex("<tr\\b[^>]*>(.*?)</tr>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
        val cellRegex = Regex("<t[dh]\\b[^>]*>(.*?)</t[dh]>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
        for (tr in trRegex.findAll(html)) {
            val cols = cellRegex.findAll(tr.groupValues[1]).map {
                stripHtmlTags(it.groupValues[1]).trim()
            }.toList()
            if (cols.isNotEmpty()) rows.add(cols)
        }
        return rows
    }

    private fun extractPrintableStringsFromBinary(bytes: ByteArray): List<String> {
        val found = LinkedHashSet<String>()
        val asciiRun = StringBuilder()
        for (b in bytes) {
            val c = b.toInt() and 0xFF
            if (c in 0x20..0x7E || c == 0x09) {
                asciiRun.append(c.toChar())
            } else {
                val s = asciiRun.toString().trim()
                if (s.length >= 3 && s.any { it.isLetterOrDigit() } && !s.startsWith("Root Entry")) {
                    found.add(s)
                }
                asciiRun.clear()
            }
        }
        return found.take(600).toList()
    }

    // ---- DOCX Writer & Reader (ECMA-376 WordprocessingML) ----

    fun writeDocx(paragraphs: List<String>, titleHint: String?, outFile: File) {
        val contentTypes = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
              <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
              <Default Extension="xml" ContentType="application/xml"/>
              <Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>
              <Override PartName="/word/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.styles+xml"/>
            </Types>
        """.trimIndent()

        val rootRels = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
              <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/>
            </Relationships>
        """.trimIndent()

        val docRels = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
              <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
            </Relationships>
        """.trimIndent()

        val stylesXml = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <w:styles xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
              <w:style w:type="paragraph" w:default="1" w:styleId="Normal">
                <w:name w:val="Normal"/>
                <w:rPr><w:rFonts w:ascii="Calibri" w:hAnsi="Calibri"/><w:sz w:val="22"/></w:rPr>
              </w:style>
              <w:style w:type="paragraph" w:styleId="Heading1">
                <w:name w:val="heading 1"/>
                <w:basedOn w:val="Normal"/>
                <w:rPr><w:b/><w:sz w:val="30"/></w:rPr>
              </w:style>
            </w:styles>
        """.trimIndent()

        val documentXml = buildString(paragraphs.size * 90 + 512) {
            append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
            append('\n')
            append("""<w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main"><w:body>""")
            if (!titleHint.isNullOrBlank()) {
                append("""<w:p><w:pPr><w:pStyle w:val="Heading1"/></w:pPr><w:r><w:t xml:space="preserve">${escapeXml(titleHint)}</w:t></w:r></w:p>""")
            }
            val safeParagraphs = if (paragraphs.isEmpty()) listOf("") else paragraphs
            for (para in safeParagraphs) {
                val isHeading = para.startsWith("--- Page ") || para.startsWith("# ")
                val cleanText = para.removePrefix("# ").trimEnd()
                append("<w:p>")
                if (isHeading) {
                    append("""<w:pPr><w:pStyle w:val="Heading1"/></w:pPr>""")
                }
                append("""<w:r><w:t xml:space="preserve">${escapeXml(cleanText)}</w:t></w:r></w:p>""")
            }
            append("""<w:sectPr><w:pgSz w:w="11906" w:h="16838"/><w:pgMar w:top="1440" w:right="1440" w:bottom="1440" w:left="1440"/></w:sectPr>""")
            append("</w:body></w:document>")
        }

        ZipOutputStream(FileOutputStream(outFile)).use { zip ->
            zip.writeTextEntry("[Content_Types].xml", contentTypes)
            zip.writeTextEntry("_rels/.rels", rootRels)
            zip.writeTextEntry("word/_rels/document.xml.rels", docRels)
            zip.writeTextEntry("word/styles.xml", stylesXml)
            zip.writeTextEntry("word/document.xml", documentXml)
        }
    }

    fun readDocxParagraphs(file: File): List<String> {
        ZipFile(file).use { zip ->
            collectSafeZipEntries(zip)
            val docEntry = zip.getEntry("word/document.xml")
                ?: throw IllegalArgumentException("Invalid DOCX file: missing word/document.xml")
            val xml = readZipEntryUtf8Safe(zip, docEntry)
            val pRegex = Regex("<w:p\\b[^>]*>(.*?)</w:p>", RegexOption.DOT_MATCHES_ALL)
            val tRegex = Regex("<w:t\\b[^>]*>(.*?)</w:t>", RegexOption.DOT_MATCHES_ALL)
            val paragraphs = mutableListOf<String>()
            for (pm in pRegex.findAll(xml)) {
                val inner = pm.groupValues[1]
                    .replace(Regex("<w:tab\\b[^>]*/>"), "\t")
                    .replace(Regex("<w:br\\b[^>]*/>"), "\n")
                val text = tRegex.findAll(inner).joinToString("") { unescapeXml(it.groupValues[1]) }
                if (text.isNotBlank()) paragraphs.add(text)
            }
            return paragraphs
        }
    }

    // ---- PPTX Writer & Reader (ECMA-376 PresentationML) ----

    data class SlideImageInput(
        val pngBytes: ByteArray,
        val widthPx: Int,
        val heightPx: Int
    )

    fun writePptxFromSlideImages(slides: List<SlideImageInput>, outFile: File) {
        require(slides.isNotEmpty()) { "No slides to export to PPTX." }
        val slideW = 12_192_000L // 13.333 in (16:9) in EMU
        val slideH = 6_858_000L  // 7.5 in in EMU

        val contentTypes = buildString {
            append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
            append('\n')
            append("""<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">""")
            append("""<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>""")
            append("""<Default Extension="xml" ContentType="application/xml"/>""")
            append("""<Default Extension="png" ContentType="image/png"/>""")
            append("""<Override PartName="/ppt/presentation.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.presentation.main+xml"/>""")
            append("""<Override PartName="/ppt/slideMasters/slideMaster1.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.slideMaster+xml"/>""")
            append("""<Override PartName="/ppt/slideLayouts/slideLayout1.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.slideLayout+xml"/>""")
            append("""<Override PartName="/ppt/theme/theme1.xml" ContentType="application/vnd.openxmlformats-officedocument.theme+xml"/>""")
            for (i in 1..slides.size) {
                append("""<Override PartName="/ppt/slides/slide$i.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.slide+xml"/>""")
            }
            append("</Types>")
        }

        val rootRels = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
              <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="ppt/presentation.xml"/>
            </Relationships>
        """.trimIndent()

        val presentationXml = buildString {
            append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
            append('\n')
            append("""<p:presentation xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships" xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main">""")
            append("""<p:sldMasterIdLst><p:sldMasterId id="2147483648" r:id="rId1"/></p:sldMasterIdLst>""")
            append("<p:sldIdLst>")
            for (i in 1..slides.size) {
                append("""<p:sldId id="${255 + i}" r:id="rId${i + 1}"/>""")
            }
            append("</p:sldIdLst>")
            append("""<p:sldSz cx="$slideW" cy="$slideH" type="screen16x9"/><p:notesSz cx="6858000" cy="9144000"/></p:presentation>""")
        }

        val presentationRels = buildString {
            append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
            append('\n')
            append("""<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""")
            append("""<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slideMaster" Target="slideMasters/slideMaster1.xml"/>""")
            for (i in 1..slides.size) {
                append("""<Relationship Id="rId${i + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slide" Target="slides/slide$i.xml"/>""")
            }
            append("""<Relationship Id="rId${slides.size + 2}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/theme" Target="theme/theme1.xml"/>""")
            append("</Relationships>")
        }

        val themeXml = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <a:theme xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" name="Paperly Theme">
              <a:themeElements>
                <a:clrScheme name="Office">
                  <a:dk1><a:sysClr val="windowText" lastClr="000000"/></a:dk1>
                  <a:lt1><a:sysClr val="window" lastClr="FFFFFF"/></a:lt1>
                  <a:dk2><a:srgbClr val="1F2937"/></a:dk2>
                  <a:lt2><a:srgbClr val="F8FAFC"/></a:lt2>
                  <a:accent1><a:srgbClr val="4F46E5"/></a:accent1>
                  <a:accent2><a:srgbClr val="059669"/></a:accent2>
                  <a:accent3><a:srgbClr val="0284C7"/></a:accent3>
                  <a:accent4><a:srgbClr val="D97706"/></a:accent4>
                  <a:accent5><a:srgbClr val="7C3AED"/></a:accent5>
                  <a:accent6><a:srgbClr val="E11D48"/></a:accent6>
                  <a:hlink><a:srgbClr val="4F46E5"/></a:hlink>
                  <a:folHlink><a:srgbClr val="7C3AED"/></a:folHlink>
                </a:clrScheme>
                <a:fontScheme name="Office">
                  <a:majorFont><a:latin typeface="Calibri"/><a:ea typeface=""/><a:cs typeface=""/></a:majorFont>
                  <a:minorFont><a:latin typeface="Calibri"/><a:ea typeface=""/><a:cs typeface=""/></a:minorFont>
                </a:fontScheme>
                <a:fmtScheme name="Office">
                  <a:fillStyleLst><a:solidFill><a:schemeClr val="phClr"/></a:solidFill><a:solidFill><a:schemeClr val="phClr"/></a:solidFill><a:solidFill><a:schemeClr val="phClr"/></a:solidFill></a:fillStyleLst>
                  <a:lnStyleLst><a:ln w="9525"><a:solidFill><a:schemeClr val="phClr"/></a:solidFill></a:ln><a:ln w="9525"><a:solidFill><a:schemeClr val="phClr"/></a:solidFill></a:ln><a:ln w="9525"><a:solidFill><a:schemeClr val="phClr"/></a:solidFill></a:ln></a:lnStyleLst>
                  <a:effectStyleLst><a:effectStyle><a:effectLst/></a:effectStyle><a:effectStyle><a:effectLst/></a:effectStyle><a:effectStyle><a:effectLst/></a:effectStyle></a:effectStyleLst>
                  <a:bgFillStyleLst><a:solidFill><a:schemeClr val="phClr"/></a:solidFill><a:solidFill><a:schemeClr val="phClr"/></a:solidFill><a:solidFill><a:schemeClr val="phClr"/></a:solidFill></a:bgFillStyleLst>
                </a:fmtScheme>
              </a:themeElements>
            </a:theme>
        """.trimIndent()

        val slideMasterXml = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <p:sldMaster xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships" xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main">
              <p:cSld><p:spTree><p:nvGrpSpPr><p:cNvPr id="1" name=""/><p:cNvGrpSpPr/><p:nvPr/></p:nvGrpSpPr><p:grpSpPr/></p:spTree></p:cSld>
              <p:clrMap bg1="lt1" tx1="dk1" bg2="lt2" tx2="dk2" accent1="accent1" accent2="accent2" accent3="accent3" accent4="accent4" accent5="accent5" accent6="accent6" hlink="hlink" folHlink="folHlink"/>
              <p:sldLayoutIdLst><p:sldLayoutId id="2147483649" r:id="rId1"/></p:sldLayoutIdLst>
            </p:sldMaster>
        """.trimIndent()

        val slideMasterRels = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
              <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slideLayout" Target="../slideLayouts/slideLayout1.xml"/>
              <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/theme" Target="../theme/theme1.xml"/>
            </Relationships>
        """.trimIndent()

        val slideLayoutXml = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <p:sldLayout xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships" xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main" type="blank" preserve="1">
              <p:cSld name="Blank"><p:spTree><p:nvGrpSpPr><p:cNvPr id="1" name=""/><p:cNvGrpSpPr/><p:nvPr/></p:nvGrpSpPr><p:grpSpPr/></p:spTree></p:cSld>
            </p:sldLayout>
        """.trimIndent()

        val slideLayoutRels = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
              <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slideMaster" Target="../slideMasters/slideMaster1.xml"/>
            </Relationships>
        """.trimIndent()

        ZipOutputStream(FileOutputStream(outFile)).use { zip ->
            zip.writeTextEntry("[Content_Types].xml", contentTypes)
            zip.writeTextEntry("_rels/.rels", rootRels)
            zip.writeTextEntry("ppt/presentation.xml", presentationXml)
            zip.writeTextEntry("ppt/_rels/presentation.xml.rels", presentationRels)
            zip.writeTextEntry("ppt/theme/theme1.xml", themeXml)
            zip.writeTextEntry("ppt/slideMasters/slideMaster1.xml", slideMasterXml)
            zip.writeTextEntry("ppt/slideMasters/_rels/slideMaster1.xml.rels", slideMasterRels)
            zip.writeTextEntry("ppt/slideLayouts/slideLayout1.xml", slideLayoutXml)
            zip.writeTextEntry("ppt/slideLayouts/_rels/slideLayout1.xml.rels", slideLayoutRels)

            slides.forEachIndexed { idx, slide ->
                val num = idx + 1
                zip.putNextEntry(ZipEntry("ppt/media/slide$num.png"))
                zip.write(slide.pngBytes)
                zip.closeEntry()

                val slideRels = """
                    <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                    <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
                      <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slideLayout" Target="../slideLayouts/slideLayout1.xml"/>
                      <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/image" Target="../media/slide$num.png"/>
                    </Relationships>
                """.trimIndent()
                zip.writeTextEntry("ppt/slides/_rels/slide$num.xml.rels", slideRels)

                val margin = 228_600L // 0.25 in margin
                val availW = (slideW - margin * 2).toDouble()
                val availH = (slideH - margin * 2).toDouble()
                val imgW = slide.widthPx.coerceAtLeast(1).toDouble()
                val imgH = slide.heightPx.coerceAtLeast(1).toDouble()
                val scale = minOf(availW / imgW, availH / imgH)
                val cx = (imgW * scale).toLong().coerceAtLeast(1L)
                val cy = (imgH * scale).toLong().coerceAtLeast(1L)
                val x = (slideW - cx) / 2L
                val y = (slideH - cy) / 2L

                val slideXml = """
                    <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                    <p:sld xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships" xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main">
                      <p:cSld>
                        <p:spTree>
                          <p:nvGrpSpPr><p:cNvPr id="1" name=""/><p:cNvGrpSpPr/><p:nvPr/></p:nvGrpSpPr>
                          <p:grpSpPr><a:xfrm><a:off x="0" y="0"/><a:ext cx="0" cy="0"/><a:chOff x="0" y="0"/><a:chExt cx="0" cy="0"/></a:xfrm></p:grpSpPr>
                          <p:pic>
                            <p:nvPicPr><p:cNvPr id="2" name="Slide$num"/><p:cNvPicPr><a:picLocks noChangeAspect="1"/></p:cNvPicPr><p:nvPr/></p:nvPicPr>
                            <p:blipFill><a:blip r:embed="rId2"/><a:stretch><a:fillRect/></a:stretch></p:blipFill>
                            <p:spPr><a:xfrm><a:off x="$x" y="$y"/><a:ext cx="$cx" cy="$cy"/></a:xfrm><a:prstGeom prst="rect"><a:avLst/></a:prstGeom></p:spPr>
                          </p:pic>
                        </p:spTree>
                      </p:cSld>
                    </p:sld>
                """.trimIndent()
                zip.writeTextEntry("ppt/slides/slide$num.xml", slideXml)
            }
        }
    }

    fun readPptxSlideTexts(file: File): List<Pair<Int, List<String>>> {
        ZipFile(file).use { zip ->
            val slideEntries = collectSafeZipEntries(zip)
                .filter { it.name.matches(Regex("ppt/slides/slide\\d+\\.xml")) }
                .sortedBy {
                    it.name.removePrefix("ppt/slides/slide").removeSuffix(".xml").toIntOrNull() ?: Int.MAX_VALUE
                }
            if (slideEntries.isEmpty()) {
                throw IllegalArgumentException("No slides found inside PPTX file.")
            }
            val tRegex = Regex("<a:t\\b[^>]*>(.*?)</a:t>", RegexOption.DOT_MATCHES_ALL)
            val maxTotalChars = SecurityUtils.MAX_OOXML_ENTRY_BYTES.toInt()
            var accumulatedBytes = 0
            return slideEntries.take(200).mapIndexed { idx, entry ->
                val remaining = (maxTotalChars - accumulatedBytes).coerceAtLeast(1024)
                val xml = readZipEntryUtf8Safe(zip, entry, maxBytes = minOf(2 * 1024 * 1024, remaining))
                accumulatedBytes += xml.length
                val texts = tRegex.findAll(xml).map { unescapeXml(it.groupValues[1]).trim() }
                    .filter { it.isNotEmpty() }
                    .toList()
                (idx + 1) to texts
            }
        }
    }

    // ---- HTML & Markdown Helpers ----

    fun textOrParagraphsToHtml(paragraphs: List<String>, title: String): String {
        val body = paragraphs.joinToString("\n") { p ->
            when {
                p.startsWith("# ") -> "<h1>${escapeHtml(p.removePrefix("# ").trim())}</h1>"
                p.startsWith("## ") -> "<h2>${escapeHtml(p.removePrefix("## ").trim())}</h2>"
                p.startsWith("### ") -> "<h3>${escapeHtml(p.removePrefix("### ").trim())}</h3>"
                p.startsWith("- ") || p.startsWith("* ") -> "<li>${escapeHtml(p.drop(2).trim())}</li>"
                p.startsWith("--- ") -> "<hr/><h3>${escapeHtml(p.trim('-', ' '))}</h3>"
                else -> "<p>${escapeHtml(p)}</p>"
            }
        }
        return """
            <!DOCTYPE html>
            <html lang="en">
            <head>
              <meta charset="UTF-8"/>
              <meta name="viewport" content="width=device-width, initial-scale=1.0"/>
              <title>${escapeHtml(title)}</title>
              <style>
                body { font-family: system-ui, -apple-system, sans-serif; max-width: 760px; margin: 32px auto; padding: 0 20px; line-height: 1.6; color: #1e293b; }
                h1, h2, h3 { color: #0f172a; margin-top: 1.4em; }
                p { margin: 0.7em 0; white-space: pre-wrap; }
                hr { border: none; border-top: 1px solid #cbd5e1; margin: 1.5em 0; }
              </style>
            </head>
            <body>
            $body
            </body>
            </html>
        """.trimIndent()
    }

    fun stripHtmlTags(html: String): String {
        val withoutBlocks = html
            .replace(Regex("<(script|style)\\b[^>]*>.*?</\\1>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)), " ")
            .replace(Regex("<(br|p|div|li|tr|h[1-6])\\b[^>]*>", RegexOption.IGNORE_CASE), "\n")
            .replace(Regex("<t[dh]\\b[^>]*>", RegexOption.IGNORE_CASE), " | ")
            .replace(Regex("<[^>]+>"), "")
        return unescapeXml(withoutBlocks)
            .replace("&nbsp;", " ")
            .lines()
            .map { it.trim().trim('|').trim() }
            .filter { it.isNotEmpty() }
            .joinToString("\n")
    }

    fun stripMarkdownToPlainText(md: String): String = md.lines().joinToString("\n") { line ->
        line.replace(Regex("^#{1,6}\\s+"), "")
            .replace(Regex("^[-*+]\\s+"), "• ")
            .replace("**", "")
            .replace("__", "")
            .replace("`", "")
    }

    fun unescapeXml(s: String): String = s
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace("&apos;", "'")
        .replace("&amp;", "&")

    /**
     * Quick non-Android validation helper: reads ZIP entry names for OOXML detection.
     */
    fun detectOoxmlZipFormat(file: File): UniSourceFormat? = runCatching {
        ZipFile(file).use { zip ->
            val names = collectSafeZipEntries(zip).take(64).map { it.name }
            when {
                names.any { it.startsWith("xl/") } -> UniSourceFormat.XLSX
                names.any { it.startsWith("word/") } -> UniSourceFormat.DOCX
                names.any { it.startsWith("ppt/") } -> UniSourceFormat.PPTX
                else -> null
            }
        }
    }.getOrNull()
}
