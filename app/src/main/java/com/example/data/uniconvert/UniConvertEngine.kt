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
import android.util.LruCache
import androidx.core.content.FileProvider
import androidx.exifinterface.media.ExifInterface
import com.example.security.SecurityGuard
import com.example.security.SecurityUtils
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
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

    private val pdfPreviewCache: LruCache<String, Bitmap> by lazy {
        val maxMemoryKb = (Runtime.getRuntime().maxMemory() / 1024L).toInt()
        val cacheSizeKb = (maxMemoryKb / 8).coerceIn(12_288, 49_152)
        object : LruCache<String, Bitmap>(cacheSizeKb) {
            override fun sizeOf(key: String, value: Bitmap): Int {
                return (value.allocationByteCount / 1024).coerceAtLeast(1)
            }
        }
    }

    suspend fun inspectPickedUri(uri: Uri): UniPickedFile = withContext(Dispatchers.IO) {
        if (!SecurityGuard.isSafeIncomingUri(uri, appContext)) {
            throw IllegalArgumentException("Unsupported or inaccessible file source.")
        }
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
        val baseName = sanitizeBaseName(picked.displayName.substringBeforeLast('.').ifBlank { "Paperly_Converted" })
        val outFile = uniqueOutputFile("${baseName}_to_${target.ext.lowercase()}.${target.ext}")
        try {
            if (tempFile.length() > MAX_INPUT_BYTES) {
                throw IllegalArgumentException("File exceeds the 50 MB limit.")
            }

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
                picked.detectedFormat == UniSourceFormat.PDF && target == UniTargetFormat.CSV -> {
                    val extracted = extractTextFromPdf(tempFile, onProgress)
                    onProgress(0.85f, "Building CSV table...")
                    val csv = withContext(Dispatchers.Default) {
                        val rows = UniConvertStructuredParser.textToTabularRows(extracted)
                        UniConvertStructuredParser.rowsToCsv(rows)
                    }
                    outFile.writeText(csv, Charsets.UTF_8)
                    previewText = csv.take(1_200)
                }
                picked.detectedFormat == UniSourceFormat.PDF && target == UniTargetFormat.XLSX -> {
                    val extracted = extractTextFromPdf(tempFile, onProgress)
                    onProgress(0.85f, "Creating Excel workbook (.xlsx)...")
                    val rows = withContext(Dispatchers.Default) {
                        UniConvertStructuredParser.textToTabularRows(extracted)
                    }
                    UniConvertOfficeCodec.writeXlsx(rows, outFile)
                    previewText = UniConvertStructuredParser.rowsToAlignedText(rows).take(1_200)
                }
                picked.detectedFormat == UniSourceFormat.PDF && target == UniTargetFormat.DOCX -> {
                    val paragraphs = extractPerPageParagraphsFromPdf(tempFile, onProgress)
                    onProgress(0.88f, "Building Word document (.docx)...")
                    UniConvertOfficeCodec.writeDocx(paragraphs, baseName, outFile)
                    previewText = paragraphs.joinToString("\n").take(1_200)
                }
                picked.detectedFormat == UniSourceFormat.PDF && target == UniTargetFormat.PPTX -> {
                    resultPageCount = convertPdfToPptx(tempFile, outFile, onProgress)
                    previewText = "PowerPoint deck with $resultPageCount slide(s) ready to share or save."
                }
                picked.detectedFormat in setOf(UniSourceFormat.XLSX, UniSourceFormat.XLS, UniSourceFormat.CSV) -> {
                    onProgress(0.30f, "Reading ${picked.detectedFormat.badge} rows...")
                    val rows = when (picked.detectedFormat) {
                        UniSourceFormat.XLSX -> UniConvertOfficeCodec.readXlsxRows(tempFile)
                        UniSourceFormat.XLS -> UniConvertOfficeCodec.readLegacyXlsRows(tempFile)
                        UniSourceFormat.CSV -> withContext(Dispatchers.Default) {
                            UniConvertStructuredParser.parseCsv(readUtf8FileLimited(tempFile))
                        }
                        else -> emptyList()
                    }
                    require(rows.isNotEmpty()) { "No spreadsheet rows found in ${picked.displayName}." }
                    onProgress(0.70f, "Writing ${target.shortLabel}...")
                    when (target) {
                        UniTargetFormat.XLSX -> {
                            UniConvertOfficeCodec.writeXlsx(rows, outFile)
                            previewText = UniConvertStructuredParser.rowsToAlignedText(rows).take(1_200)
                        }
                        UniTargetFormat.CSV -> {
                            val csv = withContext(Dispatchers.Default) { UniConvertStructuredParser.rowsToCsv(rows) }
                            outFile.writeText(csv, Charsets.UTF_8)
                            previewText = csv.take(1_200)
                        }
                        UniTargetFormat.PDF -> {
                            resultPageCount = convertTableRowsToPdf(rows, baseName, outFile, onProgress)
                            previewText = UniConvertStructuredParser.rowsToAlignedText(rows).take(800)
                        }
                        UniTargetFormat.JSON -> {
                            val json = withContext(Dispatchers.Default) { UniConvertStructuredParser.tabularRowsToJson(rows) }
                            outFile.writeText(json, Charsets.UTF_8)
                            previewText = json.take(1_200)
                        }
                        UniTargetFormat.XML -> {
                            val xml = withContext(Dispatchers.Default) { UniConvertStructuredParser.tabularRowsToXml(rows) }
                            outFile.writeText(xml, Charsets.UTF_8)
                            previewText = SecurityUtils.sanitizeMarkupPreview(xml, maxChars = 1_200)
                        }
                        UniTargetFormat.TXT -> {
                            val txt = withContext(Dispatchers.Default) { UniConvertStructuredParser.rowsToAlignedText(rows) }
                            outFile.writeText(txt, Charsets.UTF_8)
                            previewText = txt.take(1_200)
                        }
                        else -> throw IllegalArgumentException(
                            "Conversion from ${picked.detectedFormat.label} to ${target.label} is not supported."
                        )
                    }
                }
                picked.detectedFormat in setOf(UniSourceFormat.JSON, UniSourceFormat.XML) && target == UniTargetFormat.XLSX -> {
                    onProgress(0.35f, "Mapping ${picked.detectedFormat.badge} to spreadsheet rows...")
                    val raw = readUtf8FileLimited(tempFile)
                    val rows = withContext(Dispatchers.Default) {
                        if (picked.detectedFormat == UniSourceFormat.JSON) {
                            UniConvertStructuredParser.jsonToTabularRows(raw)
                        } else {
                            UniConvertStructuredParser.xmlToTabularRows(raw)
                        }
                    }
                    onProgress(0.80f, "Writing Excel workbook (.xlsx)...")
                    UniConvertOfficeCodec.writeXlsx(rows, outFile)
                    previewText = UniConvertStructuredParser.rowsToAlignedText(rows).take(1_200)
                }
                picked.detectedFormat in setOf(
                    UniSourceFormat.DOCX,
                    UniSourceFormat.PPTX,
                    UniSourceFormat.TXT,
                    UniSourceFormat.MD,
                    UniSourceFormat.HTML
                ) -> {
                    onProgress(0.30f, "Extracting ${picked.detectedFormat.badge} content...")
                    val paragraphs: List<String> = when (picked.detectedFormat) {
                        UniSourceFormat.DOCX -> UniConvertOfficeCodec.readDocxParagraphs(tempFile)
                        UniSourceFormat.PPTX -> UniConvertOfficeCodec.readPptxSlideTexts(tempFile).flatMap { (slideNum, lines) ->
                            buildList {
                                add("--- Slide $slideNum ---")
                                if (lines.isEmpty()) add("(Visual slide)") else addAll(lines)
                            }
                        }
                        UniSourceFormat.HTML -> {
                            val rawHtml = readUtf8FileLimited(tempFile)
                            UniConvertOfficeCodec.stripHtmlTags(rawHtml).lines()
                        }
                        UniSourceFormat.MD, UniSourceFormat.TXT -> {
                            readUtf8FileLimited(tempFile).replace("\r\n", "\n").lines()
                        }
                        else -> emptyList()
                    }
                    onProgress(0.70f, "Generating ${target.shortLabel}...")
                    when (target) {
                        UniTargetFormat.PDF -> {
                            val cleanLines = if (picked.detectedFormat == UniSourceFormat.MD) {
                                UniConvertOfficeCodec.stripMarkdownToPlainText(paragraphs.joinToString("\n")).lines()
                            } else paragraphs
                            resultPageCount = convertDocumentParagraphsToPdf(cleanLines, baseName, outFile, onProgress)
                            previewText = cleanLines.joinToString("\n").take(800)
                        }
                        UniTargetFormat.DOCX -> {
                            val cleanLines = if (picked.detectedFormat == UniSourceFormat.MD) {
                                UniConvertOfficeCodec.stripMarkdownToPlainText(paragraphs.joinToString("\n")).lines()
                            } else paragraphs
                            UniConvertOfficeCodec.writeDocx(cleanLines, baseName, outFile)
                            previewText = cleanLines.joinToString("\n").take(1_200)
                        }
                        UniTargetFormat.HTML -> {
                            val html = UniConvertOfficeCodec.textOrParagraphsToHtml(paragraphs, baseName)
                            outFile.writeText(html, Charsets.UTF_8)
                            previewText = paragraphs.joinToString("\n").take(1_200)
                        }
                        UniTargetFormat.TXT -> {
                            val plain = if (picked.detectedFormat == UniSourceFormat.MD) {
                                UniConvertOfficeCodec.stripMarkdownToPlainText(paragraphs.joinToString("\n"))
                            } else {
                                paragraphs.joinToString("\n")
                            }
                            outFile.writeText(plain, Charsets.UTF_8)
                            previewText = plain.take(1_200)
                        }
                        UniTargetFormat.JSON, UniTargetFormat.CSV, UniTargetFormat.XML -> {
                            val converted = withContext(Dispatchers.Default) {
                                UniConvertStructuredParser.convertStructured(
                                    inputText = paragraphs.joinToString("\n"),
                                    source = UniSourceFormat.TXT,
                                    target = target
                                )
                            }
                            outFile.writeText(converted, Charsets.UTF_8)
                            previewText = if (target == UniTargetFormat.XML) {
                                SecurityUtils.sanitizeMarkupPreview(converted, maxChars = 1_200)
                            } else {
                                converted.take(1_200)
                            }
                        }
                        else -> throw IllegalArgumentException(
                            "Conversion from ${picked.detectedFormat.label} to ${target.label} is not supported."
                        )
                    }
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
                    previewText = if (target == UniTargetFormat.XML) {
                        SecurityUtils.sanitizeMarkupPreview(convertedText, maxChars = 1_200)
                    } else {
                        convertedText.take(1_200)
                    }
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
        } catch (t: Throwable) {
            runCatching { outFile.delete() }
            throw t
        } finally {
            tempFile.delete()
            cleanupStaleTempFiles()
        }
    }

    suspend fun saveFileToUri(sourceFilePath: String, destinationUri: Uri) = withContext(Dispatchers.IO) {
        val src = File(sourceFilePath).canonicalFile
        val allowedDir = recentStore.outputDir.canonicalFile
        require(src.path.startsWith(allowedDir.path + File.separator) && src.exists() && src.isFile) {
            "Converted file is no longer available."
        }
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
        val raw = readUtf8FileLimited(f, maxBytes = 256_000)
        SecurityUtils.sanitizeMarkupPreview(raw, maxChars = maxChars)
    }

    suspend fun readConvertedTextPreview(
        filePath: String,
        target: UniTargetFormat,
        maxChars: Int = 8_000
    ): String = withContext(Dispatchers.IO) {
        val f = File(filePath)
        if (!f.exists()) return@withContext ""
        val text = runCatching {
            when (target) {
                UniTargetFormat.TXT,
                UniTargetFormat.JSON,
                UniTargetFormat.CSV -> readUtf8FileLimited(f, maxBytes = 256_000)
                UniTargetFormat.XML -> SecurityUtils.sanitizeMarkupPreview(
                    readUtf8FileLimited(f, maxBytes = 256_000),
                    maxChars = maxChars
                )
                UniTargetFormat.HTML -> SecurityUtils.sanitizeMarkupPreview(
                    UniConvertOfficeCodec.stripHtmlTags(
                        SecurityUtils.sanitizeMarkupPreview(readUtf8FileLimited(f, maxBytes = 256_000), maxChars = 256_000)
                    ),
                    maxChars = maxChars
                )
                UniTargetFormat.XLSX -> UniConvertStructuredParser.rowsToAlignedText(
                    UniConvertOfficeCodec.readXlsxRows(f)
                )
                UniTargetFormat.DOCX -> UniConvertOfficeCodec.readDocxParagraphs(f).joinToString("\n\n")
                UniTargetFormat.PPTX -> ZipFile(f).use { zip ->
                    val slides = zip.entries().asSequence()
                        .take(SecurityUtils.MAX_ZIP_ENTRIES_SCAN)
                        .onEach { SecurityUtils.validateZipEntryName(it.name) }
                        .filter { it.name.startsWith("ppt/slides/slide") && it.name.endsWith(".xml") }
                        .count()
                    "PowerPoint Deck (.pptx)\n$slides slide(s) packaged and ready to open in PowerPoint, Google Slides, or WPS."
                }
                UniTargetFormat.ZIP_PNG -> ZipFile(f).use { zip ->
                    val entries = zip.entries().asSequence()
                        .take(SecurityUtils.MAX_ZIP_ENTRIES_SCAN)
                        .onEach { SecurityUtils.validateZipEntryName(it.name) }
                        .map { "${it.name} (${it.size.coerceAtLeast(0L)} B)" }
                        .toList()
                    "ZIP Archive (${entries.size} files):\n\n" + entries.joinToString("\n")
                }
                else -> ""
            }
        }.getOrDefault("")
        if (text.length > maxChars) text.take(maxChars) + "\n\n… (truncated preview)" else text
    }

    suspend fun renderPdfPreviewPage(filePath: String, pageIndex: Int = 0): Bitmap? = withContext(Dispatchers.IO) {
        val f = File(filePath)
        if (!f.exists()) return@withContext null
        val cacheKey = "${f.absolutePath}|${f.lastModified()}|$pageIndex"
        pdfPreviewCache.get(cacheKey)?.takeIf { !it.isRecycled }?.let { return@withContext it }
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
                        try {
                            bmp.eraseColor(Color.WHITE)
                            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            pdfPreviewCache.put(cacheKey, bmp)
                            bmp
                        } catch (t: Throwable) {
                            if (!bmp.isRecycled) bmp.recycle()
                            throw t
                        }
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
        if (!SecurityGuard.isSafeIncomingUri(uri, appContext)) {
            throw IllegalArgumentException("Unsupported or inaccessible file source.")
        }
        val ext = SecurityUtils.sanitizeFileName(nameHint).substringAfterLast('.', "tmp")
            .take(8)
            .filter { it.isLetterOrDigit() }
        val tmp = File(tempDir, "uc_in_${UUID.randomUUID()}.${ext.ifBlank { "bin" }}")
        val input = appContext.contentResolver.openInputStream(uri)
            ?: throw IllegalStateException("Unable to read selected file.")
        try {
            input.use { ins ->
                FileOutputStream(tmp).use { out ->
                    SecurityUtils.copyStreamWithLimit(ins, out, MAX_INPUT_BYTES)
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
        val ext = fileName.substringAfterLast('.', "").lowercase()

        if (UniConvertStructuredParser.isZipSignature(slice)) {
            UniConvertOfficeCodec.detectOoxmlZipFormat(file)?.let { return it }
            return when (ext) {
                "xlsx" -> UniSourceFormat.XLSX
                "docx" -> UniSourceFormat.DOCX
                "pptx" -> UniSourceFormat.PPTX
                else -> throw IllegalArgumentException(
                    "Unsupported ZIP archive. Pick an Office file (.xlsx, .docx, .pptx), PDF, Image, or Text/Data file."
                )
            }
        }

        if (UniConvertStructuredParser.isOle2Signature(slice)) {
            return when (ext) {
                "doc" -> throw IllegalArgumentException("Legacy binary .doc files are not supported. Save as .docx or .pdf first.")
                "ppt" -> throw IllegalArgumentException("Legacy binary .ppt files are not supported. Save as .pptx or .pdf first.")
                else -> UniSourceFormat.XLS
            }
        }

        UniConvertStructuredParser.detectMagicBytes(slice, fileName)?.let { return it }

        if (UniConvertStructuredParser.isMostlyBinary(slice)) {
            throw IllegalArgumentException(
                "Unsupported binary file. Pick a PDF, Excel (.xlsx/.xls/.csv), Word (.docx), PowerPoint (.pptx), Image, or Text/Data file."
            )
        }

        val sample = readUtf8FileLimited(file, maxBytes = 256_000)
        return UniConvertStructuredParser.detectTextFormat(sample, fileName)
    }

    private fun readPdfPageCount(file: File): Int {
        return try {
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer -> renderer.pageCount }
            }
        } catch (_: SecurityException) {
            throw IllegalArgumentException("This PDF is password-protected. Please unlock it first.")
        } catch (_: IOException) {
            throw IllegalArgumentException("This PDF appears corrupted or unreadable.")
        } catch (t: Throwable) {
            throw IllegalArgumentException("This PDF appears corrupted or password-protected.", t)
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
        try {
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
        } catch (_: SecurityException) {
            throw IllegalArgumentException("This PDF is password-protected. Please unlock it first.")
        } catch (_: IOException) {
            throw IllegalArgumentException("This PDF appears corrupted or unreadable.")
        }
    }

    private suspend fun convertPdfAllPagesToZip(
        src: File,
        baseName: String,
        outFile: File,
        onProgress: (Float, String) -> Unit
    ): Int {
        try {
            ParcelFileDescriptor.open(src, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    val count = renderer.pageCount
                    require(count > 0) { "PDF has no pages." }
                    ZipOutputStream(BufferedOutputStream(FileOutputStream(outFile))).use { zip ->
                        for (i in 0 until count) {
                            currentCoroutineContext().ensureActive()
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
                                    SecurityUtils.validateZipEntryName(entryName)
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
        } catch (_: SecurityException) {
            throw IllegalArgumentException("This PDF is password-protected. Please unlock it first.")
        } catch (_: IOException) {
            throw IllegalArgumentException("This PDF appears corrupted or unreadable.")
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
        try {
            ParcelFileDescriptor.open(src, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    val limit = minOf(renderer.pageCount, 12)
                    for (i in 0 until limit) {
                        currentCoroutineContext().ensureActive()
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
        } catch (_: SecurityException) {
            throw IllegalArgumentException("This PDF is password-protected. Please unlock it first.")
        } catch (_: IOException) {
            throw IllegalArgumentException("This PDF appears corrupted or unreadable.")
        }
        return sb.toString().trim().ifBlank { "No extractable or OCR-readable text found in this PDF." }
    }

    private suspend fun extractPerPageParagraphsFromPdf(
        src: File,
        onProgress: (Float, String) -> Unit
    ): List<String> {
        onProgress(0.25f, "Extracting PDF pages for Word...")
        PDFBoxResourceLoader.init(appContext)
        val embeddedParagraphs = mutableListOf<String>()
        runCatching {
            PDDocument.load(src, MemoryUsageSetting.setupTempFileOnly()).use { doc ->
                val pageCount = minOf(doc.numberOfPages, 60)
                val stripper = PDFTextStripper()
                for (p in 1..pageCount) {
                    currentCoroutineContext().ensureActive()
                    stripper.startPage = p
                    stripper.endPage = p
                    val pageText = stripper.getText(doc).trim()
                    if (pageText.isNotBlank()) {
                        embeddedParagraphs.add("--- Page $p ---")
                        pageText.replace("\r\n", "\n").lines()
                            .map { it.trimEnd() }
                            .filter { it.isNotBlank() }
                            .forEach { embeddedParagraphs.add(it) }
                    }
                }
            }
        }
        if (embeddedParagraphs.size >= 2) {
            return embeddedParagraphs
        }

        // Scanned PDF fallback via offline ML Kit OCR
        onProgress(0.45f, "Scanned PDF detected — running offline OCR...")
        val ocrParagraphs = mutableListOf<String>()
        try {
            ParcelFileDescriptor.open(src, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    val limit = minOf(renderer.pageCount, 12)
                    for (i in 0 until limit) {
                        currentCoroutineContext().ensureActive()
                        onProgress(
                            0.45f + 0.40f * ((i + 1).toFloat() / max(1, limit)),
                            "OCR page ${i + 1} of $limit..."
                        )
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
                                    ocrParagraphs.add("--- Page ${i + 1} ---")
                                    pageText.lines().filter { it.isNotBlank() }.forEach { ocrParagraphs.add(it) }
                                }
                            } finally {
                                bmp.recycle()
                            }
                        }
                    }
                }
            }
        } catch (_: SecurityException) {
            throw IllegalArgumentException("This PDF is password-protected. Please unlock it first.")
        } catch (_: IOException) {
            throw IllegalArgumentException("This PDF appears corrupted or unreadable.")
        }
        return ocrParagraphs.ifEmpty { listOf("No extractable text found in this PDF.") }
    }

    private suspend fun convertPdfToPptx(
        src: File,
        outFile: File,
        onProgress: (Float, String) -> Unit
    ): Int {
        val slides = mutableListOf<UniConvertOfficeCodec.SlideImageInput>()
        try {
            ParcelFileDescriptor.open(src, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    val count = renderer.pageCount.coerceAtMost(30)
                    require(count > 0) { "PDF has no pages." }
                    for (i in 0 until count) {
                        currentCoroutineContext().ensureActive()
                        onProgress(
                            0.15f + 0.65f * ((i + 1).toFloat() / count.toFloat()),
                            "Rendering slide ${i + 1} of $count..."
                        )
                        renderer.openPage(i).use { page ->
                            val targetW = 1280
                            val ratio = page.height.toFloat() / max(1, page.width).toFloat()
                            val targetH = (targetW * ratio).roundToInt().coerceIn(300, 1920)
                            val bmp = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
                            try {
                                bmp.eraseColor(Color.WHITE)
                                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                val baos = ByteArrayOutputStream(64 * 1024)
                                bmp.compress(Bitmap.CompressFormat.PNG, 92, baos)
                                slides.add(
                                    UniConvertOfficeCodec.SlideImageInput(
                                        pngBytes = baos.toByteArray(),
                                        widthPx = targetW,
                                        heightPx = targetH
                                    )
                                )
                            } finally {
                                bmp.recycle()
                            }
                        }
                    }
                }
            }
        } catch (_: SecurityException) {
            throw IllegalArgumentException("This PDF is password-protected. Please unlock it first.")
        } catch (_: IOException) {
            throw IllegalArgumentException("This PDF appears corrupted or unreadable.")
        }
        onProgress(0.88f, "Packaging PowerPoint deck (.pptx)...")
        UniConvertOfficeCodec.writePptxFromSlideImages(slides, outFile)
        return slides.size
    }

    private fun convertTableRowsToPdf(
        rows: List<List<String>>,
        title: String,
        outFile: File,
        onProgress: (Float, String) -> Unit
    ): Int {
        onProgress(0.45f, "Formatting clean spreadsheet PDF...")
        val maxCols = (rows.maxOfOrNull { it.size } ?: 1).coerceIn(1, 12)
        val landscape = maxCols > 4
        val pageWidth = if (landscape) 842 else 595
        val pageHeight = if (landscape) 595 else 842
        val margin = 32f
        val tableWidth = pageWidth - margin * 2f
        val colWidth = tableWidth / maxCols.toFloat()
        val rowHeight = 24f

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 13f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val headerBgPaint = Paint().apply {
            color = Color.parseColor("#EEF2FF")
            style = Paint.Style.FILL
        }
        val zebraBgPaint = Paint().apply {
            color = Color.parseColor("#F8FAFC")
            style = Paint.Style.FILL
        }
        val borderPaint = Paint().apply {
            color = Color.parseColor("#CBD5E1")
            style = Paint.Style.STROKE
            strokeWidth = 0.8f
        }
        val headerTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E1B4B")
            textSize = 9.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val cellTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E293B")
            textSize = 9f
            typeface = Typeface.SANS_SERIF
        }
        val footerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#64748B")
            textSize = 8.5f
        }

        val cappedRows = rows.take(2500)
        val headerRow = cappedRows.firstOrNull().orEmpty()
        val bodyRows = if (cappedRows.size > 1) cappedRows.drop(1) else emptyList()

        val firstPageBodyStart = margin + 46f
        val bodyRowsPerPage = ((pageHeight - margin - 24f - firstPageBodyStart) / rowHeight).toInt().coerceAtLeast(1)
        val chunks = if (bodyRows.isEmpty()) listOf(emptyList()) else bodyRows.chunked(bodyRowsPerPage)

        val doc = PdfDocument()
        try {
            chunks.forEachIndexed { pageIdx, pageBodyRows ->
                val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageIdx + 1).create()
                val page = doc.startPage(pageInfo)
                val canvas = page.canvas
                canvas.drawColor(Color.WHITE)

                // Title
                canvas.drawText(title.take(64), margin, margin + 12f, titlePaint)
                var y = margin + 22f

                // Header Row on every page
                drawTableRowPdf(
                    canvas = canvas,
                    cells = headerRow,
                    colCount = maxCols,
                    xStart = margin,
                    yTop = y,
                    colWidth = colWidth,
                    rowHeight = rowHeight,
                    bgPaint = headerBgPaint,
                    borderPaint = borderPaint,
                    textPaint = headerTextPaint
                )
                y += rowHeight

                pageBodyRows.forEachIndexed { rIdx, row ->
                    val bg = if (rIdx % 2 == 1) zebraBgPaint else null
                    drawTableRowPdf(
                        canvas = canvas,
                        cells = row,
                        colCount = maxCols,
                        xStart = margin,
                        yTop = y,
                        colWidth = colWidth,
                        rowHeight = rowHeight,
                        bgPaint = bg,
                        borderPaint = borderPaint,
                        textPaint = cellTextPaint
                    )
                    y += rowHeight
                }

                canvas.drawText(
                    "Page ${pageIdx + 1} of ${chunks.size}",
                    margin,
                    pageHeight - margin / 2f,
                    footerPaint
                )
                doc.finishPage(page)
            }
            onProgress(0.85f, "Writing PDF...")
            FileOutputStream(outFile).use { fos -> doc.writeTo(fos) }
        } finally {
            doc.close()
        }
        return chunks.size
    }

    private fun drawTableRowPdf(
        canvas: Canvas,
        cells: List<String>,
        colCount: Int,
        xStart: Float,
        yTop: Float,
        colWidth: Float,
        rowHeight: Float,
        bgPaint: Paint?,
        borderPaint: Paint,
        textPaint: TextPaint
    ) {
        val totalW = colWidth * colCount
        if (bgPaint != null) {
            canvas.drawRect(xStart, yTop, xStart + totalW, yTop + rowHeight, bgPaint)
        }
        val padX = 5f
        val maxTextW = (colWidth - padX * 2f).coerceAtLeast(10f)
        val textY = yTop + (rowHeight / 2f) - ((textPaint.descent() + textPaint.ascent()) / 2f)
        for (c in 0 until colCount) {
            val left = xStart + c * colWidth
            canvas.drawRect(left, yTop, left + colWidth, yTop + rowHeight, borderPaint)
            val raw = cells.getOrNull(c)?.replace('\n', ' ')?.trim().orEmpty()
            if (raw.isNotEmpty()) {
                val count = textPaint.breakText(raw, true, maxTextW, null)
                val drawn = if (count < raw.length && count >= 2) {
                    raw.substring(0, count - 1) + "…"
                } else {
                    raw.substring(0, count)
                }
                canvas.drawText(drawn, left + padX, textY, textPaint)
            }
        }
    }

    private fun convertDocumentParagraphsToPdf(
        paragraphs: List<String>,
        title: String,
        outFile: File,
        onProgress: (Float, String) -> Unit
    ): Int {
        onProgress(0.45f, "Laying out clean A4 PDF pages...")
        val pageWidth = 595
        val pageHeight = 842
        val margin = 44f
        val maxLineWidth = pageWidth - margin * 2f

        val headingPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 14f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E293B")
            textSize = 11f
            typeface = Typeface.SANS_SERIF
        }
        val lineHeight = bodyPaint.fontSpacing + 3f

        data class StyledLine(val text: String, val isHeading: Boolean)
        val wrappedLines = mutableListOf<StyledLine>()
        if (title.isNotBlank()) {
            wrappedLines.add(StyledLine(title, isHeading = true))
            wrappedLines.add(StyledLine("", isHeading = false))
        }
        paragraphs.forEach { rawPara ->
            val trimmed = rawPara.trimEnd()
            if (trimmed.isEmpty()) {
                wrappedLines.add(StyledLine("", isHeading = false))
            } else {
                val isHeading = trimmed.startsWith("--- ") || trimmed.startsWith("# ")
                val display = trimmed.removePrefix("# ")
                val paint = if (isHeading) headingPaint else bodyPaint
                var remaining = display
                while (remaining.isNotEmpty()) {
                    val count = paint.breakText(remaining, true, maxLineWidth, null).coerceAtLeast(1)
                    wrappedLines.add(StyledLine(remaining.substring(0, count), isHeading))
                    remaining = remaining.substring(count)
                }
            }
        }
        if (wrappedLines.isEmpty()) wrappedLines.add(StyledLine("", isHeading = false))

        val linesPerPage = ((pageHeight - margin * 2f) / lineHeight).toInt().coerceAtLeast(1)
        val chunks = wrappedLines.chunked(linesPerPage)

        val doc = PdfDocument()
        try {
            chunks.forEachIndexed { idx, lines ->
                val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, idx + 1).create()
                val page = doc.startPage(pageInfo)
                page.canvas.drawColor(Color.WHITE)
                var y = margin + bodyPaint.textSize
                lines.forEach { line ->
                    val paint = if (line.isHeading) headingPaint else bodyPaint
                    page.canvas.drawText(line.text, margin, y, paint)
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
        SecurityUtils.sanitizeFileName(raw, fallback = "Paperly_File")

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
