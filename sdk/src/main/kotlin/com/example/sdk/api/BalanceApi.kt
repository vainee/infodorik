package com.example.sdk.api

import com.example.sdk.OdorikConfig
import io.ktor.client.*
import io.ktor.client.request.*
import io.ktor.client.statement.*
import java.math.BigDecimal

class BalanceApi(private val client: HttpClient, private val config: OdorikConfig) {

    suspend fun getBalance(): BigDecimal {
        val response = client.get("${config.baseUrl}balance") {
            parameter("user", config.user)
            parameter("password", config.password)
        }
        return response.bodyAsText().trim().toBigDecimal()
    }
}
