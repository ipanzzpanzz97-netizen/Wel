package com.example.ui.screens

import android.graphics.Paint
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.filled.TrendingDown
import androidx.compose.material.icons.filled.TrendingFlat
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AppLanguage
import com.example.data.model.ChartTimeframe
import com.example.data.model.DataQualityState
import com.example.data.model.MarketRegime
import com.example.data.model.OhlcvCandle
import com.example.ui.components.DataQualityBadge
import com.example.ui.components.InstitutionalCard
import com.example.ui.components.MetricStatPill
import com.example.ui.components.SectionHeaderRow
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.CyanInfo
import com.example.ui.theme.EmeraldVerified
import com.example.ui.viewmodel.LunoUiState
import kotlin.math.abs

@Composable
fun ChartModeSwitcherBar(
    selectedIsAiChart: Boolean,
    lang: AppLanguage,
    onSelectMarketChart: () -> Unit,
    onSelectAiChart: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Surface(
                color = if (!selectedIsAiChart) MaterialTheme.colorScheme.surface else Color.Transparent,
                shape = RoundedCornerShape(9.dp),
                border = if (!selectedIsAiChart) BorderStroke(1.dp, MaterialTheme.colorScheme.outline) else null,
                modifier = Modifier
                    .weight(1f)
                    .clickable { onSelectMarketChart() }
                    .testTag("switch_market_chart")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.ShowChart,
                        contentDescription = null,
                        tint = if (!selectedIsAiChart) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (lang == AppLanguage.BM) "Carta Pasaran" else "Market Chart",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (!selectedIsAiChart) FontWeight.Bold else FontWeight.Medium,
                        color = if (!selectedIsAiChart) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Surface(
                color = if (selectedIsAiChart) MaterialTheme.colorScheme.surface else Color.Transparent,
                shape = RoundedCornerShape(9.dp),
                border = if (selectedIsAiChart) BorderStroke(1.dp, MaterialTheme.colorScheme.outline) else null,
                modifier = Modifier
                    .weight(1f)
                    .clickable { onSelectAiChart() }
                    .testTag("switch_ai_projection_chart")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.Timeline,
                        contentDescription = null,
                        tint = if (selectedIsAiChart) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (lang == AppLanguage.BM) "Carta Jangkaan AI" else "AI Forecast Chart",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (selectedIsAiChart) FontWeight.Bold else FontWeight.Medium,
                        color = if (selectedIsAiChart) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun AiProjectionChartScreen(
    state: LunoUiState,
    onSelectTimeframe: (ChartTimeframe) -> Unit,
    onRunAiForecast: () -> Unit,
    onOpenMarketChart: () -> Unit,
    onOpenAiResearch: () -> Unit,
    onOpenApiSettings: () -> Unit = {},
    onOpenQuantum: () -> Unit = {}
) {
    val lang = state.language
    val candles = remember(state.candles) { state.candles.takeLast(36) }
    val currentPrice = state.tickers.find { it.pair == state.selectedPair }?.lastPrice
        ?: candles.lastOrNull()?.close
        ?: 0.0

    val reportForPair = state.latestReport?.takeIf { it.pair == state.selectedPair }
    val quantumForPair = state.quantumReport?.takeIf { it.pair == state.selectedPair }
    // Keep Intraday (15m/1h/4h) strictly decoupled from 24h/7d historical bias
    val matchedQuantumHorizon = quantumForPair?.let { q ->
        val mappedHorizon = when (state.selectedTimeframe) {
            ChartTimeframe.M1, ChartTimeframe.M5, ChartTimeframe.M15 -> com.example.data.model.QuantumHorizon.M15
            ChartTimeframe.M30, ChartTimeframe.H1 -> com.example.data.model.QuantumHorizon.H1
            ChartTimeframe.H4 -> com.example.data.model.QuantumHorizon.H4
            ChartTimeframe.D1 -> com.example.data.model.QuantumHorizon.H24
        }
        q.horizonForecasts.find { it.horizon == mappedHorizon }
    }

    val direction = when {
        matchedQuantumHorizon != null -> {
            val probs = matchedQuantumHorizon.probabilities
            when {
                probs.directionalBullishPct > probs.directionalBearishPct && probs.directionalBullishPct >= probs.directionalNeutralPct -> "NAIK"
                probs.directionalBearishPct > probs.directionalBullishPct && probs.directionalBearishPct >= probs.directionalNeutralPct -> "TURUN"
                else -> "MENDATAR"
            }
        }
        reportForPair != null -> reportForPair.predictedDirection
        else -> when (state.indicators?.regime) {
            MarketRegime.TRENDING_UP -> "NAIK"
            MarketRegime.TRENDING_DOWN -> "TURUN"
            else -> "MENDATAR"
        }
    }

    val targetPrice = matchedQuantumHorizon?.distribution?.let { dist ->
        when (direction) {
            "NAIK" -> dist.p75Price
            "TURUN" -> dist.p25Price
            else -> dist.medianPrice
        }
    } ?: reportForPair?.targetPriceHint ?: when (direction) {
        "NAIK" -> state.indicators?.resistanceZoneHigh ?: (currentPrice * 1.025)
        "TURUN" -> state.indicators?.supportZoneLow ?: (currentPrice * 0.975)
        else -> state.indicators?.resistanceZoneLow ?: (currentPrice * 1.01)
    }

    val invalidationPrice = matchedQuantumHorizon?.distribution?.let { dist ->
        when (direction) {
            "NAIK" -> minOf(state.indicators?.supportZoneLow ?: dist.p10Price, dist.p10Price)
            "TURUN" -> maxOf(state.indicators?.resistanceZoneHigh ?: dist.p90Price, dist.p90Price)
            else -> dist.p10Price
        }
    } ?: reportForPair?.invalidationPriceHint ?: when (direction) {
        "NAIK" -> state.indicators?.supportZoneLow ?: (currentPrice * 0.985)
        "TURUN" -> state.indicators?.resistanceZoneHigh ?: (currentPrice * 1.015)
        else -> state.indicators?.supportZoneLow ?: (currentPrice * 0.985)
    }

    val dirColor = when (direction) {
        "NAIK" -> EmeraldVerified
        "TURUN" -> CoralDanger
        else -> CyanInfo
    }

    val dirIcon = when (direction) {
        "NAIK" -> Icons.Filled.TrendingUp
        "TURUN" -> Icons.Filled.TrendingDown
        else -> Icons.Filled.TrendingFlat
    }

    val dirLabel = when (direction) {
        "NAIK" -> if (lang == AppLanguage.BM) "JANGKA NAIK" else "PROJECTED UP"
        "TURUN" -> if (lang == AppLanguage.BM) "JANGKA TURUN" else "PROJECTED DOWN"
        else -> if (lang == AppLanguage.BM) "JANGKA MENDATAR" else "SIDEWAYS / RANGE"
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Chart Page Switcher + Timeframe Strip
        item {
            ChartModeSwitcherBar(
                selectedIsAiChart = true,
                lang = lang,
                onSelectMarketChart = onOpenMarketChart,
                onSelectAiChart = {}
            )
            Spacer(Modifier.height(10.dp))
            InstitutionalCard(elevated = true) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${state.selectedPair} · ${state.selectedTimeframe.label}",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = when {
                                matchedQuantumHorizon != null -> "Segerak Quantum (${matchedQuantumHorizon.horizon.code}) · ${matchedQuantumHorizon.actionDecision.name}"
                                reportForPair != null -> "${reportForPair.routineModelUsed} · ${reportForPair.confidenceLabel}"
                                else -> if (lang == AppLanguage.BM) "Pra-analisis teknikal (tekan Analisis AI untuk jangkaan AI)" else "Technical preview (tap Analyze for AI forecast)"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    DataQualityBadge(state.qualityAudit?.overallState ?: DataQualityState.UNAVAILABLE)
                }

                Spacer(Modifier.height(10.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(ChartTimeframe.entries) { tf ->
                        FilterChip(
                            selected = tf == state.selectedTimeframe,
                            onClick = { onSelectTimeframe(tf) },
                            label = { Text(tf.label, fontWeight = FontWeight.Bold) },
                            modifier = Modifier.testTag("ai_chart_tf_${tf.label}")
                        )
                    }
                }
            }
        }

        // 2. AI Directional Forecast Banner
        item {
            InstitutionalCard(accentColor = dirColor, elevated = true) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = dirColor.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, dirColor.copy(alpha = 0.45f)),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(dirIcon, contentDescription = dirLabel, tint = dirColor, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = dirLabel,
                                style = MaterialTheme.typography.labelLarge,
                                color = dirColor,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Text(
                        text = if (reportForPair != null) "AI DISAHKAN" else "PRA-AI",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (reportForPair != null) dirColor else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Spacer(Modifier.height(10.dp))
                Text(
                    text = reportForPair?.summaryShort?.takeIf { it.isNotBlank() }
                        ?: (state.indicators?.regimeRationale
                            ?: if (lang == AppLanguage.BM) "Tekan butang di bawah untuk menjana carta jangkaan naik/turun daripada AI anda." else "Tap below to generate AI up/down forecast on this chart."),
                    style = MaterialTheme.typography.bodyMedium
                )

                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MetricStatPill(
                        label = if (lang == AppLanguage.BM) "SEMASA" else "NOW",
                        value = if (currentPrice > 0) "%.2f".format(currentPrice) else "N/A",
                        modifier = Modifier.weight(1f)
                    )
                    MetricStatPill(
                        label = if (lang == AppLanguage.BM) "SASARAN AI" else "AI TARGET",
                        value = if (targetPrice > 0) "%.2f".format(targetPrice) else "N/A",
                        valueColor = dirColor,
                        modifier = Modifier.weight(1f)
                    )
                    MetricStatPill(
                        label = if (lang == AppLanguage.BM) "BATAL JIKA" else "INVALID",
                        value = if (invalidationPrice > 0) "%.2f".format(invalidationPrice) else "N/A",
                        valueColor = CoralDanger,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onRunAiForecast,
                        enabled = !state.isRunningAi,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1.3f)
                            .height(46.dp)
                            .testTag("ai_chart_run_forecast_btn")
                    ) {
                        if (state.isRunningAi) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(Modifier.width(6.dp))
                        } else {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                        }
                        Text(
                            text = if (reportForPair == null) {
                                if (lang == AppLanguage.BM) "Jana Jangkaan AI" else "Run AI Forecast"
                            } else {
                                if (lang == AppLanguage.BM) "Kemas Kini AI" else "Refresh AI"
                            },
                            maxLines = 1
                        )
                    }

                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                            .clickable { onOpenAiResearch() }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = if (lang == AppLanguage.BM) "Buka AI Riset" else "Open AI Chat",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onOpenQuantum,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .testTag("ai_chart_open_quantum_btn")
                ) {
                    Icon(Icons.Filled.Timeline, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (lang == AppLanguage.BM) "Ramalan Quantum 5-Horizon (15m–7d)" else "5-Horizon Quantum Forecast (15m–7d)",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (!state.aiError.isNullOrBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Surface(
                        color = AmberWarning.copy(alpha = 0.1f),
                        border = BorderStroke(1.dp, AmberWarning.copy(alpha = 0.4f)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(
                                text = state.aiError,
                                style = MaterialTheme.typography.bodySmall,
                                color = AmberWarning
                            )
                            Spacer(Modifier.height(6.dp))
                            OutlinedButton(
                                onClick = onOpenApiSettings,
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = if (lang == AppLanguage.BM) "Buka Tetapan API" else "Open API Settings",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    }
                }
            }
        }

        // 3. Visual AI Trajectory & Target Projection Chart
        item {
            InstitutionalCard(accentColor = dirColor) {
                SectionHeaderRow(
                    title = if (lang == AppLanguage.BM) "Carta Laluan Jangkaan AI" else "AI Price Trajectory Chart",
                    subtitle = if (lang == AppLanguage.BM) "Lilin sebenar (kiri) → unjuran AI (kanan)" else "Actual candles (left) → AI projection (right)",
                    icon = Icons.Filled.Timeline,
                    iconTint = dirColor
                )

                if (state.isLoadingDetails) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                } else if (candles.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (lang == AppLanguage.BM) "Data lilin belum dimuatkan." else "No candle data available.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    AiForecastProjectionCanvas(
                        candles = candles,
                        direction = direction,
                        targetPrice = targetPrice,
                        invalidationPrice = invalidationPrice,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(300.dp)
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = state.candleSourceNote,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // 4. Short Conditions Summary
        if (reportForPair != null) {
            item {
                InstitutionalCard {
                    Text(
                        text = if (lang == AppLanguage.BM) "Syarat Ringkas" else "Key Conditions",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "▲ Naik: ${reportForPair.bullishScenario.condition}",
                        style = MaterialTheme.typography.bodySmall,
                        color = EmeraldVerified
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "▼ Turun: ${reportForPair.bearishScenario.condition}",
                        style = MaterialTheme.typography.bodySmall,
                        color = CoralDanger
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "◆ Batal: ${if (direction == "NAIK") reportForPair.bullishScenario.invalidation else reportForPair.bearishScenario.invalidation}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun AiForecastProjectionCanvas(
    candles: List<OhlcvCandle>,
    direction: String,
    targetPrice: Double,
    invalidationPrice: Double,
    modifier: Modifier = Modifier
) {
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
    val dividerColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)
    val labelColorInt = MaterialTheme.colorScheme.onSurfaceVariant.toArgb()
    val bullColor = EmeraldVerified
    val bearColor = CoralDanger
    val projColor = when (direction) {
        "NAIK" -> EmeraldVerified
        "TURUN" -> CoralDanger
        else -> CyanInfo
    }
    val dashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f) }

    Canvas(modifier = modifier) {
        if (candles.isEmpty()) return@Canvas

        val axisWidth = 74.dp.toPx()
        val plotWidth = (size.width - axisWidth).coerceAtLeast(40f)
        val splitX = plotWidth * 0.68f
        val padTop = 14.dp.toPx()
        val padBot = 14.dp.toPx()
        val priceHeight = (size.height - padTop - padBot).coerceAtLeast(30f)

        val candleMin = candles.minOf { it.low }
        val candleMax = candles.maxOf { it.high }
        val minPrice = minOf(candleMin, targetPrice.takeIf { it > 0 } ?: candleMin, invalidationPrice.takeIf { it > 0 } ?: candleMin)
        val maxPrice = maxOf(candleMax, targetPrice.takeIf { it > 0 } ?: candleMax, invalidationPrice.takeIf { it > 0 } ?: candleMax)
        val span = (maxPrice - minPrice).coerceAtLeast(1e-6)

        fun yForPrice(price: Double): Float {
            val norm = ((price - minPrice) / span).toFloat()
            return padTop + priceHeight * (1f - norm)
        }

        val textPaint = Paint().apply {
            isAntiAlias = true
            color = labelColorInt
            textSize = 9.5.dp.toPx()
        }

        // Background tint for AI Projection Zone (Right 32%)
        drawRect(
            color = projColor.copy(alpha = 0.06f),
            topLeft = Offset(splitX, padTop),
            size = Size(plotWidth - splitX, priceHeight)
        )
        drawLine(
            color = dividerColor,
            start = Offset(splitX, padTop),
            end = Offset(splitX, padTop + priceHeight),
            strokeWidth = 1.5f,
            pathEffect = dashEffect
        )

        // Horizontal Grid & Axis Labels
        for (g in 0..4) {
            val y = padTop + (priceHeight / 4f) * g
            val priceAtLine = maxPrice - (span / 4.0) * g
            drawLine(
                color = gridColor,
                start = Offset(0f, y),
                end = Offset(plotWidth, y),
                strokeWidth = 1f
            )
            drawContext.canvas.nativeCanvas.drawText(
                "%.1f".format(priceAtLine),
                plotWidth + 6.dp.toPx(),
                y + 3.dp.toPx(),
                textPaint
            )
        }

        // Draw Historical Candlesticks in Left 68%
        val stepX = splitX / candles.size.toFloat()
        val bodyWidth = (stepX * 0.62f).coerceIn(3f, 14f)
        candles.forEachIndexed { i, c ->
            val cx = stepX * i + stepX / 2f
            val cColor = if (c.close >= c.open) bullColor else bearColor
            drawLine(
                color = cColor,
                start = Offset(cx, yForPrice(c.high)),
                end = Offset(cx, yForPrice(c.low)),
                strokeWidth = 2f
            )
            val topY = yForPrice(maxOf(c.open, c.close))
            val botY = yForPrice(minOf(c.open, c.close))
            drawRect(
                color = cColor,
                topLeft = Offset(cx - bodyWidth / 2f, topY),
                size = Size(bodyWidth, (botY - topY).coerceAtLeast(2.5f))
            )
        }

        // Last Close Anchor
        val lastClose = candles.last().close
        val startX = splitX
        val startY = yForPrice(lastClose)
        val endX = plotWidth - 10.dp.toPx()
        val targetY = yForPrice(targetPrice.takeIf { it > 0 } ?: lastClose)
        val invY = yForPrice(invalidationPrice.takeIf { it > 0 } ?: lastClose)

        // Shaded Forecast Cone
        val coneSpread = abs(targetY - startY).coerceAtLeast(18.dp.toPx()) * 0.45f
        val conePath = Path().apply {
            moveTo(startX, startY)
            lineTo(endX, (targetY - coneSpread).coerceIn(padTop, padTop + priceHeight))
            lineTo(endX, (targetY + coneSpread).coerceIn(padTop, padTop + priceHeight))
            close()
        }
        drawPath(conePath, color = projColor.copy(alpha = 0.16f))

        // Target & Invalidation Dashed Lines
        if (targetPrice > 0) {
            drawLine(
                color = projColor.copy(alpha = 0.9f),
                start = Offset(splitX, targetY),
                end = Offset(plotWidth, targetY),
                strokeWidth = 2f,
                pathEffect = dashEffect
            )
            drawRoundRect(
                color = projColor,
                topLeft = Offset(plotWidth + 2.dp.toPx(), targetY - 9.dp.toPx()),
                size = Size(axisWidth - 4.dp.toPx(), 18.dp.toPx()),
                cornerRadius = CornerRadius(4.dp.toPx())
            )
            val pillPaint = Paint().apply {
                isAntiAlias = true
                color = android.graphics.Color.BLACK
                textSize = 9.dp.toPx()
                isFakeBoldText = true
            }
            drawContext.canvas.nativeCanvas.drawText(
                "%.1f".format(targetPrice),
                plotWidth + 6.dp.toPx(),
                targetY + 3.dp.toPx(),
                pillPaint
            )
        }

        if (invalidationPrice > 0) {
            drawLine(
                color = bearColor.copy(alpha = 0.7f),
                start = Offset(splitX, invY),
                end = Offset(plotWidth, invY),
                strokeWidth = 1.5f,
                pathEffect = dashEffect
            )
        }

        // Bold Projected Trajectory Curve + Arrowhead
        val midX = (startX + endX) * 0.5f
        val midY = startY + (targetY - startY) * 0.42f
        val trajPath = Path().apply {
            moveTo(startX, startY)
            quadraticTo(midX, midY, endX, targetY)
        }
        drawPath(
            path = trajPath,
            color = projColor,
            style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
        )

        // Arrowhead at (endX, targetY)
        val arrowSize = 9.dp.toPx()
        val dy = targetY - midY
        val dx = endX - midX
        val angle = kotlin.math.atan2(dy.toDouble(), dx.toDouble())
        val a1 = angle - Math.toRadians(145.0)
        val a2 = angle + Math.toRadians(145.0)
        drawLine(
            color = projColor,
            start = Offset(endX, targetY),
            end = Offset(
                endX + (arrowSize * kotlin.math.cos(a1)).toFloat(),
                targetY + (arrowSize * kotlin.math.sin(a1)).toFloat()
            ),
            strokeWidth = 3.5.dp.toPx(),
            cap = StrokeCap.Round
        )
        drawLine(
            color = projColor,
            start = Offset(endX, targetY),
            end = Offset(
                endX + (arrowSize * kotlin.math.cos(a2)).toFloat(),
                targetY + (arrowSize * kotlin.math.sin(a2)).toFloat()
            ),
            strokeWidth = 3.5.dp.toPx(),
            cap = StrokeCap.Round
        )

        // Current Anchor Dot
        drawCircle(
            color = projColor,
            radius = 5.dp.toPx(),
            center = Offset(startX, startY)
        )
    }
}
