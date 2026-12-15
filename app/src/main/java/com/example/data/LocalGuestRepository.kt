package com.example.data

import android.content.Context
import com.google.firebase.Timestamp
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.Date
import java.util.UUID

/**
 * Strictly on-device storage used only when the user explicitly chooses to skip Google Sign-In.
 * Never touches Firestore so unauthenticated users experience zero permission errors.
 */
class LocalGuestRepository(context: Context) : NoorStudyDataSource {

    private val prefs = context.applicationContext.getSharedPreferences(
        "noorstudy_guest_store",
        Context.MODE_PRIVATE
    )

    private val profileFlow = MutableStateFlow<UserProfileDoc?>(null)
    private val countdownsFlow = MutableStateFlow<List<CountdownEventDoc>>(emptyList())
    private val checkInsFlow = MutableStateFlow<Set<String>>(emptySet())
    private val categoriesFlow = MutableStateFlow<List<NoteCategoryDoc>>(emptyList())
    private val notesFlow = MutableStateFlow<List<StudyNoteDoc>>(emptyList())

    companion object {
        private const val KEY_SEEDED = "guest_seeded"
        private const val KEY_DISPLAY_NAME = "guest_display_name"
        private const val KEY_STUDY_GOAL = "guest_study_goal"
        private const val KEY_EVENT_NAME = "guest_event_name"
        private const val KEY_EVENT_DATE = "guest_event_date"
        private const val KEY_SOUND_ENABLED = "guest_sound_enabled"
        private const val KEY_COUNTDOWNS_JSON = "guest_countdowns_json"
        private const val KEY_CHECKINS_SET = "guest_checkins_set"
        private const val KEY_CATEGORIES_JSON = "guest_categories_json"
        private const val KEY_NOTES_JSON = "guest_notes_json"

        private val ISO_DATE_TIME_REGEX =
            Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}T[0-9]{2}:[0-9]{2}(:[0-9]{2})?$")
        private val DATE_KEY_REGEX = Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$")
    }

    init {
        loadFromDisk()
    }

    override fun observeProfile(uid: String): Flow<UserProfileDoc?> = profileFlow.asStateFlow()
    override fun observeCountdowns(uid: String): Flow<List<CountdownEventDoc>> = countdownsFlow.asStateFlow()
    override fun observeCheckInKeys(uid: String): Flow<Set<String>> = checkInsFlow.asStateFlow()
    override fun observeCategories(uid: String): Flow<List<NoteCategoryDoc>> = categoriesFlow.asStateFlow()
    override fun observeNotes(uid: String): Flow<List<StudyNoteDoc>> = notesFlow.asStateFlow()

    override suspend fun ensureUserInitialized(
        initialName: String?,
        initialEmail: String?
    ): Result<Unit> {
        if (!prefs.getBoolean(KEY_SEEDED, false)) {
            seedDefaults()
        } else {
            loadFromDisk()
        }
        return Result.success(Unit)
    }

    override suspend fun updateMainCountdown(eventName: String?, dateIsoLocal: String): Result<Unit> {
        val cleanIso = dateIsoLocal.trim()
        if (!ISO_DATE_TIME_REGEX.matches(cleanIso)) {
            return Result.failure(IllegalArgumentException("Invalid date/time format"))
        }
        val current = profileFlow.value ?: defaultProfile()
        val updatedName = eventName?.trim()?.take(80)?.takeIf { it.isNotEmpty() } ?: current.eventName
        val updated = current.copy(eventName = updatedName, eventDateIso = cleanIso)
        saveProfileToDisk(updated)
        profileFlow.value = updated
        return Result.success(Unit)
    }

    override suspend fun addCountdownEvent(name: String, targetDateIso: String): Result<Unit> {
        val cleanName = name.trim().take(80)
        val cleanIso = targetDateIso.trim()
        if (cleanName.isEmpty() || !ISO_DATE_TIME_REGEX.matches(cleanIso)) {
            return Result.failure(IllegalArgumentException("Invalid countdown input"))
        }
        val now = Timestamp(Date())
        val item = CountdownEventDoc(
            id = UUID.randomUUID().toString(),
            userId = "guest",
            name = cleanName,
            targetDateIso = cleanIso,
            createdAt = now,
            updatedAt = now
        )
        val updated = countdownsFlow.value + item
        saveCountdownsToDisk(updated)
        countdownsFlow.value = updated
        return Result.success(Unit)
    }

    override suspend fun deleteCountdownEvent(eventId: String): Result<Unit> {
        val updated = countdownsFlow.value.filterNot { it.id == eventId }
        saveCountdownsToDisk(updated)
        countdownsFlow.value = updated
        return Result.success(Unit)
    }

    override suspend fun recordStudyCheckIn(todayKey: String): Result<Boolean> {
        if (!DATE_KEY_REGEX.matches(todayKey)) {
            return Result.failure(IllegalArgumentException("Invalid date key"))
        }
        val current = checkInsFlow.value
        if (todayKey in current) {
            return Result.success(false)
        }
        val updated = current + todayKey
        prefs.edit().putStringSet(KEY_CHECKINS_SET, updated).apply()
        checkInsFlow.value = updated
        return Result.success(true)
    }

    override suspend fun setSoundEnabled(enabled: Boolean): Result<Unit> {
        val current = profileFlow.value ?: defaultProfile()
        val updated = current.copy(soundEnabled = enabled)
        saveProfileToDisk(updated)
        profileFlow.value = updated
        return Result.success(Unit)
    }

    override suspend fun saveProfile(displayName: String, studyGoal: String): Result<Unit> {
        val current = profileFlow.value ?: defaultProfile()
        val safeName = displayName.trim().take(60).ifEmpty { UserProfileDoc.DEFAULT_DISPLAY_NAME }
        val safeGoal = studyGoal.trim().take(120)
        val updated = current.copy(displayName = safeName, studyGoal = safeGoal)
        saveProfileToDisk(updated)
        profileFlow.value = updated
        return Result.success(Unit)
    }

    override suspend fun addCategory(rawName: String, existingNames: List<String>): Result<Unit> {
        val cleanName = rawName.trim().take(40)
        if (cleanName.isEmpty()) return Result.success(Unit)
        if (existingNames.any { it.equals(cleanName, ignoreCase = true) } ||
            categoriesFlow.value.any { it.name.equals(cleanName, ignoreCase = true) }
        ) {
            return Result.success(Unit)
        }
        val doc = NoteCategoryDoc(
            id = UUID.randomUUID().toString(),
            userId = "guest",
            name = cleanName,
            createdAt = Timestamp(Date())
        )
        val updated = categoriesFlow.value + doc
        saveCategoriesToDisk(updated)
        categoriesFlow.value = updated
        return Result.success(Unit)
    }

    override suspend fun deleteCategory(categoryId: String): Result<Unit> {
        val updated = categoriesFlow.value.filterNot { it.id == categoryId }
        saveCategoriesToDisk(updated)
        categoriesFlow.value = updated
        return Result.success(Unit)
    }

    override suspend fun saveNote(
        existingId: String?,
        category: String,
        rawTitle: String,
        rawText: String
    ): Result<Unit> {
        val cleanCat = category.trim().take(40).ifEmpty { "General" }
        val cleanTitle = rawTitle.trim().take(100)
        val cleanText = rawText.trim().take(5000)
        if (cleanTitle.isEmpty() && cleanText.isEmpty()) {
            return Result.failure(IllegalArgumentException("Note title or text is required"))
        }
        val now = Timestamp(Date())
        val updated = if (existingId.isNullOrBlank()) {
            val newDoc = StudyNoteDoc(
                id = UUID.randomUUID().toString(),
                userId = "guest",
                category = cleanCat,
                title = cleanTitle,
                text = cleanText,
                createdAt = now,
                updatedAt = now
            )
            listOf(newDoc) + notesFlow.value
        } else {
            notesFlow.value.map { note ->
                if (note.id == existingId) {
                    note.copy(
                        category = cleanCat,
                        title = cleanTitle,
                        text = cleanText,
                        updatedAt = now
                    )
                } else {
                    note
                }
            }
        }
        saveNotesToDisk(updated)
        notesFlow.value = updated
        return Result.success(Unit)
    }

    override suspend fun deleteNote(noteId: String): Result<Unit> {
        val updated = notesFlow.value.filterNot { it.id == noteId }
        saveNotesToDisk(updated)
        notesFlow.value = updated
        return Result.success(Unit)
    }

    override suspend fun resetUserData(): Result<Unit> {
        prefs.edit().clear().apply()
        seedDefaults()
        return Result.success(Unit)
    }

    private fun seedDefaults() {
        val profile = defaultProfile()
        val now = Timestamp(Date())
        val defaultCats = FirestoreRepository.DEFAULT_CATEGORIES.mapIndexed { idx, name ->
            NoteCategoryDoc(id = "guest_cat_$idx", userId = "guest", name = name, createdAt = now)
        }
        val defaultEvents = FirestoreRepository.DEFAULT_COUNTDOWNS.mapIndexed { idx, (name, iso) ->
            CountdownEventDoc(
                id = "guest_evt_$idx",
                userId = "guest",
                name = name,
                targetDateIso = iso,
                createdAt = now,
                updatedAt = now
            )
        }
        saveProfileToDisk(profile)
        saveCategoriesToDisk(defaultCats)
        saveCountdownsToDisk(defaultEvents)
        saveNotesToDisk(emptyList())
        prefs.edit()
            .putStringSet(KEY_CHECKINS_SET, emptySet())
            .putBoolean(KEY_SEEDED, true)
            .apply()

        profileFlow.value = profile
        categoriesFlow.value = defaultCats
        countdownsFlow.value = defaultEvents
        notesFlow.value = emptyList()
        checkInsFlow.value = emptySet()
    }

    private fun loadFromDisk() {
        if (!prefs.getBoolean(KEY_SEEDED, false)) return

        profileFlow.value = UserProfileDoc(
            userId = "guest",
            displayName = prefs.getString(KEY_DISPLAY_NAME, UserProfileDoc.DEFAULT_DISPLAY_NAME)
                ?: UserProfileDoc.DEFAULT_DISPLAY_NAME,
            studyGoal = prefs.getString(KEY_STUDY_GOAL, "").orEmpty(),
            email = null,
            eventName = prefs.getString(KEY_EVENT_NAME, UserProfileDoc.DEFAULT_EVENT_NAME)
                ?: UserProfileDoc.DEFAULT_EVENT_NAME,
            eventDateIso = prefs.getString(KEY_EVENT_DATE, UserProfileDoc.DEFAULT_EVENT_DATE)
                ?: UserProfileDoc.DEFAULT_EVENT_DATE,
            soundEnabled = prefs.getBoolean(KEY_SOUND_ENABLED, true),
            defaultsSeeded = true
        )

        checkInsFlow.value = prefs.getStringSet(KEY_CHECKINS_SET, emptySet()).orEmpty().toSet()
        countdownsFlow.value = parseCountdowns(prefs.getString(KEY_COUNTDOWNS_JSON, "[]").orEmpty())
        categoriesFlow.value = parseCategories(prefs.getString(KEY_CATEGORIES_JSON, "[]").orEmpty())
        notesFlow.value = parseNotes(prefs.getString(KEY_NOTES_JSON, "[]").orEmpty())
    }

    private fun defaultProfile(): UserProfileDoc = UserProfileDoc(
        userId = "guest",
        displayName = UserProfileDoc.DEFAULT_DISPLAY_NAME,
        studyGoal = "",
        email = null,
        eventName = UserProfileDoc.DEFAULT_EVENT_NAME,
        eventDateIso = UserProfileDoc.DEFAULT_EVENT_DATE,
        soundEnabled = true,
        defaultsSeeded = true
    )

    private fun saveProfileToDisk(profile: UserProfileDoc) {
        prefs.edit()
            .putString(KEY_DISPLAY_NAME, profile.displayName)
            .putString(KEY_STUDY_GOAL, profile.studyGoal)
            .putString(KEY_EVENT_NAME, profile.eventName)
            .putString(KEY_EVENT_DATE, profile.eventDateIso)
            .putBoolean(KEY_SOUND_ENABLED, profile.soundEnabled)
            .apply()
    }

    private fun saveCountdownsToDisk(list: List<CountdownEventDoc>) {
        val arr = JSONArray()
        list.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("name", item.name)
                    put("targetDateIso", item.targetDateIso)
                    put("createdMs", item.createdAt?.toDate()?.time ?: System.currentTimeMillis())
                }
            )
        }
        prefs.edit().putString(KEY_COUNTDOWNS_JSON, arr.toString()).apply()
    }

    private fun parseCountdowns(raw: String): List<CountdownEventDoc> = runCatching {
        val arr = JSONArray(raw)
        (0 until arr.length()).map { idx ->
            val obj = arr.getJSONObject(idx)
            val ts = Timestamp(Date(obj.optLong("createdMs", System.currentTimeMillis())))
            CountdownEventDoc(
                id = obj.optString("id", UUID.randomUUID().toString()),
                userId = "guest",
                name = obj.optString("name", ""),
                targetDateIso = obj.optString("targetDateIso", ""),
                createdAt = ts,
                updatedAt = ts
            )
        }
    }.getOrDefault(emptyList())

    private fun saveCategoriesToDisk(list: List<NoteCategoryDoc>) {
        val arr = JSONArray()
        list.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("name", item.name)
                    put("createdMs", item.createdAt?.toDate()?.time ?: System.currentTimeMillis())
                }
            )
        }
        prefs.edit().putString(KEY_CATEGORIES_JSON, arr.toString()).apply()
    }

    private fun parseCategories(raw: String): List<NoteCategoryDoc> = runCatching {
        val arr = JSONArray(raw)
        (0 until arr.length()).map { idx ->
            val obj = arr.getJSONObject(idx)
            NoteCategoryDoc(
                id = obj.optString("id", UUID.randomUUID().toString()),
                userId = "guest",
                name = obj.optString("name", "General"),
                createdAt = Timestamp(Date(obj.optLong("createdMs", System.currentTimeMillis())))
            )
        }
    }.getOrDefault(emptyList())

    private fun saveNotesToDisk(list: List<StudyNoteDoc>) {
        val arr = JSONArray()
        list.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("category", item.category)
                    put("title", item.title)
                    put("text", item.text)
                    put("createdMs", item.createdAt?.toDate()?.time ?: System.currentTimeMillis())
                    put("updatedMs", item.updatedAt?.toDate()?.time ?: System.currentTimeMillis())
                }
            )
        }
        prefs.edit().putString(KEY_NOTES_JSON, arr.toString()).apply()
    }

    private fun parseNotes(raw: String): List<StudyNoteDoc> = runCatching {
        val arr = JSONArray(raw)
        (0 until arr.length()).map { idx ->
            val obj = arr.getJSONObject(idx)
            StudyNoteDoc(
                id = obj.optString("id", UUID.randomUUID().toString()),
                userId = "guest",
                category = obj.optString("category", "General"),
                title = obj.optString("title", ""),
                text = obj.optString("text", ""),
                createdAt = Timestamp(Date(obj.optLong("createdMs", System.currentTimeMillis()))),
                updatedAt = Timestamp(Date(obj.optLong("updatedMs", System.currentTimeMillis())))
            )
        }
    }.getOrDefault(emptyList())
}
