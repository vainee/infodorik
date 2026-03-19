package com.example.infodorik

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Message
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.sdk.model.Call
import com.example.sdk.model.CallDirection
import com.example.sdk.model.CallStatus
import com.example.sdk.model.Sms
import com.example.sdk.model.SmsDirection
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

// ── Entry point ───────────────────────────────────────────────────────────────

@Composable
fun CommunicationDetailScreen(
    itemId: String,
    onBack: () -> Unit,
    viewModel: CallsViewModel,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    val item = state.items.find { it.itemId == itemId }
    val lineId = item?.line
    val lineName = state.lineNames[lineId]?.ifEmpty { null } ?: lineId?.let { "Linka $it" } ?: "—"
    val lineColor = lineColorPalette[(state.lineColorIndex[lineId] ?: 0) % lineColorPalette.size]

    when (item) {
        is CommunicationItem.CallEntry -> CallDetailScreen(
            call = item.call,
            lineName = lineName,
            lineColor = lineColor,
            onBack = onBack,
        )
        is CommunicationItem.SmsEntry -> SmsDetailScreen(
            sms = item.sms,
            lineName = lineName,
            lineColor = lineColor,
            onBack = onBack,
        )
        null -> {
            // Still loading — show minimal scaffold with back button
            Scaffold(
                topBar = {
                    @OptIn(ExperimentalMaterial3Api::class)
                    TopAppBar(
                        title = {},
                        navigationIcon = {
                            IconButton(onClick = onBack) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zpět")
                            }
                        },
                    )
                }
            ) {}
        }
    }
}

// ── Call detail ───────────────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CallDetailScreen(
    call: Call,
    lineName: String,
    lineColor: Color,
    onBack: () -> Unit,
) {
    val number = callDisplayNumber(call)
    val name = call.destinationName.ifEmpty { null }
    val (dirIcon, iconTint) = callIcon(call)
    val directionLabel = when (call.direction) {
        CallDirection.INCOMING   -> "Příchozí hovor"
        CallDirection.OUTGOING   -> "Odchozí hovor"
        CallDirection.REDIRECTED -> "Přesměrovaný hovor"
    }
    val statusLabel: String? = when (call.status) {
        CallStatus.MISSED  -> "Nepřijato"
        CallStatus.BUSY    -> "Obsazeno"
        CallStatus.FAILED  -> "Selhalo"
        CallStatus.ANSWERED -> null
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(name ?: number) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zpět")
                    }
                },
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // ── Hero card ─────────────────────────────────────────────────────
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .background(iconTint.copy(alpha = 0.12f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(dirIcon, contentDescription = null, tint = iconTint, modifier = Modifier.size(26.dp))
                    }
                    Spacer(Modifier.width(16.dp))
                    Column {
                        Text(name ?: number, style = MaterialTheme.typography.titleLarge)
                        if (name != null) {
                            Text(number, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.outline)
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(
                            if (statusLabel != null) "$directionLabel · $statusLabel" else directionLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (statusLabel != null) MaterialTheme.colorScheme.error else iconTint,
                        )
                    }
                }
            }

            // ── Details card ──────────────────────────────────────────────────
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp)) {
                    DetailRow("Datum", formatDetailDateTime(call.date))
                    if (call.duration > 0) {
                        HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                        DetailRow("Délka hovoru", formatDuration(call.duration))
                    }
                    if (call.ringingDuration > 0) {
                        HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                        DetailRow("Vyzvánění", formatDuration(call.ringingDuration))
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                    DetailRow("Linka", lineName, valueColor = lineColor)
                    if (call.price > 0.0) {
                        HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                        DetailRow("Cena", "%.2f Kč".format(call.price))
                    }
                    if (call.pricePerMinute > 0.0) {
                        HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                        DetailRow("Cena za minutu", "%.2f Kč/min".format(call.pricePerMinute))
                    }
                    if (call.balanceAfter > 0.0) {
                        HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                        DetailRow("Zůstatek po hovoru", "%.2f Kč".format(call.balanceAfter))
                    }
                    if (call.redirectionParentId != null) {
                        HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                        DetailRow("ID přesměrování", call.redirectionParentId.toString())
                    }
                }
            }
        }
    }
}

// ── SMS detail ────────────────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SmsDetailScreen(
    sms: Sms,
    lineName: String,
    lineColor: Color,
    onBack: () -> Unit,
) {
    val number = (if (sms.direction == SmsDirection.INCOMING) sms.sourceNumber else sms.destinationNumber)
        .formatPhoneNumber().ifEmpty { "—" }
    val directionLabel = when (sms.direction) {
        SmsDirection.INCOMING -> "Příchozí SMS"
        SmsDirection.OUTGOING -> "Odchozí SMS"
    }
    val iconTint = when (sms.direction) {
        SmsDirection.INCOMING -> Color(0xFF43A047)
        SmsDirection.OUTGOING -> Color(0xFF1E88E5)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(number) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zpět")
                    }
                },
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // ── Hero card ─────────────────────────────────────────────────────
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .background(iconTint.copy(alpha = 0.12f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Message, contentDescription = null, tint = iconTint, modifier = Modifier.size(26.dp))
                    }
                    Spacer(Modifier.width(16.dp))
                    Column {
                        Text(number, style = MaterialTheme.typography.titleLarge)
                        Spacer(Modifier.height(2.dp))
                        Text(directionLabel, style = MaterialTheme.typography.bodySmall, color = iconTint)
                    }
                }
            }

            // ── Details card ──────────────────────────────────────────────────
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp)) {
                    DetailRow("Datum", formatDetailDateTime(sms.date))
                    HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                    DetailRow("Linka", lineName, valueColor = lineColor)
                    if (sms.price > 0.0) {
                        HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                        DetailRow("Cena", "%.2f Kč".format(sms.price))
                    }
                }
            }
        }
    }
}

// ── Shared helpers ────────────────────────────────────────────────────────────

@Composable
private fun DetailRow(label: String, value: String, valueColor: Color = Color.Unspecified) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.outline,
            modifier = Modifier.weight(1f),
        )
        Text(
            value,
            style = MaterialTheme.typography.bodySmall,
            color = if (valueColor == Color.Unspecified) MaterialTheme.colorScheme.onSurface else valueColor,
            modifier = Modifier.weight(1f),
        )
    }
}

private val detailDateFormatter = DateTimeFormatter.ofPattern("EEEE d. MMMM yyyy, HH:mm:ss", Locale.forLanguageTag("cs"))

private fun formatDetailDateTime(instant: java.time.Instant): String =
    instant.atZone(ZoneId.systemDefault()).format(detailDateFormatter)
        .replaceFirstChar { it.uppercase() }
