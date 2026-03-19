package com.example.sdk.api

import com.example.sdk.OdorikConfig
import io.ktor.client.*
import io.ktor.client.call.*
import io.ktor.client.request.*
import kotlinx.serialization.json.JsonObject

class LinesApi(private val client: HttpClient, private val config: OdorikConfig) {

    suspend fun getLines(): List<JsonObject> {
        val response = client.get("${config.baseUrl}lines.json") {
            parameter("user", config.user)
            parameter("password", config.password)
        }
        return response.body()
    }
}
