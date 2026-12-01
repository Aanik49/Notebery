package com.example.data.ai

import android.graphics.Bitmap
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "NoteberryAiRepo"

data class GeneratedFlashcardDraft(
    val front: String,
    val back: String,
    val tag: String
)

data class AiChatMessage(
    val role: String, // "user" or "model"
    val text: String
)

/**
 * Firebase AI Logic integration for Noteberry's Freenotes-inspired study & writing assistant:
 * - Instant summarization & study outlines
 * - Grammar & clarity polishing
 * - Multimodal handwriting / photo / PDF page OCR & Vision Q&A
 * - Streaming contextual AI Study Chat
 * - Structured JSON flashcard generation via Schema.obj
 */
class NoteberryAiRepository {

    private val generalModel by lazy {
        Firebase.ai.generativeModel(modelName = "gemini-3.8-flash")
    }

    private val flashcardSchema = Schema.obj(
        properties = mapOf(
            "flashcards" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "front" to Schema.string(description = "Concise study question or active recall prompt"),
                        "back" to Schema.string(description = "Clear, accurate answer or explanation"),
                        "tag" to Schema.string(description = "Single concise topic tag without #")
                    )
                ),
                description = "List of 3 to 6 high-yield active recall flashcards"
            )
        )
    )

    private val flashcardModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = flashcardSchema
            }
        )
    }

    fun streamStudyAssistant(
        noteContext: String,
        userPrompt: String,
        history: List<AiChatMessage> = emptyList(),
        attachedBitmap: Bitmap? = null
    ): Flow<String> = flow {
        val systemPreamble = buildString {
            appendLine("You are Noteberry AI, a concise, helpful study companion and writing assistant inside the user's private notebook.")
            appendLine("Format answers clearly with short headings or bullet points when useful. Be direct and accurate.")
            if (noteContext.isNotBlank()) {
                appendLine("\n--- CURRENT NOTE CONTEXT ---")
                appendLine(noteContext.take(6000))
                appendLine("--- END CONTEXT ---")
            }
        }

        val chatHistory = history.takeLast(8).map { msg ->
            content(role = msg.role) { text(msg.text) }
        }

        val fullInput = content(role = "user") {
            text(systemPreamble)
            if (attachedBitmap != null) {
                image(attachedBitmap)
            }
            text(userPrompt)
        }

        withTimeout(60_000L) {
            val chat = generalModel.startChat(history = chatHistory)
            chat.sendMessageStream(fullInput).collect { chunk ->
                val text = chunk.text.orEmpty()
                if (text.isNotEmpty()) emit(text)
            }
        }
    }

    suspend fun summarizeNote(title: String, body: String, ocrText: String): Result<String> {
        return runUnaryText(
            prompt = buildString {
                appendLine("Summarize the following notebook entry into a crisp, high-yield study summary with 3-5 bullet takeaways and key terms:")
                appendLine("Title: $title")
                if (body.isNotBlank()) appendLine("Notes:\n$body")
                if (ocrText.isNotBlank()) appendLine("Handwriting OCR:\n$ocrText")
            }
        )
    }

    suspend fun polishGrammar(text: String): Result<String> {
        return runUnaryText(
            prompt = "Fix spelling, grammar, and clarity in the following note while keeping the original meaning, tone, and structure. Return ONLY the improved note text without extra commentary:\n\n$text"
        )
    }

    suspend fun extractHandwritingOrImageOcr(bitmap: Bitmap, contextHint: String): Result<String> {
        return try {
            val response = withTimeout(60_000L) {
                generalModel.generateContent(
                    content {
                        image(bitmap)
                        text(
                            "Transcribe all handwritten or printed text, equations, and diagram labels visible in this $contextHint cleanly into searchable digital text. Preserve bullet structure where visible. If it is primarily a sketch/diagram, describe the diagram clearly."
                        )
                    }
                )
            }
            val text = response.text?.trim()
            if (!text.isNullOrBlank()) {
                Result.success(text)
            } else {
                Result.failure(IllegalStateException("AI returned an empty transcription."))
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "OCR timed out", e)
            Result.failure(Exception("OCR timed out after 60 seconds. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "OCR failed", e)
            Result.failure(e)
        }
    }

    suspend fun generateFlashcardsFromNote(
        title: String,
        body: String,
        ocrText: String
    ): Result<List<GeneratedFlashcardDraft>> {
        return try {
            val combined = buildString {
                if (title.isNotBlank()) appendLine("Title: $title")
                if (body.isNotBlank()) appendLine(body)
                if (ocrText.isNotBlank()) appendLine("OCR Notes:\n$ocrText")
            }.trim()

            require(combined.isNotBlank()) { "Add some note content or handwriting OCR before generating flashcards." }

            val response = withTimeout(60_000L) {
                flashcardModel.generateContent(
                    "Generate 4 high-yield active recall flashcards from this note:\n\n${combined.take(6000)}"
                )
            }
            val jsonString = response.text
                ?: return Result.failure(IllegalStateException("Model returned empty JSON."))

            // Direct JSON parsing (responseSchema guarantees raw JSON)
            val root = JSONObject(jsonString)
            val arr = root.getJSONArray("flashcards")
            val drafts = (0 until arr.length()).map { idx ->
                val item = arr.getJSONObject(idx)
                GeneratedFlashcardDraft(
                    front = item.getString("front").trim(),
                    back = item.getString("back").trim(),
                    tag = item.optString("tag", "Study").trim().ifBlank { "Study" }
                )
            }.filter { it.front.isNotBlank() && it.back.isNotBlank() }

            if (drafts.isEmpty()) {
                Result.failure(IllegalStateException("No flashcards could be extracted from this note."))
            } else {
                Result.success(drafts)
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Flashcard generation timed out", e)
            Result.failure(Exception("Flashcard generation timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Flashcard generation failed", e)
            Result.failure(e)
        }
    }

    private suspend fun runUnaryText(prompt: String): Result<String> {
        return try {
            val response = withTimeout(60_000L) {
                generalModel.generateContent(prompt)
            }
            val text = response.text?.trim()
            if (!text.isNullOrBlank()) {
                Result.success(text)
            } else {
                Result.failure(IllegalStateException("AI returned an empty response."))
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Generation timed out", e)
            Result.failure(Exception("AI request timed out after 60 seconds. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "AI generation failed", e)
            Result.failure(e)
        }
    }
}
