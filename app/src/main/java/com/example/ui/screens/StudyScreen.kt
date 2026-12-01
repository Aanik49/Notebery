package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.local.FlashcardEntity
import com.example.data.local.NoteEntity
import com.example.ui.viewmodel.AiTaskState

@Composable
fun StudyScreen(
    flashcards: List<FlashcardEntity>,
    notes: List<NoteEntity>,
    aiState: AiTaskState,
    onAddCard: (String, String, String) -> Unit,
    onRateCard: (FlashcardEntity, Int) -> Unit,
    onDeleteCard: (String) -> Unit,
    onGenerateFromNote: (NoteEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTag by remember { mutableStateOf<String?>(null) }
    var currentIndex by remember { mutableIntStateOf(0) }
    var isFlipped by remember { mutableStateOf(false) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var showGenerateDialog by remember { mutableStateOf(false) }

    val tags = remember(flashcards) { flashcards.map { it.tag }.distinct().sorted() }
    val activeDeck = remember(flashcards, selectedTag) {
        if (selectedTag == null) flashcards else flashcards.filter { it.tag == selectedTag }
    }
    val safeIndex = if (activeDeck.isEmpty()) 0 else currentIndex.coerceIn(0, activeDeck.lastIndex)
    val currentCard = activeDeck.getOrNull(safeIndex)
    val masteredCount = remember(flashcards) { flashcards.count { it.masteryLevel >= 2 } }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier.fillMaxSize()
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Active Recall Studio", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        "${flashcards.size} cards • $masteredCount mastered • E2EE backed up",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilledTonalButton(
                        onClick = { showGenerateDialog = true },
                        enabled = notes.isNotEmpty(),
                        modifier = Modifier.testTag("study_ai_generate_button")
                    ) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("AI Deck")
                    }
                    IconButton(
                        onClick = { showCreateDialog = true },
                        modifier = Modifier.testTag("study_add_card_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Add flashcard")
                    }
                }
            }
        }

        if (aiState is AiTaskState.Loading) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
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
        }

        if (tags.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedTag == null,
                        onClick = {
                            selectedTag = null
                            currentIndex = 0
                            isFlipped = false
                        },
                        label = { Text("All (${flashcards.size})") }
                    )
                    tags.forEach { tag ->
                        FilterChip(
                            selected = selectedTag == tag,
                            onClick = {
                                selectedTag = tag
                                currentIndex = 0
                                isFlipped = false
                            },
                            label = { Text("#$tag") }
                        )
                    }
                }
            }
        }

        // Interactive Study Flip Card
        if (currentCard != null) {
            item {
                Card(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isFlipped) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surfaceContainerLow
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                        .clickable { isFlipped = !isFlipped }
                        .testTag("study_flip_card")
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(20.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.8f),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = if (isFlipped) "ANSWER" else "QUESTION • #${currentCard.tag}",
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                            Text(
                                text = "${safeIndex + 1} / ${activeDeck.size}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Text(
                            text = if (isFlipped) currentCard.back else currentCard.front,
                            style = MaterialTheme.typography.titleLarge,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(horizontal = 8.dp)
                        )

                        Row(
                            modifier = Modifier.align(Alignment.BottomCenter),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Default.Flip, contentDescription = null, modifier = Modifier.size(14.dp))
                            Text(
                                text = "Tap card to flip",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            onRateCard(currentCard, 0)
                            isFlipped = false
                            currentIndex = (safeIndex + 1) % activeDeck.size
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text("Again") }
                    FilledTonalButton(
                        onClick = {
                            onRateCard(currentCard, 1)
                            isFlipped = false
                            currentIndex = (safeIndex + 1) % activeDeck.size
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text("Good") }
                    Button(
                        onClick = {
                            onRateCard(currentCard, 2)
                            isFlipped = false
                            currentIndex = (safeIndex + 1) % activeDeck.size
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text("Mastered") }
                }
            }
        } else {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            Icons.Default.School,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(44.dp)
                        )
                        Spacer(Modifier.height(12.dp))
                        Text("No flashcards yet", style = MaterialTheme.typography.titleLarge)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Create custom study cards or let Noteberry AI extract active recall flashcards straight from any note or PDF.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(16.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(onClick = { showCreateDialog = true }) { Text("New Card") }
                            if (notes.isNotEmpty()) {
                                FilledTonalButton(onClick = { showGenerateDialog = true }) { Text("Generate with AI") }
                            }
                        }
                    }
                }
            }
        }

        if (activeDeck.isNotEmpty()) {
            item {
                Text("Deck Cards", style = MaterialTheme.typography.titleMedium)
            }
            items(activeDeck, key = { it.id }) { card ->
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(card.front, style = MaterialTheme.typography.titleSmall)
                            Spacer(Modifier.height(2.dp))
                            Text(
                                card.back,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { onDeleteCard(card.id) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete flashcard", modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        var front by remember { mutableStateOf("") }
        var back by remember { mutableStateOf("") }
        var tag by remember { mutableStateOf("Study") }
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("New Flashcard") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = front, onValueChange = { front = it }, label = { Text("Question / Front") })
                    OutlinedTextField(value = back, onValueChange = { back = it }, label = { Text("Answer / Back") })
                    OutlinedTextField(value = tag, onValueChange = { tag = it }, label = { Text("Tag") }, singleLine = true)
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onAddCard(front, back, tag)
                        showCreateDialog = false
                    },
                    enabled = front.isNotBlank() && back.isNotBlank()
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showGenerateDialog) {
        AlertDialog(
            onDismissRequest = { showGenerateDialog = false },
            title = { Text("Generate AI Flashcards from Note") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    notes.take(8).forEach { note ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    showGenerateDialog = false
                                    onGenerateFromNote(note)
                                }
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(note.title.ifBlank { "Untitled Note" }, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    note.folder,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showGenerateDialog = false }) { Text("Close") }
            }
        )
    }
}
