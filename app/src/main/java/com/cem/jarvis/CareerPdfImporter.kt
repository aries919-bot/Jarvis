package com.cem.jarvis

import android.content.Context
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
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
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

object CareerPdfImporter {
    enum class ExtractionMethod(val label: String) {
        PDF_TEXT("PDF metni"),
        OCR("OCR")
    }

    data class PageText(
        val pageNumber: Int,
        val method: ExtractionMethod,
        val text: String
    )

    data class Result(
        val fileName: String,
        val pageCount: Int,
        val pages: List<PageText>,
        val warnings: List<String>
    ) {
        fun toCvText(): String = buildString {
            appendLine("PDF'den aktarılan metin: $fileName")
            pages.filter { it.text.isNotBlank() }.forEach { page ->
                appendLine()
                appendLine("[Sayfa ${page.pageNumber} · ${page.method.label}]")
                appendLine(page.text)
            }
        }.trim()
    }

    fun extract(context: Context, uri: Uri): Result {
        val resolver = context.contentResolver
        val displayName = readDisplayName(context, uri)
        val tempFile = File.createTempFile("aries-cv-", ".pdf", context.cacheDir)
        try {
            resolver.openInputStream(uri)?.use { input ->
                FileOutputStream(tempFile).use { output ->
                    val buffer = ByteArray(8 * 1024)
                    var totalBytes = 0L
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        totalBytes += count
                        require(totalBytes <= CareerPdfImportPolicy.MAX_FILE_BYTES) {
                            "PDF dosyası 20 MB sınırını aşıyor."
                        }
                        output.write(buffer, 0, count)
                    }
                }
            } ?: throw IllegalArgumentException("Seçilen dosya okunamadı.")

            require(tempFile.length() in 1..CareerPdfImportPolicy.MAX_FILE_BYTES) {
                "PDF boş veya izin verilen boyut sınırını aşıyor."
            }
            require(hasPdfHeader(tempFile)) {
                "Seçilen dosya geçerli bir PDF olarak tanınmadı."
            }

            PDFBoxResourceLoader.init(context.applicationContext)
            PDDocument.load(tempFile, MemoryUsageSetting.setupTempFileOnly()).use { document ->
                require(document.currentAccessPermission.canExtractContent()) {
                    "PDF'nin metin çıkarma izni yok veya belge parola korumalı."
                }
                val pageCount = document.numberOfPages
                require(pageCount in 1..CareerPdfImportPolicy.MAX_PAGES) {
                    "PDF 1–${CareerPdfImportPolicy.MAX_PAGES} sayfa aralığında olmalı."
                }

                val extractedPages = ArrayList<PageText>(pageCount)
                val warnings = ArrayList<String>()
                val ocrDeadlineNanos = System.nanoTime() +
                    TimeUnit.MILLISECONDS.toNanos(CareerPdfImportPolicy.OCR_TOTAL_LIMIT_MS)
                var renderer: PdfRenderer? = null
                var descriptor: ParcelFileDescriptor? = null
                var recognizer: TextRecognizer? = null
                var ocrPageCount = 0
                var totalCharacters = 0
                var ocrTimeLimitReported = false

                try {
                    for (pageIndex in 0 until pageCount) {
                        val pageNumber = pageIndex + 1
                        val stripper = PDFTextStripper().apply {
                            startPage = pageNumber
                            endPage = pageNumber
                            sortByPosition = true
                        }
                        val embeddedText = CareerPdfImportPolicy.cleanPageText(
                            stripper.getText(document)
                        )
                        var selectedText = embeddedText
                        var method = ExtractionMethod.PDF_TEXT

                        if (CareerPdfImportPolicy.shouldUseOcr(embeddedText)) {
                            if (ocrPageCount >= CareerPdfImportPolicy.MAX_OCR_PAGES) {
                                warnings += "Sayfa $pageNumber: OCR sayfa sınırı nedeniyle atlandı."
                            } else {
                                val remainingMs = TimeUnit.NANOSECONDS.toMillis(
                                    ocrDeadlineNanos - System.nanoTime()
                                )
                                if (remainingMs <= 0L) {
                                    if (!ocrTimeLimitReported) {
                                        warnings += "OCR toplam süre sınırına ulaştı; kalan taranmış sayfalar atlandı."
                                        ocrTimeLimitReported = true
                                    }
                                } else {
                                    try {
                                        if (renderer == null) {
                                            descriptor = ParcelFileDescriptor.open(
                                                tempFile,
                                                ParcelFileDescriptor.MODE_READ_ONLY
                                            )
                                            renderer = PdfRenderer(descriptor!!)
                                        }
                                        if (recognizer == null) {
                                            recognizer = TextRecognition.getClient(
                                                TextRecognizerOptions.DEFAULT_OPTIONS
                                            )
                                        }
                                        val page = renderer!!.openPage(pageIndex)
                                        var bitmap: Bitmap? = null
                                        try {
                                            val rendered = renderPage(page)
                                            bitmap = rendered
                                            val timeoutMs = minOf(
                                                CareerPdfImportPolicy.OCR_PAGE_LIMIT_MS,
                                                remainingMs
                                            )
                                            val image = InputImage.fromBitmap(rendered, 0)
                                            val recognized = Tasks.await(
                                                recognizer!!.process(image),
                                                timeoutMs,
                                                TimeUnit.MILLISECONDS
                                            )
                                            val ocrText = CareerPdfImportPolicy.cleanPageText(recognized.text)
                                            if (ocrText.isNotBlank()) {
                                                selectedText = ocrText
                                                method = ExtractionMethod.OCR
                                            } else {
                                                warnings += "Sayfa $pageNumber: OCR metin bulamadı."
                                            }
                                        } finally {
                                            bitmap?.recycle()
                                            page.close()
                                        }
                                    } catch (error: Exception) {
                                        warnings += "Sayfa $pageNumber: OCR yapılamadı (${error.javaClass.simpleName})."
                                    }
                                }
                                ocrPageCount++
                            }
                        }

                        val remainingOutput = CareerPdfImportPolicy.MAX_TOTAL_CHARACTERS - totalCharacters
                        val boundedText = CareerPdfImportPolicy.limitPageText(selectedText, remainingOutput)
                        if (boundedText.length < selectedText.length) {
                            warnings += "Metin uzunluğu güvenlik sınırı nedeniyle kısaltıldı."
                        }
                        totalCharacters += boundedText.length
                        if (boundedText.isBlank() && embeddedText.isBlank()) {
                            warnings += "Sayfa $pageNumber: Aktarılabilir metin bulunamadı."
                        }
                        extractedPages += PageText(pageNumber, method, boundedText)

                        if (totalCharacters >= CareerPdfImportPolicy.MAX_TOTAL_CHARACTERS) {
                            warnings += "Toplam metin uzunluğu sınırına ulaşıldı; kalan sayfaların metni atlandı."
                            break
                        }
                    }
                } finally {
                    recognizer?.close()
                    renderer?.close()
                    descriptor?.close()
                }

                return Result(
                    fileName = displayName,
                    pageCount = pageCount,
                    pages = extractedPages,
                    warnings = warnings.distinct()
                )
            }
        } finally {
            tempFile.delete()
        }
    }

    private fun renderPage(page: PdfRenderer.Page): Bitmap {
        val longestEdge = maxOf(page.width, page.height).coerceAtLeast(1)
        val scale = minOf(2.0, CareerPdfImportPolicy.RENDER_MAX_EDGE.toDouble() / longestEdge)
        val width = (page.width * scale).roundToInt().coerceAtLeast(1)
        val height = (page.height * scale).roundToInt().coerceAtLeast(1)
        return Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also { bitmap ->
            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
        }
    }

    private fun readDisplayName(context: Context, uri: Uri): String {
        val name = context.contentResolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME),
            null,
            null,
            null
        )?.use { cursor ->
            val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (index >= 0 && cursor.moveToFirst()) cursor.getString(index) else null
        }
        return CareerPdfImportPolicy.cleanFileName(name.orEmpty().substringAfterLast('/'))
    }

    private fun hasPdfHeader(file: File): Boolean {
        val buffer = ByteArray(1_024)
        val count = FileInputStream(file).use { it.read(buffer) }
        if (count <= 0) return false
        return String(buffer, 0, count, Charsets.ISO_8859_1).contains("%PDF-")
    }
}
