package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DashboardCustomize
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.RestoreFromTrash
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.NoteCardTint
import com.example.data.local.NoteEntity
import com.example.data.local.NotePayloadCodec
import com.example.data.local.SyncStatus
import com.example.ui.theme.NoteTintBerryDark
import com.example.ui.theme.NoteTintBerryLight
import com.example.ui.theme.NoteTintCreamDark
import com.example.ui.theme.NoteTintCreamLight
import com.example.ui.theme.NoteTintLavenderDark
import com.example.ui.theme.NoteTintLavenderLight
import com.example.ui.theme.NoteTintMintDark
import com.example.ui.theme.NoteTintMintLight
import com.example.ui.theme.NoteTintSkyDark
import com.example.ui.theme.NoteTintSkyLight
import com.example.ui.theme.NoteTintSunDark
import com.example.ui.theme.NoteTintSunLight
import com.example.ui.theme.ThemeMode
import com.example.ui.viewmodel.LibraryFilterState
import com.example.ui.viewmodel.SyncUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun noteCardBackgroundColor(tint: NoteCardTint, isDark: Boolean): Color {
    return when (tint) {
        NoteCardTint.CREAM -> if (isDark) NoteTintCreamDark else NoteTintCreamLight
        NoteCardTint.LAVENDER -> if (isDark) NoteTintLavenderDark else NoteTintLavenderLight
        NoteCardTint.BERRY -> if (isDark) NoteTintBerryDark else NoteTintBerryLight
        NoteCardTint.MINT -> if (isDark) NoteTintMintDark else NoteTintMintLight
        NoteCardTint.SKY -> if (isDark) NoteTintSkyDark else NoteTintSkyLight
        NoteCardTint.SUN -> if (isDark) NoteTintSunDark else NoteTintSunLight
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    notes: List<NoteEntity>,
    deletedNotes: List<NoteEntity>,
    filter: LibraryFilterState,
    folders: List<String>,
    tags: List<String>,
    syncState: SyncUiState,
    themeMode: ThemeMode,
    onSearchChange: (String) -> Unit,
    onSelectFolder: (String) -> Unit,
    onToggleTag: (String) -> Unit,
    onRenameTag: (String, String) -> Unit,
    onToggleGrid: () -> Unit,
    onToggleThemeQuick: () -> Unit,
    onSyncQuickTap: () -> Unit,
    onOpenNote: (NoteEntity) -> Unit,
    onRestoreNote: (String) -> Unit,
    onPermanentDeleteNote: (String) -> Unit,
    onEmptyTrash: () -> Unit,
    onOpenTemplates: () -> Unit,
    onCreateTextNote: () -> Unit,
    onCreateSketchNote: () -> Unit,
    onCreatePdfNote: () -> Unit,
    onCreatePhotoNote: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    var fabExpanded by remember { mutableStateOf(false) }
    var tagToRename by remember { mutableStateOf<String?>(null) }
    var renameInput by remember { mutableStateOf("") }
    var showEmptyTrashDialog by remember { mutableStateOf(false) }
    val isTrashSelected = filter.selectedFolder == "Trash"

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Brand Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 12.dp, top = 10.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Image(
                        painter = painterResource(R.drawable.noteberry_icon_art),
                        contentDescription = "Noteberry icon",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                    Column {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = if (syncState.isVaultUnlocked) "E2EE Vault Active" else "Offline Storage Active",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (syncState.isVaultUnlocked) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onOpenTemplates,
                        modifier = Modifier.testTag("home_templates_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.DashboardCustomize,
                            contentDescription = "Note Templates Gallery",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(
                        onClick = onSyncQuickTap,
                        modifier = Modifier.testTag("home_sync_button")
                    ) {
                        Icon(
                            imageVector = when {
                                syncState.isSyncing -> Icons.Default.CloudSync
                                syncState.isVaultUnlocked -> Icons.Default.CloudDone
                                else -> Icons.Default.CloudOff
                            },
                            contentDescription = "Encrypted sync status",
                            tint = if (syncState.isVaultUnlocked) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = onToggleThemeQuick,
                        modifier = Modifier.testTag("home_theme_toggle")
                    ) {
                        Icon(
                            imageVector = if (isDark) Icons.Default.LightMode else Icons.Default.DarkMode,
                            contentDescription = "Toggle light or dark mode"
                        )
                    }
                    IconButton(
                        onClick = onToggleGrid,
                        modifier = Modifier.testTag("home_grid_toggle")
                    ) {
                        Icon(
                            imageVector = if (filter.gridView) Icons.Default.ViewAgenda else Icons.Default.GridView,
                            contentDescription = "Switch grid or list view"
                        )
                    }
                }
            }

            // Search Bar (searches title, body, tags, AND handwriting OCR!)
            OutlinedTextField(
                value = filter.searchQuery,
                onValueChange = onSearchChange,
                placeholder = {
                    Text(
                        stringResource(R.string.search_notes_hint),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (filter.searchQuery.isNotBlank()) {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(Icons.Default.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(20.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .testTag("home_search_input")
            )

            // Folder Pills
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                folders.forEach { folder ->
                    FilterChip(
                        selected = filter.selectedFolder == folder,
                        onClick = { onSelectFolder(folder) },
                        label = { Text(folder) },
                        leadingIcon = if (folder == "Locked") {
                            { Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        } else if (folder == "PDFs") {
                            { Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        } else null,
                        modifier = Modifier.testTag("folder_chip_${folder.lowercase()}")
                    )
                }
                FilterChip(
                    selected = isTrashSelected,
                    onClick = { onSelectFolder("Trash") },
                    label = {
                        Text(if (deletedNotes.isNotEmpty()) "Trash (${deletedNotes.size})" else "Trash")
                    },
                    leadingIcon = {
                        Icon(Icons.Default.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                    },
                    modifier = Modifier.testTag("folder_chip_trash")
                )
            }

            // Tag Filter Chips
            if (tags.isNotEmpty() && !isTrashSelected) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Tag,
                        contentDescription = "Tags",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    tags.forEach { tag ->
                        val selected = filter.selectedTag == tag
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onToggleTag(tag) }
                                .testTag("tag_filter_$tag")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "#$tag",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                if (selected) {
                                    Text(
                                        text = "Edit",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f),
                                        modifier = Modifier
                                            .clickable {
                                                tagToRename = tag
                                                renameInput = tag
                                            }
                                            .padding(start = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(4.dp))

            // Trash Recovery Bin OR Notes Grid / List
            if (isTrashSelected) {
                TrashBinSection(
                    deletedNotes = deletedNotes,
                    onRestoreNote = onRestoreNote,
                    onPermanentDeleteNote = onPermanentDeleteNote,
                    onRequestEmptyTrash = { showEmptyTrashDialog = true }
                )
            } else if (notes.isEmpty()) {
                EmptyNotebookState(
                    hasActiveFilter = filter.searchQuery.isNotBlank() || filter.selectedTag != null || filter.selectedFolder != "All",
                    onOpenTemplates = onOpenTemplates,
                    onCreateTextNote = onCreateTextNote,
                    onCreateSketchNote = onCreateSketchNote,
                    onCreatePdfNote = onCreatePdfNote
                )
            } else if (filter.gridView) {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 168.dp),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 100.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(notes, key = { it.id }) { note ->
                        NoteLibraryCard(
                            note = note,
                            isDark = isDark,
                            onClick = { onOpenNote(note) }
                        )
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 100.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(notes, key = { it.id }) { note ->
                        NoteLibraryCard(
                            note = note,
                            isDark = isDark,
                            onClick = { onOpenNote(note) }
                        )
                    }
                }
            }
        }

        // Speed-Dial Quick Creation FAB
        Column(
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 18.dp, bottom = 18.dp)
        ) {
            AnimatedVisibility(visible = fabExpanded) {
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SpeedDialOption(
                        label = "Templates Gallery",
                        icon = Icons.Default.DashboardCustomize,
                        tag = "fab_templates_gallery",
                        onClick = {
                            fabExpanded = false
                            onOpenTemplates()
                        }
                    )
                    SpeedDialOption(
                        label = "Scan Photo / OCR",
                        icon = Icons.Default.Image,
                        tag = "fab_photo_note",
                        onClick = {
                            fabExpanded = false
                            onCreatePhotoNote()
                        }
                    )
                    SpeedDialOption(
                        label = "Import PDF",
                        icon = Icons.Default.PictureAsPdf,
                        tag = "fab_pdf_note",
                        onClick = {
                            fabExpanded = false
                            onCreatePdfNote()
                        }
                    )
                    SpeedDialOption(
                        label = "Handwriting Sketch",
                        icon = Icons.Default.Brush,
                        tag = "fab_sketch_note",
                        onClick = {
                            fabExpanded = false
                            onCreateSketchNote()
                        }
                    )
                    SpeedDialOption(
                        label = "Rich Note",
                        icon = Icons.Default.EditNote,
                        tag = "fab_text_note",
                        onClick = {
                            fabExpanded = false
                            onCreateTextNote()
                        }
                    )
                }
            }

            ExtendedFloatingActionButton(
                onClick = { fabExpanded = !fabExpanded },
                icon = {
                    Icon(
                        imageVector = if (fabExpanded) Icons.Default.Close else Icons.Default.Add,
                        contentDescription = "New note menu"
                    )
                },
                text = { Text(if (fabExpanded) "Close" else "New Note") },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("home_create_fab")
            )
        }
    }

    // Tag Rename Dialog
    tagToRename?.let { oldTag ->
        AlertDialog(
            onDismissRequest = { tagToRename = null },
            title = { Text("Rename Tag #$oldTag") },
            text = {
                OutlinedTextField(
                    value = renameInput,
                    onValueChange = { renameInput = it },
                    label = { Text("New tag name") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onRenameTag(oldTag, renameInput)
                        tagToRename = null
                    }
                ) { Text("Rename") }
            },
            dismissButton = {
                TextButton(onClick = { tagToRename = null }) { Text("Cancel") }
            }
        )
    }

    if (showEmptyTrashDialog) {
        AlertDialog(
            onDismissRequest = { showEmptyTrashDialog = false },
            title = { Text("Empty Trash?") },
            text = { Text("All ${deletedNotes.size} deleted notes will be permanently erased from this device.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showEmptyTrashDialog = false
                        onEmptyTrash()
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) { Text("Empty Trash") }
            },
            dismissButton = {
                TextButton(onClick = { showEmptyTrashDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun TrashBinSection(
    deletedNotes: List<NoteEntity>,
    onRestoreNote: (String) -> Unit,
    onPermanentDeleteNote: (String) -> Unit,
    onRequestEmptyTrash: () -> Unit
) {
    if (deletedNotes.isEmpty()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Default.DeleteOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(56.dp)
            )
            Spacer(Modifier.height(12.dp))
            Text("Trash is empty", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(6.dp))
            Text(
                "Deleted notes stay here so you can restore them anytime or erase them permanently.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    } else {
        Column(modifier = Modifier.fillMaxSize()) {
            Surface(
                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "${deletedNotes.size} recently deleted",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                    TextButton(
                        onClick = onRequestEmptyTrash,
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.testTag("trash_empty_button")
                    ) {
                        Text("Empty Trash")
                    }
                }
            }

            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 100.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(deletedNotes, key = { it.id }) { note ->
                    val deletedLabel = remember(note.deletedAt, note.updatedAt) {
                        val ts = if (note.deletedAt > 0L) note.deletedAt else note.updatedAt
                        SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date(ts))
                    }
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("trash_card_${note.id}")
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = note.title.ifBlank { "Untitled Note" },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Deleted $deletedLabel • ${note.folder}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (note.body.isNotBlank() && !note.locked) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = note.body,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TextButton(
                                    onClick = { onRestoreNote(note.id) },
                                    modifier = Modifier.testTag("trash_restore_${note.id}")
                                ) {
                                    Icon(Icons.Default.RestoreFromTrash, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Restore")
                                }
                                Spacer(Modifier.width(6.dp))
                                TextButton(
                                    onClick = { onPermanentDeleteNote(note.id) },
                                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                    modifier = Modifier.testTag("trash_delete_forever_${note.id}")
                                ) {
                                    Icon(Icons.Default.DeleteForever, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Delete Forever")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SpeedDialOption(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tag: String,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(12.dp),
            shadowElevation = 3.dp
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
            )
        }
        SmallFloatingActionButton(
            onClick = onClick,
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.testTag(tag)
        ) {
            Icon(icon, contentDescription = label)
        }
    }
}

@Composable
private fun NoteLibraryCard(
    note: NoteEntity,
    isDark: Boolean,
    onClick: () -> Unit
) {
    val bgColor = noteCardBackgroundColor(note.tintEnum, isDark)
    val checklistCount = remember(note.checklistJson) { NotePayloadCodec.decodeChecklist(note.checklistJson).size }
    val strokeCount = remember(note.strokesJson) { NotePayloadCodec.decodeStrokes(note.strokesJson).size }
    val dateLabel = remember(note.updatedAt) {
        SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date(note.updatedAt))
    }

    Card(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = bgColor),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("note_card_${note.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Text(
                    text = note.title.ifBlank { "Untitled Note" },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (note.pinned) {
                        Icon(
                            imageVector = Icons.Default.PushPin,
                            contentDescription = "Pinned",
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    if (note.locked) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = "Private locked note",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(6.dp))

            if (note.locked) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            Icons.Default.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Locked note • Tap to verify",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            } else {
                val preview = note.body.ifBlank {
                    note.ocrText.ifBlank {
                        note.aiSummary.ifBlank {
                            if (strokeCount > 0) "Handwritten sketch ($strokeCount strokes)"
                            else if (note.pdfUri.isNotBlank()) "Annotated PDF document"
                            else "Empty page (${note.templateEnum.label})"
                        }
                    }
                }
                Text(
                    text = preview,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Feature Indicator Chips (PDF / Sketch / Checklist / AI)
            val hasBadges = note.pdfUri.isNotBlank() || strokeCount > 0 || checklistCount > 0 || note.aiSummary.isNotBlank()
            if (hasBadges) {
                Spacer(Modifier.height(8.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (note.pdfUri.isNotBlank()) {
                        MiniBadge(Icons.Default.PictureAsPdf, "PDF")
                    }
                    if (strokeCount > 0) {
                        MiniBadge(Icons.Default.Brush, "Ink")
                    }
                    if (checklistCount > 0) {
                        MiniBadge(Icons.Default.Checklist, "$checklistCount")
                    }
                    if (note.aiSummary.isNotBlank()) {
                        MiniBadge(Icons.Default.AutoAwesome, "AI")
                    }
                }
            }

            // Tags
            if (note.tags.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    note.tags.take(3).forEach { tag ->
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = "#$tag",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // Footer: Folder + Date + E2EE Sync Dot
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${note.folder} • $dateLabel",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(
                            when (note.syncStatusEnum) {
                                SyncStatus.SYNCED -> MaterialTheme.colorScheme.tertiary
                                SyncStatus.PENDING_UPLOAD -> MaterialTheme.colorScheme.secondary
                                SyncStatus.LOCAL_ONLY -> MaterialTheme.colorScheme.outline
                            }
                        )
                )
            }
        }
    }
}

@Composable
private fun MiniBadge(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String
) {
    Surface(
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.75f),
        shape = RoundedCornerShape(8.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(12.dp), tint = MaterialTheme.colorScheme.primary)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

@Composable
private fun EmptyNotebookState(
    hasActiveFilter: Boolean,
    onOpenTemplates: () -> Unit,
    onCreateTextNote: () -> Unit,
    onCreateSketchNote: () -> Unit,
    onCreatePdfNote: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Image(
            painter = painterResource(R.drawable.noteberry_icon_art),
            contentDescription = null,
            modifier = Modifier
                .size(88.dp)
                .clip(RoundedCornerShape(24.dp))
        )
        Spacer(Modifier.height(16.dp))
        Text(
            text = if (hasActiveFilter) "No matching notes" else stringResource(R.string.empty_notes_title),
            style = MaterialTheme.typography.titleLarge
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = if (hasActiveFilter) "Try clearing your search, folder, or #tag filter."
            else stringResource(R.string.empty_notes_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (!hasActiveFilter) {
            Spacer(Modifier.height(20.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AssistChip(
                    onClick = onOpenTemplates,
                    label = { Text("Templates") },
                    leadingIcon = { Icon(Icons.Default.DashboardCustomize, contentDescription = null, modifier = Modifier.size(18.dp)) }
                )
                AssistChip(
                    onClick = onCreateTextNote,
                    label = { Text("Write") },
                    leadingIcon = { Icon(Icons.Default.EditNote, contentDescription = null, modifier = Modifier.size(18.dp)) }
                )
                AssistChip(
                    onClick = onCreateSketchNote,
                    label = { Text("Sketch") },
                    leadingIcon = { Icon(Icons.Default.Brush, contentDescription = null, modifier = Modifier.size(18.dp)) }
                )
                AssistChip(
                    onClick = onCreatePdfNote,
                    label = { Text("PDF") },
                    leadingIcon = { Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp)) }
                )
            }
        }
    }
}
