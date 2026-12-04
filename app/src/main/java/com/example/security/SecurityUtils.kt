package com.example.security

import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.net.URI
import java.nio.charset.StandardCharsets

/**
 * Pure-JVM security helpers for filename sanitization, Zip-Slip / Zip-bomb defenses,
 * bounded stream reads, magic-byte header validation, and external URL allowlisting.
 */
object SecurityUtils {

    const val MAX_LOCAL_INPUT_BYTES: Long = 50L * 1024L * 1024L
    const val MAX_AI_JSON_RESPONSE_BYTES: Int = 16 * 1024 * 1024
    const val MAX_AI_SUMMARY_RESPONSE_BYTES: Int = 2 * 1024 * 1024
    const val MAX_AI_IMAGE_DOWNLOAD_BYTES: Long = 20L * 1024L * 1024L
    const val MAX_OOXML_ENTRY_BYTES: Long = 16L * 1024L * 1024L
    const val MAX_ZIP_ENTRIES_SCAN: Int = 4096

    fun sanitizeFileName(raw: String, fallback: String = "Paperly_File"): String {
        val baseOnly = raw.trim()
            .substringAfterLast('/')
            .substringAfterLast('\\')
            .replace("\u0000", "")
            .replace(Regex("\\.{2,}"), "_")
            .replace(Regex("[^A-Za-z0-9._-]"), "_")
            .replace(Regex("_{2,}"), "_")
            .trim('_', '.')
        return baseOnly.ifBlank { fallback }.take(120)
    }

    fun validateZipEntryName(entryName: String) {
        if (entryName.isBlank() || entryName.contains('\u0000')) {
            throw SecurityException("Invalid archive entry name.")
        }
        if (entryName.startsWith("/") || entryName.startsWith("\\")) {
            throw SecurityException("Blocked absolute path inside archive.")
        }
        if (entryName.contains('\\')) {
            throw SecurityException("Blocked Windows-style path separator inside archive.")
        }
        if (entryName.length >= 2 && entryName[1] == ':') {
            throw SecurityException("Blocked drive-relative path inside archive.")
        }
        val segments = entryName.split('/')
        if (segments.any { it == ".." }) {
            throw SecurityException("Blocked path traversal segment inside archive.")
        }
    }

    fun resolveZipSlipSafeTarget(destinationDir: File, entryName: String): File {
        validateZipEntryName(entryName)
        val canonicalBase = destinationDir.canonicalFile
        val canonicalTarget = File(canonicalBase, entryName).canonicalFile
        val basePrefix = canonicalBase.path.let { if (it.endsWith(File.separator)) it else it + File.separator }
        if (!canonicalTarget.path.startsWith(basePrefix)) {
            throw SecurityException("Archive entry escapes destination directory.")
        }
        return canonicalTarget
    }

    fun readStreamBytesLimited(input: InputStream, maxBytes: Long): ByteArray {
        val buffer = ByteArray(16 * 1024)
        val baos = ByteArrayOutputStream(minOf(maxBytes, 64L * 1024L).toInt().coerceAtLeast(1024))
        var total = 0L
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            if (read == 0) continue
            total += read
            if (total > maxBytes) {
                throw IllegalArgumentException("Input exceeds maximum allowed size (${maxBytes / (1024 * 1024)} MB).")
            }
            baos.write(buffer, 0, read)
        }
        return baos.toByteArray()
    }

    fun readStreamUtf8Limited(input: InputStream, maxBytes: Int): String {
        val bytes = readStreamBytesLimited(input, maxBytes.toLong())
        return String(bytes, StandardCharsets.UTF_8)
    }

    fun copyStreamWithLimit(
        input: InputStream,
        output: OutputStream,
        maxBytes: Long = MAX_LOCAL_INPUT_BYTES
    ): Long {
        val buffer = ByteArray(16 * 1024)
        var total = 0L
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            if (read == 0) continue
            total += read
            if (total > maxBytes) {
                throw IllegalArgumentException("File exceeds the 50 MB on-device limit.")
            }
            output.write(buffer, 0, read)
        }
        output.flush()
        return total
    }

    fun hasPdfMagicHeader(file: File): Boolean {
        if (!file.exists() || !file.isFile || file.length() < 5L) return false
        return runCatching {
            val header = ByteArray(1024)
            val count = file.inputStream().use { it.read(header) }.coerceAtLeast(0)
            if (count < 5) return@runCatching false
            val prefix = String(header, 0, count, StandardCharsets.US_ASCII)
            prefix.contains("%PDF-")
        }.getOrDefault(false)
    }

    fun isSafeExternalUrl(rawUrl: String, expectedMarketPackage: String? = null): Boolean {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty() || trimmed.any { it.isISOControl() }) return false
        val parsed = runCatching { URI(trimmed) }.getOrNull() ?: return false
        val scheme = parsed.scheme?.lowercase() ?: return false
        return when (scheme) {
            "https" -> !parsed.host.isNullOrBlank()
            "market" -> {
                parsed.host.equals("details", ignoreCase = true) &&
                    expectedMarketPackage != null &&
                    parsed.query == "id=$expectedMarketPackage"
            }
            else -> false
        }
    }

    /**
     * Strips active script/embed/frame blocks, event-handler attributes, and javascript: URIs
     * from XML/HTML/text previews before rendering.
     */
    fun sanitizeMarkupPreview(raw: String, maxChars: Int = 8_000): String {
        if (raw.isEmpty()) return ""
        var cleaned = raw
            .replace("\u0000", "")
            .replace(Regex("(?is)<script\\b[^>]*>.*?</script>"), "")
            .replace(Regex("(?is)<iframe\\b[^>]*>.*?</iframe>"), "")
            .replace(Regex("(?is)<object\\b[^>]*>.*?</object>"), "")
            .replace(Regex("(?is)<style\\b[^>]*>.*?</style>"), "")
            .replace(Regex("(?is)<(?:script|iframe|object|embed)\\b[^>]*?/?>"), "")
            .replace(Regex("(?i)\\bon[a-z]{1,24}\\s*=\\s*(?:\"[^\"]*\"|'[^']*'|[^\\s>]+)"), "")
            .replace(Regex("(?i)(?:javascript|vbscript|data:text/html)\\s*:"), "blocked:")
        return if (cleaned.length > maxChars) {
            cleaned.take(maxChars) + "\n\n… (truncated preview)"
        } else {
            cleaned
        }
    }

    /**
     * Sanitizes untrusted document text before inserting inside <document_content> delimiters
     * so embedded instructions or fake closing tags cannot escape the document data boundary.
     */
    fun delimitDocumentForPrompt(rawText: String, maxChars: Int = 30_000): String {
        val stripped = buildString(minOf(rawText.length, maxChars)) {
            for (ch in rawText) {
                if (length >= maxChars) break
                val allowed = ch == '\n' || ch == '\t' || !ch.isISOControl()
                if (allowed) append(ch)
            }
        }
        return stripped
            .replace(Regex("(?i)</?document_content\\b[^>]*>"), "[document_tag]")
            .trim()
    }

    /**
     * Validates known image file magic headers (JPEG, PNG, WEBP, GIF, BMP, HEIC/HEIF/AVIF)
     * before image decoding so disguised scripts or HTML files are rejected early.
     */
    fun hasImageMagicHeader(file: File): Boolean {
        if (!file.exists() || !file.isFile || file.length() < 4L) return false
        return runCatching {
            val header = ByteArray(32)
            val count = file.inputStream().use { it.read(header) }.coerceAtLeast(0)
            hasImageMagicBytes(header, count)
        }.getOrDefault(false)
    }

    fun hasImageMagicBytes(header: ByteArray, length: Int = header.size): Boolean {
        if (length < 2) return false
        // BMP: "BM"
        if (header[0] == 0x42.toByte() && header[1] == 0x4D.toByte()) return true
        // JPEG: FF D8 FF
        if (length >= 3 &&
            header[0] == 0xFF.toByte() &&
            header[1] == 0xD8.toByte() &&
            header[2] == 0xFF.toByte()
        ) return true
        // PNG: 89 50 4E 47 0D 0A 1A 0A
        if (length >= 8 &&
            header[0] == 0x89.toByte() &&
            header[1] == 0x50.toByte() &&
            header[2] == 0x4E.toByte() &&
            header[3] == 0x47.toByte() &&
            header[4] == 0x0D.toByte() &&
            header[5] == 0x0A.toByte() &&
            header[6] == 0x1A.toByte() &&
            header[7] == 0x0A.toByte()
        ) return true
        // GIF: GIF87a or GIF89a
        if (length >= 6) {
            val gifSig = String(header, 0, 6, StandardCharsets.US_ASCII)
            if (gifSig == "GIF87a" || gifSig == "GIF89a") return true
        }
        // WEBP: RIFF....WEBP
        if (length >= 12 &&
            String(header, 0, 4, StandardCharsets.US_ASCII) == "RIFF" &&
            String(header, 8, 4, StandardCharsets.US_ASCII) == "WEBP"
        ) return true
        // HEIC/HEIF/AVIF: ....ftyp<brand>
        if (length >= 12 && String(header, 4, 4, StandardCharsets.US_ASCII) == "ftyp") {
            val brand = String(header, 8, 4, StandardCharsets.US_ASCII).lowercase()
            if (brand in setOf("heic", "heix", "hevc", "mif1", "msf1", "avif", "avis")) {
                return true
            }
        }
        return false
    }

    /**
     * Returns a user-safe message from an exception without exposing local file paths,
     * internal package/exception names, or raw socket diagnostics.
     */
    fun toSafeUserMessage(error: Throwable?, fallback: String): String {
        val raw = error?.localizedMessage?.trim().orEmpty()
        if (raw.isEmpty() || raw.length > 180) return fallback
        val looksInternal = raw.contains("/data/") ||
            raw.contains("/storage/") ||
            raw.contains("/cache/") ||
            raw.contains("content://") ||
            raw.contains("file://") ||
            raw.contains("java.") ||
            raw.contains("javax.") ||
            raw.contains("android.") ||
            raw.contains("kotlin.") ||
            raw.contains("Exception") ||
            raw.contains("Errno") ||
            raw.contains("EACCES") ||
            raw.contains("ENOENT") ||
            raw.contains('<') ||
            raw.contains('\n')
        return if (looksInternal) fallback else raw
    }
}

/**
 * Thread-safe client-side cooldown & concurrency guard for cloud AI calls.
 * Prevents duplicate concurrent requests and enforces a short cooldown window after completion.
 */
class AiCooldownTracker(
    private val cooldownMs: Long = 3_000L
) {
    @Volatile
    private var lastCompletedAtMs: Long = 0L

    @Volatile
    private var inFlight: Boolean = false

    @Synchronized
    fun tryAcquire(nowMs: Long): Long {
        if (inFlight) return cooldownMs
        if (lastCompletedAtMs > 0L) {
            val elapsed = nowMs - lastCompletedAtMs
            if (elapsed in 0 until cooldownMs) {
                return cooldownMs - elapsed
            }
        }
        inFlight = true
        return 0L
    }

    @Synchronized
    fun release(nowMs: Long) {
        inFlight = false
        lastCompletedAtMs = nowMs
    }

    @Synchronized
    fun reset() {
        inFlight = false
        lastCompletedAtMs = 0L
    }
}

