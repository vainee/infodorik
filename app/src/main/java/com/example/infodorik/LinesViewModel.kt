package com.example.infodorik

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.sdk.OdorikClient
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

private val J get() = AppCache.json

@Serializable
private data class LinesCache(
    val lines: List<JsonObject>,
    val simCards: List<JsonObject>,
)

data class LinesUiState(
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val lines: List<JsonObject> = emptyList(),
    val simCards: List<JsonObject> = emptyList(),
    val error: String? = null,
)

class LinesViewModel(app: Application) : AndroidViewModel(app) {

    private val cache = AppCache(app)
    private var client: OdorikClient? = null
    private var isFirstLoad = true

    private val _uiState = MutableStateFlow(LinesUiState())
    val uiState: StateFlow<LinesUiState> = _uiState.asStateFlow()

    init { load() }

    fun load(forceRefresh: Boolean = false) {
        viewModelScope.launch {
            // ── Step 1: show cached data IMMEDIATELY ──────────────────────────
            val cached = cache.load("lines_screen") { J.decodeFromString<LinesCache>(it) }
            if (cached != null) {
                _uiState.value = LinesUiState(
                    isLoading = false, isRefreshing = true,
                    lines = cached.lines,
                    simCards = cached.simCards,
                )
            } else {
                _uiState.value = LinesUiState(isLoading = true)
            }

            // ── Step 2: decide whether to fetch ───────────────────────────────
            val firstLoad = isFirstLoad.also { isFirstLoad = false }
            val shouldFetch = firstLoad || forceRefresh || !cache.isFresh("lines_screen")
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
                val linesDeferred = async { c.lines.getLines() }
                val simCardsDeferred = async { c.simCards.getSimCards() }
                val lines = linesDeferred.await()
                val simCards = simCardsDeferred.await()

                cache.save("lines_screen", LinesCache(lines, simCards)) { J.encodeToString(it) }

                _uiState.value = LinesUiState(
                    isLoading = false, isRefreshing = false,
                    lines = lines,
                    simCards = simCards,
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
