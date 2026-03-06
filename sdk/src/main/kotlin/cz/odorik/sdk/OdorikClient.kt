package cz.odorik.sdk

import cz.odorik.sdk.api.BalanceApi
import cz.odorik.sdk.api.CallsApi
import cz.odorik.sdk.api.SmsApi
import io.ktor.client.*
import io.ktor.client.engine.cio.*
import io.ktor.client.plugins.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.client.plugins.logging.*
import io.ktor.serialization.kotlinx.json.*

class OdorikClient(val config: OdorikConfig) : AutoCloseable {

    internal val httpClient: HttpClient = HttpClient(CIO) {
        install(ContentNegotiation) {
            json()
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
    val sms: SmsApi = SmsApi(httpClient, config)

    override fun close() {
        httpClient.close()
    }
}
