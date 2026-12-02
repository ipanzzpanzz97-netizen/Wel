package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CurrencyExchange
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CurrencyExchange
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.ShowChart
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.model.AppLanguage
import com.example.ui.i18n.LunoStrings
import com.example.ui.screens.AiProjectionChartScreen
import com.example.ui.screens.AiResearchScreen
import com.example.ui.screens.AiSettingsScreen
import com.example.ui.screens.AuditLogsScreen
import com.example.ui.screens.ChartAnalysisScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.DataSourcesScreen
import com.example.ui.screens.DiscoveryScreen
import com.example.ui.screens.ForecastHistoryScreen
import com.example.ui.screens.HubMenuScreen
import com.example.ui.screens.HubSubScreenScaffold
import com.example.ui.screens.MarketsScreen
import com.example.ui.screens.NewsScreen
import com.example.ui.screens.PaperSimulationScreen
import com.example.ui.screens.QuantumForecastScreen
import com.example.ui.screens.ResearchLabScreen
import com.example.ui.theme.EmeraldVerified
import com.example.ui.theme.LunoAiTheme
import com.example.ui.viewmodel.HubSection
import com.example.ui.viewmodel.LunoAiViewModel

object AppRoutes {
    const val DASHBOARD = "dashboard"
    const val MARKETS = "markets"
    const val DISCOVERY = "discovery"
    const val QUANTUM = "quantum"
    const val CHART = "chart"
    const val AI_CHART = "ai_chart"
    const val AI_RESEARCH = "ai_research"
    const val HUB = "hub"
}

private data class NavTab(
    val route: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val label: (AppLanguage) -> String
)

private val primaryTabs = listOf(
    NavTab(AppRoutes.DASHBOARD, Icons.Filled.Dashboard, Icons.Outlined.Dashboard, LunoStrings::navDashboard),
    NavTab(AppRoutes.MARKETS, Icons.Filled.CurrencyExchange, Icons.Outlined.CurrencyExchange, LunoStrings::navMarkets),
    NavTab(AppRoutes.CHART, Icons.Filled.ShowChart, Icons.Outlined.ShowChart, LunoStrings::navChart),
    NavTab(AppRoutes.AI_RESEARCH, Icons.Filled.AutoAwesome, Icons.Outlined.AutoAwesome, LunoStrings::navResearch),
    NavTab(AppRoutes.HUB, Icons.Filled.Hub, Icons.Outlined.Hub, LunoStrings::navHub)
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LunoAiApp(
    viewModel: LunoAiViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val forecasts by viewModel.forecasts.collectAsStateWithLifecycle()
    val positions by viewModel.paperPositions.collectAsStateWithLifecycle()
    val trades by viewModel.paperTrades.collectAsStateWithLifecycle()
    val experiments by viewModel.experiments.collectAsStateWithLifecycle()
    val logs by viewModel.auditLogs.collectAsStateWithLifecycle()
    val paperSignals by viewModel.paperSignals.collectAsStateWithLifecycle()
    val scannerAlerts by viewModel.scannerAlerts.collectAsStateWithLifecycle()
    val quantumForecasts by viewModel.quantumForecasts.collectAsStateWithLifecycle()
    val pitSnapshots by viewModel.pitSnapshots.collectAsStateWithLifecycle()
    val modelVersions by viewModel.modelGovernanceVersions.collectAsStateWithLifecycle()

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: AppRoutes.DASHBOARD

    val navigateTab: (String) -> Unit = { route ->
        if (route == AppRoutes.HUB && currentRoute == AppRoutes.HUB) {
            viewModel.setActiveHubSection(HubSection.HUB_MENU)
        }
        navController.navigate(route) {
            popUpTo(AppRoutes.DASHBOARD) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    val openHubSection: (HubSection) -> Unit = { section ->
        viewModel.setActiveHubSection(section)
        navController.navigate(AppRoutes.HUB) {
            popUpTo(AppRoutes.DASHBOARD) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    LunoAiTheme(darkTheme = state.darkTheme) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isExpanded = maxWidth >= 720.dp

            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets.safeDrawing,
                topBar = {
                    Column(modifier = Modifier.background(MaterialTheme.colorScheme.surface)) {
                        TopAppBar(
                            title = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            modifier = Modifier
                                                .size(8.dp)
                                                .clip(CircleShape)
                                                .background(EmeraldVerified)
                                        )
                                        Spacer(Modifier.width(7.dp))
                                        Text(
                                            text = "LUNO AI",
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }

                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceVariant,
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Text(
                                            text = state.selectedPair,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            },
                            actions = {
                                IconButton(
                                    onClick = { viewModel.toggleTheme() },
                                    modifier = Modifier.testTag("top_theme_toggle")
                                ) {
                                    Icon(
                                        imageVector = if (state.darkTheme) Icons.Filled.LightMode else Icons.Filled.DarkMode,
                                        contentDescription = if (state.language == AppLanguage.BM) "Tukar Tema" else "Toggle Theme",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Surface(
                                    modifier = Modifier
                                        .padding(end = 12.dp)
                                        .clickable {
                                            viewModel.setLanguage(
                                                if (state.language == AppLanguage.BM) AppLanguage.EN else AppLanguage.BM
                                            )
                                        }
                                        .testTag("top_language_toggle"),
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = state.language.code,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            },
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = MaterialTheme.colorScheme.surface
                            )
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
                    }
                },
                bottomBar = {
                    if (!isExpanded) {
                        Column {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surface,
                                tonalElevation = 0.dp
                            ) {
                                primaryTabs.forEach { tab ->
                                    val selected = currentRoute == tab.route ||
                                        (tab.route == AppRoutes.CHART && currentRoute == AppRoutes.AI_CHART)
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { navigateTab(tab.route) },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = tab.label(state.language)
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = tab.label(state.language),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = MaterialTheme.colorScheme.primary,
                                            selectedTextColor = MaterialTheme.colorScheme.primary,
                                            indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                        ),
                                        modifier = Modifier.testTag("nav_${tab.route}")
                                    )
                                }
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (isExpanded) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface
                        ) {
                            primaryTabs.forEach { tab ->
                                val selected = currentRoute == tab.route ||
                                    (tab.route == AppRoutes.CHART && currentRoute == AppRoutes.AI_CHART)
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { navigateTab(tab.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label(state.language)
                                        )
                                    },
                                    label = { Text(tab.label(state.language), maxLines = 1) },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.primary,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                                    ),
                                    modifier = Modifier.testTag("rail_${tab.route}")
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .weight(1f),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        Surface(
                            modifier = Modifier
                                .fillMaxSize()
                                .widthIn(max = 920.dp),
                            color = MaterialTheme.colorScheme.background
                        ) {
                            NavHost(
                                navController = navController,
                                startDestination = AppRoutes.DASHBOARD
                            ) {
                                composable(AppRoutes.DASHBOARD) {
                                    DashboardScreen(
                                        state = state,
                                        calibration = viewModel.getCalibrationSummary(forecasts),
                                        forecasts = forecasts,
                                        onSelectPair = { viewModel.selectPair(it) },
                                        onRefresh = { viewModel.refreshAllMarketData() },
                                        onOpenChart = { navigateTab(AppRoutes.CHART) },
                                        onOpenAiChart = { navigateTab(AppRoutes.AI_CHART) },
                                        onOpenAiResearch = { navigateTab(AppRoutes.AI_RESEARCH) },
                                        onOpenNews = { openHubSection(HubSection.NEWS) },
                                        onOpenForecasts = { openHubSection(HubSection.FORECASTS) },
                                        onOpenPaperSim = { openHubSection(HubSection.PAPER_SIM) },
                                        onOpenApiSettings = { openHubSection(HubSection.AI_SETTINGS) },
                                        onOpenDiscovery = { navigateTab(AppRoutes.DISCOVERY) },
                                        onOpenQuantum = { navigateTab(AppRoutes.QUANTUM) }
                                    )
                                }

                                composable(AppRoutes.MARKETS) {
                                    MarketsScreen(
                                        state = state,
                                        onSelectPair = {
                                            viewModel.selectPair(it)
                                            navigateTab(AppRoutes.CHART)
                                        },
                                        onRefresh = { viewModel.refreshAllMarketData() },
                                        onOpenDiscovery = { navigateTab(AppRoutes.DISCOVERY) }
                                    )
                                }

                                composable(AppRoutes.DISCOVERY) {
                                    HubSubScreenScaffold(
                                        title = if (state.language == AppLanguage.BM) "Radar & Penemuan Luno" else "Luno Coin Discovery",
                                        onBack = { navController.popBackStack() }
                                    ) {
                                        DiscoveryScreen(
                                            state = state,
                                            paperSignals = paperSignals,
                                            alerts = scannerAlerts,
                                            performanceSummary = viewModel.getPerformanceDashboardSummary(paperSignals),
                                            onSelectTab = { viewModel.setDiscoveryTab(it) },
                                            onRunScan = { viewModel.runCoinDiscoveryScan() },
                                            onSaveConfig = { viewModel.saveUserScanConfig(it) },
                                            onToggleWatchlist = { viewModel.toggleWatchlistPair(it) },
                                            onRecordPaperSignal = { viewModel.recordPaperSignalFromScan(it) },
                                            onEvaluateSignalsNow = { viewModel.evaluatePaperSignalsNow() },
                                            onMarkAlertRead = { viewModel.markScannerAlertRead(it) },
                                            onMarkAllAlertsRead = { viewModel.markAllScannerAlertsRead() },
                                            onSelectPairForChart = { pair ->
                                                viewModel.selectPair(pair)
                                                navigateTab(AppRoutes.CHART)
                                            }
                                        )
                                    }
                                }

                                composable(AppRoutes.QUANTUM) {
                                    HubSubScreenScaffold(
                                        title = if (state.language == AppLanguage.BM) "Enjin Ramalan Quantum" else "Quantum Forecast Engine",
                                        onBack = { navController.popBackStack() }
                                    ) {
                                        QuantumForecastScreen(
                                            state = state,
                                            quantumRecords = quantumForecasts,
                                            calibrationDashboard = viewModel.getQuantumCalibrationDashboard(quantumForecasts),
                                            prequentialSummary = viewModel.getPrequentialMonitorSummary(quantumForecasts),
                                            modelVersions = modelVersions,
                                            pitSnapshots = pitSnapshots,
                                            onSelectHorizon = { viewModel.selectQuantumHorizon(it) },
                                            onRunQuantumForecast = { viewModel.runQuantumForecast() },
                                            onSaveToLedger = { viewModel.saveCurrentQuantumForecastToLedger() },
                                            onEvaluateExpired = { viewModel.evaluateQuantumForecastsNow() },
                                            onPromoteChallenger = { viewModel.promoteChallengerModel(it) },
                                            onRollbackModel = { viewModel.rollbackChampionModel() }
                                        )
                                    }
                                }

                                composable(AppRoutes.CHART) {
                                    ChartAnalysisScreen(
                                        state = state,
                                        onSelectTimeframe = { viewModel.selectTimeframe(it) },
                                        onToggleEma = { viewModel.toggleEmaOverlay() },
                                        onToggleBollinger = { viewModel.toggleBollingerOverlay() },
                                        onToggleZones = { viewModel.toggleZonesOverlay() },
                                        onAnalyzeScreenshot = { uri, q -> viewModel.analyzeChartScreenshot(uri, q) },
                                        onOpenApiSettings = { openHubSection(HubSection.AI_SETTINGS) },
                                        onOpenAiChart = { navigateTab(AppRoutes.AI_CHART) }
                                    )
                                }

                                composable(AppRoutes.AI_CHART) {
                                    AiProjectionChartScreen(
                                        state = state,
                                        onSelectTimeframe = { viewModel.selectTimeframe(it) },
                                        onRunAiForecast = {
                                            viewModel.runAiAnalysis(
                                                userQuestion = if (state.language == AppLanguage.BM) {
                                                    "Adakah pasaran jangka naik atau turun? Berikan sasaran & paras batal."
                                                } else {
                                                    "Is the market projected up or down? Give target and invalidation."
                                                },
                                                forceDeepReview = false
                                            )
                                        },
                                        onOpenMarketChart = { navigateTab(AppRoutes.CHART) },
                                        onOpenAiResearch = { navigateTab(AppRoutes.AI_RESEARCH) },
                                        onOpenApiSettings = { openHubSection(HubSection.AI_SETTINGS) },
                                        onOpenQuantum = { navigateTab(AppRoutes.QUANTUM) }
                                    )
                                }

                                composable(AppRoutes.AI_RESEARCH) {
                                    AiResearchScreen(
                                        state = state,
                                        onSelectMode = { viewModel.setOperatingMode(it) },
                                        onSelectProvider = { viewModel.selectQuickAiEngine(it) },
                                        onOpenApiSettings = { openHubSection(HubSection.AI_SETTINGS) },
                                        onOpenAiChart = { navigateTab(AppRoutes.AI_CHART) },
                                        onRunRoutine = { q -> viewModel.runAiAnalysis(q, forceDeepReview = false) },
                                        onRunDeep = { q -> viewModel.runAiAnalysis(q, forceDeepReview = true) },
                                        onAnalyzeScreenshot = { uri, q -> viewModel.analyzeChartScreenshot(uri, q) },
                                        onClearScreenshot = { viewModel.clearChartScreenshot() },
                                        onRegisterForecast = { dir, targetPct, invPct, hrs ->
                                            viewModel.registerForecastFromCurrentContext(dir, targetPct, invPct, hrs)
                                        }
                                    )
                                }

                                composable(AppRoutes.HUB) {
                                    if (state.activeHubSection != HubSection.HUB_MENU) {
                                        BackHandler {
                                            viewModel.setActiveHubSection(HubSection.HUB_MENU)
                                        }
                                    }

                                    when (state.activeHubSection) {
                                        HubSection.HUB_MENU -> HubMenuScreen(
                                            lang = state.language,
                                            onNavigate = { viewModel.setActiveHubSection(it) },
                                            onOpenAiChart = { navigateTab(AppRoutes.AI_CHART) },
                                            onOpenDiscovery = { navigateTab(AppRoutes.DISCOVERY) },
                                            onOpenQuantum = { navigateTab(AppRoutes.QUANTUM) },
                                            newsCount = state.news.size,
                                            forecastCount = forecasts.size,
                                            positionCount = positions.size,
                                            experimentCount = experiments.size,
                                            logCount = logs.size,
                                            alertCount = scannerAlerts.count { !it.isRead }
                                        )

                                        HubSection.NEWS -> HubSubScreenScaffold(
                                            title = if (state.language == AppLanguage.BM) "Berita & Acara" else "News & Events",
                                            onBack = { viewModel.setActiveHubSection(HubSection.HUB_MENU) }
                                        ) {
                                            NewsScreen(state = state)
                                        }

                                        HubSection.FORECASTS -> HubSubScreenScaffold(
                                            title = if (state.language == AppLanguage.BM) "Sejarah Ramalan" else "Forecast Register",
                                            onBack = { viewModel.setActiveHubSection(HubSection.HUB_MENU) }
                                        ) {
                                            ForecastHistoryScreen(
                                                state = state,
                                                forecasts = forecasts,
                                                calibration = viewModel.getCalibrationSummary(forecasts),
                                                onEvaluateNow = { viewModel.evaluateForecastsNow() },
                                                onRegisterQuick = { dir, tPct, iPct, hrs ->
                                                    viewModel.registerForecastFromCurrentContext(dir, tPct, iPct, hrs)
                                                }
                                            )
                                        }

                                        HubSection.PAPER_SIM -> HubSubScreenScaffold(
                                            title = if (state.language == AppLanguage.BM) "Simulasi Kertas" else "Paper Simulation",
                                            onBack = { viewModel.setActiveHubSection(HubSection.HUB_MENU) }
                                        ) {
                                            PaperSimulationScreen(
                                                state = state,
                                                positions = positions,
                                                trades = trades,
                                                onBuy = { viewModel.paperBuy(it) },
                                                onSellAll = { viewModel.paperSellAll(it) },
                                                onReset = { viewModel.resetPaperPortfolio() }
                                            )
                                        }

                                        HubSection.AI_SETTINGS -> HubSubScreenScaffold(
                                            title = if (state.language == AppLanguage.BM) "Tetapan Model / API" else "Model / API Settings",
                                            onBack = { viewModel.setActiveHubSection(HubSection.HUB_MENU) }
                                        ) {
                                            AiSettingsScreen(
                                                state = state,
                                                keyStoreManager = viewModel.keyStoreManager,
                                                onSetLanguage = { viewModel.setLanguage(it) },
                                                onToggleTheme = { viewModel.toggleTheme() },
                                                onSetTimezone = { viewModel.setTimezone(it) },
                                                onSetEscalationMode = { viewModel.setEscalationMode(it) },
                                                onAddCustomProvider = { name, type, url, model, key, primary ->
                                                    viewModel.addCustomProvider(name, type, url, model, key, primary)
                                                },
                                                onDeleteCustomProvider = { viewModel.deleteCustomProvider(it) },
                                                onUpdateProvider = { id, m, u, en -> viewModel.updateProviderModelAndUrl(id, m, u, en) },
                                                onSetRoutineDefault = { viewModel.setProviderAsRoutineDefault(it) },
                                                onSetDeepReviewer = { viewModel.setProviderAsDeepReviewer(it) },
                                                onSaveKey = { id, key -> viewModel.saveApiKeyForProvider(id, key) },
                                                onDeleteKey = { id -> viewModel.deleteApiKeyForProvider(id) },
                                                onTestConnection = { viewModel.testProviderConnection(it) }
                                            )
                                        }

                                        HubSection.DATA_SOURCES -> HubSubScreenScaffold(
                                            title = if (state.language == AppLanguage.BM) "Sumber Data & Kualiti" else "Data Sources & Health",
                                            onBack = { viewModel.setActiveHubSection(HubSection.HUB_MENU) }
                                        ) {
                                            DataSourcesScreen(
                                                state = state,
                                                keyStoreManager = viewModel.keyStoreManager,
                                                onSaveLunoKeys = { k, s -> viewModel.saveLunoReadOnlyKeys(k, s) },
                                                onDeleteLunoKeys = { viewModel.deleteLunoReadOnlyKeys() },
                                                onRefresh = { viewModel.refreshAllMarketData() }
                                            )
                                        }

                                        HubSection.RESEARCH_LAB -> HubSubScreenScaffold(
                                            title = if (state.language == AppLanguage.BM) "Makmal Penyelidikan" else "Research Lab",
                                            onBack = { viewModel.setActiveHubSection(HubSection.HUB_MENU) }
                                        ) {
                                            ResearchLabScreen(
                                                state = state,
                                                experiments = experiments,
                                                onRunBacktest = { f, s, fee, slip ->
                                                    viewModel.runWalkForwardBacktest(f, s, fee, slip)
                                                }
                                            )
                                        }

                                        HubSection.AUDIT_LOGS -> HubSubScreenScaffold(
                                            title = if (state.language == AppLanguage.BM) "Audit, Log & Keselamatan" else "Audit & Security",
                                            onBack = { viewModel.setActiveHubSection(HubSection.HUB_MENU) }
                                        ) {
                                            AuditLogsScreen(
                                                state = state,
                                                logs = logs,
                                                onRunInjectionTest = { viewModel.runPromptInjectionSelfTest() },
                                                onClearLogs = { viewModel.clearAuditLogs() }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
