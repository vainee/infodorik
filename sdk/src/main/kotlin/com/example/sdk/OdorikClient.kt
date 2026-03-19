package com.example.sdk

import com.example.sdk.api.BalanceApi
import com.example.sdk.api.CallsApi
import com.example.sdk.api.LinesApi
import com.example.sdk.api.SimCardsApi
import com.example.sdk.api.SmsApi
import io.ktor.client.*
import io.ktor.client.engine.*
import io.ktor.client.engine.cio.*
import io.ktor.client.plugins.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.client.plugins.logging.*
import io.ktor.serialization.kotlinx.json.*
import kotlinx.serialization.json.Json

class OdorikClient(
    val config: OdorikConfig,
    engine: HttpClientEngineFactory<*> = CIO,
) : AutoCloseable {

    internal val httpClient: HttpClient = HttpClient(engine) {
        install(ContentNegotiation) {
            json(Json { ignoreUnknownKeys = true })
        }
        install(Logging) {
            level = LogLevel.NONE
        }
        defaultRequest {
            url(config.baseUrl)
        }
    }

    val balance: BalanceApi = BalanceApi(httpClient, config)
    val calls: CallsApi = CallsApi(httpClient, config)
    val lines: LinesApi = LinesApi(httpClient, config)
    val simCards: SimCardsApi = SimCardsApi(httpClient, config)
    val sms: SmsApi = SmsApi(httpClient, config)

    override fun close() {
        httpClient.close()
    }
}
