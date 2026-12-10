package com.example.data

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

object PdfSheetExporter {
    private const val PAGE_WIDTH = 595 // A4 width in points (72 dpi)
    private const val PAGE_HEIGHT = 842 // A4 height in points (72 dpi)
    private const val MARGIN = 36f
    private const val CONTENT_WIDTH = PAGE_WIDTH - (MARGIN * 2)
    private const val MAX_PAGES = 2

    fun exportToPdfFile(context: Context, sheet: StudySheet): File {
        val pdfDir = File(context.cacheDir, "pdfs").apply { mkdirs() }
        val safeName = sheet.title
            .replace(Regex("[^a-zA-Z0-9_-]"), "_")
            .take(40)
            .ifBlank { "fiche" }
        val file = File(pdfDir, "${safeName}_${System.currentTimeMillis()}.pdf")

        val document = PdfDocument()
        try {
            renderSheetIntoPdf(document, sheet)
            FileOutputStream(file).use { out ->
                document.writeTo(out)
            }
        } finally {
            document.close()
        }
        return file
    }

    fun sharePdf(context: Context, sheet: StudySheet) {
        val file = exportToPdfFile(context, sheet)
        val uri: Uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, sheet.title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(
            Intent.createChooser(shareIntent, "Partager ou ouvrir la fiche PDF")
        )
    }

    fun printSheet(context: Context, sheet: StudySheet) {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val file = exportToPdfFile(context, sheet)
        val jobName = "FicheCahier - ${sheet.title}"
        printManager.print(
            jobName,
            object : PrintDocumentAdapter() {
                override fun onLayout(
                    oldAttributes: PrintAttributes?,
                    newAttributes: PrintAttributes?,
                    cancellationSignal: CancellationSignal?,
                    callback: LayoutResultCallback,
                    extras: android.os.Bundle?
                ) {
                    if (cancellationSignal?.isCanceled == true) {
                        callback.onLayoutCancelled()
                        return
                    }
                    val info = PrintDocumentInfo.Builder("${sheet.title}.pdf")
                        .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                        .setPageCount(sheet.estimatedPages.toInt().coerceIn(1, MAX_PAGES))
                        .build()
                    callback.onLayoutFinished(info, true)
                }

                override fun onWrite(
                    pages: Array<out PageRange>?,
                    destination: ParcelFileDescriptor,
                    cancellationSignal: CancellationSignal?,
                    callback: WriteResultCallback
                ) {
                    try {
                        FileInputStream(file).use { input ->
                            FileOutputStream(destination.fileDescriptor).use { output ->
                                input.copyTo(output)
                            }
                        }
                        callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                    } catch (e: Exception) {
                        callback.onWriteFailed(e.message)
                    }
                }
            },
            PrintAttributes.Builder()
                .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
                .build()
        )
    }

    private fun renderSheetIntoPdf(document: PdfDocument, sheet: StudySheet) {
        val indigoPaint = Paint().apply {
            color = Color.rgb(30, 58, 138)
            style = Paint.Style.FILL
        }
        val amberBgPaint = Paint().apply {
            color = Color.rgb(254, 243, 199)
            style = Paint.Style.FILL
        }
        val boxStrokePaint = Paint().apply {
            color = Color.rgb(203, 213, 225)
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 15f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        }
        val subtitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(224, 231, 255)
            textSize = 9.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val sectionPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(30, 58, 138)
            textSize = 11.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(26, 28, 35)
            textSize = 9.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val boldBodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(26, 28, 35)
            textSize = 9.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val footerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(100, 116, 139)
            textSize = 8f
        }

        var pageNumber = 1
        var page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
        var canvas = page.canvas
        var y = MARGIN

        // Header Banner
        canvas.drawRoundRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + 58f, 8f, 8f, indigoPaint)
        drawWrappedText(canvas, sheet.title, titlePaint, MARGIN + 12f, y + 10f, CONTENT_WIDTH - 24f)
        val badgeText = "${sheet.resolvedSheetType().titleFr}  •  Classe : ${sheet.gradeLevel}  •  ${sheet.subject}"
        canvas.drawText(badgeText, MARGIN + 12f, y + 46f, subtitlePaint)
        y += 68f

        fun ensureSpace(neededHeight: Float): Boolean {
            if (y + neededHeight <= PAGE_HEIGHT - MARGIN - 20f) return true
            if (pageNumber >= MAX_PAGES) return false
            canvas.drawText("Page $pageNumber / ${sheet.estimatedPages.coerceIn(1, 2)}", MARGIN, PAGE_HEIGHT - 18f, footerPaint)
            document.finishPage(page)
            pageNumber++
            page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
            canvas = page.canvas
            y = MARGIN
            return true
        }

        fun drawSection(header: String, blocks: List<Pair<String?, String>>, highlight: Boolean = false) {
            if (blocks.isEmpty()) return
            if (!ensureSpace(40f)) return
            y += 4f
            canvas.drawText(header, MARGIN, y + 12f, sectionPaint)
            y += 18f
            for ((label, content) in blocks) {
                val combined = if (!label.isNullOrBlank()) "• $label : $content" else content
                val layout = StaticLayout.Builder.obtain(
                    combined, 0, combined.length, bodyPaint, (CONTENT_WIDTH - 12f).toInt()
                ).setLineSpacing(2f, 1f).build()
                if (!ensureSpace(layout.height + 8f)) return
                if (highlight) {
                    canvas.drawRoundRect(
                        MARGIN, y, PAGE_WIDTH - MARGIN, y + layout.height + 8f, 6f, 6f, amberBgPaint
                    )
                }
                canvas.save()
                canvas.translate(MARGIN + 6f, y + 4f)
                layout.draw(canvas)
                canvas.restore()
                y += layout.height + 8f
            }
            y += 4f
        }

        if (sheet.curriculumNote.isNotBlank()) {
            drawSection("Programme en vigueur (${sheet.gradeLevel})", listOf(null to sheet.curriculumNote))
        }

        if (sheet.missingElements.isNotEmpty()) {
            drawSection(
                "Éléments manquants ajoutés automatiquement",
                sheet.missingElements.map { "•" to it },
                highlight = true
            )
        }

        if (sheet.vocabulary.isNotEmpty()) {
            drawSection(
                "Vocabulaire et définitions",
                sheet.vocabulary.map { it.term to it.definition }
            )
        }

        if (sheet.lessonSummary.isNotBlank()) {
            drawSection("Leçon & Trace écrite", listOf(null to sheet.lessonSummary))
        }

        if (sheet.fillInBlanks.isNotEmpty()) {
            val items = sheet.fillInBlanks.mapIndexed { idx, b -> "${idx + 1}" to b.textWithBlanks }
            drawSection("Trace écrite à trous", items)
            val answers = sheet.fillInBlanks.mapIndexed { idx, b -> "${idx + 1}: ${b.answerKey}" }.joinToString("  |  ")
            drawSection("Mots / Réponses (corrigé)", listOf(null to answers))
        }

        val visual = sheet.visualAid
        if (visual.resolvedKind() != VisualAidKind.NONE && (visual.title.isNotBlank() || visual.instructions.isNotBlank())) {
            val visualBlocks = mutableListOf<Pair<String?, String>>()
            if (visual.title.isNotBlank()) visualBlocks.add("Titre" to visual.title)
            if (visual.instructions.isNotBlank()) visualBlocks.add("Consigne" to visual.instructions)
            if (visual.documentText.isNotBlank()) visualBlocks.add("Support" to visual.documentText)
            if (visual.labelsToPlace.isNotEmpty()) {
                visualBlocks.add("Repères / Questions" to visual.labelsToPlace.joinToString(" • "))
            }
            drawSection(visual.resolvedKind().labelFr, visualBlocks)
            if (ensureSpace(70f)) {
                canvas.drawRoundRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + 60f, 6f, 6f, boxStrokePaint)
                canvas.drawText("Espace pour compléter / tracer :", MARGIN + 10f, y + 16f, boldBodyPaint)
                y += 68f
            }
        }

        if (sheet.exercises.isNotEmpty()) {
            val similar = sheet.exercises.filter { it.resolvedCategory() == ExerciseCategory.SIMILAR }
            val comp = sheet.exercises.filter { it.resolvedCategory() == ExerciseCategory.COMPLEMENTARY }
            if (similar.isNotEmpty()) {
                drawSection("Exercices similaires", similar.map { it.title to it.prompt })
            }
            if (comp.isNotEmpty()) {
                drawSection("Exercices complémentaires", comp.map { it.title to it.prompt })
            }
            val corrections = sheet.exercises.filter { it.correction.isNotBlank() }
                .map { it.title to it.correction }
            if (corrections.isNotEmpty()) {
                drawSection("Éléments de correction", corrections)
            }
        }

        canvas.drawText(
            "FicheCahier • Page $pageNumber / ${sheet.estimatedPages.coerceIn(1, 2)}",
            MARGIN,
            PAGE_HEIGHT - 18f,
            footerPaint
        )
        document.finishPage(page)
    }

    private fun drawWrappedText(
        canvas: Canvas,
        text: String,
        paint: TextPaint,
        x: Float,
        y: Float,
        maxWidth: Float
    ) {
        val layout = StaticLayout.Builder.obtain(
            text, 0, text.length, paint, maxWidth.toInt()
        ).setMaxLines(2).build()
        canvas.save()
        canvas.translate(x, y)
        layout.draw(canvas)
        canvas.restore()
    }
}
