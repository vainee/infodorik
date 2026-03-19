package com.example.sdk.service

import com.example.sdk.api.CallsApi
import com.example.sdk.model.ActiveCall
import com.example.sdk.model.Call
import com.example.sdk.model.CallDirection
import com.example.sdk.model.CallStatistics
import com.example.sdk.model.CallStatisticsByDestination
import com.example.sdk.model.MissedCall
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
    ): List<CallStatistics> = api.getStatistics(from, to)

    suspend fun getStatisticsByDestination(
        from: LocalDate,
        to: LocalDate,
    ): List<CallStatisticsByDestination> = api.getStatisticsByDestination(from, to)

    suspend fun getMissedCalls(from: LocalDate, to: LocalDate): List<MissedCall> =
        api.getMissedCalls(from, to)

    suspend fun getActiveCalls(): List<ActiveCall> = api.getActiveCalls()
}
