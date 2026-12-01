package com.example.ui.screens

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.automirrored.filled.NavigateBefore
import androidx.compose.material.icons.automirrored.filled.NavigateNext
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FormatBold
import androidx.compose.material.icons.filled.FormatItalic
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.filled.Highlight
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.NoteAdd
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Spellcheck
import androidx.compose.material.icons.filled.Summarize
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.ai.AiChatMessage
import com.example.data.local.ChecklistItem
import com.example.data.local.NoteCardTint
import com.example.data.local.NoteEntity
import com.example.data.local.NotePayloadCodec
import com.example.data.local.PaperTemplate
import com.example.export.ExportShareHelper
import com.example.ui.components.HandwritingCanvasStudio
import com.example.ui.components.PdfAnnotationStudio
import com.example.ui.components.RichTextHelper
import com.example.ui.components.VideoStudyBar
import com.example.ui.components.renderStrokesToBitmap
import com.example.ui.theme.ThemeMode
import com.example.ui.viewmodel.AiTaskState
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoteEditorScreen(
    initialNote: NoteEntity,
    initialTab: Int = 0, // 0=Write, 1=Sketch, 2=PDF, 3=AI Study
    themeMode: ThemeMode,
    aiState: AiTaskState,
    chatMessages: List<AiChatMessage>,
    onSaveNote: (NoteEntity) -> Unit,
    onDeleteNote: (String) -> Unit,
    onToggleLockNote: (NoteEntity) -> Unit,
    onSummarizeAi: (NoteEntity, (String) -> Unit) -> Unit,
    onPolishGrammarAi: (String, (String) -> Unit) -> Unit,
    onOcrBitmapAi: (Bitmap, String, (String) -> Unit) -> Unit,
    onGenerateFlashcardsAi: (NoteEntity) -> Unit,
    onSendChatAi: (String, String, Bitmap?) -> Unit,
    onClearAiChat: () -> Unit,
    onShowMessage: (String) -> Unit = {},
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    var selectedTab by remember { mutableIntStateOf(initialTab.coerceIn(0, 3)) }
    var title by remember(initialNote.id) { mutableStateOf(initialNote.title) }
    var bodyFieldValue by remember(initialNote.id) { mutableStateOf(TextFieldValue(initialNote.body)) }
    var isPreviewMode by remember { mutableStateOf(false) }
    var folder by remember(initialNote.id) { mutableStateOf(initialNote.folder) }
    var tags by remember(initialNote.id) { mutableStateOf(initialNote.tags) }
    var paperTemplate by remember(initialNote.id) { mutableStateOf(initialNote.templateEnum) }
    var cardTint by remember(initialNote.id) { mutableStateOf(initialNote.tintEnum) }
    var pinned by remember(initialNote.id) { mutableStateOf(initialNote.pinned) }
    var locked by remember(initialNote.id) { mutableStateOf(initialNote.locked) }
    var checklist by remember(initialNote.id) { mutableStateOf(NotePayloadCodec.decodeChecklist(initialNote.checklistJson)) }
    var strokes by remember(initialNote.id) { mutableStateOf(NotePayloadCodec.decodeStrokes(initialNote.strokesJson)) }
    var studyTapes by remember(initialNote.id) { mutableStateOf(NotePayloadCodec.decodeStudyTapes(initialNote.studyTapesJson)) }
    var stickers by remember(initialNote.id) { mutableStateOf(NotePayloadCodec.decodeStickers(initialNote.stickersJson)) }
    var sketchPageCount by remember(initialNote.id) { mutableIntStateOf(initialNote.sketchPageCount.coerceAtLeast(1)) }
    var currentSketchPage by remember(initialNote.id) { mutableIntStateOf(0) }
    var plannerDate by remember(initialNote.id) { mutableStateOf(initialNote.plannerDate) }
    var ocrText by remember(initialNote.id) { mutableStateOf(initialNote.ocrText) }
    var aiSummary by remember(initialNote.id) { mutableStateOf(initialNote.aiSummary) }
    var imageUri by remember(initialNote.id) { mutableStateOf(initialNote.imageUri) }
    var pdfUri by remember(initialNote.id) { mutableStateOf(initialNote.pdfUri) }
    var videoUri by remember(initialNote.id) { mutableStateOf(initialNote.videoUri) }
    var showVideoPlayer by remember(initialNote.id) { mutableStateOf(initialNote.videoUri.isNotBlank()) }

    var newTagInput by remember { mutableStateOf("") }
    var showTagDialog by remember { mutableStateOf(false) }
    var showFolderDialog by remember { mutableStateOf(false) }
    var showPlannerDateDialog by remember { mutableStateOf(false) }
    var showExportMenu by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var newChecklistInput by remember { mutableStateOf("") }
    var chatInput by remember { mutableStateOf("") }
    var pendingAiBitmap by remember { mutableStateOf<Bitmap?>(null) }

    fun buildCurrentNote(): NoteEntity = initialNote.copy(
        title = title.trim(),
        body = bodyFieldValue.text,
        folder = folder.ifBlank { "Personal" },
        tagsCsv = NotePayloadCodec.joinTags(tags),
        paperTemplate = paperTemplate.name,
        cardTint = cardTint.name,
        pinned = pinned,
        locked = locked,
        checklistJson = NotePayloadCodec.encodeChecklist(checklist),
        strokesJson = NotePayloadCodec.encodeStrokes(strokes),
        studyTapesJson = NotePayloadCodec.encodeStudyTapes(studyTapes),
        stickersJson = NotePayloadCodec.encodeStickers(stickers),
        sketchPageCount = sketchPageCount.coerceAtLeast(1),
        plannerDate = plannerDate.trim(),
        ocrText = ocrText,
        aiSummary = aiSummary,
        imageUri = imageUri,
        pdfUri = pdfUri,
        videoUri = videoUri
    )

    fun saveAndExit() {
        onSaveNote(buildCurrentNote())
        onBack()
    }

    BackHandler { saveAndExit() }

    // Zero-permission Photo Picker (Google Play compliant)
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: SecurityException) {
            }
            imageUri = uri.toString()
            onSaveNote(buildCurrentNote().copy(imageUri = uri.toString()))
        }
    }

    // Zero-permission Video Picker for Video Study & PiP Mode
    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: SecurityException) {
            }
            videoUri = uri.toString()
            showVideoPlayer = true
            onSaveNote(buildCurrentNote().copy(videoUri = uri.toString()))
        }
    }

    // Zero-permission SAF PDF Picker (Google Play compliant)
    val pdfPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: SecurityException) {
            }
            pdfUri = uri.toString()
            selectedTab = 2
            onSaveNote(buildCurrentNote().copy(pdfUri = uri.toString()))
        }
    }

    val paperBg = noteCardBackgroundColor(cardTint, isDark)

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = title.ifBlank { "New Note" },
                        maxLines = 1,
                        style = MaterialTheme.typography.titleMedium
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = { saveAndExit() },
                        modifier = Modifier.testTag("editor_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Save and go back")
                    }
                },
                actions = {
                    IconButton(
                        onClick = { showVideoPlayer = !showVideoPlayer },
                        modifier = Modifier.testTag("editor_video_study_button")
                    ) {
                        Icon(
                            Icons.Default.VideoLibrary,
                            contentDescription = "Toggle Video Study Mode",
                            tint = if (showVideoPlayer) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Box {
                        IconButton(
                            onClick = { showExportMenu = true },
                            modifier = Modifier.testTag("editor_export_button")
                        ) {
                            Icon(Icons.Default.Share, contentDescription = "Export or share note")
                        }
                        DropdownMenu(
                            expanded = showExportMenu,
                            onDismissRequest = { showExportMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Export & Share PDF") },
                                leadingIcon = { Icon(Icons.Default.PictureAsPdf, contentDescription = null) },
                                onClick = {
                                    showExportMenu = false
                                    val snapshot = buildCurrentNote()
                                    onSaveNote(snapshot)
                                    scope.launch {
                                        ExportShareHelper.exportNoteAsPdfAndShare(context, snapshot)
                                            .onFailure { onShowMessage("PDF export failed: ${it.localizedMessage}") }
                                    }
                                },
                                modifier = Modifier.testTag("export_pdf_item")
                            )
                            DropdownMenuItem(
                                text = { Text("Export & Share PNG Image") },
                                leadingIcon = { Icon(Icons.Default.Image, contentDescription = null) },
                                onClick = {
                                    showExportMenu = false
                                    val snapshot = buildCurrentNote()
                                    onSaveNote(snapshot)
                                    val sketchIdx = if (selectedTab == 1) currentSketchPage else null
                                    scope.launch {
                                        ExportShareHelper.exportNoteAsPngAndShare(context, snapshot, sketchIdx)
                                            .onFailure { onShowMessage("PNG export failed: ${it.localizedMessage}") }
                                    }
                                },
                                modifier = Modifier.testTag("export_png_item")
                            )
                            DropdownMenuItem(
                                text = { Text(if (pinned) "Unpin Note" else "Pin Note") },
                                leadingIcon = { Icon(Icons.Default.PushPin, contentDescription = null) },
                                onClick = {
                                    showExportMenu = false
                                    pinned = !pinned
                                    onSaveNote(buildCurrentNote())
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(if (locked) "Unlock Private Note" else "Lock Private Note") },
                                leadingIcon = { Icon(if (locked) Icons.Default.LockOpen else Icons.Default.Lock, contentDescription = null) },
                                onClick = {
                                    showExportMenu = false
                                    val current = buildCurrentNote()
                                    locked = !locked
                                    onToggleLockNote(current)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Move to Trash", color = MaterialTheme.colorScheme.error) },
                                leadingIcon = {
                                    Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                                },
                                onClick = {
                                    showExportMenu = false
                                    showDeleteConfirm = true
                                }
                            )
                        }
                    }
                    IconButton(
                        onClick = {
                            onSaveNote(buildCurrentNote())
                            onShowMessage("Note saved")
                        },
                        modifier = Modifier.testTag("editor_save_button")
                    ) {
                        Icon(Icons.Default.Check, contentDescription = "Save note")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
        ) {
            // Collapsible Floating Video Study Player (with PiP + Timestamp Stamping)
            AnimatedVisibility(visible = showVideoPlayer) {
                VideoStudyBar(
                    videoUri = videoUri,
                    onPickVideo = {
                        videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                    },
                    onInsertTimestamp = { stamp ->
                        bodyFieldValue = RichTextHelper.insertAtCursor(bodyFieldValue, stamp)
                        selectedTab = 0
                        isPreviewMode = false
                    },
                    onCloseVideo = { showVideoPlayer = false }
                )
            }

            // Studio Mode Tabs (Write / Sketch / PDF / AI Study)
            SecondaryTabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Write") },
                    icon = { Icon(Icons.Default.EditNote, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier.testTag("editor_tab_write")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Sketch") },
                    icon = { Icon(Icons.Default.Brush, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier.testTag("editor_tab_sketch")
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    text = { Text("PDF") },
                    icon = { Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier.testTag("editor_tab_pdf")
                )
                Tab(
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3 },
                    text = { Text("AI Study") },
                    icon = { Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier.testTag("editor_tab_ai")
                )
            }

            when (selectedTab) {
                // TAB 0: WRITE, CHECKLIST, TAGS, PHOTO, OCR & SUMMARY
                0 -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Title Input
                        OutlinedTextField(
                            value = title,
                            onValueChange = { title = it },
                            placeholder = { Text("Note title…", style = MaterialTheme.typography.headlineSmall) },
                            textStyle = MaterialTheme.typography.headlineSmall,
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("editor_title_input")
                        )

                        // Folder + Tags + Attachments Row
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AssistChip(
                                onClick = { showFolderDialog = true },
                                label = { Text(folder) },
                                leadingIcon = { Icon(Icons.Default.Folder, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                modifier = Modifier.testTag("editor_folder_chip")
                            )
                            tags.forEach { tag ->
                                InputChip(
                                    selected = true,
                                    onClick = { tags = tags.filterNot { it == tag } },
                                    label = { Text("#$tag") },
                                    trailingIcon = { Icon(Icons.Default.Close, contentDescription = "Remove tag", modifier = Modifier.size(14.dp)) }
                                )
                            }
                            AssistChip(
                                onClick = { showTagDialog = true },
                                label = { Text("+ Tag") },
                                modifier = Modifier.testTag("editor_add_tag_chip")
                            )
                            AssistChip(
                                onClick = { showPlannerDateDialog = true },
                                label = { Text(plannerDate.ifBlank { "Date" }) },
                                leadingIcon = { Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                modifier = Modifier.testTag("editor_planner_date_chip")
                            )
                            AssistChip(
                                onClick = {
                                    photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                },
                                label = { Text("Photo") },
                                leadingIcon = { Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                modifier = Modifier.testTag("editor_add_photo_chip")
                            )
                            AssistChip(
                                onClick = { pdfPicker.launch(arrayOf("application/pdf")) },
                                label = { Text("PDF") },
                                leadingIcon = { Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp)) }
                            )
                            AssistChip(
                                onClick = {
                                    showVideoPlayer = true
                                    if (videoUri.isBlank()) {
                                        videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                                    }
                                },
                                label = { Text("Video") },
                                leadingIcon = { Icon(Icons.Default.VideoLibrary, contentDescription = null, modifier = Modifier.size(16.dp)) }
                            )
                        }

                        // Paper Card Tint Picker
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Paper Tint", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            NoteCardTint.entries.forEach { tint ->
                                val swatch = noteCardBackgroundColor(tint, isDark)
                                val selected = tint == cardTint
                                Box(
                                    modifier = Modifier
                                        .size(if (selected) 28.dp else 22.dp)
                                        .clip(CircleShape)
                                        .background(swatch)
                                        .border(
                                            width = if (selected) 2.5.dp else 1.dp,
                                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                            shape = CircleShape
                                        )
                                        .clickable { cardTint = tint }
                                )
                            }
                        }

                        // Rich Text Formatting Toolbar + Preview Toggle
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                FilterChip(
                                    selected = isPreviewMode,
                                    onClick = { isPreviewMode = !isPreviewMode },
                                    label = { Text(if (isPreviewMode) "Edit" else "Preview") },
                                    leadingIcon = {
                                        Icon(
                                            if (isPreviewMode) Icons.Default.Edit else Icons.Default.Visibility,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    modifier = Modifier.testTag("richtext_preview_toggle")
                                )
                                if (!isPreviewMode) {
                                    TextButton(
                                        onClick = { bodyFieldValue = RichTextHelper.prefixCurrentLine(bodyFieldValue, "# ") },
                                        modifier = Modifier.testTag("richtext_h1_button")
                                    ) { Text("H1", fontWeight = FontWeight.Bold) }
                                    TextButton(
                                        onClick = { bodyFieldValue = RichTextHelper.prefixCurrentLine(bodyFieldValue, "## ") }
                                    ) { Text("H2", fontWeight = FontWeight.SemiBold) }
                                    IconButton(
                                        onClick = { bodyFieldValue = RichTextHelper.wrapSelection(bodyFieldValue, "**") },
                                        modifier = Modifier.testTag("richtext_bold_button")
                                    ) { Icon(Icons.Default.FormatBold, contentDescription = "Bold") }
                                    IconButton(
                                        onClick = { bodyFieldValue = RichTextHelper.wrapSelection(bodyFieldValue, "*") },
                                        modifier = Modifier.testTag("richtext_italic_button")
                                    ) { Icon(Icons.Default.FormatItalic, contentDescription = "Italic") }
                                    IconButton(
                                        onClick = { bodyFieldValue = RichTextHelper.wrapSelection(bodyFieldValue, "==") },
                                        modifier = Modifier.testTag("richtext_highlight_button")
                                    ) { Icon(Icons.Default.Highlight, contentDescription = "Highlight") }
                                    IconButton(
                                        onClick = { bodyFieldValue = RichTextHelper.prefixCurrentLine(bodyFieldValue, "- ") }
                                    ) { Icon(Icons.AutoMirrored.Filled.FormatListBulleted, contentDescription = "Bullet list") }
                                    IconButton(
                                        onClick = { bodyFieldValue = RichTextHelper.prefixCurrentLine(bodyFieldValue, "1. ") }
                                    ) { Icon(Icons.Default.FormatListNumbered, contentDescription = "Numbered list") }
                                    IconButton(
                                        onClick = { bodyFieldValue = RichTextHelper.prefixCurrentLine(bodyFieldValue, "> ") }
                                    ) { Icon(Icons.Default.FormatQuote, contentDescription = "Quote") }
                                    IconButton(
                                        onClick = { bodyFieldValue = RichTextHelper.wrapSelection(bodyFieldValue, "`") }
                                    ) { Icon(Icons.Default.Code, contentDescription = "Inline code") }
                                }
                            }
                        }

                        // Rich Note Body Surface (Edit or Formatted Reading Preview)
                        Surface(
                            color = paperBg,
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (isPreviewMode) {
                                val rendered = RichTextHelper.renderRichText(
                                    raw = bodyFieldValue.text,
                                    headingColor = MaterialTheme.colorScheme.primary,
                                    highlightBg = MaterialTheme.colorScheme.tertiaryContainer,
                                    codeBg = MaterialTheme.colorScheme.surfaceVariant,
                                    quoteColor = MaterialTheme.colorScheme.secondary
                                )
                                Text(
                                    text = if (rendered.text.isBlank()) {
                                        androidx.compose.ui.text.AnnotatedString("Nothing to preview yet. Switch to Edit to start writing.")
                                    } else rendered,
                                    style = MaterialTheme.typography.bodyLarge,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp)
                                        .testTag("editor_body_preview")
                                )
                            } else {
                                OutlinedTextField(
                                    value = bodyFieldValue,
                                    onValueChange = { bodyFieldValue = it },
                                    placeholder = { Text("Write notes with **bold**, *italic*, ==highlight==, # headings, or checklists…") },
                                    minLines = 7,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("editor_body_input")
                                )
                            }
                        }

                        // Checklist Section
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(Icons.Default.Checklist, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Text("Action Checklist", style = MaterialTheme.typography.titleSmall)
                                }
                                Spacer(Modifier.height(8.dp))
                                checklist.forEach { item ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Checkbox(
                                            checked = item.checked,
                                            onCheckedChange = { checked ->
                                                checklist = checklist.map {
                                                    if (it.id == item.id) it.copy(checked = checked) else it
                                                }
                                            }
                                        )
                                        Text(
                                            text = item.text,
                                            style = MaterialTheme.typography.bodyMedium,
                                            modifier = Modifier.weight(1f)
                                        )
                                        IconButton(onClick = { checklist = checklist.filterNot { it.id == item.id } }) {
                                            Icon(Icons.Default.Close, contentDescription = "Remove checklist item", modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedTextField(
                                        value = newChecklistInput,
                                        onValueChange = { newChecklistInput = it },
                                        placeholder = { Text("Add task item…") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("editor_checklist_input")
                                    )
                                    IconButton(
                                        onClick = {
                                            if (newChecklistInput.isNotBlank()) {
                                                checklist = checklist + ChecklistItem(text = newChecklistInput.trim())
                                                newChecklistInput = ""
                                            }
                                        },
                                        modifier = Modifier.testTag("editor_add_checklist_button")
                                    ) {
                                        Icon(Icons.Default.Add, contentDescription = "Add checklist item")
                                    }
                                }
                            }
                        }

                        // Attached Photo + Vision OCR Button
                        if (imageUri.isNotBlank()) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                shape = RoundedCornerShape(18.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("Attached Photo / Whiteboard", style = MaterialTheme.typography.titleSmall)
                                        Row {
                                            TextButton(
                                                onClick = {
                                                    val bmp = decodeBitmapSafely(context, imageUri)
                                                    if (bmp != null) {
                                                        selectedTab = 3
                                                        onOcrBitmapAi(bmp, "attached photo") { extracted ->
                                                            ocrText = extracted
                                                            onSaveNote(buildCurrentNote().copy(ocrText = extracted))
                                                        }
                                                    }
                                                }
                                            ) {
                                                Icon(Icons.Default.DocumentScanner, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("AI OCR")
                                            }
                                            IconButton(onClick = { imageUri = "" }) {
                                                Icon(Icons.Default.Close, contentDescription = "Remove photo")
                                            }
                                        }
                                    }
                                    AsyncImage(
                                        model = Uri.parse(imageUri),
                                        contentDescription = "Note attachment",
                                        contentScale = ContentScale.FillWidth,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(14.dp))
                                    )
                                }
                            }
                        }

                        // Saved OCR Text Card (Indexed for Search!)
                        if (ocrText.isNotBlank()) {
                            Surface(
                                color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(Icons.Default.DocumentScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Text("Searchable OCR Transcription", style = MaterialTheme.typography.titleSmall)
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Text(ocrText, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }

                        // Saved AI Summary Card
                        if (aiSummary.isNotBlank()) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Text("AI Study Summary", style = MaterialTheme.typography.titleSmall)
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Text(aiSummary, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }

                // TAB 1: MULTI-PAGE HANDWRITING CANVAS, LASSO, ZOOM, STICKERS & STUDY TAPE
                1 -> {
                    Column(modifier = Modifier.fillMaxSize()) {
                        // Paper Template + OCR Row
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 12.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            PaperTemplate.entries.forEach { tmpl ->
                                FilterChip(
                                    selected = paperTemplate == tmpl,
                                    onClick = { paperTemplate = tmpl },
                                    label = { Text(tmpl.label) }
                                )
                            }
                            Spacer(Modifier.width(4.dp))
                            FilledTonalButton(
                                onClick = {
                                    val pageStrokes = strokes.filter { it.pageIndex == currentSketchPage }
                                    val bmp = renderStrokesToBitmap(pageStrokes)
                                    selectedTab = 3
                                    onOcrBitmapAi(bmp, "handwritten note sketch (page ${currentSketchPage + 1})") { extracted ->
                                        ocrText = extracted
                                        onSaveNote(buildCurrentNote().copy(ocrText = extracted))
                                    }
                                },
                                enabled = strokes.any { it.pageIndex == currentSketchPage },
                                modifier = Modifier.testTag("sketch_ocr_button")
                            ) {
                                Icon(Icons.Default.DocumentScanner, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("OCR Ink")
                            }
                        }

                        // Multi-Page Sketch Notebook Controls
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { if (currentSketchPage > 0) currentSketchPage-- },
                                    enabled = currentSketchPage > 0,
                                    modifier = Modifier.testTag("sketch_prev_page")
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.NavigateBefore, contentDescription = "Previous sketch page")
                                }
                                Text(
                                    text = "Page ${currentSketchPage + 1} / $sketchPageCount",
                                    style = MaterialTheme.typography.labelLarge
                                )
                                IconButton(
                                    onClick = { if (currentSketchPage < sketchPageCount - 1) currentSketchPage++ },
                                    enabled = currentSketchPage < sketchPageCount - 1,
                                    modifier = Modifier.testTag("sketch_next_page")
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.NavigateNext, contentDescription = "Next sketch page")
                                }
                            }
                            TextButton(
                                onClick = {
                                    sketchPageCount += 1
                                    currentSketchPage = sketchPageCount - 1
                                    onSaveNote(buildCurrentNote())
                                },
                                modifier = Modifier.testTag("sketch_add_page")
                            ) {
                                Icon(Icons.Default.NoteAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Add Page")
                            }
                        }

                        HandwritingCanvasStudio(
                            strokes = strokes,
                            studyTapes = studyTapes,
                            stickers = stickers,
                            paperTemplate = paperTemplate,
                            pageIndex = currentSketchPage,
                            paperBackgroundColor = paperBg,
                            onStrokesChanged = { updated ->
                                strokes = updated
                                onSaveNote(buildCurrentNote().copy(strokesJson = NotePayloadCodec.encodeStrokes(updated)))
                            },
                            onStudyTapesChanged = { updated ->
                                studyTapes = updated
                                onSaveNote(buildCurrentNote().copy(studyTapesJson = NotePayloadCodec.encodeStudyTapes(updated)))
                            },
                            onStickersChanged = { updated ->
                                stickers = updated
                                onSaveNote(buildCurrentNote().copy(stickersJson = NotePayloadCodec.encodeStickers(updated)))
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                        )
                    }
                }

                // TAB 2: PDF VIEWER & LIVE ANNOTATION STUDIO
                2 -> {
                    PdfAnnotationStudio(
                        pdfUri = pdfUri,
                        strokes = strokes,
                        studyTapes = studyTapes,
                        stickers = stickers,
                        onPickPdf = { pdfPicker.launch(arrayOf("application/pdf")) },
                        onStrokesChanged = { updated ->
                            strokes = updated
                            onSaveNote(buildCurrentNote().copy(strokesJson = NotePayloadCodec.encodeStrokes(updated)))
                        },
                        onStudyTapesChanged = { updated ->
                            studyTapes = updated
                            onSaveNote(buildCurrentNote().copy(studyTapesJson = NotePayloadCodec.encodeStudyTapes(updated)))
                        },
                        onStickersChanged = { updated ->
                            stickers = updated
                            onSaveNote(buildCurrentNote().copy(stickersJson = NotePayloadCodec.encodeStickers(updated)))
                        },
                        onAskAiAboutPage = { pageBmp, pageNumber ->
                            pendingAiBitmap = pageBmp
                            selectedTab = 3
                            onOcrBitmapAi(pageBmp, "PDF page $pageNumber") { extracted ->
                                ocrText = if (ocrText.isBlank()) extracted else "$ocrText\n\n[PDF p.$pageNumber]\n$extracted"
                                onSaveNote(buildCurrentNote().copy(ocrText = ocrText))
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }

                // TAB 3: AI STUDY COMPANION & DOCUMENT CHAT (Firebase AI Logic)
                3 -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // One-Tap AI Actions
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilledTonalButton(
                                onClick = {
                                    onSummarizeAi(buildCurrentNote()) { summary ->
                                        aiSummary = summary
                                        onSaveNote(buildCurrentNote().copy(aiSummary = summary))
                                    }
                                },
                                modifier = Modifier.testTag("ai_summarize_button")
                            ) {
                                Icon(Icons.Default.Summarize, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Summarize")
                            }
                            FilledTonalButton(
                                onClick = {
                                    onPolishGrammarAi(bodyFieldValue.text) { polished ->
                                        bodyFieldValue = TextFieldValue(polished)
                                        onSaveNote(buildCurrentNote().copy(body = polished))
                                    }
                                },
                                modifier = Modifier.testTag("ai_grammar_button")
                            ) {
                                Icon(Icons.Default.Spellcheck, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Fix Grammar")
                            }
                            FilledTonalButton(
                                onClick = { onGenerateFlashcardsAi(buildCurrentNote()) },
                                modifier = Modifier.testTag("ai_flashcards_button")
                            ) {
                                Icon(Icons.Default.School, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Make Flashcards")
                            }
                        }

                        // Active AI Task Output / Streaming / Error Banner
                        when (aiState) {
                            is AiTaskState.Idle -> Unit
                            is AiTaskState.Loading -> {
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                        Text(aiState.label, style = MaterialTheme.typography.bodyMedium)
                                    }
                                }
                            }
                            is AiTaskState.Streaming -> {
                                Surface(
                                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = aiState.text,
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }
                            }
                            is AiTaskState.Success -> {
                                Surface(
                                    color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Text(aiState.label, style = MaterialTheme.typography.titleSmall)
                                        Spacer(Modifier.height(4.dp))
                                        Text(aiState.text, style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                            is AiTaskState.Error -> {
                                Surface(
                                    color = MaterialTheme.colorScheme.errorContainer,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = aiState.message,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }
                            }
                        }

                        // Chat History
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (chatMessages.isEmpty()) {
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    shape = RoundedCornerShape(18.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(16.dp)) {
                                        Text("Ask Noteberry AI anything about this note", style = MaterialTheme.typography.titleSmall)
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            "Explain complex concepts, quiz yourself, outline homework solutions, or analyze your imported PDF page and sketches.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            } else {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    TextButton(onClick = onClearAiChat) { Text("Clear chat") }
                                }
                                chatMessages.forEach { msg ->
                                    val isUser = msg.role == "user"
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
                                    ) {
                                        Surface(
                                            color = if (isUser) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                                            shape = RoundedCornerShape(16.dp),
                                            modifier = Modifier.fillMaxWidth(0.88f)
                                        ) {
                                            Text(
                                                text = msg.text,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = if (isUser) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.padding(12.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Chat Prompt Input
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedTextField(
                                value = chatInput,
                                onValueChange = { chatInput = it },
                                placeholder = { Text("Ask a study question about this note…") },
                                singleLine = true,
                                shape = RoundedCornerShape(18.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("ai_chat_input")
                            )
                            IconButton(
                                onClick = {
                                    val prompt = chatInput.trim()
                                    if (prompt.isNotBlank()) {
                                        val ctx = buildString {
                                            appendLine("Title: $title")
                                            if (bodyFieldValue.text.isNotBlank()) appendLine(bodyFieldValue.text)
                                            if (ocrText.isNotBlank()) appendLine("OCR: $ocrText")
                                        }
                                        chatInput = ""
                                        onSendChatAi(ctx, prompt, pendingAiBitmap)
                                    }
                                },
                                modifier = Modifier.testTag("ai_chat_send_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send AI prompt")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showTagDialog) {
        AlertDialog(
            onDismissRequest = { showTagDialog = false },
            title = { Text("Add Tag") },
            text = {
                OutlinedTextField(
                    value = newTagInput,
                    onValueChange = { newTagInput = it },
                    placeholder = { Text("e.g. biology, exam, recipes") },
                    singleLine = true,
                    modifier = Modifier.testTag("tag_dialog_input")
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val cleaned = newTagInput.trim().removePrefix("#")
                        if (cleaned.isNotBlank() && cleaned !in tags) {
                            tags = tags + cleaned
                        }
                        newTagInput = ""
                        showTagDialog = false
                    },
                    modifier = Modifier.testTag("tag_dialog_confirm")
                ) { Text("Add") }
            },
            dismissButton = {
                TextButton(onClick = { showTagDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showFolderDialog) {
        val presetFolders = listOf("Personal", "Study", "Work", "Journal", "Ideas")
        var customFolder by remember { mutableStateOf(folder) }
        AlertDialog(
            onDismissRequest = { showFolderDialog = false },
            title = { Text("Move to Folder") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        presetFolders.forEach { preset ->
                            FilterChip(
                                selected = customFolder == preset,
                                onClick = { customFolder = preset },
                                label = { Text(preset) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = customFolder,
                        onValueChange = { customFolder = it },
                        label = { Text("Folder name") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        folder = customFolder.trim().ifBlank { "Personal" }
                        showFolderDialog = false
                    }
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showFolderDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showPlannerDateDialog) {
        val todayStr = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }
        var dateInput by remember(plannerDate) { mutableStateOf(plannerDate.ifBlank { todayStr }) }
        AlertDialog(
            onDismissRequest = { showPlannerDateDialog = false },
            title = { Text("Schedule on Digital Planner") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = dateInput,
                        onValueChange = { dateInput = it },
                        label = { Text("Date (YYYY-MM-DD)") },
                        singleLine = true
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { dateInput = todayStr }) { Text("Today") }
                        if (plannerDate.isNotBlank()) {
                            TextButton(
                                onClick = {
                                    plannerDate = ""
                                    showPlannerDateDialog = false
                                }
                            ) { Text("Remove Date") }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        plannerDate = dateInput.trim()
                        showPlannerDateDialog = false
                    }
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showPlannerDateDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Move note to Trash?") },
            text = { Text("You can restore this note anytime from the Trash folder or permanently erase it there.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteNote(initialNote.id)
                        onBack()
                    }
                ) { Text("Move to Trash", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") }
            }
        )
    }
}

private fun decodeBitmapSafely(context: android.content.Context, uriString: String): Bitmap? {
    return try {
        context.contentResolver.openInputStream(Uri.parse(uriString))?.use { stream ->
            val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
            BitmapFactory.decodeStream(stream, null, opts)
        }
    } catch (_: Exception) {
        null
    }
}
