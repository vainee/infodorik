package com.example.sdk.api

import com.example.sdk.OdorikConfig
import com.example.sdk.model.Sms
import io.ktor.client.*
import io.ktor.client.call.*
import io.ktor.client.request.*
import io.ktor.client.request.forms.*
import io.ktor.client.statement.*
import io.ktor.http.*
import java.time.LocalDate

class SmsApi(private val client: HttpClient, private val config: OdorikConfig) {

    suspend fun getSms(from: LocalDate, to: LocalDate): List<Sms> {
        val response = client.get("${config.baseUrl}sms.json") {
            parameter("user", config.user)
            parameter("password", config.password)
            parameter("from", from.toApiString())
            parameter("to", to.toApiString())
        }
        return response.body()
    }

    suspend fun sendSms(
        sender: String,
        recipient: String,
        message: String,
    ): String {
        val response = client.post("${config.baseUrl}sms") {
            setBody(FormDataContent(Parameters.build {
                append("user", config.user)
                append("password", config.password)
                append("sender", sender)
                append("recipient", recipient)
                append("message", message)
            }))
        }
        return response.bodyAsText().trim()
    }
}
