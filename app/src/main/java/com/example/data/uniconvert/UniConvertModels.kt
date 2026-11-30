package com.example.data.uniconvert

enum class UniTargetCategory(val label: String) {
    ALL("All"),
    DOCUMENTS("Documents"),
    SPREADSHEETS("Spreadsheets"),
    IMAGES("Images"),
    DATA("Data")
}

enum class UniSourceFormat(
    val label: String,
    val badge: String,
    val isImage: Boolean,
    val isStructuredText: Boolean
) {
    PDF("PDF Document", "PDF", isImage = false, isStructuredText = false),
    XLSX("Excel Workbook", "XLSX", isImage = false, isStructuredText = false),
    XLS("Excel Spreadsheet", "XLS", isImage = false, isStructuredText = false),
    DOCX("Word Document", "DOCX", isImage = false, isStructuredText = false),
    PPTX("PowerPoint Deck", "PPTX", isImage = false, isStructuredText = false),
    JPG("JPG Image", "JPG", isImage = true, isStructuredText = false),
    PNG("PNG Image", "PNG", isImage = true, isStructuredText = false),
    WEBP("WEBP Image", "WEBP", isImage = true, isStructuredText = false),
    BMP("BMP Bitmap", "BMP", isImage = true, isStructuredText = false),
    HEIC("HEIC / HEIF", "HEIC", isImage = true, isStructuredText = false),
    JSON("JSON Data", "JSON", isImage = false, isStructuredText = true),
    XML("XML Data", "XML", isImage = false, isStructuredText = true),
    CSV("CSV Table", "CSV", isImage = false, isStructuredText = true),
    TXT("Plain Text", "TXT", isImage = false, isStructuredText = true),
    MD("Markdown", "MD", isImage = false, isStructuredText = true),
    HTML("HTML Page", "HTML", isImage = false, isStructuredText = true)
}

enum class UniTargetFormat(
    val label: String,
    val shortLabel: String,
    val ext: String,
    val mimeType: String,
    val subtitle: String,
    val category: UniTargetCategory
) {
    PDF("PDF Document", "PDF", "pdf", "application/pdf", "Portable ready-to-share PDF", UniTargetCategory.DOCUMENTS),
    DOCX("Word Document", "DOCX", "docx", "application/vnd.openxmlformats-officedocument.wordprocessingml.document", "Editable Microsoft Word document", UniTargetCategory.DOCUMENTS),
    PPTX("PowerPoint Slides", "PPTX", "pptx", "application/vnd.openxmlformats-officedocument.presentationml.presentation", "16:9 presentation slides", UniTargetCategory.DOCUMENTS),
    TXT("Plain Text", "TXT", "txt", "text/plain", "Clean UTF-8 extracted text", UniTargetCategory.DOCUMENTS),
    HTML("HTML Web Page", "HTML", "html", "text/html", "Clean responsive HTML page", UniTargetCategory.DOCUMENTS),
    XLSX("Excel Workbook", "XLSX", "xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", "Formatted Excel / Sheets workbook", UniTargetCategory.SPREADSHEETS),
    CSV("CSV Spreadsheet", "CSV", "csv", "text/csv", "Comma-separated table rows", UniTargetCategory.SPREADSHEETS),
    JPG("JPG Image", "JPG", "jpg", "image/jpeg", "Universal compact photo", UniTargetCategory.IMAGES),
    PNG("PNG Image", "PNG", "png", "image/png", "Lossless sharp raster image", UniTargetCategory.IMAGES),
    WEBP("WEBP Image", "WEBP", "webp", "image/webp", "Modern small-size web image", UniTargetCategory.IMAGES),
    BMP("BMP Bitmap", "BMP", "bmp", "image/bmp", "Uncompressed 24-bit bitmap", UniTargetCategory.IMAGES),
    ZIP_PNG("All Pages (PNG ZIP)", "ZIP", "zip", "application/zip", "Every PDF page exported as PNGs", UniTargetCategory.IMAGES),
    JSON("JSON Data", "JSON", "json", "application/json", "Formatted structured JSON", UniTargetCategory.DATA),
    XML("XML Data", "XML", "xml", "application/xml", "Clean indented XML document", UniTargetCategory.DATA)
}

data class UniConversionOption(
    val target: UniTargetFormat,
    val isPro: Boolean,
    val displayTitle: String = target.label,
    val subtitle: String = target.subtitle
)

object UniConvertCatalog {
    fun optionsFor(source: UniSourceFormat): List<UniConversionOption> = when (source) {
        UniSourceFormat.PDF -> listOf(
            UniConversionOption(UniTargetFormat.PNG, isPro = false, displayTitle = "PNG Image (Page 1)", subtitle = "Sharp PNG render of cover/page 1"),
            UniConversionOption(UniTargetFormat.JPG, isPro = false, displayTitle = "JPG Image (Page 1)", subtitle = "Compact JPG render of page 1"),
            UniConversionOption(UniTargetFormat.TXT, isPro = false, displayTitle = "Plain Text (TXT)", subtitle = "Embedded text + automatic OCR fallback"),
            UniConversionOption(UniTargetFormat.CSV, isPro = false, displayTitle = "CSV Table (.csv)", subtitle = "Extract lines & columns into CSV rows"),
            UniConversionOption(UniTargetFormat.XLSX, isPro = true, displayTitle = "Excel Workbook (.xlsx)", subtitle = "Structured rows ready for Excel & Sheets"),
            UniConversionOption(UniTargetFormat.DOCX, isPro = true, displayTitle = "Word Document (.docx)", subtitle = "Formatted paragraphs ready for Word"),
            UniConversionOption(UniTargetFormat.PPTX, isPro = true, displayTitle = "PowerPoint (.pptx)", subtitle = "Each PDF page placed on a 16:9 slide"),
            UniConversionOption(UniTargetFormat.ZIP_PNG, isPro = true, displayTitle = "All Pages (PNG ZIP)", subtitle = "Export every PDF page into a ZIP")
        )
        UniSourceFormat.XLSX -> listOf(
            UniConversionOption(UniTargetFormat.CSV, isPro = false, displayTitle = "CSV Spreadsheet (.csv)", subtitle = "Standard comma-separated rows"),
            UniConversionOption(UniTargetFormat.PDF, isPro = false, displayTitle = "PDF Table (.pdf)", subtitle = "Paginated clean spreadsheet table PDF"),
            UniConversionOption(UniTargetFormat.JSON, isPro = false, displayTitle = "JSON Data (.json)", subtitle = "Array of row objects"),
            UniConversionOption(UniTargetFormat.XML, isPro = false, displayTitle = "XML Data (.xml)", subtitle = "Structured row XML document"),
            UniConversionOption(UniTargetFormat.TXT, isPro = false, displayTitle = "Plain Text (.txt)", subtitle = "Aligned table text")
        )
        UniSourceFormat.XLS -> listOf(
            UniConversionOption(UniTargetFormat.XLSX, isPro = false, displayTitle = "Excel Workbook (.xlsx)", subtitle = "Modern OpenXML Excel workbook"),
            UniConversionOption(UniTargetFormat.CSV, isPro = false, displayTitle = "CSV Spreadsheet (.csv)", subtitle = "Standard comma-separated rows"),
            UniConversionOption(UniTargetFormat.PDF, isPro = false, displayTitle = "PDF Table (.pdf)", subtitle = "Paginated spreadsheet table PDF"),
            UniConversionOption(UniTargetFormat.JSON, isPro = false, displayTitle = "JSON Data (.json)", subtitle = "Structured JSON rows"),
            UniConversionOption(UniTargetFormat.XML, isPro = false, displayTitle = "XML Data (.xml)", subtitle = "Structured row XML document"),
            UniConversionOption(UniTargetFormat.TXT, isPro = false, displayTitle = "Plain Text (.txt)", subtitle = "Extracted spreadsheet text")
        )
        UniSourceFormat.CSV -> listOf(
            UniConversionOption(UniTargetFormat.XLSX, isPro = false, displayTitle = "Excel Workbook (.xlsx)", subtitle = "Formatted workbook for Excel & Sheets"),
            UniConversionOption(UniTargetFormat.PDF, isPro = false, displayTitle = "PDF Table (.pdf)", subtitle = "Clean paginated A4 table PDF"),
            UniConversionOption(UniTargetFormat.JSON, isPro = false),
            UniConversionOption(UniTargetFormat.TXT, isPro = false, displayTitle = "Readable Table (.txt)", subtitle = "Aligned plain text rows"),
            UniConversionOption(UniTargetFormat.XML, isPro = true)
        )
        UniSourceFormat.DOCX -> listOf(
            UniConversionOption(UniTargetFormat.PDF, isPro = false, displayTitle = "PDF Document (.pdf)", subtitle = "Clean paginated A4 PDF"),
            UniConversionOption(UniTargetFormat.TXT, isPro = false, displayTitle = "Plain Text (.txt)", subtitle = "All document paragraphs"),
            UniConversionOption(UniTargetFormat.HTML, isPro = false, displayTitle = "HTML Web Page (.html)", subtitle = "Clean styled webpage markup")
        )
        UniSourceFormat.PPTX -> listOf(
            UniConversionOption(UniTargetFormat.PDF, isPro = false, displayTitle = "PDF Slides (.pdf)", subtitle = "Slide text & outlines exported to PDF"),
            UniConversionOption(UniTargetFormat.TXT, isPro = false, displayTitle = "Slide Notes & Text (.txt)", subtitle = "All slide text slide-by-slide"),
            UniConversionOption(UniTargetFormat.HTML, isPro = false, displayTitle = "HTML Slide Outline (.html)", subtitle = "Clean slide-by-slide web view")
        )
        UniSourceFormat.TXT -> listOf(
            UniConversionOption(UniTargetFormat.PDF, isPro = false, displayTitle = "PDF Document (.pdf)", subtitle = "Paginated clean A4 text PDF"),
            UniConversionOption(UniTargetFormat.DOCX, isPro = false, displayTitle = "Word Document (.docx)", subtitle = "Editable Word paragraphs"),
            UniConversionOption(UniTargetFormat.HTML, isPro = false, displayTitle = "HTML Web Page (.html)", subtitle = "Clean styled webpage"),
            UniConversionOption(UniTargetFormat.JSON, isPro = false, displayTitle = "JSON Lines/Pairs", subtitle = "Structured JSON array or object"),
            UniConversionOption(UniTargetFormat.CSV, isPro = true),
            UniConversionOption(UniTargetFormat.XML, isPro = true)
        )
        UniSourceFormat.MD -> listOf(
            UniConversionOption(UniTargetFormat.PDF, isPro = false, displayTitle = "PDF Document (.pdf)", subtitle = "Formatted clean A4 PDF"),
            UniConversionOption(UniTargetFormat.DOCX, isPro = false, displayTitle = "Word Document (.docx)", subtitle = "Editable Word document"),
            UniConversionOption(UniTargetFormat.HTML, isPro = false, displayTitle = "HTML Web Page (.html)", subtitle = "Rendered Markdown HTML"),
            UniConversionOption(UniTargetFormat.TXT, isPro = false, displayTitle = "Plain Text (.txt)", subtitle = "Clean stripped plain text")
        )
        UniSourceFormat.HTML -> listOf(
            UniConversionOption(UniTargetFormat.TXT, isPro = false, displayTitle = "Plain Text (.txt)", subtitle = "Readable extracted page text"),
            UniConversionOption(UniTargetFormat.PDF, isPro = false, displayTitle = "PDF Document (.pdf)", subtitle = "Clean A4 PDF export"),
            UniConversionOption(UniTargetFormat.DOCX, isPro = true, displayTitle = "Word Document (.docx)", subtitle = "Editable Word document")
        )
        UniSourceFormat.JPG -> imageOptionsExcluding(UniTargetFormat.JPG)
        UniSourceFormat.PNG -> imageOptionsExcluding(UniTargetFormat.PNG)
        UniSourceFormat.WEBP -> imageOptionsExcluding(UniTargetFormat.WEBP)
        UniSourceFormat.BMP -> imageOptionsExcluding(UniTargetFormat.BMP)
        UniSourceFormat.HEIC -> imageOptionsExcluding(null)
        UniSourceFormat.JSON -> listOf(
            UniConversionOption(UniTargetFormat.CSV, isPro = false),
            UniConversionOption(UniTargetFormat.TXT, isPro = false, displayTitle = "Readable Text (TXT)", subtitle = "Clean human-readable layout"),
            UniConversionOption(UniTargetFormat.XLSX, isPro = true, displayTitle = "Excel Workbook (.xlsx)", subtitle = "Structured rows in Excel format"),
            UniConversionOption(UniTargetFormat.XML, isPro = true)
        )
        UniSourceFormat.XML -> listOf(
            UniConversionOption(UniTargetFormat.JSON, isPro = false),
            UniConversionOption(UniTargetFormat.TXT, isPro = false, displayTitle = "Readable Text (TXT)", subtitle = "Clean key-value summary"),
            UniConversionOption(UniTargetFormat.CSV, isPro = true),
            UniConversionOption(UniTargetFormat.XLSX, isPro = true, displayTitle = "Excel Workbook (.xlsx)", subtitle = "Structured rows in Excel format")
        )
    }

    private fun imageOptionsExcluding(selfTarget: UniTargetFormat?): List<UniConversionOption> {
        val freeImages = listOf(UniTargetFormat.JPG, UniTargetFormat.PNG, UniTargetFormat.WEBP)
            .filter { it != selfTarget }
            .map { UniConversionOption(it, isPro = false) }
        val proTargets = buildList {
            add(UniConversionOption(UniTargetFormat.PDF, isPro = true, displayTitle = "Single-Page PDF (.pdf)", subtitle = "High-clarity A4 PDF export"))
            if (selfTarget != UniTargetFormat.BMP) {
                add(UniConversionOption(UniTargetFormat.BMP, isPro = true))
            }
            add(UniConversionOption(UniTargetFormat.TXT, isPro = true, displayTitle = "Offline OCR Text (.txt)", subtitle = "On-device ML Kit text recognition"))
        }
        return freeImages + proTargets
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
