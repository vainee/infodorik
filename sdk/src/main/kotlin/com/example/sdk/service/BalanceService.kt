package com.example.sdk.service

import com.example.sdk.api.BalanceApi
import com.example.sdk.model.Balance

class BalanceService(private val api: BalanceApi) {

    suspend fun getBalance(): Balance = Balance(api.getBalance())
}
