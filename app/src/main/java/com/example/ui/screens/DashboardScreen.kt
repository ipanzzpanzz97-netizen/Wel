package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.filled.TrackChanges
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.ForecastEntity
import com.example.data.model.AppLanguage
import com.example.data.model.DataQualityState
import com.example.domain.analytics.CalibrationSummary
import com.example.ui.components.DataQualityBadge
import com.example.ui.components.InstitutionalCard
import com.example.ui.components.MetricStatPill
import com.example.ui.components.ProHeroSurface
import com.example.ui.components.ScoreArcGauge
import com.example.ui.components.SectionHeaderRow
import com.example.ui.components.SparklineChart
import com.example.ui.i18n.LunoStrings
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.CyanInfo
import com.example.ui.theme.EmeraldVerified
import com.example.ui.viewmodel.LunoUiState

@Composable
fun DashboardScreen(
    state: LunoUiState,
    calibration: CalibrationSummary,
    forecasts: List<ForecastEntity>,
    onSelectPair: (String) -> Unit,
    onRefresh: () -> Unit,
    onOpenChart: () -> Unit,
    onOpenAiChart: () -> Unit = {},
    onOpenAiResearch: () -> Unit,
    onOpenNews: () -> Unit,
    onOpenForecasts: () -> Unit,
    onOpenPaperSim: () -> Unit = {},
    onOpenApiSettings: () -> Unit = {},
    onOpenDiscovery: () -> Unit = {},
    onOpenQuantum: () -> Unit = {}
) {
    val lang = state.language
    val selectedTicker = state.tickers.find { it.pair == state.selectedPair }
    val candleCloses = state.candles.takeLast(36).map { it.close }
    val isUp = candleCloses.size >= 2 && candleCloses.last() >= candleCloses.first()
    val trendColor = if (isUp) EmeraldVerified else CyanInfo

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Pro Terminal Hero Command Card
        item {
            ProHeroSurface(glowColor = trendColor) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = "LUNO SPOT",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = state.selectedPair,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        DataQualityBadge(
                            state = state.qualityAudit?.overallState
                                ?: selectedTicker?.qualityState
                                ?: DataQualityState.UNAVAILABLE
                        )
                        IconButton(
                            onClick = onRefresh,
                            modifier = Modifier.testTag("dashboard_refresh_button")
                        ) {
                            if (state.isLoadingMarkets) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(
                                    imageVector = Icons.Filled.Refresh,
                                    contentDescription = LunoStrings.refresh(lang)
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                if (selectedTicker != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1.2f)) {
                            Text(
                                text = "${selectedTicker.quoteAsset} ${"%,.2f".format(selectedTicker.lastPrice)}",
                                style = MaterialTheme.typography.displaySmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "${if (lang == AppLanguage.BM) "Segerak" else "Synced"} ${LunoStrings.formatUtcOrLocal(state.lastSyncUtcMs, state.timezoneId)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        if (candleCloses.size >= 2) {
                            SparklineChart(
                                values = candleCloses,
                                lineColor = trendColor,
                                modifier = Modifier
                                    .weight(0.8f)
                                    .height(54.dp)
                                    .padding(start = 10.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MetricStatPill(
                            label = "BID",
                            value = "%,.0f".format(selectedTicker.bidPrice),
                            valueColor = EmeraldVerified,
                            modifier = Modifier.weight(1f)
                        )
                        MetricStatPill(
                            label = "ASK",
                            value = "%,.0f".format(selectedTicker.askPrice),
                            valueColor = CoralDanger,
                            modifier = Modifier.weight(1f)
                        )
                        MetricStatPill(
                            label = "SPREAD",
                            value = "${"%.1f".format(selectedTicker.spreadBps)} bps",
                            modifier = Modifier.weight(1f)
                        )
                        MetricStatPill(
                            label = "VOL 24J",
                            value = "${"%.1f".format(selectedTicker.volume24hBase)}",
                            modifier = Modifier.weight(1f)
                        )
                    }
                } else {
                    Text(
                        text = state.marketError ?: if (lang == AppLanguage.BM) "Suapan harga langsung Luno belum diperoleh." else "Live Luno feed unavailable.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = CoralDanger
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = onOpenAiResearch,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("dashboard_open_ai_button")
                    ) {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (lang == AppLanguage.BM) "Riset AI" else "AI Research", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onOpenChart,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("dashboard_open_chart_button")
                    ) {
                        Icon(Icons.Filled.ShowChart, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (lang == AppLanguage.BM) "Carta & Visi" else "Chart & Vision", maxLines = 1)
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onOpenAiChart() }
                            .testTag("dashboard_open_ai_chart_shortcut")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 9.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.Timeline, contentDescription = null, tint = CyanInfo, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (lang == AppLanguage.BM) "Carta AI" else "AI Chart",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onOpenPaperSim() }
                            .testTag("dashboard_open_paper_shortcut")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 9.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.AccountBalanceWallet, contentDescription = null, tint = AmberWarning, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (lang == AppLanguage.BM) "Simulasi" else "Paper Sim",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onOpenDiscovery() }
                            .testTag("dashboard_open_discovery_shortcut")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 9.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.Radar, contentDescription = null, tint = EmeraldVerified, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (lang == AppLanguage.BM) "Radar Luno" else "Discovery",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onOpenQuantum() }
                            .testTag("dashboard_open_quantum_shortcut")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 9.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = CyanInfo, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "Quantum",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onOpenApiSettings() }
                            .testTag("dashboard_open_api_shortcut")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 9.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.Settings, contentDescription = null, tint = EmeraldVerified, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (lang == AppLanguage.BM) "API" else "API",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        // 2. Pro Watchlist Strip
        if (state.tickers.isNotEmpty()) {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(state.tickers.take(10), key = { it.pair }) { t ->
                        val selected = t.pair == state.selectedPair
                        Surface(
                            modifier = Modifier
                                .clickable { onSelectPair(t.pair) }
                                .testTag("pair_chip_${t.pair}"),
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                            } else {
                                MaterialTheme.colorScheme.surface
                            },
                            border = BorderStroke(
                                1.dp,
                                if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
                                else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                            )
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                                Text(
                                    text = t.pair,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${t.quoteAsset} ${"%,.2f".format(t.lastPrice)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${"%.1f".format(t.spreadBps)} bps",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        // 3. Setup Quality Score Ring Gauge + Regime Card
        item {
            InstitutionalCard(elevated = true) {
                SectionHeaderRow(
                    title = LunoStrings.setupScoreLabel(lang),
                    subtitle = state.indicators?.regime?.let { if (lang == AppLanguage.BM) it.labelBm else it.labelEn }
                        ?: if (lang == AppLanguage.BM) "Menunggu lilin OHLCV" else "Waiting for OHLCV candles",
                    icon = Icons.Filled.Analytics
                )

                val score = state.setupScore
                if (score != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ScoreArcGauge(
                            score = score.totalScore,
                            isIncomplete = score.isIncomplete
                        )
                        Spacer(Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = state.indicators?.structureSummary ?: "Struktur sedang dinilai",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "${if (lang == AppLanguage.BM) "Liputan Bukti" else "Coverage"}: ${score.coveragePercent.toInt()}%${if (score.isIncomplete) " • INCOMPLETE" else ""}",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (score.isIncomplete) AmberWarning else EmeraldVerified
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = score.disclaimer,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    Text(
                        text = if (lang == AppLanguage.BM) "Skor belum dikira." else "Score not computed yet.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }

        // 4. Dual-Model Pipeline Telemetry & Calibration Cards
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                InstitutionalCard(
                    modifier = Modifier.weight(1f),
                    accentColor = EmeraldVerified
                ) {
                    SectionHeaderRow(
                        title = if (lang == AppLanguage.BM) "Penghalaan AI" else "AI Routing",
                        icon = Icons.Filled.Hub,
                        iconTint = EmeraldVerified
                    )
                    val routine = state.providers.find { it.isRoutineDefault && it.enabled }
                    Text(
                        text = "S1: ${routine?.displayName ?: "Deterministik"}",
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "S3: Gemini (${state.geminiCallsToday}/${state.geminiDailyLimit})",
                        style = MaterialTheme.typography.labelMedium,
                        color = EmeraldVerified
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Rate Bucket: ${state.rateLimiterTokens}/240",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                InstitutionalCard(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onOpenForecasts() }
                        .testTag("dashboard_calibration_card"),
                    accentColor = CyanInfo
                ) {
                    SectionHeaderRow(
                        title = if (lang == AppLanguage.BM) "Kalibrasi" else "Calibration",
                        icon = Icons.Filled.TrackChanges,
                        iconTint = CyanInfo
                    )
                    Text(
                        text = "${forecasts.size} ${if (lang == AppLanguage.BM) "rekod kekal" else "records"}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = calibration.directionalAccuracyPct?.let { "Ketepatan: %.1f%%".format(it) }
                            ?: if (lang == AppLanguage.BM) "Sampel < 3" else "Sample < 3",
                        style = MaterialTheme.typography.labelMedium,
                        color = CyanInfo
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "${calibration.pendingCount} ${if (lang == AppLanguage.BM) "menunggu" else "pending"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // 5. Recent Sanitized News Preview
        item {
            InstitutionalCard {
                SectionHeaderRow(
                    title = if (lang == AppLanguage.BM) "Berita & Pemangkin Terkini" else "Verified News Feed",
                    subtitle = if (lang == AppLanguage.BM) "Ditapis daripada suntikan prompt" else "Prompt-injection sanitized",
                    icon = Icons.Filled.Newspaper,
                    trailing = {
                        OutlinedButton(
                            onClick = onOpenNews,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.testTag("dashboard_view_news_button")
                        ) {
                            Text(if (lang == AppLanguage.BM) "Semua" else "All")
                        }
                    }
                )
                if (state.news.isEmpty()) {
                    Text(
                        text = state.newsError ?: if (lang == AppLanguage.BM) "Tiada berita dimuatkan." else "No news loaded.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    state.news.take(3).forEach { item ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .clickable { onOpenNews() },
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = item.publisher.uppercase(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = LunoStrings.formatUtcOrLocal(item.publishedAtUtcMs, state.timezoneId),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = item.headline,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
