package com.example.ui.screens

import android.graphics.Paint
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.ImageSearch
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.material3.OutlinedButton
import com.example.data.model.AppLanguage
import com.example.data.model.ChartTimeframe
import com.example.data.model.DataQualityState
import com.example.data.model.OhlcvCandle
import com.example.domain.analytics.IndicatorEngine
import com.example.ui.components.DataQualityBadge
import com.example.ui.components.InstitutionalCard
import com.example.ui.components.MetricStatPill
import com.example.ui.components.SectionHeaderRow
import com.example.ui.i18n.LunoStrings
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.CyanInfo
import com.example.ui.theme.EmeraldVerified
import com.example.ui.theme.IndigoAccent
import com.example.ui.viewmodel.LunoUiState
import kotlin.math.abs

@Composable
fun ChartAnalysisScreen(
    state: LunoUiState,
    onSelectTimeframe: (ChartTimeframe) -> Unit,
    onToggleEma: () -> Unit,
    onToggleBollinger: () -> Unit,
    onToggleZones: () -> Unit,
    onAnalyzeScreenshot: (android.net.Uri, String) -> Unit,
    onOpenApiSettings: () -> Unit = {},
    onOpenAiChart: () -> Unit = {}
) {
    val lang = state.language
    var visionQuestion by remember { mutableStateOf("") }
    var inspectedIndex by remember(state.candles) { mutableStateOf<Int?>(null) }

    val docPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onAnalyzeScreenshot(uri, visionQuestion)
        }
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onAnalyzeScreenshot(uri, visionQuestion)
        }
    }

    val displayedCandles = remember(state.candles) { state.candles.takeLast(60) }
    val activeCandle = inspectedIndex?.let { displayedCandles.getOrNull(it) } ?: displayedCandles.lastOrNull()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Chart Page Switcher + Pro Chart Terminal Header & Controls
        item {
            ChartModeSwitcherBar(
                selectedIsAiChart = false,
                lang = lang,
                onSelectMarketChart = {},
                onSelectAiChart = onOpenAiChart
            )
            Spacer(Modifier.height(10.dp))
            InstitutionalCard(elevated = true) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "${state.selectedPair} • ${state.selectedTimeframe.label}",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = state.candleSourceNote,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    DataQualityBadge(state.qualityAudit?.overallState ?: DataQualityState.UNAVAILABLE)
                }

                Spacer(Modifier.height(10.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(ChartTimeframe.entries) { tf ->
                        FilterChip(
                            selected = tf == state.selectedTimeframe,
                            onClick = { onSelectTimeframe(tf) },
                            label = { Text(tf.label, fontWeight = FontWeight.Bold) },
                            modifier = Modifier.testTag("tf_chip_${tf.label}")
                        )
                    }
                    item {
                        FilterChip(
                            selected = state.showEmaOverlay,
                            onClick = onToggleEma,
                            label = { Text("EMA 12/26") },
                            modifier = Modifier.testTag("toggle_ema_chip")
                        )
                    }
                    item {
                        FilterChip(
                            selected = state.showBollingerOverlay,
                            onClick = onToggleBollinger,
                            label = { Text("BB 20") },
                            modifier = Modifier.testTag("toggle_bb_chip")
                        )
                    }
                    item {
                        FilterChip(
                            selected = state.showZonesOverlay,
                            onClick = onToggleZones,
                            label = { Text("Zon S/R") },
                            modifier = Modifier.testTag("toggle_zones_chip")
                        )
                    }
                }
            }
        }

        // 2. TradingView-Style Interactive Candlestick + Volume Canvas
        item {
            InstitutionalCard(accentColor = MaterialTheme.colorScheme.primary) {
                SectionHeaderRow(
                    title = if (lang == AppLanguage.BM) "Terminal Carta OHLCV & Volum" else "OHLCV & Volume Terminal",
                    subtitle = if (lang == AppLanguage.BM) "Sentuh/seret carta untuk periksa lilin" else "Tap or drag chart to inspect candle",
                    icon = Icons.Filled.ShowChart
                )

                // Legend Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (state.showEmaOverlay) {
                        LegendDot("EMA12", CyanInfo)
                        LegendDot("EMA26", AmberWarning)
                    }
                    if (state.showBollingerOverlay) {
                        LegendDot("BB(20)", IndigoAccent)
                    }
                    if (state.showZonesOverlay) {
                        LegendDot("Sokongan", EmeraldVerified)
                        LegendDot("Rintangan", CoralDanger)
                    }
                }
                Spacer(Modifier.height(8.dp))

                // OHLC HUD Bar
                if (activeCandle != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                            Text(
                                text = "O ${"%.2f".format(activeCandle.open)}   H ${"%.2f".format(activeCandle.high)}   L ${"%.2f".format(activeCandle.low)}   C ${"%.2f".format(activeCandle.close)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (activeCandle.close >= activeCandle.open) EmeraldVerified else CoralDanger,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Vol ${"%.2f".format(activeCandle.volume)} • ${LunoStrings.formatUtcOrLocal(activeCandle.openTimeUtcMs, state.timezoneId)} (${activeCandle.quoteCurrency})",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }

                if (state.isLoadingDetails) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(260.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                } else if (displayedCandles.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(200.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (lang == AppLanguage.BM) "Tiada data lilin tersedia untuk pasangan ini." else "No OHLCV candles available.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    ProCandlestickCanvasChart(
                        candles = displayedCandles,
                        showEma = state.showEmaOverlay,
                        showBollinger = state.showBollingerOverlay,
                        supportLow = if (state.showZonesOverlay) state.indicators?.supportZoneLow else null,
                        supportHigh = if (state.showZonesOverlay) state.indicators?.supportZoneHigh else null,
                        resistanceLow = if (state.showZonesOverlay) state.indicators?.resistanceZoneLow else null,
                        resistanceHigh = if (state.showZonesOverlay) state.indicators?.resistanceZoneHigh else null,
                        inspectedIndex = inspectedIndex,
                        onInspectIndex = { inspectedIndex = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(290.dp)
                    )
                }

                state.qualityAudit?.notes?.forEach { note ->
                    Spacer(Modifier.height(6.dp))
                    Text(text = "• $note", style = MaterialTheme.typography.labelSmall, color = AmberWarning)
                }
            }
        }

        // 3. Deterministic Indicator Grid
        item {
            val ind = state.indicators
            InstitutionalCard {
                SectionHeaderRow(
                    title = if (lang == AppLanguage.BM) "Penunjuk Kuantitatif & Regim" else "Quantitative Indicators & Regime",
                    icon = Icons.Filled.Analytics
                )
                if (ind != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = if (lang == AppLanguage.BM) ind.regime.labelBm else ind.regime.labelEn,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(ind.regimeRationale, style = MaterialTheme.typography.bodySmall)
                            Spacer(Modifier.height(4.dp))
                            Text(ind.structureSummary, style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MetricStatPill(
                            "RSI (14)",
                            ind.rsi14?.let { "%.1f".format(it) } ?: "N/A",
                            valueColor = when {
                                (ind.rsi14 ?: 50.0) >= 70.0 -> CoralDanger
                                (ind.rsi14 ?: 50.0) <= 30.0 -> EmeraldVerified
                                else -> MaterialTheme.colorScheme.onSurface
                            },
                            modifier = Modifier.weight(1f)
                        )
                        MetricStatPill("ATR (14)", ind.atr14?.let { "%.2f".format(it) } ?: "N/A", modifier = Modifier.weight(1f))
                        MetricStatPill("MACD Hist", ind.macdHist?.let { "%+.2f".format(it) } ?: "N/A", modifier = Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MetricStatPill("EMA (12)", ind.ema12?.let { "%.1f".format(it) } ?: "N/A", valueColor = CyanInfo, modifier = Modifier.weight(1f))
                        MetricStatPill("EMA (26)", ind.ema26?.let { "%.1f".format(it) } ?: "N/A", valueColor = AmberWarning, modifier = Modifier.weight(1f))
                        MetricStatPill("VWAP (24)", ind.vwap?.let { "%.1f".format(it) } ?: "N/A", modifier = Modifier.weight(1f))
                    }

                    if (ind.observedPatterns.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = if (lang == AppLanguage.BM) "Corak Lilin Dikesan:" else "Observed Patterns:",
                            style = MaterialTheme.typography.labelLarge
                        )
                        ind.observedPatterns.forEach { p ->
                            Text("• $p", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                } else {
                    Text(
                        text = if (lang == AppLanguage.BM) "Penunjuk tidak dapat dikira tanpa data lilin." else "Indicators unavailable.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }

        // 4. Setup Score Component Breakdown with Progress Bars
        state.setupScore?.let { breakdown ->
            item {
                InstitutionalCard {
                    SectionHeaderRow(
                        title = "${LunoStrings.setupScoreLabel(lang)}: ${"%.1f".format(breakdown.totalScore)}/100",
                        subtitle = breakdown.disclaimer,
                        icon = Icons.Filled.Layers
                    )
                    breakdown.components.forEach { comp ->
                        val ratio = ((comp.awardedPoints ?: 0.0) / comp.maxPoints.toDouble()).toFloat().coerceIn(0f, 1f)
                        Column(modifier = Modifier.padding(vertical = 5.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = if (lang == AppLanguage.BM) comp.nameBm else comp.nameEn,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = comp.awardedPoints?.let { "%.1f/${comp.maxPoints}".format(it) } ?: "N/A/${comp.maxPoints}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (comp.available) MaterialTheme.colorScheme.primary else AmberWarning
                                )
                            }
                            Spacer(Modifier.height(3.dp))
                            LinearProgressIndicator(
                                progress = { ratio },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(999.dp))
                            )
                            Text(
                                text = comp.evidenceNote,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // 5. Chart Screenshot Vision Lab
        item {
            InstitutionalCard(accentColor = IndigoAccent) {
                SectionHeaderRow(
                    title = if (lang == AppLanguage.BM) "Analisis Gambar Carta" else "Chart Image Vision",
                    subtitle = "[IMAGE_ONLY_APPROXIMATION] — bukan bacaan OHLCV tepat",
                    icon = Icons.Filled.ImageSearch,
                    iconTint = IndigoAccent
                )
                OutlinedTextField(
                    value = visionQuestion,
                    onValueChange = { visionQuestion = it },
                    label = { Text(if (lang == AppLanguage.BM) "Soalan gambar (pilihan)" else "Image prompt (optional)") },
                    placeholder = { Text(if (lang == AppLanguage.BM) "cth. Kenal pasti sokongan & rintangan" else "e.g. Identify support & resistance") },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("chart_vision_question_input")
                )
                Spacer(Modifier.height(10.dp))

                state.uploadedChartPreview?.let { previewBmp ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(170.dp)
                    ) {
                        Image(
                            bitmap = previewBmp.asImageBitmap(),
                            contentDescription = if (lang == AppLanguage.BM) "Pratonton tangkapan skrin carta" else "Uploaded chart preview",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            try {
                                photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            } catch (_: Exception) {
                                docPicker.launch(arrayOf("image/*"))
                            }
                        },
                        enabled = !state.isRunningVision,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        modifier = Modifier
                            .weight(1.4f)
                            .height(48.dp)
                            .testTag("chart_vision_upload_button")
                    ) {
                        if (state.isRunningVision) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                            Text(if (lang == AppLanguage.BM) "Menganalisis..." else "Analyzing...", maxLines = 1)
                        } else {
                            Icon(Icons.Filled.ImageSearch, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (lang == AppLanguage.BM) "Pilih Gambar" else "Pick Image", maxLines = 1)
                        }
                    }
                    OutlinedButton(
                        onClick = { docPicker.launch(arrayOf("image/*")) },
                        enabled = !state.isRunningVision,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("chart_vision_file_button")
                    ) {
                        Text(if (lang == AppLanguage.BM) "Dari Fail" else "From Files", maxLines = 1)
                    }
                }

                if (!state.visionAnalysisText.isNullOrBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = state.visionAnalysisText,
                                style = MaterialTheme.typography.bodySmall
                            )
                            if (state.visionAnalysisText.contains("Tetapan", ignoreCase = true) ||
                                state.visionAnalysisText.contains("API", ignoreCase = true)
                            ) {
                                Spacer(Modifier.height(8.dp))
                                OutlinedButton(
                                    onClick = onOpenApiSettings,
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text(if (lang == AppLanguage.BM) "Buka Tetapan API" else "Open API Settings")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendDot(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(Modifier.width(4.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ProCandlestickCanvasChart(
    candles: List<OhlcvCandle>,
    showEma: Boolean,
    showBollinger: Boolean,
    supportLow: Double?,
    supportHigh: Double?,
    resistanceLow: Double?,
    resistanceHigh: Double?,
    inspectedIndex: Int?,
    onInspectIndex: (Int?) -> Unit,
    modifier: Modifier = Modifier
) {
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.28f)
    val labelColorInt = MaterialTheme.colorScheme.onSurfaceVariant.toArgb()
    val bullColor = EmeraldVerified
    val bearColor = CoralDanger
    val ema12Color = CyanInfo
    val ema26Color = AmberWarning
    val bbColor = IndigoAccent.copy(alpha = 0.7f)

    val closes = remember(candles) { candles.map { it.close } }
    val ema12 = remember(closes) { IndicatorEngine.emaSeries(closes, 12) }
    val ema26 = remember(closes) { IndicatorEngine.emaSeries(closes, 26) }
    val dashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f) }

    Canvas(
        modifier = modifier
            .pointerInput(candles.size) {
                detectTapGestures { offset ->
                    val plotW = (size.width - 78.dp.toPx()).coerceAtLeast(10f)
                    val idx = ((offset.x / plotW) * candles.size).toInt().coerceIn(0, candles.lastIndex)
                    onInspectIndex(if (inspectedIndex == idx) null else idx)
                }
            }
            .pointerInput(candles.size) {
                detectHorizontalDragGestures(
                    onDragEnd = { },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        val plotW = (size.width - 78.dp.toPx()).coerceAtLeast(10f)
                        val idx = ((change.position.x / plotW) * candles.size).toInt().coerceIn(0, candles.lastIndex)
                        onInspectIndex(idx)
                    }
                )
            }
    ) {
        if (candles.isEmpty()) return@Canvas

        val axisWidth = 74.dp.toPx()
        val plotWidth = (size.width - axisWidth).coerceAtLeast(20f)
        val padTop = 10.dp.toPx()
        val volHeight = size.height * 0.20f
        val priceHeight = (size.height - padTop - volHeight - 10.dp.toPx()).coerceAtLeast(20f)

        val minPrice = candles.minOf { it.low }
        val maxPrice = candles.maxOf { it.high }
        val span = (maxPrice - minPrice).coerceAtLeast(1e-6)
        val maxVol = candles.maxOf { it.volume }.coerceAtLeast(1e-6)

        fun yForPrice(price: Double): Float {
            val norm = ((price - minPrice) / span).toFloat()
            return padTop + priceHeight * (1f - norm)
        }

        val textPaint = Paint().apply {
            isAntiAlias = true
            color = labelColorInt
            textSize = 10.dp.toPx()
        }

        // Gridlines & Right Price Axis
        for (g in 0..4) {
            val y = padTop + (priceHeight / 4f) * g
            val priceAtLine = maxPrice - (span / 4.0) * g
            drawLine(
                color = gridColor,
                start = Offset(0f, y),
                end = Offset(plotWidth, y),
                strokeWidth = 1f,
                pathEffect = dashEffect
            )
            drawContext.canvas.nativeCanvas.drawText(
                "%.1f".format(priceAtLine),
                plotWidth + 6.dp.toPx(),
                y + 3.dp.toPx(),
                textPaint
            )
        }

        // Support & Resistance Shaded Bands
        if (supportLow != null && supportHigh != null) {
            val top = yForPrice(supportHigh).coerceIn(padTop, padTop + priceHeight)
            val bottom = yForPrice(supportLow).coerceIn(padTop, padTop + priceHeight)
            drawRect(
                color = bullColor.copy(alpha = 0.13f),
                topLeft = Offset(0f, minOf(top, bottom)),
                size = Size(plotWidth, abs(bottom - top).coerceAtLeast(4f))
            )
        }
        if (resistanceLow != null && resistanceHigh != null) {
            val top = yForPrice(resistanceHigh).coerceIn(padTop, padTop + priceHeight)
            val bottom = yForPrice(resistanceLow).coerceIn(padTop, padTop + priceHeight)
            drawRect(
                color = bearColor.copy(alpha = 0.13f),
                topLeft = Offset(0f, minOf(top, bottom)),
                size = Size(plotWidth, abs(bottom - top).coerceAtLeast(4f))
            )
        }

        val stepX = plotWidth / candles.size.toFloat()
        val bodyWidth = (stepX * 0.64f).coerceIn(3f, 16f)

        // Volume Bars + Candlesticks
        candles.forEachIndexed { i, c ->
            val cx = stepX * i + stepX / 2f
            val isBull = c.close >= c.open
            val color = if (isBull) bullColor else bearColor

            // Volume histogram at bottom
            val vH = ((c.volume / maxVol).toFloat() * volHeight).coerceAtLeast(2f)
            drawRect(
                color = color.copy(alpha = 0.28f),
                topLeft = Offset(cx - bodyWidth / 2f, size.height - vH),
                size = Size(bodyWidth, vH)
            )

            // Wick & Body
            drawLine(
                color = color,
                start = Offset(cx, yForPrice(c.high)),
                end = Offset(cx, yForPrice(c.low)),
                strokeWidth = 2f
            )
            val topY = yForPrice(maxOf(c.open, c.close))
            val botY = yForPrice(minOf(c.open, c.close))
            drawRect(
                color = color,
                topLeft = Offset(cx - bodyWidth / 2f, topY),
                size = Size(bodyWidth, (botY - topY).coerceAtLeast(2.5f))
            )
        }

        // EMA 12 & 26
        if (showEma) {
            val path12 = Path()
            var started12 = false
            ema12.forEachIndexed { i, v ->
                if (!v.isNaN()) {
                    val x = stepX * i + stepX / 2f
                    val y = yForPrice(v)
                    if (!started12) { path12.moveTo(x, y); started12 = true } else path12.lineTo(x, y)
                }
            }
            if (started12) drawPath(path12, ema12Color, style = Stroke(width = 2.5f))

            val path26 = Path()
            var started26 = false
            ema26.forEachIndexed { i, v ->
                if (!v.isNaN()) {
                    val x = stepX * i + stepX / 2f
                    val y = yForPrice(v)
                    if (!started26) { path26.moveTo(x, y); started26 = true } else path26.lineTo(x, y)
                }
            }
            if (started26) drawPath(path26, ema26Color, style = Stroke(width = 2.5f))
        }

        // Bollinger Bands
        if (showBollinger && candles.size >= 20) {
            val upperPath = Path()
            val lowerPath = Path()
            var startedBb = false
            for (i in 19 until candles.size) {
                val window = closes.subList(i - 19, i + 1)
                val mean = window.average()
                val std = kotlin.math.sqrt(window.sumOf { (it - mean) * (it - mean) } / 20.0)
                val x = stepX * i + stepX / 2f
                val yu = yForPrice(mean + 2.0 * std)
                val yl = yForPrice(mean - 2.0 * std)
                if (!startedBb) {
                    upperPath.moveTo(x, yu)
                    lowerPath.moveTo(x, yl)
                    startedBb = true
                } else {
                    upperPath.lineTo(x, yu)
                    lowerPath.lineTo(x, yl)
                }
            }
            if (startedBb) {
                drawPath(upperPath, bbColor, style = Stroke(width = 2f))
                drawPath(lowerPath, bbColor, style = Stroke(width = 2f))
            }
        }

        // Current Last Price Dashed Line & Right Price Pill
        val lastClose = candles.last().close
        val lastY = yForPrice(lastClose)
        val lastColor = if (candles.last().close >= candles.last().open) bullColor else bearColor
        drawLine(
            color = lastColor.copy(alpha = 0.85f),
            start = Offset(0f, lastY),
            end = Offset(plotWidth, lastY),
            strokeWidth = 1.5f,
            pathEffect = dashEffect
        )
        drawRoundRect(
            color = lastColor,
            topLeft = Offset(plotWidth + 2.dp.toPx(), lastY - 9.dp.toPx()),
            size = Size(axisWidth - 4.dp.toPx(), 18.dp.toPx()),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(4.dp.toPx())
        )
        val pillPaint = Paint().apply {
            isAntiAlias = true
            color = android.graphics.Color.BLACK
            textSize = 9.5.dp.toPx()
            isFakeBoldText = true
        }
        drawContext.canvas.nativeCanvas.drawText(
            "%.1f".format(lastClose),
            plotWidth + 6.dp.toPx(),
            lastY + 3.5.dp.toPx(),
            pillPaint
        )

        // Interactive Crosshair on Inspected Candle
        if (inspectedIndex != null && inspectedIndex in candles.indices) {
            val cx = stepX * inspectedIndex + stepX / 2f
            val cy = yForPrice(candles[inspectedIndex].close)
            drawLine(
                color = CyanInfo.copy(alpha = 0.7f),
                start = Offset(cx, padTop),
                end = Offset(cx, size.height),
                strokeWidth = 1.5f,
                pathEffect = dashEffect
            )
            drawCircle(
                color = CyanInfo,
                radius = 4.dp.toPx(),
                center = Offset(cx, cy)
            )
        }
    }
}
