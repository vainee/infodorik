package com.example.sdk.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ActiveCall(
    val id: String,
    @SerialName("caller_number") val callerNumber: String,
    @SerialName("called_number") val calledNumber: String,
    val direction: CallDirection,
    @SerialName("start_date") val startDate: String,
    val duration: Int,
    val line: String? = null,
)
