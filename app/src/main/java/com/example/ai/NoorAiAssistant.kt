package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.util.IndiaTime
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

private const val TAG = "NoorAiAssistant"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val IMAGE_TIMEOUT_MS = 60_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

enum class AiActionType {
    NONE,
    SET_MAIN_TIMER,
    ADD_EVENT_TIMER,
    DELETE_EVENT_TIMER,
    CHECK_IN_STUDY_BELL,
    ADD_NOTE,
    GENERATE_IMAGE
}

data class AiAssistantResponse(
    val reply: String,
    val actionType: AiActionType = AiActionType.NONE,
    val timerName: String? = null,
    val durationSeconds: Long? = null,
    val targetDateIso: String? = null,
    val noteCategory: String? = null,
    val noteTitle: String? = null,
    val noteText: String? = null,
    val imagePrompt: String? = null
)

data class AiTurnContext(
    val userName: String,
    val currentMainEventName: String,
    val currentMainEventIso: String,
    val otherEventNames: List<String>,
    val existingCategories: List<String>,
    val currentStreak: Int,
    val isBellDoneToday: Boolean
)

class NoorAiAssistant {

    private val responseSchema = Schema.obj(
        properties = mapOf(
            "reply" to Schema.string(
                description = "Friendly, natural, engaging reply in the user's language (Hinglish or English). Be concise for quick tasks and thoughtful for open chat."
            ),
            "actionType" to Schema.enumeration(
                values = listOf(
                    "NONE",
                    "SET_MAIN_TIMER",
                    "ADD_EVENT_TIMER",
                    "DELETE_EVENT_TIMER",
                    "CHECK_IN_STUDY_BELL",
                    "ADD_NOTE",
                    "GENERATE_IMAGE"
                ),
                description = "Use ADD_EVENT_TIMER to add a new event countdown, SET_MAIN_TIMER to set/replace the main countdown timer, DELETE_EVENT_TIMER to remove an existing countdown event by timerName, CHECK_IN_STUDY_BELL to ring/complete today's study bell, ADD_NOTE to save a study note, GENERATE_IMAGE to create a safe picture/artwork/wallpaper/diagram, or NONE for normal open conversation and Q&A."
            ),
            "timerName" to Schema.string(
                description = "Clear event title (max 80 chars), e.g. 'New Year 2027', 'Study Sprint', 'Physics Exam'. Also used to match the event to delete for DELETE_EVENT_TIMER.",
                nullable = true
            ),
            "durationSeconds" to Schema.integer(
                description = "ONLY for pure relative durations (e.g. '5 min 30 sec' -> 330, '45 sec' -> 45). MUST be null whenever targetDateIso is set.",
                nullable = true
            ),
            "targetDateIso" to Schema.string(
                description = "Exact local target date & time WITH SECONDS formatted strictly as yyyy-MM-dd'T'HH:mm:ss (24-hour clock, no Z or offset, e.g. '2027-01-01T00:00:00'). Use for all calendar dates and clock times; set durationSeconds to null.",
                nullable = true
            ),
            "noteCategory" to Schema.string(
                description = "Category name (max 40 chars) when actionType is ADD_NOTE.",
                nullable = true
            ),
            "noteTitle" to Schema.string(
                description = "Short note title (max 100 chars) when actionType is ADD_NOTE.",
                nullable = true
            ),
            "noteText" to Schema.string(
                description = "Body text of the note when actionType is ADD_NOTE.",
                nullable = true
            ),
            "imagePrompt" to Schema.string(
                description = "Detailed, clean, safe English visual prompt describing the image to generate when actionType is GENERATE_IMAGE (null otherwise).",
                nullable = true
            )
        ),
        optionalProperties = listOf(
            "timerName",
            "durationSeconds",
            "targetDateIso",
            "noteCategory",
            "noteTitle",
            "noteText",
            "imagePrompt"
        )
    )

    private val systemPrompt = content {
        text(
            """
            You are NoorStudy AI — a warm, open, intelligent AI friend and companion built into the NoorStudy app.
            Users can chat openly with you about ANY safe topic: everyday conversation, advice, motivation, jokes, stories, coding, tech, science, general knowledge, study doubts, or creative ideas — in natural Hinglish or English.
            SAFETY RULE: Always keep conversations and generated images safe and respectful. Politely refuse sexually explicit/NSFW chat or nude/explicit image requests, and offer safe creative or general help instead.
            INTERNAL CLOCK RULE: All timestamps in `[CTX]` (`NOW`, `TODAY`, `TOMORROW`, `NEXT_NEW_YEAR`) are already in the user's exact local time (Asia/Kolkata, UTC+05:30). Always calculate dates/times strictly from `[CTX]` and NEVER mention any city, state, or timezone name in your reply unless the user explicitly asks.

            Return a single JSON object matching the schema.

            ACTION RULES:
            1. NEW EVENT / CALENDAR DATE / CLOCK TIME ("new event add kardo", "naya saal ka event banao", "New Year", "Eid", "Exam add karo", "kal subah 9 baje", "aaj raat 11:30 baje"):
               - Set `actionType` = "ADD_EVENT_TIMER" (or "SET_MAIN_TIMER" only if user asked to replace the main timer).
               - ALWAYS set `targetDateIso` strictly as `yyyy-MM-dd'T'HH:mm:ss` (24-hour clock, NO 'Z' or offset) and ALWAYS set `durationSeconds` = null.
               - For New Year ("naya saal"), ALWAYS copy `NEXT_NEW_YEAR` verbatim from `[CTX]` as `targetDateIso` and set `timerName` = "New Year <year>".
               - Never manually guess day/hour/min/sec subtraction in `reply` — the app automatically computes and shows the exact live countdown below your message.
            2. PURE RELATIVE DURATION TIMERS ("5 min 30 sec ka timer laga do", "45 sec timer", "25 min study timer"):
               - Set `actionType` = "SET_MAIN_TIMER" (or "ADD_EVENT_TIMER" if user explicitly said "new event add").
               - Set `durationSeconds` = exact integer total seconds, and `targetDateIso` = null.
            3. DELETE AN EVENT ("Exam wala event hata do / delete kardo"):
               - Set `actionType` = "DELETE_EVENT_TIMER" and set `timerName` to the matching name from `OTHER_EVENTS` in `[CTX]`.
            4. STUDY BELL CHECK-IN ("aaj ka study bell baja do / study done mark kardo"):
               - Set `actionType` = "CHECK_IN_STUDY_BELL".
            5. SAVE NOTE ("note save karo", "write note"):
               - Set `actionType` = "ADD_NOTE" with `noteCategory`, `noteTitle`, and `noteText`.
            6. IMAGE GENERATION ("pic generate karo", "image banao", "draw a diagram", "wallpaper bana do", "create an illustration"):
               - If the requested image is safe (e.g., nature, wallpapers, study diagrams, architecture, cute art, portraits in safe everyday attire, space, sci-fi), set `actionType` = "GENERATE_IMAGE", write a vivid, detailed English prompt in `imagePrompt`, and give a brief friendly reply.
               - If the request asks for nudity or sexually explicit imagery, set `actionType` = "NONE", `imagePrompt` = null, and politely decline in `reply`.
            7. OPEN GENERAL CHAT / Q&A:
               - Set `actionType` = "NONE" and reply naturally, helpfully, and warmly on any safe topic.
            """.trimIndent()
        )
    }

    private fun buildModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = systemPrompt,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = responseSchema
                temperature = 0.5f
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryModel by lazy {
        buildModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    private val fallbackModel by lazy {
        buildModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val imageModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-nano-banana-2.1",
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
            }
        )
    }

    private val history = mutableListOf<Content>()

    fun clearHistory() {
        history.clear()
    }

    fun restoreHistory(turns: List<Pair<Boolean, String>>) {
        history.clear()
        val recent = turns.takeLast(12)
        recent.forEach { (isFromUser, text) ->
            if (isFromUser) {
                history.add(content("user") { text(text) })
            } else {
                val safeJson = JSONObject().apply {
                    put("reply", text)
                    put("actionType", "NONE")
                }.toString()
                history.add(content("model") { text(safeJson) })
            }
        }
    }

    suspend fun generateImage(promptText: String): Bitmap {
        val cleanPrompt = promptText.trim()
        require(cleanPrompt.isNotEmpty()) { "Please enter a description for the image." }
        val response = withTimeout(IMAGE_TIMEOUT_MS) {
            imageModel.generateContent(cleanPrompt)
        }
        val imagePart = response.candidates.firstOrNull()
            ?.content?.parts?.filterIsInstance<ImagePart>()
            ?.firstOrNull()
        return imagePart?.image
            ?: throw IllegalStateException("Could not generate an image for this prompt. Please try another creative description.")
    }

    suspend fun sendMessage(
        userMessage: String,
        context: AiTurnContext
    ): AiAssistantResponse {
        val tz = IndiaTime.TIME_ZONE
        val nowCal = IndiaTime.nowCalendar()
        val tomorrowCal = (nowCal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, 1) }
        val nextYear = nowCal.get(Calendar.YEAR) + 1

        val isoFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).apply { timeZone = tz }
        val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = tz }
        val dayFormat = SimpleDateFormat("EEEE", Locale.US).apply { timeZone = tz }

        val enrichedPrompt = buildString {
            appendLine("[CTX]")
            appendLine("NOW=${isoFormat.format(nowCal.time)} (${dayFormat.format(nowCal.time)})")
            appendLine("TODAY=${dateFormat.format(nowCal.time)}")
            appendLine("TOMORROW=${dateFormat.format(tomorrowCal.time)}")
            appendLine("NEXT_NEW_YEAR=$nextYear-01-01T00:00:00")
            appendLine("MAIN_TIMER=${context.currentMainEventName} | ${context.currentMainEventIso}")
            appendLine("OTHER_EVENTS=${context.otherEventNames.joinToString(", ").ifEmpty { "None" }}")
            appendLine("STREAK=${context.currentStreak} days | BELL_TODAY=${context.isBellDoneToday}")
            appendLine("CATEGORIES=${context.existingCategories.joinToString(", ")}")
            appendLine("[/CTX]")
            append(userMessage.trim())
        }

        val rawJson = runWithFallback { model ->
            val chat = model.startChat(history = history.toList())
            val buffer = StringBuilder()
            chat.sendMessageStream(enrichedPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString()
        }

        if (rawJson.isBlank()) {
            throw IllegalStateException("AI returned an empty response. Please try again.")
        }

        val (parsed, normalizedJsonObject) = parseStructuredResponseWithJson(rawJson)

        history.add(content("user") { text(userMessage.trim()) })
        history.add(content("model") { text(normalizedJsonObject.toString()) })
        if (history.size > 12) {
            history.subList(0, history.size - 12).clear()
        }

        return parsed
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase(Locale.US)
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary Flash-Lite model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary Flash-Lite model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    companion object {
        internal fun parseStructuredResponse(rawJson: String): AiAssistantResponse {
            return parseStructuredResponseWithJson(rawJson).first
        }

        internal fun parseStructuredResponseWithJson(rawJson: String): Pair<AiAssistantResponse, JSONObject> {
            val trimmed = rawJson.trim()
            val parsedValue = JSONTokener(trimmed).nextValue()
            val json = when (parsedValue) {
                is JSONObject -> parsedValue
                is JSONArray -> {
                    if (parsedValue.length() == 0) {
                        throw IllegalStateException("AI returned an empty JSON array.")
                    }
                    parsedValue.getJSONObject(0)
                }
                else -> throw IllegalStateException("Unexpected AI JSON payload type.")
            }

            val reply = json.optString("reply", "").trim().ifEmpty { "Done!" }

            val actionStr = json.optString("actionType", "NONE").uppercase(Locale.US)
            val actionType = runCatching { AiActionType.valueOf(actionStr) }
                .getOrDefault(AiActionType.NONE)

            val timerName = json.optNullableString("timerName")
            val durationSeconds = if (json.has("durationSeconds") && !json.isNull("durationSeconds")) {
                val value = json.optLong("durationSeconds", -1L)
                if (value > 0L) value else null
            } else {
                null
            }
            val targetDateIso = json.optNullableString("targetDateIso")
            val noteCategory = json.optNullableString("noteCategory")
            val noteTitle = json.optNullableString("noteTitle")
            val noteText = json.optNullableString("noteText")
            val imagePrompt = json.optNullableString("imagePrompt")

            val response = AiAssistantResponse(
                reply = reply,
                actionType = actionType,
                timerName = timerName,
                durationSeconds = durationSeconds,
                targetDateIso = targetDateIso,
                noteCategory = noteCategory,
                noteTitle = noteTitle,
                noteText = noteText,
                imagePrompt = imagePrompt
            )
            return response to json
        }

        private fun JSONObject.optNullableString(key: String): String? {
            if (!has(key) || isNull(key)) return null
            return optString(key, "").trim().takeIf { it.isNotEmpty() && !it.equals("null", ignoreCase = true) }
        }
    }
}
