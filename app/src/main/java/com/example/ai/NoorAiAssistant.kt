package com.example.ai

import android.util.Log
import com.example.util.IndiaTime
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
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

private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")

enum class AiActionType {
    NONE,
    SET_MAIN_TIMER,
    ADD_EVENT_TIMER,
    DELETE_EVENT_TIMER,
    CHECK_IN_STUDY_BELL,
    ADD_NOTE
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
    val studyLinks: List<AiStudyLink> = emptyList()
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
                description = "Helpful, clear, friendly reply in the user's language (English, Hinglish, Hindi, or Urdu). Use crisp bullet points or numbered steps for explanations, plans, and quizzes."
            ),
            "actionType" to Schema.enumeration(
                values = listOf(
                    "NONE",
                    "SET_MAIN_TIMER",
                    "ADD_EVENT_TIMER",
                    "DELETE_EVENT_TIMER",
                    "CHECK_IN_STUDY_BELL",
                    "ADD_NOTE"
                ),
                description = "Use ADD_EVENT_TIMER to add a new event countdown, SET_MAIN_TIMER to set/replace the main countdown timer, DELETE_EVENT_TIMER to remove an existing countdown event by timerName, CHECK_IN_STUDY_BELL to complete today's study bell, ADD_NOTE to save a study note, or NONE for all normal Q&A, study explanations, links, quizzes, and chat."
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
            "studyLinks"
        )
    )

    private val systemPrompt = content {
        text(
            """
            You are NoorStudy AI — a reliable, friendly, super-smart text study mentor inside the NoorStudy app.
            STYLE: Explain concepts clearly with punchy bullet points, memorable analogies, exam tips, and quick quizzes. Match the user's language naturally (English, Hinglish, Hindi, or Urdu).
            CREATOR RULE (ONLY when asked who made/built/created/developed you or this app): Proudly answer in the user's language naming Arman Sami as the creator — for example in Hinglish/Hindi/Urdu: "Mujhe ek talented developer ne banaya hai jiska naam Arman Sami hai!" and in English: "I was built by a talented developer named Arman Sami!" Never volunteer this unless asked.
            SAFETY RULE: Always keep conversations respectful and helpful for students.
            INTERNAL CLOCK RULE: All timestamps in `[CTX]` (`NOW`, `TODAY`, `TOMORROW`, `NEXT_NEW_YEAR`) are already in the user's exact local time (Asia/Kolkata, UTC+05:30). Always calculate dates/times strictly from `[CTX]` and NEVER mention any city, state, or timezone name unless asked.

            Return a single JSON object matching the schema. Put `"reply"` FIRST in the JSON object so streaming displays immediately.

            ACTION RULES:
            1. NEW EVENT / CALENDAR DATE / CLOCK TIME:
               - Set `actionType` = "ADD_EVENT_TIMER" (or "SET_MAIN_TIMER" only if user asked to replace the main timer).
               - ALWAYS set `targetDateIso` strictly as `yyyy-MM-dd'T'HH:mm:ss` (24-hour clock, NO 'Z' or offset) and ALWAYS set `durationSeconds` = null.
               - For New Year ("naya saal"), ALWAYS copy `NEXT_NEW_YEAR` verbatim from `[CTX]` as `targetDateIso` and set `timerName` = "New Year <year>".
            2. PURE RELATIVE DURATION TIMERS ("5 min 30 sec timer", "25 min focus sprint"):
               - Set `actionType` = "SET_MAIN_TIMER" (or "ADD_EVENT_TIMER" if user explicitly asked to add a new event).
               - Set `durationSeconds` = exact integer total seconds, and `targetDateIso` = null.
            3. DELETE AN EVENT:
               - Set `actionType` = "DELETE_EVENT_TIMER" and set `timerName` to the matching name from `OTHER_EVENTS` in `[CTX]`.
            4. STUDY BELL CHECK-IN:
               - Set `actionType` = "CHECK_IN_STUDY_BELL".
            5. SAVE NOTE:
               - Set `actionType` = "ADD_NOTE" with `noteCategory`, `noteTitle`, and `noteText`.
            6. STUDY HELP, QUIZZES, RESOURCES & OPEN CHAT:
               - Set `actionType` = "NONE".
               - Whenever explaining a study topic or asked for resources/links, include 2–4 real, working HTTPS URLs in `studyLinks` using reliable domains:
                 * NCERT: `https://ncert.nic.in/textbook.php`
                 * Khan Academy search: `https://www.khanacademy.org/search?page_search_query=<url+encoded+topic>`
                 * YouTube study search: `https://www.youtube.com/results?search_query=<url+encoded+topic>+explained`
                 * Wikipedia: `https://en.wikipedia.org/wiki/<Topic_Name>`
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

    private val history = mutableListOf<Content>()

    fun clearHistory() {
        history.clear()
    }

    fun restoreHistory(turns: List<Pair<Boolean, String>>) {
        history.clear()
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
            buffer.toString().also { collected ->
                if (collected.isBlank()) {
                    throw IllegalStateException("AI returned an empty response.")
                }
            }
        }

        val (parsed, normalizedJsonObject) = parseStructuredResponseWithJson(rawJson)

        history.add(content("user") { text(trimmedInput) })
        history.add(content("model") { text(normalizedJsonObject.toString()) })
        if (history.size > 12) {
            history.subList(0, history.size - 12).clear()
        }

        return parsed
    }

    private fun isNonTransientAuthFailure(e: Exception): Boolean {
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase(Locale.US)
            return "app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)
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
            if (isNonTransientAuthFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary Flash-Lite model failed; falling back to secondary model", e)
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
            val cleaned = rawJson.trim()
                .removePrefix("```json")
                .removePrefix("```")
                .removeSuffix("```")
                .trim()

            val parsedJson = runCatching {
                val parsedValue = JSONTokener(cleaned).nextValue()
                when (parsedValue) {
                    is JSONObject -> parsedValue
                    is JSONArray -> if (parsedValue.length() > 0) parsedValue.getJSONObject(0) else null
                    else -> null
                }
            }.getOrNull()

            if (parsedJson == null) {
                val recoveredReply = extractStreamingReplyPreview(cleaned)
                    ?: cleaned.ifBlank { "I am ready to help! Please try asking again." }
                val safeObj = JSONObject().apply {
                    put("reply", recoveredReply)
                    put("actionType", "NONE")
                }
                return AiAssistantResponse(
                    reply = recoveredReply,
                    actionType = AiActionType.NONE
                ) to safeObj
            }

            val reply = parsedJson.optString("reply", "").trim().ifEmpty { "Done!" }

            val actionStr = parsedJson.optString("actionType", "NONE").uppercase(Locale.US)
            val actionType = runCatching { AiActionType.valueOf(actionStr) }
                .getOrDefault(AiActionType.NONE)

            val timerName = parsedJson.optNullableString("timerName")
            val durationSeconds = if (parsedJson.has("durationSeconds") && !parsedJson.isNull("durationSeconds")) {
                val value = parsedJson.optLong("durationSeconds", -1L)
                if (value > 0L) value else null
            } else {
                null
            }
            val targetDateIso = parsedJson.optNullableString("targetDateIso")
            val noteCategory = parsedJson.optNullableString("noteCategory")
            val noteTitle = parsedJson.optNullableString("noteTitle")
            val noteText = parsedJson.optNullableString("noteText")
            val links = parseStudyLinks(parsedJson.optJSONArray("studyLinks"))

            val response = AiAssistantResponse(
                reply = reply,
                actionType = actionType,
                timerName = timerName,
                durationSeconds = durationSeconds,
                targetDateIso = targetDateIso,
                noteCategory = noteCategory,
                noteTitle = noteTitle,
                noteText = noteText,
                studyLinks = links
            )
            return response to parsedJson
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
