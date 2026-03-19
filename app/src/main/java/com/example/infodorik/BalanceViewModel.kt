package com.example.infodorik

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.sdk.OdorikClient
import com.example.sdk.OdorikConfig
import io.ktor.client.engine.okhttp.OkHttp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class BalanceViewModel(app: Application) : AndroidViewModel(app) {

    sealed interface UiState {
        data object Loading : UiState
        data class Success(val balance: String) : UiState
        data class Error(val message: String) : UiState
    }

    private val credentials = CredentialsStore(app)
    private var client: OdorikClient? = null

    private val _uiState = MutableStateFlow<UiState>(UiState.Loading)
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    init {
        loadBalance()
    }

    fun loadBalance() {
        _uiState.value = UiState.Loading
        viewModelScope.launch {
            try {
                val c = OdorikClient(
                    config = OdorikConfig(
                        user = credentials.user,
                        password = credentials.password,
                    ),
                    engine = OkHttp,
                ).also {
                    client?.close()
                    client = it
                }
                val balance = c.balance.getBalance()
                _uiState.value = UiState.Success("%.2f Kč".format(balance))
            } catch (e: Exception) {
                _uiState.value = UiState.Error(e.message ?: "Neznámá chyba")
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        client?.close()
    }
}
