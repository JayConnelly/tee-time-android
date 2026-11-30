package com.jayconnelly.teetime.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class Health(
    val ok: Boolean,
    val version: String,
)

@Serializable
data class ApiError(
    val error: String,
)

@Serializable
data class Lane(
    val race: String,
    val person: String,
    val scheduled: Boolean,
    @SerialName("course_key") val courseKey: String? = null,
    @SerialName("course_label") val courseLabel: String? = null,
    @SerialName("play_date") val playDate: String? = null,
    @SerialName("play_time") val playTime: String? = null,
    @SerialName("play_date_display") val playDateDisplay: String? = null,
    @SerialName("play_time_display") val playTimeDisplay: String? = null,
    @SerialName("multi_grab") val multiGrab: Boolean = false,
    @SerialName("sweep_display") val sweepDisplay: String? = null,
    @SerialName("credentials_ok") val credentialsOk: Boolean = true,
    val error: String? = null,
)

@Serializable
data class Status(
    @SerialName("any_scheduled") val anyScheduled: Boolean,
    val lanes: List<Lane> = emptyList(),
)

@Serializable
data class Preview(
    val action: String,
    @SerialName("days_out") val daysOut: Int,
    val summary: String,
)

@Serializable
data class BookLane(
    val race: String,
    val course: String,
    val date: String,
    val time: String,
    @SerialName("multi_grab") val multiGrab: Boolean = false,
)

@Serializable
data class BookRequest(
    val confirm: Boolean,
    val lanes: List<BookLane>,
)

@Serializable
data class BookResult(
    val executed: Boolean,
    val action: String,
    @SerialName("days_out") val daysOut: Int? = null,
    val summary: String,
    val message: String? = null,
)

@Serializable
data class CancelRequest(
    val race: String? = null,
)

@Serializable
data class CancelResult(
    val summary: String,
)

@Serializable
data class TeeTime(
    val id: String,
    val race: String,
    val person: String,
    @SerialName("course_key") val courseKey: String,
    @SerialName("course_label") val courseLabel: String,
    @SerialName("play_date") val playDate: String,
    @SerialName("play_time") val playTime: String,
    @SerialName("play_date_display") val playDateDisplay: String? = null,
    @SerialName("play_time_display") val playTimeDisplay: String? = null,
    @SerialName("multi_grab") val multiGrab: Boolean = false,
    val source: String,
    val status: String,
) {
    fun spokenLine(): String {
        val whenLabel = listOfNotNull(playDateDisplay, playTimeDisplay)
            .ifEmpty { listOf(playDate, playTime) }
            .joinToString(" at ")
        val grab = if (multiGrab) ", two times in a row" else ""
        val kind = if (source == "portal") "booked" else "scheduled"
        return "$person is $kind on $courseLabel, $whenLabel$grab."
    }
}

@Serializable
data class TeeTimeSnapshot(
    @SerialName("fetched_at") val fetchedAt: String,
    @SerialName("portal_checked_at") val portalCheckedAt: String? = null,
    @SerialName("portal_available") val portalAvailable: Boolean = false,
    @SerialName("portal_note") val portalNote: String? = null,
    @SerialName("tee_times") val teeTimes: List<TeeTime> = emptyList(),
) {
    fun spoken(): String {
        if (teeTimes.isEmpty()) {
            val note = portalNote?.let { " $it" }.orEmpty()
            return "I don't have any tee times saved on this phone.$note"
        }
        val lines = teeTimes.joinToString(" ") { it.spokenLine() }
        val checked = if (portalAvailable && portalCheckedAt != null) {
            "I checked the club page at $portalCheckedAt."
        } else {
            "This is the copy saved at $fetchedAt."
        }
        return "$lines $checked"
    }
}
