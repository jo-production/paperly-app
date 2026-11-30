package com.example.data.uniconvert

enum class UniSourceFormat(
    val label: String,
    val badge: String,
    val isImage: Boolean,
    val isStructuredText: Boolean
) {
    PDF("PDF Document", "PDF", isImage = false, isStructuredText = false),
    JPG("JPG Image", "JPG", isImage = true, isStructuredText = false),
    PNG("PNG Image", "PNG", isImage = true, isStructuredText = false),
    WEBP("WEBP Image", "WEBP", isImage = true, isStructuredText = false),
    BMP("BMP Bitmap", "BMP", isImage = true, isStructuredText = false),
    HEIC("HEIC / HEIF", "HEIC", isImage = true, isStructuredText = false),
    JSON("JSON Data", "JSON", isImage = false, isStructuredText = true),
    XML("XML Data", "XML", isImage = false, isStructuredText = true),
    CSV("CSV Table", "CSV", isImage = false, isStructuredText = true),
    TXT("Plain Text", "TXT", isImage = false, isStructuredText = true)
}

enum class UniTargetFormat(
    val label: String,
    val shortLabel: String,
    val ext: String,
    val mimeType: String,
    val subtitle: String
) {
    JPG("JPG Image", "JPG", "jpg", "image/jpeg", "Universal compact photo"),
    PNG("PNG Image", "PNG", "png", "image/png", "Lossless sharp raster image"),
    WEBP("WEBP Image", "WEBP", "webp", "image/webp", "Modern small-size web image"),
    BMP("BMP Bitmap", "BMP", "bmp", "image/bmp", "Uncompressed 24-bit bitmap"),
    PDF("PDF Document", "PDF", "pdf", "application/pdf", "Portable ready-to-share PDF"),
    ZIP_PNG("All Pages (PNG ZIP)", "ZIP", "zip", "application/zip", "Every PDF page exported as PNGs"),
    TXT("Plain Text / OCR", "TXT", "txt", "text/plain", "Readable extracted text"),
    JSON("JSON Data", "JSON", "json", "application/json", "Formatted structured JSON"),
    XML("XML Data", "XML", "xml", "application/xml", "Clean indented XML document"),
    CSV("CSV Spreadsheet", "CSV", "csv", "text/csv", "Comma-separated table rows")
}

data class UniConversionOption(
    val target: UniTargetFormat,
    val isPro: Boolean,
    val displayTitle: String = target.label,
    val subtitle: String = target.subtitle
)

object UniConvertCatalog {
    fun optionsFor(source: UniSourceFormat): List<UniConversionOption> = when (source) {
        UniSourceFormat.JPG -> listOf(
            UniConversionOption(UniTargetFormat.PNG, isPro = false),
            UniConversionOption(UniTargetFormat.WEBP, isPro = false),
            UniConversionOption(UniTargetFormat.PDF, isPro = true, displayTitle = "PDF Document", subtitle = "High-clarity A4 PDF export"),
            UniConversionOption(UniTargetFormat.BMP, isPro = true),
            UniConversionOption(UniTargetFormat.TXT, isPro = true, displayTitle = "Extract Text (OCR)", subtitle = "On-device ML Kit text recognition")
        )
        UniSourceFormat.PNG -> listOf(
            UniConversionOption(UniTargetFormat.JPG, isPro = false),
            UniConversionOption(UniTargetFormat.WEBP, isPro = false),
            UniConversionOption(UniTargetFormat.PDF, isPro = true, displayTitle = "PDF Document", subtitle = "High-clarity A4 PDF export"),
            UniConversionOption(UniTargetFormat.BMP, isPro = true),
            UniConversionOption(UniTargetFormat.TXT, isPro = true, displayTitle = "Extract Text (OCR)", subtitle = "On-device ML Kit text recognition")
        )
        UniSourceFormat.WEBP -> listOf(
            UniConversionOption(UniTargetFormat.JPG, isPro = false),
            UniConversionOption(UniTargetFormat.PNG, isPro = false),
            UniConversionOption(UniTargetFormat.PDF, isPro = true, displayTitle = "PDF Document", subtitle = "High-clarity A4 PDF export"),
            UniConversionOption(UniTargetFormat.BMP, isPro = true),
            UniConversionOption(UniTargetFormat.TXT, isPro = true, displayTitle = "Extract Text (OCR)", subtitle = "On-device ML Kit text recognition")
        )
        UniSourceFormat.BMP -> listOf(
            UniConversionOption(UniTargetFormat.JPG, isPro = false),
            UniConversionOption(UniTargetFormat.PNG, isPro = false),
            UniConversionOption(UniTargetFormat.WEBP, isPro = false),
            UniConversionOption(UniTargetFormat.PDF, isPro = true, displayTitle = "PDF Document", subtitle = "High-clarity A4 PDF export"),
            UniConversionOption(UniTargetFormat.TXT, isPro = true, displayTitle = "Extract Text (OCR)", subtitle = "On-device ML Kit text recognition")
        )
        UniSourceFormat.HEIC -> listOf(
            UniConversionOption(UniTargetFormat.JPG, isPro = false),
            UniConversionOption(UniTargetFormat.PNG, isPro = false),
            UniConversionOption(UniTargetFormat.WEBP, isPro = false),
            UniConversionOption(UniTargetFormat.PDF, isPro = true, displayTitle = "PDF Document", subtitle = "High-clarity A4 PDF export"),
            UniConversionOption(UniTargetFormat.BMP, isPro = true),
            UniConversionOption(UniTargetFormat.TXT, isPro = true, displayTitle = "Extract Text (OCR)", subtitle = "On-device ML Kit text recognition")
        )
        UniSourceFormat.PDF -> listOf(
            UniConversionOption(UniTargetFormat.PNG, isPro = false, displayTitle = "PNG Image (Page 1)", subtitle = "Sharp PNG render of cover/page 1"),
            UniConversionOption(UniTargetFormat.JPG, isPro = false, displayTitle = "JPG Image (Page 1)", subtitle = "Compact JPG render of page 1"),
            UniConversionOption(UniTargetFormat.TXT, isPro = false, displayTitle = "Extract Text (TXT)", subtitle = "PDF text + automatic OCR fallback"),
            UniConversionOption(UniTargetFormat.ZIP_PNG, isPro = true, displayTitle = "All Pages (PNG ZIP)", subtitle = "Export every PDF page into a ZIP")
        )
        UniSourceFormat.JSON -> listOf(
            UniConversionOption(UniTargetFormat.CSV, isPro = false),
            UniConversionOption(UniTargetFormat.TXT, isPro = false, displayTitle = "Readable Text (TXT)", subtitle = "Clean human-readable layout"),
            UniConversionOption(UniTargetFormat.XML, isPro = true)
        )
        UniSourceFormat.XML -> listOf(
            UniConversionOption(UniTargetFormat.JSON, isPro = false),
            UniConversionOption(UniTargetFormat.TXT, isPro = false, displayTitle = "Readable Text (TXT)", subtitle = "Clean key-value summary"),
            UniConversionOption(UniTargetFormat.CSV, isPro = true)
        )
        UniSourceFormat.CSV -> listOf(
            UniConversionOption(UniTargetFormat.JSON, isPro = false),
            UniConversionOption(UniTargetFormat.TXT, isPro = false, displayTitle = "Readable Table (TXT)", subtitle = "Aligned plain text rows"),
            UniConversionOption(UniTargetFormat.XML, isPro = true)
        )
        UniSourceFormat.TXT -> listOf(
            UniConversionOption(UniTargetFormat.PDF, isPro = false, displayTitle = "PDF Document", subtitle = "Paginated clean A4 text PDF"),
            UniConversionOption(UniTargetFormat.JSON, isPro = false, displayTitle = "JSON Lines/Pairs", subtitle = "Structured JSON array or object"),
            UniConversionOption(UniTargetFormat.CSV, isPro = true),
            UniConversionOption(UniTargetFormat.XML, isPro = true)
        )
    }
}

data class UniPickedFile(
    val uriString: String,
    val displayName: String,
    val sizeBytes: Long,
    val detectedFormat: UniSourceFormat,
    val pageCount: Int? = null
)

data class UniConvertedFile(
    val id: String,
    val displayName: String,
    val filePath: String,
    val sourceName: String,
    val sourceFormat: UniSourceFormat,
    val targetFormat: UniTargetFormat,
    val sizeBytes: Long,
    val mimeType: String,
    val createdAtMillis: Long,
    val pageCount: Int? = null,
    val previewText: String? = null
)
