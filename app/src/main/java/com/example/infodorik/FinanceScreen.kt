package com.example.infodorik

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.CallMade
import androidx.compose.material.icons.automirrored.filled.CallReceived
import androidx.compose.material.icons.automirrored.filled.Message
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FinanceScreen(
    modifier: Modifier = Modifier,
    viewModel: FinanceViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    // Summary BottomSheet
    if (state.summarySheetVisible) {
        ModalBottomSheet(
            onDismissRequest = viewModel::hideSummarySheet,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        ) {
            FinanceSummarySheet(state)
        }
    }

    PullToRefreshBox(
        isRefreshing = state.isRefreshing,
        onRefresh = { viewModel.reload(forceRefresh = true) },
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
                    Button(onClick = { viewModel.reload(forceRefresh = true) }) { Text("Zkusit znovu") }
                }
            }

            else -> Column(modifier = Modifier.fillMaxSize()) {
                // Month navigator
                FinanceMonthNavigator(
                    month = state.month,
                    hasNextMonth = state.hasNextMonth,
                    onPrevious = viewModel::previousMonth,
                    onNext = viewModel::nextMonth,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                )

                // Type filter
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FinanceItemType.entries.forEach { type ->
                        FilterChip(
                            selected = type in state.selectedTypes,
                            onClick = { viewModel.toggleTypeFilter(type) },
                            label = { Text(type.label) },
                        )
                    }
                }

                // Line filter
                if (state.lineNames.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilterChip(
                            selected = state.selectedLineId == null,
                            onClick = { viewModel.setLineFilter(null) },
                            label = { Text("Vše") },
                        )
                        state.lineNames.entries
                            .sortedBy { it.value.ifEmpty { "Linka ${it.key}" } }
                            .forEach { (lineId, name) ->
                                FilterChip(
                                    selected = state.selectedLineId == lineId,
                                    onClick = { viewModel.setLineFilter(lineId) },
                                    label = { Text(name.ifEmpty { "Linka $lineId" }) },
                                )
                            }
                    }
                }

                // Transaction list
                if (state.displayedItems.isEmpty()) {
                    Box(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            "Žádné poplatky za toto období",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.outline,
                        )
                    }
                } else {
                    LazyColumn(modifier = Modifier.weight(1f)) {
                        items(state.displayedItems, key = { it.id }) { item ->
                            FinanceItemRow(
                                item = item,
                                lineName = state.lineNames[item.line]?.ifEmpty { null }
                                    ?: item.line?.let { "Linka $it" } ?: "Neznámá linka",
                                lineColor = lineColorPalette[
                                    (state.lineColorIndex[item.line] ?: 0) % lineColorPalette.size
                                ],
                            )
                            HorizontalDivider()
                        }
                    }
                }

                // Summary card (sticky bottom)
                if (state.allItems.isNotEmpty()) {
                    FinanceSummaryCard(
                        totalExpenses = state.totalExpenses,
                        itemCount = state.displayedItems.size,
                        onExpand = viewModel::showSummarySheet,
                    )
                }
            }
        }
    }
}

// ── Month navigator ───────────────────────────────────────────────────────────

private val monthFormatter = DateTimeFormatter.ofPattern("LLLL yyyy", Locale.forLanguageTag("cs"))

@Composable
private fun FinanceMonthNavigator(
    month: YearMonth,
    hasNextMonth: Boolean,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onPrevious) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Předchozí měsíc")
        }
        Text(
            month.format(monthFormatter).replaceFirstChar { it.uppercase() },
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.weight(1f),
            textAlign = TextAlign.Center,
        )
        IconButton(onClick = onNext, enabled = hasNextMonth) {
            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Další měsíc")
        }
    }
}

// ── Transaction row ───────────────────────────────────────────────────────────

@Composable
private fun FinanceItemRow(item: FinanceItem, lineName: String, lineColor: Color) {
    val (icon, tint) = remember(item.type, item.isIncoming, item.isRedirected) {
        itemVisuals(item.type, item.isIncoming, item.isRedirected)
    }

    ListItem(
        leadingContent = {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(tint.copy(alpha = 0.12f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
            }
        },
        headlineContent = {
            Text(item.description, maxLines = 1, overflow = TextOverflow.Ellipsis)
        },
        supportingContent = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .background(lineColor, CircleShape),
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    buildString {
                        append(lineName)
                        append(" · ")
                        append(item.type.label)
                        append(" · ")
                        append(formatFinanceDate(item.date))
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.outline,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        },
        trailingContent = {
            Text(
                "−%.2f Kč".format(item.amount),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
                fontWeight = FontWeight.Medium,
            )
        },
    )
}

// ── Summary card ──────────────────────────────────────────────────────────────

@Composable
private fun FinanceSummaryCard(
    totalExpenses: Double,
    itemCount: Int,
    onExpand: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
        ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp).fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "Výdaje ($itemCount položek)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outline,
                )
                Text(
                    "%.2f Kč".format(totalExpenses),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.error,
                    fontWeight = FontWeight.Bold,
                )
            }
            IconButton(onClick = onExpand) {
                Icon(
                    Icons.Filled.ExpandLess,
                    contentDescription = "Zobrazit přehled",
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

// ── Summary BottomSheet ───────────────────────────────────────────────────────

@Composable
private fun FinanceSummarySheet(state: FinanceUiState) {
    val breakdown = remember(state.displayedItems, state.lineNames) {
        computeBreakdown(state)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .padding(bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(0.dp),
    ) {
        Text(
            "Přehled výdajů · ${state.month.format(monthFormatter).replaceFirstChar { it.uppercase() }}",
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.padding(bottom = 16.dp),
        )

        breakdown.forEach { entry ->
            // Line header
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(10.dp).background(entry.lineColor, CircleShape))
                Spacer(Modifier.width(8.dp))
                Text(
                    entry.lineName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    "%.2f Kč".format(entry.lineTotal),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            // Per-type rows
            entry.types.forEach { (type, count, typeTotal) ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 26.dp, top = 2.dp, bottom = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val (icon, tint) = itemVisuals(type, isIncoming = false, isRedirected = false)
                    Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        type.label,
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        "${count}×",
                        color = MaterialTheme.colorScheme.outline,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(end = 12.dp),
                    )
                    Text(
                        "%.2f Kč".format(typeTotal),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }

            HorizontalDivider(modifier = Modifier.padding(top = 8.dp))
        }

        // Grand total
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "Celkem výdaje",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
            )
            Text(
                "%.2f Kč".format(state.totalExpenses),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}

// ── Breakdown computation ─────────────────────────────────────────────────────

private data class BreakdownTypeRow(
    val type: FinanceItemType,
    val count: Int,
    val total: Double,
)

private data class BreakdownEntry(
    val lineName: String,
    val lineColor: Color,
    val lineTotal: Double,
    val types: List<BreakdownTypeRow>,
)

private fun computeBreakdown(state: FinanceUiState): List<BreakdownEntry> =
    state.displayedItems
        .groupBy { it.line }
        .entries
        .sortedBy { (lineId, _) -> state.lineNames[lineId] ?: "\uFFFF" }
        .map { (lineId, lineItems) ->
            val byType = lineItems
                .groupBy { it.type }
                .entries
                .sortedBy { it.key.ordinal }
                .map { (type, typeItems) ->
                    BreakdownTypeRow(type, typeItems.size, typeItems.sumOf { it.amount })
                }
            BreakdownEntry(
                lineName = state.lineNames[lineId]?.ifEmpty { null }
                    ?: lineId?.let { "Linka $it" } ?: "Neznámá linka",
                lineColor = lineColorPalette[
                    (state.lineColorIndex[lineId] ?: 0) % lineColorPalette.size
                ],
                lineTotal = lineItems.sumOf { it.amount },
                types = byType,
            )
        }

// ── Helpers ───────────────────────────────────────────────────────────────────

private fun itemVisuals(
    type: FinanceItemType,
    isIncoming: Boolean,
    isRedirected: Boolean,
): Pair<ImageVector, Color> = when (type) {
    FinanceItemType.CALL -> when {
        isRedirected -> Icons.AutoMirrored.Filled.Redo         to Color(0xFFFB8C00)
        isIncoming   -> Icons.AutoMirrored.Filled.CallReceived to Color(0xFF43A047)
        else         -> Icons.AutoMirrored.Filled.CallMade     to Color(0xFF1E88E5)
    }
    FinanceItemType.SMS -> when {
        isIncoming -> Icons.AutoMirrored.Filled.Message to Color(0xFF00897B)
        else       -> Icons.AutoMirrored.Filled.Message to Color(0xFF9C27B0)
    }
}

private val financeDayFormatter  = DateTimeFormatter.ofPattern("d.M. HH:mm")
private val financeTodayFormatter = DateTimeFormatter.ofPattern("HH:mm")

private fun formatFinanceDate(instant: Instant): String {
    val zdt   = instant.atZone(ZoneId.systemDefault())
    val today = LocalDate.now()
    return if (zdt.toLocalDate() == today) zdt.format(financeTodayFormatter)
           else zdt.format(financeDayFormatter)
}
