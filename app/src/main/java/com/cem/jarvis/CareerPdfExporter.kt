package com.cem.jarvis

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.TextPaint
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class PdfExportResult(
    val file: File,
    val sharedViaFileProvider: Boolean,
    val message: String
)

object CareerPdfExporter {
    fun exportAndShareListingSummary(
        context: Context,
        hit: Net.Hit,
        institution: String,
        quotaText: String,
        deadlineText: String,
        workLocation: String,
        educationText: String,
        kpssText: String,
        verdictLabel: String,
        criteriaLines: List<String>
    ): PdfExportResult {
        val pdfDir = File(context.filesDir, "pdf").apply { mkdirs() }
        val safeSlug = CareerSearchEngine.fingerprint(hit.title, hit.url).take(12)
        val outFile = File(pdfDir, "aries_ilan_$safeSlug.pdf")

        val doc = PdfDocument()
        try {
            val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
            val page = doc.startPage(pageInfo)
            val canvas = page.canvas
            canvas.drawColor(Color.WHITE)

            val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#0F172A")
                textSize = 15f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val subPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#2563EB")
                textSize = 10.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#1E293B")
                textSize = 10f
            }
            val mutedPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#64748B")
                textSize = 9f
            }
            val linePaint = Paint().apply {
                color = Color.parseColor("#CBD5E1")
                strokeWidth = 1f
            }

            var y = 44f
            val left = 40f
            val maxWidth = 515f

            fun drawWrapped(text: String, paint: TextPaint, step: Float = 14f) {
                val words = text.replace("\n", " \n ").split(' ')
                val line = StringBuilder()
                for (w in words) {
                    if (w == "\n") {
                        if (y > 790f) break
                        canvas.drawText(line.toString(), left, y, paint)
                        line.clear()
                        y += step
                        continue
                    }
                    val candidate = if (line.isEmpty()) w else "${line} $w"
                    if (paint.measureText(candidate) > maxWidth && line.isNotEmpty()) {
                        if (y > 790f) break
                        canvas.drawText(line.toString(), left, y, paint)
                        line.clear()
                        line.append(w)
                        y += step
                    } else {
                        if (line.isNotEmpty()) line.append(' ')
                        line.append(w)
                    }
                }
                if (line.isNotEmpty() && y <= 795f) {
                    canvas.drawText(line.toString(), left, y, paint)
                    y += step
                }
            }

            val stamp = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale("tr", "TR")).format(Date())
            drawWrapped("ARIES · İLAN & UYGUNLUK ÖZETİ", subPaint, 15f)
            drawWrapped(hit.title, titlePaint, 18f)
            y += 4f
            canvas.drawLine(left, y, left + maxWidth, y, linePaint)
            y += 16f

            drawWrapped("Kurum: $institution", bodyPaint)
            drawWrapped("Toplam Kontenjan: $quotaText", bodyPaint)
            drawWrapped("Son Başvuru: $deadlineText", bodyPaint)
            drawWrapped("Öğrenim Şartı: $educationText", bodyPaint)
            drawWrapped("KPSS Şartı: $kpssText", bodyPaint)
            drawWrapped("Görev Yeri: $workLocation", bodyPaint)
            drawWrapped("Uygunluk Değerlendirmesi: $verdictLabel", subPaint, 16f)
            drawWrapped("Resmî Bağlantı: ${hit.url}", mutedPaint, 13f)

            y += 6f
            canvas.drawLine(left, y, left + maxWidth, y, linePaint)
            y += 16f
            drawWrapped("Kriter Ayrıntıları", subPaint, 15f)
            criteriaLines.take(12).forEach { c ->
                drawWrapped("• $c", bodyPaint, 13.5f)
            }

            y += 10f
            drawWrapped(
                "Oluşturma: $stamp · Not: Bu özet bilgilendirme amaçlıdır; başvuru öncesinde resmî ilanı ve kılavuzu doğrulayın.",
                mutedPaint,
                12f
            )

            doc.finishPage(page)
            FileOutputStream(outFile).use { fos -> doc.writeTo(fos) }
        } finally {
            doc.close()
        }

        val providerUri = runCatching {
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
        }.getOrNull()

        return if (providerUri != null) {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, providerUri)
                putExtra(Intent.EXTRA_SUBJECT, hit.title.take(100))
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(intent, "İlan Özet PDF Paylaş")
            if (context !is android.app.Activity) chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(chooser) }
            PdfExportResult(
                file = outFile,
                sharedViaFileProvider = true,
                message = "PDF özeti oluşturuldu (${outFile.name})."
            )
        } else {
            val fallbackSummary = buildString {
                appendLine(hit.title)
                appendLine("Kurum: $institution · Kontenjan: $quotaText")
                appendLine("Son Başvuru: $deadlineText · Uygunluk: $verdictLabel")
                appendLine(hit.url)
            }
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, hit.title.take(100))
                putExtra(Intent.EXTRA_TEXT, fallbackSummary)
            }
            val chooser = Intent.createChooser(shareIntent, "İlan Özetini Paylaş")
            if (context !is android.app.Activity) chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(chooser) }
            PdfExportResult(
                file = outFile,
                sharedViaFileProvider = false,
                message = "PDF kaydedildi (files/pdf/${outFile.name}). Doğrudan PDF paylaşımı için AndroidManifest'e FileProvider eklenmelidir."
            )
        }
    }
}
