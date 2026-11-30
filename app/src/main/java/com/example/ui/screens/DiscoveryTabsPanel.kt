package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.PaperSignalEntity
import com.example.data.local.ScannerAlertEntity
import com.example.data.model.AppLanguage
import com.example.data.model.ChartTimeframe
import com.example.data.model.CoinDiscoveryAnalysis
import com.example.data.model.CoinDiscoveryScanSummary
import com.example.data.model.PerformanceDashboardSummary
import com.example.data.model.ScanFrequency
import com.example.data.model.ScanRiskTolerance
import com.example.data.model.UserScanConfig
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
import com.example.ui.viewmodel.LunoUiState

@Composable
fun DailyReportAndBearishSection(
    lang: AppLanguage,
    timezoneId: String,
    summary: CoinDiscoveryScanSummary?,
    onSelectPairForChart: (String) -> Unit
) {
    if (summary == null) {
        InstitutionalCard {
            Text(
                text = if (lang == AppLanguage.BM) {
                    "Jalankan imbasan pasaran Luno untuk menjana Laporan Peluang Harian (A–G) & Radar Bearish."
                } else {
                    "Run a Luno market scan to generate the Daily Opportunity Report (A–G) & Bearish Radar."
                },
                style = MaterialTheme.typography.bodyMedium
            )
        }
        return
    }

    val report = summary.dailyReport
    val isNoTrade = report.overallActionLabel == "NO-TRADE"

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ProHeroSurface(glowColor = if (isNoTrade) AmberWarning else EmeraldVerified) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (lang == AppLanguage.BM) "Laporan Peluang Harian (A–G)" else "Daily Opportunity Report (A–G)",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = LunoStrings.formatUtcOrLocal(report.generatedAtUtcMs, timezoneId),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    color = (if (isNoTrade) AmberWarning else EmeraldVerified).copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, (if (isNoTrade) AmberWarning else EmeraldVerified).copy(alpha = 0.5f)),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = report.overallActionLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isNoTrade) AmberWarning else EmeraldVerified,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = "E. ${if (lang == AppLanguage.BM) "Keadaan Pasaran Keseluruhan" else "Overall Market Condition"}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold
            )
            Text(report.overallMarketCondition, style = MaterialTheme.typography.bodySmall)
        }

        // Section A: Best bullish opportunities
        ReportBucketCard(
            title = if (lang == AppLanguage.BM) "A. Peluang Bullish Terbaik" else "A. Best Bullish Opportunities",
            emptyText = if (lang == AppLanguage.BM) "Tiada calon BUY memenuhi syarat R:R & kualiti (NO-TRADE)." else "No BUY candidates met R:R & quality gates (NO-TRADE).",
            accentColor = EmeraldVerified,
            items = report.bestBullishOpportunities,
            onSelectPair = onSelectPairForChart
        )

        // Section B: Best bearish / risk candidates (Radar Bearish)
        ReportBucketCard(
            title = if (lang == AppLanguage.BM) "B. Radar Peluang Bearish / Risiko Teratas" else "B. Bearish Opportunity & Risk Radar",
            emptyText = if (lang == AppLanguage.BM) "Tiada isyarat pecahan/pengurangan pendedahan yang disahkan." else "No confirmed bearish breakdown/reduction setups.",
            accentColor = CoralDanger,
            items = report.bestBearishRiskCandidates,
            onSelectPair = onSelectPairForChart
        )

        // Section C: Watchlist coins
        ReportBucketCard(
            title = if (lang == AppLanguage.BM) "C. Syiling Watchlist / Tunggu Pengesahan" else "C. Watchlist / Awaiting Confirmation",
            emptyText = if (lang == AppLanguage.BM) "Tiada syiling dalam senarai pantau buat masa ini." else "No watchlist setups at this time.",
            accentColor = CyanInfo,
            items = report.watchlistCoins,
            onSelectPair = onSelectPairForChart
        )

        // Section D: Avoid coins
        ReportBucketCard(
            title = if (lang == AppLanguage.BM) "D. Syiling Untuk Dielakkan (Spread/Kecairan/Risiko)" else "D. Coins to Avoid",
            emptyText = if (lang == AppLanguage.BM) "Tiada pasangan diklasifikasikan AVOID." else "No pairs classified AVOID.",
            accentColor = AmberWarning,
            items = report.avoidCoins,
            onSelectPair = onSelectPairForChart
        )

        // Section F: Verified positive & negative news
        InstitutionalCard {
            SectionHeaderRow(
                title = if (lang == AppLanguage.BM) "F. Berita Positif & Negatif Disahkan" else "F. Verified Positive & Negative News",
                icon = Icons.Filled.Shield,
                iconTint = CyanInfo
            )
            Text(
                text = if (lang == AppLanguage.BM) "Positif:" else "Positive:",
                style = MaterialTheme.typography.labelMedium,
                color = EmeraldVerified,
                fontWeight = FontWeight.Bold
            )
            report.verifiedPositiveNews.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
            Spacer(Modifier.height(6.dp))
            Text(
                text = if (lang == AppLanguage.BM) "Negatif:" else "Negative:",
                style = MaterialTheme.typography.labelMedium,
                color = CoralDanger,
                fontWeight = FontWeight.Bold
            )
            report.verifiedNegativeNews.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
        }

        // Section G: Data quality & limitations
        InstitutionalCard(accentColor = AmberWarning.copy(alpha = 0.5f)) {
            SectionHeaderRow(
                title = if (lang == AppLanguage.BM) "G. Kualiti Data & Had Analisis" else "G. Data Quality & Limitations",
                icon = Icons.Filled.Warning,
                iconTint = AmberWarning
            )
            report.dataQualityAndLimitations.forEach {
                Text("• $it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun ReportBucketCard(
    title: String,
    emptyText: String,
    accentColor: androidx.compose.ui.graphics.Color,
    items: List<CoinDiscoveryAnalysis>,
    onSelectPair: (String) -> Unit
) {
    InstitutionalCard(accentColor = accentColor.copy(alpha = 0.6f)) {
        Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = accentColor)
        Spacer(Modifier.height(6.dp))
        if (items.isEmpty()) {
            Text(emptyText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            items.forEach { item ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .clickable { onSelectPair(item.tradingPair) },
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${item.tradingPair} (${item.classification.labelEn})",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Skor ${item.setupScore?.toInt() ?: "-"} | Rank ${item.rankScore.toInt()}",
                                style = MaterialTheme.typography.labelSmall,
                                color = accentColor,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (item.bearishRadarReasons.isNotEmpty()) {
                            Text(
                                text = item.bearishRadarReasons.joinToString(" • "),
                                style = MaterialTheme.typography.bodySmall,
                                color = CoralDanger
                            )
                        } else {
                            Text(
                                text = item.finalReasoning,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun WatchlistAndAlertsSection(
    state: LunoUiState,
    alerts: List<ScannerAlertEntity>,
    onToggleWatchlist: (String) -> Unit,
    onMarkAlertRead: (String) -> Unit,
    onMarkAllAlertsRead: () -> Unit,
    onSelectPair: (String) -> Unit
) {
    val lang = state.language
    val watchlistPairs = state.userScanConfig.watchlistPairs
    val analysesByPair = state.discoveryScanSummary?.analyses?.associateBy { it.tradingPair }.orEmpty()
    var customWatchInput by remember { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Sec 159: Watchlist Intelligence
        InstitutionalCard(elevated = true, accentColor = CyanInfo) {
            SectionHeaderRow(
                title = if (lang == AppLanguage.BM) "Kepintaran Watchlist (Seksyen 159)" else "Watchlist Intelligence (Sec 159)",
                subtitle = "${watchlistPairs.size} ${if (lang == AppLanguage.BM) "pasangan dipantau" else "pairs tracked"}",
                icon = Icons.Filled.Bookmark,
                iconTint = CyanInfo
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = customWatchInput,
                    onValueChange = { customWatchInput = it.uppercase() },
                    label = { Text(if (lang == AppLanguage.BM) "Tambah Pasangan (cth. ADAMYR)" else "Add Pair (e.g. ADAMYR)") },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("watchlist_add_input")
                )
                Button(
                    onClick = {
                        if (customWatchInput.isNotBlank()) {
                            onToggleWatchlist(customWatchInput)
                            customWatchInput = ""
                        }
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("watchlist_add_button")
                ) {
                    Text(if (lang == AppLanguage.BM) "Tambah" else "Add")
                }
            }
            Spacer(Modifier.height(10.dp))

            if (watchlistPairs.isEmpty()) {
                Text(
                    text = if (lang == AppLanguage.BM) "Senarai watchlist kosong." else "Watchlist is empty.",
                    style = MaterialTheme.typography.bodySmall
                )
            } else {
                watchlistPairs.forEach { pair ->
                    val item = analysesByPair[pair]
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .clickable { onSelectPair(pair) },
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(pair, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                OutlinedButton(
                                    onClick = { onToggleWatchlist(pair) },
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Text(if (lang == AppLanguage.BM) "Buang" else "Remove")
                                }
                            }
                            if (item != null) {
                                Text(
                                    text = "${item.classification.labelEn} • ${item.marketTrend}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "Zon Masuk: ${item.potentialEntryZone} | Sasaran: ${item.targetPrice} | Batal: ${item.invalidationLevel}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "Berita: ${item.newsImpact}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                Text(
                                    text = if (lang == AppLanguage.BM) "Imbas pasaran untuk memuatkan analisis watchlist terkini." else "Run discovery scan to populate watchlist intelligence.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        // Sec 161: Intelligent Alert System
        val unreadCount = alerts.count { !it.isRead }
        InstitutionalCard(accentColor = AmberWarning) {
            SectionHeaderRow(
                title = if (lang == AppLanguage.BM) "Sistem Amaran Pintar (Dinyahduplikasi)" else "Intelligent Deduplicated Alerts",
                subtitle = "$unreadCount ${if (lang == AppLanguage.BM) "belum dibaca" else "unread"} • ${alerts.size} total",
                icon = Icons.Filled.NotificationsActive,
                iconTint = AmberWarning,
                trailing = {
                    if (unreadCount > 0) {
                        OutlinedButton(
                            onClick = onMarkAllAlertsRead,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("alerts_mark_all_read")
                        ) {
                            Text(if (lang == AppLanguage.BM) "Tanda Semua" else "Read All")
                        }
                    }
                }
            )
            if (alerts.isEmpty()) {
                Text(
                    text = if (lang == AppLanguage.BM) "Tiada amaran dicetuskan lagi. Amaran tidak akan berulang bagi keadaan sama." else "No alerts triggered yet. Unchanged conditions never repeat alerts.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                alerts.take(25).forEach { alert ->
                    val sevColor = when (alert.severity) {
                        "CRITICAL" -> CoralDanger
                        "WARNING" -> AmberWarning
                        else -> CyanInfo
                    }
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .clickable { onMarkAlertRead(alert.alertId) }
                            .testTag("alert_card_${alert.alertId}"),
                        color = if (alert.isRead) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f)
                        else sevColor.copy(alpha = 0.10f),
                        border = BorderStroke(1.dp, sevColor.copy(alpha = if (alert.isRead) 0.25f else 0.55f)),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = alert.title,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = sevColor
                                )
                                Text(
                                    text = if (alert.isRead) "DIBACA" else "BAHARU",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (alert.isRead) MaterialTheme.colorScheme.onSurfaceVariant else sevColor,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(alert.message, style = MaterialTheme.typography.bodySmall)
                            Text(
                                text = "${alert.alertType} • ${LunoStrings.formatUtcOrLocal(alert.createdAtUtcMs, state.timezoneId)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PerformanceAndPaperSignalsSection(
    state: LunoUiState,
    signals: List<PaperSignalEntity>,
    summary: PerformanceDashboardSummary,
    onEvaluateSignalsNow: () -> Unit
) {
    val lang = state.language
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ProHeroSurface(glowColor = IndigoAccent) {
            SectionHeaderRow(
                title = if (lang == AppLanguage.BM) "Papan Pemuka Prestasi Cadangan (Sec 163)" else "Recommendation Performance Dashboard",
                subtitle = summary.statusNote,
                icon = Icons.Filled.Assessment,
                iconTint = IndigoAccent
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MetricStatPill(
                    label = "WIN RATE",
                    value = summary.winRatePct?.let { "%.1f%%".format(it) } ?: "N/A",
                    valueColor = EmeraldVerified,
                    modifier = Modifier.weight(1f)
                )
                MetricStatPill(
                    label = "PROFIT FACTOR",
                    value = summary.profitFactor?.let { "%.2f".format(it) } ?: "N/A",
                    modifier = Modifier.weight(1f)
                )
                MetricStatPill(
                    label = "MAX DD",
                    value = summary.maxDrawdownPct?.let { "%.1f%%".format(it) } ?: "N/A",
                    valueColor = CoralDanger,
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MetricStatPill(
                    label = "BRIER",
                    value = summary.brierScore?.let { "%.3f".format(it) } ?: "N/A",
                    valueColor = CyanInfo,
                    modifier = Modifier.weight(1f)
                )
                MetricStatPill(
                    label = "LOG LOSS",
                    value = summary.logLoss?.let { "%.3f".format(it) } ?: "N/A",
                    modifier = Modifier.weight(1f)
                )
                MetricStatPill(
                    label = "FALSE POS",
                    value = summary.falsePositiveRatePct?.let { "%.1f%%".format(it) } ?: "N/A",
                    valueColor = AmberWarning,
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Purata Untung: ${summary.averageGainPct?.let { "%+.2f%%".format(it) } ?: "N/A"} | " +
                    "Purata Rugi: ${summary.averageLossPct?.let { "%+.2f%%".format(it) } ?: "N/A"} | " +
                    "Ralat Kalibrasi: ${summary.calibrationError?.let { "%.1f%%".format(it * 100.0) } ?: "N/A"}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "${summary.evaluationPeriodNote} • ${summary.costAssumptionNote}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
            Button(
                onClick = onEvaluateSignalsNow,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("evaluate_paper_signals_button")
            ) {
                Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (lang == AppLanguage.BM) "Nilai Signal Tamat Tempoh" else "Evaluate Expired Paper Signals")
            }
        }

        if (summary.byCoin.isNotEmpty() || summary.byRegime.isNotEmpty()) {
            InstitutionalCard {
                SectionHeaderRow(
                    title = if (lang == AppLanguage.BM) "Pecahan Mengikut Syiling & Regim" else "Breakdown by Coin & Regime",
                    icon = Icons.Filled.Analytics
                )
                summary.byCoin.forEach { row ->
                    Text(
                        text = "• ${row.label}: n=${row.sampleSize} | Win=${row.winRatePct?.let { "%.0f%%".format(it) } ?: "-"} | Pulangan=${row.avgReturnPct?.let { "%+.2f%%".format(it) } ?: "-"}",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                if (summary.byRegime.isNotEmpty()) {
                    HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                    summary.byRegime.forEach { row ->
                        Text(
                            text = "• ${row.label}: n=${row.sampleSize} | Win=${row.winRatePct?.let { "%.0f%%".format(it) } ?: "-"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Sec 162: Immutable Paper Signal Tracker Log (zero delete option)
        InstitutionalCard {
            SectionHeaderRow(
                title = if (lang == AppLanguage.BM) "Penjejak Signal Kertas Kekal (Sec 162)" else "Immutable Paper Signal Tracker (Sec 162)",
                subtitle = if (lang == AppLanguage.BM) "Rekod gagal tidak boleh dipadamkan • Simulasi kertas sahaja" else "Failed signals cannot be deleted • Paper simulation only",
                icon = Icons.Filled.Shield,
                iconTint = EmeraldVerified
            )
            if (signals.isEmpty()) {
                Text(
                    text = if (lang == AppLanguage.BM) "Belum ada signal kertas direkodkan daripada Pengimbas Syiling." else "No paper signals recorded from the Coin Scanner yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                signals.take(30).forEach { sig ->
                    val statusColor = when (sig.outcomeStatus) {
                        "HIT" -> EmeraldVerified
                        "MISSED", "INVALIDATED" -> CoralDanger
                        "EXPIRED_UNAVAILABLE" -> AmberWarning
                        else -> CyanInfo
                    }
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.45f)),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${sig.pair} • ${sig.classification}",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = sig.outcomeStatus,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = statusColor,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = "Rujukan: ${"%,.2f".format(sig.referencePrice)} | Sasaran: ${"%,.2f".format(sig.targetPrice)} | Batal: ${"%,.2f".format(sig.invalidationPrice)}",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Text(
                                text = "Probabiliti: ${sig.validatedProbability?.let { "%.1f%%".format(it * 100.0) } ?: "[PROBABILITY NOT VALIDATED]"} • Skor Setup: ${sig.setupScore?.toInt() ?: "-"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (sig.netReturnPctAfterCosts != null) {
                                Text(
                                    text = "Pulangan Bersih (selepas kos): ${"%+.2f%%".format(sig.netReturnPctAfterCosts)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (sig.netReturnPctAfterCosts >= 0) EmeraldVerified else CoralDanger,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UserScanControlsSection(
    lang: AppLanguage,
    config: UserScanConfig,
    onSaveConfig: (UserScanConfig) -> Unit
) {
    var universeText by remember(config.selectedUniversePairs) {
        mutableStateOf(config.selectedUniversePairs.joinToString(", "))
    }
    var selectedTf by remember(config.preferredTimeframe) { mutableStateOf(config.preferredTimeframe) }
    var minLiqText by remember(config.minLiquidityMyr) { mutableStateOf(config.minLiquidityMyr.toInt().toString()) }
    var maxSpreadText by remember(config.maxAcceptableSpreadBps) { mutableStateOf(config.maxAcceptableSpreadBps.toInt().toString()) }
    var riskTol by remember(config.riskTolerance) { mutableStateOf(config.riskTolerance) }
    var horizonText by remember(config.forecastHorizonHours) { mutableStateOf(config.forecastHorizonHours.toString()) }
    var scanFreq by remember(config.scanFrequency) { mutableStateOf(config.scanFrequency) }

    InstitutionalCard(elevated = true) {
        SectionHeaderRow(
            title = if (lang == AppLanguage.BM) "Kawalan Imbasan Pengguna (Sec 164)" else "User Scan Controls (Sec 164)",
            subtitle = if (lang == AppLanguage.BM) "Tetapan anda disimpan kekal tanpa ditindih secara senyap." else "Settings persist without silent overrides.",
            icon = Icons.Filled.Tune
        )

        OutlinedTextField(
            value = universeText,
            onValueChange = { universeText = it.uppercase() },
            label = { Text(if (lang == AppLanguage.BM) "Alam Semesta Syiling (kosong = semua Luno aktif)" else "Coin Universe (empty = all active Luno pairs)") },
            placeholder = { Text("XBTMYR, ETHMYR, SOLMYR, XRPMYR") },
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("scan_config_universe_input")
        )
        Spacer(Modifier.height(10.dp))

        Text(
            text = if (lang == AppLanguage.BM) "Rangka Masa Pilihan" else "Preferred Timeframe",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ChartTimeframe.entries.forEach { tf ->
                FilterChip(
                    selected = selectedTf == tf,
                    onClick = { selectedTf = tf },
                    label = { Text(tf.label) }
                )
            }
        }
        Spacer(Modifier.height(8.dp))

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = minLiqText,
                onValueChange = { minLiqText = it.filter { ch -> ch.isDigit() } },
                label = { Text(if (lang == AppLanguage.BM) "Min Kecairan (MYR)" else "Min Liquidity (MYR)") },
                singleLine = true,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = maxSpreadText,
                onValueChange = { maxSpreadText = it.filter { ch -> ch.isDigit() } },
                label = { Text(if (lang == AppLanguage.BM) "Maks Spread (bps)" else "Max Spread (bps)") },
                singleLine = true,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(Modifier.height(8.dp))

        OutlinedTextField(
            value = horizonText,
            onValueChange = { horizonText = it.filter { ch -> ch.isDigit() } },
            label = { Text(if (lang == AppLanguage.BM) "Tempoh Ramalan (Jam)" else "Forecast Horizon (Hours)") },
            singleLine = true,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(10.dp))

        Text(
            text = if (lang == AppLanguage.BM) "Toleransi Risiko & Min R:R" else "Risk Tolerance & Min R:R",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ScanRiskTolerance.entries.forEach { tol ->
                FilterChip(
                    selected = riskTol == tol,
                    onClick = { riskTol = tol },
                    label = { Text(if (lang == AppLanguage.BM) tol.labelBm else tol.labelEn) }
                )
            }
        }
        Spacer(Modifier.height(8.dp))

        Text(
            text = if (lang == AppLanguage.BM) "Kekerapan Imbasan" else "Scan Frequency",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ScanFrequency.entries.forEach { freq ->
                FilterChip(
                    selected = scanFreq == freq,
                    onClick = { scanFreq = freq },
                    label = { Text(if (lang == AppLanguage.BM) freq.labelBm else freq.labelEn) }
                )
            }
        }
        Spacer(Modifier.height(12.dp))

        Button(
            onClick = {
                val parsedUniverse = universeText
                    .split(",", " ", "\n")
                    .map { it.trim().uppercase() }
                    .filter { it.isNotBlank() }
                    .distinct()
                onSaveConfig(
                    config.copy(
                        selectedUniversePairs = parsedUniverse,
                        preferredTimeframe = selectedTf,
                        minLiquidityMyr = minLiqText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: config.minLiquidityMyr,
                        maxAcceptableSpreadBps = maxSpreadText.toDoubleOrNull()?.coerceAtLeast(5.0) ?: config.maxAcceptableSpreadBps,
                        riskTolerance = riskTol,
                        forecastHorizonHours = horizonText.toIntOrNull()?.coerceIn(1, 336) ?: config.forecastHorizonHours,
                        scanFrequency = scanFreq
                    )
                )
            },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("discovery_save_config_button")
        ) {
            Text(if (lang == AppLanguage.BM) "Simpan Tetapan Imbasan" else "Save Scan Preferences")
        }
    }
}
