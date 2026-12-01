package com.example.data.local

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

enum class PaperTemplate(val label: String) {
    BLANK("Blank"),
    LINED("Lined"),
    GRID("Grid"),
    DOTTED("Dotted"),
    CORNELL("Cornell")
}

enum class NoteCardTint(val label: String) {
    CREAM("Cream"),
    LAVENDER("Lavender"),
    BERRY("Berry"),
    MINT("Mint"),
    SKY("Sky"),
    SUN("Sunbeam")
}

enum class DrawingTool(val label: String) {
    PEN("Fountain Pen"),
    HIGHLIGHTER("Highlighter"),
    PENCIL("Pencil"),
    ERASER("Eraser"),
    SHAPE("Shape Snap"),
    LASSO("Lasso"),
    STUDY_TAPE("Study Tape"),
    PAN_ZOOM("Pan / Zoom")
}

enum class SyncStatus(val label: String) {
    LOCAL_ONLY("Offline Only"),
    PENDING_UPLOAD("Pending Sync"),
    SYNCED("E2EE Synced")
}

enum class StickerKind(val label: String, val badgeText: String, val colorArgb: Long) {
    BERRY("Berry", "BERRY", 0xFFE11D48L),
    STAR("Star", "STAR", 0xFFF59E0BL),
    EXAM("Exam", "EXAM!", 0xFF7C3AEDL),
    IDEA("Idea", "IDEA", 0xFF0EA5E9L),
    CHECK("Done", "DONE", 0xFF059669L),
    IMPORTANT("Key", "KEY", 0xFFDC2626L),
    REVIEW("Review", "REVIEW", 0xFF9333EAL),
    HEART("Love", "FAV", 0xFFEC4899L)
}

data class ChecklistItem(
    val id: String = UUID.randomUUID().toString(),
    val text: String = "",
    val checked: Boolean = false
)

data class StrokePoint(
    val x: Float,
    val y: Float
)

data class DrawingStroke(
    val id: String = UUID.randomUUID().toString(),
    val tool: DrawingTool = DrawingTool.PEN,
    val colorArgb: Long = 0xFF1D1829L,
    val strokeWidth: Float = 6f,
    val points: List<StrokePoint> = emptyList(),
    val pageIndex: Int = 0
)

data class StudyTapeMask(
    val id: String = UUID.randomUUID().toString(),
    val xFraction: Float,
    val yFraction: Float,
    val widthFraction: Float,
    val heightFraction: Float,
    val label: String = "Tap to peek",
    val pageIndex: Int = 0
)

data class CanvasSticker(
    val id: String = UUID.randomUUID().toString(),
    val kind: StickerKind = StickerKind.STAR,
    val xFraction: Float = 0.5f,
    val yFraction: Float = 0.3f,
    val scale: Float = 1f,
    val pageIndex: Int = 0
)

object NotePayloadCodec {
    // PDF annotations use pageIndex >= 1000 so multi-page sketch pages (0..999) never collide
    const val PDF_PAGE_OFFSET = 1000

    fun encodeChecklist(items: List<ChecklistItem>): String {
        val arr = JSONArray()
        items.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("text", item.text)
                    put("checked", item.checked)
                }
            )
        }
        return arr.toString()
    }

    fun decodeChecklist(json: String): List<ChecklistItem> {
        if (json.isBlank()) return emptyList()
        return try {
            val arr = JSONArray(json)
            (0 until arr.length()).map { idx ->
                val obj = arr.getJSONObject(idx)
                ChecklistItem(
                    id = obj.optString("id", UUID.randomUUID().toString()),
                    text = obj.optString("text", ""),
                    checked = obj.optBoolean("checked", false)
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun encodeStrokes(strokes: List<DrawingStroke>): String {
        val arr = JSONArray()
        strokes.forEach { stroke ->
            val pts = JSONArray()
            stroke.points.forEach { p ->
                pts.put(JSONArray().put(p.x.toDouble()).put(p.y.toDouble()))
            }
            arr.put(
                JSONObject().apply {
                    put("id", stroke.id)
                    put("tool", stroke.tool.name)
                    put("color", stroke.colorArgb)
                    put("width", stroke.strokeWidth.toDouble())
                    put("page", stroke.pageIndex)
                    put("pts", pts)
                }
            )
        }
        return arr.toString()
    }

    fun decodeStrokes(json: String): List<DrawingStroke> {
        if (json.isBlank()) return emptyList()
        return try {
            val arr = JSONArray(json)
            (0 until arr.length()).map { idx ->
                val obj = arr.getJSONObject(idx)
                val toolName = obj.optString("tool", DrawingTool.PEN.name)
                val tool = DrawingTool.entries.firstOrNull { it.name == toolName } ?: DrawingTool.PEN
                val ptsArr = obj.optJSONArray("pts") ?: JSONArray()
                val pts = (0 until ptsArr.length()).mapNotNull { pIdx ->
                    val pair = ptsArr.optJSONArray(pIdx)
                    if (pair != null && pair.length() >= 2) {
                        StrokePoint(pair.optDouble(0).toFloat(), pair.optDouble(1).toFloat())
                    } else null
                }
                DrawingStroke(
                    id = obj.optString("id", UUID.randomUUID().toString()),
                    tool = tool,
                    colorArgb = obj.optLong("color", 0xFF1D1829L),
                    strokeWidth = obj.optDouble("width", 6.0).toFloat(),
                    points = pts,
                    pageIndex = obj.optInt("page", 0)
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun encodeStudyTapes(tapes: List<StudyTapeMask>): String {
        val arr = JSONArray()
        tapes.forEach { tape ->
            arr.put(
                JSONObject().apply {
                    put("id", tape.id)
                    put("x", tape.xFraction.toDouble())
                    put("y", tape.yFraction.toDouble())
                    put("w", tape.widthFraction.toDouble())
                    put("h", tape.heightFraction.toDouble())
                    put("label", tape.label)
                    put("page", tape.pageIndex)
                }
            )
        }
        return arr.toString()
    }

    fun decodeStudyTapes(json: String): List<StudyTapeMask> {
        if (json.isBlank()) return emptyList()
        return try {
            val arr = JSONArray(json)
            (0 until arr.length()).map { idx ->
                val obj = arr.getJSONObject(idx)
                StudyTapeMask(
                    id = obj.optString("id", UUID.randomUUID().toString()),
                    xFraction = obj.optDouble("x", 0.1).toFloat(),
                    yFraction = obj.optDouble("y", 0.2).toFloat(),
                    widthFraction = obj.optDouble("w", 0.45).toFloat(),
                    heightFraction = obj.optDouble("h", 0.1).toFloat(),
                    label = obj.optString("label", "Tap to peek"),
                    pageIndex = obj.optInt("page", 0)
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun encodeStickers(stickers: List<CanvasSticker>): String {
        val arr = JSONArray()
        stickers.forEach { st ->
            arr.put(
                JSONObject().apply {
                    put("id", st.id)
                    put("kind", st.kind.name)
                    put("x", st.xFraction.toDouble())
                    put("y", st.yFraction.toDouble())
                    put("scale", st.scale.toDouble())
                    put("page", st.pageIndex)
                }
            )
        }
        return arr.toString()
    }

    fun decodeStickers(json: String): List<CanvasSticker> {
        if (json.isBlank()) return emptyList()
        return try {
            val arr = JSONArray(json)
            (0 until arr.length()).map { idx ->
                val obj = arr.getJSONObject(idx)
                val kindName = obj.optString("kind", StickerKind.STAR.name)
                val kind = StickerKind.entries.firstOrNull { it.name == kindName } ?: StickerKind.STAR
                CanvasSticker(
                    id = obj.optString("id", UUID.randomUUID().toString()),
                    kind = kind,
                    xFraction = obj.optDouble("x", 0.5).toFloat(),
                    yFraction = obj.optDouble("y", 0.3).toFloat(),
                    scale = obj.optDouble("scale", 1.0).toFloat(),
                    pageIndex = obj.optInt("page", 0)
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun parseTags(csv: String): List<String> =
        csv.split(",")
            .map { it.trim().removePrefix("#") }
            .filter { it.isNotBlank() }
            .distinct()

    fun joinTags(tags: List<String>): String =
        tags.map { it.trim().removePrefix("#") }
            .filter { it.isNotBlank() }
            .distinct()
            .joinToString(",")

    // Full note JSON serialization for client-side AES-256-GCM encryption
    fun noteToPlaintextJson(note: NoteEntity): String {
        return JSONObject().apply {
            put("id", note.id)
            put("title", note.title)
            put("body", note.body)
            put("folder", note.folder)
            put("tagsCsv", note.tagsCsv)
            put("paperTemplate", note.paperTemplate)
            put("cardTint", note.cardTint)
            put("pinned", note.pinned)
            put("locked", note.locked)
            put("checklistJson", note.checklistJson)
            put("strokesJson", note.strokesJson)
            put("studyTapesJson", note.studyTapesJson)
            put("stickersJson", note.stickersJson)
            put("sketchPageCount", note.sketchPageCount)
            put("plannerDate", note.plannerDate)
            put("deletedAt", note.deletedAt)
            put("ocrText", note.ocrText)
            put("aiSummary", note.aiSummary)
            put("createdAt", note.createdAt)
            put("updatedAt", note.updatedAt)
        }.toString()
    }

    fun noteFromPlaintextJson(userId: String, json: String, deleted: Boolean): NoteEntity {
        val obj = JSONObject(json)
        return NoteEntity(
            id = obj.getString("id"),
            userId = userId,
            title = obj.optString("title", ""),
            body = obj.optString("body", ""),
            folder = obj.optString("folder", "Personal"),
            tagsCsv = obj.optString("tagsCsv", ""),
            paperTemplate = obj.optString("paperTemplate", PaperTemplate.LINED.name),
            cardTint = obj.optString("cardTint", NoteCardTint.CREAM.name),
            pinned = obj.optBoolean("pinned", false),
            locked = obj.optBoolean("locked", false),
            checklistJson = obj.optString("checklistJson", ""),
            strokesJson = obj.optString("strokesJson", ""),
            studyTapesJson = obj.optString("studyTapesJson", ""),
            stickersJson = obj.optString("stickersJson", ""),
            sketchPageCount = obj.optInt("sketchPageCount", 1).coerceAtLeast(1),
            plannerDate = obj.optString("plannerDate", ""),
            deletedAt = obj.optLong("deletedAt", 0L),
            ocrText = obj.optString("ocrText", ""),
            aiSummary = obj.optString("aiSummary", ""),
            imageUri = "",
            pdfUri = "",
            videoUri = "",
            deleted = deleted,
            syncStatus = SyncStatus.SYNCED.name,
            createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
            updatedAt = obj.optLong("updatedAt", System.currentTimeMillis())
        )
    }

    fun flashcardToPlaintextJson(card: FlashcardEntity): String {
        return JSONObject().apply {
            put("id", card.id)
            put("noteId", card.noteId)
            put("front", card.front)
            put("back", card.back)
            put("tag", card.tag)
            put("masteryLevel", card.masteryLevel)
            put("reviewCount", card.reviewCount)
            put("createdAt", card.createdAt)
            put("updatedAt", card.updatedAt)
        }.toString()
    }

    fun flashcardFromPlaintextJson(userId: String, json: String, deleted: Boolean): FlashcardEntity {
        val obj = JSONObject(json)
        return FlashcardEntity(
            id = obj.getString("id"),
            userId = userId,
            noteId = obj.optString("noteId", ""),
            front = obj.optString("front", ""),
            back = obj.optString("back", ""),
            tag = obj.optString("tag", "General"),
            masteryLevel = obj.optInt("masteryLevel", 0),
            reviewCount = obj.optInt("reviewCount", 0),
            deleted = deleted,
            syncStatus = SyncStatus.SYNCED.name,
            createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
            updatedAt = obj.optLong("updatedAt", System.currentTimeMillis())
        )
    }
}
