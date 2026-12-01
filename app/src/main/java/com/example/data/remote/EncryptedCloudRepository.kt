package com.example.data.remote

import android.content.Context
import com.example.R
import com.example.data.local.FlashcardEntity
import com.example.data.local.NoteEntity
import com.example.data.local.NotePayloadCodec
import com.example.data.local.NoteberryDao
import com.example.data.local.SyncStatus
import com.example.security.VaultCryptoManager
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import javax.crypto.SecretKey

data class SyncReport(
    val uploadedNotes: Int,
    val downloadedNotes: Int,
    val uploadedFlashcards: Int,
    val downloadedFlashcards: Int,
    val syncedAtEpochMs: Long
)

class EncryptedCloudRepository(
    private val db: FirebaseFirestore,
    private val dao: NoteberryDao,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context, dao: NoteberryDao) : this(
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ),
        dao = dao
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun vaultMetaRef(uid: String) =
        db.collection("users").document(uid).collection("vault_meta").document("config")

    private fun notesCol(uid: String) =
        db.collection("users").document(uid).collection("encrypted_notes")

    private fun flashcardsCol(uid: String) =
        db.collection("users").document(uid).collection("encrypted_flashcards")

    fun observeVaultMeta(userId: String): Flow<VaultMetaDoc?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch." }
        val ref = vaultMetaRef(uid)
        emitAll(
            ref.snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(VaultMetaDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, ref.path)
                    }
                    throw error
                }
        )
    }

    fun observeEncryptedNoteEnvelopes(userId: String): Flow<List<EncryptedNoteDoc>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch." }
        val col = notesCol(uid)
        emitAll(
            col.snapshots()
                .map { snap ->
                    snap.toObjects(
                        EncryptedNoteDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, col.path)
                    }
                    throw error
                }
        )
    }

    suspend fun fetchVaultMeta(userId: String): Result<VaultMetaDoc?> {
        var path = "users/$userId/vault_meta/config"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch." }
            val ref = vaultMetaRef(uid)
            path = ref.path
            val snap = ref.get().await()
            val doc = if (snap.exists()) {
                snap.toObject(VaultMetaDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            } else null
            Result.success(doc)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    /**
     * Initializes a brand-new zero-knowledge E2EE vault in Firestore from the user's passphrase.
     * Returns the derived 256-bit SecretKey (never transmitted to the server).
     */
    suspend fun initializeVault(userId: String, passphrase: String): Result<SecretKey> =
        withContext(Dispatchers.Default) {
            var path = "users/$userId/vault_meta/config"
            try {
                val uid = requireUserId()
                check(uid == userId) { "Signed-in user mismatch." }
                require(passphrase.length >= 6) { "Passphrase must be at least 6 characters." }

                val salt = VaultCryptoManager.generateSaltBase64(16)
                val iterations = VaultCryptoManager.KDF_ITERATIONS
                val vaultKey = VaultCryptoManager.deriveVaultKey(passphrase, salt, iterations)
                val (verifierCt, verifierIv) = VaultCryptoManager.createKeyVerifier(vaultKey)

                val ref = vaultMetaRef(uid)
                path = ref.path
                val existing = ref.get().await()
                if (existing.exists()) {
                    ref.update(
                        mapOf(
                            "kdfSalt" to salt,
                            "kdfIterations" to iterations,
                            "keyVerifierCiphertext" to verifierCt,
                            "keyVerifierIv" to verifierIv,
                            "vaultVersion" to 1,
                            "noteCount" to 0,
                            "flashcardCount" to 0,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                } else {
                    ref.set(
                        mapOf(
                            "userId" to uid,
                            "kdfSalt" to salt,
                            "kdfIterations" to iterations,
                            "keyVerifierCiphertext" to verifierCt,
                            "keyVerifierIv" to verifierIv,
                            "vaultVersion" to 1,
                            "noteCount" to 0,
                            "flashcardCount" to 0,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
                Result.success(vaultKey)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.WRITE, path)
                Result.failure(e)
            }
        }

    /**
     * Unlocks an existing cloud E2EE vault by deriving the key locally and verifying the verifier ciphertext.
     */
    suspend fun unlockExistingVault(userId: String, passphrase: String): Result<SecretKey> =
        withContext(Dispatchers.Default) {
            try {
                val meta = fetchVaultMeta(userId).getOrThrow()
                    ?: return@withContext Result.failure(IllegalStateException("No encrypted cloud vault found yet."))
                val candidateKey = VaultCryptoManager.deriveVaultKey(
                    passphrase = passphrase,
                    saltBase64 = meta.kdfSalt,
                    iterations = meta.kdfIterations.toInt().coerceIn(100_000, 500_000)
                )
                val valid = VaultCryptoManager.verifyKey(
                    vaultKey = candidateKey,
                    verifierCiphertext = meta.keyVerifierCiphertext,
                    verifierIv = meta.keyVerifierIv
                )
                if (!valid) {
                    Result.failure(IllegalArgumentException("Incorrect vault passphrase. Unable to decrypt verifier."))
                } else {
                    Result.success(candidateKey)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    /**
     * Full bidirectional E2EE backup & sync between offline Room DB and Firestore.
     * Every note & flashcard is encrypted with AES-256-GCM before leaving the device.
     */
    suspend fun syncBidirectional(userId: String, vaultKey: SecretKey): Result<SyncReport> =
        withContext(Dispatchers.IO) {
            var currentPath = "users/$userId/encrypted_notes"
            try {
                val uid = requireUserId()
                check(uid == userId) { "Signed-in user mismatch." }

                var uploadedNotes = 0
                var downloadedNotes = 0
                var uploadedFlashcards = 0
                var downloadedFlashcards = 0

                // 1. Sync Notes
                val remoteNotesSnap = notesCol(uid).get().await()
                val remoteNotesById = remoteNotesSnap.toObjects(
                    EncryptedNoteDoc::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).associateBy { it.id }

                val localNotesById = dao.getAllNotesForSync(uid).associateBy { it.id }
                val allNoteIds = (remoteNotesById.keys + localNotesById.keys)

                for (noteId in allNoteIds) {
                    val local = localNotesById[noteId]
                    val remote = remoteNotesById[noteId]

                    when {
                        local != null && (remote == null || local.updatedAt > remote.clientUpdatedAt) -> {
                            val plaintextJson = NotePayloadCodec.noteToPlaintextJson(local)
                            val encrypted = VaultCryptoManager.encryptText(plaintextJson, vaultKey)
                            require(encrypted.ciphertextBase64.length <= 680_000) {
                                "Note '${local.title}' exceeds encrypted cloud document size limit."
                            }
                            val docRef = notesCol(uid).document(noteId)
                            currentPath = docRef.path
                            if (remote == null) {
                                docRef.set(
                                    mapOf(
                                        "userId" to uid,
                                        "ciphertext" to encrypted.ciphertextBase64,
                                        "iv" to encrypted.ivBase64,
                                        "contentHash" to encrypted.contentHashHex,
                                        "deleted" to local.deleted,
                                        "clientUpdatedAt" to local.updatedAt,
                                        "createdAt" to FieldValue.serverTimestamp(),
                                        "updatedAt" to FieldValue.serverTimestamp()
                                    )
                                ).await()
                            } else {
                                docRef.update(
                                    mapOf(
                                        "ciphertext" to encrypted.ciphertextBase64,
                                        "iv" to encrypted.ivBase64,
                                        "contentHash" to encrypted.contentHashHex,
                                        "deleted" to local.deleted,
                                        "clientUpdatedAt" to local.updatedAt,
                                        "updatedAt" to FieldValue.serverTimestamp()
                                    )
                                ).await()
                            }
                            dao.updateNoteSyncStatus(noteId, uid, SyncStatus.SYNCED.name)
                            uploadedNotes++
                        }

                        remote != null && (local == null || remote.clientUpdatedAt > local.updatedAt) -> {
                            val plainJson = VaultCryptoManager.decryptText(
                                ciphertextBase64 = remote.ciphertext,
                                ivBase64 = remote.iv,
                                vaultKey = vaultKey
                            )
                            val decryptedNote = NotePayloadCodec.noteFromPlaintextJson(
                                userId = uid,
                                json = plainJson,
                                deleted = remote.deleted
                            )
                            // Preserve local media URI pointers if present on this device
                            val merged = if (local != null) {
                                decryptedNote.copy(
                                    imageUri = local.imageUri,
                                    pdfUri = local.pdfUri,
                                    videoUri = local.videoUri
                                )
                            } else decryptedNote
                            dao.upsertNote(merged)
                            downloadedNotes++
                        }

                        local != null && local.syncStatus != SyncStatus.SYNCED.name -> {
                            dao.updateNoteSyncStatus(noteId, uid, SyncStatus.SYNCED.name)
                        }
                    }
                }

                // 2. Sync Flashcards
                currentPath = "users/$uid/encrypted_flashcards"
                val remoteCardsSnap = flashcardsCol(uid).get().await()
                val remoteCardsById = remoteCardsSnap.toObjects(
                    EncryptedFlashcardDoc::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).associateBy { it.id }

                val localCardsById = dao.getAllFlashcardsForSync(uid).associateBy { it.id }
                val allCardIds = (remoteCardsById.keys + localCardsById.keys)

                for (cardId in allCardIds) {
                    val local = localCardsById[cardId]
                    val remote = remoteCardsById[cardId]

                    when {
                        local != null && (remote == null || local.updatedAt > remote.clientUpdatedAt) -> {
                            val plaintextJson = NotePayloadCodec.flashcardToPlaintextJson(local)
                            val encrypted = VaultCryptoManager.encryptText(plaintextJson, vaultKey)
                            val docRef = flashcardsCol(uid).document(cardId)
                            currentPath = docRef.path
                            if (remote == null) {
                                docRef.set(
                                    mapOf(
                                        "userId" to uid,
                                        "ciphertext" to encrypted.ciphertextBase64,
                                        "iv" to encrypted.ivBase64,
                                        "deleted" to local.deleted,
                                        "clientUpdatedAt" to local.updatedAt,
                                        "createdAt" to FieldValue.serverTimestamp(),
                                        "updatedAt" to FieldValue.serverTimestamp()
                                    )
                                ).await()
                            } else {
                                docRef.update(
                                    mapOf(
                                        "ciphertext" to encrypted.ciphertextBase64,
                                        "iv" to encrypted.ivBase64,
                                        "deleted" to local.deleted,
                                        "clientUpdatedAt" to local.updatedAt,
                                        "updatedAt" to FieldValue.serverTimestamp()
                                    )
                                ).await()
                            }
                            dao.updateFlashcardSyncStatus(cardId, uid, SyncStatus.SYNCED.name)
                            uploadedFlashcards++
                        }

                        remote != null && (local == null || remote.clientUpdatedAt > local.updatedAt) -> {
                            val plainJson = VaultCryptoManager.decryptText(
                                ciphertextBase64 = remote.ciphertext,
                                ivBase64 = remote.iv,
                                vaultKey = vaultKey
                            )
                            val decryptedCard = NotePayloadCodec.flashcardFromPlaintextJson(
                                userId = uid,
                                json = plainJson,
                                deleted = remote.deleted
                            )
                            dao.upsertFlashcard(decryptedCard)
                            downloadedFlashcards++
                        }

                        local != null && local.syncStatus != SyncStatus.SYNCED.name -> {
                            dao.updateFlashcardSyncStatus(cardId, uid, SyncStatus.SYNCED.name)
                        }
                    }
                }

                // 3. Update vault_meta counts
                val activeNoteCount = dao.getAllNotesForSync(uid).count { !it.deleted }
                val activeCardCount = dao.getAllFlashcardsForSync(uid).count { !it.deleted }
                val metaRef = vaultMetaRef(uid)
                currentPath = metaRef.path
                if (metaRef.get().await().exists()) {
                    metaRef.update(
                        mapOf(
                            "noteCount" to activeNoteCount,
                            "flashcardCount" to activeCardCount,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }

                Result.success(
                    SyncReport(
                        uploadedNotes = uploadedNotes,
                        downloadedNotes = downloadedNotes,
                        uploadedFlashcards = uploadedFlashcards,
                        downloadedFlashcards = downloadedFlashcards,
                        syncedAtEpochMs = System.currentTimeMillis()
                    )
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.WRITE, currentPath)
                Result.failure(e)
            }
        }
}
