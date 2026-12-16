package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfileDoc(
    val userId: String = "",
    val displayName: String = DEFAULT_DISPLAY_NAME,
    val studyGoal: String = "",
    val studentClass: String = "",
    val studentAge: String = "",
    val targetExam: String = "",
    val subjects: String = DEFAULT_SUBJECTS,
    val email: String? = null,
    val eventName: String = DEFAULT_EVENT_NAME,
    val eventDateIso: String = DEFAULT_EVENT_DATE,
    val soundEnabled: Boolean = true,
    val defaultsSeeded: Boolean = false,
    val hijriDayOffset: Int = 0,
    val pyqAutoTagEnabled: Boolean = true,
    val pyqFocusRange: String = DEFAULT_PYQ_RANGE,
    val showStreakPublicly: Boolean = true,
    val showClassPublicly: Boolean = true,
    val notifyDoubtReplies: Boolean = true,
    val notifyDailyStreak: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    companion object {
        const val DEFAULT_DISPLAY_NAME = "Student"
        const val DEFAULT_EVENT_NAME = "Board Exam Countdown"
        const val DEFAULT_EVENT_DATE = "2027-02-08T00:00:00"
        const val DEFAULT_SUBJECTS = "Physics, Chemistry, Math, CS"
        const val DEFAULT_PYQ_RANGE = "Last 5 Yrs"

        val PYQ_RANGE_OPTIONS = listOf("Last 5 Yrs", "Last 10 Yrs", "Topic-Wise")
    }
}

@Keep
@IgnoreExtraProperties
data class CountdownEventDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val targetDateIso: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StudyCheckInDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val dateKey: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class NoteCategoryDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StudyNoteDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val category: String = "",
    val title: String = "",
    val text: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TodoTaskDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val dateKey: String = "",
    val title: String = "",
    val category: String = DEFAULT_CATEGORY,
    val priority: String = PRIORITY_MEDIUM,
    val reminderTime: String = "",
    val completed: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    companion object {
        const val PRIORITY_HIGH = "HIGH"
        const val PRIORITY_MEDIUM = "MEDIUM"
        const val PRIORITY_LOW = "LOW"
        const val DEFAULT_CATEGORY = "Physics"

        val DEFAULT_CATEGORIES = listOf("Physics", "Chemistry", "Revision", "Personal")
        val VALID_PRIORITIES = setOf(PRIORITY_HIGH, PRIORITY_MEDIUM, PRIORITY_LOW)
    }
}

@Keep
@IgnoreExtraProperties
data class DailyStudyGoalDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val completedDateKey: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StudyDoubtDoc(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorName: String = UserProfileDoc.DEFAULT_DISPLAY_NAME,
    val authorStreak: Int = 0,
    val authorClass: String = "",
    val subject: String = SUBJECT_PHYSICS,
    val topic: String = "",
    val description: String = "",
    val photoPreset: String = "",
    val photoLocalPath: String = "",
    val videoLabel: String = "",
    val upvoterIds: List<String> = emptyList(),
    val solved: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    companion object {
        const val SUBJECT_PHYSICS = "Physics"
        const val SUBJECT_CHEMISTRY = "Chemistry"
        const val SUBJECT_MATH = "Math"
        const val SUBJECT_CS = "CS"

        val SUBJECTS = listOf(SUBJECT_PHYSICS, SUBJECT_CHEMISTRY, SUBJECT_MATH, SUBJECT_CS)
        val DIAGRAM_PRESETS = listOf(
            "Free Body Diagram",
            "Organic Mechanism",
            "Coordinate Graph",
            "Circuit / Logic Flow"
        )
    }
}

@Keep
@IgnoreExtraProperties
data class DoubtSolutionDoc(
    @DocumentId val id: String = "",
    val doubtId: String = "",
    val authorId: String = "",
    val authorName: String = UserProfileDoc.DEFAULT_DISPLAY_NAME,
    val text: String = "",
    val photoLocalPath: String = "",
    val videoLabel: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StudyFolderDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StudyFileDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val folderName: String = DEFAULT_FOLDER,
    val title: String = "",
    val fileType: String = TYPE_LINK,
    val uriOrUrl: String = "",
    val localPath: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    companion object {
        const val DEFAULT_FOLDER = "General Material"
        const val TYPE_PDF = "PDF"
        const val TYPE_IMAGE = "IMAGE"
        const val TYPE_LINK = "LINK"
        const val TYPE_DOC = "DOC"

        val VALID_TYPES = setOf(TYPE_PDF, TYPE_IMAGE, TYPE_LINK, TYPE_DOC)
        val DEFAULT_FOLDERS = listOf("Physics Notes", "Formula Sheets", "Revision PDFs")
    }
}

@Keep
@IgnoreExtraProperties
data class ConnectPeerDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = UserProfileDoc.DEFAULT_DISPLAY_NAME,
    val studentClass: String = "",
    val targetExam: String = "",
    val streak: Int = 0,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DoubtRequestDoc(
    @DocumentId val id: String = "",
    val doubtId: String = "",
    val doubtSubject: String = StudyDoubtDoc.SUBJECT_PHYSICS,
    val doubtTopic: String = "",
    val doubtDescription: String = "",
    val senderId: String = "",
    val senderName: String = UserProfileDoc.DEFAULT_DISPLAY_NAME,
    val recipientId: String = "",
    val recipientName: String = UserProfileDoc.DEFAULT_DISPLAY_NAME,
    val note: String = "",
    val status: String = STATUS_PENDING,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    companion object {
        const val STATUS_PENDING = "PENDING"
        const val STATUS_ACCEPTED = "ACCEPTED"
        const val STATUS_DECLINED = "DECLINED"
        const val STATUS_SOLVED = "SOLVED"

        val VALID_STATUSES = setOf(STATUS_PENDING, STATUS_ACCEPTED, STATUS_DECLINED, STATUS_SOLVED)
    }
}

