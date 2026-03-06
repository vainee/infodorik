package cz.odorik.sdk.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.time.LocalDateTime

@Serializable
data class Call(
    val id: String,
    @SerialName("caller_number") val callerNumber: String,
    @SerialName("called_number") val calledNumber: String,
    val direction: CallDirection,
    @SerialName("date") val dateRaw: String,
    val duration: Int,
    @SerialName("ringing_duration") val ringingDuration: Int,
    val status: CallStatus,
    val price: Double,
    val line: String? = null,
)

enum class CallDirection {
    INCOMING, OUTGOING, REDIRECTED
}

enum class CallStatus {
    ANSWERED, MISSED, BUSY, FAILED
}
