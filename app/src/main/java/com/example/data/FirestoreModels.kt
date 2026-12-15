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
    val email: String? = null,
    val eventName: String = DEFAULT_EVENT_NAME,
    val eventDateIso: String = DEFAULT_EVENT_DATE,
    val soundEnabled: Boolean = true,
    val defaultsSeeded: Boolean = false,
    val hijriDayOffset: Int = 0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    companion object {
        const val DEFAULT_DISPLAY_NAME = "Student"
        const val DEFAULT_EVENT_NAME = "Ramazan Countdown"
        const val DEFAULT_EVENT_DATE = "2027-02-08T00:00:00"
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
    val subject: String = SUBJECT_PHYSICS,
    val topic: String = "",
    val description: String = "",
    val photoPreset: String = "",
    val photoLocalPath: String = "",
    val videoLabel: String = "",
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
    @ServerTimestamp val createdAt: Timestamp? = null
)
