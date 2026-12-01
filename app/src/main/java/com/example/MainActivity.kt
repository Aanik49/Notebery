package com.example

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.EnhancedEncryption
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.EnhancedEncryption
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.School
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.ai.NoteberryAiRepository
import com.example.data.local.NoteEntity
import com.example.data.local.NoteberryDatabase
import com.example.data.remote.EncryptedCloudRepository
import com.example.data.remote.authStateFlow
import com.example.data.remote.configureAppCheck
import com.example.data.remote.signOutGoogle
import com.example.security.AppSecurityPreferences
import com.example.security.PreferencesRepository
import com.example.ui.components.TemplateGallerySheet
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.NoteEditorScreen
import com.example.ui.screens.PinFlowMode
import com.example.ui.screens.PinLockScreen
import com.example.ui.screens.PlannerScreen
import com.example.ui.screens.StudyScreen
import com.example.ui.screens.VaultSecurityScreen
import com.example.ui.theme.NoteberryTheme
import com.example.ui.theme.ThemeMode
import com.example.ui.viewmodel.NoteberryViewModel
import com.example.widget.NoteberryQuickWidgetProvider
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class MainActivity : FragmentActivity() {
    private val _pendingWidgetAction = MutableStateFlow<String?>(null)
    private val pendingWidgetAction: StateFlow<String?> = _pendingWidgetAction.asStateFlow()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent BEFORE Compose UI, ViewModels, or Firebase calls
        configureAppCheck(this, intent)
        extractWidgetAction(intent)

        enableEdgeToEdge()

        setContent {
            val context = LocalContext.current
            val prefsRepo = remember(context) { PreferencesRepository(context.applicationContext) }
            val prefs by prefsRepo.preferencesFlow.collectAsStateWithLifecycle(
                initialValue = AppSecurityPreferences()
            )
            val widgetAction by pendingWidgetAction.collectAsStateWithLifecycle()

            NoteberryTheme(themeMode = prefs.themeMode) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    NoteberryRoot(
                        prefsRepo = prefsRepo,
                        pendingWidgetAction = widgetAction,
                        onConsumeWidgetAction = { _pendingWidgetAction.value = null }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractWidgetAction(intent)
    }

    private fun extractWidgetAction(intent: Intent?) {
        val action = intent?.getStringExtra(NoteberryQuickWidgetProvider.EXTRA_WIDGET_ACTION)
        if (!action.isNullOrBlank()) {
            _pendingWidgetAction.value = action
            intent.removeExtra(NoteberryQuickWidgetProvider.EXTRA_WIDGET_ACTION)
        }
    }
}

@Composable
private fun NoteberryRoot(
    prefsRepo: PreferencesRepository,
    pendingWidgetAction: String?,
    onConsumeWidgetAction: () -> Unit
) {
    val auth = remember { Firebase.auth }
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser

    if (user == null) {
        AuthScreen(onAuthSuccess = {})
    } else {
        key(user.uid) {
            NoteberryAuthenticatedApp(
                user = user,
                prefsRepo = prefsRepo,
                pendingWidgetAction = pendingWidgetAction,
                onConsumeWidgetAction = onConsumeWidgetAction
            )
        }
    }
}

@Composable
private fun NoteberryAuthenticatedApp(
    user: FirebaseUser,
    prefsRepo: PreferencesRepository,
    pendingWidgetAction: String?,
    onConsumeWidgetAction: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: NoteberryViewModel = viewModel(
        key = user.uid,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                val localDao = NoteberryDatabase.getInstance(app).dao()
                val cloudRepo = EncryptedCloudRepository(db = db, dao = localDao)
                val aiRepo = NoteberryAiRepository()
                NoteberryViewModel(
                    currentUserId = user.uid,
                    dao = localDao,
                    cloudRepository = cloudRepo,
                    aiRepository = aiRepo,
                    preferencesRepository = prefsRepo,
                    onNotesMutated = { NoteberryQuickWidgetProvider.requestRefresh(app) }
                )
            }
        }
    )

    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val activeNotes by viewModel.activeNotes.collectAsStateWithLifecycle()
    val filteredNotes by viewModel.filteredNotes.collectAsStateWithLifecycle()
    val deletedNotes by viewModel.deletedNotes.collectAsStateWithLifecycle()
    val flashcards by viewModel.flashcards.collectAsStateWithLifecycle()
    val filter by viewModel.filter.collectAsStateWithLifecycle()
    val folders by viewModel.allFolders.collectAsStateWithLifecycle()
    val tags by viewModel.allTags.collectAsStateWithLifecycle()
    val totalNoteCount by viewModel.totalNoteCount.collectAsStateWithLifecycle()
    val cloudVaultState by viewModel.cloudVaultState.collectAsStateWithLifecycle()
    val syncState by viewModel.syncState.collectAsStateWithLifecycle()
    val aiState by viewModel.aiState.collectAsStateWithLifecycle()
    val chatMessages by viewModel.chatMessages.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(snackbarMessage) {
        snackbarMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeSnackbar()
        }
    }

    // App Lock & Private Note Lock State
    var isAppLocked by remember { mutableStateOf(false) }
    var hasCheckedInitialLock by remember { mutableStateOf(false) }
    var showPinSetupOverlay by remember { mutableStateOf(false) }
    var pendingLockedNote by remember { mutableStateOf<NoteEntity?>(null) }

    // Enforce initial app lock once preferences load
    LaunchedEffect(preferences.isPinEnabled) {
        if (!hasCheckedInitialLock && preferences.isPinEnabled) {
            isAppLocked = true
            hasCheckedInitialLock = true
        } else if (!preferences.isPinEnabled) {
            isAppLocked = false
        }
    }

    // Auto-lock on background when enabled
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, preferences.isPinEnabled, preferences.lockOnBackground) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP && preferences.isPinEnabled && preferences.lockOnBackground) {
                isAppLocked = true
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Navigation State
    var selectedTab by remember { mutableIntStateOf(0) } // 0=Notes, 1=Planner, 2=Study, 3=Vault
    var activeNote by remember { mutableStateOf<NoteEntity?>(null) }
    var activeNoteInitialTab by remember { mutableIntStateOf(0) }
    var showTemplateGallery by remember { mutableStateOf(false) }

    // Execute Home Screen Widget quick-capture action once signed in & unlocked
    LaunchedEffect(pendingWidgetAction, isAppLocked) {
        if (pendingWidgetAction != null && !isAppLocked) {
            when (pendingWidgetAction) {
                NoteberryQuickWidgetProvider.ACTION_QUICK_NOTE -> {
                    val created = viewModel.createNewNote(folder = "Personal")
                    activeNoteInitialTab = 0
                    activeNote = created
                }
                NoteberryQuickWidgetProvider.ACTION_QUICK_SKETCH -> {
                    val created = viewModel.createNewNote(
                        title = "Quick Sketch",
                        folder = "Personal"
                    )
                    activeNoteInitialTab = 1
                    activeNote = created
                }
                NoteberryQuickWidgetProvider.ACTION_OPEN_TEMPLATES -> {
                    activeNote = null
                    selectedTab = 0
                    showTemplateGallery = true
                }
                NoteberryQuickWidgetProvider.ACTION_OPEN_PLANNER -> {
                    activeNote = null
                    selectedTab = 1
                }
            }
            onConsumeWidgetAction()
        }
    }

    // Direct PDF & Photo Quick-Create Launchers from Home FAB
    val quickPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: SecurityException) {
            }
            scope.launch {
                val created = viewModel.createNewNote(
                    title = "PDF Study Note",
                    folder = "Study",
                    pdfUri = uri.toString()
                )
                activeNoteInitialTab = 2
                activeNote = created
            }
        }
    }

    val quickPhotoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: SecurityException) {
            }
            scope.launch {
                val created = viewModel.createNewNote(
                    title = "Visual Scan Note",
                    folder = "Study",
                    imageUri = uri.toString()
                )
                activeNoteInitialTab = 0
                activeNote = created
            }
        }
    }

    // 1. Full App PIN / Biometric Lock Gate
    if (isAppLocked && preferences.isPinEnabled) {
        PinLockScreen(
            mode = PinFlowMode.UNLOCK,
            title = stringResource(R.string.unlock_vault_title),
            subtitle = stringResource(R.string.unlock_vault_subtitle),
            pinHash = preferences.pinHash,
            pinSalt = preferences.pinSalt,
            biometricEnabled = preferences.biometricEnabled,
            onUnlocked = { isAppLocked = false }
        )
        return
    }

    // 2. PIN Setup Flow Overlay
    if (showPinSetupOverlay) {
        PinLockScreen(
            mode = PinFlowMode.SETUP,
            title = "Set Noteberry PIN",
            subtitle = "Choose a 4-digit PIN to protect your notes",
            onPinCreated = { pin ->
                viewModel.savePin(pin)
                showPinSetupOverlay = false
            },
            onCancel = { showPinSetupOverlay = false }
        )
        return
    }

    // 3. Individual Private Note Unlock Gate
    val lockedTarget = pendingLockedNote
    if (lockedTarget != null && preferences.isPinEnabled) {
        PinLockScreen(
            mode = PinFlowMode.UNLOCK,
            title = "Unlock Private Note",
            subtitle = lockedTarget.title.ifBlank { "Private Note" },
            pinHash = preferences.pinHash,
            pinSalt = preferences.pinSalt,
            biometricEnabled = preferences.biometricEnabled,
            onUnlocked = {
                activeNoteInitialTab = 0
                activeNote = lockedTarget
                pendingLockedNote = null
            },
            onCancel = { pendingLockedNote = null }
        )
        return
    }

    // 4. Note Editor Screen
    val openNote = activeNote
    if (openNote != null) {
        NoteEditorScreen(
            initialNote = openNote,
            initialTab = activeNoteInitialTab,
            themeMode = preferences.themeMode,
            aiState = aiState,
            chatMessages = chatMessages,
            onSaveNote = { viewModel.saveNote(it) },
            onDeleteNote = { viewModel.deleteNote(it) },
            onToggleLockNote = { viewModel.toggleLockNote(it) },
            onSummarizeAi = { note, cb -> viewModel.summarizeNoteWithAi(note, cb) },
            onPolishGrammarAi = { text, cb -> viewModel.polishGrammarWithAi(text, cb) },
            onOcrBitmapAi = { bmp, hint, cb -> viewModel.extractOcrWithAi(bmp, hint, cb) },
            onGenerateFlashcardsAi = { note -> viewModel.generateFlashcardsWithAi(note) },
            onSendChatAi = { ctx, prompt, bmp -> viewModel.sendStudyChatMessage(ctx, prompt, bmp) },
            onClearAiChat = { viewModel.clearAiChat() },
            onShowMessage = { msg -> viewModel.showMessage(msg) },
            onBack = {
                viewModel.resetAiState()
                activeNote = null
            }
        )
        return
    }

    // 5. Adaptive Main Shell (NavigationBar on Compact, NavigationRail on Medium/Expanded tablets)
    val navItems = listOf(
        Triple(stringResource(R.string.tab_notes), Icons.Filled.MenuBook, Icons.Outlined.MenuBook),
        Triple(stringResource(R.string.tab_planner), Icons.Filled.CalendarMonth, Icons.Outlined.CalendarMonth),
        Triple(stringResource(R.string.tab_study), Icons.Filled.School, Icons.Outlined.School),
        Triple(stringResource(R.string.tab_vault), Icons.Filled.EnhancedEncryption, Icons.Outlined.EnhancedEncryption)
    )

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(windowInsets = WindowInsets.navigationBars) {
                        navItems.forEachIndexed { idx, (label, filled, outlined) ->
                            NavigationBarItem(
                                selected = selectedTab == idx,
                                onClick = { selectedTab = idx },
                                icon = {
                                    Icon(
                                        imageVector = if (selectedTab == idx) filled else outlined,
                                        contentDescription = label
                                    )
                                },
                                label = { Text(label) },
                                modifier = Modifier.testTag("nav_tab_${label.lowercase()}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail {
                        navItems.forEachIndexed { idx, (label, filled, outlined) ->
                            NavigationRailItem(
                                selected = selectedTab == idx,
                                onClick = { selectedTab = idx },
                                icon = {
                                    Icon(
                                        imageVector = if (selectedTab == idx) filled else outlined,
                                        contentDescription = label
                                    )
                                },
                                label = { Text(label) },
                                modifier = Modifier.testTag("rail_tab_${label.lowercase()}")
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    when (selectedTab) {
                        0 -> HomeScreen(
                            notes = filteredNotes,
                            deletedNotes = deletedNotes,
                            filter = filter,
                            folders = folders,
                            tags = tags,
                            syncState = syncState,
                            themeMode = preferences.themeMode,
                            onSearchChange = { viewModel.updateSearchQuery(it) },
                            onSelectFolder = { viewModel.selectFolder(it) },
                            onToggleTag = { viewModel.toggleTagFilter(it) },
                            onRenameTag = { oldTag, newTag -> viewModel.renameTagAcrossNotes(oldTag, newTag) },
                            onToggleGrid = { viewModel.toggleGridView() },
                            onToggleThemeQuick = {
                                val next = when (preferences.themeMode) {
                                    ThemeMode.DARK -> ThemeMode.LIGHT
                                    else -> ThemeMode.DARK
                                }
                                viewModel.setThemeMode(next)
                            },
                            onSyncQuickTap = {
                                if (syncState.isVaultUnlocked) viewModel.syncNow(silent = false)
                                else selectedTab = 3
                            },
                            onOpenNote = { note ->
                                if (note.locked && preferences.isPinEnabled) {
                                    pendingLockedNote = note
                                } else {
                                    activeNoteInitialTab = if (note.pdfUri.isNotBlank()) 2 else 0
                                    activeNote = note
                                }
                            },
                            onRestoreNote = { noteId -> viewModel.restoreNote(noteId) },
                            onPermanentDeleteNote = { noteId -> viewModel.permanentlyDeleteNote(noteId) },
                            onEmptyTrash = { viewModel.emptyTrash() },
                            onOpenTemplates = { showTemplateGallery = true },
                            onCreateTextNote = {
                                scope.launch {
                                    val created = viewModel.createNewNote(folder = filter.selectedFolder)
                                    activeNoteInitialTab = 0
                                    activeNote = created
                                }
                            },
                            onCreateSketchNote = {
                                scope.launch {
                                    val created = viewModel.createNewNote(
                                        title = "Handwritten Sketch",
                                        folder = filter.selectedFolder
                                    )
                                    activeNoteInitialTab = 1
                                    activeNote = created
                                }
                            },
                            onCreatePdfNote = {
                                quickPdfLauncher.launch(arrayOf("application/pdf"))
                            },
                            onCreatePhotoNote = {
                                quickPhotoLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                        )

                        1 -> PlannerScreen(
                            notes = activeNotes,
                            onOpenNote = { note ->
                                if (note.locked && preferences.isPinEnabled) {
                                    pendingLockedNote = note
                                } else {
                                    activeNoteInitialTab = if (note.pdfUri.isNotBlank()) 2 else 0
                                    activeNote = note
                                }
                            },
                            onCreatePlannerNote = { dateIso, template ->
                                scope.launch {
                                    val created = viewModel.createPlannerNote(dateIso, template)
                                    activeNoteInitialTab = 0
                                    activeNote = created
                                }
                            }
                        )

                        2 -> StudyScreen(
                            flashcards = flashcards,
                            notes = activeNotes,
                            aiState = aiState,
                            onAddCard = { front, back, tag -> viewModel.addFlashcard(front, back, tag) },
                            onRateCard = { card, level -> viewModel.rateFlashcard(card, level) },
                            onDeleteCard = { cardId -> viewModel.deleteFlashcard(cardId) },
                            onGenerateFromNote = { note -> viewModel.generateFlashcardsWithAi(note) }
                        )

                        3 -> VaultSecurityScreen(
                            userEmail = user.email.orEmpty(),
                            userDisplayName = user.displayName.orEmpty(),
                            totalLocalNotes = totalNoteCount,
                            preferences = preferences,
                            cloudVaultState = cloudVaultState,
                            syncState = syncState,
                            onSetupVaultPassphrase = { viewModel.setupNewVaultPassphrase(it) },
                            onUnlockCloudVault = { viewModel.unlockExistingCloudVault(it) },
                            onSyncNow = { viewModel.syncNow(silent = false) },
                            onClearLocalVaultKey = { viewModel.clearLocalVaultKey() },
                            onOpenPinSetup = { showPinSetupOverlay = true },
                            onClearPin = { viewModel.clearPin() },
                            onToggleBiometric = { viewModel.setBiometricEnabled(it) },
                            onToggleLockOnBackground = { viewModel.setLockOnBackground(it) },
                            onToggleAutoSync = { viewModel.setAutoSyncEnabled(it) },
                            onLockNow = { isAppLocked = true },
                            onSelectTheme = { viewModel.setThemeMode(it) },
                            onSignOut = {
                                signOutGoogle(
                                    credentialManager = credentialManager,
                                    scope = scope
                                )
                            }
                        )
                    }
                }
            }
        }

        // Note Templates Gallery Modal Sheet + One-Tap Home Screen Widget Pin
        if (showTemplateGallery) {
            val isDark = when (preferences.themeMode) {
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
            }
            val canPinWidget = remember(context) { NoteberryQuickWidgetProvider.canRequestPin(context) }
            TemplateGallerySheet(
                isDark = isDark,
                canPinWidget = canPinWidget,
                onSelectTemplate = { spec ->
                    showTemplateGallery = false
                    scope.launch {
                        val created = viewModel.createNoteFromTemplate(spec)
                        activeNoteInitialTab = 0
                        activeNote = created
                    }
                },
                onRequestPinWidget = {
                    val requested = NoteberryQuickWidgetProvider.requestPinWidget(context)
                    showTemplateGallery = false
                    if (requested) {
                        viewModel.showMessage("Confirm in your launcher to pin the Noteberry widget")
                    } else {
                        viewModel.showMessage("Long-press your home screen to add the Noteberry widget")
                    }
                },
                onDismiss = { showTemplateGallery = false }
            )
        }
    }
}
