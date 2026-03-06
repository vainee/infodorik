package cz.odorik.sdk.service

import cz.odorik.sdk.api.CallsApi
import cz.odorik.sdk.model.ActiveCall
import cz.odorik.sdk.model.Call
import cz.odorik.sdk.model.CallDirection
import cz.odorik.sdk.model.CallStatistics
import cz.odorik.sdk.model.CallStatisticsByDestination
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

class CallService(private val api: CallsApi) {

    fun getCalls(
        from: LocalDate,
        to: LocalDate,
        direction: CallDirection? = null,
        line: String? = null,
    ): Flow<Call> = api.getCalls(from, to, direction, line)

    suspend fun getStatistics(
        from: LocalDate,
        to: LocalDate,
        direction: CallDirection? = null,
    ): List<CallStatistics> = api.getStatistics(from, to, direction)

    suspend fun getStatisticsByDestination(
        from: LocalDate,
        to: LocalDate,
    ): List<CallStatisticsByDestination> = api.getStatisticsByDestination(from, to)

    suspend fun getMissedCalls(from: LocalDate, to: LocalDate): List<Call> =
        api.getMissedCalls(from, to)

    suspend fun getActiveCalls(): List<ActiveCall> = api.getActiveCalls()
}
