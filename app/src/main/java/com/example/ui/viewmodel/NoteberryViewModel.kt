package com.example.ui.viewmodel

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.AiChatMessage
import com.example.data.ai.NoteberryAiRepository
import com.example.data.local.ChecklistItem
import com.example.data.local.FlashcardEntity
import com.example.data.local.NoteCardTint
import com.example.data.local.NoteEntity
import com.example.data.local.NotePayloadCodec
import com.example.data.local.NoteTemplateCatalog
import com.example.data.local.NoteTemplateSpec
import com.example.data.local.NoteberryDao
import com.example.data.local.PaperTemplate
import com.example.data.local.SyncStatus
import com.example.data.remote.EncryptedCloudRepository
import com.example.data.remote.EncryptedNoteDoc
import com.example.data.remote.SyncReport
import com.example.data.remote.VaultMetaDoc
import com.example.security.AppSecurityPreferences
import com.example.security.PreferencesRepository
import com.example.security.VaultCryptoManager
import com.example.ui.screens.PlannerTemplateKind
import com.example.ui.theme.ThemeMode
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID
import javax.crypto.SecretKey

private const val TAG = "NoteberryVM"

sealed interface CloudVaultUiState {
    data object Loading : CloudVaultUiState
    data class Ready(val meta: VaultMetaDoc?, val envelopes: List<EncryptedNoteDoc>) : CloudVaultUiState
    data class Error(val message: String) : CloudVaultUiState
}

sealed interface AiTaskState {
    data object Idle : AiTaskState
    data class Loading(val label: String) : AiTaskState
    data class Streaming(val text: String) : AiTaskState
    data class Success(val text: String, val label: String) : AiTaskState
    data class Error(val message: String) : AiTaskState
}

data class LibraryFilterState(
    val searchQuery: String = "",
    val selectedFolder: String = "All",
    val selectedTag: String? = null,
    val gridView: Boolean = true
)

data class SyncUiState(
    val isVaultUnlocked: Boolean = false,
    val keyFingerprint: String? = null,
    val isSyncing: Boolean = false,
    val lastReport: SyncReport? = null,
    val statusMessage: String? = null,
    val errorMessage: String? = null
)

class NoteberryViewModel(
    val currentUserId: String,
    private val dao: NoteberryDao,
    private val cloudRepository: EncryptedCloudRepository,
    private val aiRepository: NoteberryAiRepository,
    private val preferencesRepository: PreferencesRepository,
    private val onNotesMutated: () -> Unit = {}
) : ViewModel() {

    private var activeVaultKey: SecretKey? = null

    val preferences: StateFlow<AppSecurityPreferences> = preferencesRepository.preferencesFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = AppSecurityPreferences()
        )

    private val _allNotes: StateFlow<List<NoteEntity>> = dao.observeActiveNotes(currentUserId)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList()
        )

    val activeNotes: StateFlow<List<NoteEntity>> = _allNotes

    val deletedNotes: StateFlow<List<NoteEntity>> = dao.observeDeletedNotes(currentUserId)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList()
        )

    val flashcards: StateFlow<List<FlashcardEntity>> = dao.observeActiveFlashcards(currentUserId)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList()
        )

    private val _filter = MutableStateFlow(LibraryFilterState())
    val filter: StateFlow<LibraryFilterState> = _filter.asStateFlow()

    val filteredNotes: StateFlow<List<NoteEntity>> = combine(_allNotes, _filter) { notes, f ->
        notes.filter { note ->
            val matchesFolder = f.selectedFolder == "All" ||
                (f.selectedFolder == "PDFs" && note.pdfUri.isNotBlank()) ||
                (f.selectedFolder == "Locked" && note.locked) ||
                note.folder.equals(f.selectedFolder, ignoreCase = true)

            val matchesTag = f.selectedTag == null ||
                note.tags.any { it.equals(f.selectedTag, ignoreCase = true) }

            val q = f.searchQuery.trim()
            val matchesQuery = q.isBlank() ||
                note.title.contains(q, ignoreCase = true) ||
                note.body.contains(q, ignoreCase = true) ||
                note.ocrText.contains(q, ignoreCase = true) ||
                note.aiSummary.contains(q, ignoreCase = true) ||
                note.tags.any { it.contains(q.removePrefix("#"), ignoreCase = true) }

            matchesFolder && matchesTag && matchesQuery
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = emptyList()
    )

    val allTags: StateFlow<List<String>> = _allNotes.map { notes ->
        notes.flatMap { it.tags }.distinct().sorted()
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = emptyList()
    )

    val allFolders: StateFlow<List<String>> = _allNotes.map { notes ->
        val defaults = listOf("All", "Personal", "Study", "Work", "PDFs", "Locked")
        val custom = notes.map { it.folder }.filter { it.isNotBlank() && it !in defaults }.distinct().sorted()
        defaults + custom
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = listOf("All", "Personal", "Study", "Work", "PDFs", "Locked")
    )

    val totalNoteCount: StateFlow<Int> = _allNotes.map { it.size }.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000L), 0
    )

    // Two-tier Firestore Flow error unwrapping for cloud vault status & ciphertext inspector
    val cloudVaultState: StateFlow<CloudVaultUiState> = combine(
        cloudRepository.observeVaultMeta(currentUserId),
        cloudRepository.observeEncryptedNoteEnvelopes(currentUserId)
    ) { meta, envelopes ->
        CloudVaultUiState.Ready(meta = meta, envelopes = envelopes) as CloudVaultUiState
    }.catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, "Error observing cloud vault", rootError)
        emit(CloudVaultUiState.Error(rootError.message ?: "Unable to connect to cloud vault"))
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = CloudVaultUiState.Loading
    )

    private val _syncState = MutableStateFlow(SyncUiState())
    val syncState: StateFlow<SyncUiState> = _syncState.asStateFlow()

    private val _aiState = MutableStateFlow<AiTaskState>(AiTaskState.Idle)
    val aiState: StateFlow<AiTaskState> = _aiState.asStateFlow()

    private val _chatMessages = MutableStateFlow<List<AiChatMessage>>(emptyList())
    val chatMessages: StateFlow<List<AiChatMessage>> = _chatMessages.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    init {
        restoreLocalVaultKeyIfPresent()
    }

    private fun restoreLocalVaultKeyIfPresent() {
        viewModelScope.launch {
            val prefs = preferencesRepository.preferencesFlow.first()
            if (prefs.vaultUserId == currentUserId &&
                !prefs.wrappedVaultKey.isNullOrBlank() &&
                !prefs.wrappedVaultKeyIv.isNullOrBlank()
            ) {
                val restored = withContext(Dispatchers.Default) {
                    VaultCryptoManager.unwrapVaultKeyFromLocalStorage(
                        prefs.wrappedVaultKey,
                        prefs.wrappedVaultKeyIv
                    )
                }
                if (restored != null) {
                    activeVaultKey = restored
                    _syncState.update {
                        it.copy(
                            isVaultUnlocked = true,
                            keyFingerprint = VaultCryptoManager.keyFingerprint(restored),
                            statusMessage = "Zero-knowledge vault key unlocked via Android Keystore"
                        )
                    }
                    if (prefs.autoSyncEnabled) {
                        syncNow(silent = true)
                    }
                }
            }
        }
    }

    fun consumeSnackbar() {
        _snackbarMessage.value = null
    }

    fun showMessage(msg: String) {
        _snackbarMessage.value = msg
    }

    // --- Library Filter Actions ---
    fun updateSearchQuery(query: String) = _filter.update { it.copy(searchQuery = query) }
    fun selectFolder(folder: String) = _filter.update { it.copy(selectedFolder = folder) }
    fun toggleTagFilter(tag: String) = _filter.update {
        it.copy(selectedTag = if (it.selectedTag == tag) null else tag)
    }
    fun toggleGridView() = _filter.update { it.copy(gridView = !it.gridView) }

    // --- Notes CRUD (Offline-first Room + Auto E2EE Sync) ---
    suspend fun createNewNote(
        title: String = "",
        folder: String = "Personal",
        paperTemplate: PaperTemplate = PaperTemplate.LINED,
        cardTint: NoteCardTint = NoteCardTint.CREAM,
        imageUri: String = "",
        pdfUri: String = ""
    ): NoteEntity {
        val now = System.currentTimeMillis()
        val note = NoteEntity(
            id = "note_" + UUID.randomUUID().toString().replace("-", "").take(16),
            userId = currentUserId,
            title = title,
            folder = if (folder == "All" || folder == "PDFs" || folder == "Locked" || folder == "Trash") "Personal" else folder,
            paperTemplate = paperTemplate.name,
            cardTint = cardTint.name,
            imageUri = imageUri,
            pdfUri = pdfUri,
            syncStatus = if (activeVaultKey != null) SyncStatus.PENDING_UPLOAD.name else SyncStatus.LOCAL_ONLY.name,
            createdAt = now,
            updatedAt = now
        )
        dao.upsertNote(note)
        onNotesMutated()
        return note
    }

    suspend fun createNoteFromTemplate(spec: NoteTemplateSpec): NoteEntity {
        val now = System.currentTimeMillis()
        val today = NoteTemplateCatalog.todayIso()
        val checklistItems = spec.starterChecklist.map { ChecklistItem(text = it) }
        val note = NoteEntity(
            id = "note_" + UUID.randomUUID().toString().replace("-", "").take(16),
            userId = currentUserId,
            title = spec.defaultNoteTitle(today),
            body = spec.bodyBuilder(today),
            folder = spec.folder,
            tagsCsv = NotePayloadCodec.joinTags(spec.tags),
            paperTemplate = spec.paperTemplate.name,
            cardTint = spec.cardTint.name,
            checklistJson = NotePayloadCodec.encodeChecklist(checklistItems),
            plannerDate = if (spec.setPlannerDateToday) today else "",
            syncStatus = if (activeVaultKey != null) SyncStatus.PENDING_UPLOAD.name else SyncStatus.LOCAL_ONLY.name,
            createdAt = now,
            updatedAt = now
        )
        dao.upsertNote(note)
        onNotesMutated()
        return note
    }

    private data class PlannerBlueprint(
        val title: String,
        val paperTemplate: PaperTemplate,
        val cardTint: NoteCardTint,
        val body: String,
        val checklist: List<ChecklistItem>,
        val tag: String
    )

    suspend fun createPlannerNote(dateIso: String, template: PlannerTemplateKind): NoteEntity {
        val now = System.currentTimeMillis()
        val blueprint = when (template) {
            PlannerTemplateKind.DAILY_PLANNER -> PlannerBlueprint(
                title = "Daily Plan — $dateIso",
                paperTemplate = PaperTemplate.LINED,
                cardTint = NoteCardTint.SUN,
                body = "# Daily Plan ($dateIso)\n\n## Top 3 Priorities\n- **Focus #1**: \n- **Focus #2**: \n- **Focus #3**: \n\n## Schedule & Time Blocks\n- 09:00 — Deep work\n- 13:00 — Review & admin\n- 17:00 — Wrap-up\n\n## Evening Reflection\n> What went well today?",
                checklist = listOf(
                    ChecklistItem(text = "Complete Top Priority #1"),
                    ChecklistItem(text = "Review flashcards or study deck"),
                    ChecklistItem(text = "Plan tomorrow's schedule")
                ),
                tag = "planner"
            )
            PlannerTemplateKind.CORNELL_LECTURE -> PlannerBlueprint(
                title = "Cornell Notes — $dateIso",
                paperTemplate = PaperTemplate.CORNELL,
                cardTint = NoteCardTint.LAVENDER,
                body = "# Lecture / Topic ($dateIso)\n\n## Cue Questions\n- What is the core concept?\n- How does this connect to prior topics?\n\n## Key Notes\n- ==Highlight key terms== and switch to the **Sketch** tab for the Cornell ruled canvas.\n\n## Summary\n> Summarize the main takeaway in 2–3 sentences.",
                checklist = listOf(
                    ChecklistItem(text = "Write cue questions in left margin"),
                    ChecklistItem(text = "Summarize lecture at bottom"),
                    ChecklistItem(text = "Generate AI flashcards from this note")
                ),
                tag = "cornell"
            )
            PlannerTemplateKind.WEEKLY_REVIEW -> PlannerBlueprint(
                title = "Weekly Review — $dateIso",
                paperTemplate = PaperTemplate.DOTTED,
                cardTint = NoteCardTint.MINT,
                body = "# Weekly Review ($dateIso)\n\n## Biggest Wins\n- \n\n## Lessons Learned\n- \n\n## Goals for Next Week\n- **Goal 1**: \n- **Goal 2**: \n\n> Consistency beats intensity.",
                checklist = listOf(
                    ChecklistItem(text = "Archive or organize completed notes"),
                    ChecklistItem(text = "Sync encrypted cloud vault backup"),
                    ChecklistItem(text = "Set top 3 goals for next week")
                ),
                tag = "weekly"
            )
        }
        val note = NoteEntity(
            id = "note_" + UUID.randomUUID().toString().replace("-", "").take(16),
            userId = currentUserId,
            title = blueprint.title,
            body = blueprint.body,
            folder = "Personal",
            tagsCsv = NotePayloadCodec.joinTags(listOf("planner", blueprint.tag)),
            paperTemplate = blueprint.paperTemplate.name,
            cardTint = blueprint.cardTint.name,
            checklistJson = NotePayloadCodec.encodeChecklist(blueprint.checklist),
            plannerDate = dateIso,
            syncStatus = if (activeVaultKey != null) SyncStatus.PENDING_UPLOAD.name else SyncStatus.LOCAL_ONLY.name,
            createdAt = now,
            updatedAt = now
        )
        dao.upsertNote(note)
        return note
    }

    suspend fun getNoteById(noteId: String): NoteEntity? = dao.getNoteById(noteId, currentUserId)

    fun saveNote(note: NoteEntity) {
        viewModelScope.launch {
            val updated = note.copy(
                userId = currentUserId,
                syncStatus = if (activeVaultKey != null) SyncStatus.PENDING_UPLOAD.name else SyncStatus.LOCAL_ONLY.name,
                updatedAt = System.currentTimeMillis()
            )
            dao.upsertNote(updated)
            onNotesMutated()
            if (activeVaultKey != null && preferences.value.autoSyncEnabled) {
                syncNow(silent = true)
            }
        }
    }

    fun togglePinNote(note: NoteEntity) {
        saveNote(note.copy(pinned = !note.pinned))
    }

    fun toggleLockNote(note: NoteEntity) {
        if (!note.locked && !preferences.value.isPinEnabled) {
            _snackbarMessage.value = "Set a PIN in the Vault tab before locking individual notes."
            return
        }
        saveNote(note.copy(locked = !note.locked))
    }

    fun deleteNote(noteId: String) {
        viewModelScope.launch {
            dao.softDeleteNote(noteId, currentUserId)
            onNotesMutated()
            _snackbarMessage.value = "Moved to Trash"
            if (activeVaultKey != null && preferences.value.autoSyncEnabled) {
                syncNow(silent = true)
            }
        }
    }

    fun restoreNote(noteId: String) {
        viewModelScope.launch {
            dao.restoreNote(noteId, currentUserId)
            onNotesMutated()
            _snackbarMessage.value = "Note restored from Trash"
            if (activeVaultKey != null && preferences.value.autoSyncEnabled) {
                syncNow(silent = true)
            }
        }
    }

    fun permanentlyDeleteNote(noteId: String) {
        viewModelScope.launch {
            dao.permanentlyDeleteNote(noteId, currentUserId)
            onNotesMutated()
            _snackbarMessage.value = "Note permanently deleted"
        }
    }

    fun emptyTrash() {
        viewModelScope.launch {
            dao.emptyTrash(currentUserId)
            onNotesMutated()
            _snackbarMessage.value = "Trash emptied"
        }
    }

    fun renameTagAcrossNotes(oldTag: String, newTag: String) {
        val cleanNew = newTag.trim().removePrefix("#")
        if (cleanNew.isBlank()) return
        viewModelScope.launch {
            val notes = dao.getAllNotesForSync(currentUserId).filter { !it.deleted }
            notes.forEach { note ->
                if (note.tags.any { it.equals(oldTag, ignoreCase = true) }) {
                    val replaced = note.tags.map { if (it.equals(oldTag, ignoreCase = true)) cleanNew else it }
                    dao.upsertNote(
                        note.copy(
                            tagsCsv = NotePayloadCodec.joinTags(replaced),
                            syncStatus = if (activeVaultKey != null) SyncStatus.PENDING_UPLOAD.name else SyncStatus.LOCAL_ONLY.name,
                            updatedAt = System.currentTimeMillis()
                        )
                    )
                }
            }
            if (_filter.value.selectedTag.equals(oldTag, ignoreCase = true)) {
                _filter.update { it.copy(selectedTag = cleanNew) }
            }
            _snackbarMessage.value = "Renamed #$oldTag to #$cleanNew"
        }
    }

    // --- Flashcards CRUD ---
    fun addFlashcard(front: String, back: String, tag: String, noteId: String = "") {
        if (front.isBlank() || back.isBlank()) return
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            dao.upsertFlashcard(
                FlashcardEntity(
                    userId = currentUserId,
                    noteId = noteId,
                    front = front.trim(),
                    back = back.trim(),
                    tag = tag.trim().removePrefix("#").ifBlank { "Study" },
                    syncStatus = if (activeVaultKey != null) SyncStatus.PENDING_UPLOAD.name else SyncStatus.LOCAL_ONLY.name,
                    createdAt = now,
                    updatedAt = now
                )
            )
            if (activeVaultKey != null && preferences.value.autoSyncEnabled) {
                syncNow(silent = true)
            }
        }
    }

    fun rateFlashcard(card: FlashcardEntity, masteryLevel: Int) {
        viewModelScope.launch {
            dao.upsertFlashcard(
                card.copy(
                    masteryLevel = masteryLevel.coerceIn(0, 2),
                    reviewCount = card.reviewCount + 1,
                    syncStatus = if (activeVaultKey != null) SyncStatus.PENDING_UPLOAD.name else SyncStatus.LOCAL_ONLY.name,
                    updatedAt = System.currentTimeMillis()
                )
            )
        }
    }

    fun deleteFlashcard(cardId: String) {
        viewModelScope.launch {
            dao.softDeleteFlashcard(cardId, currentUserId)
        }
    }

    // --- E2EE Cloud Vault Setup, Unlock & Bidirectional Sync ---
    fun setupNewVaultPassphrase(passphrase: String) {
        viewModelScope.launch {
            _syncState.update { it.copy(isSyncing = true, errorMessage = null, statusMessage = "Deriving AES-256 key (PBKDF2-SHA256)…") }
            val result = cloudRepository.initializeVault(currentUserId, passphrase)
            result.onSuccess { key ->
                activeVaultKey = key
                preferencesRepository.saveWrappedVaultKey(currentUserId, key)
                _syncState.update {
                    it.copy(
                        isVaultUnlocked = true,
                        keyFingerprint = VaultCryptoManager.keyFingerprint(key),
                        isSyncing = false,
                        statusMessage = "Encrypted vault initialized. Syncing notes…"
                    )
                }
                syncNow(silent = false)
            }.onFailure { err ->
                _syncState.update {
                    it.copy(
                        isSyncing = false,
                        errorMessage = err.localizedMessage ?: "Failed to initialize encrypted vault"
                    )
                }
            }
        }
    }

    fun unlockExistingCloudVault(passphrase: String) {
        viewModelScope.launch {
            _syncState.update { it.copy(isSyncing = true, errorMessage = null, statusMessage = "Verifying passphrase locally…") }
            val result = cloudRepository.unlockExistingVault(currentUserId, passphrase)
            result.onSuccess { key ->
                activeVaultKey = key
                preferencesRepository.saveWrappedVaultKey(currentUserId, key)
                _syncState.update {
                    it.copy(
                        isVaultUnlocked = true,
                        keyFingerprint = VaultCryptoManager.keyFingerprint(key),
                        isSyncing = false,
                        statusMessage = "Vault unlocked! Decrypting cloud backup…"
                    )
                }
                syncNow(silent = false)
            }.onFailure { err ->
                _syncState.update {
                    it.copy(
                        isSyncing = false,
                        errorMessage = err.localizedMessage ?: "Unable to unlock vault"
                    )
                }
            }
        }
    }

    fun syncNow(silent: Boolean = false) {
        val key = activeVaultKey
        if (key == null) {
            if (!silent) {
                _syncState.update { it.copy(errorMessage = "Set up or unlock your E2EE vault passphrase first.") }
            }
            return
        }
        if (_syncState.value.isSyncing) return

        viewModelScope.launch {
            _syncState.update { it.copy(isSyncing = true, errorMessage = null) }
            val result = cloudRepository.syncBidirectional(currentUserId, key)
            result.onSuccess { report ->
                preferencesRepository.setLastSyncEpochMs(report.syncedAtEpochMs)
                val summary = "Synced: ↑${report.uploadedNotes} notes, ↓${report.downloadedNotes} restored, ↑${report.uploadedFlashcards} cards"
                _syncState.update {
                    it.copy(
                        isSyncing = false,
                        lastReport = report,
                        statusMessage = summary,
                        errorMessage = null
                    )
                }
                if (!silent) {
                    _snackbarMessage.value = "E2EE Backup complete ($summary)"
                }
            }.onFailure { err ->
                _syncState.update {
                    it.copy(
                        isSyncing = false,
                        errorMessage = err.localizedMessage ?: "Encrypted sync failed"
                    )
                }
                if (!silent) {
                    _snackbarMessage.value = "Sync failed: ${err.localizedMessage ?: "Unknown error"}"
                }
            }
        }
    }

    fun clearLocalVaultKey() {
        viewModelScope.launch {
            activeVaultKey = null
            preferencesRepository.clearWrappedVaultKey()
            _syncState.update {
                SyncUiState(
                    isVaultUnlocked = false,
                    statusMessage = "Local vault key cleared. Re-enter passphrase to sync."
                )
            }
        }
    }

    // --- Security & Appearance Preferences ---
    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { preferencesRepository.setThemeMode(mode) }
    }

    fun savePin(pin: String) {
        viewModelScope.launch {
            preferencesRepository.savePin(pin)
            _snackbarMessage.value = "PIN lock enabled"
        }
    }

    fun clearPin() {
        viewModelScope.launch {
            preferencesRepository.clearPin()
            _snackbarMessage.value = "PIN & biometric lock disabled"
        }
    }

    fun setBiometricEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setBiometricEnabled(enabled) }
    }

    fun setLockOnBackground(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setLockOnBackground(enabled) }
    }

    fun setAutoSyncEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setAutoSyncEnabled(enabled) }
    }

    // --- Firebase AI Logic Study Assistant ---
    fun resetAiState() {
        _aiState.value = AiTaskState.Idle
    }

    fun clearAiChat() {
        _chatMessages.value = emptyList()
        _aiState.value = AiTaskState.Idle
    }

    fun summarizeNoteWithAi(note: NoteEntity, onSummaryReady: (String) -> Unit) {
        viewModelScope.launch {
            _aiState.value = AiTaskState.Loading("Summarizing note with Noteberry AI…")
            val result = aiRepository.summarizeNote(note.title, note.body, note.ocrText)
            result.onSuccess { summary ->
                _aiState.value = AiTaskState.Success(summary, "AI Summary")
                onSummaryReady(summary)
            }.onFailure { err ->
                _aiState.value = AiTaskState.Error(err.localizedMessage ?: "Summarization failed")
            }
        }
    }

    fun polishGrammarWithAi(text: String, onPolished: (String) -> Unit) {
        if (text.isBlank()) {
            _aiState.value = AiTaskState.Error("Write some note text first to check grammar.")
            return
        }
        viewModelScope.launch {
            _aiState.value = AiTaskState.Loading("Checking grammar & clarity…")
            val result = aiRepository.polishGrammar(text)
            result.onSuccess { polished ->
                _aiState.value = AiTaskState.Success(polished, "Grammar & Clarity Polish")
                onPolished(polished)
            }.onFailure { err ->
                _aiState.value = AiTaskState.Error(err.localizedMessage ?: "Grammar check failed")
            }
        }
    }

    fun extractOcrWithAi(bitmap: Bitmap, hint: String, onExtracted: (String) -> Unit) {
        viewModelScope.launch {
            _aiState.value = AiTaskState.Loading("Transcribing $hint with Vision AI…")
            val result = aiRepository.extractHandwritingOrImageOcr(bitmap, hint)
            result.onSuccess { text ->
                _aiState.value = AiTaskState.Success(text, "Handwriting / Visual OCR")
                onExtracted(text)
            }.onFailure { err ->
                _aiState.value = AiTaskState.Error(err.localizedMessage ?: "OCR extraction failed")
            }
        }
    }

    fun generateFlashcardsWithAi(note: NoteEntity) {
        viewModelScope.launch {
            _aiState.value = AiTaskState.Loading("Generating active recall flashcards…")
            val result = aiRepository.generateFlashcardsFromNote(note.title, note.body, note.ocrText)
            result.onSuccess { drafts ->
                val now = System.currentTimeMillis()
                val entities = drafts.map { d ->
                    FlashcardEntity(
                        userId = currentUserId,
                        noteId = note.id,
                        front = d.front,
                        back = d.back,
                        tag = d.tag,
                        syncStatus = if (activeVaultKey != null) SyncStatus.PENDING_UPLOAD.name else SyncStatus.LOCAL_ONLY.name,
                        createdAt = now,
                        updatedAt = now
                    )
                }
                dao.upsertFlashcards(entities)
                _aiState.value = AiTaskState.Success(
                    "Created ${entities.size} flashcards and saved them to your Study deck!",
                    "Flashcards Ready"
                )
                _snackbarMessage.value = "Added ${entities.size} AI flashcards to Study tab"
                if (activeVaultKey != null && preferences.value.autoSyncEnabled) {
                    syncNow(silent = true)
                }
            }.onFailure { err ->
                _aiState.value = AiTaskState.Error(err.localizedMessage ?: "Could not generate flashcards")
            }
        }
    }

    fun sendStudyChatMessage(noteContext: String, prompt: String, attachedBitmap: Bitmap? = null) {
        val trimmed = prompt.trim()
        if (trimmed.isBlank()) return
        val historySnapshot = _chatMessages.value
        _chatMessages.update { it + AiChatMessage(role = "user", text = trimmed) }

        viewModelScope.launch {
            _aiState.value = AiTaskState.Loading("Thinking…")
            val sb = StringBuilder()
            try {
                aiRepository.streamStudyAssistant(
                    noteContext = noteContext,
                    userPrompt = trimmed,
                    history = historySnapshot,
                    attachedBitmap = attachedBitmap
                ).collect { chunk ->
                    sb.append(chunk)
                    _aiState.value = AiTaskState.Streaming(sb.toString())
                }
                val finalAnswer = sb.toString().trim()
                if (finalAnswer.isNotBlank()) {
                    _chatMessages.update { it + AiChatMessage(role = "model", text = finalAnswer) }
                    _aiState.value = AiTaskState.Idle
                } else {
                    _aiState.value = AiTaskState.Error("Noteberry AI returned an empty response.")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Study chat failed", e)
                _aiState.value = AiTaskState.Error(e.localizedMessage ?: "AI chat failed")
            }
        }
    }
}
