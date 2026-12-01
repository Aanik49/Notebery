package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface NoteberryDao {
    @Query("SELECT * FROM notes WHERE userId = :userId AND deleted = 0 ORDER BY pinned DESC, updatedAt DESC")
    fun observeActiveNotes(userId: String): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes WHERE userId = :userId AND deleted = 1 ORDER BY deletedAt DESC, updatedAt DESC")
    fun observeDeletedNotes(userId: String): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes WHERE userId = :userId")
    suspend fun getAllNotesForSync(userId: String): List<NoteEntity>

    @Query("SELECT * FROM notes WHERE id = :noteId AND userId = :userId LIMIT 1")
    suspend fun getNoteById(noteId: String, userId: String): NoteEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertNote(note: NoteEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertNotes(notes: List<NoteEntity>)

    @Query("UPDATE notes SET deleted = 1, deletedAt = :timestamp, syncStatus = 'PENDING_UPLOAD', updatedAt = :timestamp WHERE id = :noteId AND userId = :userId")
    suspend fun softDeleteNote(noteId: String, userId: String, timestamp: Long = System.currentTimeMillis())

    @Query("UPDATE notes SET deleted = 0, deletedAt = 0, syncStatus = 'PENDING_UPLOAD', updatedAt = :timestamp WHERE id = :noteId AND userId = :userId")
    suspend fun restoreNote(noteId: String, userId: String, timestamp: Long = System.currentTimeMillis())

    @Query("DELETE FROM notes WHERE id = :noteId AND userId = :userId")
    suspend fun permanentlyDeleteNote(noteId: String, userId: String)

    @Query("DELETE FROM notes WHERE userId = :userId AND deleted = 1")
    suspend fun emptyTrash(userId: String)

    @Query("UPDATE notes SET syncStatus = :status WHERE id = :noteId AND userId = :userId")
    suspend fun updateNoteSyncStatus(noteId: String, userId: String, status: String)

    // Flashcards
    @Query("SELECT * FROM flashcards WHERE userId = :userId AND deleted = 0 ORDER BY masteryLevel ASC, updatedAt DESC")
    fun observeActiveFlashcards(userId: String): Flow<List<FlashcardEntity>>

    @Query("SELECT * FROM flashcards WHERE userId = :userId")
    suspend fun getAllFlashcardsForSync(userId: String): List<FlashcardEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFlashcard(card: FlashcardEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFlashcards(cards: List<FlashcardEntity>)

    @Query("UPDATE flashcards SET deleted = 1, syncStatus = 'PENDING_UPLOAD', updatedAt = :timestamp WHERE id = :cardId AND userId = :userId")
    suspend fun softDeleteFlashcard(cardId: String, userId: String, timestamp: Long = System.currentTimeMillis())

    @Query("UPDATE flashcards SET syncStatus = :status WHERE id = :cardId AND userId = :userId")
    suspend fun updateFlashcardSyncStatus(cardId: String, userId: String, status: String)
}
