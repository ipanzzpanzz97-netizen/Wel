package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Dataset
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.filled.TrackChanges
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.ForecastEntity
import com.example.data.local.PaperPositionEntity
import com.example.data.local.PaperTradeEntity
import com.example.data.model.AppLanguage
import com.example.domain.analytics.CalibrationSummary
import com.example.ui.components.InstitutionalCard
import com.example.ui.components.MetricStatPill
import com.example.ui.components.ProHeroSurface
import com.example.ui.components.SectionHeaderRow
import com.example.ui.i18n.LunoStrings
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.CyanInfo
import com.example.ui.theme.EmeraldVerified
import com.example.ui.theme.IndigoAccent
import com.example.ui.viewmodel.HubSection
import com.example.ui.viewmodel.LunoUiState

private data class BentoHubEntry(
    val section: HubSection?,
    val isAiChart: Boolean = false,
    val isDiscovery: Boolean = false,
    val isQuantum: Boolean = false,
    val code: String,
    val icon: ImageVector,
    val accent: Color,
    val title: String,
    val subtitle: String,
    val badge: String? = null
)

@Composable
fun HubMenuScreen(
    lang: AppLanguage,
    onNavigate: (HubSection) -> Unit,
    onOpenAiChart: () -> Unit = {},
    onOpenDiscovery: () -> Unit = {},
    onOpenQuantum: () -> Unit = {},
    newsCount: Int = 0,
    forecastCount: Int = 0,
    positionCount: Int = 0,
    experimentCount: Int = 0,
    logCount: Int = 0,
    alertCount: Int = 0
) {
    val entries = listOf(
        BentoHubEntry(
            section = null,
            isQuantum = true,
            code = "02",
            icon = Icons.Filled.AutoAwesome,
            accent = IndigoAccent,
            title = if (lang == AppLanguage.BM) "Quantum Forecast" else "Quantum Forecast",
            subtitle = if (lang == AppLanguage.BM) "5-Horizon (15m–7d), P10–P90 & Brier" else "5-Horizon (15m–7d), P10–P90 & Brier"
        ),
        BentoHubEntry(
            section = null,
            isDiscovery = true,
            code = "03",
            icon = Icons.Filled.Radar,
            accent = EmeraldVerified,
            title = if (lang == AppLanguage.BM) "Radar & Penemuan" else "Coin Discovery",
            subtitle = if (lang == AppLanguage.BM) "Imbas semua Luno, probabiliti 70% & R:R" else "Scan all Luno, 70% prob & R:R",
            badge = if (alertCount > 0) "$alertCount" else null
        ),
        BentoHubEntry(
            section = null,
            isAiChart = true,
            code = "04",
            icon = Icons.Filled.Timeline,
            accent = IndigoAccent,
            title = if (lang == AppLanguage.BM) "Carta Jangkaan AI" else "AI Forecast Chart",
            subtitle = if (lang == AppLanguage.BM) "Unjuran naik/turun & lilin 1m–1d" else "Up/down trajectory & 1m–1d chart"
        ),
        BentoHubEntry(
            section = HubSection.NEWS,
            code = "05",
            icon = Icons.Filled.Newspaper,
            accent = CyanInfo,
            title = if (lang == AppLanguage.BM) "Berita & Acara" else "News & Events",
            subtitle = if (lang == AppLanguage.BM) "Suapan disanitasi & pengesanan suntikan" else "Sanitized feed & injection shield",
            badge = if (newsCount > 0) "$newsCount" else null
        ),
        BentoHubEntry(
            section = HubSection.FORECASTS,
            code = "06",
            icon = Icons.Filled.TrackChanges,
            accent = EmeraldVerified,
            title = if (lang == AppLanguage.BM) "Rekod Ramalan" else "Forecast Register",
            subtitle = if (lang == AppLanguage.BM) "Kalibrasi Brier & ketepatan arah" else "Brier scoring & hit rate",
            badge = if (forecastCount > 0) "$forecastCount" else null
        ),
        BentoHubEntry(
            section = HubSection.PAPER_SIM,
            code = "07",
            icon = Icons.Filled.AccountBalanceWallet,
            accent = AmberWarning,
            title = if (lang == AppLanguage.BM) "Simulasi Kertas" else "Paper Simulation",
            subtitle = if (lang == AppLanguage.BM) "Latihan bebas risiko (40 bps kos)" else "Risk-free ledger (40 bps cost)",
            badge = if (positionCount > 0) "$positionCount" else null
        ),
        BentoHubEntry(
            section = HubSection.AI_SETTINGS,
            code = "08",
            icon = Icons.Filled.Settings,
            accent = IndigoAccent,
            title = if (lang == AppLanguage.BM) "Tetapan Model / API" else "Model / API Hub",
            subtitle = if (lang == AppLanguage.BM) "DeepSeek, Custom API, Gemini & tema" else "DeepSeek, Custom API, Gemini & theme"
        ),
        BentoHubEntry(
            section = HubSection.DATA_SOURCES,
            code = "09",
            icon = Icons.Filled.Dataset,
            accent = CyanInfo,
            title = if (lang == AppLanguage.BM) "Sumber Data Luno" else "Luno Data Health",
            subtitle = if (lang == AppLanguage.BM) "Rate-limiter, kualiti & kunci baca" else "Rate-limiter, audit & read keys"
        ),
        BentoHubEntry(
            section = HubSection.RESEARCH_LAB,
            code = "10",
            icon = Icons.Filled.Science,
            accent = EmeraldVerified,
            title = if (lang == AppLanguage.BM) "Makmal Backtest" else "Walk-Forward Lab",
            subtitle = if (lang == AppLanguage.BM) "Ujian luar sampel 65/35 & Sharpe*" else "65/35 out-of-sample & Sharpe*",
            badge = if (experimentCount > 0) "$experimentCount" else null
        ),
        BentoHubEntry(
            section = HubSection.AUDIT_LOGS,
            code = "11",
            icon = Icons.Filled.AdminPanelSettings,
            accent = CoralDanger,
            title = if (lang == AppLanguage.BM) "Audit & Keselamatan" else "Audit & Security",
            subtitle = if (lang == AppLanguage.BM) "Log penghalaan & ujian suntikan" else "Routing logs & injection tests",
            badge = if (logCount > 0) "$logCount" else null
        )
    )

    val rows = entries.chunked(2)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ProHeroSurface(glowColor = CyanInfo) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        color = CyanInfo.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.size(38.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Filled.Hub, contentDescription = null, tint = CyanInfo)
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            text = if (lang == AppLanguage.BM) "Hab Tadbir Urus & Makmal" else "Governance & Quant Hub",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = LunoStrings.researchOnlyBanner(lang),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        items(rows) { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                pair.forEach { entry ->
                    BentoHubTile(
                        entry = entry,
                        onClick = {
                            when {
                                entry.isQuantum -> onOpenQuantum()
                                entry.isDiscovery -> onOpenDiscovery()
                                entry.isAiChart -> onOpenAiChart()
                                else -> entry.section?.let(onNavigate)
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (pair.size == 1) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun BentoHubTile(
    entry: BentoHubEntry,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clickable { onClick() }
            .testTag("hub_tile_${entry.section?.name ?: when { entry.isQuantum -> "QUANTUM"; entry.isDiscovery -> "DISCOVERY"; else -> "AI_CHART" }}"),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, entry.accent.copy(alpha = 0.35f)),
        tonalElevation = 2.dp
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = entry.accent.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = entry.icon,
                            contentDescription = entry.title,
                            tint = entry.accent,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
                Surface(
                    color = if (entry.badge != null) entry.accent.copy(alpha = 0.16f)
                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = entry.badge ?: "#${entry.code}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (entry.badge != null) entry.accent else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = entry.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = entry.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun HubSubScreenScaffold(
    title: String,
    onBack: () -> Unit,
    content: @Composable () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp
        ) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("hub_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
            }
        }
        content()
    }
}

@Composable
fun NewsScreen(state: LunoUiState) {
    val lang = state.language
    val baseCoin = state.selectedPair.removeSuffix("MYR").removeSuffix("USDC").removeSuffix("USDT")
        .let { if (it == "XBT") "BTC" else it }
    val assetKeywords = when (baseCoin.uppercase()) {
        "SOL" -> listOf("solana", "sol")
        "ETH" -> listOf("ethereum", "eth")
        "BTC" -> listOf("bitcoin", "btc")
        "XRP" -> listOf("ripple", "xrp")
        else -> listOf(baseCoin.lowercase(), "luno")
    }
    val prioritizedNews = remember(state.news, state.selectedPair) {
        val nowMs = System.currentTimeMillis()
        state.news
            .filter { it.publishedAtUtcMs <= nowMs }
            .sortedWith(
                compareByDescending<com.example.data.model.NewsItem> { item ->
                    val txt = "${item.headline} ${item.summary}".lowercase()
                    item.affectedAssets.any { it.equals(baseCoin, true) } || assetKeywords.any { txt.contains(it) }
                }.thenByDescending { it.publishedAtUtcMs }
            )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (prioritizedNews.isEmpty()) {
            item {
                InstitutionalCard(elevated = true) {
                    Text(
                        text = state.newsError ?: if (lang == AppLanguage.BM) "Tiada berita tersedia." else "No news available.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        } else {
            items(prioritizedNews, key = { it.id }) { item ->
                InstitutionalCard(
                    accentColor = if (item.injectionFlagged) CoralDanger else CyanInfo.copy(alpha = 0.5f),
                    elevated = item.injectionFlagged
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = item.publisher.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }
                        Text(
                            text = "• ${LunoStrings.formatUtcOrLocal(item.publishedAtUtcMs, state.timezoneId)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = item.headline,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = item.summary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = item.verificationStatus,
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }
                        if (item.injectionFlagged) {
                            Surface(
                                color = CoralDanger.copy(alpha = 0.16f),
                                border = BorderStroke(1.dp, CoralDanger.copy(alpha = 0.45f)),
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = "SUNTIKAN PROMPT DITAPIS",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CoralDanger,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ForecastHistoryScreen(
    state: LunoUiState,
    forecasts: List<ForecastEntity>,
    calibration: CalibrationSummary,
    onEvaluateNow: () -> Unit,
    onRegisterQuick: (String, Double, Double, Int) -> Unit
) {
    val lang = state.language
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ProHeroSurface(glowColor = CyanInfo) {
                SectionHeaderRow(
                    title = if (lang == AppLanguage.BM) "Kalibrasi Ramalan Kekal" else "Immutable Forecast Calibration",
                    subtitle = calibration.statusNote,
                    icon = Icons.Filled.TrackChanges,
                    iconTint = CyanInfo
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MetricStatPill(
                        label = if (lang == AppLanguage.BM) "REKOD" else "TOTAL",
                        value = "${calibration.totalForecasts}",
                        modifier = Modifier.weight(1f)
                    )
                    MetricStatPill(
                        label = if (lang == AppLanguage.BM) "KETEPATAN" else "ACCURACY",
                        value = calibration.directionalAccuracyPct?.let { "%.1f%%".format(it) } ?: "N/A",
                        valueColor = EmeraldVerified,
                        modifier = Modifier.weight(1f)
                    )
                    MetricStatPill(
                        label = "BRIER",
                        value = calibration.averageBrierScore?.let { "%.3f".format(it) } ?: "N/A",
                        valueColor = CyanInfo,
                        modifier = Modifier.weight(1f)
                    )
                    MetricStatPill(
                        label = "HIT / WAIT",
                        value = "${calibration.hitCount}/${calibration.pendingCount}",
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = onEvaluateNow,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("evaluate_forecasts_button")
                    ) {
                        Text(if (lang == AppLanguage.BM) "Nilai Ramalan Tamat" else "Score Expired", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { onRegisterQuick("BULLISH", 2.5, 1.5, 24) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("quick_register_forecast_button")
                    ) {
                        Text("+ ${state.selectedPair} 24j", maxLines = 1)
                    }
                }
            }
        }

        if (forecasts.isEmpty()) {
            item {
                InstitutionalCard {
                    Text(
                        text = if (lang == AppLanguage.BM) "Belum ada ramalan kekal didaftarkan." else "No immutable forecasts registered yet.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        } else {
            items(forecasts, key = { it.forecastId }) { fc ->
                val statusColor = when (fc.outcomeStatus) {
                    "HIT" -> EmeraldVerified
                    "MISSED", "INVALIDATED" -> CoralDanger
                    "EXPIRED_UNAVAILABLE" -> AmberWarning
                    else -> CyanInfo
                }
                InstitutionalCard(accentColor = statusColor) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${fc.pair} • ${fc.direction} (${fc.horizonHours}j)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Surface(
                            color = statusColor.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, statusColor.copy(alpha = 0.4f)),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = fc.outcomeStatus,
                                style = MaterialTheme.typography.labelSmall,
                                color = statusColor,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MetricStatPill(
                            label = if (lang == AppLanguage.BM) "RUJUKAN" else "REF",
                            value = "%,.2f".format(fc.referencePrice),
                            modifier = Modifier.weight(1f)
                        )
                        MetricStatPill(
                            label = if (lang == AppLanguage.BM) "SASARAN" else "TARGET",
                            value = "%,.2f".format(fc.targetThresholdPrice),
                            valueColor = EmeraldVerified,
                            modifier = Modifier.weight(1f)
                        )
                        MetricStatPill(
                            label = if (lang == AppLanguage.BM) "BATAL" else "INVAL",
                            value = "%,.2f".format(fc.invalidationPrice),
                            valueColor = CoralDanger,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(fc.rationale, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "ID: ${fc.forecastId} • Tamat: ${LunoStrings.formatUtcOrLocal(fc.expiryAtUtcMs, state.timezoneId)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun PaperSimulationScreen(
    state: LunoUiState,
    positions: List<PaperPositionEntity>,
    trades: List<PaperTradeEntity>,
    onBuy: (Double) -> Unit,
    onSellAll: (String) -> Unit,
    onReset: () -> Unit
) {
    val lang = state.language
    var amountInput by remember { mutableStateOf("500") }
    val currentTicker = state.tickers.find { it.pair == state.selectedPair }

    var totalCostBasis = 0.0
    var totalCurrentValue = 0.0
    positions.forEach { pos ->
        val markBid = state.tickers.find { it.pair == pos.pair }?.bidPrice ?: pos.averageEntryPrice
        totalCostBasis += pos.totalCostBasisMyr
        totalCurrentValue += pos.baseQuantity * markBid
    }
    val totalUnrealized = totalCurrentValue - totalCostBasis

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ProHeroSurface(glowColor = AmberWarning) {
                SectionHeaderRow(
                    title = if (lang == AppLanguage.BM) "Simulasi Kertas Pendidikan" else "Educational Paper Simulation",
                    subtitle = if (lang == AppLanguage.BM) "Tiada wang sebenar • Yuran 25 bps + Gelinciran 15 bps" else "Zero real money • 25 bps fee + 15 bps slippage",
                    icon = Icons.Filled.AccountBalanceWallet,
                    iconTint = AmberWarning
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MetricStatPill(
                        label = if (lang == AppLanguage.BM) "PEGANGAN" else "POSITIONS",
                        value = "${positions.size}",
                        modifier = Modifier.weight(1f)
                    )
                    MetricStatPill(
                        label = if (lang == AppLanguage.BM) "NILAI SEMASA" else "MARK VALUE",
                        value = "%,.2f".format(totalCurrentValue),
                        modifier = Modifier.weight(1f)
                    )
                    MetricStatPill(
                        label = "P&L",
                        value = "%+.2f".format(totalUnrealized),
                        valueColor = if (totalUnrealized >= 0) EmeraldVerified else CoralDanger,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(Modifier.height(10.dp))
                Text(
                    text = if (currentTicker != null) {
                        "${state.selectedPair}: Ask ${"%,.2f".format(currentTicker.askPrice)} | Bid ${"%,.2f".format(currentTicker.bidPrice)}"
                    } else {
                        if (lang == AppLanguage.BM) "Harga pasaran semasa tiada." else "Current market price unavailable."
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = amountInput,
                    onValueChange = { amountInput = it },
                    label = { Text(if (lang == AppLanguage.BM) "Jumlah Simulasi (MYR/Quote)" else "Simulated Amount") },
                    shape = RoundedCornerShape(12.dp),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("paper_amount_input")
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = { onBuy(amountInput.toDoubleOrNull() ?: 0.0) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("paper_buy_button")
                    ) { Text(if (lang == AppLanguage.BM) "Beli Kertas" else "Paper Buy") }
                    OutlinedButton(
                        onClick = onReset,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("paper_reset_button")
                    ) { Text(if (lang == AppLanguage.BM) "Set Semula" else "Reset") }
                }
                if (!state.paperActionMessage.isNullOrBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(state.paperActionMessage, style = MaterialTheme.typography.bodySmall, color = CyanInfo)
                }
            }
        }

        if (positions.isNotEmpty()) {
            item {
                Text(
                    text = if (lang == AppLanguage.BM) "Pegangan Simulasi Terbuka" else "Open Paper Positions",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            items(positions, key = { it.pair }) { pos ->
                val markBid = state.tickers.find { it.pair == pos.pair }?.bidPrice ?: pos.averageEntryPrice
                val currentValue = pos.baseQuantity * markBid
                val unrealized = currentValue - pos.totalCostBasisMyr
                InstitutionalCard(
                    accentColor = if (unrealized >= 0) EmeraldVerified else CoralDanger,
                    elevated = true
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${pos.pair} (${"%.6f".format(pos.baseQuantity)})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Purata Masuk: ${"%,.2f".format(pos.averageEntryPrice)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "P&L Belum Realisasi: ${"%+.2f".format(unrealized)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (unrealized >= 0) EmeraldVerified else CoralDanger,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        OutlinedButton(
                            onClick = { onSellAll(pos.pair) },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("paper_sell_${pos.pair}")
                        ) {
                            Text(if (lang == AppLanguage.BM) "Jual Semua" else "Sell All")
                        }
                    }
                }
            }
        }

        if (trades.isNotEmpty()) {
            item {
                Text(
                    text = if (lang == AppLanguage.BM) "Sejarah Transaksi Kertas" else "Paper Trade History",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            items(trades.take(20), key = { it.id }) { tr ->
                val sideColor = if (tr.side == "BUY") EmeraldVerified else CoralDanger
                InstitutionalCard(accentColor = sideColor.copy(alpha = 0.5f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = sideColor.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = "${tr.side} ${tr.pair}",
                                style = MaterialTheme.typography.labelMedium,
                                color = sideColor,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }
                        Text(
                            text = LunoStrings.formatUtcOrLocal(tr.timestampUtcMs, state.timezoneId),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Harga Isi: ${"%,.2f".format(tr.fillPriceWithSlippage)} • Kuantiti: ${"%.6f".format(tr.quantityBase)}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Yuran: ${"%.2f".format(tr.feeMyr)} • Gelinciran: ${"%.2f".format(tr.slippageMyr)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (tr.note.isNotBlank()) {
                        Spacer(Modifier.height(2.dp))
                        Text(tr.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
