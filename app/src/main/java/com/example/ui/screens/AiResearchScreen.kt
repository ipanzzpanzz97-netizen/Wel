package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.ImageSearch
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.TrackChanges
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AiProviderType
import com.example.data.model.AppLanguage
import com.example.data.model.DataQualityState
import com.example.data.model.OperatingMode
import com.example.ui.components.DataQualityBadge
import com.example.ui.components.EvidenceTagChip
import com.example.ui.components.InstitutionalCard
import com.example.ui.components.SectionHeaderRow
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.CyanInfo
import com.example.ui.theme.EmeraldVerified
import com.example.ui.theme.IndigoAccent
import com.example.ui.viewmodel.LunoUiState

@Composable
fun AiResearchScreen(
    state: LunoUiState,
    onSelectMode: (OperatingMode) -> Unit,
    onSelectProvider: (String) -> Unit = {},
    onOpenApiSettings: () -> Unit = {},
    onOpenAiChart: () -> Unit = {},
    onRunRoutine: (String) -> Unit,
    onRunDeep: (String) -> Unit,
    onAnalyzeScreenshot: (android.net.Uri, String) -> Unit = { _, _ -> },
    onClearScreenshot: () -> Unit = {},
    onRegisterForecast: (String, Double, Double, Int) -> Unit
) {
    val lang = state.language
    var question by remember { mutableStateOf("") }
    var forecastRegisteredNotice by remember { mutableStateOf<String?>(null) }

    val docPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onAnalyzeScreenshot(uri, question)
        }
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onAnalyzeScreenshot(uri, question)
        }
    }

    val quickPrompts = if (lang == AppLanguage.BM) {
        listOf(
            "Struktur & Pembatalan" to "Analisis struktur pasaran semasa, zon sokongan/rintangan utama dan titik pembatalan teknikal.",
            "Semak Konflik" to "Adakah terdapat konflik antara trend EMA, RSI dan kecairan buku pesanan?",
            "Risiko Berita" to "Nilai risiko berita terkini dan ketebalan spread sebelum sebarang tesis."
        )
    } else {
        listOf(
            "Structure & Invalidation" to "Analyze current market structure, key support/resistance zones, and invalidation levels.",
            "Signal Conflicts" to "Identify conflicts across EMA trend, RSI momentum, and order-book depth.",
            "News & Spread Risk" to "Evaluate catalyst risks from verified news and spread constraints."
        )
    }

    val activeStage1 = state.providers.find { it.isRoutineDefault && it.enabled }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Human-Crafted AI Prompt Composer & Engine Switcher
        item {
            InstitutionalCard(elevated = true) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (lang == AppLanguage.BM) "Penyelidikan AI" else "AI Research",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${state.selectedPair} · ${state.selectedTimeframe.label}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            modifier = Modifier
                                .clickable { onOpenApiSettings() }
                                .testTag("ai_open_api_settings"),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Filled.Settings,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    text = if (lang == AppLanguage.BM) "Urus API" else "APIs",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        DataQualityBadge(
                            state = state.qualityAudit?.overallState ?: DataQualityState.UNAVAILABLE
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))

                // Quick AI Provider Selector (Switch Custom API / DeepSeek / OpenRouter / Gemini right here)
                Text(
                    text = if (lang == AppLanguage.BM) "Enjin AI Aktif:" else "Active AI Engine:",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(
                        state.providers.filter { it.providerType != AiProviderType.GEMINI_FIREBASE },
                        key = { it.id }
                    ) { provider ->
                        val isSelected = activeStage1?.id == provider.id
                        FilterChip(
                            selected = isSelected,
                            onClick = { onSelectProvider(provider.id) },
                            label = {
                                Text(
                                    text = provider.displayName,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                                selectedLabelColor = MaterialTheme.colorScheme.primary
                            )
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))

                // Operating Modes
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(
                        listOf(
                            OperatingMode.QUICK_SCAN,
                            OperatingMode.DEEP_RESEARCH,
                            OperatingMode.NEWS_ONLY,
                            OperatingMode.DATA_AUDIT
                        )
                    ) { mode ->
                        FilterChip(
                            selected = state.operatingMode == mode,
                            onClick = { onSelectMode(mode) },
                            label = {
                                Text(
                                    text = if (lang == AppLanguage.BM) mode.labelBm else mode.labelEn,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            },
                            modifier = Modifier.testTag("mode_chip_${mode.name}")
                        )
                    }
                }

                Spacer(Modifier.height(6.dp))

                // Prompt Ideas
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(quickPrompts) { (chipLabel, promptText) ->
                        SuggestionChip(
                            onClick = { question = promptText },
                            label = {
                                Text(
                                    text = chipLabel,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = question,
                    onValueChange = { question = it },
                    label = {
                        Text(if (lang == AppLanguage.BM) "Soalan analisis" else "Research prompt")
                    },
                    placeholder = {
                        Text(
                            if (lang == AppLanguage.BM) "cth. Adakah struktur semasa menyokong pemulihan?"
                            else "e.g. Does current structure support a rebound?"
                        )
                    },
                    shape = RoundedCornerShape(12.dp),
                    minLines = 2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_question_input")
                )

                // Uploaded chart thumbnail preview (if attached)
                state.uploadedChartPreview?.let { previewBmp ->
                    Spacer(Modifier.height(10.dp))
                    Box(modifier = Modifier.fillMaxWidth()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(130.dp)
                        ) {
                            Image(
                                bitmap = previewBmp.asImageBitmap(),
                                contentDescription = if (lang == AppLanguage.BM) "Imej carta dimuat naik" else "Uploaded chart image",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(8.dp)
                                .clickable { onClearScreenshot() }
                        ) {
                            Text(
                                text = if (lang == AppLanguage.BM) "Buang" else "Clear",
                                style = MaterialTheme.typography.labelSmall,
                                color = CoralDanger,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            try {
                                photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            } catch (_: Exception) {
                                docPicker.launch(arrayOf("image/*"))
                            }
                        },
                        enabled = !state.isRunningVision,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("ai_attach_chart_button")
                    ) {
                        if (state.isRunningVision) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Filled.ImageSearch, contentDescription = if (lang == AppLanguage.BM) "Muat Naik Carta" else "Upload Chart", modifier = Modifier.size(18.dp))
                        }
                    }

                    OutlinedButton(
                        onClick = { onRunRoutine(question) },
                        enabled = !state.isRunningAi,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("run_routine_scan_button")
                    ) {
                        Icon(Icons.Filled.Bolt, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = if (lang == AppLanguage.BM) "Imbas" else "Scan",
                            maxLines = 1,
                            softWrap = false
                        )
                    }

                    Button(
                        onClick = { onRunDeep(question) },
                        enabled = !state.isRunningAi,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        modifier = Modifier
                            .weight(1.3f)
                            .height(48.dp)
                            .testTag("run_deep_analysis_button")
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
                            text = if (lang == AppLanguage.BM) "Analisis AI" else "Analyze",
                            maxLines = 1,
                            softWrap = false
                        )
                    }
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
                                    text = if (lang == AppLanguage.BM) "Konfigurasi API Custom" else "Configure Custom API",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    }
                }
            }
        }

        // Inline Vision Result Card if user uploaded an image here
        if (!state.visionAnalysisText.isNullOrBlank()) {
            item {
                InstitutionalCard(accentColor = IndigoAccent) {
                    SectionHeaderRow(
                        title = if (lang == AppLanguage.BM) "Hasil Visi Gambar Carta" else "Chart Image Vision Output",
                        subtitle = "[IMAGE_ONLY_APPROXIMATION]",
                        icon = Icons.Filled.ImageSearch,
                        iconTint = IndigoAccent
                    )
                    Text(
                        text = state.visionAnalysisText,
                        style = MaterialTheme.typography.bodySmall
                    )
                    if (state.visionAnalysisText.contains("Tetapan", ignoreCase = true) ||
                        state.visionAnalysisText.contains("API", ignoreCase = true) ||
                        state.visionAnalysisText.contains("App Check", ignoreCase = true)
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

        // 2. Clean Editorial Structured Report
        val report = state.latestReport
        if (report == null) {
            item {
                InstitutionalCard {
                    SectionHeaderRow(
                        title = if (lang == AppLanguage.BM) "Sedia Untuk Penyelidikan Berbukti" else "Ready For Evidence Research",
                        subtitle = if (lang == AppLanguage.BM) "Pilih enjin di atas atau muat naik gambar carta" else "Pick an engine above or attach a chart screenshot",
                        icon = Icons.Filled.FactCheck
                    )
                    Text(
                        text = if (lang == AppLanguage.BM) {
                            "Tekan 'Analisis AI' untuk menggabungkan data pasaran Luno, penunjuk kuantitatif, serta model AI pilihan anda (DeepSeek, OpenRouter, OpenAI, Custom API atau Gemini)."
                        } else {
                            "Tap 'Analyze' to synthesize live Luno market data, deterministic indicators, and your selected AI model."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            val isSuccessStatus = report.reviewStatus.startsWith("GEMINI-REVIEWED") ||
                report.reviewStatus.startsWith("CUSTOM") ||
                report.reviewStatus.startsWith("STAGE-1") ||
                report.reviewStatus.startsWith("ANALISIS SELESAI")
            val statusColor = if (isSuccessStatus) EmeraldVerified else AmberWarning

            // Compact Status & Model Banner (keeps actual AI analysis visible right away)
            item {
                InstitutionalCard(accentColor = statusColor.copy(alpha = 0.5f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = report.routineModelUsed,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${report.pair} (${report.timeframe.label}) · ${"%.1f".format(report.estimatedLatencyMs / 1000.0)}s · Keyakinan: ${report.confidenceLabel}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        DataQualityBadge(report.dataQualityState)
                    }

                    Spacer(Modifier.height(8.dp))
                    val dirColor = when (report.predictedDirection) {
                        "NAIK" -> EmeraldVerified
                        "TURUN" -> CoralDanger
                        else -> CyanInfo
                    }
                    Surface(
                        color = statusColor.copy(alpha = 0.1f),
                        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.35f)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = if (isSuccessStatus) Icons.Filled.CheckCircle else Icons.Filled.WarningAmber,
                                    contentDescription = null,
                                    tint = statusColor,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = report.reviewStatus,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = statusColor,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Surface(
                                color = dirColor.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = report.predictedDirection,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = dirColor,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }

                    if (report.summaryShort.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = report.summaryShort,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }

                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = onOpenAiChart,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .testTag("open_ai_projection_chart_from_report")
                    ) {
                        Text(
                            text = if (lang == AppLanguage.BM) "Lihat Carta Jangkaan AI (${report.predictedDirection})" else "View AI Forecast Chart (${report.predictedDirection})",
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            // Observations & Interpretations
            item {
                InstitutionalCard {
                    SectionHeaderRow(
                        title = if (lang == AppLanguage.BM) "Fakta Pasaran & Tafsiran" else "Observations & Analysis",
                        subtitle = if (lang == AppLanguage.BM) "Dipisahkan mengikut tahap bukti" else "Separated by evidence tier",
                        icon = Icons.Filled.FactCheck,
                        iconTint = CyanInfo
                    )
                    report.observations.forEach { obs ->
                        EvidenceClaimRow(tag = { EvidenceTagChip(obs.tag) }, text = obs.text, sourceRef = obs.sourceRef)
                    }
                    if (report.observations.isNotEmpty() && report.interpretations.isNotEmpty()) {
                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 8.dp),
                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                        )
                    }
                    report.interpretations.forEach { interp ->
                        EvidenceClaimRow(tag = { EvidenceTagChip(interp.tag) }, text = interp.text, sourceRef = interp.sourceRef)
                    }
                }
            }

            // Scenarios & Invalidation
            item {
                InstitutionalCard {
                    SectionHeaderRow(
                        title = if (lang == AppLanguage.BM) "Senario & Tahap Pembatalan" else "Scenarios & Invalidations",
                        icon = Icons.Filled.TrackChanges,
                        iconTint = EmeraldVerified
                    )

                    ScenarioBox(
                        title = report.bullishScenario.title,
                        condition = report.bullishScenario.condition,
                        invalidation = report.bullishScenario.invalidation,
                        accent = EmeraldVerified,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    ScenarioBox(
                        title = report.bearishScenario.title,
                        condition = report.bearishScenario.condition,
                        invalidation = report.bearishScenario.invalidation,
                        accent = CoralDanger,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    ScenarioBox(
                        title = report.neutralScenario.title,
                        condition = report.neutralScenario.condition,
                        invalidation = report.neutralScenario.invalidation,
                        accent = CyanInfo,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = if (lang == AppLanguage.BM) "Rekodkan ke Kalibrasi Ramalan (24 jam):" else "Register to Forecast Calibration (24h):",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = {
                                onRegisterForecast("BULLISH", 3.0, 2.0, 24)
                                forecastRegisteredNotice = if (lang == AppLanguage.BM) {
                                    "Ramalan BULLISH (+3% / batal -2%, 24j) didaftarkan."
                                } else {
                                    "BULLISH forecast (+3% / inv -2%, 24h) registered."
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, EmeraldVerified.copy(alpha = 0.6f)),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("register_bullish_forecast")
                        ) {
                            Text("Bullish +3%", color = EmeraldVerified, fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = {
                                onRegisterForecast("BEARISH", 3.0, 2.0, 24)
                                forecastRegisteredNotice = if (lang == AppLanguage.BM) {
                                    "Ramalan BEARISH (-3% / batal +2%, 24j) didaftarkan."
                                } else {
                                    "BEARISH forecast (-3% / inv +2%, 24h) registered."
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, CoralDanger.copy(alpha = 0.6f)),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("register_bearish_forecast")
                        ) {
                            Text("Bearish -3%", color = CoralDanger, fontWeight = FontWeight.Bold)
                        }
                    }
                    if (forecastRegisteredNotice != null) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = forecastRegisteredNotice!!,
                            style = MaterialTheme.typography.labelSmall,
                            color = EmeraldVerified,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            // Counterarguments & Audit
            item {
                InstitutionalCard {
                    SectionHeaderRow(
                        title = if (lang == AppLanguage.BM) "Hujah Berlawanan & Risiko" else "Counterarguments & Risks",
                        icon = Icons.Filled.Gavel,
                        iconTint = CoralDanger
                    )

                    Surface(
                        color = CoralDanger.copy(alpha = 0.07f),
                        border = BorderStroke(1.dp, CoralDanger.copy(alpha = 0.28f)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = if (lang == AppLanguage.BM) "Pandangan Berlawanan (Red-Team)" else "Counterarguments (Red-Team)",
                                style = MaterialTheme.typography.labelMedium,
                                color = CoralDanger,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(4.dp))
                            report.counterarguments.forEach { c ->
                                Text("• $c", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(vertical = 2.dp))
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    Surface(
                        color = AmberWarning.copy(alpha = 0.07f),
                        border = BorderStroke(1.dp, AmberWarning.copy(alpha = 0.28f)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = if (lang == AppLanguage.BM) "Risiko & Had Bukti" else "Risks & Limitations",
                                style = MaterialTheme.typography.labelMedium,
                                color = AmberWarning,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(4.dp))
                            report.riskAndLimitations.forEach { r ->
                                Text("• $r", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(vertical = 2.dp))
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Shield, contentDescription = null, modifier = Modifier.size(16.dp), tint = CyanInfo)
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "${if (lang == AppLanguage.BM) "Keyakinan" else "Confidence"}: ${report.confidenceLabel}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(report.confidenceRationale, style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(8.dp))
                    report.auditNotes.forEach { a ->
                        Text(
                            text = "• $a",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 1.dp)
                        )
                    }
                }
            }

            // Pipeline Audit & Connection Notes (Bottom, unobtrusive)
            item {
                InstitutionalCard {
                    Text(
                        text = if (lang == AppLanguage.BM) "Butiran Pipeline & Sumber Data" else "Pipeline & Data Sources",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "${if (lang == AppLanguage.BM) "Enjin Utama" else "Primary Engine"}: ${report.routineModelUsed}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    report.geminiModelUsed?.let { gem ->
                        Text(
                            text = "${if (lang == AppLanguage.BM) "Semakan Kedua" else "Second Review"}: $gem",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = report.escalationReason,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (report.missingData.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        Surface(
                            color = AmberWarning.copy(alpha = 0.08f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(
                                    text = if (lang == AppLanguage.BM) "Nota Data & Sambungan:" else "Data & Connection Notes:",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = AmberWarning,
                                    fontWeight = FontWeight.Bold
                                )
                                report.missingData.forEach { m ->
                                    Text("• $m", style = MaterialTheme.typography.bodySmall, color = AmberWarning)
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
private fun EvidenceClaimRow(
    tag: @Composable () -> Unit,
    text: String,
    sourceRef: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp),
        verticalAlignment = Alignment.Top
    ) {
        tag()
        Spacer(Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = text, style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.height(2.dp))
            Text(
                text = sourceRef,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ScenarioBox(
    title: String,
    condition: String,
    invalidation: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = accent.copy(alpha = 0.06f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.28f)),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = accent,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Syarat: $condition",
                style = MaterialTheme.typography.bodySmall
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Pembatalan: $invalidation",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
