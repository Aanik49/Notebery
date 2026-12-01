package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.NavigateBefore
import androidx.compose.material.icons.automirrored.filled.NavigateNext
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.CanvasSticker
import com.example.data.local.DrawingStroke
import com.example.data.local.NotePayloadCodec
import com.example.data.local.PaperTemplate
import com.example.data.local.StudyTapeMask
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class PdfRenderResult(
    val bitmap: Bitmap?,
    val pageCount: Int,
    val error: String? = null
)

suspend fun renderPdfPageBitmap(context: Context, uriString: String, pageIndex: Int): PdfRenderResult =
    withContext(Dispatchers.IO) {
        try {
            val uri = Uri.parse(uriString)
            val pfd = context.contentResolver.openFileDescriptor(uri, "r")
                ?: return@withContext PdfRenderResult(null, 0, "Unable to open PDF file. Re-import it from your device.")
            pfd.use { descriptor ->
                PdfRenderer(descriptor).use { renderer ->
                    val count = renderer.pageCount
                    if (count <= 0) return@withContext PdfRenderResult(null, 0, "PDF has no pages.")
                    val safeIndex = pageIndex.coerceIn(0, count - 1)
                    renderer.openPage(safeIndex).use { page ->
                        val scale = 2
                        val width = (page.width * scale).coerceAtMost(1440)
                        val height = (page.height * scale).coerceAtMost(2048)
                        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                        bitmap.eraseColor(android.graphics.Color.WHITE)
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        PdfRenderResult(bitmap, count, null)
                    }
                }
            }
        } catch (e: Exception) {
            PdfRenderResult(null, 0, e.localizedMessage ?: "Failed to render PDF page.")
        }
    }

@Composable
fun PdfAnnotationStudio(
    pdfUri: String,
    strokes: List<DrawingStroke>,
    studyTapes: List<StudyTapeMask>,
    stickers: List<CanvasSticker>,
    onPickPdf: () -> Unit,
    onStrokesChanged: (List<DrawingStroke>) -> Unit,
    onStudyTapesChanged: (List<StudyTapeMask>) -> Unit,
    onStickersChanged: (List<CanvasSticker>) -> Unit,
    onAskAiAboutPage: (Bitmap, Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var currentPage by remember(pdfUri) { mutableIntStateOf(0) }
    var totalPages by remember(pdfUri) { mutableIntStateOf(0) }
    var pageBitmap by remember(pdfUri) { mutableStateOf<Bitmap?>(null) }
    var renderError by remember(pdfUri) { mutableStateOf<String?>(null) }
    var isLoading by remember(pdfUri) { mutableStateOf(false) }

    LaunchedEffect(pdfUri, currentPage) {
        if (pdfUri.isBlank()) return@LaunchedEffect
        isLoading = true
        val result = renderPdfPageBitmap(context, pdfUri, currentPage)
        pageBitmap = result.bitmap
        totalPages = result.pageCount
        renderError = result.error
        isLoading = false
    }

    if (pdfUri.isBlank()) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(72.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Default.PictureAsPdf,
                        contentDescription = "Import PDF",
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(36.dp)
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            Text("PDF Study & Annotation Studio", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(6.dp))
            Text(
                "Import lecture slides, textbooks, or worksheets to highlight, place stickers & Study Tape, and ask Noteberry AI about any page.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(20.dp))
            Button(
                onClick = onPickPdf,
                modifier = Modifier.testTag("import_pdf_button")
            ) {
                Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.size(8.dp))
                Text("Import PDF Document")
            }
        }
        return
    }

    Column(modifier = modifier.fillMaxSize()) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { if (currentPage > 0) currentPage-- },
                        enabled = currentPage > 0
                    ) {
                        Icon(Icons.AutoMirrored.Filled.NavigateBefore, contentDescription = "Previous page")
                    }
                    Text(
                        text = if (totalPages > 0) "Page ${currentPage + 1} / $totalPages" else "PDF",
                        style = MaterialTheme.typography.labelLarge
                    )
                    IconButton(
                        onClick = { if (currentPage < totalPages - 1) currentPage++ },
                        enabled = currentPage < totalPages - 1
                    ) {
                        Icon(Icons.AutoMirrored.Filled.NavigateNext, contentDescription = "Next page")
                    }
                }

                FilledTonalButton(
                    onClick = { pageBitmap?.let { onAskAiAboutPage(it, currentPage + 1) } },
                    enabled = pageBitmap != null,
                    modifier = Modifier.testTag("pdf_ask_ai_button")
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.size(6.dp))
                    Text("AI Read Page")
                }
            }
        }

        if (isLoading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else if (renderError != null) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(renderError!!, color = MaterialTheme.colorScheme.error)
                Spacer(Modifier.height(12.dp))
                Button(onClick = onPickPdf) { Text("Pick PDF Again") }
            }
        } else {
            Box(modifier = Modifier.fillMaxSize()) {
                pageBitmap?.let { bmp ->
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "PDF page ${currentPage + 1}",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(top = 138.dp, start = 12.dp, end = 12.dp, bottom = 4.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color.White)
                    )
                }

                HandwritingCanvasStudio(
                    strokes = strokes,
                    studyTapes = studyTapes,
                    stickers = stickers,
                    paperTemplate = PaperTemplate.BLANK,
                    pageIndex = NotePayloadCodec.PDF_PAGE_OFFSET + currentPage,
                    paperBackgroundColor = Color.Transparent,
                    isTransparentOverlay = true,
                    onStrokesChanged = onStrokesChanged,
                    onStudyTapesChanged = onStudyTapesChanged,
                    onStickersChanged = onStickersChanged,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}
