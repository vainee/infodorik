package com.example.infodorik

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

private val seriesColors = listOf(
    Color(0xFF00BCD4), // teal
    Color(0xFF9C27B0), // purple
    Color(0xFFE91E63), // pink
    Color(0xFF795548), // brown
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DataUsageScreen(
    modifier: Modifier = Modifier,
    viewModel: DataUsageViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Column(modifier = modifier.fillMaxSize()) {
        MonthNavigator(
            month = state.month,
            hasNext = state.hasNextMonth,
            onPrev = viewModel::previousMonth,
            onNext = viewModel::nextMonth,
        )

        PullToRefreshBox(
            isRefreshing = state.isRefreshing,
            onRefresh = { viewModel.reload(forceRefresh = true) },
            modifier = Modifier.fillMaxWidth().weight(1f),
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
                    Button(onClick = viewModel::reload) { Text("Zkusit znovu") }
                }
            }

            state.series.isEmpty() -> Box(
                Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Text("Žádná data", style = MaterialTheme.typography.bodyMedium)
            }

            else -> Column(modifier = Modifier.fillMaxSize()) {
                val textMeasurer = rememberTextMeasurer()
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(start = 8.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
                ) {
                    drawDataUsageChart(
                        series = state.series,
                        month = state.month,
                        textMeasurer = textMeasurer,
                    )
                }
                // Legend
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    state.series.forEachIndexed { i, sim ->
                        val color = seriesColors[i % seriesColors.size]
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Canvas(modifier = Modifier.size(12.dp)) {
                                drawCircle(color = color, radius = size.minDimension / 2f)
                            }
                            Text(
                                text = buildString {
                                    append(sim.simNumber)
                                    val last = sim.points.lastOrNull()?.second ?: 0L
                                    append("  ${formatBytesShort(last)}")
                                    if (sim.limitBytes != null) append(" / ${formatBytesShort(sim.limitBytes)}")
                                },
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                }
            }
        }
        } // end PullToRefreshBox
    }
}

@Composable
private fun MonthNavigator(
    month: YearMonth,
    hasNext: Boolean,
    onPrev: () -> Unit,
    onNext: () -> Unit,
) {
    val formatter = DateTimeFormatter.ofPattern("LLLL yyyy", Locale.forLanguageTag("cs"))
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        IconButton(onClick = onPrev) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Předchozí měsíc")
        }
        Text(
            text = month.format(formatter).replaceFirstChar { it.uppercase() },
            style = MaterialTheme.typography.titleSmall,
        )
        IconButton(onClick = onNext, enabled = hasNext) {
            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Následující měsíc")
        }
    }
}

private fun DrawScope.drawDataUsageChart(
    series: List<SimUsageData>,
    month: YearMonth,
    textMeasurer: TextMeasurer,
) {
    val daysInMonth = month.lengthOfMonth()
    val allBytes = series.flatMap { it.points.map { p -> p.second } } +
            series.mapNotNull { it.limitBytes }
    val maxBytes = allBytes.maxOrNull()?.takeIf { it > 0L } ?: 1L

    val labelStyle = TextStyle(fontSize = 9.sp, color = Color.Gray)
    // Left axis label width
    val leftLabelWidth = textMeasurer.measure(formatBytesShort(maxBytes), labelStyle).size.width.toFloat() + 4.dp.toPx()
    val bottomLabelHeight = textMeasurer.measure("30", labelStyle).size.height.toFloat() + 4.dp.toPx()

    val chartLeft = leftLabelWidth
    val chartRight = size.width
    val chartTop = 4.dp.toPx()
    val chartBottom = size.height - bottomLabelHeight
    val chartWidth = chartRight - chartLeft
    val chartHeight = chartBottom - chartTop

    // Grid lines + Y axis labels (4 lines)
    val gridLines = 4
    for (i in 0..gridLines) {
        val fraction = i.toFloat() / gridLines
        val y = chartBottom - fraction * chartHeight
        val bytesAtLine = (maxBytes * fraction).toLong()
        drawLine(
            color = Color.LightGray,
            start = Offset(chartLeft, y),
            end = Offset(chartRight, y),
            strokeWidth = 0.5.dp.toPx(),
        )
        val label = textMeasurer.measure(formatBytesShort(bytesAtLine), labelStyle)
        drawText(
            textLayoutResult = label,
            topLeft = Offset(0f, y - label.size.height / 2f),
        )
    }

    // X axis day labels (every 5 days)
    for (day in 1..daysInMonth step 5) {
        val x = chartLeft + (day - 1).toFloat() / (daysInMonth - 1).coerceAtLeast(1) * chartWidth
        val label = textMeasurer.measure(day.toString(), labelStyle)
        drawText(
            textLayoutResult = label,
            topLeft = Offset(x - label.size.width / 2f, chartBottom + 4.dp.toPx()),
        )
    }

    // Series lines + limit lines
    val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8.dp.toPx(), 4.dp.toPx()))

    series.forEachIndexed { i, sim ->
        val color = seriesColors[i % seriesColors.size]
        val points = sim.points

        // Limit line (dashed)
        if (sim.limitBytes != null && sim.limitBytes > 0L) {
            val yLimit = chartBottom - (sim.limitBytes.toFloat() / maxBytes) * chartHeight
            drawLine(
                color = color.copy(alpha = 0.6f),
                start = Offset(chartLeft, yLimit),
                end = Offset(chartRight, yLimit),
                strokeWidth = 1.5.dp.toPx(),
                pathEffect = dashEffect,
            )
        }

        // Data line
        if (points.size >= 2) {
            for (j in 0 until points.size - 1) {
                val (day1, bytes1) = points[j]
                val (day2, bytes2) = points[j + 1]
                val x1 = chartLeft + (day1 - 1).toFloat() / (daysInMonth - 1).coerceAtLeast(1) * chartWidth
                val y1 = chartBottom - (bytes1.toFloat() / maxBytes) * chartHeight
                val x2 = chartLeft + (day2 - 1).toFloat() / (daysInMonth - 1).coerceAtLeast(1) * chartWidth
                val y2 = chartBottom - (bytes2.toFloat() / maxBytes) * chartHeight
                drawLine(
                    color = color,
                    start = Offset(x1, y1),
                    end = Offset(x2, y2),
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }
        } else if (points.size == 1) {
            val (day, bytes) = points[0]
            val x = chartLeft + (day - 1).toFloat() / (daysInMonth - 1).coerceAtLeast(1) * chartWidth
            val y = chartBottom - (bytes.toFloat() / maxBytes) * chartHeight
            drawCircle(color = color, radius = 3.dp.toPx(), center = Offset(x, y))
        }
    }
}

internal fun formatBytesShort(bytes: Long): String = when {
    bytes >= 1_073_741_824L -> "%.1fG".format(bytes / 1_073_741_824.0)
    bytes >= 1_048_576L -> "%.0fM".format(bytes / 1_048_576.0)
    bytes >= 1024L -> "%.0fK".format(bytes / 1024.0)
    else -> "${bytes}B"
}
