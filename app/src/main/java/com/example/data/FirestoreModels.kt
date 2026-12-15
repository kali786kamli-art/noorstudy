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
