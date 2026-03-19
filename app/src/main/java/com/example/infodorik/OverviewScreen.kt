package com.example.infodorik

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.sdk.model.CallStatistics

// ── Chart ────────────────────────────────────────────────────────────────────

data class ChartEntry(
    val label: String,
    val value: Float,
    val formattedValue: String,
    val color: Color,
)

@Composable
fun HorizontalBarChart(entries: List<ChartEntry>, modifier: Modifier = Modifier) {
    val max = entries.maxOfOrNull { it.value }?.takeIf { it > 0f } ?: 1f
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        entries.forEach { entry ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = entry.label,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.width(96.dp),
                )
                Canvas(
                    modifier = Modifier
                        .weight(1f)
                        .height(20.dp),
                ) {
                    val barWidth = size.width * (entry.value / max)
                    if (barWidth > 0f) {
                        drawRoundRect(
                            color = entry.color,
                            size = Size(barWidth, size.height),
                            cornerRadius = CornerRadius(4.dp.toPx()),
                        )
                    }
                }
                Text(
                    text = entry.formattedValue,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.width(80.dp),
                    textAlign = TextAlign.End,
                )
            }
        }
    }
}

// ── Screen ───────────────────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OverviewScreen(modifier: Modifier = Modifier, viewModel: OverviewViewModel = viewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    PullToRefreshBox(
        isRefreshing = state.isRefreshing,
        onRefresh = { viewModel.load(forceRefresh = true) },
        modifier = modifier.fillMaxSize(),
    ) {
    when {
        state.isLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }

        state.error != null -> Box(
            Modifier.fillMaxSize().padding(16.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("Chyba: ${state.error}", style = MaterialTheme.typography.bodyMedium)
                Button(onClick = viewModel::load) { Text("Zkusit znovu") }
            }
        }

        else -> Column(
            modifier = modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Image(
                painter = painterResource(id = R.drawable.logo),
                contentDescription = "Infodorik logo",
                modifier = Modifier.size(96.dp),
            )
            Text(
                text = "infOdorik",
                style = MaterialTheme.typography.headlineSmall.copy(
                    letterSpacing = 4.sp,
                    fontWeight = FontWeight.Light,
                ),
                textAlign = TextAlign.Center,
            )

            // Balance card
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp).fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("Zůstatek", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        state.balance ?: "—",
                        style = MaterialTheme.typography.displaySmall,
                    )
                }
            }

            // Cost chart
            if (state.costStats.isNotEmpty()) {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            "Náklady tento měsíc",
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Spacer(Modifier.height(12.dp))
                        HorizontalBarChart(
                            entries = state.costStats.toCostChartEntries(),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            // Data usage chart
            if (state.dataUsageBySimNumber.isNotEmpty()) {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            "Mobilní data tento měsíc",
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Spacer(Modifier.height(12.dp))
                        HorizontalBarChart(
                            entries = state.dataUsageBySimNumber.toDataChartEntries(),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }
    } // end PullToRefreshBox
}

// ── Mappers ──────────────────────────────────────────────────────────────────

private val costColors = listOf(
    Color(0xFF2196F3), // blue - příchozí
    Color(0xFF4CAF50), // green - odchozí
    Color(0xFFFF9800), // orange - přesměrované
)

private val dataColors = listOf(
    Color(0xFF00BCD4), // teal
    Color(0xFF9C27B0), // purple
    Color(0xFFE91E63), // pink
    Color(0xFF795548), // brown
)

private fun List<CallStatistics>.toCostChartEntries(): List<ChartEntry> =
    mapIndexed { i, stat ->
        ChartEntry(
            label = stat.direction,
            value = stat.totalPrice.toFloat(),
            formattedValue = "%.2f Kč".format(stat.totalPrice),
            color = costColors[i % costColors.size],
        )
    }

private fun Map<String, Long>.toDataChartEntries(): List<ChartEntry> =
    entries.mapIndexed { i, (label, bytes) ->
        ChartEntry(
            label = label,
            value = bytes.toFloat(),
            formattedValue = formatBytes(bytes),
            color = dataColors[i % dataColors.size],
        )
    }

private fun formatBytes(bytes: Long): String = when {
    bytes >= 1_073_741_824L -> "%.1f GB".format(bytes / 1_073_741_824.0)
    bytes >= 1_048_576L -> "%.1f MB".format(bytes / 1_048_576.0)
    bytes >= 1024L -> "%.0f KB".format(bytes / 1024.0)
    else -> "$bytes B"
}
