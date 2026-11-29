package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.Psychology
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AnalysisReport
import com.example.data.model.AppLanguage
import com.example.data.model.DataQualityState
import com.example.data.model.OperatingMode
import com.example.ui.components.DataQualityBadge
import com.example.ui.components.EvidenceTagChip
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
fun AiResearchScreen(
    state: LunoUiState,
    onSelectMode: (OperatingMode) -> Unit,
    onRunRoutine: (String) -> Unit,
    onRunDeep: (String) -> Unit,
    onRegisterForecast: (String, Double, Double, Int) -> Unit
) {
    val lang = state.language
    var question by remember { mutableStateOf("") }
    var forecastRegisteredNotice by remember { mutableStateOf<String?>(null) }

    val quickPrompts = if (lang == AppLanguage.BM) {
        listOf(
            "Struktur & Pembatalan" to "Analisis struktur pasaran semasa, zon sokongan/rintangan utama dan titik pembatalan teknikal.",
            "Semak Konflik MTF" to "Adakah terdapat konflik isyarat antara trend EMA, RSI dan kecairan buku pesanan?",
            "Risiko Berita & Spread" to "Nilai risiko pemangkin berita terkini dan ketebalan spread sebelum sebarang tesis."
        )
    } else {
        listOf(
            "Structure & Invalidation" to "Analyze current market structure, key support/resistance zones, and clear invalidation levels.",
            "MTF & Signal Conflicts" to "Identify any conflicts across EMA trend, RSI momentum, and order-book liquidity.",
            "News & Spread Risk" to "Evaluate catalyst risks from verified news and spread/slippage constraints."
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Pro Command Console & Operating Modes
        item {
            ProHeroSurface(glowColor = IndigoAccent) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            color = IndigoAccent.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.size(36.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Filled.Psychology,
                                    contentDescription = null,
                                    tint = IndigoAccent,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = if (lang == AppLanguage.BM) "Terminal Penyelidikan Dwi-Model" else "Dual-Model Research Terminal",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${state.selectedPair} • ${state.selectedTimeframe.label} • DeepSeek S1 → Gemini S3",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    DataQualityBadge(
                        state = state.qualityAudit?.overallState ?: DataQualityState.UNAVAILABLE
                    )
                }

                Spacer(Modifier.height(12.dp))

                // 4-Stage Visual Pipeline Tracker
                PipelineStageTracker(
                    report = state.latestReport,
                    isRunning = state.isRunningAi,
                    qualityState = state.qualityAudit?.overallState,
                    lang = lang
                )

                Spacer(Modifier.height(12.dp))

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
                                    style = MaterialTheme.typography.labelMedium
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CyanInfo.copy(alpha = 0.18f),
                                selectedLabelColor = CyanInfo
                            ),
                            modifier = Modifier.testTag("mode_chip_${mode.name}")
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))

                // Quick Research Prompt Pills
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
                        Text(
                            if (lang == AppLanguage.BM) "Soalan penyelidikan anda (cth. Adakah struktur semasa menyokong pemulihan?)"
                            else "Research question (e.g. Does current structure support a rebound?)"
                        )
                    },
                    shape = RoundedCornerShape(14.dp),
                    minLines = 2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_question_input")
                )

                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = { onRunRoutine(question) },
                        enabled = !state.isRunningAi,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("run_routine_scan_button")
                    ) {
                        Icon(Icons.Filled.Bolt, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = if (lang == AppLanguage.BM) "Imbasan S1" else "Routine S1",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Button(
                        onClick = { onRunDeep(question) },
                        enabled = !state.isRunningAi,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        modifier = Modifier
                            .weight(1.25f)
                            .height(48.dp)
                            .testTag("run_deep_analysis_button")
                    ) {
                        if (state.isRunningAi) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(Modifier.width(8.dp))
                        } else {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                        }
                        Text("Deep Analysis", maxLines = 1)
                    }
                }

                if (!state.aiError.isNullOrBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Surface(
                        color = AmberWarning.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, AmberWarning.copy(alpha = 0.4f)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = state.aiError,
                            style = MaterialTheme.typography.bodySmall,
                            color = AmberWarning,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            }
        }

        // 2. Section 16 Structured Analysis Report
        val report = state.latestReport
        if (report == null) {
            item {
                InstitutionalCard(elevated = true) {
                    SectionHeaderRow(
                        title = if (lang == AppLanguage.BM) "Sedia Untuk Penyelidikan Berbukti" else "Ready For Evidence-Governed Research",
                        subtitle = if (lang == AppLanguage.BM) "Protokol Section 16 Dwi-Peringkat" else "Section 16 Dual-Stage Protocol",
                        icon = Icons.Filled.FactCheck
                    )
                    Text(
                        text = if (lang == AppLanguage.BM) {
                            "Tekan 'Deep Analysis' untuk menjalankan saluran 4-peringkat: Pintu Kualiti Data -> Stage-1 (DeepSeek / Deterministik) -> Semakan Skeptikal Gemini -> Sintesis Berstruktur dengan pembatalan & Red-Team."
                        } else {
                            "Tap 'Deep Analysis' to run the 4-stage pipeline: Data Quality Gate -> Stage-1 (DeepSeek / Deterministic) -> Gemini Skeptical Review -> Structured Synthesis with invalidations & Red-Team."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            val isGeminiReviewed = report.reviewStatus.startsWith("GEMINI-REVIEWED")
            val reviewColor = if (isGeminiReviewed) EmeraldVerified else AmberWarning

            // A. STATUS DATA & ROUTING MANIFEST
            item {
                InstitutionalCard(accentColor = reviewColor, elevated = true) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "A. STATUS DATA & MANIFEST",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${report.pair} (${report.timeframe.label}) • ${report.mode.name}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        DataQualityBadge(report.dataQualityState)
                    }

                    Spacer(Modifier.height(10.dp))
                    Surface(
                        color = reviewColor.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, reviewColor.copy(alpha = 0.45f)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (isGeminiReviewed) Icons.Filled.CheckCircle else Icons.Filled.WarningAmber,
                                contentDescription = null,
                                tint = reviewColor,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "${report.reviewStatus} • ${report.estimatedLatencyMs} ms",
                                style = MaterialTheme.typography.labelMedium,
                                color = reviewColor,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MetricStatPill(
                            label = "STAGE-1",
                            value = report.routineModelUsed,
                            modifier = Modifier.weight(1f)
                        )
                        MetricStatPill(
                            label = "STAGE-3",
                            value = report.geminiModelUsed ?: if (lang == AppLanguage.BM) "Tidak Dipanggil" else "Bypassed",
                            valueColor = if (report.geminiModelUsed != null) EmeraldVerified else AmberWarning,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "${if (lang == AppLanguage.BM) "Sebab Eskalasi" else "Escalation"}: ${report.escalationReason}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (report.missingData.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        Surface(
                            color = AmberWarning.copy(alpha = 0.1f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(
                                    text = if (lang == AppLanguage.BM) "Data Hilang / Catatan:" else "Missing Data / Notes:",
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

            // B. OBSERVATIONS & C. INTERPRETATIONS
            item {
                InstitutionalCard {
                    SectionHeaderRow(
                        title = "B. PEMERHATIAN & C. TAFSIRAN",
                        subtitle = if (lang == AppLanguage.BM) "Tag bukti ketat: Pemerhatian vs Tafsiran" else "Strict evidence tags: Observed vs Inferred",
                        icon = Icons.Filled.FactCheck,
                        iconTint = CyanInfo
                    )
                    report.observations.forEach { obs ->
                        EvidenceClaimRow(tag = { EvidenceTagChip(obs.tag) }, text = obs.text, sourceRef = obs.sourceRef)
                    }
                    if (report.observations.isNotEmpty() && report.interpretations.isNotEmpty()) {
                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 8.dp),
                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
                        )
                    }
                    report.interpretations.forEach { interp ->
                        EvidenceClaimRow(tag = { EvidenceTagChip(interp.tag) }, text = interp.text, sourceRef = interp.sourceRef)
                    }
                }
            }

            // D. SCENARIOS & INVALIDATION (Side-by-Side Bullish vs Bearish + Neutral)
            item {
                InstitutionalCard(elevated = true) {
                    SectionHeaderRow(
                        title = "D. SENARIO & PEMBATALAN",
                        subtitle = if (lang == AppLanguage.BM) "Dua sisi wajib beserta syarat pembatalan jelas" else "Mandatory two-sided scenarios with clear invalidation",
                        icon = Icons.Filled.TrackChanges,
                        iconTint = EmeraldVerified
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ScenarioBox(
                            title = report.bullishScenario.title,
                            condition = report.bullishScenario.condition,
                            invalidation = report.bullishScenario.invalidation,
                            accent = EmeraldVerified,
                            modifier = Modifier.weight(1f)
                        )
                        ScenarioBox(
                            title = report.bearishScenario.title,
                            condition = report.bearishScenario.condition,
                            invalidation = report.bearishScenario.invalidation,
                            accent = CoralDanger,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(Modifier.height(10.dp))
                    ScenarioBox(
                        title = report.neutralScenario.title,
                        condition = report.neutralScenario.condition,
                        invalidation = report.neutralScenario.invalidation,
                        accent = CyanInfo,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = if (lang == AppLanguage.BM) "Daftarkan ke Rekod Ramalan Kekal (24 jam):" else "Register to Immutable Forecast Register (24h):",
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

            // E. COUNTERARGUMENTS (RED-TEAM), F. CONFIDENCE, G. AUDIT
            item {
                InstitutionalCard(accentColor = CoralDanger) {
                    SectionHeaderRow(
                        title = "E. RED-TEAM, F. KEYAKINAN & G. AUDIT",
                        icon = Icons.Filled.Gavel,
                        iconTint = CoralDanger
                    )

                    Surface(
                        color = CoralDanger.copy(alpha = 0.09f),
                        border = BorderStroke(1.dp, CoralDanger.copy(alpha = 0.35f)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = if (lang == AppLanguage.BM) "HUJAH BERLAWANAN TERKUAT (RED-TEAM)" else "STRONGEST COUNTERARGUMENTS (RED-TEAM)",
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
                        color = AmberWarning.copy(alpha = 0.08f),
                        border = BorderStroke(1.dp, AmberWarning.copy(alpha = 0.3f)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = if (lang == AppLanguage.BM) "RISIKO & HAD BUKTI" else "RISKS & EVIDENCE LIMITATIONS",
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
                    Surface(
                        color = CyanInfo.copy(alpha = 0.09f),
                        border = BorderStroke(1.dp, CyanInfo.copy(alpha = 0.35f)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Shield, contentDescription = null, modifier = Modifier.size(16.dp), tint = CyanInfo)
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "F. Keyakinan: ${report.confidenceLabel}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = CyanInfo
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(report.confidenceRationale, style = MaterialTheme.typography.bodySmall)
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.WarningAmber, contentDescription = null, modifier = Modifier.size(16.dp), tint = AmberWarning)
                        Spacer(Modifier.width(6.dp))
                        Text("G. Audit Kendiri", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(4.dp))
                    report.auditNotes.forEach { a ->
                        Text(
                            text = "• $a",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 1.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PipelineStageTracker(
    report: AnalysisReport?,
    isRunning: Boolean,
    qualityState: DataQualityState?,
    lang: AppLanguage
) {
    val s0Color = when (qualityState) {
        DataQualityState.PASS -> EmeraldVerified
        DataQualityState.DEGRADED, DataQualityState.STALE -> AmberWarning
        null -> MaterialTheme.colorScheme.onSurfaceVariant
        else -> CoralDanger
    }
    val s1Done = report != null
    val s3Reviewed = report?.reviewStatus?.startsWith("GEMINI-REVIEWED") == true

    val stages = listOf(
        Triple("S0", if (lang == AppLanguage.BM) "Data" else "Gate", s0Color),
        Triple("S1", "DeepSeek", if (isRunning) CyanInfo else if (s1Done) EmeraldVerified else MaterialTheme.colorScheme.onSurfaceVariant),
        Triple("S2", if (lang == AppLanguage.BM) "Eskalasi" else "Escalate", if (report != null) CyanInfo else MaterialTheme.colorScheme.onSurfaceVariant),
        Triple("S3", "Gemini", if (isRunning) IndigoAccent else if (s3Reviewed) EmeraldVerified else if (report != null) AmberWarning else MaterialTheme.colorScheme.onSurfaceVariant)
    )

    Surface(
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            stages.forEachIndexed { idx, (code, label, tint) ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(tint)
                    )
                    Spacer(Modifier.width(5.dp))
                    Column {
                        Text(
                            text = code,
                            style = MaterialTheme.typography.labelSmall,
                            color = tint,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (idx < stages.lastIndex) {
                    Box(
                        modifier = Modifier
                            .width(14.dp)
                            .height(1.dp)
                            .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                    )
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
        color = accent.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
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
