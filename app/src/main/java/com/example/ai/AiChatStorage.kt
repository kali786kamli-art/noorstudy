package com.example.ai

import android.content.Context
import android.graphics.Bitmap
import com.example.ui.screens.AiChatMessage
import com.example.ui.screens.AiChatSession
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

/**
 * Lightweight on-device persistence for per-user AI chat sessions and generated images
 * so users can browse chat history, switch chats, start new chats, or delete chats cleanly.
 */
class AiChatStorage(context: Context, private val sessionNamespace: String) {

    private val appContext = context.applicationContext

    private val prefs = appContext.getSharedPreferences(
        "noorstudy_ai_chats",
        Context.MODE_PRIVATE
    )

    private val imagesDir: File
        get() = File(appContext.filesDir, "ai_images_$sessionNamespace").apply {
            if (!exists()) mkdirs()
        }

    private val storageKey: String
        get() = "sessions_$sessionNamespace"

    suspend fun saveImageBitmap(bitmap: Bitmap): String? = withContext(Dispatchers.IO) {
        runCatching {
            val outFile = File(imagesDir, "${UUID.randomUUID()}.png")
            FileOutputStream(outFile).use { stream ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 92, stream)
            }
            outFile.absolutePath
        }.getOrNull()
    }

    fun deleteImageFiles(paths: Iterable<String?>) {
        paths.forEach { path ->
            if (!path.isNullOrBlank()) {
                runCatching { File(path).delete() }
            }
        }
    }

    fun loadSessions(): List<AiChatSession> {
        val raw = prefs.getString(storageKey, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { idx ->
                val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
                val msgsArr = obj.optJSONArray("messages") ?: JSONArray()
                val msgs = (0 until msgsArr.length()).mapNotNull { mIdx ->
                    val mObj = msgsArr.optJSONObject(mIdx) ?: return@mapNotNull null
                    val rawPath = mObj.optString("imagePath", "").takeIf { it.isNotEmpty() }
                    val validImagePath = rawPath?.takeIf { File(it).exists() }
                    val linksArr = mObj.optJSONArray("studyLinks")
                    val links = if (linksArr != null) {
                        (0 until linksArr.length()).mapNotNull { lIdx ->
                            val lObj = linksArr.optJSONObject(lIdx) ?: return@mapNotNull null
                            val label = lObj.optString("label", "").trim()
                            val url = lObj.optString("url", "").trim()
                            if (label.isNotEmpty() && (url.startsWith("https://") || url.startsWith("http://"))) {
                                AiStudyLink(label = label, url = url)
                            } else {
                                null
                            }
                        }
                    } else {
                        emptyList()
                    }
                    AiChatMessage(
                        id = mObj.optString("id", UUID.randomUUID().toString()),
                        text = mObj.optString("text", ""),
                        isFromUser = mObj.optBoolean("isFromUser", false),
                        actionBadge = mObj.optString("actionBadge", "").takeIf { it.isNotEmpty() },
                        exactCountdownText = mObj.optString("exactCountdownText", "").takeIf { it.isNotEmpty() },
                        hasTimerAction = mObj.optBoolean("hasTimerAction", false),
                        imagePath = validImagePath,
                        studyLinks = links
                    )
                }
                if (msgs.isEmpty()) return@mapNotNull null
                AiChatSession(
                    id = obj.optString("id", UUID.randomUUID().toString()),
                    title = obj.optString("title", "Chat"),
                    messages = msgs,
                    updatedAtMillis = obj.optLong("updatedAtMillis", System.currentTimeMillis())
                )
            }.sortedByDescending { it.updatedAtMillis }
        }.getOrDefault(emptyList())
    }

    fun saveSessions(sessions: List<AiChatSession>) {
        val arr = JSONArray()
        sessions.filter { it.messages.isNotEmpty() }.take(30).forEach { session ->
            val msgsArr = JSONArray()
            session.messages.forEach { msg ->
                val linksArr = JSONArray()
                msg.studyLinks.forEach { link ->
                    linksArr.put(
                        JSONObject().apply {
                            put("label", link.label)
                            put("url", link.url)
                        }
                    )
                }
                msgsArr.put(
                    JSONObject().apply {
                        put("id", msg.id)
                        put("text", msg.text)
                        put("isFromUser", msg.isFromUser)
                        put("actionBadge", msg.actionBadge.orEmpty())
                        put("exactCountdownText", msg.exactCountdownText.orEmpty())
                        put("hasTimerAction", msg.hasTimerAction)
                        put("imagePath", msg.imagePath.orEmpty())
                        put("studyLinks", linksArr)
                    }
                )
            }
            arr.put(
                JSONObject().apply {
                    put("id", session.id)
                    put("title", session.title)
                    put("updatedAtMillis", session.updatedAtMillis)
                    put("messages", msgsArr)
                }
            )
        }
        prefs.edit().putString(storageKey, arr.toString()).apply()
    }

    fun clearAll() {
        prefs.edit().remove(storageKey).apply()
        runCatching { imagesDir.deleteRecursively() }
    }
}
