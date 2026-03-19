package com.example.sdk.api

import com.example.sdk.OdorikConfig
import com.example.sdk.model.MobileDataUsage
import io.ktor.client.*
import io.ktor.client.call.*
import io.ktor.client.request.*
import kotlinx.serialization.json.JsonObject
import java.time.LocalDate

class SimCardsApi(private val client: HttpClient, private val config: OdorikConfig) {

    suspend fun getSimCards(): List<JsonObject> {
        val response = client.get("${config.baseUrl}sim_cards.json") {
            parameter("user", config.user)
            parameter("password", config.password)
        }
        return response.body()
    }

    suspend fun getMobileDataUsage(
        simNumber: String,
        from: LocalDate,
        to: LocalDate,
    ): List<MobileDataUsage> {
        val response = client.get("${config.baseUrl}sim_cards/$simNumber/mobile_data.json") {
            parameter("user", config.user)
            parameter("password", config.password)
            parameter("from", from.toApiString())
            parameter("to", to.toApiString())
        }
        return response.body()
    }
}
