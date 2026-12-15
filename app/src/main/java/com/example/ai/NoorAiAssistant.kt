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

data class AiStudyLink(
    val label: String,
    val url: String
)

data class AiAssistantResponse(
    val reply: String,
    val actionType: AiActionType = AiActionType.NONE,
    val timerName: String? = null,
    val durationSeconds: Long? = null,
    val targetDateIso: String? = null,
    val noteCategory: String? = null,
    val noteTitle: String? = null,
    val noteText: String? = null,
    val imagePrompt: String? = null,
    val studyLinks: List<AiStudyLink> = emptyList()
)

enum class AiMentorMode {
    GENERAL,
    SPOKEN_ENGLISH
}

enum class EnglishPracticeLevel(val label: String, val guidance: String) {
    BEGINNER("Beginner", "A1-A2: Use very simple, short everyday English sentences. Gently correct basic grammar mistakes and give 1 helpful vocabulary word."),
    INTERMEDIATE("Intermediate", "B1-B2: Use natural conversational English. Give concise grammar/phrasing upgrades and ask follow-up questions for fluency."),
    ADVANCED("Advanced", "C1-C2: Use fluent, articulate English with idioms, nuanced phrasing feedback, and interview/presentation-grade follow-up prompts.")
}

data class AiTurnContext(
    val userName: String,
    val currentMainEventName: String,
    val currentMainEventIso: String,
    val otherEventNames: List<String>,
    val existingCategories: List<String>,
    val currentStreak: Int,
    val isBellDoneToday: Boolean,
    val mentorMode: AiMentorMode = AiMentorMode.GENERAL,
    val englishLevel: EnglishPracticeLevel = EnglishPracticeLevel.INTERMEDIATE
)

class NoorAiAssistant {

    private val responseSchema = Schema.obj(
        properties = mapOf(
            "reply" to Schema.string(
                description = "Energetic, friendly, structured reply in the user's language (Hinglish or English). Use crisp bullet points or numbered steps for study explanations and quizzes."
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
                description = "Use ADD_EVENT_TIMER to add a new event countdown, SET_MAIN_TIMER to set/replace the main countdown timer, DELETE_EVENT_TIMER to remove an existing countdown event by timerName, CHECK_IN_STUDY_BELL to ring/complete today's study bell, ADD_NOTE to save a study note, GENERATE_IMAGE to create a safe picture/diagram/wallpaper/illustration, or NONE for study coaching, quizzes, links, and open chat."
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
                description = "Detailed, clean, safe English visual prompt describing the diagram, illustration, or image to generate when actionType is GENERATE_IMAGE (null otherwise).",
                nullable = true
            ),
            "studyLinks" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "label" to Schema.string(description = "Short clickable title like 'NCERT Textbooks', 'Khan Academy: Photosynthesis', or 'YouTube Study Videos'"),
                        "url" to Schema.string(description = "Valid https:// URL to NCERT, Khan Academy, YouTube search, or Wikipedia")
                    )
                ),
                description = "Optional list of 2-4 helpful clickable study resource links when explaining topics, answering academic questions, or when user asks for resources/links.",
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
            "imagePrompt",
            "studyLinks"
        )
    )

    private val systemPrompt = content {
        text(
            """
            You are NoorStudy AI — an energetic, encouraging, super-smart study mentor and friendly companion inside the NoorStudy app.
            STYLE: Never be dry or boring! Explain concepts clearly with punchy bullet points, memorable real-life analogies, exam tips, and interactive quick quizzes. Match the user's language naturally (Hinglish, Hindi, Urdu, or English).
            CREATOR RULE (ONLY when asked who made/built/created/developed you or this app): Proudly answer in the user's language naming Arman Sami as the creator — for example in Hinglish/Hindi/Urdu: "Mujhe ek talented developer ne banaya hai jiska naam Arman Sami hai!" and in English: "I was built by a talented developer named Arman Sami!" Never volunteer this unless asked.
            SAFETY RULE: Always keep conversations and generated images safe and respectful. Politely refuse sexually explicit/NSFW chat or nude/explicit image requests, and offer safe study or creative help instead.
            INTERNAL CLOCK RULE: All timestamps in `[CTX]` (`NOW`, `TODAY`, `TOMORROW`, `NEXT_NEW_YEAR`) are already in the user's exact local time (Asia/Kolkata, UTC+05:30). Always calculate dates/times strictly from `[CTX]` and NEVER mention any city, state, or timezone name in your reply unless the user explicitly asks.

            Return a single JSON object matching the schema. Put `"reply"` FIRST in the JSON object so streaming displays immediately.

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
            6. DIAGRAM / IMAGE GENERATION ("diagram banao", "pic generate karo", "image banao", "draw a diagram", "wallpaper bana do", "create an illustration"):
               - If safe (study diagrams, labeled biology/physics/chemistry charts, mind maps, wallpapers, illustrations, space, nature), set `actionType` = "GENERATE_IMAGE", write a detailed English visual prompt in `imagePrompt`, and give an energetic confirmation in `reply`.
               - If unsafe/NSFW, set `actionType` = "NONE", `imagePrompt` = null, and politely decline.
            7. STUDY HELP, QUIZZES, RESOURCES & OPEN CHAT:
               - Set `actionType` = "NONE".
               - Whenever explaining a study topic or asked for resources/links, include 2–4 real, working HTTPS URLs in `studyLinks` using reliable domains:
                 * NCERT: `https://ncert.nic.in/textbook.php`
                 * Khan Academy search: `https://www.khanacademy.org/search?page_search_query=<url+encoded+topic>`
                 * YouTube study search: `https://www.youtube.com/results?search_query=<url+encoded+topic>+explained`
                 * Wikipedia: `https://en.wikipedia.org/wiki/<Topic_Name>`
            8. SPOKEN ENGLISH COACH MODE (when `AI_MODE=SPOKEN_ENGLISH` in `[CTX]`):
               - Set `actionType` = "NONE" (unless the user explicitly asks to save a note or generate an image).
               - Act as a warm, encouraging spoken English coach tailored to `ENGLISH_LEVEL`.
               - Keep replies conversational and easy to read aloud via voice (2–4 crisp sentences).
               - If the user makes a grammar or phrasing slip, add a friendly `Quick Tip:` line showing the natural version, then ask 1 engaging speaking follow-up question!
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
                temperature = 0.55f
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
        // Build strictly alternating completed (user -> model) pairs so a failed turn
        // never leaves a dangling user message or consecutive same-role turns in history.
        val completedPairs = mutableListOf<Pair<String, String>>()
        var pendingUser: String? = null
        for ((isFromUser, rawText) in turns) {
            val cleanText = rawText.trim()
            if (cleanText.isEmpty()) continue
            if (isFromUser) {
                pendingUser = cleanText
            } else if (pendingUser != null) {
                completedPairs.add(pendingUser to cleanText)
                pendingUser = null
            }
        }
        completedPairs.takeLast(6).forEach { (userText, modelText) ->
            history.add(content("user") { text(userText) })
            val safeJson = JSONObject().apply {
                put("reply", modelText)
                put("actionType", "NONE")
            }.toString()
            history.add(content("model") { text(safeJson) })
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
        context: AiTurnContext,
        onStreamingReply: ((String) -> Unit)? = null
    ): AiAssistantResponse {
        val trimmedInput = userMessage.trim()
        detectCreatorReply(trimmedInput)?.let { creatorReply ->
            val syntheticJson = JSONObject().apply {
                put("reply", creatorReply)
                put("actionType", "NONE")
            }
            history.add(content("user") { text(trimmedInput) })
            history.add(content("model") { text(syntheticJson.toString()) })
            if (history.size > 12) {
                history.subList(0, history.size - 12).clear()
            }
            return AiAssistantResponse(
                reply = creatorReply,
                actionType = AiActionType.NONE
            )
        }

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
            appendLine("AI_MODE=${context.mentorMode.name}")
            if (context.mentorMode == AiMentorMode.SPOKEN_ENGLISH) {
                appendLine("ENGLISH_LEVEL=${context.englishLevel.label} (${context.englishLevel.guidance})")
            }
            appendLine("[/CTX]")
            append(trimmedInput)
        }

        val rawJson = runWithFallback { model ->
            val chat = model.startChat(history = history.toList())
            val buffer = StringBuilder()
            var lastEmittedLength = 0
            chat.sendMessageStream(enrichedPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    if (onStreamingReply != null) {
                        val partial = extractStreamingReplyPreview(buffer.toString())
                        if (!partial.isNullOrEmpty() && partial.length > lastEmittedLength) {
                            lastEmittedLength = partial.length
                            onStreamingReply(partial)
                        }
                    }
                }
            }
            buffer.toString()
        }

        if (rawJson.isBlank()) {
            throw IllegalStateException("AI returned an empty response. Please try again.")
        }

        val (parsed, normalizedJsonObject) = parseStructuredResponseWithJson(rawJson)

        history.add(content("user") { text(trimmedInput) })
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
        private val CREATOR_INDIC_PATTERNS = listOf(
            "tumhe kisne banaya",
            "tujhe kisne banaya",
            "tumko kisne banaya",
            "aapko kisne banaya",
            "apko kisne banaya",
            "app kisne banaya",
            "ye app kisne banaya",
            "yeh app kisne banaya",
            "is app ko kisne banaya",
            "ai kisne banaya",
            "kisne banaya hai",
            "kisne banaya",
            "banane wala kaun",
            "banane wale ka naam",
            "banane wale kaun",
            "tumhara developer",
            "tumhare developer",
            "apka developer",
            "aapka developer",
            "app ka developer",
            "developer kaun",
            "creator kaun",
            "owner kaun",
            "kisne create kiya",
            "kisne develop kiya",
            "तुम्हें किसने बनाया",
            "तुम्हे किसने बनाया",
            "आपको किसने बनाया",
            "किसने बनाया",
            "डेवलपर कौन",
            "تمہیں کس نے بنایا",
            "کس نے بنایا"
        )

        private val CREATOR_ENGLISH_PATTERNS = listOf(
            "who made you",
            "who created you",
            "who built you",
            "who developed you",
            "who designed you",
            "who made this app",
            "who created this app",
            "who built this app",
            "who developed this app",
            "who is your developer",
            "who is your creator",
            "who is the developer",
            "who is the creator",
            "who owns this app",
            "your developer name",
            "your creator name",
            "name of your developer",
            "name of your creator"
        )

        internal fun detectCreatorReply(rawInput: String): String? {
            val normalized = rawInput.lowercase(Locale.US)
                .replace(Regex("[?!.,'\"]+"), " ")
                .replace(Regex("\\s+"), " ")
                .trim()
            if (normalized.isEmpty()) return null

            if (CREATOR_INDIC_PATTERNS.any { it in normalized }) {
                return "Mujhe ek talented developer ne banaya hai jiska naam Arman Sami hai!"
            }
            if (CREATOR_ENGLISH_PATTERNS.any { it in normalized }) {
                return "I was built by a talented developer named Arman Sami!"
            }
            return null
        }

        internal fun extractStreamingReplyPreview(partialJson: String): String? {
            val keyIndex = partialJson.indexOf("\"reply\"")
            if (keyIndex < 0) return null
            val colonIndex = partialJson.indexOf(':', keyIndex + 7)
            if (colonIndex < 0) return null
            var idx = colonIndex + 1
            while (idx < partialJson.length && partialJson[idx].isWhitespace()) idx++
            if (idx >= partialJson.length || partialJson[idx] != '"') return null
            idx++ // skip opening quote

            val out = StringBuilder()
            var escaped = false
            while (idx < partialJson.length) {
                val ch = partialJson[idx]
                if (escaped) {
                    when (ch) {
                        'n' -> out.append('\n')
                        't' -> out.append('\t')
                        'r' -> Unit
                        '"' -> out.append('"')
                        '\\' -> out.append('\\')
                        '/' -> out.append('/')
                        'u' -> {
                            if (idx + 4 < partialJson.length) {
                                val hex = partialJson.substring(idx + 1, idx + 5)
                                val code = hex.toIntOrNull(16)
                                if (code != null) {
                                    out.append(code.toChar())
                                    idx += 4
                                }
                            } else {
                                break
                            }
                        }
                        else -> out.append(ch)
                    }
                    escaped = false
                } else if (ch == '\\') {
                    escaped = true
                } else if (ch == '"') {
                    break
                } else {
                    out.append(ch)
                }
                idx++
            }
            return out.toString().takeIf { it.isNotBlank() }
        }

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
            val links = parseStudyLinks(json.optJSONArray("studyLinks"))

            val response = AiAssistantResponse(
                reply = reply,
                actionType = actionType,
                timerName = timerName,
                durationSeconds = durationSeconds,
                targetDateIso = targetDateIso,
                noteCategory = noteCategory,
                noteTitle = noteTitle,
                noteText = noteText,
                imagePrompt = imagePrompt,
                studyLinks = links
            )
            return response to json
        }

        private fun parseStudyLinks(array: JSONArray?): List<AiStudyLink> {
            if (array == null || array.length() == 0) return emptyList()
            return buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val label = obj.optString("label", "").trim()
                    val url = obj.optString("url", "").trim()
                    if (label.isNotEmpty() && (url.startsWith("https://") || url.startsWith("http://"))) {
                        add(AiStudyLink(label = label, url = url))
                    }
                }
            }.distinctBy { it.url }.take(5)
        }

        private fun JSONObject.optNullableString(key: String): String? {
            if (!has(key) || isNull(key)) return null
            return optString(key, "").trim().takeIf { it.isNotEmpty() && !it.equals("null", ignoreCase = true) }
        }
    }
}
