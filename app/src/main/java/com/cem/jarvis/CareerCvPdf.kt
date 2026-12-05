package com.cem.jarvis

import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import java.io.File
import java.io.OutputStream

/** A4 CV PDF'i; yalniz cihazda uretilir. */
object CareerCvPdf {
    private const val WIDTH = 595
    private const val HEIGHT = 842
    private const val MARGIN = 48f
    /** Baslik sayfa sonuna bu kadar yer kalmadan yazilmaz (baslik tek basina kalmasin). */
    private const val HEADING_MIN_ROOM = 60f

    /**
     * Yarim PDF kalmasin: once ayni klasorde gecici dosyaya yazar, basariyla bitince hedefin uzerine tasir.
     * Hata olursa gecici dosya silinir ve mevcut hedef dosyaya dokunulmaz.
     */
    fun writeToFile(blocks: List<CareerCvDocument.Block>, target: File) {
        val tmp = File(target.parentFile, target.name + ".tmp")
        try {
            tmp.outputStream().use { write(blocks, it) }
            if (target.exists() && !target.delete()) throw java.io.IOException("Eski dosya silinemedi")
            if (!tmp.renameTo(target)) throw java.io.IOException("Gecici dosya yeniden adlandirilamadi")
        } catch (e: Exception) {
            tmp.delete()
            throw e
        }
    }

    fun write(blocks: List<CareerCvDocument.Block>, out: OutputStream) {
        val doc = PdfDocument()
        try {
            var number = 1
            var page = doc.startPage(PdfDocument.PageInfo.Builder(WIDTH, HEIGHT, number).create())
            var y = MARGIN
            for (block in blocks) {
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = 0xFF1A1A2E.toInt()
                    textSize = when (block.kind) {
                        CareerCvDocument.Kind.TITLE -> 20f
                        CareerCvDocument.Kind.HEADING -> 12.5f
                        CareerCvDocument.Kind.BODY -> 10.5f
                    }
                    typeface = if (block.kind == CareerCvDocument.Kind.BODY) Typeface.DEFAULT else Typeface.DEFAULT_BOLD
                }
                if (block.kind == CareerCvDocument.Kind.HEADING) {
                    if (y + 12f + HEADING_MIN_ROOM > HEIGHT - MARGIN) {
                        doc.finishPage(page)
                        number++
                        page = doc.startPage(PdfDocument.PageInfo.Builder(WIDTH, HEIGHT, number).create())
                        y = MARGIN
                    } else {
                        y += 12f
                    }
                }
                for (line in CareerCvDocument.wrap(block.text, WIDTH - 2 * MARGIN, paint::measureText)) {
                    if (y + paint.textSize > HEIGHT - MARGIN) {
                        doc.finishPage(page)
                        number++
                        page = doc.startPage(PdfDocument.PageInfo.Builder(WIDTH, HEIGHT, number).create())
                        y = MARGIN
                    }
                    y += paint.textSize
                    page.canvas.drawText(line, MARGIN, y, paint)
                    y += paint.textSize * 0.45f
                }
                if (block.kind == CareerCvDocument.Kind.HEADING) {
                    page.canvas.drawLine(MARGIN, y, WIDTH - MARGIN, y, paint)
                    y += 4f
                }
            }
            doc.finishPage(page)
            doc.writeTo(out)
        } finally {
            doc.close()
        }
    }
}
