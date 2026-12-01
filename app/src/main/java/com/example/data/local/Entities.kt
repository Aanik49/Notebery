package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.UUID

@Entity(tableName = "notes")
data class NoteEntity(
    @PrimaryKey val id: String = "note_" + UUID.randomUUID().toString().replace("-", "").take(16),
    val userId: String,
    val title: String = "",
    val body: String = "",
    val folder: String = "Personal",
    val tagsCsv: String = "",
    val paperTemplate: String = PaperTemplate.LINED.name,
    val cardTint: String = NoteCardTint.CREAM.name,
    val pinned: Boolean = false,
    val locked: Boolean = false,
    val checklistJson: String = "",
    val strokesJson: String = "",
    val studyTapesJson: String = "",
    val stickersJson: String = "",
    val sketchPageCount: Int = 1,
    val plannerDate: String = "", // YYYY-MM-DD when scheduled in Digital Planner
    val deletedAt: Long = 0L,
    val ocrText: String = "",
    val aiSummary: String = "",
    val imageUri: String = "",
    val pdfUri: String = "",
    val videoUri: String = "",
    val deleted: Boolean = false,
    val syncStatus: String = SyncStatus.LOCAL_ONLY.name,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    val tags: List<String> get() = NotePayloadCodec.parseTags(tagsCsv)
    val templateEnum: PaperTemplate
        get() = PaperTemplate.entries.firstOrNull { it.name == paperTemplate } ?: PaperTemplate.LINED
    val tintEnum: NoteCardTint
        get() = NoteCardTint.entries.firstOrNull { it.name == cardTint } ?: NoteCardTint.CREAM
    val syncStatusEnum: SyncStatus
        get() = SyncStatus.entries.firstOrNull { it.name == syncStatus } ?: SyncStatus.LOCAL_ONLY
}

@Entity(tableName = "flashcards")
data class FlashcardEntity(
    @PrimaryKey val id: String = "card_" + UUID.randomUUID().toString().replace("-", "").take(16),
    val userId: String,
    val noteId: String = "",
    val front: String = "",
    val back: String = "",
    val tag: String = "General",
    val masteryLevel: Int = 0, // 0 = Learning, 1 = Good, 2 = Mastered
    val reviewCount: Int = 0,
    val deleted: Boolean = false,
    val syncStatus: String = SyncStatus.LOCAL_ONLY.name,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)
