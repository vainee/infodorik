package com.example.infodorik

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.sdk.OdorikClient
import com.example.sdk.model.Call
import com.example.sdk.model.Sms
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import java.time.LocalDate
import java.time.ZoneId

private val J get() = AppCache.json

/** Processed lines/sims data ready for rendering — stored in cache. */
@Serializable
private data class LinesSimsCache(
    val lineNames: Map<Long, String>,
    val simLineIds: Set<Long>,
    val lineColorIndex: Map<Long, Int>,
)

data class CallsUiState(
    val items: List<CommunicationItem> = emptyList(),
    val lineNames: Map<Long, String> = emptyMap(),
    val simLineIds: Set<Long> = emptySet(),
    val lineColorIndex: Map<Long, Int> = emptyMap(),
    val selectedTypes: Set<ItemType> = ItemType.entries.toSet(),
    val selectedLineId: Long? = null,
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val isLoadingHistory: Boolean = false,
    val error: String? = null,
)

class CallsViewModel(app: Application) : AndroidViewModel(app) {

    private val cache = AppCache(app)
    private var client: OdorikClient? = null
    private var isFirstLoad = true

    private val _uiState = MutableStateFlow(CallsUiState())
    val uiState: StateFlow<CallsUiState> = _uiState.asStateFlow()

    init { load() }

    fun load(forceRefresh: Boolean = false) {
        viewModelScope.launch {
            val today = LocalDate.now()
            val from = today.minusMonths(3)
            val freshBoundary = today.minusDays(CacheConfig.FRESH_DAYS)

            // ── Step 1: show cached data IMMEDIATELY (no network) ─────────────
            val cachedCalls = cache.load("calls") { J.decodeFromString<List<Call>>(it) } ?: emptyList()
            val cachedSms = cache.load("sms") { J.decodeFromString<List<Sms>>(it) } ?: emptyList()
            val cachedLines = cache.load("calls_lines") { J.decodeFromString<LinesSimsCache>(it) }
            val hasCached = cachedCalls.isNotEmpty() || cachedSms.isNotEmpty()

            if (hasCached) {
                _uiState.value = buildState(
                    calls = cachedCalls,
                    smsList = cachedSms,
                    linesSims = cachedLines,
                    isLoading = false,
                    isRefreshing = true,
                )
            } else {
                _uiState.value = CallsUiState(isLoading = true)
            }

            // ── Step 2: decide whether to actually fetch ──────────────────────
            val firstLoad = isFirstLoad.also { isFirstLoad = false }
            val shouldFetch = firstLoad || forceRefresh || !cache.isFresh("calls")
            if (!shouldFetch) {
                _uiState.value = _uiState.value.copy(isRefreshing = false)
                return@launch
            }

            // ── Step 3: fetch lines/sims + fresh window from API ──────────────
            val c = getApplication<Application>().createOdorikClient().also {
                client?.close()
                client = it
            }
            try {
                val linesDeferred = async { c.lines.getLines() }
                val simCardsDeferred = async { c.simCards.getSimCards() }
                val freshCallsDeferred = async { c.calls.getCallsPage(freshBoundary, today, 500, 0) }
                val freshSmsDeferred = async {
                    runCatching { c.sms.getSms(freshBoundary, today) }.getOrElse { emptyList() }
                }

                val lines = linesDeferred.await()
                val simCards = simCardsDeferred.await()
                val freshCalls = freshCallsDeferred.await()
                val freshSms = freshSmsDeferred.await()

                val linesSims = LinesSimsCache(
                    lineNames = lines.associate { it.long("id") to it.str("name") },
                    simLineIds = simCards.map { it.long("line") }.toSet(),
                    lineColorIndex = lines
                        .sortedBy { it.long("id") }
                        .mapIndexed { i, l -> l.long("id") to i }
                        .toMap(),
                )

                val fromInstant = from.atStartOfDay(ZoneId.systemDefault()).toInstant()
                var mergedCalls = mergeCalls(cachedCalls, freshCalls)
                    .filter { it.date >= fromInstant }
                var mergedSms = mergeSms(cachedSms, freshSms)
                    .filter { it.date >= fromInstant }

                cache.save("calls", mergedCalls) { J.encodeToString(it) }
                cache.save("sms", mergedSms) { J.encodeToString(it) }
                cache.save("calls_lines", linesSims) { J.encodeToString(it) }

                // ── Step 4: check if old history is cached ────────────────────
                val historyFrom = cache.loadString("calls_history_from")
                    ?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
                val historyComplete = historyFrom != null && !historyFrom.isAfter(from)

                if (!historyComplete) {
                    _uiState.value = buildState(mergedCalls, mergedSms, linesSims,
                        isLoading = false, isRefreshing = false, isLoadingHistory = true)

                    val historyEnd = historyFrom?.minusDays(1) ?: freshBoundary.minusDays(1)
                    val historyCalls = runCatching {
                        c.calls.getCalls(from, historyEnd).toList()
                    }.getOrElse { emptyList() }
                    val historySms = runCatching {
                        c.sms.getSms(from, historyEnd)
                    }.getOrElse { emptyList() }

                    mergedCalls = mergeCalls(mergedCalls, historyCalls)
                    mergedSms = mergeSms(mergedSms, historySms)

                    cache.save("calls", mergedCalls) { J.encodeToString(it) }
                    cache.save("sms", mergedSms) { J.encodeToString(it) }
                    cache.saveString("calls_history_from", from.toString())
                }

                _uiState.value = buildState(mergedCalls, mergedSms, linesSims,
                    isLoading = false, isRefreshing = false, isLoadingHistory = false)

            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false, isRefreshing = false, isLoadingHistory = false,
                    error = e.message,
                )
            }
        }
    }

    fun toggleTypeFilter(type: ItemType) {
        val current = _uiState.value.selectedTypes
        val updated = if (type in current) {
            if (current.size > 1) current - type else current
        } else current + type
        _uiState.value = _uiState.value.copy(selectedTypes = updated)
    }

    fun setLineFilter(lineId: Long?) {
        _uiState.value = _uiState.value.copy(selectedLineId = lineId)
    }

    override fun onCleared() {
        super.onCleared()
        client?.close()
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private fun buildState(
        calls: List<Call>,
        smsList: List<Sms>,
        linesSims: LinesSimsCache?,
        isLoading: Boolean,
        isRefreshing: Boolean,
        isLoadingHistory: Boolean = false,
    ): CallsUiState {
        val items = (calls.map { CommunicationItem.CallEntry(it) } +
                smsList.map { CommunicationItem.SmsEntry(it) })
            .sortedByDescending { it.date }
        val cur = _uiState.value
        return CallsUiState(
            items = items,
            lineNames = linesSims?.lineNames ?: cur.lineNames,
            simLineIds = linesSims?.simLineIds ?: cur.simLineIds,
            lineColorIndex = linesSims?.lineColorIndex ?: cur.lineColorIndex,
            selectedTypes = cur.selectedTypes,
            selectedLineId = cur.selectedLineId,
            isLoading = isLoading,
            isRefreshing = isRefreshing,
            isLoadingHistory = isLoadingHistory,
        )
    }

    private fun mergeCalls(a: List<Call>, b: List<Call>) =
        (a.associateBy { it.id } + b.associateBy { it.id }).values.toList()

    private fun mergeSms(a: List<Sms>, b: List<Sms>) =
        (a.associateBy { it.id } + b.associateBy { it.id }).values.toList()
}
