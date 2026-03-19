package com.example.sdk.api

import com.example.sdk.OdorikConfig
import com.example.sdk.model.ActiveCall
import com.example.sdk.model.Call
import com.example.sdk.model.CallDirection
import com.example.sdk.model.CallStatistics
import com.example.sdk.model.CallStatisticsByDestination
import com.example.sdk.model.MissedCall
import io.ktor.client.*
import io.ktor.client.call.*
import io.ktor.client.request.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.serialization.Serializable
import java.time.LocalDate

private fun CallDirection.apiValue() = when (this) {
    CallDirection.INCOMING   -> "in"
    CallDirection.OUTGOING   -> "out"
    CallDirection.REDIRECTED -> "redirected"
}

@Serializable
private data class StatEntry(val count: Int = 0, val length: Int = 0, val price: Double = 0.0)

@Serializable
private data class StatisticsResponse(
    val incoming: StatEntry = StatEntry(),
    val outgoing: StatEntry = StatEntry(),
    val redirected: StatEntry = StatEntry(),
)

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
                parameter("from", from.toApiString())
                parameter("to", to.toApiString())
                direction?.let { parameter("direction", it.apiValue()) }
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
    ): List<CallStatistics> {
        val response = client.get("${config.baseUrl}call_statistics.json") {
            parameter("user", config.user)
            parameter("password", config.password)
            parameter("from", from.toApiString())
            parameter("to", to.toApiString())
        }
        val raw: StatisticsResponse = response.body()
        return listOf(
            CallStatistics("Příchozí",      raw.incoming.count,   raw.incoming.length,   raw.incoming.price),
            CallStatistics("Odchozí",       raw.outgoing.count,   raw.outgoing.length,   raw.outgoing.price),
            CallStatistics("Přesměrované",  raw.redirected.count, raw.redirected.length, raw.redirected.price),
        ).filter { it.count > 0 }
    }

    suspend fun getStatisticsByDestination(
        from: LocalDate,
        to: LocalDate,
    ): List<CallStatisticsByDestination> {
        val response = client.get("${config.baseUrl}call_statistics/by_destination.json") {
            parameter("user", config.user)
            parameter("password", config.password)
            parameter("from", from.toApiString())
            parameter("to", to.toApiString())
        }
        return response.body()
    }

    suspend fun getMissedCalls(from: LocalDate, to: LocalDate): List<MissedCall> {
        val response = client.get("${config.baseUrl}call_statistics/missed_calls.json") {
            parameter("user", config.user)
            parameter("password", config.password)
            parameter("from", from.toApiString())
            parameter("to", to.toApiString())
        }
        return response.body()
    }

    suspend fun getCallsPage(
        from: LocalDate,
        to: LocalDate,
        limit: Int = 30,
        offset: Int = 0,
    ): List<Call> {
        val response = client.get("${config.baseUrl}calls.json") {
            parameter("user", config.user)
            parameter("password", config.password)
            parameter("from", from.toApiString())
            parameter("to", to.toApiString())
            parameter("limit", limit)
            parameter("offset", offset)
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
