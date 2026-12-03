package com.cem.jarvis

import android.content.Context
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

sealed class CareerDocumentImportOutcome {
    data class Success(
        val text: String,
        val pageCount: Int,
        val processedPages: Int,
        val method: Method,
        val truncated: Boolean,
        val warnings: List<String>
    ) : CareerDocumentImportOutcome()

    data class Failure(val message: String) : CareerDocumentImportOutcome()

    enum class Method {
        PDF_TEXT_LAYER,
        ON_DEVICE_OCR,
        MIXED
    }
}

internal object CareerDocumentTextRules {
    const val MAX_TEXT_CHARS = 120_000
    private const val MIN_READABLE_CHARACTERS = 30

    fun normalizePageText(raw: String): String =
        raw.replace('\u00A0', ' ')
            .replace("\r\n", "\n")
            .replace('\r', '\n')
            .lineSequence()
            .map(String::trimEnd)
            .joinToString("\n")
            .trim()

    fun hasReadableTextLayer(text: String): Boolean =
        text.count(Char::isLetterOrDigit) >= MIN_READABLE_CHARACTERS

    fun pagesNeedingOcr(pageTexts: List<String>): List<Int> =
        pageTexts.mapIndexedNotNull { index, text ->
            if (hasReadableTextLayer(text)) null else index
        }

    fun appendBounded(target: StringBuilder, value: String, maxChars: Int): Boolean {
        if (maxChars <= 0) return value.isEmpty()
        val remaining = (maxChars - target.length).coerceAtLeast(0)
        val count = min(value.length, remaining)
        if (count > 0) target.append(value, 0, count)
        return count == value.length
    }
}

data class KpssGuideCodeEvidence(
    val page: Int?,
    val excerpt: String
)

internal object KpssGuideCodeSearch {
    private val pageHeaderRegex = Regex("""^--- Sayfa (\d+) ---$""")

    fun search(text: String, rawCode: String): List<KpssGuideCodeEvidence> {
        val code = rawCode.trim()
        if (!Regex("""\d{4}""").matches(code)) return emptyList()

        val codeRegex = Regex("(?<!\\d)${Regex.escape(code)}(?!\\d)")
        val lines = text.lines()
        val results = LinkedHashMap<String, KpssGuideCodeEvidence>()
        var currentPage: Int? = null

        lines.forEachIndexed { index, line ->
            pageHeaderRegex.matchEntire(line.trim())?.let { match ->
                currentPage = match.groupValues[1].toIntOrNull()
            }
            if (codeRegex.containsMatchIn(line)) {
                val excerpt = (index - 1..index + 1)
                    .filter { it in lines.indices }
                    .map { lines[it].trim() }
                    .filter { it.isNotBlank() }
                    .joinToString(" ")
                    .take(360)
                val key = "${currentPage ?: 0}:$excerpt"
                results.putIfAbsent(key, KpssGuideCodeEvidence(currentPage, excerpt))
            }
        }
        return results.values.take(30)
    }
}

object CareerDocumentImporter {
    private const val MAX_PDF_BYTES = 24L * 1024L * 1024L
    private const val MAX_PDF_PAGES = 80
    private const val MAX_OCR_PAGES = 15
    private const val OCR_TIMEOUT_SECONDS = 12L
    private const val MAX_RENDER_WIDTH = 1600
    private const val MAX_RENDER_HEIGHT = 2200
    private const val MAX_RENDER_PIXELS = 2_400_000
    private const val PAGE_SEPARATOR = "\u000C"

    @Volatile
    private var pdfBoxInitialized = false
    private val pdfBoxInitLock = Any()

    private data class OcrPass(
        val textByPage: Map<Int, String>,
        val failedPages: List<Int>
    )

    private class DocumentTooLargeException : IOException()

    /**
     * Must be called from a background executor. The selected PDF is copied to a
     * bounded cache file, parsed locally, and deleted before this method returns.
     * No document contents are uploaded or sent to an AI provider.
     */
    fun readPdf(context: Context, uri: Uri): CareerDocumentImportOutcome {
        val cacheFile = try {
            File.createTempFile("aries-career-", ".pdf", context.cacheDir)
        } catch (_: IOException) {
            return CareerDocumentImportOutcome.Failure("Geçici belge alanı oluşturulamadı.")
        }

        try {
            copyUriToCache(context, uri, cacheFile)
            ensurePdfBox(context)

            PDDocument.load(cacheFile, MemoryUsageSetting.setupMixed(8L * 1024L * 1024L)).use { document ->
                val pageCount = document.numberOfPages
                if (pageCount <= 0) {
                    return CareerDocumentImportOutcome.Failure("PDF içinde okunabilir sayfa bulunamadı.")
                }

                val pageLimit = min(pageCount, MAX_PDF_PAGES)
                val stripper = PDFTextStripper().apply {
                    setStartPage(1)
                    setEndPage(pageLimit)
                    setSortByPosition(true)
                    setPageEnd(PAGE_SEPARATOR)
                }
                val rawText = stripper.getText(document)
                val extractedPages = rawText.split(PAGE_SEPARATOR).take(pageLimit)
                val textPages = MutableList(pageLimit) { index ->
                    CareerDocumentTextRules.normalizePageText(extractedPages.getOrNull(index).orEmpty())
                }
                val readableTextPageCount = textPages.count(CareerDocumentTextRules::hasReadableTextLayer)
                val needsOcr = CareerDocumentTextRules.pagesNeedingOcr(textPages)
                val ocrTargets = needsOcr.take(MAX_OCR_PAGES)
                val ocrPass = if (ocrTargets.isNotEmpty()) {
                    recognizePages(cacheFile, ocrTargets)
                } else {
                    OcrPass(emptyMap(), emptyList())
                }

                val warnings = ArrayList<String>()
                if (pageCount > MAX_PDF_PAGES) {
                    warnings += "Belge $MAX_PDF_PAGES sayfayla sınırlandı; sonraki sayfalar işlenmedi."
                }
                if (needsOcr.size > MAX_OCR_PAGES) {
                    warnings += "OCR kaynak sınırı nedeniyle yalnızca ilk $MAX_OCR_PAGES taranmış sayfa işlendi."
                }
                if (ocrPass.failedPages.isNotEmpty()) {
                    warnings += "OCR tamamlanamayan sayfalar: ${ocrPass.failedPages.joinToString(", ") { (it + 1).toString() }}."
                }

                val output = StringBuilder()
                var outputTruncated = false
                for (index in textPages.indices) {
                    val recognized = ocrPass.textByPage[index].orEmpty()
                    val pageText = if (recognized.isNotBlank()) recognized else textPages[index]
                    if (pageText.isNotBlank()) {
                        val pageBlock = "--- Sayfa ${index + 1} ---\n$pageText\n\n"
                        if (!CareerDocumentTextRules.appendBounded(
                                output,
                                pageBlock,
                                CareerDocumentTextRules.MAX_TEXT_CHARS
                            )
                        ) {
                            outputTruncated = true
                            break
                        }
                    }
                }

                if (output.isBlank()) {
                    return CareerDocumentImportOutcome.Failure(
                        if (ocrPass.failedPages.isNotEmpty()) {
                            "PDF metin içermiyor ve bazı sayfaların OCR işlemi tamamlanamadı."
                        } else {
                            "PDF'den okunabilir metin çıkarılamadı."
                        }
                    )
                }

                val recognizedPageCount = ocrPass.textByPage.values.count(String::isNotBlank)
                val method = when {
                    recognizedPageCount == 0 -> CareerDocumentImportOutcome.Method.PDF_TEXT_LAYER
                    readableTextPageCount == 0 -> CareerDocumentImportOutcome.Method.ON_DEVICE_OCR
                    else -> CareerDocumentImportOutcome.Method.MIXED
                }
                val truncated = pageCount > MAX_PDF_PAGES ||
                    needsOcr.size > MAX_OCR_PAGES ||
                    outputTruncated
                if (outputTruncated) {
                    warnings += "Metin uzunluğu ${CareerDocumentTextRules.MAX_TEXT_CHARS} karakterle sınırlandı."
                }

                return CareerDocumentImportOutcome.Success(
                    text = output.toString().trim(),
                    pageCount = pageCount,
                    processedPages = pageLimit,
                    method = method,
                    truncated = truncated,
                    warnings = warnings
                )
            }
        } catch (_: DocumentTooLargeException) {
            return CareerDocumentImportOutcome.Failure("PDF boyutu 24 MB sınırını aşıyor.")
        } catch (_: Exception) {
            return CareerDocumentImportOutcome.Failure(
                "PDF okunamadı. Dosya hasarlı, şifreli veya desteklenmeyen biçimde olabilir."
            )
        } finally {
            cacheFile.delete()
        }
    }

    private fun ensurePdfBox(context: Context) {
        if (pdfBoxInitialized) return
        synchronized(pdfBoxInitLock) {
            if (!pdfBoxInitialized) {
                PDFBoxResourceLoader.init(context.applicationContext)
                pdfBoxInitialized = true
            }
        }
    }

    private fun copyUriToCache(context: Context, uri: Uri, target: File) {
        val input = context.contentResolver.openInputStream(uri)
            ?: throw IOException("Belge akışı açılamadı.")
        input.use { source ->
            FileOutputStream(target).use { destination ->
                val buffer = ByteArray(32 * 1024)
                var totalBytes = 0L
                while (true) {
                    val count = source.read(buffer)
                    if (count < 0) break
                    if (count == 0) continue
                    totalBytes += count
                    if (totalBytes > MAX_PDF_BYTES) throw DocumentTooLargeException()
                    destination.write(buffer, 0, count)
                }
            }
        }
        if (target.length() < 5L) throw IOException("PDF boş veya eksik.")
    }

    private fun recognizePages(file: File, pageIndexes: List<Int>): OcrPass {
        val descriptor = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
        var renderer: PdfRenderer? = null
        var recognizer: TextRecognizer? = null
        val recognized = LinkedHashMap<Int, String>()
        val failed = ArrayList<Int>()

        try {
            val activeRenderer = PdfRenderer(descriptor)
            renderer = activeRenderer
            val activeRecognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            recognizer = activeRecognizer

            pageIndexes.forEach { pageIndex ->
                if (pageIndex !in 0 until activeRenderer.pageCount) {
                    failed += pageIndex
                    return@forEach
                }

                val page = activeRenderer.openPage(pageIndex)
                var bitmap: Bitmap? = null
                try {
                    bitmap = renderPage(page)
                    val image = InputImage.fromBitmap(bitmap, 0)
                    val result = Tasks.await(
                        activeRecognizer.process(image),
                        OCR_TIMEOUT_SECONDS,
                        TimeUnit.SECONDS
                    )
                    recognized[pageIndex] = CareerDocumentTextRules.normalizePageText(result.text)
                } catch (_: Exception) {
                    failed += pageIndex
                } finally {
                    bitmap?.recycle()
                    page.close()
                }
            }
        } catch (_: Exception) {
            pageIndexes.filterNot(recognized::containsKey).forEach { index ->
                if (index !in failed) failed += index
            }
        } finally {
            recognizer?.close()
            if (renderer != null) {
                renderer.close()
            } else {
                descriptor.close()
            }
        }
        return OcrPass(recognized, failed)
    }

    private fun renderPage(page: PdfRenderer.Page): Bitmap {
        val sourceWidth = page.width.coerceAtLeast(1)
        val sourceHeight = page.height.coerceAtLeast(1)
        val pixelScale = sqrt(MAX_RENDER_PIXELS.toDouble() / (sourceWidth.toDouble() * sourceHeight))
        val scale = min(
            2.0,
            min(
                MAX_RENDER_WIDTH.toDouble() / sourceWidth,
                min(MAX_RENDER_HEIGHT.toDouble() / sourceHeight, pixelScale)
            )
        ).coerceAtLeast(0.25)
        val width = (sourceWidth * scale).roundToInt().coerceIn(1, MAX_RENDER_WIDTH)
        val height = (sourceHeight * scale).roundToInt().coerceIn(1, MAX_RENDER_HEIGHT)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
        return bitmap
    }
}

internal object CareerCvImportRules {
    fun append(
        existing: String,
        imported: String,
        marker: String,
        maxChars: Int
    ): String? {
        if (maxChars < 0) return null
        val current = existing.trim()
        val combined = if (current.isBlank()) imported else current + marker + imported
        return combined.takeIf { it.length <= maxChars }
    }
}
