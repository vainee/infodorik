package com.example.infodorik

import com.example.sdk.model.Call
import com.example.sdk.model.Sms
import java.time.Instant

sealed class CommunicationItem {
    abstract val itemId: String
    abstract val date: Instant
    abstract val line: Long?

    data class CallEntry(val call: Call) : CommunicationItem() {
        override val itemId = "c${call.id}"
        override val date = call.date
        override val line = call.line
    }

    data class SmsEntry(val sms: Sms) : CommunicationItem() {
        override val itemId = "s${sms.id}"
        override val date = sms.date
        override val line = sms.line
    }
}

enum class ItemType(val label: String) {
    CALLS("Hovory"),
    SMS("SMS"),
}
