package com.example.data.remote

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class VaultMetaDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val kdfSalt: String = "",
    val kdfIterations: Long = 210_000L,
    val keyVerifierCiphertext: String = "",
    val keyVerifierIv: String = "",
    val vaultVersion: Long = 1L,
    val noteCount: Long = 0L,
    val flashcardCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class EncryptedNoteDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val ciphertext: String = "",
    val iv: String = "",
    val contentHash: String = "",
    val deleted: Boolean = false,
    val clientUpdatedAt: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class EncryptedFlashcardDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val ciphertext: String = "",
    val iv: String = "",
    val deleted: Boolean = false,
    val clientUpdatedAt: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
