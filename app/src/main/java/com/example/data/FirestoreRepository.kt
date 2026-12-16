package com.example.data

import android.content.Context
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import com.example.util.IndiaTime
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class FirestoreRepository(private val db: FirebaseFirestore) : NoorStudyDataSource {

    constructor(context: Context) : this(
        run {
            val appCtx = context.applicationContext
            val resId = appCtx.resources.getIdentifier(
                "firestore_database_id",
                "string",
                appCtx.packageName
            )
            val dbId = if (resId != 0) {
                runCatching { appCtx.getString(resId) }.getOrNull()?.trim().orEmpty()
            } else {
                ""
            }
            if (dbId.isNotEmpty()) {
                FirebaseFirestore.getInstance(dbId)
            } else {
                FirebaseFirestore.getInstance()
            }
        }
    )

    private val auth by lazy { Firebase.auth }

    companion object {
        val DEFAULT_CATEGORIES = listOf(
            "Ct 1 - Physics",
            "Ct 2 - Chemistry",
            "General"
        )

        val DEFAULT_COUNTDOWNS = listOf(
            "Final Board Exams" to "2027-03-01T09:00:00",
            "Exam" to "2026-12-21T09:00:00"
        )

        private val ISO_DATE_TIME_REGEX =
            Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}T[0-9]{2}:[0-9]{2}(:[0-9]{2})?$")
        private val DATE_KEY_REGEX = Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$")
    }

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    override fun observeProfile(uid: String): Flow<UserProfileDoc?> = flow {
        require(uid.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$uid"
        emitAll(
            userDoc(uid)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            UserProfileDoc::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else {
                        null
                    }
                }
                .catch { error ->
                    logIfActiveUser(uid, error, OperationType.GET, path)
                    throw error
                }
        )
    }

    override fun observeCountdowns(uid: String): Flow<List<CountdownEventDoc>> = flow {
        require(uid.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$uid/countdowns"
        emitAll(
            userDoc(uid).collection("countdowns")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CountdownEventDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    logIfActiveUser(uid, error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    override fun observeCheckInKeys(uid: String): Flow<Set<String>> = flow {
        require(uid.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$uid/checkIns"
        emitAll(
            userDoc(uid).collection("checkIns")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        StudyCheckInDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).mapNotNull { it.dateKey.takeIf { key -> key.isNotBlank() } }.toSet()
                }
                .catch { error ->
                    logIfActiveUser(uid, error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    override fun observeCategories(uid: String): Flow<List<NoteCategoryDoc>> = flow {
        require(uid.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$uid/categories"
        emitAll(
            userDoc(uid).collection("categories")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        NoteCategoryDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    logIfActiveUser(uid, error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    override fun observeNotes(uid: String): Flow<List<StudyNoteDoc>> = flow {
        require(uid.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$uid/notes"
        emitAll(
            userDoc(uid).collection("notes")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        StudyNoteDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    logIfActiveUser(uid, error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    override fun observeTodoTasks(uid: String): Flow<List<TodoTaskDoc>> = flow {
        require(uid.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$uid/todos"
        emitAll(
            userDoc(uid).collection("todos")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        TodoTaskDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    logIfActiveUser(uid, error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    override fun observeDailyStudyGoals(uid: String): Flow<List<DailyStudyGoalDoc>> = flow {
        require(uid.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$uid/studyGoals"
        emitAll(
            userDoc(uid).collection("studyGoals")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        DailyStudyGoalDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    logIfActiveUser(uid, error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    override fun observeDoubts(uid: String): Flow<List<StudyDoubtDoc>> = flow {
        require(uid.isNotBlank()) { "User ID must not be blank" }
        val path = "doubts"
        emitAll(
            db.collection("doubts")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        StudyDoubtDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    logIfActiveUser(uid, error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    override fun observeDoubtSolutions(uid: String): Flow<List<DoubtSolutionDoc>> = flow {
        require(uid.isNotBlank()) { "User ID must not be blank" }
        val path = "doubtSolutions"
        emitAll(
            db.collection("doubtSolutions")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        DoubtSolutionDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    logIfActiveUser(uid, error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    override fun observeStudyFolders(uid: String): Flow<List<StudyFolderDoc>> = flow {
        require(uid.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$uid/studyFolders"
        emitAll(
            userDoc(uid).collection("studyFolders")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        StudyFolderDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    logIfActiveUser(uid, error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    override fun observeStudyFiles(uid: String): Flow<List<StudyFileDoc>> = flow {
        require(uid.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$uid/studyFiles"
        emitAll(
            userDoc(uid).collection("studyFiles")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        StudyFileDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    logIfActiveUser(uid, error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    override fun observeConnectPeers(uid: String): Flow<List<ConnectPeerDoc>> = flow {
        require(uid.isNotBlank()) { "User ID must not be blank" }
        val path = "connectPeers"
        emitAll(
            db.collection("connectPeers")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ConnectPeerDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.displayName.lowercase(Locale.US) }
                }
                .catch { error ->
                    logIfActiveUser(uid, error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    override fun observeIncomingDoubtRequests(uid: String): Flow<List<DoubtRequestDoc>> = flow {
        require(uid.isNotBlank()) { "User ID must not be blank" }
        val path = "doubtRequests"
        emitAll(
            db.collection("doubtRequests")
                .whereEqualTo("recipientId", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        DoubtRequestDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    logIfActiveUser(uid, error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    override fun observeSentDoubtRequests(uid: String): Flow<List<DoubtRequestDoc>> = flow {
        require(uid.isNotBlank()) { "User ID must not be blank" }
        val path = "doubtRequests"
        emitAll(
            db.collection("doubtRequests")
                .whereEqualTo("senderId", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        DoubtRequestDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    logIfActiveUser(uid, error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    override suspend fun ensureUserInitialized(
        initialName: String?,
        initialEmail: String?
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid)
            docPath = ref.path
            val snapshot = ref.get().await()
            if (!snapshot.exists()) {
                val safeName = initialName?.trim()?.take(60)?.takeIf { it.isNotEmpty() }
                    ?: UserProfileDoc.DEFAULT_DISPLAY_NAME
                val safeEmail = initialEmail?.trim()?.take(120)?.takeIf { it.isNotEmpty() }
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "studyGoal" to "",
                    "studentClass" to "",
                    "studentAge" to "",
                    "targetExam" to "",
                    "subjects" to UserProfileDoc.DEFAULT_SUBJECTS,
                    "email" to safeEmail,
                    "eventName" to UserProfileDoc.DEFAULT_EVENT_NAME,
                    "eventDateIso" to UserProfileDoc.DEFAULT_EVENT_DATE,
                    "soundEnabled" to true,
                    "defaultsSeeded" to true,
                    "hijriDayOffset" to 0,
                    "pyqAutoTagEnabled" to true,
                    "pyqFocusRange" to UserProfileDoc.DEFAULT_PYQ_RANGE,
                    "showStreakPublicly" to true,
                    "showClassPublicly" to true,
                    "notifyDoubtReplies" to true,
                    "notifyDailyStreak" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }

                ref.set(payload).await()
                seedDefaultUserCollections(uid)
            }
            runCatching { syncPublicPeerDirectory(uid) }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    private suspend fun seedDefaultUserCollections(uid: String) {
        val batch = db.batch()
        DEFAULT_CATEGORIES.forEachIndexed { idx, catName ->
            val catRef = userDoc(uid).collection("categories").document("default_cat_$idx")
            batch.set(
                catRef,
                mapOf(
                    "userId" to uid,
                    "name" to catName,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
        }
        DEFAULT_COUNTDOWNS.forEachIndexed { idx, (name, iso) ->
            val evtRef = userDoc(uid).collection("countdowns").document("default_evt_$idx")
            batch.set(
                evtRef,
                mapOf(
                    "userId" to uid,
                    "name" to name,
                    "targetDateIso" to iso,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        }
        StudyFileDoc.DEFAULT_FOLDERS.forEachIndexed { idx, folderName ->
            val folderRef = userDoc(uid).collection("studyFolders").document("default_folder_$idx")
            batch.set(
                folderRef,
                mapOf(
                    "userId" to uid,
                    "name" to folderName,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
        }
        batch.commit().await()
    }

    override suspend fun updateMainCountdown(eventName: String?, dateIsoLocal: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val cleanIso = dateIsoLocal.trim()
            require(ISO_DATE_TIME_REGEX.matches(cleanIso)) { "Invalid date/time format" }
            val ref = userDoc(uid)
            docPath = ref.path
            val updates = mutableMapOf<String, Any>(
                "eventDateIso" to cleanIso,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val cleanName = eventName?.trim()?.take(80)
            if (!cleanName.isNullOrEmpty()) {
                updates["eventName"] = cleanName
            }
            ref.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun addCountdownEvent(name: String, targetDateIso: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/countdowns"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim().take(80)
            val cleanIso = targetDateIso.trim()
            require(cleanName.isNotEmpty()) { "Event name is required" }
            require(ISO_DATE_TIME_REGEX.matches(cleanIso)) { "Invalid target date/time format" }
            val ref = userDoc(uid).collection("countdowns").document()
            docPath = ref.path
            ref.set(
                mapOf(
                    "userId" to uid,
                    "name" to cleanName,
                    "targetDateIso" to cleanIso,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun deleteCountdownEvent(eventId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/countdowns/$eventId"
        return try {
            val uid = requireUserId()
            require(eventId.isNotBlank()) { "Countdown ID must not be blank" }
            val ref = userDoc(uid).collection("countdowns").document(eventId)
            docPath = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun recordStudyCheckIn(todayKey: String): Result<Boolean> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/checkIns/$todayKey"
        return try {
            val uid = requireUserId()
            require(DATE_KEY_REGEX.matches(todayKey)) { "Invalid date key" }
            val ref = userDoc(uid).collection("checkIns").document(todayKey)
            docPath = ref.path
            val existing = ref.get().await()
            if (existing.exists()) {
                return Result.success(false)
            }
            ref.set(
                mapOf(
                    "userId" to uid,
                    "dateKey" to todayKey,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            runCatching { syncPublicPeerDirectory(uid) }
            Result.success(true)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun toggleStudyCheckInDate(dateKey: String): Result<Boolean> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/checkIns/$dateKey"
        return try {
            val uid = requireUserId()
            require(DATE_KEY_REGEX.matches(dateKey)) { "Invalid date key" }
            val ref = userDoc(uid).collection("checkIns").document(dateKey)
            docPath = ref.path
            val existing = ref.get().await()
            if (existing.exists()) {
                ref.delete().await()
                runCatching { syncPublicPeerDirectory(uid) }
                Result.success(false)
            } else {
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "dateKey" to dateKey,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                runCatching { syncPublicPeerDirectory(uid) }
                Result.success(true)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun setSoundEnabled(enabled: Boolean): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid)
            docPath = ref.path
            ref.update(
                mapOf(
                    "soundEnabled" to enabled,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun setHijriDayOffset(offset: Int): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val clamped = offset.coerceIn(-1, 1)
            val ref = userDoc(uid)
            docPath = ref.path
            ref.update(
                mapOf(
                    "hijriDayOffset" to clamped,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun saveProfile(
        displayName: String,
        studentClass: String,
        studentAge: String,
        targetExam: String,
        subjects: String
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val safeName = displayName.trim().take(60).ifEmpty { UserProfileDoc.DEFAULT_DISPLAY_NAME }
            val safeClass = studentClass.trim().take(60)
            val safeAge = studentAge.trim().take(12)
            val safeExam = targetExam.trim().take(80)
            val safeSubjects = subjects.trim().take(200)
            val summaryGoal = listOf(safeClass, safeExam)
                .filter { it.isNotBlank() }
                .joinToString(" • ")
                .take(120)
            val ref = userDoc(uid)
            docPath = ref.path
            ref.update(
                mapOf(
                    "displayName" to safeName,
                    "studyGoal" to summaryGoal,
                    "studentClass" to safeClass,
                    "studentAge" to safeAge,
                    "targetExam" to safeExam,
                    "subjects" to safeSubjects,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            runCatching { syncPublicPeerDirectory(uid) }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun updateAppPreferences(
        pyqAutoTagEnabled: Boolean,
        pyqFocusRange: String,
        showStreakPublicly: Boolean,
        showClassPublicly: Boolean,
        notifyDoubtReplies: Boolean,
        notifyDailyStreak: Boolean
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val safeRange = pyqFocusRange.trim().take(40).ifEmpty { UserProfileDoc.DEFAULT_PYQ_RANGE }
            val ref = userDoc(uid)
            docPath = ref.path
            ref.update(
                mapOf(
                    "pyqAutoTagEnabled" to pyqAutoTagEnabled,
                    "pyqFocusRange" to safeRange,
                    "showStreakPublicly" to showStreakPublicly,
                    "showClassPublicly" to showClassPublicly,
                    "notifyDoubtReplies" to notifyDoubtReplies,
                    "notifyDailyStreak" to notifyDailyStreak,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            runCatching { syncPublicPeerDirectory(uid) }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun addCategory(rawName: String, existingNames: List<String>): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/categories"
        return try {
            val uid = requireUserId()
            val cleanName = rawName.trim().take(40)
            require(cleanName.isNotEmpty()) { "Category name cannot be empty" }
            if (existingNames.any { it.equals(cleanName, ignoreCase = true) }) {
                return Result.success(Unit)
            }
            val ref = userDoc(uid).collection("categories").document()
            docPath = ref.path
            ref.set(
                mapOf(
                    "userId" to uid,
                    "name" to cleanName,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun deleteCategory(categoryId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/categories/$categoryId"
        return try {
            val uid = requireUserId()
            require(categoryId.isNotBlank()) { "Category ID cannot be blank" }
            val ref = userDoc(uid).collection("categories").document(categoryId)
            docPath = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun saveNote(
        existingId: String?,
        category: String,
        rawTitle: String,
        rawText: String
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/notes"
        return try {
            val uid = requireUserId()
            val cleanCat = category.trim().take(40).ifEmpty { "General" }
            val cleanTitle = rawTitle.trim().take(100)
            val cleanText = rawText.trim().take(5000)
            require(cleanTitle.isNotEmpty() || cleanText.isNotEmpty()) {
                "Note title or text is required"
            }

            if (existingId.isNullOrBlank()) {
                val ref = userDoc(uid).collection("notes").document()
                docPath = ref.path
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "category" to cleanCat,
                        "title" to cleanTitle,
                        "text" to cleanText,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val ref = userDoc(uid).collection("notes").document(existingId)
                docPath = ref.path
                ref.update(
                    mapOf(
                        "category" to cleanCat,
                        "title" to cleanTitle,
                        "text" to cleanText,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(
                e,
                if (existingId.isNullOrBlank()) OperationType.CREATE else OperationType.UPDATE,
                docPath
            )
            Result.failure(e)
        }
    }

    override suspend fun deleteNote(noteId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/notes/$noteId"
        return try {
            val uid = requireUserId()
            require(noteId.isNotBlank()) { "Note ID cannot be blank" }
            val ref = userDoc(uid).collection("notes").document(noteId)
            docPath = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun saveTodoTask(
        existingId: String?,
        dateKey: String,
        rawTitle: String,
        category: String,
        priority: String,
        reminderTime: String,
        completed: Boolean
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/todos"
        return try {
            val uid = requireUserId()
            val cleanDateKey = dateKey.trim()
            val cleanTitle = rawTitle.trim().take(120)
            val cleanCategory = category.trim().take(40).ifEmpty { TodoTaskDoc.DEFAULT_CATEGORY }
            val cleanPriority = priority.trim().uppercase().takeIf { it in TodoTaskDoc.VALID_PRIORITIES }
                ?: TodoTaskDoc.PRIORITY_MEDIUM
            val cleanReminder = reminderTime.trim().take(20)
            require(DATE_KEY_REGEX.matches(cleanDateKey)) { "Invalid task date key" }
            require(cleanTitle.isNotEmpty()) { "Task title is required" }

            if (existingId.isNullOrBlank()) {
                val ref = userDoc(uid).collection("todos").document()
                docPath = ref.path
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "dateKey" to cleanDateKey,
                        "title" to cleanTitle,
                        "category" to cleanCategory,
                        "priority" to cleanPriority,
                        "reminderTime" to cleanReminder,
                        "completed" to completed,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val ref = userDoc(uid).collection("todos").document(existingId)
                docPath = ref.path
                ref.update(
                    mapOf(
                        "dateKey" to cleanDateKey,
                        "title" to cleanTitle,
                        "category" to cleanCategory,
                        "priority" to cleanPriority,
                        "reminderTime" to cleanReminder,
                        "completed" to completed,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(
                e,
                if (existingId.isNullOrBlank()) OperationType.CREATE else OperationType.UPDATE,
                docPath
            )
            Result.failure(e)
        }
    }

    override suspend fun setTodoTaskCompleted(taskId: String, completed: Boolean): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/todos/$taskId"
        return try {
            val uid = requireUserId()
            require(taskId.isNotBlank()) { "Task ID cannot be blank" }
            val ref = userDoc(uid).collection("todos").document(taskId)
            docPath = ref.path
            ref.update(
                mapOf(
                    "completed" to completed,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun deleteTodoTask(taskId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/todos/$taskId"
        return try {
            val uid = requireUserId()
            require(taskId.isNotBlank()) { "Task ID cannot be blank" }
            val ref = userDoc(uid).collection("todos").document(taskId)
            docPath = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun addDailyStudyGoal(rawTitle: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/studyGoals"
        return try {
            val uid = requireUserId()
            val cleanTitle = rawTitle.trim().take(100)
            require(cleanTitle.isNotEmpty()) { "Goal title is required" }
            val ref = userDoc(uid).collection("studyGoals").document()
            docPath = ref.path
            ref.set(
                mapOf(
                    "userId" to uid,
                    "title" to cleanTitle,
                    "completedDateKey" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun setDailyStudyGoalCompletedDate(
        goalId: String,
        completedDateKey: String
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/studyGoals/$goalId"
        return try {
            val uid = requireUserId()
            require(goalId.isNotBlank()) { "Goal ID cannot be blank" }
            val cleanKey = completedDateKey.trim()
            require(cleanKey.isEmpty() || DATE_KEY_REGEX.matches(cleanKey)) {
                "Invalid completed date key"
            }
            val ref = userDoc(uid).collection("studyGoals").document(goalId)
            docPath = ref.path
            ref.update(
                mapOf(
                    "completedDateKey" to cleanKey,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun deleteDailyStudyGoal(goalId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/studyGoals/$goalId"
        return try {
            val uid = requireUserId()
            require(goalId.isNotBlank()) { "Goal ID cannot be blank" }
            val ref = userDoc(uid).collection("studyGoals").document(goalId)
            docPath = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun addStudyFolder(rawName: String, existingNames: List<String>): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/studyFolders"
        return try {
            val uid = requireUserId()
            val cleanName = rawName.trim().take(40)
            require(cleanName.isNotEmpty()) { "Folder name cannot be empty" }
            if (existingNames.any { it.equals(cleanName, ignoreCase = true) }) {
                return Result.success(Unit)
            }
            val ref = userDoc(uid).collection("studyFolders").document()
            docPath = ref.path
            ref.set(
                mapOf(
                    "userId" to uid,
                    "name" to cleanName,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun deleteStudyFolder(folderId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/studyFolders/$folderId"
        return try {
            val uid = requireUserId()
            require(folderId.isNotBlank()) { "Folder ID cannot be blank" }
            val ref = userDoc(uid).collection("studyFolders").document(folderId)
            docPath = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun addStudyFile(
        folderName: String,
        rawTitle: String,
        fileType: String,
        uriOrUrl: String,
        localPath: String
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/studyFiles"
        return try {
            val uid = requireUserId()
            val cleanFolder = folderName.trim().take(40).ifEmpty { StudyFileDoc.DEFAULT_FOLDER }
            val cleanTitle = rawTitle.trim().take(120)
            require(cleanTitle.isNotEmpty()) { "File title cannot be empty" }
            val cleanType = fileType.trim().uppercase().takeIf { it in StudyFileDoc.VALID_TYPES }
                ?: StudyFileDoc.TYPE_DOC
            val cleanUri = uriOrUrl.trim().take(500)
            val cleanLocal = localPath.trim().take(300)
            val ref = userDoc(uid).collection("studyFiles").document()
            docPath = ref.path
            ref.set(
                mapOf(
                    "userId" to uid,
                    "folderName" to cleanFolder,
                    "title" to cleanTitle,
                    "fileType" to cleanType,
                    "uriOrUrl" to cleanUri,
                    "localPath" to cleanLocal,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun deleteStudyFile(fileId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/studyFiles/$fileId"
        return try {
            val uid = requireUserId()
            require(fileId.isNotBlank()) { "File ID cannot be blank" }
            val ref = userDoc(uid).collection("studyFiles").document(fileId)
            docPath = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun postDoubt(
        authorName: String,
        authorStreak: Int,
        authorClass: String,
        subject: String,
        topic: String,
        description: String,
        photoPreset: String,
        photoLocalPath: String,
        videoLabel: String
    ): Result<String> {
        var docPath = "doubts"
        return try {
            val uid = requireUserId()
            val cleanDesc = description.trim().take(2000)
            require(cleanDesc.isNotEmpty()) { "Please describe your doubt." }
            val safeSubject = subject.trim().takeIf { it in StudyDoubtDoc.SUBJECTS }
                ?: StudyDoubtDoc.SUBJECT_PHYSICS
            val safeTopic = topic.trim().take(100)
            val safeAuthor = authorName.trim().take(60).ifEmpty { UserProfileDoc.DEFAULT_DISPLAY_NAME }
            val safeStreak = authorStreak.coerceIn(-1, 10000)
            val safeClass = authorClass.trim().take(60)
            val safePreset = photoPreset.trim().take(60)
            val safePhotoPath = photoLocalPath.trim().take(300)
            val safeVideo = videoLabel.trim().take(120)

            val ref = db.collection("doubts").document()
            docPath = ref.path
            ref.set(
                mapOf(
                    "authorId" to uid,
                    "authorName" to safeAuthor,
                    "authorStreak" to safeStreak,
                    "authorClass" to safeClass,
                    "subject" to safeSubject,
                    "topic" to safeTopic,
                    "description" to cleanDesc,
                    "photoPreset" to safePreset,
                    "photoLocalPath" to safePhotoPath,
                    "videoLabel" to safeVideo,
                    "upvoterIds" to emptyList<String>(),
                    "solved" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun toggleDoubtUpvote(
        doubtId: String,
        currentUpvoterIds: List<String>
    ): Result<Unit> {
        var docPath = "doubts/$doubtId"
        return try {
            val uid = requireUserId()
            require(doubtId.isNotBlank()) { "Doubt ID cannot be blank" }
            val nextList = if (uid in currentUpvoterIds) {
                currentUpvoterIds.filterNot { it == uid }
            } else {
                (currentUpvoterIds + uid).distinct().take(500)
            }
            val ref = db.collection("doubts").document(doubtId)
            docPath = ref.path
            ref.update(
                mapOf(
                    "upvoterIds" to nextList,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun setDoubtSolved(doubtId: String, solved: Boolean): Result<Unit> {
        var docPath = "doubts/$doubtId"
        return try {
            requireUserId()
            require(doubtId.isNotBlank()) { "Doubt ID cannot be blank" }
            val ref = db.collection("doubts").document(doubtId)
            docPath = ref.path
            ref.update(
                mapOf(
                    "solved" to solved,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun deleteDoubt(doubtId: String): Result<Unit> {
        var docPath = "doubts/$doubtId"
        return try {
            requireUserId()
            require(doubtId.isNotBlank()) { "Doubt ID cannot be blank" }
            val ref = db.collection("doubts").document(doubtId)
            docPath = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun addDoubtSolution(
        doubtId: String,
        authorName: String,
        text: String,
        photoLocalPath: String,
        videoLabel: String
    ): Result<Unit> {
        var docPath = "doubtSolutions"
        return try {
            val uid = requireUserId()
            require(doubtId.isNotBlank()) { "Doubt ID cannot be blank" }
            val cleanText = text.trim().take(2000)
            require(cleanText.isNotEmpty()) { "Solution cannot be empty." }
            val safeAuthor = authorName.trim().take(60).ifEmpty { UserProfileDoc.DEFAULT_DISPLAY_NAME }
            val safePhoto = photoLocalPath.trim().take(300)
            val safeVideo = videoLabel.trim().take(120)
            val ref = db.collection("doubtSolutions").document()
            docPath = ref.path
            ref.set(
                mapOf(
                    "doubtId" to doubtId,
                    "authorId" to uid,
                    "authorName" to safeAuthor,
                    "text" to cleanText,
                    "photoLocalPath" to safePhoto,
                    "videoLabel" to safeVideo,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun deleteDoubtSolution(solutionId: String): Result<Unit> {
        var docPath = "doubtSolutions/$solutionId"
        return try {
            requireUserId()
            require(solutionId.isNotBlank()) { "Solution ID cannot be blank" }
            val ref = db.collection("doubtSolutions").document(solutionId)
            docPath = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun sendDoubtSolveRequest(
        doubt: StudyDoubtDoc,
        recipient: ConnectPeerDoc,
        senderName: String,
        note: String
    ): Result<Unit> {
        var docPath = "doubtRequests"
        return try {
            val uid = requireUserId()
            require(doubt.id.isNotBlank()) { "Doubt ID cannot be blank" }
            val recipientId = recipient.userId.ifBlank { recipient.id }
            require(recipientId.isNotBlank() && recipientId != uid) {
                "Choose another student to send a solve request."
            }
            val safeSubject = doubt.subject.trim().takeIf { it in StudyDoubtDoc.SUBJECTS }
                ?: StudyDoubtDoc.SUBJECT_PHYSICS
            val safeTopic = doubt.topic.trim().take(100)
            val safeDesc = doubt.description.trim().take(300).ifEmpty { "Study doubt" }
            val safeSenderName = senderName.trim().take(60).ifEmpty { UserProfileDoc.DEFAULT_DISPLAY_NAME }
            val safeRecipientName = recipient.displayName.trim().take(60).ifEmpty { UserProfileDoc.DEFAULT_DISPLAY_NAME }
            val safeNote = note.trim().take(200)

            val docId = "${doubt.id}_$recipientId"
            val ref = db.collection("doubtRequests").document(docId)
            docPath = ref.path
            ref.set(
                mapOf(
                    "doubtId" to doubt.id,
                    "doubtSubject" to safeSubject,
                    "doubtTopic" to safeTopic,
                    "doubtDescription" to safeDesc,
                    "senderId" to uid,
                    "senderName" to safeSenderName,
                    "recipientId" to recipientId,
                    "recipientName" to safeRecipientName,
                    "note" to safeNote,
                    "status" to DoubtRequestDoc.STATUS_PENDING,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun respondToDoubtRequest(requestId: String, status: String): Result<Unit> {
        var docPath = "doubtRequests/$requestId"
        return try {
            requireUserId()
            require(requestId.isNotBlank()) { "Request ID cannot be blank" }
            val normalized = status.trim().uppercase(Locale.US)
            require(normalized in DoubtRequestDoc.VALID_STATUSES) { "Invalid request status" }
            val ref = db.collection("doubtRequests").document(requestId)
            docPath = ref.path
            ref.update(
                mapOf(
                    "status" to normalized,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun deleteDoubtRequest(requestId: String): Result<Unit> {
        var docPath = "doubtRequests/$requestId"
        return try {
            requireUserId()
            require(requestId.isNotBlank()) { "Request ID cannot be blank" }
            val ref = db.collection("doubtRequests").document(requestId)
            docPath = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun resetUserData(): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid)
            docPath = ref.path

            val subCollections = listOf(
                "countdowns", "checkIns", "categories", "notes",
                "todos", "studyGoals", "studyFolders", "studyFiles"
            )
            for (sub in subCollections) {
                val docs = ref.collection(sub).get().await().documents
                if (docs.isNotEmpty()) {
                    val batch = db.batch()
                    docs.forEach { batch.delete(it.reference) }
                    batch.commit().await()
                }
            }

            ref.update(
                mapOf(
                    "studyGoal" to "",
                    "studentClass" to "",
                    "studentAge" to "",
                    "targetExam" to "",
                    "subjects" to UserProfileDoc.DEFAULT_SUBJECTS,
                    "eventName" to UserProfileDoc.DEFAULT_EVENT_NAME,
                    "eventDateIso" to UserProfileDoc.DEFAULT_EVENT_DATE,
                    "soundEnabled" to true,
                    "defaultsSeeded" to true,
                    "hijriDayOffset" to 0,
                    "pyqAutoTagEnabled" to true,
                    "pyqFocusRange" to UserProfileDoc.DEFAULT_PYQ_RANGE,
                    "showStreakPublicly" to true,
                    "showClassPublicly" to true,
                    "notifyDoubtReplies" to true,
                    "notifyDailyStreak" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            seedDefaultUserCollections(uid)
            runCatching { syncPublicPeerDirectory(uid) }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    private suspend fun syncPublicPeerDirectory(uid: String) {
        val profile = userDoc(uid).get().await().toObject(UserProfileDoc::class.java) ?: return
        val checkInKeys = userDoc(uid).collection("checkIns").get().await().documents
            .mapNotNull { it.getString("dateKey")?.takeIf { key -> key.isNotBlank() } }
            .toSet()

        val streak = if (profile.showStreakPublicly) {
            computeCurrentStreak(checkInKeys).coerceIn(0, 10000)
        } else {
            -1
        }
        val studentClass = if (profile.showClassPublicly) {
            profile.studentClass.trim().take(60)
        } else {
            ""
        }
        val targetExam = if (profile.showClassPublicly) {
            profile.targetExam.trim().take(80)
        } else {
            ""
        }
        val displayName = profile.displayName.trim().take(60)
            .ifEmpty { UserProfileDoc.DEFAULT_DISPLAY_NAME }

        db.collection("connectPeers").document(uid).set(
            mapOf(
                "userId" to uid,
                "displayName" to displayName,
                "studentClass" to studentClass,
                "targetExam" to targetExam,
                "streak" to streak,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    private fun computeCurrentStreak(checkInKeys: Set<String>): Int {
        if (checkInKeys.isEmpty()) return 0
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = IndiaTime.TIME_ZONE
        }
        val cursor = IndiaTime.nowCalendar().apply {
            set(Calendar.HOUR_OF_DAY, 12)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (sdf.format(cursor.time) !in checkInKeys) {
            cursor.add(Calendar.DAY_OF_YEAR, -1)
        }
        var streak = 0
        while (sdf.format(cursor.time) in checkInKeys) {
            streak++
            cursor.add(Calendar.DAY_OF_YEAR, -1)
        }
        return streak
    }

    private fun logIfActiveUser(
        uid: String,
        error: Throwable,
        operation: OperationType,
        path: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, operation, path)
        }
    }
}
