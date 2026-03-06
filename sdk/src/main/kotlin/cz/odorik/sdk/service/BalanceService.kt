package cz.odorik.sdk.service

import cz.odorik.sdk.api.BalanceApi
import cz.odorik.sdk.model.Balance

class BalanceService(private val api: BalanceApi) {

    suspend fun getBalance(): Balance = Balance(api.getBalance())
}
