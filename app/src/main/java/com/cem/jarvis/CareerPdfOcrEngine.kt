package com.cem.jarvis

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.concurrent.TimeUnit

data class PdfOcrResult(
    val text: String,
    val pageCount: Int,
    val isScannedDocument: Boolean,
    val usedPdfBox: Boolean,
    val usedMlKitOcr: Boolean,
    val warningNote: String? = null,
    val errorNote: String? = null
)

object CareerPdfOcrEngine {
    private const val MAX_PDF_BYTES = 10 * 1024 * 1024 // 10 MB safety cap
    private const val MAX_OCR_PAGES = 8
    private const val MAX_TEXT_CHARS = 120_000

    fun isPdfBoxAvailable(): Boolean = runCatching {
        Class.forName("com.tom_roush.pdfbox.pdmodel.PDDocument")
        true
    }.getOrDefault(false)

    fun isMlKitOcrAvailable(): Boolean = runCatching {
        Class.forName("com.google.mlkit.vision.text.TextRecognition")
        true
    }.getOrDefault(false)

    fun extractFromUri(
        context: Context,
        uri: Uri,
        persistKey: String? = null,
        listingTitle: String? = null
    ): PdfOcrResult {
        val tempFile = File(context.cacheDir, "aries_pick_${System.currentTimeMillis()}.pdf")
        return try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(tempFile).use { output ->
                    copyBounded(input, output, MAX_PDF_BYTES)
                }
            } ?: return PdfOcrResult(
                text = "",
                pageCount = 0,
                isScannedDocument = false,
                usedPdfBox = false,
                usedMlKitOcr = false,
                errorNote = "Seçilen PDF dosyası açılamadı."
            )
            extractFromFile(context, tempFile, persistKey ?: uri.toString(), listingTitle)
        } catch (e: Exception) {
            PdfOcrResult(
                text = "",
                pageCount = 0,
                isScannedDocument = false,
                usedPdfBox = false,
                usedMlKitOcr = false,
                errorNote = e.message ?: "PDF okunamadı."
            )
        } finally {
            runCatching { tempFile.delete() }
        }
    }

    fun extractFromHttpsUrl(
        context: Context,
        url: String,
        listingTitle: String? = null
    ): PdfOcrResult {
        if (!url.startsWith("https://", ignoreCase = true)) {
            return PdfOcrResult(
                text = "",
                pageCount = 0,
                isScannedDocument = false,
                usedPdfBox = false,
                usedMlKitOcr = false,
                errorNote = "Yalnızca HTTPS PDF adresleri indirilir."
            )
        }
        val tempFile = File(context.cacheDir, "aries_dl_${System.currentTimeMillis()}.pdf")
        var conn: java.net.HttpURLConnection? = null
        return try {
            conn = Net.openSafeHttpsConnection(
                initialUrl = url,
                connectTimeoutMs = 9000,
                readTimeoutMs = 18000,
                extraHeaders = if (url.contains("kamuilan.sbb.gov.tr")) mapOf("Accept" to "application/pdf,*/*", "Referer" to "https://kamuilan.sbb.gov.tr/") else mapOf("Accept" to "application/pdf,*/*")
            )
            if (conn.responseCode !in 200..299) {
                return PdfOcrResult(
                    text = "",
                    pageCount = 0,
                    isScannedDocument = false,
                    usedPdfBox = false,
                    usedMlKitOcr = false,
                    errorNote = "PDF indirilemedi (HTTP ${conn.responseCode})."
                )
            }
            conn.inputStream.use { input ->
                FileOutputStream(tempFile).use { output ->
                    copyBounded(input, output, MAX_PDF_BYTES)
                }
            }
            val header = ByteArray(5)
            val readLen = tempFile.inputStream().use { it.read(header) }
            val sig = if (readLen > 0) String(header, 0, readLen, Charsets.US_ASCII) else ""
            if (!sig.startsWith("%PDF")) {
                return PdfOcrResult(
                    text = "",
                    pageCount = 0,
                    isScannedDocument = false,
                    usedPdfBox = false,
                    usedMlKitOcr = false,
                    errorNote = "Bu bağlantı doğrudan PDF dosyası döndürmedi (HTML sayfası olabilir); cihazdan PDF seçerek okutabilirsiniz."
                )
            }
            extractFromFile(context, tempFile, url, listingTitle)
        } catch (e: Exception) {
            PdfOcrResult(
                text = "",
                pageCount = 0,
                isScannedDocument = false,
                usedPdfBox = false,
                usedMlKitOcr = false,
                errorNote = DiagnosticsSanitizer.maskReason(e.message ?: "PDF indirilemedi.")
            )
        } finally {
            runCatching { conn?.disconnect() }
            runCatching { tempFile.delete() }
        }
    }

    fun extractFromFile(
        context: Context,
        file: File,
        persistKey: String? = null,
        listingTitle: String? = null
    ): PdfOcrResult {
        if (!file.exists() || file.length() <= 0L) {
            return PdfOcrResult("", 0, false, usedPdfBox = false, usedMlKitOcr = false, errorNote = "PDF dosyası boş.")
        }

        var usedPdfBox = false
        var usedMlKitOcr = false
        var extractedText = ""

        // 1) Optional PDFBox reflection extraction
        val pdfBoxAttempt = extractViaPdfBoxReflection(context, file)
        if (pdfBoxAttempt != null) {
            usedPdfBox = true
            extractedText = pdfBoxAttempt
        }

        // 2) Built-in uncompressed PDF literal text fallback when PDFBox isn't linked or returned empty
        if (extractedText.isBlank()) {
            val rawBytes = runCatching { file.readBytes() }.getOrNull()
            if (rawBytes != null) {
                extractedText = extractUncompressedPdfText(rawBytes)
            }
        }

        // 3) Inspect page count + run reflection ML Kit OCR if scanned / minimal text layer
        var pageCount = 0
        var ocrText = ""
        val pfd = runCatching { ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY) }.getOrNull()
        if (pfd != null) {
            var renderer: PdfRenderer? = null
            try {
                renderer = PdfRenderer(pfd)
                pageCount = renderer.pageCount
                val needsOcr = extractedText.trim().length < 60 && pageCount > 0
                if (needsOcr && isMlKitOcrAvailable()) {
                    val sb = StringBuilder()
                    val pagesToRead = minOf(pageCount, MAX_OCR_PAGES)
                    for (idx in 0 until pagesToRead) {
                        val page = renderer.openPage(idx)
                        var bitmap: Bitmap? = null
                        try {
                            val targetWidth = 1240
                            val targetHeight = ((page.height.toFloat() / page.width.coerceAtLeast(1).toFloat()) * targetWidth)
                                .toInt().coerceIn(320, 2000)
                            bitmap = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888)
                            Canvas(bitmap).drawColor(Color.WHITE)
                            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            val recognized = recognizeBitmapViaMlKitReflection(bitmap)
                            if (!recognized.isNullOrBlank()) {
                                usedMlKitOcr = true
                                if (sb.isNotEmpty()) sb.append("\n\n")
                                sb.append("--- Sayfa ${idx + 1} ---\n").append(recognized.trim())
                            }
                        } finally {
                            bitmap?.recycle()
                            page.close()
                        }
                        if (sb.length >= MAX_TEXT_CHARS) break
                    }
                    ocrText = sb.toString().take(MAX_TEXT_CHARS)
                }
            } catch (_: Throwable) {
                // Non-fatal: corrupted PDF or unsupported security handler
            } finally {
                runCatching { renderer?.close() }
                runCatching { pfd.close() }
            }
        }

        val combined = when {
            ocrText.length > extractedText.length -> ocrText
            else -> extractedText
        }.trim().take(MAX_TEXT_CHARS)

        val isScanned = extractedText.trim().length < 60 && pageCount > 0
        val warning = when {
            isScanned && usedMlKitOcr ->
                "Taranmış PDF görüntüsü cihaz içi OCR ile çözümlendi; tarih, kontenjan ve nitelik kodlarını resmî ilandan teyit edin."
            isScanned && !usedMlKitOcr ->
                "Bu PDF taranmış görüntü; yazısı okunamadı. Bu sürümde görüntüden yazı tanıma (OCR) yok. Resmî ilanı tarayıcıdan inceleyin."
            combined.isBlank() ->
                "PDF'ten yazı çıkarılamadı. Resmî ilanı tarayıcıdan inceleyin."
            !usedPdfBox ->
                "Yedek okuyucu kullanıldı; metin eksik olabilir. Resmî ilandan teyit edin."
            pageCount > 0 && combined.length >= MAX_TEXT_CHARS ->
                "Belge çok uzun; sonu okunmamış olabilir."
            else -> null
        }

        if (combined.isNotBlank() && !persistKey.isNullOrBlank()) {
            runCatching {
                CareerLocalStore.saveListingBodyText(
                    context = context,
                    idOrUrl = persistKey,
                    title = listingTitle.orEmpty(),
                    bodyText = combined
                )
            }
        }

        return PdfOcrResult(
            text = combined,
            pageCount = pageCount,
            isScannedDocument = isScanned,
            usedPdfBox = usedPdfBox,
            usedMlKitOcr = usedMlKitOcr,
            warningNote = warning
        )
    }

    private fun extractViaPdfBoxReflection(context: Context, file: File): String? {
        return runCatching {
            val loaderClass = Class.forName("com.tom_roush.pdfbox.android.PDFBoxResourceLoader")
            loaderClass.getMethod("init", Context::class.java).invoke(null, context.applicationContext)

            val docClass = Class.forName("com.tom_roush.pdfbox.pdmodel.PDDocument")
            val loadMethod = docClass.getMethod("load", File::class.java)
            val document = loadMethod.invoke(null, file) ?: return@runCatching null
            try {
                val stripperClass = Class.forName("com.tom_roush.pdfbox.text.PDFTextStripper")
                val stripper = stripperClass.getDeclaredConstructor().newInstance()
                runCatching {
                    stripperClass.getMethod("setSortByPosition", Boolean::class.javaPrimitiveType)
                        .invoke(stripper, true)
                }
                val text = stripperClass.getMethod("getText", docClass)
                    .invoke(stripper, document) as? String
                text?.let(::stripWatermark)?.trim()?.take(MAX_TEXT_CHARS)
            } finally {
                runCatching { docClass.getMethod("close").invoke(document) }
            }
        }.getOrNull()
    }

    private fun recognizeBitmapViaMlKitReflection(bitmap: Bitmap): String? {
        var client: Any? = null
        return runCatching {
            val textRecClass = Class.forName("com.google.mlkit.vision.text.TextRecognition")
            val optClass = Class.forName("com.google.mlkit.vision.text.latin.TextRecognizerOptions")
            val defaultOpts = optClass.getField("DEFAULT_OPTIONS").get(null)
            val optionsIface = Class.forName("com.google.mlkit.vision.text.TextRecognizerOptionsInterface")
            client = textRecClass.getMethod("getClient", optionsIface).invoke(null, defaultOpts)

            val inputImageClass = Class.forName("com.google.mlkit.vision.common.InputImage")
            val inputImage = inputImageClass.getMethod("fromBitmap", Bitmap::class.java, Int::class.javaPrimitiveType)
                .invoke(null, bitmap, 0)

            val clientClass = Class.forName("com.google.mlkit.vision.text.TextRecognizer")
            val task = clientClass.getMethod("process", inputImageClass).invoke(client, inputImage)

            val tasksClass = Class.forName("com.google.android.gms.tasks.Tasks")
            val taskClass = Class.forName("com.google.android.gms.tasks.Task")
            val awaitMethod = tasksClass.getMethod(
                "await",
                taskClass,
                Long::class.javaPrimitiveType,
                TimeUnit::class.java
            )
            val visionText = awaitMethod.invoke(null, task, 15L, TimeUnit.SECONDS) ?: return@runCatching null
            val textResult = visionText.javaClass.getMethod("getText").invoke(visionText) as? String
            textResult?.trim()
        }.also {
            if (client != null) {
                runCatching { client!!.javaClass.getMethod("close").invoke(client) }
            }
        }.getOrNull()
    }

    /**
     * Extracts plain literal strings inside uncompressed PDF BT...ET blocks (`(...) Tj`, `[...] TJ`).
     * Works as a zero-dependency deterministic fallback for simple/uncompressed PDFs and unit tests.
     */
    /** Her sayfada yinelenen uzun filigran numaraları metin sınırını doldurup şartları dışarıda bırakıyordu. */
    private val watermarkRegex = Regex("""(?<!\d)(\d{15,})(?:\s*-\s*\1(?!\d))+""")

    internal fun stripWatermark(text: String): String = watermarkRegex.replace(text, " ")

    internal fun extractUncompressedPdfText(pdfBytes: ByteArray): String {
        val raw = String(pdfBytes, Charsets.ISO_8859_1)
        val out = StringBuilder()
        var idx = 0
        val len = raw.length
        while (idx < len && out.length < MAX_TEXT_CHARS) {
            val bt = raw.indexOf("BT", idx)
            if (bt < 0) break
            val et = raw.indexOf("ET", bt + 2)
            val blockEnd = if (et > bt) et else minOf(len, bt + 16_000)
            var p = bt + 2
            while (p < blockEnd && out.length < MAX_TEXT_CHARS) {
                val ch = raw[p]
                if (ch == '(') {
                    val buf = ByteArrayOutputStream()
                    p++
                    var depth = 1
                    while (p < blockEnd && depth > 0) {
                        val c = raw[p]
                        when {
                            c == '\\' && p + 1 < blockEnd -> {
                                val next = raw[p + 1]
                                when (next) {
                                    'n' -> { buf.write('\n'.code); p += 2 }
                                    'r' -> { buf.write('\r'.code); p += 2 }
                                    't' -> { buf.write('\t'.code); p += 2 }
                                    '(', ')', '\\' -> { buf.write(next.code); p += 2 }
                                    else -> {
                                        if (next in '0'..'7') {
                                            var oct = 0
                                            var k = 0
                                            while (k < 3 && p + 1 + k < blockEnd && raw[p + 1 + k] in '0'..'7') {
                                                oct = oct * 8 + (raw[p + 1 + k] - '0')
                                                k++
                                            }
                                            buf.write(oct and 0xFF)
                                            p += 1 + k
                                        } else {
                                            buf.write(next.code)
                                            p += 2
                                        }
                                    }
                                }
                            }
                            c == '(' -> { depth++; buf.write(c.code); p++ }
                            c == ')' -> { depth--; if (depth > 0) buf.write(c.code); p++ }
                            else -> { buf.write(c.code and 0xFF); p++ }
                        }
                    }
                    val bytes = buf.toByteArray()
                    val decoded = decodePdfStringBytes(bytes)
                    if (decoded.isNotBlank()) {
                        out.append(decoded).append(' ')
                    }
                } else {
                    if ((ch == 'T' && p + 1 < blockEnd && (raw[p + 1] == 'd' || raw[p + 1] == 'D' || raw[p + 1] == '*')) &&
                        out.isNotEmpty() && !out.endsWith("\n")
                    ) {
                        out.append('\n')
                    }
                    p++
                }
            }
            idx = blockEnd + 2
        }
        return out.toString()
            .replace(Regex("[ \\t]{2,}"), " ")
            .replace(Regex("\\n{3,}"), "\n\n")
            .trim()
            .take(MAX_TEXT_CHARS)
    }

    private fun decodePdfStringBytes(bytes: ByteArray): String {
        if (bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte()) {
            return String(bytes, 2, bytes.size - 2, Charsets.UTF_16BE)
        }
        val sb = StringBuilder(bytes.size)
        for (b in bytes) {
            val v = b.toInt() and 0xFF
            val ch = when (v) {
                0xD0 -> 'Ğ'
                0xF0 -> 'ğ'
                0xDD -> 'İ'
                0xFD -> 'ı'
                0xDE -> 'Ş'
                0xFE -> 'ş'
                else -> v.toChar()
            }
            sb.append(ch)
        }
        return sb.toString()
    }

    private fun copyBounded(input: java.io.InputStream, output: FileOutputStream, maxBytes: Int) {
        val buf = ByteArray(16 * 1024)
        var total = 0
        while (true) {
            val n = input.read(buf)
            if (n <= 0) break
            total += n
            if (total > maxBytes) {
                throw IllegalStateException("PDF boyutu 10 MB sınırını aşıyor.")
            }
            output.write(buf, 0, n)
        }
    }
}
