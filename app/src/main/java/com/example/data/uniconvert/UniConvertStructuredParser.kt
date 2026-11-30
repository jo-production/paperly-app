package com.example.data.uniconvert

/**
 * Pure Kotlin magic-byte detector and structured data converter (JSON <-> XML / CSV / TXT).
 * Zero Android framework dependencies so it runs identically in app runtime and JVM unit tests.
 */
object UniConvertStructuredParser {

    fun detectMagicBytes(header: ByteArray, fileName: String? = null): UniSourceFormat? {
        if (header.size >= 4 &&
            header[0] == 0x25.toByte() && // %
            header[1] == 0x50.toByte() && // P
            header[2] == 0x44.toByte() && // D
            header[3] == 0x46.toByte()    // F
        ) {
            return UniSourceFormat.PDF
        }
        if (header.size >= 3 &&
            header[0] == 0xFF.toByte() &&
            header[1] == 0xD8.toByte() &&
            header[2] == 0xFF.toByte()
        ) {
            return UniSourceFormat.JPG
        }
        if (header.size >= 8 &&
            header[0] == 0x89.toByte() &&
            header[1] == 0x50.toByte() &&
            header[2] == 0x4E.toByte() &&
            header[3] == 0x47.toByte() &&
            header[4] == 0x0D.toByte() &&
            header[5] == 0x0A.toByte() &&
            header[6] == 0x1A.toByte() &&
            header[7] == 0x0A.toByte()
        ) {
            return UniSourceFormat.PNG
        }
        if (header.size >= 12 &&
            header[0] == 0x52.toByte() && // R
            header[1] == 0x49.toByte() && // I
            header[2] == 0x46.toByte() && // F
            header[3] == 0x46.toByte() && // F
            header[8] == 0x57.toByte() && // W
            header[9] == 0x45.toByte() && // E
            header[10] == 0x42.toByte() && // B
            header[11] == 0x50.toByte()   // P
        ) {
            return UniSourceFormat.WEBP
        }
        if (header.size >= 2 &&
            header[0] == 0x42.toByte() && // B
            header[1] == 0x4D.toByte()    // M
        ) {
            return UniSourceFormat.BMP
        }
        if (header.size >= 12 &&
            header[4] == 0x66.toByte() && // f
            header[5] == 0x74.toByte() && // t
            header[6] == 0x79.toByte() && // y
            header[7] == 0x70.toByte()    // p
        ) {
            val brand = String(header, 8, 4, Charsets.US_ASCII).lowercase()
            if (brand in setOf("heic", "heix", "hevc", "hevx", "mif1", "msf1", "avif")) {
                return UniSourceFormat.HEIC
            }
        }
        if (header.size >= 4 &&
            header[0] == 0x50.toByte() && // P
            header[1] == 0x4B.toByte() && // K
            header[2] == 0x03.toByte() &&
            header[3] == 0x04.toByte()
        ) {
            val zipExt = fileName?.substringAfterLast('.', "")?.lowercase().orEmpty()
            return when (zipExt) {
                "xlsx" -> UniSourceFormat.XLSX
                "docx" -> UniSourceFormat.DOCX
                "pptx" -> UniSourceFormat.PPTX
                else -> null
            }
        }
        if (header.size >= 8 &&
            header[0] == 0xD0.toByte() &&
            header[1] == 0xCF.toByte() &&
            header[2] == 0x11.toByte() &&
            header[3] == 0xE0.toByte() &&
            header[4] == 0xA1.toByte() &&
            header[5] == 0xB1.toByte() &&
            header[6] == 0x1A.toByte() &&
            header[7] == 0xE1.toByte()
        ) {
            val oleExt = fileName?.substringAfterLast('.', "")?.lowercase().orEmpty()
            if (oleExt == "xls" || oleExt.isEmpty()) {
                return UniSourceFormat.XLS
            }
        }
        val ext = fileName?.substringAfterLast('.', "")?.lowercase().orEmpty()
        return when (ext) {
            "pdf" -> UniSourceFormat.PDF
            "jpg", "jpeg" -> UniSourceFormat.JPG
            "png" -> UniSourceFormat.PNG
            "webp" -> UniSourceFormat.WEBP
            "bmp" -> UniSourceFormat.BMP
            "heic", "heif" -> UniSourceFormat.HEIC
            else -> null
        }
    }

    fun isZipSignature(header: ByteArray): Boolean =
        header.size >= 4 &&
            header[0] == 0x50.toByte() &&
            header[1] == 0x4B.toByte() &&
            (header[2] == 0x03.toByte() || header[2] == 0x05.toByte())

    fun isOle2Signature(header: ByteArray): Boolean =
        header.size >= 8 &&
            header[0] == 0xD0.toByte() &&
            header[1] == 0xCF.toByte() &&
            header[2] == 0x11.toByte() &&
            header[3] == 0xE0.toByte() &&
            header[4] == 0xA1.toByte() &&
            header[5] == 0xB1.toByte() &&
            header[6] == 0x1A.toByte() &&
            header[7] == 0xE1.toByte()

    fun isMostlyBinary(bytes: ByteArray): Boolean {
        if (bytes.isEmpty()) return false
        var controlCount = 0
        val sampleLimit = minOf(bytes.size, 2048)
        for (i in 0 until sampleLimit) {
            val b = bytes[i].toInt() and 0xFF
            if (b == 0) return true
            if (b < 0x09 || (b in 0x0E..0x1F && b != 0x1B)) {
                controlCount++
            }
        }
        return controlCount.toFloat() / sampleLimit.toFloat() > 0.12f
    }

    fun detectTextFormat(sample: String, fileName: String? = null): UniSourceFormat {
        val trimmed = sample.trimStart('\uFEFF').trim()
        val lowerPrefix = trimmed.take(512).lowercase()
        val ext = fileName?.substringAfterLast('.', "")?.lowercase().orEmpty()

        if (ext == "xls" && (lowerPrefix.contains("<workbook") || lowerPrefix.contains("<html") || lowerPrefix.contains("<table"))) {
            return UniSourceFormat.XLS
        }

        if (ext == "html" || ext == "htm" ||
            lowerPrefix.startsWith("<!doctype html") ||
            lowerPrefix.startsWith("<html")
        ) {
            return UniSourceFormat.HTML
        }

        if (ext == "md" || ext == "markdown") {
            return UniSourceFormat.MD
        }

        if ((trimmed.startsWith("{") && trimmed.endsWith("}")) ||
            (trimmed.startsWith("[") && trimmed.endsWith("]")) ||
            trimmed.startsWith("{") ||
            trimmed.startsWith("[")
        ) {
            if (runCatching { parseJson(trimmed) }.isSuccess) {
                return UniSourceFormat.JSON
            }
        }

        if (trimmed.startsWith("<") && trimmed.contains(">")) {
            if (runCatching { parseXml(trimmed) }.isSuccess) {
                return UniSourceFormat.XML
            }
        }

        if (ext == "json") {
            if (runCatching { parseJson(trimmed) }.isSuccess) return UniSourceFormat.JSON
        }
        if (ext == "xml") {
            if (runCatching { parseXml(trimmed) }.isSuccess) return UniSourceFormat.XML
        }

        val lines = trimmed.lines().filter { it.isNotBlank() }
        if (lines.size >= 2) {
            val commaCounts = lines.take(8).map { countCsvColumns(it) }
            val firstCols = commaCounts.first()
            if (firstCols >= 2 && commaCounts.all { it == firstCols }) {
                return UniSourceFormat.CSV
            }
        }
        if ((ext == "csv" || ext == "xls") && lines.isNotEmpty() && lines.first().contains(',')) {
            return if (ext == "xls") UniSourceFormat.XLS else UniSourceFormat.CSV
        }

        return UniSourceFormat.TXT
    }

    fun convertStructured(
        inputText: String,
        source: UniSourceFormat,
        target: UniTargetFormat
    ): String {
        val cleaned = inputText.trimStart('\uFEFF')
        return when (source) {
            UniSourceFormat.JSON -> {
                val parsed = parseJson(cleaned)
                when (target) {
                    UniTargetFormat.XML -> toXml(parsed)
                    UniTargetFormat.CSV -> toCsvFromJson(parsed)
                    UniTargetFormat.TXT -> toReadableText(parsed)
                    UniTargetFormat.JSON -> prettyJson(parsed)
                    else -> throw IllegalArgumentException("Unsupported JSON target: ${target.label}")
                }
            }
            UniSourceFormat.XML -> {
                val rootMap = parseXml(cleaned)
                when (target) {
                    UniTargetFormat.JSON -> prettyJson(rootMap)
                    UniTargetFormat.CSV -> toCsvFromJson(rootMap)
                    UniTargetFormat.TXT -> toReadableText(rootMap)
                    UniTargetFormat.XML -> toXml(rootMap)
                    else -> throw IllegalArgumentException("Unsupported XML target: ${target.label}")
                }
            }
            UniSourceFormat.CSV -> {
                val rows = parseCsv(cleaned)
                when (target) {
                    UniTargetFormat.JSON -> tabularRowsToJson(rows)
                    UniTargetFormat.XML -> tabularRowsToXml(rows)
                    UniTargetFormat.TXT -> rowsToAlignedText(rows)
                    UniTargetFormat.CSV -> rowsToCsv(rows)
                    else -> throw IllegalArgumentException("Unsupported CSV target: ${target.label}")
                }
            }
            UniSourceFormat.TXT -> {
                val lines = cleaned.lines().map { it.trimEnd() }.filter { it.isNotBlank() }
                when (target) {
                    UniTargetFormat.JSON -> txtToJson(lines)
                    UniTargetFormat.CSV -> txtToCsv(lines)
                    UniTargetFormat.XML -> txtToXml(lines)
                    UniTargetFormat.HTML -> UniConvertOfficeCodec.textOrParagraphsToHtml(cleaned.lines(), "Converted Document")
                    UniTargetFormat.TXT -> cleaned
                    else -> throw IllegalArgumentException("Unsupported TXT target: ${target.label}")
                }
            }
            UniSourceFormat.MD -> {
                when (target) {
                    UniTargetFormat.HTML -> UniConvertOfficeCodec.textOrParagraphsToHtml(cleaned.lines(), "Markdown Document")
                    UniTargetFormat.TXT -> UniConvertOfficeCodec.stripMarkdownToPlainText(cleaned)
                    else -> throw IllegalArgumentException("Unsupported Markdown target: ${target.label}")
                }
            }
            UniSourceFormat.HTML -> {
                when (target) {
                    UniTargetFormat.TXT -> UniConvertOfficeCodec.stripHtmlTags(cleaned)
                    else -> throw IllegalArgumentException("Unsupported HTML target: ${target.label}")
                }
            }
            else -> throw IllegalArgumentException("${source.label} is not a structured text format.")
        }
    }

    fun jsonToTabularRows(rawJson: String): List<List<String>> = parsedToTabularRows(parseJson(rawJson.trimStart('\uFEFF')))

    fun xmlToTabularRows(rawXml: String): List<List<String>> = parsedToTabularRows(parseXml(rawXml.trimStart('\uFEFF')))

    fun tabularRowsToJson(rows: List<List<String>>): String = prettyJson(csvRowsToObjects(rows))

    fun tabularRowsToXml(rows: List<List<String>>): String =
        toXml(mapOf("rows" to mapOf("row" to csvRowsToObjects(rows))))

    fun textToTabularRows(rawText: String): List<List<String>> {
        val nonEmpty = rawText.replace("\r\n", "\n").lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        if (nonEmpty.isEmpty()) return listOf(listOf("line", "content"))

        val tabLines = nonEmpty.count { it.contains('\t') }
        val pipeLines = nonEmpty.count { it.contains('|') }
        val multiSpaceLines = nonEmpty.count { it.contains(Regex("\\s{2,}")) }
        val threshold = maxOf(2, nonEmpty.size / 4)

        val splitRegex = when {
            tabLines >= threshold -> Regex("\\t+")
            pipeLines >= threshold -> Regex("\\s*\\|\\s*")
            multiSpaceLines >= threshold -> Regex("\\s{2,}")
            else -> null
        }

        if (splitRegex != null) {
            val splitRows = nonEmpty.map { line ->
                line.split(splitRegex).map { it.trim() }.filterIndexed { idx, cell ->
                    cell.isNotEmpty() || idx > 0
                }
            }.filter { it.isNotEmpty() }
            val maxCols = splitRows.maxOfOrNull { it.size } ?: 1
            if (maxCols >= 2) {
                return splitRows.map { row ->
                    if (row.size < maxCols) row + List(maxCols - row.size) { "" } else row
                }
            }
        }

        val rows = mutableListOf(listOf("line", "content"))
        nonEmpty.forEachIndexed { idx, line ->
            rows.add(listOf((idx + 1).toString(), line))
        }
        return rows
    }

    private fun parsedToTabularRows(parsed: Any?): List<List<String>> {
        val rowsList = extractTabularRows(parsed)
        if (rowsList.isNotEmpty()) {
            val headers = linkedSetOf<String>()
            rowsList.forEach { map -> headers.addAll(map.keys) }
            val headerList = headers.toList()
            val allRows = mutableListOf<List<String>>()
            allRows.add(headerList)
            rowsList.forEach { map ->
                allRows.add(headerList.map { key -> flattenCell(map[key]) })
            }
            return allRows
        }
        val flatPairs = mutableListOf<List<String>>(listOf("key", "value"))
        flattenToPairs("", parsed, flatPairs)
        return flatPairs
    }

    // ---- Pure Kotlin JSON Parser & Pretty Printer ----

    private class JsonCursor(private val s: String) {
        var idx = 0

        fun skipWs() {
            while (idx < s.length && s[idx].isWhitespace()) idx++
        }

        fun parseValue(): Any? {
            skipWs()
            if (idx >= s.length) throw IllegalArgumentException("Unexpected end of JSON")
            return when (val ch = s[idx]) {
                '{' -> parseObject()
                '[' -> parseArray()
                '"' -> parseString()
                't' -> parseLiteral("true", true)
                'f' -> parseLiteral("false", false)
                'n' -> parseLiteral("null", null)
                '-', in '0'..'9' -> parseNumber()
                else -> throw IllegalArgumentException("Invalid JSON character '$ch' at position $idx")
            }
        }

        private fun parseObject(): Map<String, Any?> {
            idx++ // '{'
            skipWs()
            val map = linkedMapOf<String, Any?>()
            if (idx < s.length && s[idx] == '}') {
                idx++
                return map
            }
            while (idx < s.length) {
                skipWs()
                if (idx >= s.length || s[idx] != '"') {
                    throw IllegalArgumentException("Expected JSON object key at $idx")
                }
                val key = parseString()
                skipWs()
                if (idx >= s.length || s[idx] != ':') {
                    throw IllegalArgumentException("Expected ':' after key '$key'")
                }
                idx++
                val value = parseValue()
                map[key] = value
                skipWs()
                if (idx < s.length && s[idx] == ',') {
                    idx++
                } else if (idx < s.length && s[idx] == '}') {
                    idx++
                    return map
                } else {
                    throw IllegalArgumentException("Expected ',' or '}' in JSON object at $idx")
                }
            }
            throw IllegalArgumentException("Unterminated JSON object")
        }

        private fun parseArray(): List<Any?> {
            idx++ // '['
            skipWs()
            val list = mutableListOf<Any?>()
            if (idx < s.length && s[idx] == ']') {
                idx++
                return list
            }
            while (idx < s.length) {
                list.add(parseValue())
                skipWs()
                if (idx < s.length && s[idx] == ',') {
                    idx++
                } else if (idx < s.length && s[idx] == ']') {
                    idx++
                    return list
                } else {
                    throw IllegalArgumentException("Expected ',' or ']' in JSON array at $idx")
                }
            }
            throw IllegalArgumentException("Unterminated JSON array")
        }

        private fun parseString(): String {
            idx++ // opening '"'
            val sb = StringBuilder()
            while (idx < s.length) {
                val c = s[idx++]
                when (c) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        if (idx >= s.length) throw IllegalArgumentException("Unterminated escape in JSON string")
                        when (val esc = s[idx++]) {
                            '"' -> sb.append('"')
                            '\\' -> sb.append('\\')
                            '/' -> sb.append('/')
                            'b' -> sb.append('\b')
                            'f' -> sb.append('\u000C')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                if (idx + 4 > s.length) throw IllegalArgumentException("Invalid \\u escape")
                                val hex = s.substring(idx, idx + 4)
                                sb.append(hex.toInt(16).toChar())
                                idx += 4
                            }
                            else -> sb.append(esc)
                        }
                    }
                    else -> sb.append(c)
                }
            }
            throw IllegalArgumentException("Unterminated JSON string")
        }

        private fun parseLiteral(expected: String, result: Any?): Any? {
            if (!s.startsWith(expected, idx)) {
                throw IllegalArgumentException("Unexpected token at $idx")
            }
            idx += expected.length
            return result
        }

        private fun parseNumber(): Number {
            val start = idx
            if (s[idx] == '-') idx++
            while (idx < s.length && s[idx].isDigit()) idx++
            var isFloat = false
            if (idx < s.length && s[idx] == '.') {
                isFloat = true
                idx++
                while (idx < s.length && s[idx].isDigit()) idx++
            }
            if (idx < s.length && (s[idx] == 'e' || s[idx] == 'E')) {
                isFloat = true
                idx++
                if (idx < s.length && (s[idx] == '+' || s[idx] == '-')) idx++
                while (idx < s.length && s[idx].isDigit()) idx++
            }
            val raw = s.substring(start, idx)
            return if (isFloat) {
                raw.toDoubleOrNull() ?: throw IllegalArgumentException("Invalid number '$raw'")
            } else {
                raw.toLongOrNull() ?: raw.toDoubleOrNull()
                    ?: throw IllegalArgumentException("Invalid number '$raw'")
            }
        }
    }

    fun parseJson(raw: String): Any? {
        val cursor = JsonCursor(raw)
        val value = cursor.parseValue()
        cursor.skipWs()
        if (cursor.idx < raw.length) {
            throw IllegalArgumentException("Unexpected trailing JSON content")
        }
        return value
    }

    fun prettyJson(value: Any?, indent: Int = 0): String {
        val pad = "  ".repeat(indent)
        val childPad = "  ".repeat(indent + 1)
        return when (value) {
            null -> "null"
            is Boolean -> value.toString()
            is Number -> {
                if (value is Double && value % 1.0 == 0.0 && value >= Long.MIN_VALUE && value <= Long.MAX_VALUE) {
                    value.toLong().toString()
                } else {
                    value.toString()
                }
            }
            is String -> "\"${escapeJson(value)}\""
            is List<*> -> {
                if (value.isEmpty()) "[]"
                else buildString {
                    append("[\n")
                    value.forEachIndexed { idx, item ->
                        append(childPad).append(prettyJson(item, indent + 1))
                        if (idx < value.lastIndex) append(",")
                        append("\n")
                    }
                    append(pad).append("]")
                }
            }
            is Map<*, *> -> {
                if (value.isEmpty()) "{}"
                else buildString {
                    append("{\n")
                    val entries = value.entries.toList()
                    entries.forEachIndexed { idx, (k, v) ->
                        append(childPad).append("\"${escapeJson(k?.toString().orEmpty())}\": ")
                        append(prettyJson(v, indent + 1))
                        if (idx < entries.lastIndex) append(",")
                        append("\n")
                    }
                    append(pad).append("}")
                }
            }
            else -> "\"${escapeJson(value.toString())}\""
        }
    }

    private fun escapeJson(s: String): String = buildString(s.length) {
        for (c in s) {
            when (c) {
                '"' -> append("\\\"")
                '\\' -> append("\\\\")
                '\b' -> append("\\b")
                '\u000C' -> append("\\f")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> append(c)
            }
        }
    }

    // ---- Pure Kotlin XML Parser & Serializer ----

    fun parseXml(raw: String): Map<String, Any?> {
        var pos = 0
        fun skipIgnored() {
            while (pos < raw.length) {
                while (pos < raw.length && raw[pos].isWhitespace()) pos++
                if (raw.startsWith("<?", pos)) {
                    val end = raw.indexOf("?>", pos + 2)
                    pos = if (end >= 0) end + 2 else raw.length
                } else if (raw.startsWith("<!--", pos)) {
                    val end = raw.indexOf("-->", pos + 4)
                    pos = if (end >= 0) end + 3 else raw.length
                } else {
                    break
                }
            }
        }

        fun parseElement(): Pair<String, Any?> {
            skipIgnored()
            if (pos >= raw.length || raw[pos] != '<') {
                throw IllegalArgumentException("Expected '<' in XML at $pos")
            }
            pos++ // '<'
            val tagEnd = raw.indexOf('>', pos)
            if (tagEnd < 0) throw IllegalArgumentException("Unterminated XML tag")
            val header = raw.substring(pos, tagEnd).trim()
            pos = tagEnd + 1
            val selfClosing = header.endsWith("/")
            val cleanHeader = if (selfClosing) header.dropLast(1).trim() else header
            val tagName = cleanHeader.substringBefore(' ').trim()
            if (tagName.isBlank()) throw IllegalArgumentException("Empty XML tag name")

            val attrPart = cleanHeader.substringAfter(' ', "").trim()
            val attrs = linkedMapOf<String, String>()
            if (attrPart.isNotEmpty()) {
                val attrRegex = Regex("""([A-Za-z0-9_:\-.]+)\s*=\s*"([^"]*)"""")
                attrRegex.findAll(attrPart).forEach { m ->
                    attrs["@${m.groupValues[1]}"] = unescapeXml(m.groupValues[2])
                }
            }
            if (selfClosing) {
                return tagName to (if (attrs.isEmpty()) "" else attrs)
            }

            val children = linkedMapOf<String, MutableList<Any?>>()
            val textParts = StringBuilder()

            while (pos < raw.length) {
                if (raw.startsWith("</", pos)) {
                    val closeEnd = raw.indexOf('>', pos + 2)
                    if (closeEnd < 0) throw IllegalArgumentException("Unterminated closing tag </$tagName>")
                    val closeTag = raw.substring(pos + 2, closeEnd).trim()
                    if (closeTag != tagName) {
                        throw IllegalArgumentException("Mismatched XML closing tag </$closeTag> for <$tagName>")
                    }
                    pos = closeEnd + 1
                    break
                } else if (raw.startsWith("<!--", pos)) {
                    val end = raw.indexOf("-->", pos + 4)
                    pos = if (end >= 0) end + 3 else raw.length
                } else if (raw.startsWith("<![CDATA[", pos)) {
                    val end = raw.indexOf("]]>", pos + 9)
                    if (end < 0) throw IllegalArgumentException("Unterminated CDATA")
                    textParts.append(raw.substring(pos + 9, end))
                    pos = end + 3
                } else if (raw[pos] == '<') {
                    val (childName, childVal) = parseElement()
                    children.getOrPut(childName) { mutableListOf() }.add(childVal)
                } else {
                    val nextLt = raw.indexOf('<', pos)
                    val chunk = if (nextLt < 0) {
                        raw.substring(pos).also { pos = raw.length }
                    } else {
                        raw.substring(pos, nextLt).also { pos = nextLt }
                    }
                    textParts.append(unescapeXml(chunk))
                }
            }

            val text = textParts.toString().trim()
            val value: Any? = when {
                children.isEmpty() && attrs.isEmpty() -> coerceScalar(text)
                children.isEmpty() -> {
                    val out = linkedMapOf<String, Any?>()
                    out.putAll(attrs)
                    if (text.isNotEmpty()) out["value"] = coerceScalar(text)
                    out
                }
                else -> {
                    val out = linkedMapOf<String, Any?>()
                    out.putAll(attrs)
                    children.forEach { (k, vList) ->
                        out[k] = if (vList.size == 1) vList.first() else vList
                    }
                    if (text.isNotEmpty()) out["#text"] = coerceScalar(text)
                    out
                }
            }
            return tagName to value
        }

        val (rootName, rootVal) = parseElement()
        return linkedMapOf(rootName to rootVal)
    }

    fun toXml(value: Any?): String {
        val sb = StringBuilder("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
        when (value) {
            is Map<*, *> -> {
                if (value.size == 1) {
                    val only = value.entries.first()
                    appendXmlNode(sb, sanitizeXmlTag(only.key?.toString().orEmpty()), only.value, 0)
                } else {
                    appendXmlNode(sb, "root", value, 0)
                }
            }
            is List<*> -> appendXmlNode(sb, "items", mapOf("item" to value), 0)
            else -> appendXmlNode(sb, "root", value, 0)
        }
        return sb.toString().trimEnd()
    }

    private fun appendXmlNode(sb: StringBuilder, rawTag: String, value: Any?, indent: Int) {
        val tag = sanitizeXmlTag(rawTag)
        val pad = "  ".repeat(indent)
        when (value) {
            is List<*> -> {
                value.forEach { item ->
                    appendXmlNode(sb, tag, item, indent)
                }
            }
            is Map<*, *> -> {
                if (value.isEmpty()) {
                    sb.append(pad).append("<").append(tag).append("/>\n")
                } else {
                    sb.append(pad).append("<").append(tag).append(">\n")
                    value.forEach { (k, v) ->
                        val childTag = k?.toString()?.removePrefix("@") ?: "item"
                        appendXmlNode(sb, childTag, v, indent + 1)
                    }
                    sb.append(pad).append("</").append(tag).append(">\n")
                }
            }
            else -> {
                val txt = escapeXml(value?.toString().orEmpty())
                sb.append(pad).append("<").append(tag).append(">").append(txt).append("</").append(tag).append(">\n")
            }
        }
    }

    private fun sanitizeXmlTag(name: String): String {
        val cleaned = name.trim().replace(Regex("[^A-Za-z0-9_.-]"), "_")
        return when {
            cleaned.isEmpty() -> "item"
            cleaned.first().isDigit() -> "n_$cleaned"
            else -> cleaned
        }
    }

    private fun escapeXml(s: String): String = s
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")

    private fun unescapeXml(s: String): String = s
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace("&apos;", "'")
        .replace("&amp;", "&")

    private fun coerceScalar(text: String): Any {
        return when {
            text.equals("true", ignoreCase = true) -> true
            text.equals("false", ignoreCase = true) -> false
            text.toLongOrNull() != null -> text.toLong()
            text.toDoubleOrNull() != null -> text.toDouble()
            else -> text
        }
    }

    // ---- Pure Kotlin CSV Parser & Converters ----

    fun parseCsv(raw: String): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        val currentRow = mutableListOf<String>()
        val cell = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < raw.length) {
            val c = raw[i]
            if (inQuotes) {
                if (c == '"') {
                    if (i + 1 < raw.length && raw[i + 1] == '"') {
                        cell.append('"')
                        i++
                    } else {
                        inQuotes = false
                    }
                } else {
                    cell.append(c)
                }
            } else {
                when (c) {
                    '"' -> inQuotes = true
                    ',' -> {
                        currentRow.add(cell.toString().trim())
                        cell.clear()
                    }
                    '\r' -> {
                        if (i + 1 < raw.length && raw[i + 1] == '\n') i++
                        currentRow.add(cell.toString().trim())
                        cell.clear()
                        if (currentRow.any { it.isNotEmpty() }) rows.add(currentRow.toList())
                        currentRow.clear()
                    }
                    '\n' -> {
                        currentRow.add(cell.toString().trim())
                        cell.clear()
                        if (currentRow.any { it.isNotEmpty() }) rows.add(currentRow.toList())
                        currentRow.clear()
                    }
                    else -> cell.append(c)
                }
            }
            i++
        }
        if (cell.isNotEmpty() || currentRow.isNotEmpty()) {
            currentRow.add(cell.toString().trim())
            if (currentRow.any { it.isNotEmpty() }) rows.add(currentRow.toList())
        }
        return rows
    }

    private fun countCsvColumns(line: String): Int {
        var cols = 1
        var inQuotes = false
        for (c in line) {
            when {
                c == '"' -> inQuotes = !inQuotes
                c == ',' && !inQuotes -> cols++
            }
        }
        return cols
    }

    private fun csvRowsToObjects(rows: List<List<String>>): List<Map<String, Any?>> {
        if (rows.isEmpty()) return emptyList()
        if (rows.size == 1) {
            return rows.first().mapIndexed { idx, v -> mapOf("column_${idx + 1}" to coerceScalar(v)) }
        }
        val headers = rows.first().mapIndexed { idx, h -> h.ifBlank { "col_${idx + 1}" } }
        return rows.drop(1).map { row ->
            linkedMapOf<String, Any?>().apply {
                headers.forEachIndexed { idx, key ->
                    val rawVal = row.getOrNull(idx).orEmpty()
                    put(key, coerceScalar(rawVal))
                }
            }
        }
    }

    private fun toCsvFromJson(parsed: Any?): String {
        val rowsList: List<Map<String, Any?>> = extractTabularRows(parsed)
        if (rowsList.isNotEmpty()) {
            val headers = linkedSetOf<String>()
            rowsList.forEach { map -> headers.addAll(map.keys) }
            val headerList = headers.toList()
            val allRows = mutableListOf<List<String>>()
            allRows.add(headerList)
            rowsList.forEach { map ->
                allRows.add(headerList.map { key -> flattenCell(map[key]) })
            }
            return rowsToCsv(allRows)
        }
        // Fallback key,value CSV
        val flatPairs = mutableListOf<List<String>>(listOf("key", "value"))
        flattenToPairs("", parsed, flatPairs)
        return rowsToCsv(flatPairs)
    }

    @Suppress("UNCHECKED_CAST")
    private fun extractTabularRows(parsed: Any?): List<Map<String, Any?>> {
        return when (parsed) {
            is List<*> -> {
                val maps = parsed.filterIsInstance<Map<*, *>>()
                if (maps.isNotEmpty()) maps.map { m -> m.entries.associate { (k, v) -> k.toString() to v } }
                else parsed.mapIndexed { idx, v -> mapOf("index" to idx, "value" to v) }
            }
            is Map<*, *> -> {
                // If top-level map contains a single wrapper (common for XML roots) or list property, unwrap it
                if (parsed.size == 1) {
                    val onlyVal = parsed.values.first()
                    if (onlyVal is List<*> || onlyVal is Map<*, *>) {
                        val inner = extractTabularRows(onlyVal)
                        if (inner.isNotEmpty()) return inner
                    }
                }
                val listEntry = parsed.values.firstOrNull { it is List<*> } as? List<*>
                if (listEntry != null) {
                    extractTabularRows(listEntry)
                } else {
                    emptyList()
                }
            }
            else -> emptyList()
        }
    }

    private fun flattenCell(v: Any?): String = when (v) {
        null -> ""
        is Map<*, *> -> v.entries.joinToString("; ") { "${it.key}=${flattenCell(it.value)}" }
        is List<*> -> v.joinToString("; ") { flattenCell(it) }
        else -> v.toString()
    }

    private fun flattenToPairs(prefix: String, value: Any?, out: MutableList<List<String>>) {
        when (value) {
            is Map<*, *> -> value.forEach { (k, v) ->
                val nextKey = if (prefix.isEmpty()) k.toString() else "$prefix.$k"
                flattenToPairs(nextKey, v, out)
            }
            is List<*> -> value.forEachIndexed { i, v ->
                flattenToPairs("$prefix[$i]", v, out)
            }
            else -> out.add(listOf(prefix.ifEmpty { "value" }, value?.toString().orEmpty()))
        }
    }

    fun rowsToCsv(rows: List<List<String>>): String = rows.joinToString("\n") { row ->
        row.joinToString(",") { cell ->
            if (cell.contains(',') || cell.contains('"') || cell.contains('\n')) {
                "\"${cell.replace("\"", "\"\"")}\""
            } else {
                cell
            }
        }
    }

    fun rowsToAlignedText(rows: List<List<String>>): String {
        if (rows.isEmpty()) return ""
        val colCount = rows.maxOf { it.size }
        val widths = IntArray(colCount) { col ->
            rows.maxOf { it.getOrNull(col)?.length ?: 0 }.coerceAtMost(28)
        }
        return rows.joinToString("\n") { row ->
            (0 until colCount).joinToString(" | ") { col ->
                row.getOrNull(col).orEmpty().padEnd(widths[col])
            }.trimEnd()
        }
    }

    private fun toReadableText(value: Any?, indent: Int = 0): String {
        val pad = "  ".repeat(indent)
        return when (value) {
            null -> "${pad}null"
            is Map<*, *> -> value.entries.joinToString("\n") { (k, v) ->
                when (v) {
                    is Map<*, *>, is List<*> -> "$pad$k:\n${toReadableText(v, indent + 1)}"
                    else -> "$pad$k: $v"
                }
            }
            is List<*> -> value.mapIndexed { idx, item ->
                when (item) {
                    is Map<*, *>, is List<*> -> "$pad[${idx + 1}]\n${toReadableText(item, indent + 1)}"
                    else -> "$pad- $item"
                }
            }.joinToString("\n")
            else -> "$pad$value"
        }
    }

    private fun txtToJson(lines: List<String>): String {
        if (lines.isEmpty()) return "[]"
        val kvLines = lines.mapNotNull { line ->
            val sepIdx = line.indexOf(':')
            if (sepIdx > 0 && sepIdx < line.lastIndex) {
                val key = line.substring(0, sepIdx).trim()
                val v = line.substring(sepIdx + 1).trim()
                if (key.isNotEmpty() && !key.contains("http")) key to coerceScalar(v) else null
            } else null
        }
        return if (kvLines.size >= 2 && kvLines.size == lines.size) {
            val map = linkedMapOf<String, Any?>()
            kvLines.forEach { (k, v) -> map[k] = v }
            prettyJson(map)
        } else {
            val objs = lines.mapIndexed { idx, line ->
                linkedMapOf<String, Any?>("line" to (idx + 1), "text" to line)
            }
            prettyJson(objs)
        }
    }

    private fun txtToCsv(lines: List<String>): String {
        val rows = mutableListOf(listOf("line", "content"))
        lines.forEachIndexed { idx, line ->
            rows.add(listOf((idx + 1).toString(), line))
        }
        return rowsToCsv(rows)
    }

    private fun txtToXml(lines: List<String>): String {
        val items = lines.map { it }
        return toXml(mapOf("document" to mapOf("line" to items)))
    }
}
