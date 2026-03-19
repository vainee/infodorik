package com.example.infodorik

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.sdk.OdorikClient
import com.example.sdk.model.CallStatistics
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

private val J get() = AppCache.json

@Serializable
private data class OverviewCache(
    val balance: String,
    val costStats: List<CallStatistics>,
    val dataUsageBySimNumber: Map<String, Long>,
)

data class OverviewUiState(
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val balance: String? = null,
    val costStats: List<CallStatistics> = emptyList(),
    val dataUsageBySimNumber: Map<String, Long> = emptyMap(),
    val error: String? = null,
)

class OverviewViewModel(app: Application) : AndroidViewModel(app) {

    private val cache = AppCache(app)
    private var client: OdorikClient? = null
    private var isFirstLoad = true

    private val _uiState = MutableStateFlow(OverviewUiState())
    val uiState: StateFlow<OverviewUiState> = _uiState.asStateFlow()

    init { load() }

    fun load(forceRefresh: Boolean = false) {
        viewModelScope.launch {
            // ── Step 1: show cached data IMMEDIATELY ──────────────────────────
            val cached = cache.load("overview") { J.decodeFromString<OverviewCache>(it) }
            if (cached != null) {
                _uiState.value = OverviewUiState(
                    isLoading = false, isRefreshing = true,
                    balance = cached.balance,
                    costStats = cached.costStats,
                    dataUsageBySimNumber = cached.dataUsageBySimNumber,
                )
            } else {
                _uiState.value = OverviewUiState(isLoading = true)
            }

            // ── Step 2: decide whether to fetch ───────────────────────────────
            val firstLoad = isFirstLoad.also { isFirstLoad = false }
            val shouldFetch = firstLoad || forceRefresh || !cache.isFresh("overview")
            if (!shouldFetch) {
                _uiState.value = _uiState.value.copy(isRefreshing = false)
                return@launch
            }

            // ── Step 3: fetch from API ─────────────────────────────────────────
            val c = getApplication<Application>().createOdorikClient().also {
                client?.close()
                client = it
            }
            try {
                val today = java.time.LocalDate.now()
                val firstOfMonth = today.withDayOfMonth(1)

                val balanceDeferred = async { c.balance.getBalance() }
                val statsDeferred = async { c.calls.getStatistics(firstOfMonth, today) }
                val simCardsDeferred = async { c.simCards.getSimCards() }
                val linesDeferred = async { c.lines.getLines() }

                val balance = balanceDeferred.await()
                val stats = statsDeferred.await()
                val simCards = simCardsDeferred.await()
                val lineNamesById = linesDeferred.await().associate { it.long("id") to it.str("name") }

                val dataUsage = simCards
                    .filter { it.bool("mobile_data") }
                    .mapNotNull { sim ->
                        val phoneNumber = sim.str("phone_number").ifEmpty { return@mapNotNull null }
                        val lineName = lineNamesById[sim.long("line")]?.ifEmpty { null }
                        val label = lineName ?: phoneNumber.formatPhoneNumber()
                        val usage = runCatching {
                            c.simCards.getMobileDataUsage(phoneNumber, firstOfMonth, today)
                        }.getOrDefault(emptyList())
                        label to usage.sumOf { it.bytesTotal }
                    }.toMap()

                val balanceStr = "%.2f Kč".format(balance)
                cache.save("overview", OverviewCache(balanceStr, stats, dataUsage)) {
                    J.encodeToString(it)
                }

                _uiState.value = OverviewUiState(
                    isLoading = false, isRefreshing = false,
                    balance = balanceStr,
                    costStats = stats,
                    dataUsageBySimNumber = dataUsage,
                )
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false, isRefreshing = false, error = e.message,
                )
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        client?.close()
    }
}
