package com.example.sdk.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.time.Instant

@Serializable
data class Sms(
    val id: Long,
    @SerialName("source_number") val sourceNumber: String = "",
    @SerialName("destination_number") val destinationNumber: String = "",
    val direction: SmsDirection = SmsDirection.OUTGOING,
    @Serializable(with = InstantSerializer::class) val date: Instant,
    val price: Double = 0.0,
    val line: Long? = null,
)

enum class SmsDirection {
    @SerialName("in") INCOMING,
    @SerialName("out") OUTGOING,
}
