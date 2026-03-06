package cz.odorik.sdk.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class CallStatistics(
    val direction: String,
    val count: Int,
    @SerialName("total_duration") val totalDuration: Int,
    @SerialName("total_price") val totalPrice: Double,
)

@Serializable
data class CallStatisticsByDestination(
    val destination: String,
    val count: Int,
    @SerialName("total_duration") val totalDuration: Int,
    @SerialName("total_price") val totalPrice: Double,
)
