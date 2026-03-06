package cz.odorik.sdk.api

import cz.odorik.sdk.OdorikConfig
import cz.odorik.sdk.model.ActiveCall
import cz.odorik.sdk.model.Call
import cz.odorik.sdk.model.CallDirection
import cz.odorik.sdk.model.CallStatistics
import cz.odorik.sdk.model.CallStatisticsByDestination
import io.ktor.client.*
import io.ktor.client.call.*
import io.ktor.client.request.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private val DATE_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd")

class CallsApi(private val client: HttpClient, private val config: OdorikConfig) {

    fun getCalls(
        from: LocalDate,
        to: LocalDate,
        direction: CallDirection? = null,
        line: String? = null,
        pageSize: Int = 2000,
    ): Flow<Call> = flow {
        var offset = 0
        while (true) {
            val response = client.get("${config.baseUrl}calls.json") {
                parameter("user", config.user)
                parameter("password", config.password)
                parameter("date_from", from.format(DATE_FORMAT))
                parameter("date_to", to.format(DATE_FORMAT))
                direction?.let { parameter("direction", it.name.lowercase()) }
                line?.let { parameter("line", it) }
                parameter("limit", pageSize)
                parameter("offset", offset)
            }
            val page: List<Call> = response.body()
            page.forEach { emit(it) }
            if (page.size < pageSize) break
            offset += pageSize
        }
    }

    suspend fun getStatistics(
        from: LocalDate,
        to: LocalDate,
        direction: CallDirection? = null,
    ): List<CallStatistics> {
        val response = client.get("${config.baseUrl}call_statistics.json") {
            parameter("user", config.user)
            parameter("password", config.password)
            parameter("date_from", from.format(DATE_FORMAT))
            parameter("date_to", to.format(DATE_FORMAT))
            direction?.let { parameter("direction", it.name.lowercase()) }
        }
        return response.body()
    }

    suspend fun getStatisticsByDestination(
        from: LocalDate,
        to: LocalDate,
    ): List<CallStatisticsByDestination> {
        val response = client.get("${config.baseUrl}call_statistics/by_destination.json") {
            parameter("user", config.user)
            parameter("password", config.password)
            parameter("date_from", from.format(DATE_FORMAT))
            parameter("date_to", to.format(DATE_FORMAT))
        }
        return response.body()
    }

    suspend fun getMissedCalls(from: LocalDate, to: LocalDate): List<Call> {
        val response = client.get("${config.baseUrl}call_statistics/missed_calls.json") {
            parameter("user", config.user)
            parameter("password", config.password)
            parameter("date_from", from.format(DATE_FORMAT))
            parameter("date_to", to.format(DATE_FORMAT))
        }
        return response.body()
    }

    suspend fun getActiveCalls(): List<ActiveCall> {
        val response = client.get("${config.baseUrl}active_calls.json") {
            parameter("user", config.user)
            parameter("password", config.password)
        }
        return response.body()
    }
}
