package com.myagent.assistant

import android.content.Context
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import java.io.ByteArrayOutputStream

/** On-device PDF creation uses Android's PDF renderer; text extraction uses PDFBox-Android. */
object PdfFileEngine {
    fun createPdf(context: Context, text: String, title: String = "Muntasir document"): ByteArray {
        require(text.isNotBlank() && PdfInputPolicy.acceptsDocumentLength(text.length)) {
            "PDF-এর লেখা ১ থেকে ২,০০,০০০ অক্ষরের মধ্যে হতে হবে।"
        }
        val pageWidth = 595
        val pageHeight = 842
        val margin = 42f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.BLACK
            textSize = 11f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }
        val titlePaint = Paint(paint).apply { textSize = 16f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
        val lineHeight = 17f
        val maxWidth = pageWidth - margin * 2
        val lines = mutableListOf<String>()
        text.lines().forEach { raw ->
            if (raw.isEmpty()) { lines.add(""); return@forEach }
            var line = StringBuilder()
            raw.split(Regex("\\s+")).forEach { word ->
                val candidate = if (line.isEmpty()) word else line.toString() + " " + word
                if (paint.measureText(candidate) > maxWidth && line.isNotEmpty()) {
                    lines.add(line.toString()); line = StringBuilder(word)
                } else {
                    if (line.isNotEmpty()) line.append(' ')
                    line.append(word)
                }
            }
            if (line.isNotEmpty()) lines.add(line.toString())
        }
        val requiredPages = PdfInputPolicy.requiredPageCount(lines.size)
        require(PdfInputPolicy.acceptsPageCount(requiredPages)) {
            "PDF সর্বোচ্চ ৫০০ পৃষ্ঠা হতে পারবে।"
        }
        val document = PdfDocument()
        var pageNumber = 1
        var index = 0
        while (index < lines.size || pageNumber == 1) {
            val info = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
            val page = document.startPage(info)
            var y = 56f
            if (pageNumber == 1) { page.canvas.drawText(title.take(80), margin, y, titlePaint); y += 30f }
            while (index < lines.size && y < pageHeight - margin) {
                page.canvas.drawText(lines[index], margin, y, paint)
                y += lineHeight
                index++
            }
            document.finishPage(page)
            pageNumber++
            if (pageNumber > 500) break
        }
        val out = ByteArrayOutputStream()
        return try {
            document.writeTo(out)
            out.toByteArray()
        } finally {
            document.close()
        }
    }

    fun extractText(context: Context, bytes: ByteArray, maxChars: Int = 50000): String {
        require(PdfInputPolicy.acceptsInputSize(bytes.size)) {
            "PDF ফাইল খালি অথবা ২৫ MB-এর বেশি।"
        }
        require(PdfInputPolicy.acceptsExtractLimit(maxChars)) {
            "PDF থেকে পড়ার অক্ষরসীমা ১ থেকে ২,০০,০০০-এর মধ্যে হতে হবে।"
        }
        PDFBoxBootstrap.ensureInitialized(context)
        val document = com.tom_roush.pdfbox.pdmodel.PDDocument.load(bytes)
        return try {
            com.tom_roush.pdfbox.text.PDFTextStripper().getText(document).take(maxChars)
        } finally { document.close() }
    }
}

private object PDFBoxBootstrap {
    @Volatile private var initialized = false
    @Synchronized fun ensureInitialized(context: Context) {
        if (!initialized) {
            com.tom_roush.pdfbox.android.PDFBoxResourceLoader.init(context.applicationContext)
            initialized = true
        }
    }
}
