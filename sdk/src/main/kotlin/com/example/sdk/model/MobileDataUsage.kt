package com.example.sdk.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class MobileDataUsage(
    val date: String,
    @SerialName("bytes_total") val bytesTotal: Long,
    @SerialName("bytes_down") val bytesDown: Long = 0L,
    @SerialName("bytes_up") val bytesUp: Long = 0L,
)
