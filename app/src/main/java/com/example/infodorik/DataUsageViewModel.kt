package com.example.infodorik

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.sdk.OdorikClient
import com.example.sdk.model.MobileDataUsage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

private val J get() = AppCache.json

// Serializable cache models (Pair<Int,Long> is not serializable)
@Serializable
private data class UsagePoint(val day: Int, val bytes: Long)

@Serializable
private data class SimUsageCache(
    val simNumber: String,
    val points: List<UsagePoint>,
    val limitBytes: Long? = null,
)

@Serializable
private data class DataUsageMonthCache(val series: List<SimUsageCache>)

data class SimUsageData(
    val simNumber: String,
    val points: List<Pair<Int, Long>>,
    val limitBytes: Long?,
)

data class DataUsageUiState(
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val month: YearMonth = YearMonth.now(),
    val series: List<SimUsageData> = emptyList(),
    val hasNextMonth: Boolean = false,
    val error: String? = null,
)

class DataUsageViewModel(app: Application) : AndroidViewModel(app) {

    private val cache = AppCache(app)
    private var client: OdorikClient? = null
    private var isFirstLoad = true

    private val _uiState = MutableStateFlow(DataUsageUiState())
    val uiState: StateFlow<DataUsageUiState> = _uiState.asStateFlow()

    init { loadMonth(YearMonth.now()) }

    fun previousMonth() = loadMonth(_uiState.value.month.minusMonths(1))

    fun nextMonth() {
        if (_uiState.value.hasNextMonth) loadMonth(_uiState.value.month.plusMonths(1))
    }

    fun reload(forceRefresh: Boolean = false) = loadMonth(_uiState.value.month, forceRefresh)

    private fun cacheKey(month: YearMonth) = "data_usage_$month"

    /** Past months are immutable — their cache never needs refreshing. */
    private fun isCurrentMonth(month: YearMonth) = month == YearMonth.now()

    private fun loadMonth(month: YearMonth, forceRefresh: Boolean = false) {
        viewModelScope.launch {
            val key = cacheKey(month)

            // ── Step 1: show cached data IMMEDIATELY ──────────────────────────
            val cached = cache.load(key) { J.decodeFromString<DataUsageMonthCache>(it) }
            if (cached != null) {
                _uiState.value = DataUsageUiState(
                    isLoading = false,
                    isRefreshing = true,
                    month = month,
                    series = cached.series.map { it.toModel() },
                    hasNextMonth = month < YearMonth.now(),
                )
            } else {
                _uiState.value = _uiState.value.copy(isLoading = true, month = month)
            }

            // ── Step 2: decide whether to fetch ───────────────────────────────
            val firstLoad = isFirstLoad.also { isFirstLoad = false }
            // Past months: only fetch if no cache exists
            val needFetch = when {
                forceRefresh -> true
                !isCurrentMonth(month) -> cached == null  // past month: only if no cache
                else -> firstLoad || !cache.isFresh(key)
            }
            if (!needFetch) {
                _uiState.value = _uiState.value.copy(isRefreshing = false)
                return@launch
            }

            // ── Step 3: fetch from API ─────────────────────────────────────────
            val c = getApplication<Application>().createOdorikClient().also {
                client?.close()
                client = it
            }
            try {
                val simCards = c.simCards.getSimCards()
                val lines = c.lines.getLines()
                val lineNamesById = lines.associate { it.long("id") to it.str("name") }

                val today = LocalDate.now()
                val from = month.atDay(1)
                val to = if (YearMonth.from(today) == month) today else month.atEndOfMonth()

                val dataSims = simCards.filter { it.bool("mobile_data") }
                if (dataSims.isEmpty()) throw Exception("Žádná SIM s mobile_data=true")

                val series = dataSims.mapNotNull { sim ->
                    val publicNumber = sim.str("phone_number").ifEmpty { return@mapNotNull null }
                    val lineName = lineNamesById[sim.long("line")]?.ifEmpty { null }
                    val label = lineName ?: publicNumber.formatPhoneNumber()
                    val limitBytes = parseDataLimit(sim.str("data_package"))
                    val usage = c.simCards.getMobileDataUsage(publicNumber, from, to)
                    SimUsageData(
                        simNumber = label,
                        points = usage.toDailyCumulative(month),
                        limitBytes = limitBytes,
                    )
                }

                val cacheData = DataUsageMonthCache(series.map { it.toCacheModel() })
                cache.save(key, cacheData) { J.encodeToString(it) }

                _uiState.value = DataUsageUiState(
                    isLoading = false, isRefreshing = false,
                    month = month,
                    series = series,
                    hasNextMonth = month < YearMonth.now(),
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

// ── Cache conversion ─────────────────────────────────────────────────────────

private fun SimUsageData.toCacheModel() = SimUsageCache(
    simNumber = simNumber,
    points = points.map { (d, b) -> UsagePoint(d, b) },
    limitBytes = limitBytes,
)

private fun SimUsageCache.toModel() = SimUsageData(
    simNumber = simNumber,
    points = points.map { it.day to it.bytes },
    limitBytes = limitBytes,
)

// ── Domain helpers ────────────────────────────────────────────────────────────

private fun parseDataLimit(pkg: String): Long? {
    if (pkg.isEmpty() || pkg == "none") return null
    val match = Regex("(\\d+(?:\\.\\d+)?)(MB|GB)", RegexOption.IGNORE_CASE).find(pkg)
        ?: return null
    val value = match.groupValues[1].toDoubleOrNull() ?: return null
    return when (match.groupValues[2].uppercase()) {
        "GB" -> (value * 1_073_741_824).toLong()
        "MB" -> (value * 1_048_576).toLong()
        else -> null
    }
}

private fun List<MobileDataUsage>.toDailyCumulative(month: YearMonth): List<Pair<Int, Long>> {
    val today = LocalDate.now()
    val endDay = if (YearMonth.from(today) == month) today.dayOfMonth else month.lengthOfMonth()

    val byDay = groupBy {
        try {
            LocalDate.parse(it.date).dayOfMonth
        } catch (_: Exception) {
            try {
                Instant.parse(it.date).atZone(ZoneId.systemDefault()).dayOfMonth
            } catch (_: Exception) { 0 }
        }
    }.filter { it.key in 1..endDay }
        .mapValues { (_, records) -> records.sumOf { it.bytesTotal } }

    var cumulative = 0L
    return (1..endDay).map { day ->
        cumulative += byDay[day] ?: 0L
        day to cumulative
    }
}
