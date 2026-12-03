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
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.util.concurrent.TimeUnit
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

    enum class Method { PDF_TEXT_LAYER, ON_DEVICE_OCR, MIXED }
}

internal object CareerDocumentTextRules {
    const val MAX_PDF_BYTES = 20L * 1024L * 1024L
    const val MAX_PDF_PAGES = 30
    const val MAX_OCR_PAGES = 20
    const val MIN_READABLE_TEXT_CHARACTERS = 40
    const val OCR_PAGE_TIMEOUT_MS = 8_000L
    const val OCR_TOTAL_TIMEOUT_MS = 90_000L
    const val MAX_RENDER_EDGE = 1_600
    const val MAX_RENDER_PIXELS = 2_400_000
    const val MAX_PAGE_CHARACTERS = 8_000
    const val MAX_TEXT_CHARS = 60_000
    private const val MAX_PDF_HEADER_BYTES = 1_024

    private val controlCharacters = Regex("[\\p{Cc}&&[^\\r\\n\\t]]")
    private val repeatedSpaces = Regex("[ \\t]{2,}")
    private val excessiveNewlines = Regex("\\n{3,}")

    fun normalizePageText(raw: String): String =
        raw.replace('\u00A0', ' ')
            .replace("\r\n", "\n")
            .replace('\r', '\n')
            .replace(controlCharacters, " ")
            .replace(repeatedSpaces, " ")
            .lineSequence()
            .map(String::trimEnd)
            .joinToString("\n")
            .replace(excessiveNewlines, "\n\n")
            .trim()

    fun hasReadableTextLayer(text: String): Boolean =
        text.count(Char::isLetterOrDigit) >= MIN_READABLE_TEXT_CHARACTERS

    fun pagesNeedingOcr(pageTexts: List<String>): List<Int> =
        pageTexts.mapIndexedNotNull { index, text ->
            if (hasReadableTextLayer(text)) null else index
        }

    fun appendBounded(target: StringBuilder, value: String, maxChars: Int): Boolean {
        if (maxChars < 0) return false
        val remaining = (maxChars - target.length).coerceAtLeast(0)
        val count = minOf(value.length, remaining)
        if (count > 0) target.append(value, 0, count)
        return count == value.length
    }

    fun limitPageText(text: String, remainingCharacters: Int): String =
        text.take(remainingCharacters.coerceIn(0, MAX_PAGE_CHARACTERS))

    fun hasPdfHeader(bytes: ByteArray, byteCount: Int = bytes.size): Boolean {
        val count = byteCount.coerceIn(0, minOf(bytes.size, MAX_PDF_HEADER_BYTES))
        return count >= 5 &&
            String(bytes, 0, count, Charsets.ISO_8859_1).contains("%PDF-")
    }
}

data class KpssGuideCodeEvidence(val page: Int?, val excerpt: String)

internal object KpssGuideCodeSearch {
    private val pageHeaderRegex = Regex("^--- Sayfa (\\d+) ---$")

    fun search(text: String, rawCode: String): List<KpssGuideCodeEvidence> {
        val code = rawCode.trim()
        if (!Regex("\\d{4}").matches(code)) return emptyList()
        val codeRegex = Regex("(?<!\\d)${Regex.escape(code)}(?!\\d)")
        val lines = text.lines()
        val results = LinkedHashMap<String, KpssGuideCodeEvidence>()
        var currentPage: Int? = null

        lines.forEachIndexed { index, line ->
            pageHeaderRegex.matchEntire(line.trim())?.let {
                currentPage = it.groupValues[1].toIntOrNull()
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
    private const val PDF_BOX_MEMORY_BYTES = 8L * 1024L * 1024L

    @Volatile
    private var pdfBoxInitialized = false
    private val pdfBoxInitLock = Any()

    private data class OcrPass(
        val textByPage: Map<Int, String>,
        val failedPages: List<Int>,
        val timeLimitReached: Boolean
    )

    private class DocumentTooLargeException : IOException()

    fun readPdf(context: Context, uri: Uri): CareerDocumentImportOutcome {
        val cacheFile = try {
            File.createTempFile("aries-career-", ".pdf", context.cacheDir)
        } catch (_: IOException) {
            return CareerDocumentImportOutcome.Failure("Geçici belge alanı oluşturulamadı.")
        }

        try {
            copyUriToCache(context, uri, cacheFile)
            if (!hasPdfHeader(cacheFile)) {
                return CareerDocumentImportOutcome.Failure(
                    "Seçilen dosya geçerli bir PDF olarak tanınmadı."
                )
            }
            ensurePdfBox(context)

            PDDocument.load(
                cacheFile,
                MemoryUsageSetting.setupMixed(PDF_BOX_MEMORY_BYTES)
            ).use { document ->
                if (!document.currentAccessPermission.canExtractContent()) {
                    return CareerDocumentImportOutcome.Failure(
                        "PDF'nin metin çıkarma izni yok veya belge parola korumalı."
                    )
                }

                val pageCount = document.numberOfPages
                if (pageCount !in 1..CareerDocumentTextRules.MAX_PDF_PAGES) {
                    return CareerDocumentImportOutcome.Failure(
                        "PDF 1–${CareerDocumentTextRules.MAX_PDF_PAGES} sayfa aralığında olmalı."
                    )
                }

                val textPages = MutableList(pageCount) { pageIndex ->
                    val pageNumber = pageIndex + 1
                    val stripper = PDFTextStripper().apply {
                        startPage = pageNumber
                        endPage = pageNumber
                        sortByPosition = true
                    }
                    CareerDocumentTextRules.normalizePageText(stripper.getText(document))
                }
                val readableTextPageCount =
                    textPages.count(CareerDocumentTextRules::hasReadableTextLayer)
                val pagesNeedingOcr = CareerDocumentTextRules.pagesNeedingOcr(textPages)
                val ocrTargets = pagesNeedingOcr.take(CareerDocumentTextRules.MAX_OCR_PAGES)
                val ocrPass = recognizePages(cacheFile, ocrTargets)
                val warnings = ArrayList<String>()

                if (pagesNeedingOcr.size > CareerDocumentTextRules.MAX_OCR_PAGES) {
                    warnings += "OCR sayfa sınırı nedeniyle taranmış sayfaların bir bölümü atlandı."
                }
                if (ocrPass.timeLimitReached) {
                    warnings += "OCR toplam süre sınırına ulaştı; kalan taranmış sayfalar atlandı."
                }
                if (ocrPass.failedPages.isNotEmpty()) {
                    warnings += "OCR tamamlanamayan sayfalar: " +
                        ocrPass.failedPages.distinct().sorted()
                            .joinToString(", ") { (it + 1).toString() } + "."
                }

                val output = StringBuilder()
                var outputTruncated = false
                var pageTextTruncated = false

                for (pageIndex in textPages.indices) {
                    val embeddedText = textPages[pageIndex]
                    val recognizedText = ocrPass.textByPage[pageIndex].orEmpty()
                    val selectedText = recognizedText.ifBlank { embeddedText }
                    if (selectedText.isBlank()) continue

                    val boundedPageText = CareerDocumentTextRules.limitPageText(
                        selectedText,
                        CareerDocumentTextRules.MAX_PAGE_CHARACTERS
                    )
                    if (boundedPageText.length < selectedText.length) {
                        pageTextTruncated = true
                        warnings += "Sayfa ${pageIndex + 1}: metin sayfa sınırı nedeniyle kısaltıldı."
                    }

                    val pageBlock = "--- Sayfa ${pageIndex + 1} ---\n$boundedPageText\n\n"
                    if (!CareerDocumentTextRules.appendBounded(
                            output,
                            pageBlock,
                            CareerDocumentTextRules.MAX_TEXT_CHARS
                        )
                    ) {
                        outputTruncated = true
                        warnings += "Toplam metin 60.000 karakter sınırında kısaltıldı."
                        break
                    }
                }

                if (output.isBlank()) {
                    return CareerDocumentImportOutcome.Failure(
                        if (ocrPass.failedPages.isNotEmpty() || ocrPass.timeLimitReached) {
                            "PDF metin içermiyor ve taranmış sayfaların OCR işlemi tamamlanamadı."
                        } else {
                            "PDF'den okunabilir metin çıkarılamadı."
                        }
                    )
                }

                val recognizedPageCount = ocrPass.textByPage.values.count(String::isNotBlank)
                val method = when {
                    recognizedPageCount == 0 ->
                        CareerDocumentImportOutcome.Method.PDF_TEXT_LAYER
                    readableTextPageCount == 0 ->
                        CareerDocumentImportOutcome.Method.ON_DEVICE_OCR
                    else ->
                        CareerDocumentImportOutcome.Method.MIXED
                }
                val truncated = outputTruncated ||
                    pageTextTruncated ||
                    pagesNeedingOcr.size > CareerDocumentTextRules.MAX_OCR_PAGES ||
                    ocrPass.failedPages.isNotEmpty() ||
                    ocrPass.timeLimitReached

                return CareerDocumentImportOutcome.Success(
                    text = output.toString().trim(),
                    pageCount = pageCount,
                    processedPages = pageCount,
                    method = method,
                    truncated = truncated,
                    warnings = warnings.distinct()
                )
            }
        } catch (_: DocumentTooLargeException) {
            return CareerDocumentImportOutcome.Failure("PDF dosyası 20 MB sınırını aşıyor.")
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
                    if (totalBytes > CareerDocumentTextRules.MAX_PDF_BYTES) {
                        throw DocumentTooLargeException()
                    }
                    destination.write(buffer, 0, count)
                }
            }
        }
        if (target.length() !in 1..CareerDocumentTextRules.MAX_PDF_BYTES) {
            throw IOException("PDF boş veya geçersiz.")
        }
    }

    private fun hasPdfHeader(file: File): Boolean {
        val buffer = ByteArray(1_024)
        val count = FileInputStream(file).use { input ->
            var bytesRead = 0
            while (bytesRead < buffer.size) {
                val read = input.read(buffer, bytesRead, buffer.size - bytesRead)
                if (read < 0) break
                if (read == 0) continue
                bytesRead += read
            }
            bytesRead
        }
        return CareerDocumentTextRules.hasPdfHeader(buffer, count)
    }

    private fun recognizePages(file: File, pageIndexes: List<Int>): OcrPass {
        if (pageIndexes.isEmpty()) return OcrPass(emptyMap(), emptyList(), false)

        val deadlineNanos = System.nanoTime() +
            TimeUnit.MILLISECONDS.toNanos(CareerDocumentTextRules.OCR_TOTAL_TIMEOUT_MS)
        val recognized = LinkedHashMap<Int, String>()
        val failed = ArrayList<Int>()
        var timeLimitReached = false
        var descriptor: ParcelFileDescriptor? = null
        var renderer: PdfRenderer? = null
        var recognizer: TextRecognizer? = null

        try {
            val openedDescriptor = ParcelFileDescriptor.open(
                file,
                ParcelFileDescriptor.MODE_READ_ONLY
            )
            descriptor = openedDescriptor
            val pdfRenderer = PdfRenderer(openedDescriptor)
            renderer = pdfRenderer
            val ocrRecognizer =
                TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            recognizer = ocrRecognizer

            for ((targetIndex, pageIndex) in pageIndexes.withIndex()) {
                val remainingBeforeRender = TimeUnit.NANOSECONDS.toMillis(
                    deadlineNanos - System.nanoTime()
                )
                if (remainingBeforeRender <= 0L) {
                    timeLimitReached = true
                    failed += pageIndexes.drop(targetIndex)
                    break
                }
                if (pageIndex !in 0 until pdfRenderer.pageCount) {
                    failed += pageIndex
                    continue
                }

                val page = pdfRenderer.openPage(pageIndex)
                var bitmap: Bitmap? = null
                try {
                    bitmap = renderPage(page)
                    val remainingAfterRender = TimeUnit.NANOSECONDS.toMillis(
                        deadlineNanos - System.nanoTime()
                    )
                    if (remainingAfterRender <= 0L) {
                        timeLimitReached = true
                        failed += pageIndexes.drop(targetIndex)
                        break
                    }

                    val timeoutMs = minOf(
                        CareerDocumentTextRules.OCR_PAGE_TIMEOUT_MS,
                        remainingAfterRender
                    )
                    val result = Tasks.await(
                        ocrRecognizer.process(InputImage.fromBitmap(bitmap, 0)),
                        timeoutMs,
                        TimeUnit.MILLISECONDS
                    )
                    val pageText = CareerDocumentTextRules.normalizePageText(result.text)
                    if (pageText.isNotBlank()) recognized[pageIndex] = pageText
                    else failed += pageIndex
                } catch (_: Exception) {
                    failed += pageIndex
                    if (System.nanoTime() >= deadlineNanos) {
                        timeLimitReached = true
                        failed += pageIndexes.drop(targetIndex + 1)
                        break
                    }
                } finally {
                    try {
                        bitmap?.recycle()
                    } finally {
                        page.close()
                    }
                }
            }
        } catch (_: Exception) {
            pageIndexes.filterNot { it in recognized || it in failed }.forEach(failed::add)
        } finally {
            try {
                recognizer?.close()
            } finally {
                try {
                    renderer?.close()
                } finally {
                    descriptor?.close()
                }
            }
        }

        return OcrPass(recognized, failed.distinct(), timeLimitReached)
    }

    private fun renderPage(page: PdfRenderer.Page): Bitmap {
        val sourceWidth = page.width.coerceAtLeast(1)
        val sourceHeight = page.height.coerceAtLeast(1)
        val sourcePixels = sourceWidth.toDouble() * sourceHeight.toDouble()
        val scale = minOf(
            1.0,
            CareerDocumentTextRules.MAX_RENDER_EDGE.toDouble() /
                maxOf(sourceWidth, sourceHeight),
            sqrt(CareerDocumentTextRules.MAX_RENDER_PIXELS.toDouble() / sourcePixels)
        )
        val width = (sourceWidth * scale).toInt().coerceAtLeast(1)
        val height = (sourceHeight * scale).toInt().coerceAtLeast(1)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        return try {
            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            bitmap
        } catch (error: Exception) {
            bitmap.recycle()
            throw error
        }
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
