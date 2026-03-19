package com.example.infodorik

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SimCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

// ── Routes ───────────────────────────────────────────────────────────────────

@Serializable object Overview
@Serializable object Lines
@Serializable data class LineDetail(val lineId: Long)
@Serializable data class SimDetail(val simId: Long)
@Serializable object DataUsage
@Serializable object Settings
@Serializable data class CommunicationDetail(val itemId: String)

// ── Bottom nav items ─────────────────────────────────────────────────────────

private data class NavItem(val label: String, val icon: ImageVector)

private val navItems = listOf(
    NavItem("Přehled", Icons.Filled.Home),
    NavItem("Linky",   Icons.Filled.SimCard),
    NavItem("Data",    Icons.AutoMirrored.Filled.ShowChart),
    NavItem("Volání",  Icons.Filled.Call),
    NavItem("Finance", Icons.Filled.Payments),
)

// ── AppNavigation ─────────────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppNavigation(hasCredentials: Boolean, onCredentialsSaved: () -> Unit = {}) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDest = backStackEntry?.destination

    val pagerState = rememberPagerState(pageCount = { navItems.size })
    val coroutineScope = rememberCoroutineScope()

    val showBottomBar = currentDest?.hierarchy?.any { it.hasRoute(Overview::class) } == true
    val showTopBar = showBottomBar
    val topBarTitle = navItems.getOrNull(pagerState.currentPage)?.label ?: ""

    Scaffold(
        topBar = {
            if (showTopBar) {
                TopAppBar(
                    title = { Text(topBarTitle) },
                    actions = {
                        IconButton(onClick = { navController.navigate(Settings) }) {
                            Icon(Icons.Filled.Settings, contentDescription = "Nastavení")
                        }
                    },
                )
            }
        },
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    navItems.forEachIndexed { index, item ->
                        NavigationBarItem(
                            selected = pagerState.currentPage == index,
                            onClick = {
                                coroutineScope.launch { pagerState.animateScrollToPage(index) }
                            },
                            icon = { Icon(item.icon, contentDescription = item.label) },
                            label = { Text(item.label) },
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = if (hasCredentials) Overview else Settings,
        ) {
            composable<Overview> {
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxSize().padding(innerPadding),
                    beyondViewportPageCount = 1,
                ) { page ->
                    when (page) {
                        0 -> OverviewScreen()
                        1 -> LinesScreen(
                            onLineClick = { lineId -> navController.navigate(LineDetail(lineId)) },
                            onSimClick = { simId -> navController.navigate(SimDetail(simId)) },
                        )
                        2 -> DataUsageScreen()
                        3 -> CallsScreen(
                            onItemClick = { itemId -> navController.navigate(CommunicationDetail(itemId)) },
                        )
                        4 -> FinanceScreen()
                    }
                }
            }
            composable<LineDetail> { entry ->
                val route = entry.toRoute<LineDetail>()
                LineDetailScreen(
                    lineId = route.lineId,
                    onBack = { navController.popBackStack() },
                )
            }
            composable<SimDetail> { entry ->
                val route = entry.toRoute<SimDetail>()
                SimCardDetailScreen(
                    simId = route.simId,
                    onBack = { navController.popBackStack() },
                )
            }
            composable<CommunicationDetail> {
                val route = it.toRoute<CommunicationDetail>()
                val overviewEntry = remember(navController) {
                    navController.getBackStackEntry<Overview>()
                }
                val callsViewModel: CallsViewModel = viewModel(overviewEntry)
                CommunicationDetailScreen(
                    itemId = route.itemId,
                    viewModel = callsViewModel,
                    onBack = { navController.popBackStack() },
                )
            }
            composable<Settings> {
                val navigateBack: () -> Unit = {
                    if (navController.previousBackStackEntry != null) {
                        navController.popBackStack()
                    } else {
                        navController.navigate(Overview) {
                            popUpTo(Settings::class) { inclusive = true }
                        }
                    }
                }
                SettingsScreen(
                    onBack = navigateBack,
                    onSaved = onCredentialsSaved,
                )
            }
        }
    }
}
