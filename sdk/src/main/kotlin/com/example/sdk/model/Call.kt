package com.example.sdk.model

import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import java.time.Instant

object InstantSerializer : KSerializer<Instant> {
    override val descriptor = PrimitiveSerialDescriptor("Instant", PrimitiveKind.STRING)
    override fun serialize(encoder: Encoder, value: Instant) = encoder.encodeString(value.toString())
    override fun deserialize(decoder: Decoder): Instant = Instant.parse(decoder.decodeString())
}

@Serializable
data class Call(
    val id: Long,
    @SerialName("redirection_parent_id") val redirectionParentId: Long? = null,
    @SerialName("source_number") val callerNumber: String,
    @SerialName("destination_number") val calledNumber: String,
    @SerialName("destination_name") val destinationName: String,
    val direction: CallDirection,
    @Serializable(with = InstantSerializer::class) val date: Instant,
    @SerialName("length") val duration: Int,
    @SerialName("ringing_length") val ringingDuration: Int,
    val status: CallStatus,
    val price: Double,
    @SerialName("price_per_minute") val pricePerMinute: Double,
    @SerialName("balance_after") val balanceAfter: Double,
    val line: Long? = null,
    val recording: String? = null,
    @SerialName("active_call_id") val activeCallId: Long? = null,
)

enum class CallDirection {
    @SerialName("in") INCOMING,
    @SerialName("out") OUTGOING,
    @SerialName("redirected") REDIRECTED
}

enum class CallStatus {
    @SerialName("answered") ANSWERED,
    @SerialName("missed") MISSED,
    @SerialName("busy") BUSY,
    @SerialName("failed") FAILED
}
