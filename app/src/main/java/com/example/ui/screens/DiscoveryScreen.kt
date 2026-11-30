package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.PaperSignalEntity
import com.example.data.local.ScannerAlertEntity
import com.example.data.model.AppLanguage
import com.example.data.model.CoinClassification
import com.example.data.model.CoinDiscoveryAnalysis
import com.example.data.model.PerformanceDashboardSummary
import com.example.data.model.UNAVAILABLE_FIELD_TEXT
import com.example.data.model.UserScanConfig
import com.example.ui.components.DataQualityBadge
import com.example.ui.components.InstitutionalCard
import com.example.ui.components.MetricStatPill
import com.example.ui.components.ProHeroSurface
import com.example.ui.i18n.LunoStrings
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.CyanInfo
import com.example.ui.theme.EmeraldVerified
import com.example.ui.theme.IndigoAccent
import com.example.ui.viewmodel.LunoUiState

private enum class DiscoveryListFilter(val labelBm: String, val labelEn: String) {
    ALL("Semua", "All"),
    BUY("Calon Beli", "Buy"),
    BEARISH("Radar Bearish", "Bearish Radar"),
    WATCH("Pantau / Tunggu", "Watch / Wait"),
    AVOID_NO_TRADE("Elak / No-Trade", "Avoid / No-Trade")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DiscoveryScreen(
    state: LunoUiState,
    paperSignals: List<PaperSignalEntity>,
    alerts: List<ScannerAlertEntity>,
    performanceSummary: PerformanceDashboardSummary,
    onSelectTab: (Int) -> Unit,
    onRunScan: () -> Unit,
    onSaveConfig: (UserScanConfig) -> Unit,
    onToggleWatchlist: (String) -> Unit,
    onRecordPaperSignal: (CoinDiscoveryAnalysis) -> Unit,
    onEvaluateSignalsNow: () -> Unit,
    onMarkAlertRead: (String) -> Unit,
    onMarkAllAlertsRead: () -> Unit,
    onSelectPairForChart: (String) -> Unit
) {
    val lang = state.language
    val summary = state.discoveryScanSummary
    var activeFilter by remember { mutableStateOf(DiscoveryListFilter.ALL) }

    val tabTitles = if (lang == AppLanguage.BM) {
        listOf("Imbasan & Ranking", "Laporan & Radar", "Watchlist & Amaran", "Prestasi & Signal", "Tetapan Imbasan")
    } else {
        listOf("Scanner & Rank", "Report & Radar", "Watchlist & Alerts", "Performance", "Scan Controls")
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Hero Header & Scan Trigger
        item {
            ProHeroSurface(glowColor = CyanInfo) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (lang == AppLanguage.BM) "Enjin Penemuan Syiling Luno" else "Luno Coin Discovery Engine",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (lang == AppLanguage.BM) {
                                "Penentukuran Probabiliti 70% Luar Sampel • R:R Bersih • Penyelidikan Sahaja"
                            } else {
                                "Out-of-Sample Calibrated Probability • Net R:R • Research Only"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(Icons.Filled.Radar, contentDescription = null, tint = CyanInfo, modifier = Modifier.size(28.dp))
                }

                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MetricStatPill(
                        label = if (lang == AppLanguage.BM) "LIPUTAN" else "COVERAGE",
                        value = if (summary != null) "${summary.eligiblePairsCount}/${summary.totalPairsSeen}" else "-",
                        modifier = Modifier.weight(1f)
                    )
                    MetricStatPill(
                        label = if (lang == AppLanguage.BM) "DIKECUALIKAN" else "EXCLUDED",
                        value = "${summary?.excludedPairs?.size ?: 0}",
                        valueColor = AmberWarning,
                        modifier = Modifier.weight(1f)
                    )
                    MetricStatPill(
                        label = if (lang == AppLanguage.BM) "STATUS" else "OUTCOME",
                        value = summary?.dailyReport?.overallActionLabel ?: "READY",
                        valueColor = EmeraldVerified,
                        modifier = Modifier.weight(1f)
                    )
                }

                if (summary != null) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "${if (lang == AppLanguage.BM) "Cap Masa Imbasan" else "Scan Timestamp"}: ${
                            LunoStrings.formatUtcOrLocal(summary.scannedAtUtcMs, state.timezoneId)
                        } • TF: ${state.userScanConfig.preferredTimeframe.label}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (!state.discoveryStatusMessage.isNullOrBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = state.discoveryStatusMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = CyanInfo
                    )
                }

                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = onRunScan,
                    enabled = !state.isScanningDiscovery,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("discovery_run_scan_button")
                ) {
                    if (state.isScanningDiscovery) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                        Text(if (lang == AppLanguage.BM) "Mengimbas Pasaran Luno..." else "Scanning Luno Markets...")
                    } else {
                        Icon(Icons.Filled.Radar, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (lang == AppLanguage.BM) "Imbas Semua Syiling Luno Aktif" else "Scan All Active Luno Coins")
                    }
                }
            }
        }

        // Sub-navigation Tabs
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(tabTitles.indices.toList()) { idx ->
                    val unread = if (idx == 2) alerts.count { !it.isRead } else 0
                    val label = if (unread > 0) "${tabTitles[idx]} ($unread)" else tabTitles[idx]
                    FilterChip(
                        selected = state.activeDiscoveryTab == idx,
                        onClick = { onSelectTab(idx) },
                        label = { Text(label) },
                        modifier = Modifier.testTag("discovery_tab_$idx")
                    )
                }
            }
        }

        when (state.activeDiscoveryTab) {
            0 -> {
                if (summary == null) {
                    item {
                        InstitutionalCard {
                            Text(
                                text = if (lang == AppLanguage.BM) {
                                    "Tekan 'Imbas Semua Syiling Luno Aktif' untuk menganalisis semua pasangan spot Luno secara automatik dengan penapisan R:R dan penentukuran probabiliti."
                                } else {
                                    "Tap 'Scan All Active Luno Coins' to automatically analyze all active Luno spot pairs with R:R validation and probability calibration."
                                },
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                } else {
                    item {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            DiscoveryListFilter.entries.forEach { f ->
                                FilterChip(
                                    selected = activeFilter == f,
                                    onClick = { activeFilter = f },
                                    label = { Text(if (lang == AppLanguage.BM) f.labelBm else f.labelEn) }
                                )
                            }
                        }
                    }

                    if (summary.excludedPairs.isNotEmpty()) {
                        item {
                            InstitutionalCard(accentColor = AmberWarning.copy(alpha = 0.45f)) {
                                Text(
                                    text = "${if (lang == AppLanguage.BM) "Pasangan Dikecualikan" else "Excluded Pairs"} (${summary.excludedPairs.size})",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = AmberWarning,
                                    fontWeight = FontWeight.Bold
                                )
                                summary.excludedPairs.take(5).forEach { ex ->
                                    Text("• ${ex.pair}: ${ex.reason}", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }

                    val filteredItems = summary.analyses.filter { item ->
                        when (activeFilter) {
                            DiscoveryListFilter.ALL -> true
                            DiscoveryListFilter.BUY -> item.classification == CoinClassification.BUY_CANDIDATE
                            DiscoveryListFilter.BEARISH -> item.isBearishRadarCandidate || item.classification == CoinClassification.SELL_REDUCE_CANDIDATE
                            DiscoveryListFilter.WATCH -> item.classification == CoinClassification.WATCHLIST || item.classification == CoinClassification.WAIT
                            DiscoveryListFilter.AVOID_NO_TRADE -> item.classification == CoinClassification.AVOID ||
                                item.classification == CoinClassification.NO_TRADE ||
                                item.classification == CoinClassification.INSUFFICIENT_DATA
                        }
                    }

                    if (filteredItems.isEmpty()) {
                        item {
                            InstitutionalCard {
                                Text(
                                    text = if (lang == AppLanguage.BM) "Tiada syiling sepadan dengan penapis ini." else "No coins match this filter.",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                    } else {
                        items(filteredItems, key = { it.tradingPair }) { analysis ->
                            StandardCoinScannerCard(
                                analysis = analysis,
                                lang = lang,
                                isWatchlisted = analysis.tradingPair in state.userScanConfig.watchlistPairs,
                                onToggleWatchlist = { onToggleWatchlist(analysis.tradingPair) },
                                onRecordPaperSignal = { onRecordPaperSignal(analysis) },
                                onOpenChart = { onSelectPairForChart(analysis.tradingPair) }
                            )
                        }
                    }
                }
            }

            1 -> item {
                DailyReportAndBearishSection(
                    lang = lang,
                    timezoneId = state.timezoneId,
                    summary = summary,
                    onSelectPairForChart = onSelectPairForChart
                )
            }

            2 -> item {
                WatchlistAndAlertsSection(
                    state = state,
                    alerts = alerts,
                    onToggleWatchlist = onToggleWatchlist,
                    onMarkAlertRead = onMarkAlertRead,
                    onMarkAllAlertsRead = onMarkAllAlertsRead,
                    onSelectPair = onSelectPairForChart
                )
            }

            3 -> item {
                PerformanceAndPaperSignalsSection(
                    state = state,
                    signals = paperSignals,
                    summary = performanceSummary,
                    onEvaluateSignalsNow = onEvaluateSignalsNow
                )
            }

            else -> item {
                UserScanControlsSection(
                    lang = lang,
                    config = state.userScanConfig,
                    onSaveConfig = onSaveConfig
                )
            }
        }
    }
}

/**
 * Section 168: Standard Coin Scanner Output displaying all 18 mandatory structured fields cleanly.
 */
@Composable
private fun StandardCoinScannerCard(
    analysis: CoinDiscoveryAnalysis,
    lang: AppLanguage,
    isWatchlisted: Boolean,
    onToggleWatchlist: () -> Unit,
    onRecordPaperSignal: () -> Unit,
    onOpenChart: () -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    val classColor = when (analysis.classification) {
        CoinClassification.BUY_CANDIDATE -> EmeraldVerified
        CoinClassification.SELL_REDUCE_CANDIDATE -> CoralDanger
        CoinClassification.WAIT, CoinClassification.WATCHLIST -> CyanInfo
        CoinClassification.AVOID, CoinClassification.INSUFFICIENT_DATA -> AmberWarning
        CoinClassification.NO_TRADE -> IndigoAccent
    }

    InstitutionalCard(accentColor = classColor, elevated = analysis.classification == CoinClassification.BUY_CANDIDATE) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "${analysis.coin} (${analysis.tradingPair})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.width(8.dp))
                    DataQualityBadge(analysis.dataStatus)
                }
                Spacer(Modifier.height(4.dp))
                Surface(
                    color = classColor.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, classColor.copy(alpha = 0.45f)),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = if (lang == AppLanguage.BM) analysis.classification.labelBm else analysis.classification.labelEn,
                        style = MaterialTheme.typography.labelSmall,
                        color = classColor,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onToggleWatchlist,
                    modifier = Modifier.testTag("watch_toggle_${analysis.tradingPair}")
                ) {
                    Icon(
                        imageVector = if (isWatchlisted) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                        contentDescription = "Watchlist",
                        tint = if (isWatchlisted) CyanInfo else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = { expanded = !expanded },
                    modifier = Modifier.testTag("expand_coin_${analysis.tradingPair}")
                ) {
                    Icon(
                        imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = "Expand details"
                    )
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MetricStatPill(
                label = if (lang == AppLanguage.BM) "HARGA" else "PRICE",
                value = analysis.currentPrice?.let { "${analysis.currentQuoteAsset} %,.2f".format(it) } ?: "N/A",
                modifier = Modifier.weight(1f)
            )
            MetricStatPill(
                label = "SETUP SCORE",
                value = analysis.setupScore?.let { "${it.toInt()}/100" } ?: "N/A",
                modifier = Modifier.weight(1f)
            )
            MetricStatPill(
                label = "NET R:R",
                value = analysis.estimatedNetRiskReward?.let { "%.2f:1".format(it.netRewardToRiskRatio) } ?: "N/A",
                valueColor = if (analysis.estimatedNetRiskReward?.passed == true) EmeraldVerified else AmberWarning,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(Modifier.height(6.dp))
        Text(
            text = "Probabiliti Disahkan: ${analysis.validatedProbability.displayLabel}",
            style = MaterialTheme.typography.labelMedium,
            color = if (analysis.validatedProbability.isValidated) EmeraldVerified else AmberWarning,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "Keyakinan Model (berasingan): ${analysis.modelConfidenceLabel} • Rank #${analysis.rankScore.toInt()}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(4.dp))
        Text(analysis.finalReasoning, style = MaterialTheme.typography.bodySmall)

        if (expanded) {
            Spacer(Modifier.height(10.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
            Spacer(Modifier.height(8.dp))

            // All 18 Standard Output Fields (Sec 168)
            StandardFieldRow("1. COIN", analysis.coin)
            StandardFieldRow("2. TRADING PAIR", analysis.tradingPair)
            StandardFieldRow("3. DATA STATUS", analysis.dataStatus.label)
            StandardFieldRow(
                "4. CURRENT PRICE",
                analysis.currentPrice?.let { "${analysis.currentQuoteAsset} %,.2f".format(it) } ?: UNAVAILABLE_FIELD_TEXT
            )
            StandardFieldRow("5. MARKET TREND", analysis.marketTrend)
            StandardFieldRow("6. CLASSIFICATION", analysis.classification.labelEn)
            StandardFieldRow("7. SETUP SCORE", analysis.setupScore?.let { "%.1f / 100 (Skor Kualiti, bukan probabiliti)".format(it) } ?: UNAVAILABLE_FIELD_TEXT)
            StandardFieldRow(
                "8. VALIDATED PROBABILITY",
                "${analysis.validatedProbability.displayLabel} — ${analysis.validatedProbability.validationNote}"
            )
            StandardFieldRow("9. FORECAST HORIZON", "${analysis.forecastHorizonHours} jam / hours")
            StandardFieldRow("10. POTENTIAL ENTRY ZONE", analysis.potentialEntryZone)
            StandardFieldRow("11. TARGET", analysis.targetPrice)
            StandardFieldRow("12. INVALIDATION LEVEL", analysis.invalidationLevel)
            StandardFieldRow(
                "13. ESTIMATED NET RISK-REWARD",
                analysis.estimatedNetRiskReward?.let { rr ->
                    "%.2f:1 (Yuran %.0fbps + Spread %.1fbps + Gelinciran %.0fbps)%s".format(
                        rr.netRewardToRiskRatio,
                        rr.estimatedFeeBps,
                        rr.estimatedSpreadBps,
                        rr.estimatedSlippageBps,
                        if (rr.passed) " [LULUS]" else " [DITOLAK: ${rr.rejectionReason}]"
                    )
                } ?: UNAVAILABLE_FIELD_TEXT
            )
            StandardFieldRow(
                "14. SUPPORTING EVIDENCE",
                if (analysis.supportingEvidence.isEmpty()) UNAVAILABLE_FIELD_TEXT else analysis.supportingEvidence.joinToString(" • ")
            )
            StandardFieldRow(
                "15. OPPOSING EVIDENCE",
                if (analysis.opposingEvidence.isEmpty()) UNAVAILABLE_FIELD_TEXT else analysis.opposingEvidence.joinToString(" • ")
            )
            StandardFieldRow("16. NEWS IMPACT", analysis.newsImpact)
            StandardFieldRow(
                "17. MAIN RISKS",
                if (analysis.mainRisks.isEmpty()) UNAVAILABLE_FIELD_TEXT else analysis.mainRisks.joinToString(" • ")
            )
            StandardFieldRow("18. FINAL REASONING", analysis.finalReasoning)
            StandardFieldRow("• BTC COMPARISON", analysis.btcComparisonNote)
            StandardFieldRow("• RANKING REASONS", analysis.rankingReasons.joinToString(" • "))

            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onRecordPaperSignal,
                    enabled = analysis.classification != CoinClassification.INSUFFICIENT_DATA && analysis.currentPrice != null,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("record_paper_signal_${analysis.tradingPair}")
                ) {
                    Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (lang == AppLanguage.BM) "Rekod Signal" else "Record Signal", maxLines = 1)
                }
                OutlinedButton(
                    onClick = onOpenChart,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("open_chart_${analysis.tradingPair}")
                ) {
                    Text(if (lang == AppLanguage.BM) "Buka Carta" else "Open Chart", maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun StandardFieldRow(label: String, value: String) {
    Column(modifier = Modifier.padding(vertical = 3.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
