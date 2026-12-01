package com.example.export

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import com.example.data.local.CanvasSticker
import com.example.data.local.DrawingStroke
import com.example.data.local.DrawingTool
import com.example.data.local.NoteEntity
import com.example.data.local.NotePayloadCodec
import com.example.data.local.PaperTemplate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/**
 * Zero-permission Noteberry Exporter:
 * Generates multi-page PDF documents or crisp PNG images into cacheDir/exports and
 * invokes Android's Share Sheet via FileProvider.
 */
object ExportShareHelper {
    private const val PAGE_WIDTH = 1240
    private const val PAGE_HEIGHT = 1754

    suspend fun exportNoteAsPdfAndShare(context: Context, note: NoteEntity): Result<Unit> =
        withContext(Dispatchers.IO) {
            try {
                val exportsDir = File(context.cacheDir, "exports").apply { mkdirs() }
                val safeName = note.title.ifBlank { "noteberry_note" }
                    .replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
                    .take(40)
                val outFile = File(exportsDir, "${safeName}.pdf")

                val pdf = PdfDocument()
                var pdfPageNumber = 1

                // Page 1: Rich text, checklists, tags, OCR & AI summary
                val hasTextContent = note.title.isNotBlank() || note.body.isNotBlank() ||
                    note.checklistJson.isNotBlank() || note.ocrText.isNotBlank() || note.aiSummary.isNotBlank()

                if (hasTextContent || note.strokesJson.isBlank()) {
                    val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pdfPageNumber++).create()
                    val page = pdf.startPage(pageInfo)
                    drawTextNotePage(page.canvas, note)
                    pdf.finishPage(page)
                }

                // Subsequent pages: Every sketch page with strokes or stickers
                val allStrokes = NotePayloadCodec.decodeStrokes(note.strokesJson)
                val allStickers = NotePayloadCodec.decodeStickers(note.stickersJson)
                val sketchPages = (0 until note.sketchPageCount.coerceAtLeast(1)).filter { pIdx ->
                    allStrokes.any { it.pageIndex == pIdx } || allStickers.any { it.pageIndex == pIdx }
                }
                sketchPages.forEach { pageIdx ->
                    val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pdfPageNumber++).create()
                    val page = pdf.startPage(pageInfo)
                    drawSketchPageOnCanvas(
                        canvas = page.canvas,
                        template = note.templateEnum,
                        strokes = allStrokes.filter { it.pageIndex == pageIdx },
                        stickers = allStickers.filter { it.pageIndex == pageIdx },
                        headerLabel = "${note.title.ifBlank { "Noteberry Sketch" }} — Page ${pageIdx + 1}"
                    )
                    pdf.finishPage(page)
                }

                FileOutputStream(outFile).use { fos -> pdf.writeTo(fos) }
                pdf.close()

                withContext(Dispatchers.Main) {
                    launchShareIntent(context, outFile, "application/pdf", "Share Noteberry PDF")
                }
                Result.success(Unit)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun exportNoteAsPngAndShare(
        context: Context,
        note: NoteEntity,
        preferSketchPageIndex: Int? = null
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val exportsDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val safeName = note.title.ifBlank { "noteberry_page" }
                .replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
                .take(40)
            val outFile = File(exportsDir, "${safeName}.png")

            val bitmap = Bitmap.createBitmap(PAGE_WIDTH, PAGE_HEIGHT, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)

            val allStrokes = NotePayloadCodec.decodeStrokes(note.strokesJson)
            val allStickers = NotePayloadCodec.decodeStickers(note.stickersJson)

            if (preferSketchPageIndex != null) {
                drawSketchPageOnCanvas(
                    canvas = canvas,
                    template = note.templateEnum,
                    strokes = allStrokes.filter { it.pageIndex == preferSketchPageIndex },
                    stickers = allStickers.filter { it.pageIndex == preferSketchPageIndex },
                    headerLabel = "${note.title.ifBlank { "Noteberry Sketch" }} — Page ${preferSketchPageIndex + 1}"
                )
            } else {
                drawTextNotePage(canvas, note)
            }

            FileOutputStream(outFile).use { fos ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 95, fos)
            }
            bitmap.recycle()

            withContext(Dispatchers.Main) {
                launchShareIntent(context, outFile, "image/png", "Share Noteberry Image")
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun launchShareIntent(context: Context, file: File, mimeType: String, chooserTitle: String) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(shareIntent, chooserTitle).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    private fun drawTextNotePage(canvas: Canvas, note: NoteEntity) {
        canvas.drawColor(Color.parseColor("#FFFBF7"))

        val margin = 84f
        val contentWidth = (PAGE_WIDTH - margin * 2).toInt()
        var cursorY = 96f

        // Brand bar
        val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#7C3AED")
            textSize = 26f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText("NOTEBERRY", margin, cursorY, accentPaint)
        cursorY += 54f

        // Title
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1D1829")
            textSize = 54f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        cursorY = drawMultiline(canvas, note.title.ifBlank { "Untitled Note" }, titlePaint, margin, cursorY, contentWidth) + 16f

        // Metadata line
        val metaParts = buildList {
            add("Folder: ${note.folder}")
            if (note.plannerDate.isNotBlank()) add("Date: ${note.plannerDate}")
            if (note.tags.isNotEmpty()) add(note.tags.joinToString(" ") { "#$it" })
        }
        val metaPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#6D28D9")
            textSize = 26f
        }
        cursorY = drawMultiline(canvas, metaParts.joinToString("  •  "), metaPaint, margin, cursorY, contentWidth) + 22f

        // Divider
        val linePaint = Paint().apply {
            color = Color.parseColor("#E5DCF5")
            strokeWidth = 3f
        }
        canvas.drawLine(margin, cursorY, PAGE_WIDTH - margin, cursorY, linePaint)
        cursorY += 32f

        // Body
        if (note.body.isNotBlank()) {
            val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#241F33")
                textSize = 31f
            }
            val cleanedBody = note.body
                .replace(Regex("\\*\\*(.*?)\\*\\*"), "$1")
                .replace(Regex("==(.*?)=="), "[$1]")
            cursorY = drawMultiline(canvas, cleanedBody, bodyPaint, margin, cursorY, contentWidth) + 28f
        }

        // Checklists
        val checklist = NotePayloadCodec.decodeChecklist(note.checklistJson)
        if (checklist.isNotEmpty() && cursorY < PAGE_HEIGHT - 160f) {
            val secPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#7C3AED")
                textSize = 32f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            cursorY = drawMultiline(canvas, "Checklist", secPaint, margin, cursorY, contentWidth) + 10f
            val itemPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#241F33")
                textSize = 29f
            }
            val lines = checklist.joinToString("\n") { item ->
                val box = if (item.checked) "[x]" else "[ ]"
                "$box ${item.text}"
            }
            cursorY = drawMultiline(canvas, lines, itemPaint, margin, cursorY, contentWidth) + 26f
        }

        // OCR & AI Summary
        if (note.aiSummary.isNotBlank() && cursorY < PAGE_HEIGHT - 160f) {
            val secPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#059669")
                textSize = 30f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            cursorY = drawMultiline(canvas, "AI Study Summary", secPaint, margin, cursorY, contentWidth) + 8f
            val sumPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#374151")
                textSize = 27f
            }
            cursorY = drawMultiline(canvas, note.aiSummary, sumPaint, margin, cursorY, contentWidth) + 24f
        }

        if (note.ocrText.isNotBlank() && cursorY < PAGE_HEIGHT - 120f) {
            val secPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#5B21B6")
                textSize = 28f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            cursorY = drawMultiline(canvas, "Handwriting OCR", secPaint, margin, cursorY, contentWidth) + 8f
            val ocrPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#4B5563")
                textSize = 25f
            }
            drawMultiline(canvas, note.ocrText, ocrPaint, margin, cursorY, contentWidth)
        }
    }

    private fun drawSketchPageOnCanvas(
        canvas: Canvas,
        template: PaperTemplate,
        strokes: List<DrawingStroke>,
        stickers: List<CanvasSticker>,
        headerLabel: String
    ) {
        canvas.drawColor(Color.parseColor("#FFFBF7"))

        // Draw paper template lines
        val guidePaint = Paint().apply {
            color = Color.parseColor("#E5DCF5")
            strokeWidth = 2f
        }
        when (template) {
            PaperTemplate.BLANK -> Unit
            PaperTemplate.LINED -> {
                var y = 120f
                while (y < PAGE_HEIGHT) {
                    canvas.drawLine(0f, y, PAGE_WIDTH.toFloat(), y, guidePaint)
                    y += 72f
                }
            }
            PaperTemplate.GRID -> {
                var x = 60f
                while (x < PAGE_WIDTH) {
                    canvas.drawLine(x, 0f, x, PAGE_HEIGHT.toFloat(), guidePaint)
                    x += 60f
                }
                var y = 60f
                while (y < PAGE_HEIGHT) {
                    canvas.drawLine(0f, y, PAGE_WIDTH.toFloat(), y, guidePaint)
                    y += 60f
                }
            }
            PaperTemplate.DOTTED -> {
                var y = 60f
                while (y < PAGE_HEIGHT) {
                    var x = 60f
                    while (x < PAGE_WIDTH) {
                        canvas.drawCircle(x, y, 3.5f, guidePaint)
                        x += 56f
                    }
                    y += 56f
                }
            }
            PaperTemplate.CORNELL -> {
                val marginPaint = Paint().apply {
                    color = Color.parseColor("#FB7185")
                    strokeWidth = 4f
                }
                val cueX = PAGE_WIDTH * 0.28f
                val summaryY = PAGE_HEIGHT * 0.80f
                val headerY = PAGE_HEIGHT * 0.10f
                var y = headerY + 64f
                while (y < summaryY) {
                    canvas.drawLine(cueX, y, PAGE_WIDTH.toFloat(), y, guidePaint)
                    y += 64f
                }
                canvas.drawLine(0f, headerY, PAGE_WIDTH.toFloat(), headerY, marginPaint)
                canvas.drawLine(cueX, headerY, cueX, summaryY, marginPaint)
                canvas.drawLine(0f, summaryY, PAGE_WIDTH.toFloat(), summaryY, marginPaint)
            }
        }

        // Subtle footer header
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#7C3AED")
            textSize = 24f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText(headerLabel, 48f, 52f, labelPaint)

        // Draw ink strokes
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        strokes.forEach { stroke ->
            if (stroke.points.isEmpty()) return@forEach
            paint.color = if (stroke.tool == DrawingTool.ERASER) Color.parseColor("#FFFBF7") else stroke.colorArgb.toInt()
            paint.alpha = when (stroke.tool) {
                DrawingTool.HIGHLIGHTER -> 90
                DrawingTool.PENCIL -> 185
                else -> 255
            }
            paint.strokeWidth = when (stroke.tool) {
                DrawingTool.HIGHLIGHTER -> stroke.strokeWidth * 4.0f
                DrawingTool.ERASER -> stroke.strokeWidth * 4.2f
                else -> stroke.strokeWidth * 1.8f
            }
            val path = Path()
            val first = stroke.points.first()
            path.moveTo(first.x * PAGE_WIDTH, first.y * PAGE_HEIGHT)
            stroke.points.drop(1).forEach { pt ->
                path.lineTo(pt.x * PAGE_WIDTH, pt.y * PAGE_HEIGHT)
            }
            canvas.drawPath(path, paint)
        }

        // Draw stickers
        stickers.forEach { st ->
            val cx = st.xFraction * PAGE_WIDTH
            val cy = st.yFraction * PAGE_HEIGHT
            val pillW = 156f * st.scale
            val pillH = 62f * st.scale
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = st.kind.colorArgb.toInt() }
            val rect = RectF(cx - pillW / 2f, cy - pillH / 2f, cx + pillW / 2f, cy + pillH / 2f)
            canvas.drawRoundRect(rect, 24f, 24f, bgPaint)

            val txtPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 26f * st.scale
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText(st.kind.badgeText, cx, cy + (txtPaint.textSize * 0.35f), txtPaint)
        }
    }

    private fun drawMultiline(
        canvas: Canvas,
        text: String,
        paint: TextPaint,
        x: Float,
        y: Float,
        width: Int
    ): Float {
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(6f, 1.1f)
            .build()
        canvas.save()
        canvas.translate(x, y)
        layout.draw(canvas)
        canvas.restore()
        return y + layout.height
    }
}
