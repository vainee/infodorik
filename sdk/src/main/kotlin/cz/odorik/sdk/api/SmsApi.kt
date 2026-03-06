package cz.odorik.sdk.api

import cz.odorik.sdk.OdorikConfig
import io.ktor.client.*
import io.ktor.client.request.*
import io.ktor.client.request.forms.*
import io.ktor.client.statement.*
import io.ktor.http.*

class SmsApi(private val client: HttpClient, private val config: OdorikConfig) {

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
