package com.example.sdk.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class CallStatistics(
    val direction: String,
    val count: Int,
    val totalDuration: Int,
    val totalPrice: Double,
)

@Serializable
data class CallStatisticsByDestination(
    val destination: String,
    val count: Int,
    @SerialName("length") val totalDuration: Int,
    @SerialName("price") val totalPrice: Double,
)

@Serializable
data class MissedCall(
    @SerialName("destination_number") val callerNumber: String,
    val count: Int,
)
