package com.example.data.uniconvert

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import android.text.TextPaint
import androidx.core.content.FileProvider
import androidx.exifinterface.media.ExifInterface
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.max
import kotlin.math.roundToInt

class UniConvertEngine(
    context: Context,
    private val recentStore: UniConvertRecentStore
) {
    private val appContext = context.applicationContext
    private val tempDir: File
        get() = File(appContext.cacheDir, "uniconvert_tmp").apply { mkdirs() }

    suspend fun inspectPickedUri(uri: Uri): UniPickedFile = withContext(Dispatchers.IO) {
        val resolver = appContext.contentResolver
        var displayName = "file"
        var reportedSize = -1L

        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                val nameIdx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIdx = c.getColumnIndex(OpenableColumns.SIZE)
                if (nameIdx >= 0) displayName = c.getString(nameIdx) ?: displayName
                if (sizeIdx >= 0 && !c.isNull(sizeIdx)) reportedSize = c.getLong(sizeIdx)
            }
        }

        if (reportedSize > MAX_INPUT_BYTES) {
            throw IllegalArgumentException("File exceeds the 50 MB on-device limit.")
        }

        val tempFile = copyUriToTempWithLimit(uri, displayName)
        try {
            val actualSize = tempFile.length()
            if (actualSize <= 0L) {
                throw IllegalArgumentException("Selected file is empty or unreadable.")
            }
            if (actualSize > MAX_INPUT_BYTES) {
                throw IllegalArgumentException("File exceeds the 50 MB on-device limit.")
            }

            val detected = detectFileFormat(tempFile, displayName)
            val pageCount = if (detected == UniSourceFormat.PDF) {
                readPdfPageCount(tempFile)
            } else null

            UniPickedFile(
                uriString = uri.toString(),
                displayName = displayName,
                sizeBytes = actualSize,
                detectedFormat = detected,
                pageCount = pageCount
            )
        } finally {
            tempFile.delete()
        }
    }

    suspend fun convert(
        picked: UniPickedFile,
        target: UniTargetFormat,
        onProgress: (Float, String) -> Unit
    ): UniConvertedFile = withContext(Dispatchers.IO) {
        val uri = Uri.parse(picked.uriString)
        onProgress(0.08f, "Reading ${picked.displayName}...")
        val tempFile = copyUriToTempWithLimit(uri, picked.displayName)
        try {
            if (tempFile.length() > MAX_INPUT_BYTES) {
                throw IllegalArgumentException("File exceeds the 50 MB limit.")
            }
            val baseName = sanitizeBaseName(picked.displayName.substringBeforeLast('.').ifBlank { "Paperly_Converted" })
            val outFile = uniqueOutputFile("${baseName}_to_${target.ext.lowercase()}.${target.ext}")

            var resultPageCount: Int? = null
            var previewText: String? = null

            when {
                picked.detectedFormat.isImage && target in setOf(
                    UniTargetFormat.JPG,
                    UniTargetFormat.PNG,
                    UniTargetFormat.WEBP,
                    UniTargetFormat.BMP
                ) -> {
                    convertImageToImage(tempFile, target, outFile, onProgress)
                }
                picked.detectedFormat.isImage && target == UniTargetFormat.PDF -> {
                    convertImageToPdf(tempFile, outFile, onProgress)
                    resultPageCount = 1
                }
                picked.detectedFormat.isImage && target == UniTargetFormat.TXT -> {
                    previewText = extractOcrFromImageFile(tempFile, onProgress)
                    outFile.writeText(previewText, Charsets.UTF_8)
                }
                picked.detectedFormat == UniSourceFormat.PDF && target in setOf(UniTargetFormat.PNG, UniTargetFormat.JPG) -> {
                    convertPdfPageOneToImage(tempFile, target, outFile, onProgress)
                }
                picked.detectedFormat == UniSourceFormat.PDF && target == UniTargetFormat.ZIP_PNG -> {
                    resultPageCount = convertPdfAllPagesToZip(tempFile, baseName, outFile, onProgress)
                }
                picked.detectedFormat == UniSourceFormat.PDF && target == UniTargetFormat.TXT -> {
                    previewText = extractTextFromPdf(tempFile, onProgress)
                    outFile.writeText(previewText, Charsets.UTF_8)
                }
                picked.detectedFormat == UniSourceFormat.TXT && target == UniTargetFormat.PDF -> {
                    val rawText = readUtf8FileLimited(tempFile)
                    resultPageCount = convertTextToPdf(rawText, outFile, onProgress)
                    previewText = rawText.take(800)
                }
                picked.detectedFormat.isStructuredText && target in setOf(
                    UniTargetFormat.JSON,
                    UniTargetFormat.XML,
                    UniTargetFormat.CSV,
                    UniTargetFormat.TXT
                ) -> {
                    onProgress(0.35f, "Parsing ${picked.detectedFormat.badge} structure...")
                    val inputText = readUtf8FileLimited(tempFile)
                    val convertedText = withContext(Dispatchers.Default) {
                        UniConvertStructuredParser.convertStructured(
                            inputText = inputText,
                            source = picked.detectedFormat,
                            target = target
                        )
                    }
                    onProgress(0.85f, "Writing ${target.shortLabel} file...")
                    outFile.writeText(convertedText, Charsets.UTF_8)
                    previewText = convertedText.take(1_200)
                }
                else -> throw IllegalArgumentException(
                    "Conversion from ${picked.detectedFormat.label} to ${target.label} is not supported."
                )
            }

            onProgress(1f, "Conversion complete")
            UniConvertedFile(
                id = "uc_${UUID.randomUUID()}",
                displayName = outFile.name,
                filePath = outFile.absolutePath,
                sourceName = picked.displayName,
                sourceFormat = picked.detectedFormat,
                targetFormat = target,
                sizeBytes = outFile.length(),
                mimeType = target.mimeType,
                createdAtMillis = System.currentTimeMillis(),
                pageCount = resultPageCount,
                previewText = previewText
            )
        } finally {
            tempFile.delete()
            cleanupStaleTempFiles()
        }
    }

    suspend fun saveFileToUri(sourceFilePath: String, destinationUri: Uri) = withContext(Dispatchers.IO) {
        val src = File(sourceFilePath)
        require(src.exists()) { "Converted file is no longer available." }
        val out = appContext.contentResolver.openOutputStream(destinationUri)
            ?: throw IllegalStateException("Could not open destination for saving.")
        out.use { outputStream ->
            src.inputStream().use { inputStream ->
                inputStream.copyTo(outputStream)
            }
        }
    }

    suspend fun readTextPreview(filePath: String, maxChars: Int = 8_000): String = withContext(Dispatchers.IO) {
        val f = File(filePath)
        if (!f.exists()) return@withContext ""
        val raw = f.readText(Charsets.UTF_8)
        if (raw.length > maxChars) raw.take(maxChars) + "\n\n… (truncated preview)" else raw
    }

    suspend fun renderPdfPreviewPage(filePath: String, pageIndex: Int = 0): Bitmap? = withContext(Dispatchers.IO) {
        val f = File(filePath)
        if (!f.exists()) return@withContext null
        runCatching {
            ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    if (renderer.pageCount <= 0) return@use null
                    val idx = pageIndex.coerceIn(0, renderer.pageCount - 1)
                    renderer.openPage(idx).use { page ->
                        val targetW = 1080
                        val ratio = page.height.toFloat() / max(1, page.width).toFloat()
                        val targetH = (targetW * ratio).roundToInt().coerceIn(200, 1920)
                        val bmp = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
                        bmp.eraseColor(Color.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bmp
                    }
                }
            }
        }.getOrNull()
    }

    fun getShareUri(filePath: String): Uri {
        val file = File(filePath)
        return FileProvider.getUriForFile(appContext, "${appContext.packageName}.fileprovider", file)
    }

    fun hasActiveInternet(): Boolean {
        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    // ---- Internal Format Detection & Engines ----

    private fun copyUriToTempWithLimit(uri: Uri, nameHint: String): File {
        val ext = nameHint.substringAfterLast('.', "tmp").take(8).filter { it.isLetterOrDigit() }
        val tmp = File(tempDir, "uc_in_${UUID.randomUUID()}.${ext.ifBlank { "bin" }}")
        val input = appContext.contentResolver.openInputStream(uri)
            ?: throw IllegalStateException("Unable to read selected file.")
        try {
            input.use { ins ->
                FileOutputStream(tmp).use { out ->
                    val buffer = ByteArray(16 * 1024)
                    var total = 0L
                    while (true) {
                        val read = ins.read(buffer)
                        if (read <= 0) break
                        total += read
                        if (total > MAX_INPUT_BYTES) {
                            throw IllegalArgumentException("File exceeds the 50 MB on-device limit.")
                        }
                        out.write(buffer, 0, read)
                    }
                }
            }
            return tmp
        } catch (e: Exception) {
            tmp.delete()
            throw e
        }
    }

    private fun detectFileFormat(file: File, fileName: String): UniSourceFormat {
        val header = ByteArray(4096)
        val readCount = file.inputStream().use { it.read(header) }.coerceAtLeast(0)
        val slice = if (readCount == header.size) header else header.copyOf(readCount)

        UniConvertStructuredParser.detectMagicBytes(slice, fileName)?.let { return it }

        if (UniConvertStructuredParser.isMostlyBinary(slice)) {
            throw IllegalArgumentException(
                "Unsupported binary file. Pick a PDF, Image (JPG/PNG/WEBP/BMP/HEIC), or Text/Data (JSON/XML/CSV/TXT)."
            )
        }

        val sample = readUtf8FileLimited(file, maxBytes = 256_000)
        return UniConvertStructuredParser.detectTextFormat(sample, fileName)
    }

    private fun readPdfPageCount(file: File): Int {
        return runCatching {
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer -> renderer.pageCount }
            }
        }.getOrElse {
            throw IllegalArgumentException("This PDF appears corrupted or password-protected.")
        }
    }

    private fun decodeBitmapCrisp(file: File, maxEdgePx: Int = 2880): Bitmap {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(file)
            return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val longest = max(info.size.width, info.size.height)
                if (longest > maxEdgePx) {
                    val scale = maxEdgePx.toFloat() / longest.toFloat()
                    decoder.setTargetSize(
                        (info.size.width * scale).roundToInt().coerceAtLeast(1),
                        (info.size.height * scale).roundToInt().coerceAtLeast(1)
                    )
                }
            }
        }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        val longest = max(bounds.outWidth, bounds.outHeight)
        var sample = 1
        while (longest / sample > maxEdgePx) sample *= 2
        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val raw = BitmapFactory.decodeFile(file.absolutePath, decodeOpts)
            ?: throw IllegalArgumentException("Could not decode image file.")
        val orientation = runCatching {
            ExifInterface(file.absolutePath).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.preScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.preScale(1f, -1f)
        }
        return if (!matrix.isIdentity) {
            val rotated = Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
            if (rotated !== raw) raw.recycle()
            rotated
        } else {
            raw
        }
    }

    private suspend fun convertImageToImage(
        src: File,
        target: UniTargetFormat,
        outFile: File,
        onProgress: (Float, String) -> Unit
    ) {
        onProgress(0.30f, "Decoding crisp image...")
        val bmp = decodeBitmapCrisp(src)
        try {
            onProgress(0.70f, "Encoding ${target.shortLabel} on device...")
            when (target) {
                UniTargetFormat.JPG -> {
                    val flattened = flattenTransparentToWhite(bmp)
                    try {
                        FileOutputStream(outFile).use { fos ->
                            flattened.compress(Bitmap.CompressFormat.JPEG, 94, fos)
                        }
                    } finally {
                        if (flattened !== bmp) flattened.recycle()
                    }
                }
                UniTargetFormat.PNG -> {
                    FileOutputStream(outFile).use { fos ->
                        bmp.compress(Bitmap.CompressFormat.PNG, 100, fos)
                    }
                }
                UniTargetFormat.WEBP -> {
                    val fmt = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        Bitmap.CompressFormat.WEBP_LOSSY
                    } else {
                        @Suppress("DEPRECATION")
                        Bitmap.CompressFormat.WEBP
                    }
                    FileOutputStream(outFile).use { fos ->
                        bmp.compress(fmt, 92, fos)
                    }
                }
                UniTargetFormat.BMP -> writeBitmapAsBmp(bmp, outFile)
                else -> throw IllegalArgumentException("Unsupported image output: ${target.label}")
            }
        } finally {
            bmp.recycle()
        }
    }

    private fun flattenTransparentToWhite(src: Bitmap): Bitmap {
        if (!src.hasAlpha()) return src
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawColor(Color.WHITE)
        canvas.drawBitmap(src, 0f, 0f, null)
        return out
    }

    private fun writeBitmapAsBmp(bitmap: Bitmap, outFile: File) {
        val argb = if (bitmap.config == Bitmap.Config.ARGB_8888) {
            bitmap
        } else {
            bitmap.copy(Bitmap.Config.ARGB_8888, false)
        }
        try {
            val w = argb.width
            val h = argb.height
            val rowStride = (w * 3 + 3) and 3.inv()
            val imageSize = rowStride * h
            val fileSize = 54 + imageSize

            val header = ByteBuffer.allocate(54).order(ByteOrder.LITTLE_ENDIAN).apply {
                put('B'.code.toByte())
                put('M'.code.toByte())
                putInt(fileSize)
                putShort(0)
                putShort(0)
                putInt(54)
                putInt(40) // BITMAPINFOHEADER
                putInt(w)
                putInt(h)
                putShort(1)
                putShort(24)
                putInt(0)
                putInt(imageSize)
                putInt(2835)
                putInt(2835)
                putInt(0)
                putInt(0)
            }

            val pixels = IntArray(w)
            val rowBytes = ByteArray(rowStride)
            BufferedOutputStream(FileOutputStream(outFile), 32 * 1024).use { bos ->
                bos.write(header.array())
                // BMP stores pixel rows bottom-to-top
                for (y in h - 1 downTo 0) {
                    argb.getPixels(pixels, 0, w, 0, y, w, 1)
                    var outIdx = 0
                    for (x in 0 until w) {
                        val p = pixels[x]
                        rowBytes[outIdx++] = (p and 0xFF).toByte()         // B
                        rowBytes[outIdx++] = ((p ushr 8) and 0xFF).toByte() // G
                        rowBytes[outIdx++] = ((p ushr 16) and 0xFF).toByte() // R
                    }
                    while (outIdx < rowStride) {
                        rowBytes[outIdx++] = 0
                    }
                    bos.write(rowBytes)
                }
            }
        } finally {
            if (argb !== bitmap) argb.recycle()
        }
    }

    private suspend fun convertImageToPdf(
        src: File,
        outFile: File,
        onProgress: (Float, String) -> Unit
    ) {
        onProgress(0.30f, "Decoding full-clarity image...")
        val bmp = decodeBitmapCrisp(src, maxEdgePx = 3200)
        try {
            onProgress(0.70f, "Creating A4 PDF page...")
            val doc = PdfDocument()
            try {
                val portrait = bmp.height >= bmp.width
                val pageW = if (portrait) 1240 else 1754
                val pageH = if (portrait) 1754 else 1240
                val margin = 36f
                val pageInfo = PdfDocument.PageInfo.Builder(pageW, pageH, 1).create()
                val page = doc.startPage(pageInfo)
                page.canvas.drawColor(Color.WHITE)

                val availW = pageW - margin * 2f
                val availH = pageH - margin * 2f
                val scale = minOf(availW / bmp.width.toFloat(), availH / bmp.height.toFloat())
                val drawW = bmp.width * scale
                val drawH = bmp.height * scale
                val left = (pageW - drawW) / 2f
                val top = (pageH - drawH) / 2f
                val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
                page.canvas.drawBitmap(bmp, null, RectF(left, top, left + drawW, top + drawH), paint)
                doc.finishPage(page)

                FileOutputStream(outFile).use { fos -> doc.writeTo(fos) }
            } finally {
                doc.close()
            }
        } finally {
            bmp.recycle()
        }
    }

    private suspend fun extractOcrFromImageFile(
        src: File,
        onProgress: (Float, String) -> Unit
    ): String {
        onProgress(0.30f, "Preparing image for on-device OCR...")
        val bmp = decodeBitmapCrisp(src, maxEdgePx = 2400)
        return try {
            onProgress(0.65f, "Recognizing text offline with ML Kit...")
            val text = runMlKitOcr(bmp)
            text.ifBlank { "No readable text detected in this image." }
        } finally {
            bmp.recycle()
        }
    }

    private suspend fun convertPdfPageOneToImage(
        src: File,
        target: UniTargetFormat,
        outFile: File,
        onProgress: (Float, String) -> Unit
    ) {
        onProgress(0.35f, "Rendering PDF page 1...")
        ParcelFileDescriptor.open(src, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
            PdfRenderer(pfd).use { renderer ->
                require(renderer.pageCount > 0) { "PDF has no pages." }
                renderer.openPage(0).use { page ->
                    val targetW = 1800
                    val ratio = page.height.toFloat() / max(1, page.width).toFloat()
                    val targetH = (targetW * ratio).roundToInt().coerceIn(320, 2800)
                    val bmp = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
                    try {
                        bmp.eraseColor(Color.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        onProgress(0.80f, "Saving ${target.shortLabel}...")
                        val fmt = if (target == UniTargetFormat.JPG) Bitmap.CompressFormat.JPEG else Bitmap.CompressFormat.PNG
                        val q = if (target == UniTargetFormat.JPG) 94 else 100
                        FileOutputStream(outFile).use { fos -> bmp.compress(fmt, q, fos) }
                    } finally {
                        bmp.recycle()
                    }
                }
            }
        }
    }

    private suspend fun convertPdfAllPagesToZip(
        src: File,
        baseName: String,
        outFile: File,
        onProgress: (Float, String) -> Unit
    ): Int {
        ParcelFileDescriptor.open(src, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
            PdfRenderer(pfd).use { renderer ->
                val count = renderer.pageCount
                require(count > 0) { "PDF has no pages." }
                ZipOutputStream(BufferedOutputStream(FileOutputStream(outFile))).use { zip ->
                    for (i in 0 until count) {
                        withContext(Dispatchers.IO) { ensureActive() }
                        val p = 0.12f + 0.84f * ((i + 1).toFloat() / count.toFloat())
                        onProgress(p, "Exporting page ${i + 1} of $count...")
                        renderer.openPage(i).use { page ->
                            val targetW = 1440
                            val ratio = page.height.toFloat() / max(1, page.width).toFloat()
                            val targetH = (targetW * ratio).roundToInt().coerceIn(280, 2200)
                            val bmp = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
                            try {
                                bmp.eraseColor(Color.WHITE)
                                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                val entryName = "${baseName}_page_${(i + 1).toString().padStart(3, '0')}.png"
                                zip.putNextEntry(ZipEntry(entryName))
                                bmp.compress(Bitmap.CompressFormat.PNG, 100, zip)
                                zip.closeEntry()
                            } finally {
                                bmp.recycle()
                            }
                        }
                    }
                }
                return count
            }
        }
    }

    private suspend fun extractTextFromPdf(
        src: File,
        onProgress: (Float, String) -> Unit
    ): String {
        onProgress(0.25f, "Extracting embedded PDF text...")
        PDFBoxResourceLoader.init(appContext)
        val embedded = runCatching {
            PDDocument.load(src, MemoryUsageSetting.setupTempFileOnly()).use { doc ->
                PDFTextStripper().apply {
                    startPage = 1
                    endPage = minOf(doc.numberOfPages, 60)
                }.getText(doc).trim()
            }
        }.getOrDefault("")

        if (embedded.length >= 24) {
            onProgress(0.90f, "Formatting extracted text...")
            return embedded
        }

        // Scanned PDF fallback: offline ML Kit OCR up to 12 pages
        onProgress(0.45f, "Scanned PDF detected — running offline OCR...")
        val sb = StringBuilder()
        ParcelFileDescriptor.open(src, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
            PdfRenderer(pfd).use { renderer ->
                val limit = minOf(renderer.pageCount, 12)
                for (i in 0 until limit) {
                    onProgress(0.45f + 0.48f * ((i + 1).toFloat() / max(1, limit)), "OCR page ${i + 1} of $limit...")
                    renderer.openPage(i).use { page ->
                        val w = 1400
                        val ratio = page.height.toFloat() / max(1, page.width).toFloat()
                        val h = (w * ratio).roundToInt().coerceIn(300, 2100)
                        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                        try {
                            bmp.eraseColor(Color.WHITE)
                            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            val pageText = runMlKitOcr(bmp)
                            if (pageText.isNotBlank()) {
                                if (sb.isNotEmpty()) sb.append("\n\n--- Page ${i + 1} ---\n\n")
                                sb.append(pageText)
                            }
                        } finally {
                            bmp.recycle()
                        }
                    }
                }
            }
        }
        return sb.toString().trim().ifBlank { "No extractable or OCR-readable text found in this PDF." }
    }

    private fun convertTextToPdf(
        rawText: String,
        outFile: File,
        onProgress: (Float, String) -> Unit
    ): Int {
        onProgress(0.45f, "Laying out clean A4 PDF pages...")
        val pageWidth = 595
        val pageHeight = 842
        val margin = 44f
        val maxLineWidth = pageWidth - margin * 2f

        val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 11f
            typeface = Typeface.MONOSPACE
        }
        val lineHeight = textPaint.fontSpacing + 2f

        val wrappedLines = mutableListOf<String>()
        rawText.replace("\r\n", "\n").lines().forEach { paragraph ->
            if (paragraph.isEmpty()) {
                wrappedLines.add("")
            } else {
                var remaining = paragraph
                while (remaining.isNotEmpty()) {
                    val count = textPaint.breakText(remaining, true, maxLineWidth, null).coerceAtLeast(1)
                    wrappedLines.add(remaining.substring(0, count))
                    remaining = remaining.substring(count)
                }
            }
        }
        if (wrappedLines.isEmpty()) wrappedLines.add("")

        val linesPerPage = ((pageHeight - margin * 2f) / lineHeight).toInt().coerceAtLeast(1)
        val chunks = wrappedLines.chunked(linesPerPage)

        val doc = PdfDocument()
        try {
            chunks.forEachIndexed { idx, lines ->
                val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, idx + 1).create()
                val page = doc.startPage(pageInfo)
                page.canvas.drawColor(Color.WHITE)
                var y = margin + textPaint.textSize
                lines.forEach { line ->
                    page.canvas.drawText(line, margin, y, textPaint)
                    y += lineHeight
                }
                doc.finishPage(page)
            }
            onProgress(0.85f, "Writing PDF...")
            FileOutputStream(outFile).use { fos -> doc.writeTo(fos) }
        } finally {
            doc.close()
        }
        return chunks.size
    }

    private suspend fun runMlKitOcr(bitmap: Bitmap): String = suspendCancellableCoroutine { cont ->
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        val image = InputImage.fromBitmap(bitmap, 0)
        recognizer.process(image)
            .addOnSuccessListener { result ->
                recognizer.close()
                if (cont.isActive) cont.resume(result.text.trim())
            }
            .addOnFailureListener { e ->
                recognizer.close()
                if (cont.isActive) cont.resumeWithException(e)
            }
    }

    private fun readUtf8FileLimited(file: File, maxBytes: Int = 6_000_000): String {
        val len = file.length().coerceAtMost(maxBytes.toLong()).toInt()
        val buf = ByteArray(len)
        file.inputStream().use { ins ->
            var offset = 0
            while (offset < len) {
                val read = ins.read(buf, offset, len - offset)
                if (read <= 0) break
                offset += read
            }
            return String(buf, 0, offset, Charsets.UTF_8)
        }
    }

    private fun sanitizeBaseName(raw: String): String =
        raw.replace(Regex("[^A-Za-z0-9._-]"), "_").trim('_').ifBlank { "Paperly_File" }

    private fun uniqueOutputFile(name: String): File {
        val dir = recentStore.outputDir
        val candidate = File(dir, name)
        if (!candidate.exists()) return candidate
        val stem = name.substringBeforeLast('.')
        val ext = name.substringAfterLast('.', "")
        val suffix = System.currentTimeMillis().toString().takeLast(5)
        return File(dir, if (ext.isBlank()) "${stem}_$suffix" else "${stem}_$suffix.$ext")
    }

    private fun cleanupStaleTempFiles() {
        runCatching {
            val cutoff = System.currentTimeMillis() - 600_000L
            tempDir.listFiles()?.forEach { f ->
                if (f.lastModified() < cutoff) f.delete()
            }
        }
    }

    companion object {
        const val MAX_INPUT_BYTES: Long = 50L * 1024L * 1024L
    }
}
