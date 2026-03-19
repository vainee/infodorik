package com.example.infodorik

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CallMade
import androidx.compose.material.icons.automirrored.filled.CallMissed
import androidx.compose.material.icons.automirrored.filled.CallReceived
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Message
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.sdk.model.CallDirection
import com.example.sdk.model.CallStatus
import com.example.sdk.model.SmsDirection
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

// Palette shared for line colors
internal val lineColorPalette = listOf(
    Color(0xFF2196F3), // blue
    Color(0xFF4CAF50), // green
    Color(0xFFFF9800), // orange
    Color(0xFF9C27B0), // purple
    Color(0xFFE91E63), // pink
    Color(0xFF00BCD4), // teal
    Color(0xFFFF5722), // deep orange
    Color(0xFF607D8B), // blue-grey
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CallsScreen(
    modifier: Modifier = Modifier,
    onItemClick: (String) -> Unit = {},
    viewModel: CallsViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    val displayedItems = remember(state.items, state.selectedTypes, state.selectedLineId) {
        state.items.filter { item ->
            val typeMatch = when (item) {
                is CommunicationItem.CallEntry -> ItemType.CALLS in state.selectedTypes
                is CommunicationItem.SmsEntry  -> ItemType.SMS in state.selectedTypes
            }
            val lineMatch = state.selectedLineId == null || item.line == state.selectedLineId
            typeMatch && lineMatch
        }
    }

    PullToRefreshBox(
        isRefreshing = state.isRefreshing,
        onRefresh = viewModel::load,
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

            else -> Column(modifier = Modifier.fillMaxSize()) {
                // History loading indicator
                if (state.isLoadingHistory) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
                // Type filter (multi-select)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ItemType.entries.forEach { type ->
                        FilterChip(
                            selected = type in state.selectedTypes,
                            onClick = { viewModel.toggleTypeFilter(type) },
                            label = { Text(type.label) },
                        )
                    }
                }
                // Line filter (single-select)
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
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(displayedItems, key = { it.itemId }) { item ->
                        when (item) {
                            is CommunicationItem.CallEntry -> CallListItem(
                                call = item.call,
                                lineName = state.lineNames[item.call.line] ?: "Linka ${item.call.line}",
                                isSim = item.call.line != null && item.call.line in state.simLineIds,
                                color = lineColorPalette[
                                    (state.lineColorIndex[item.call.line] ?: 0) % lineColorPalette.size
                                ],
                                onClick = { onItemClick(item.itemId) },
                            )
                            is CommunicationItem.SmsEntry -> SmsListItem(
                                sms = item.sms,
                                lineName = state.lineNames[item.sms.line] ?: "Linka ${item.sms.line}",
                                isSim = item.sms.line != null && item.sms.line in state.simLineIds,
                                color = lineColorPalette[
                                    (state.lineColorIndex[item.sms.line] ?: 0) % lineColorPalette.size
                                ],
                                onClick = { onItemClick(item.itemId) },
                            )
                        }
                        HorizontalDivider()
                    }
                    if (state.items.isNotEmpty() && !state.isLoadingHistory) {
                        item {
                            Text(
                                "Zobrazeno ${state.items.size} položek (posledních 3 měsíce)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.outline,
                                modifier = Modifier.fillMaxWidth().padding(16.dp),
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            } // end Column
        }
    }
}

@Composable
private fun CallListItem(
    call: com.example.sdk.model.Call,
    lineName: String,
    isSim: Boolean,
    color: Color,
    onClick: () -> Unit = {},
) {
    val (dirIcon, iconTint) = callIcon(call)
    val lineTypeIcon = if (isSim) Icons.Filled.PhoneAndroid else Icons.Filled.Phone
    val number = callDisplayNumber(call)
    val name = call.destinationName.ifEmpty { null }

    ListItem(
        modifier = Modifier.clickable(onClick = onClick),
        leadingContent = {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(color.copy(alpha = 0.12f), shape = androidx.compose.foundation.shape.CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(dirIcon, contentDescription = null, tint = iconTint, modifier = Modifier.size(20.dp))
            }
        },
        headlineContent = {
            Text(
                name ?: number,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        supportingContent = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(lineTypeIcon, contentDescription = null, modifier = Modifier.size(12.dp), tint = MaterialTheme.colorScheme.outline)
                Spacer(Modifier.width(3.dp))
                Text(
                    buildString {
                        append(lineName)
                        if (call.duration > 0) append(" · ${formatDuration(call.duration)}")
                        if (name != null) append(" · $number")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.outline,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        },
        trailingContent = {
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    formatItemTime(call.date),
                    style = MaterialTheme.typography.bodySmall,
                )
                if (call.price > 0.0) {
                    Text(
                        "%.2f Kč".format(call.price),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.outline,
                    )
                }
            }
        },
    )
}

@Composable
private fun SmsListItem(
    sms: com.example.sdk.model.Sms,
    lineName: String,
    isSim: Boolean,
    color: Color,
    onClick: () -> Unit = {},
) {
    val (iconTint, arrowIcon) = when (sms.direction) {
        SmsDirection.INCOMING -> Color(0xFF43A047) to Icons.AutoMirrored.Filled.CallReceived
        SmsDirection.OUTGOING -> Color(0xFF1E88E5) to Icons.AutoMirrored.Filled.CallMade
    }
    val lineTypeIcon = if (isSim) Icons.Filled.PhoneAndroid else Icons.Filled.Phone
    val number = (if (sms.direction == SmsDirection.INCOMING) sms.sourceNumber else sms.destinationNumber)
        .formatPhoneNumber()

    ListItem(
        modifier = Modifier.clickable(onClick = onClick),
        leadingContent = {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(color.copy(alpha = 0.12f), shape = androidx.compose.foundation.shape.CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.AutoMirrored.Filled.Message, contentDescription = null, tint = iconTint, modifier = Modifier.size(20.dp))
            }
        },
        headlineContent = {
            Text(
                number.ifEmpty { "—" },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        supportingContent = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(lineTypeIcon, contentDescription = null, modifier = Modifier.size(12.dp), tint = MaterialTheme.colorScheme.outline)
                Spacer(Modifier.width(3.dp))
                Text(
                    lineName,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.outline,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        },
        trailingContent = {
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    formatItemTime(sms.date),
                    style = MaterialTheme.typography.bodySmall,
                )
                if (sms.price > 0.0) {
                    Text(
                        "%.2f Kč".format(sms.price),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.outline,
                    )
                }
            }
        },
    )
}

// ── Helpers ───────────────────────────────────────────────────────────────────

internal fun callIcon(call: com.example.sdk.model.Call): Pair<ImageVector, Color> {
    val missed = call.status in listOf(CallStatus.MISSED, CallStatus.BUSY, CallStatus.FAILED)
    if (missed) return Icons.AutoMirrored.Filled.CallMissed to Color(0xFFE53935)
    return when (call.direction) {
        CallDirection.INCOMING   -> Icons.AutoMirrored.Filled.CallReceived to Color(0xFF43A047)
        CallDirection.OUTGOING   -> Icons.AutoMirrored.Filled.CallMade     to Color(0xFF1E88E5)
        CallDirection.REDIRECTED -> Icons.AutoMirrored.Filled.Redo         to Color(0xFFFB8C00)
    }
}

internal fun callDisplayNumber(call: com.example.sdk.model.Call): String = when (call.direction) {
    CallDirection.INCOMING   -> call.callerNumber.formatPhoneNumber()
    CallDirection.OUTGOING   -> call.calledNumber.formatPhoneNumber()
    CallDirection.REDIRECTED -> call.callerNumber.formatPhoneNumber()
}

internal fun formatDuration(seconds: Int): String {
    val h = seconds / 3600
    val m = (seconds % 3600) / 60
    val s = seconds % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}

private val todayFormatter = DateTimeFormatter.ofPattern("HH:mm")
private val yearFormatter = DateTimeFormatter.ofPattern("d.M. HH:mm")

private fun formatItemTime(instant: java.time.Instant): String {
    val zdt = instant.atZone(ZoneId.systemDefault())
    val today = LocalDate.now()
    return if (zdt.toLocalDate() == today) zdt.format(todayFormatter) else zdt.format(yearFormatter)
}
