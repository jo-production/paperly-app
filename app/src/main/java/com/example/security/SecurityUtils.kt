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
}
