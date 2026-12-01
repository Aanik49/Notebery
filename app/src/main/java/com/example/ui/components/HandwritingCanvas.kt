package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint as AndroidPaint
import android.graphics.Path as AndroidPath
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AddReaction
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FormatPaint
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.PanTool
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.data.local.CanvasSticker
import com.example.data.local.DrawingStroke
import com.example.data.local.DrawingTool
import com.example.data.local.PaperTemplate
import com.example.data.local.StickerKind
import com.example.data.local.StrokePoint
import com.example.data.local.StudyTapeMask
import java.util.UUID
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

private val InkPalette = listOf(
    0xFF1D1829L, // Charcoal Ink
    0xFF7C3AEDL, // Berry Violet
    0xFFE11D48L, // Strawberry Rose
    0xFF059669L, // Leaf Mint
    0xFF2563EBL, // Cobalt Blue
    0xFFF59E0BL, // Honey Gold
    0xFFEC4899L, // Blossom Pink
    0xFFFFFFFFL  // Chalk White
)

fun snapRoughStrokeToShape(rawPoints: List<StrokePoint>): List<StrokePoint> {
    if (rawPoints.size < 4) return rawPoints
    val first = rawPoints.first()
    val last = rawPoints.last()
    val minX = rawPoints.minOf { it.x }
    val maxX = rawPoints.maxOf { it.x }
    val minY = rawPoints.minOf { it.y }
    val maxY = rawPoints.maxOf { it.y }
    val width = maxX - minX
    val height = maxY - minY
    val diag = hypot(width.toDouble(), height.toDouble()).toFloat().coerceAtLeast(1f)
    val endDist = hypot((last.x - first.x).toDouble(), (last.y - first.y).toDouble()).toFloat()

    if (endDist > diag * 0.65f) {
        return listOf(first, last)
    }

    val cx = (minX + maxX) / 2f
    val cy = (minY + maxY) / 2f
    val rx = (width / 2f).coerceAtLeast(0.01f)
    val ry = (height / 2f).coerceAtLeast(0.01f)

    val avgRadialErr = rawPoints.map { p ->
        val nx = (p.x - cx) / rx
        val ny = (p.y - cy) / ry
        abs(hypot(nx.toDouble(), ny.toDouble()) - 1.0)
    }.average()

    return if (avgRadialErr < 0.22) {
        (0..36).map { i ->
            val angle = (i / 36.0) * Math.PI * 2.0
            StrokePoint(
                x = (cx + rx * cos(angle)).toFloat(),
                y = (cy + ry * sin(angle)).toFloat()
            )
        }
    } else {
        listOf(
            StrokePoint(minX, minY),
            StrokePoint(maxX, minY),
            StrokePoint(maxX, maxY),
            StrokePoint(minX, maxY),
            StrokePoint(minX, minY)
        )
    }
}

fun renderStrokesToBitmap(
    strokes: List<DrawingStroke>,
    widthPx: Int = 1080,
    heightPx: Int = 1440,
    backgroundColor: Int = android.graphics.Color.WHITE
): Bitmap {
    val bmp = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bmp)
    canvas.drawColor(backgroundColor)

    val paint = AndroidPaint().apply {
        isAntiAlias = true
        style = AndroidPaint.Style.STROKE
        strokeCap = AndroidPaint.Cap.ROUND
        strokeJoin = AndroidPaint.Join.ROUND
    }

    strokes.forEach { stroke ->
        if (stroke.points.isEmpty()) return@forEach
        paint.color = when (stroke.tool) {
            DrawingTool.ERASER -> backgroundColor
            else -> stroke.colorArgb.toInt()
        }
        paint.alpha = when (stroke.tool) {
            DrawingTool.HIGHLIGHTER -> 95
            DrawingTool.PENCIL -> 185
            else -> 255
        }
        paint.strokeWidth = when (stroke.tool) {
            DrawingTool.HIGHLIGHTER -> stroke.strokeWidth * 3.2f
            DrawingTool.ERASER -> stroke.strokeWidth * 3.5f
            else -> stroke.strokeWidth * 1.4f
        }

        val path = AndroidPath()
        val first = stroke.points.first()
        path.moveTo(first.x * widthPx, first.y * heightPx)
        stroke.points.drop(1).forEach { pt ->
            path.lineTo(pt.x * widthPx, pt.y * heightPx)
        }
        canvas.drawPath(path, paint)
    }
    return bmp
}

@Composable
fun HandwritingCanvasStudio(
    strokes: List<DrawingStroke>,
    studyTapes: List<StudyTapeMask>,
    stickers: List<CanvasSticker> = emptyList(),
    paperTemplate: PaperTemplate,
    pageIndex: Int = 0,
    paperBackgroundColor: Color,
    isTransparentOverlay: Boolean = false,
    onStrokesChanged: (List<DrawingStroke>) -> Unit,
    onStudyTapesChanged: (List<StudyTapeMask>) -> Unit,
    onStickersChanged: (List<CanvasSticker>) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var selectedTool by remember { mutableStateOf(DrawingTool.PEN) }
    var selectedColorArgb by remember { mutableStateOf(InkPalette.first()) }
    var strokeWidth by remember { mutableFloatStateOf(6f) }
    var showStickerTray by remember { mutableStateOf(false) }

    // Pan & Zoom state
    var zoomScale by remember(pageIndex) { mutableFloatStateOf(1f) }
    var panOffset by remember(pageIndex) { mutableStateOf(Offset.Zero) }

    // Lasso selection state
    var lassoPolygon by remember { mutableStateOf<List<StrokePoint>>(emptyList()) }
    var selectedStrokeIds by remember(pageIndex) { mutableStateOf<Set<String>>(emptySet()) }
    var isDraggingLassoSelection by remember { mutableStateOf(false) }
    var lassoDragDelta by remember { mutableStateOf(StrokePoint(0f, 0f)) }

    val undoStack = remember { mutableStateListOf<List<DrawingStroke>>() }
    val redoStack = remember { mutableStateListOf<List<DrawingStroke>>() }

    var activePoints by remember { mutableStateOf<List<StrokePoint>>(emptyList()) }
    var activeTapeStart by remember { mutableStateOf<StrokePoint?>(null) }
    var activeTapeEnd by remember { mutableStateOf<StrokePoint?>(null) }
    var canvasSize by remember { mutableStateOf(IntSize(1, 1)) }
    val revealedTapeIds = remember { mutableStateListOf<String>() }

    val pageStrokes = remember(strokes, pageIndex) { strokes.filter { it.pageIndex == pageIndex } }
    val pageTapes = remember(studyTapes, pageIndex) { studyTapes.filter { it.pageIndex == pageIndex } }
    val pageStickers = remember(stickers, pageIndex) { stickers.filter { it.pageIndex == pageIndex } }

    fun toNormalizedCanvasPoint(pos: Offset, size: IntSize): StrokePoint {
        val w = size.width.coerceAtLeast(1).toFloat()
        val h = size.height.coerceAtLeast(1).toFloat()
        val cx = w / 2f
        val cy = h / 2f
        val unscaledX = ((pos.x - panOffset.x - cx) / zoomScale) + cx
        val unscaledY = ((pos.y - panOffset.y - cy) / zoomScale) + cy
        return StrokePoint((unscaledX / w).coerceIn(0f, 1f), (unscaledY / h).coerceIn(0f, 1f))
    }

    val selectedBounds = remember(pageStrokes, selectedStrokeIds, lassoDragDelta) {
        val sel = pageStrokes.filter { it.id in selectedStrokeIds }
        if (sel.isEmpty()) null
        else {
            val allPts = sel.flatMap { it.points }
            if (allPts.isEmpty()) null
            else floatArrayOf(
                (allPts.minOf { it.x } + lassoDragDelta.x).coerceIn(0f, 1f),
                (allPts.minOf { it.y } + lassoDragDelta.y).coerceIn(0f, 1f),
                (allPts.maxOf { it.x } + lassoDragDelta.x).coerceIn(0f, 1f),
                (allPts.maxOf { it.y } + lassoDragDelta.y).coerceIn(0f, 1f)
            )
        }
    }

    Column(modifier = modifier) {
        // Drawing, Lasso, Sticker & Zoom Toolbar
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainer,
            shape = RoundedCornerShape(16.dp),
            tonalElevation = 2.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp)
        ) {
            Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    DrawingTool.entries.forEach { tool ->
                        val icon = when (tool) {
                            DrawingTool.PEN -> Icons.Default.Create
                            DrawingTool.HIGHLIGHTER -> Icons.Default.FormatPaint
                            DrawingTool.PENCIL -> Icons.Default.Edit
                            DrawingTool.ERASER -> Icons.Default.Brush
                            DrawingTool.SHAPE -> Icons.Default.AutoFixHigh
                            DrawingTool.LASSO -> Icons.Default.SelectAll
                            DrawingTool.STUDY_TAPE -> Icons.Default.VisibilityOff
                            DrawingTool.PAN_ZOOM -> Icons.Default.PanTool
                        }
                        FilterChip(
                            selected = selectedTool == tool,
                            onClick = {
                                selectedTool = tool
                                if (tool != DrawingTool.LASSO) selectedStrokeIds = emptySet()
                            },
                            label = { Text(tool.label, style = MaterialTheme.typography.labelMedium) },
                            leadingIcon = {
                                Icon(icon, contentDescription = tool.label, modifier = Modifier.size(16.dp))
                            },
                            modifier = Modifier.testTag("tool_${tool.name.lowercase()}")
                        )
                    }
                    FilterChip(
                        selected = showStickerTray,
                        onClick = { showStickerTray = !showStickerTray },
                        label = { Text("Stickers", style = MaterialTheme.typography.labelMedium) },
                        leadingIcon = {
                            Icon(Icons.Default.AddReaction, contentDescription = "Stickers", modifier = Modifier.size(16.dp))
                        },
                        modifier = Modifier.testTag("tool_stickers")
                    )
                }

                // Sticker Pack Tray
                if (showStickerTray) {
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        StickerKind.entries.forEach { kind ->
                            Surface(
                                color = Color(kind.colorArgb),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        val newSticker = CanvasSticker(
                                            kind = kind,
                                            xFraction = 0.25f + (pageStickers.size % 4) * 0.14f,
                                            yFraction = 0.22f + (pageStickers.size % 3) * 0.14f,
                                            scale = 1f,
                                            pageIndex = pageIndex
                                        )
                                        onStickersChanged(stickers + newSticker)
                                    }
                                    .testTag("sticker_add_${kind.name.lowercase()}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Star,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = kind.badgeText,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(6.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        InkPalette.forEach { colorVal ->
                            val isSelected = selectedColorArgb == colorVal
                            Box(
                                modifier = Modifier
                                    .size(if (isSelected) 26.dp else 20.dp)
                                    .clip(CircleShape)
                                    .background(Color(colorVal))
                                    .border(
                                        width = if (isSelected) 2.5.dp else 1.dp,
                                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                        shape = CircleShape
                                    )
                                    .clickable { selectedColorArgb = colorVal }
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = {
                                if (undoStack.isNotEmpty()) {
                                    redoStack.add(strokes)
                                    onStrokesChanged(undoStack.removeAt(undoStack.lastIndex))
                                }
                            },
                            enabled = undoStack.isNotEmpty(),
                            modifier = Modifier.testTag("canvas_undo_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Undo")
                        }
                        IconButton(
                            onClick = {
                                if (redoStack.isNotEmpty()) {
                                    undoStack.add(strokes)
                                    onStrokesChanged(redoStack.removeAt(redoStack.lastIndex))
                                }
                            },
                            enabled = redoStack.isNotEmpty(),
                            modifier = Modifier.testTag("canvas_redo_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = "Redo")
                        }
                        IconButton(
                            onClick = {
                                undoStack.add(strokes)
                                redoStack.clear()
                                selectedStrokeIds = emptySet()
                                onStrokesChanged(strokes.filterNot { it.pageIndex == pageIndex })
                                onStudyTapesChanged(studyTapes.filterNot { it.pageIndex == pageIndex })
                                onStickersChanged(stickers.filterNot { it.pageIndex == pageIndex })
                            },
                            modifier = Modifier.testTag("canvas_clear_button")
                        ) {
                            Icon(Icons.Default.DeleteSweep, contentDescription = "Clear page")
                        }
                    }
                }

                // Tip size + Quick Zoom Controls
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "${strokeWidth.toInt()}px",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.width(34.dp)
                    )
                    Slider(
                        value = strokeWidth,
                        onValueChange = { strokeWidth = it },
                        valueRange = 2f..22f,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = { zoomScale = (zoomScale - 0.25f).coerceAtLeast(0.6f) },
                        modifier = Modifier.size(34.dp).testTag("canvas_zoom_out")
                    ) {
                        Icon(Icons.Default.ZoomOut, contentDescription = "Zoom out", modifier = Modifier.size(18.dp))
                    }
                    TextButton(
                        onClick = {
                            zoomScale = 1f
                            panOffset = Offset.Zero
                        },
                        modifier = Modifier.testTag("canvas_zoom_reset")
                    ) {
                        Text("${(zoomScale * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall)
                    }
                    IconButton(
                        onClick = { zoomScale = (zoomScale + 0.25f).coerceAtMost(3.0f) },
                        modifier = Modifier.size(34.dp).testTag("canvas_zoom_in")
                    ) {
                        Icon(Icons.Default.ZoomIn, contentDescription = "Zoom in", modifier = Modifier.size(18.dp))
                    }
                }

                // Lasso selection floating controls
                if (selectedStrokeIds.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.OpenWith, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                        Text(
                            "${selectedStrokeIds.size} selected (drag box to move)",
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.weight(1f)
                        )
                        AssistChip(
                            onClick = {
                                undoStack.add(strokes)
                                val dupes = strokes.filter { it.id in selectedStrokeIds }.map { st ->
                                    st.copy(
                                        id = UUID.randomUUID().toString(),
                                        points = st.points.map { p ->
                                            StrokePoint((p.x + 0.04f).coerceIn(0f, 1f), (p.y + 0.04f).coerceIn(0f, 1f))
                                        }
                                    )
                                }
                                onStrokesChanged(strokes + dupes)
                                selectedStrokeIds = dupes.map { it.id }.toSet()
                            },
                            label = { Text("Copy") },
                            leadingIcon = { Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp)) }
                        )
                        AssistChip(
                            onClick = {
                                undoStack.add(strokes)
                                onStrokesChanged(strokes.filterNot { it.id in selectedStrokeIds })
                                selectedStrokeIds = emptySet()
                            },
                            label = { Text("Delete") },
                            leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(14.dp)) }
                        )
                    }
                }
            }
        }

        // Interactive Zoomable / Pannable Paper, Ink, Lasso, Study Tape & Sticker Viewport
        val guideLineColor = MaterialTheme.colorScheme.outlineVariant
        val cornellMarginColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)
        val selectionColor = MaterialTheme.colorScheme.primary

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 12.dp, vertical = 4.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(if (isTransparentOverlay) Color.Transparent else paperBackgroundColor)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
                .onSizeChanged { canvasSize = it }
                .pointerInput(selectedTool) {
                    if (selectedTool == DrawingTool.PAN_ZOOM) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            val newScale = (zoomScale * zoom).coerceIn(0.6f, 3.0f)
                            zoomScale = newScale
                            panOffset = Offset(
                                x = (panOffset.x + pan.x).coerceIn(-size.width * 1.2f, size.width * 1.2f),
                                y = (panOffset.y + pan.y).coerceIn(-size.height * 1.2f, size.height * 1.2f)
                            )
                        }
                    }
                }
                .pointerInput(
                    selectedTool,
                    selectedColorArgb,
                    strokeWidth,
                    pageIndex,
                    strokes,
                    studyTapes,
                    zoomScale,
                    panOffset,
                    selectedStrokeIds
                ) {
                    if (selectedTool == DrawingTool.PAN_ZOOM) return@pointerInput
                    detectDragGestures(
                        onDragStart = { offset ->
                            val pt = toNormalizedCanvasPoint(offset, size)
                            when (selectedTool) {
                                DrawingTool.STUDY_TAPE -> {
                                    activeTapeStart = pt
                                    activeTapeEnd = pt
                                }
                                DrawingTool.LASSO -> {
                                    val b = selectedBounds
                                    if (b != null && pt.x in (b[0] - 0.04f)..(b[2] + 0.04f) &&
                                        pt.y in (b[1] - 0.04f)..(b[3] + 0.04f)
                                    ) {
                                        isDraggingLassoSelection = true
                                        lassoDragDelta = StrokePoint(0f, 0f)
                                    } else {
                                        isDraggingLassoSelection = false
                                        selectedStrokeIds = emptySet()
                                        lassoPolygon = listOf(pt)
                                    }
                                }
                                else -> {
                                    activePoints = listOf(pt)
                                }
                            }
                        },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            val pt = toNormalizedCanvasPoint(change.position, size)
                            when (selectedTool) {
                                DrawingTool.STUDY_TAPE -> activeTapeEnd = pt
                                DrawingTool.LASSO -> {
                                    if (isDraggingLassoSelection) {
                                        val dx = dragAmount.x / (size.width.coerceAtLeast(1) * zoomScale)
                                        val dy = dragAmount.y / (size.height.coerceAtLeast(1) * zoomScale)
                                        lassoDragDelta = StrokePoint(lassoDragDelta.x + dx, lassoDragDelta.y + dy)
                                    } else {
                                        lassoPolygon = lassoPolygon + pt
                                    }
                                }
                                else -> activePoints = activePoints + pt
                            }
                        },
                        onDragEnd = {
                            when (selectedTool) {
                                DrawingTool.STUDY_TAPE -> {
                                    val s = activeTapeStart
                                    val e = activeTapeEnd
                                    if (s != null && e != null) {
                                        val x = min(s.x, e.x)
                                        val y = min(s.y, e.y)
                                        val w = abs(e.x - s.x).coerceAtLeast(0.14f)
                                        val h = abs(e.y - s.y).coerceAtLeast(0.06f)
                                        onStudyTapesChanged(
                                            studyTapes + StudyTapeMask(
                                                xFraction = x,
                                                yFraction = y,
                                                widthFraction = w.coerceAtMost(1f - x),
                                                heightFraction = h.coerceAtMost(1f - y),
                                                pageIndex = pageIndex
                                            )
                                        )
                                    }
                                    activeTapeStart = null
                                    activeTapeEnd = null
                                }
                                DrawingTool.LASSO -> {
                                    if (isDraggingLassoSelection && (lassoDragDelta.x != 0f || lassoDragDelta.y != 0f)) {
                                        undoStack.add(strokes)
                                        redoStack.clear()
                                        val dx = lassoDragDelta.x
                                        val dy = lassoDragDelta.y
                                        val moved = strokes.map { st ->
                                            if (st.id in selectedStrokeIds) {
                                                st.copy(
                                                    points = st.points.map { p ->
                                                        StrokePoint(
                                                            (p.x + dx).coerceIn(0f, 1f),
                                                            (p.y + dy).coerceIn(0f, 1f)
                                                        )
                                                    }
                                                )
                                            } else st
                                        }
                                        onStrokesChanged(moved)
                                    } else if (lassoPolygon.size >= 3) {
                                        val minX = lassoPolygon.minOf { it.x }
                                        val maxX = lassoPolygon.maxOf { it.x }
                                        val minY = lassoPolygon.minOf { it.y }
                                        val maxY = lassoPolygon.maxOf { it.y }
                                        selectedStrokeIds = pageStrokes.filter { st ->
                                            st.points.any { p -> p.x in minX..maxX && p.y in minY..maxY }
                                        }.map { it.id }.toSet()
                                    }
                                    isDraggingLassoSelection = false
                                    lassoDragDelta = StrokePoint(0f, 0f)
                                    lassoPolygon = emptyList()
                                }
                                else -> {
                                    if (activePoints.isNotEmpty()) {
                                        val finalPoints = if (selectedTool == DrawingTool.SHAPE) {
                                            snapRoughStrokeToShape(activePoints)
                                        } else activePoints
                                        undoStack.add(strokes)
                                        redoStack.clear()
                                        onStrokesChanged(
                                            strokes + DrawingStroke(
                                                tool = selectedTool,
                                                colorArgb = selectedColorArgb,
                                                strokeWidth = strokeWidth,
                                                points = finalPoints,
                                                pageIndex = pageIndex
                                            )
                                        )
                                        activePoints = emptyList()
                                    }
                                }
                            }
                        },
                        onDragCancel = {
                            activePoints = emptyList()
                            activeTapeStart = null
                            activeTapeEnd = null
                            lassoPolygon = emptyList()
                            isDraggingLassoSelection = false
                            lassoDragDelta = StrokePoint(0f, 0f)
                        }
                    )
                }
        ) {
            // Zoomed & Panned Inner Canvas Layer
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer(
                        scaleX = zoomScale,
                        scaleY = zoomScale,
                        translationX = panOffset.x,
                        translationY = panOffset.y
                    )
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    if (!isTransparentOverlay) {
                        drawPaperTemplate(paperTemplate, guideLineColor, cornellMarginColor)
                    }

                    pageStrokes.forEach { stroke ->
                        val isSelected = stroke.id in selectedStrokeIds
                        val renderedStroke = if (isSelected && isDraggingLassoSelection) {
                            stroke.copy(
                                points = stroke.points.map { p ->
                                    StrokePoint(p.x + lassoDragDelta.x, p.y + lassoDragDelta.y)
                                }
                            )
                        } else stroke
                        if (isSelected) {
                            drawSingleStroke(
                                renderedStroke.copy(
                                    colorArgb = 0xFF7C3AEDL,
                                    strokeWidth = renderedStroke.strokeWidth + 6f
                                ),
                                paperBackgroundColor,
                                isTransparentOverlay,
                                alphaOverride = 0.25f
                            )
                        }
                        drawSingleStroke(renderedStroke, paperBackgroundColor, isTransparentOverlay)
                    }

                    // Active ink stroke preview
                    if (activePoints.isNotEmpty()) {
                        drawSingleStroke(
                            DrawingStroke(
                                tool = selectedTool,
                                colorArgb = selectedColorArgb,
                                strokeWidth = strokeWidth,
                                points = activePoints,
                                pageIndex = pageIndex
                            ),
                            paperBackgroundColor,
                            isTransparentOverlay
                        )
                    }

                    // Active lasso loop preview
                    if (lassoPolygon.size >= 2) {
                        val path = Path().apply {
                            moveTo(lassoPolygon.first().x * size.width, lassoPolygon.first().y * size.height)
                            lassoPolygon.drop(1).forEach { p -> lineTo(p.x * size.width, p.y * size.height) }
                        }
                        drawPath(
                            path = path,
                            color = selectionColor,
                            style = Stroke(
                                width = 2.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f))
                            )
                        )
                    }

                    // Selected Lasso bounding box
                    selectedBounds?.let { b ->
                        val left = b[0] * size.width - 8f
                        val top = b[1] * size.height - 8f
                        val w = ((b[2] - b[0]) * size.width + 16f).coerceAtLeast(24f)
                        val h = ((b[3] - b[1]) * size.height + 16f).coerceAtLeast(24f)
                        drawRect(
                            color = selectionColor.copy(alpha = 0.08f),
                            topLeft = Offset(left, top),
                            size = Size(w, h)
                        )
                        drawRect(
                            color = selectionColor,
                            topLeft = Offset(left, top),
                            size = Size(w, h),
                            style = Stroke(
                                width = 2.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 8f))
                            )
                        )
                    }

                    // Active study tape preview
                    val s = activeTapeStart
                    val e = activeTapeEnd
                    if (s != null && e != null) {
                        val left = min(s.x, e.x) * size.width
                        val top = min(s.y, e.y) * size.height
                        val w = max(abs(e.x - s.x) * size.width, 48f)
                        val h = max(abs(e.y - s.y) * size.height, 28f)
                        drawRect(
                            color = Color(0xFF7C3AED).copy(alpha = 0.55f),
                            topLeft = Offset(left, top),
                            size = Size(w, h)
                        )
                    }
                }

                // Study Tape Interactive Overlays
                pageTapes.forEach { tape ->
                    val isRevealed = tape.id in revealedTapeIds
                    val leftPx = (tape.xFraction * canvasSize.width).toInt()
                    val topPx = (tape.yFraction * canvasSize.height).toInt()
                    val widthDp = (tape.widthFraction * canvasSize.width / 3f).coerceAtLeast(88f).dp
                    val heightDp = (tape.heightFraction * canvasSize.height / 3f).coerceAtLeast(36f).dp

                    Box(
                        modifier = Modifier
                            .offset { IntOffset(leftPx, topPx) }
                            .size(width = widthDp, height = heightDp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (isRevealed) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                else MaterialTheme.colorScheme.primary
                            )
                            .border(1.5.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(10.dp))
                            .pointerInput(tape.id) {
                                detectTapGestures(
                                    onTap = {
                                        if (tape.id in revealedTapeIds) revealedTapeIds.remove(tape.id)
                                        else revealedTapeIds.add(tape.id)
                                    },
                                    onLongPress = {
                                        onStudyTapesChanged(studyTapes.filterNot { it.id == tape.id })
                                    }
                                )
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(horizontal = 6.dp)
                        ) {
                            Icon(
                                imageVector = if (isRevealed) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                contentDescription = if (isRevealed) "Revealed study tape" else "Hidden study tape",
                                tint = if (isRevealed) MaterialTheme.colorScheme.primary else Color.White,
                                modifier = Modifier.size(14.dp)
                            )
                            if (!isRevealed) {
                                Text("Tap to peek", style = MaterialTheme.typography.labelSmall, color = Color.White)
                            }
                        }
                    }
                }

                // Draggable, Scalable Sticker Pack Badges (drag to move, tap to cycle size, long-press to remove)
                pageStickers.forEach { sticker ->
                    val leftPx = (sticker.xFraction * canvasSize.width).toInt() - 48
                    val topPx = (sticker.yFraction * canvasSize.height).toInt() - 20
                    Surface(
                        color = Color(sticker.kind.colorArgb),
                        shape = RoundedCornerShape(14.dp),
                        shadowElevation = 4.dp,
                        modifier = Modifier
                            .offset { IntOffset(leftPx, topPx) }
                            .graphicsLayer(scaleX = sticker.scale, scaleY = sticker.scale)
                            .pointerInput(sticker.id, stickers, canvasSize) {
                                detectTapGestures(
                                    onTap = {
                                        val nextScale = when {
                                            sticker.scale < 0.95f -> 1.0f
                                            sticker.scale < 1.25f -> 1.35f
                                            else -> 0.8f
                                        }
                                        onStickersChanged(
                                            stickers.map { if (it.id == sticker.id) it.copy(scale = nextScale) else it }
                                        )
                                    },
                                    onLongPress = {
                                        onStickersChanged(stickers.filterNot { it.id == sticker.id })
                                    }
                                )
                            }
                            .pointerInput(sticker.id, stickers, canvasSize, zoomScale) {
                                detectDragGestures { change, dragAmount ->
                                    change.consume()
                                    val dx = dragAmount.x / (canvasSize.width.coerceAtLeast(1) * zoomScale)
                                    val dy = dragAmount.y / (canvasSize.height.coerceAtLeast(1) * zoomScale)
                                    onStickersChanged(
                                        stickers.map {
                                            if (it.id == sticker.id) {
                                                it.copy(
                                                    xFraction = (it.xFraction + dx).coerceIn(0.05f, 0.95f),
                                                    yFraction = (it.yFraction + dy).coerceIn(0.05f, 0.95f)
                                                )
                                            } else it
                                        }
                                    )
                                }
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Default.Star, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                            Text(
                                text = sticker.kind.badgeText,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun DrawScope.drawPaperTemplate(
    template: PaperTemplate,
    lineColor: Color,
    cornellMarginColor: Color
) {
    when (template) {
        PaperTemplate.BLANK -> Unit
        PaperTemplate.LINED -> {
            val spacing = 34.dp.toPx()
            var y = spacing
            while (y < size.height) {
                drawLine(lineColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
                y += spacing
            }
        }
        PaperTemplate.GRID -> {
            val spacing = 26.dp.toPx()
            var x = spacing
            while (x < size.width) {
                drawLine(lineColor.copy(alpha = 0.7f), Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
                x += spacing
            }
            var y = spacing
            while (y < size.height) {
                drawLine(lineColor.copy(alpha = 0.7f), Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                y += spacing
            }
        }
        PaperTemplate.DOTTED -> {
            val spacing = 24.dp.toPx()
            var y = spacing
            while (y < size.height) {
                var x = spacing
                while (x < size.width) {
                    drawCircle(lineColor, radius = 1.6.dp.toPx(), center = Offset(x, y))
                    x += spacing
                }
                y += spacing
            }
        }
        PaperTemplate.CORNELL -> {
            val cueX = size.width * 0.28f
            val summaryY = size.height * 0.80f
            val headerY = size.height * 0.10f
            val spacing = 30.dp.toPx()
            var y = headerY + spacing
            while (y < summaryY) {
                drawLine(lineColor, Offset(cueX, y), Offset(size.width, y), strokeWidth = 1f)
                y += spacing
            }
            drawLine(cornellMarginColor, Offset(0f, headerY), Offset(size.width, headerY), strokeWidth = 2.dp.toPx())
            drawLine(cornellMarginColor, Offset(cueX, headerY), Offset(cueX, summaryY), strokeWidth = 2.dp.toPx())
            drawLine(cornellMarginColor, Offset(0f, summaryY), Offset(size.width, summaryY), strokeWidth = 2.dp.toPx())
        }
    }
}

private fun DrawScope.drawSingleStroke(
    stroke: DrawingStroke,
    paperBackgroundColor: Color,
    isTransparentOverlay: Boolean,
    alphaOverride: Float? = null
) {
    if (stroke.points.isEmpty()) return
    val baseColor = when (stroke.tool) {
        DrawingTool.ERASER -> if (isTransparentOverlay) Color.White.copy(alpha = 0.85f) else paperBackgroundColor
        DrawingTool.HIGHLIGHTER -> Color(stroke.colorArgb).copy(alpha = alphaOverride ?: 0.34f)
        DrawingTool.PENCIL -> Color(stroke.colorArgb).copy(alpha = alphaOverride ?: 0.72f)
        else -> if (alphaOverride != null) Color(stroke.colorArgb).copy(alpha = alphaOverride) else Color(stroke.colorArgb)
    }
    val widthPx = when (stroke.tool) {
        DrawingTool.HIGHLIGHTER -> (stroke.strokeWidth * 3.2f).dp.toPx() / 2.2f
        DrawingTool.ERASER -> (stroke.strokeWidth * 3.5f).dp.toPx() / 2.2f
        else -> stroke.strokeWidth.dp.toPx() / 2.2f
    }

    if (stroke.points.size == 1) {
        val p = stroke.points.first()
        drawCircle(baseColor, radius = widthPx / 2f, center = Offset(p.x * size.width, p.y * size.height))
        return
    }

    val path = Path().apply {
        val first = stroke.points.first()
        moveTo(first.x * size.width, first.y * size.height)
        stroke.points.drop(1).forEach { pt ->
            lineTo(pt.x * size.width, pt.y * size.height)
        }
    }
    drawPath(
        path = path,
        color = baseColor,
        style = Stroke(width = widthPx, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
}
