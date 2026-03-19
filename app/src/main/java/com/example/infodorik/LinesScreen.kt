package com.example.infodorik

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.SimCard
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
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
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.serialization.json.JsonObject

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LinesScreen(
    onLineClick: (Long) -> Unit,
    onSimClick: (Long) -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: LinesViewModel = viewModel(),
) {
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

        else -> LazyColumn(modifier = Modifier.fillMaxSize()) {
            if (state.lines.isNotEmpty()) {
                item {
                    Text(
                        "Linky",
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                items(state.lines) { line ->
                    LineListItem(line = line, onClick = { onLineClick(line.long("id")) })
                    HorizontalDivider()
                }
            }

            if (state.simCards.isNotEmpty()) {
                item {
                    Text(
                        "SIM karty",
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                items(state.simCards) { sim ->
                    SimCardListItem(sim = sim, onClick = { onSimClick(sim.long("id")) })
                    HorizontalDivider()
                }
            }
        }
    }
    } // end PullToRefreshBox
}

@Composable
private fun LineListItem(line: JsonObject, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(line.str("name").ifEmpty { "Linka ${line.long("id")}" }) },
        supportingContent = {
            val sub = line.str("caller_id").ifEmpty { line.str("public_number") }.ifEmpty { "—" }
            Text(sub)
        },
        leadingContent = { Icon(Icons.Filled.SimCard, contentDescription = null) },
        trailingContent = {
            if (line.bool("active_sip")) {
                Icon(Icons.Filled.CheckCircle, contentDescription = "SIP aktivní", tint = Color(0xFF4CAF50))
            }
        },
        modifier = Modifier.clickable(onClick = onClick),
    )
}

@Composable
private fun SimCardListItem(sim: JsonObject, onClick: () -> Unit = {}) {
    ListItem(
        headlineContent = {
            val phone = sim.str("phone_number").ifEmpty { null }
            Text(phone?.formatPhoneNumber() ?: sim.str("sim_number").ifEmpty { "SIM ${sim.long("id")}" })
        },
        supportingContent = {
            val features = buildList {
                if (sim.bool("mobile_data")) add("Data")
                if (sim.bool("lte")) add("LTE")
                val roaming = sim.str("roaming")
                if (roaming.isNotEmpty() && roaming != "off") add("Roaming: $roaming")
                val pkg = sim.str("data_package")
                if (pkg.isNotEmpty() && pkg != "none") add(pkg)
            }
            val state = sim.str("state")
            Text(if (features.isEmpty()) state else "$state · ${features.joinToString()}")
        },
        leadingContent = { Icon(Icons.Filled.SimCard, contentDescription = null) },
        modifier = Modifier.clickable(onClick = onClick),
    )
}

// ── Line Detail ───────────────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LineDetailScreen(
    lineId: Long,
    onBack: () -> Unit,
    viewModel: LinesViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val line = state.lines.find { it.long("id") == lineId }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(line?.str("name") ?: "Linka") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zpět")
                    }
                },
            )
        }
    ) { innerPadding ->
        if (line == null) {
            Box(Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        line.displayEntries().forEach { (key, value) ->
                            InfoRow(key, value)
                            HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                        }
                    }
                }
            }
        }
    }
}

// ── SIM Card Detail ───────────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SimCardDetailScreen(
    simId: Long,
    onBack: () -> Unit,
    viewModel: LinesViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val sim = state.simCards.find { it.long("id") == simId }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    val phone = sim?.str("phone_number")?.ifEmpty { null }
                    Text(phone?.formatPhoneNumber() ?: sim?.str("sim_number")?.ifEmpty { null } ?: "SIM karta")
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zpět")
                    }
                },
            )
        }
    ) { innerPadding ->
        if (sim == null) {
            Box(Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        sim.displayEntries().forEach { (key, value) ->
                            InfoRow(key, value)
                            HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun InfoRow(label: String, value: String) {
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
            modifier = Modifier.weight(1f),
        )
    }
}
