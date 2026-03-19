package com.example.infodorik

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.sdk.OdorikClient
import com.example.sdk.model.Call
import com.example.sdk.model.CallDirection
import com.example.sdk.model.Sms
import com.example.sdk.model.SmsDirection
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth

private val J get() = AppCache.json

// ── Domain model ──────────────────────────────────────────────────────────────

enum class FinanceItemType(val label: String) {
    CALL("Hovor"),
    SMS("SMS"),
}

data class FinanceItem(
    val id: String,
    val date: Instant,
    val type: FinanceItemType,
    val isIncoming: Boolean,
    val isRedirected: Boolean,
    val description: String,  // formatted phone number or name
    val amount: Double,       // always > 0 (expense)
    val line: Long?,
)

// ── Cache model ────────────────────────────────────────────────────────────────

@Serializable
private data class FinanceMonthCache(
    val calls: List<Call>,
    val sms: List<Sms>,
    val lineNames: Map<Long, String>,
    val simLineIds: Set<Long>,
    val lineColorIndex: Map<Long, Int>,
)

// ── UI state ───────────────────────────────────────────────────────────────────

data class FinanceUiState(
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val month: YearMonth = YearMonth.now(),
    val allItems: List<FinanceItem> = emptyList(),
    val lineNames: Map<Long, String> = emptyMap(),
    val simLineIds: Set<Long> = emptySet(),
    val lineColorIndex: Map<Long, Int> = emptyMap(),
    val selectedLineId: Long? = null,
    val selectedTypes: Set<FinanceItemType> = FinanceItemType.entries.toSet(),
    val summarySheetVisible: Boolean = false,
    val hasNextMonth: Boolean = false,
    val error: String? = null,
) {
    val displayedItems: List<FinanceItem>
        get() = allItems.filter {
            (selectedLineId == null || it.line == selectedLineId) &&
            it.type in selectedTypes
        }

    val totalExpenses: Double get() = displayedItems.sumOf { it.amount }
}

// ── ViewModel ─────────────────────────────────────────────────────────────────

class FinanceViewModel(app: Application) : AndroidViewModel(app) {

    private val cache = AppCache(app)
    private var client: OdorikClient? = null
    private var isFirstLoad = true

    private val _uiState = MutableStateFlow(FinanceUiState())
    val uiState: StateFlow<FinanceUiState> = _uiState.asStateFlow()

    init { loadMonth(YearMonth.now()) }

    fun previousMonth() = loadMonth(_uiState.value.month.minusMonths(1))
    fun nextMonth() { if (_uiState.value.hasNextMonth) loadMonth(_uiState.value.month.plusMonths(1)) }
    fun reload(forceRefresh: Boolean = false) = loadMonth(_uiState.value.month, forceRefresh)
    fun setLineFilter(lineId: Long?) { _uiState.value = _uiState.value.copy(selectedLineId = lineId) }
    fun toggleTypeFilter(type: FinanceItemType) {
        val cur = _uiState.value.selectedTypes
        val next = if (type in cur) cur - type else cur + type
        if (next.isNotEmpty()) _uiState.value = _uiState.value.copy(selectedTypes = next)
    }
    fun showSummarySheet() { _uiState.value = _uiState.value.copy(summarySheetVisible = true) }
    fun hideSummarySheet() { _uiState.value = _uiState.value.copy(summarySheetVisible = false) }

    private fun cacheKey(month: YearMonth) = "finance_$month"

    private fun loadMonth(month: YearMonth, forceRefresh: Boolean = false) {
        viewModelScope.launch {
            val key = cacheKey(month)

            // ── Step 1: show cached data IMMEDIATELY ──────────────────────────
            val cached = cache.load(key) { J.decodeFromString<FinanceMonthCache>(it) }
            if (cached != null) {
                _uiState.value = buildState(
                    cached.calls, cached.sms,
                    cached.lineNames, cached.simLineIds, cached.lineColorIndex,
                    month = month, isLoading = false, isRefreshing = true,
                )
            } else {
                _uiState.value = _uiState.value.copy(
                    isLoading = true, isRefreshing = false, month = month, error = null,
                )
            }

            // ── Step 2: decide whether to fetch ───────────────────────────────
            val firstLoad = isFirstLoad.also { isFirstLoad = false }
            val isCurrentMonth = month == YearMonth.now()
            val needsFetch = when {
                forceRefresh -> true
                cached == null -> true
                !isCurrentMonth -> false   // past month with cache → never re-fetch
                else -> firstLoad || !cache.isFresh(key)
            }
            if (!needsFetch) {
                _uiState.value = _uiState.value.copy(isRefreshing = false)
                return@launch
            }

            // ── Step 3: fetch from API ─────────────────────────────────────────
            val c = getApplication<Application>().createOdorikClient().also {
                client?.close()
                client = it
            }
            try {
                val today = LocalDate.now()
                val from = month.atDay(1)
                val to = if (YearMonth.from(today) == month) today else month.atEndOfMonth()

                val linesDeferred = async { c.lines.getLines() }
                val simCardsDeferred = async { c.simCards.getSimCards() }
                val callsDeferred = async { c.calls.getCalls(from, to).toList() }
                val smsDeferred = async {
                    runCatching { c.sms.getSms(from, to) }.getOrElse { emptyList() }
                }

                val lines = linesDeferred.await()
                val simCards = simCardsDeferred.await()
                val calls = callsDeferred.await()
                val smsList = smsDeferred.await()

                val lineNames = lines.associate { it.long("id") to it.str("name") }
                val simLineIds = simCards.map { it.long("line") }.toSet()
                val lineColorIndex = lines
                    .sortedBy { it.long("id") }
                    .mapIndexed { i, l -> l.long("id") to i }
                    .toMap()

                cache.save(key, FinanceMonthCache(calls, smsList, lineNames, simLineIds, lineColorIndex)) {
                    J.encodeToString(it)
                }
                _uiState.value = buildState(
                    calls, smsList, lineNames, simLineIds, lineColorIndex,
                    month = month, isLoading = false, isRefreshing = false,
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

    // ── Private helpers ───────────────────────────────────────────────────────

    private fun buildState(
        calls: List<Call>,
        smsList: List<Sms>,
        lineNames: Map<Long, String>,
        simLineIds: Set<Long>,
        lineColorIndex: Map<Long, Int>,
        month: YearMonth,
        isLoading: Boolean,
        isRefreshing: Boolean,
    ): FinanceUiState {
        val items = buildList {
            calls.forEach { it.toFinanceItem()?.let(::add) }
            smsList.forEach { it.toFinanceItem()?.let(::add) }
        }.sortedByDescending { it.date }

        val cur = _uiState.value
        return FinanceUiState(
            isLoading = isLoading,
            isRefreshing = isRefreshing,
            month = month,
            allItems = items,
            lineNames = lineNames,
            simLineIds = simLineIds,
            lineColorIndex = lineColorIndex,
            selectedLineId = cur.selectedLineId,
            selectedTypes = cur.selectedTypes,
            summarySheetVisible = cur.summarySheetVisible,
            hasNextMonth = month < YearMonth.now(),
        )
    }
}

// ── Conversion: SDK model → FinanceItem ───────────────────────────────────────

private fun Call.toFinanceItem(): FinanceItem? {
    if (price <= 0.0) return null
    val number = when (direction) {
        CallDirection.INCOMING, CallDirection.REDIRECTED -> callerNumber
        CallDirection.OUTGOING -> calledNumber
    }.formatPhoneNumber()
    return FinanceItem(
        id = "c$id",
        date = date,
        type = FinanceItemType.CALL,
        isIncoming = direction == CallDirection.INCOMING,
        isRedirected = direction == CallDirection.REDIRECTED,
        description = destinationName.ifEmpty { number },
        amount = price,
        line = line,
    )
}

private fun Sms.toFinanceItem(): FinanceItem? {
    if (price <= 0.0) return null
    val number = when (direction) {
        SmsDirection.INCOMING -> sourceNumber
        SmsDirection.OUTGOING -> destinationNumber
    }.formatPhoneNumber().ifEmpty { "—" }
    return FinanceItem(
        id = "s$id",
        date = date,
        type = FinanceItemType.SMS,
        isIncoming = direction == SmsDirection.INCOMING,
        isRedirected = false,
        description = number,
        amount = price,
        line = line,
    )
}
