package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.ModelGovernanceEntity
import com.example.data.local.PointInTimeSnapshotEntity
import com.example.data.local.QuantumForecastEntity
import com.example.data.model.AppLanguage
import com.example.data.model.DeploymentMode
import com.example.data.model.HorizonForecastResult
import com.example.data.model.HorizonProbabilityBreakdown
import com.example.data.model.PrequentialMonitorSummary
import com.example.data.model.PriceDistributionEstimate
import com.example.data.model.QuantumActionDecision
import com.example.data.model.QuantumCalibrationDashboard
import com.example.data.model.QuantumCalibrationStatus
import com.example.data.model.QuantumHorizon
import com.example.data.model.QuantumScenario
import com.example.data.model.SystemOperatingHealth
import com.example.ui.components.DataQualityBadge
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
fun QuantumForecastScreen(
    state: LunoUiState,
    quantumRecords: List<QuantumForecastEntity>,
    calibrationDashboard: QuantumCalibrationDashboard,
    prequentialSummary: PrequentialMonitorSummary,
    modelVersions: List<ModelGovernanceEntity>,
    pitSnapshots: List<PointInTimeSnapshotEntity>,
    onSelectHorizon: (QuantumHorizon) -> Unit,
    onRunQuantumForecast: () -> Unit,
    onSaveToLedger: () -> Unit,
    onEvaluateExpired: () -> Unit,
    onPromoteChallenger: (String) -> Unit,
    onRollbackModel: () -> Unit
) {
    val lang = state.language
    val report = state.quantumReport
    val selectedH = state.selectedQuantumHorizon
    val activeHorizonResult = report?.horizonForecasts?.find { it.horizon == selectedH }
        ?: report?.horizonForecasts?.firstOrNull()

    val decisionColor = when (report?.overallDecision) {
        QuantumActionDecision.TRADE -> EmeraldVerified
        QuantumActionDecision.NO_TRADE -> CoralDanger
        else -> AmberWarning
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Section 11 Header & Action Command Bar
        item {
            ProHeroSurface(glowColor = if (report != null) decisionColor else IndigoAccent) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "QUANTUM FORECAST ENGINE",
                            style = MaterialTheme.typography.labelSmall,
                            color = IndigoAccent,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (report != null) {
                                "${report.pair} • ${report.currentPrice?.let { "${report.quoteAsset} %,.2f".format(it) } ?: "[UNAVAILABLE]"}"
                            } else {
                                "${state.selectedPair} • ${if (lang == AppLanguage.BM) "Sedia Dijalankan" else "Ready"}"
                            },
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    if (report != null) {
                        Surface(
                            color = decisionColor.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, decisionColor.copy(alpha = 0.5f)),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(
                                text = report.overallDecision.name,
                                style = MaterialTheme.typography.labelMedium,
                                color = decisionColor,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }

                Spacer(Modifier.height(6.dp))
                if (report != null) {
                    val healthColor = when (report.systemHealth) {
                        SystemOperatingHealth.NORMAL -> EmeraldVerified
                        SystemOperatingHealth.DEGRADED -> AmberWarning
                        SystemOperatingHealth.HALTED -> CoralDanger
                    }
                    val gateMode = report.deploymentGate?.mode ?: DeploymentMode.SHADOW_MODE
                    val modeColor = when (gateMode) {
                        DeploymentMode.LIMITED_READY -> EmeraldVerified
                        DeploymentMode.SHADOW_MODE -> CyanInfo
                        DeploymentMode.NO_TRADE -> CoralDanger
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = healthColor.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, healthColor.copy(alpha = 0.45f)),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = "SISTEM: ${report.systemHealth.name}",
                                style = MaterialTheme.typography.labelSmall,
                                color = healthColor,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        Surface(
                            color = modeColor.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, modeColor.copy(alpha = 0.45f)),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = gateMode.name.replace('_', ' '),
                                style = MaterialTheme.typography.labelSmall,
                                color = modeColor,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                    if (report.systemHealth != SystemOperatingHealth.NORMAL && report.systemHealthReasons.isNotEmpty()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = report.systemHealthReasons.joinToString(" • "),
                            style = MaterialTheme.typography.labelSmall,
                            color = healthColor
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "${LunoStrings.formatUtcOrLocal(report.generatedAtUtcMs, state.timezoneId)} • ${report.dataSources.joinToString(" | ")}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Text(
                        text = if (lang == AppLanguage.BM) {
                            "Ramalan berbilang horizon bebas (15m, 1h, 4h, 24h, 7d), taburan P10–P90, analisis ensembel DeepSeek + Gemini, tadbir urus GEN15 dan kalibrasi kekal."
                        } else {
                            "Independent multi-horizon forecast (15m, 1h, 4h, 24h, 7d), P10–P90 distribution, DeepSeek + Gemini ensemble, GEN15 governance and immutable calibration."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = onRunQuantumForecast,
                    enabled = !state.isRunningQuantum,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("quantum_run_button")
                ) {
                    if (state.isRunningQuantum) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(Modifier.width(8.dp))
                    } else {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(
                        text = if (lang == AppLanguage.BM) "Jana Ramalan Quantum 5-Horizon" else "Run 5-Horizon Quantum Forecast",
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onSaveToLedger,
                        enabled = report != null && !state.isRunningQuantum,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .testTag("quantum_save_ledger_button")
                    ) {
                        Icon(Icons.Filled.BookmarkAdd, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = if (lang == AppLanguage.BM) "Simpan Lejar" else "Save Ledger",
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1
                        )
                    }
                    OutlinedButton(
                        onClick = onEvaluateExpired,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .testTag("quantum_evaluate_button")
                    ) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = if (lang == AppLanguage.BM) "Nilai Tamat" else "Score Expired",
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1
                        )
                    }
                }

                if (!state.quantumStatusMessage.isNullOrBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = state.quantumStatusMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = CyanInfo
                    )
                }
            }
        }

        if (report != null) {
            // 2. Section 10: No-Trade Protection Banner
            if (report.overallDecision == QuantumActionDecision.NO_TRADE || report.overallNoTradeReasons.isNotEmpty()) {
                item {
                    InstitutionalCard(accentColor = CoralDanger, elevated = true) {
                        SectionHeaderRow(
                            title = if (lang == AppLanguage.BM) "Perlindungan No-Trade (Seksyen 10)" else "No-Trade Protection (Sec 10)",
                            subtitle = if (lang == AppLanguage.BM) report.overallDecision.labelBm else report.overallDecision.labelEn,
                            icon = Icons.Filled.Security,
                            iconTint = CoralDanger
                        )
                        report.overallNoTradeReasons.take(6).forEach { reason ->
                            Row(
                                modifier = Modifier.padding(vertical = 2.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Text("• ", color = CoralDanger, fontWeight = FontWeight.Bold)
                                Text(reason, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }

            // 3. Section 2: 5-Horizon Independent Selector Strip (15m, 1h, 4h, 24h, 7d)
            item {
                Text(
                    text = if (lang == AppLanguage.BM) "Ringkasan Horizon Berasingan (Seksyen 2)" else "Independent Multi-Horizon Forecasts",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (lang == AppLanguage.BM) {
                        "Horizon Aktif: ${activeHorizonResult?.horizon?.labelBm ?: selectedH.labelBm} • Ketik kad untuk tukar metrik di bawah"
                    } else {
                        "Active Horizon: ${activeHorizonResult?.horizon?.labelEn ?: selectedH.labelEn} • Tap to rebind cards below"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = CyanInfo
                )
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(report.horizonForecasts, key = { it.horizon.code }) { hRes ->
                        val selected = hRes.horizon == selectedH
                        val hColor = when (hRes.actionDecision) {
                            QuantumActionDecision.TRADE -> EmeraldVerified
                            QuantumActionDecision.NO_TRADE -> CoralDanger
                            QuantumActionDecision.WATCH -> AmberWarning
                        }
                        Surface(
                            modifier = Modifier
                                .clickable { onSelectHorizon(hRes.horizon) }
                                .testTag("quantum_horizon_${hRes.horizon.code}"),
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) IndigoAccent.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) IndigoAccent else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                            )
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = hRes.horizon.code,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (selected) IndigoAccent else MaterialTheme.colorScheme.onSurface
                                    )
                                    Surface(
                                        color = hColor.copy(alpha = 0.16f),
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            text = hRes.actionDecision.name,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = hColor,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "B:${"%.0f".format(hRes.probabilities.directionalBullishPct)}% S:${"%.0f".format(hRes.probabilities.directionalBearishPct)}% N:${"%.0f".format(hRes.probabilities.directionalNeutralPct)}%",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "TF ${hRes.horizon.sourceTimeframe.label} • ${hRes.candleCount} lilin",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CyanInfo
                                )
                            }
                        }
                    }
                }
            }

            if (activeHorizonResult != null) {
                // 4. Section 3: Probability Engine Breakdown Card
                item {
                    HorizonProbabilityCard(
                        result = activeHorizonResult,
                        lang = lang
                    )
                }

                // 5. Section 4: Price Distribution Engine Card
                item {
                    PriceDistributionCard(
                        dist = activeHorizonResult.distribution,
                        quoteAsset = report.quoteAsset,
                        horizon = activeHorizonResult.horizon,
                        uncertaintyLabel = activeHorizonResult.uncertaintyLevelLabel,
                        expectedRr = activeHorizonResult.expectedRewardToRisk,
                        lang = lang
                    )
                }

                // 6. Section 8: Scenario Engine Cards
                item {
                    ScenarioEngineCard(
                        result = activeHorizonResult,
                        lang = lang
                    )
                }
            }

            // 7. Section 5 & 12: Advanced Market Factors
            item {
                QuantumAdvancedFactorsCard(
                    factors = report.marketFactors,
                    lang = lang
                )
            }

            // 8. Section 6 & 7: AI Ensemble (DeepSeek + Gemini) & News Intelligence
            item {
                QuantumEnsembleAndNewsCard(
                    ensemble = report.aiEnsemble,
                    newsIntel = report.newsIntel,
                    lang = lang
                )
            }

            // 9. Section 12: Zero Hallucination Audit Note
            item {
                InstitutionalCard(accentColor = EmeraldVerified) {
                    Text(
                        text = report.zeroHallucinationAuditNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // 10. GEN15 Governance, Tail-Risk, Decision Utility, Execution Reality & Deployment Gate
        item {
            Gen15GovernancePanel(
                report = report,
                prequentialSummary = prequentialSummary,
                modelVersions = modelVersions,
                pitSnapshots = pitSnapshots,
                timezoneId = state.timezoneId,
                lang = lang,
                onPromoteChallenger = onPromoteChallenger,
                onRollbackModel = onRollbackModel
            )
        }

        // 11. Section 9: Prediction Calibration Dashboard & Immutable Ledger
        item {
            QuantumCalibrationLedgerCard(
                dashboard = calibrationDashboard,
                records = quantumRecords,
                timezoneId = state.timezoneId,
                lang = lang
            )
        }
    }
}

@Composable
private fun HorizonProbabilityCard(
    result: HorizonForecastResult,
    lang: AppLanguage
) {
    val probs: HorizonProbabilityBreakdown = result.probabilities
    val isCal = probs.calibrationStatus == QuantumCalibrationStatus.CALIBRATED
    InstitutionalCard(accentColor = IndigoAccent, elevated = true) {
        SectionHeaderRow(
            title = if (lang == AppLanguage.BM) {
                "Enjin Kebarangkalian — ${result.horizon.labelBm} (Seksyen 3)"
            } else {
                "Probability Engine — ${result.horizon.labelEn}"
            },
            subtitle = result.technicalSummary,
            icon = Icons.Filled.Timeline,
            iconTint = IndigoAccent,
            trailing = { DataQualityBadge(probs.dataQuality) }
        )

        // Stacked 100% probability bar: Bullish + Bearish + Neutral
        val bFrac = (probs.directionalBullishPct / 100.0).toFloat().coerceIn(0.01f, 1f)
        val rFrac = (probs.directionalBearishPct / 100.0).toFloat().coerceIn(0.01f, 1f)
        val nFrac = (probs.directionalNeutralPct / 100.0).toFloat().coerceIn(0.01f, 1f)

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(14.dp)
                .clip(RoundedCornerShape(7.dp))
        ) {
            Box(modifier = Modifier.weight(bFrac).height(14.dp).background(EmeraldVerified))
            Box(modifier = Modifier.weight(rFrac).height(14.dp).background(CoralDanger))
            Box(modifier = Modifier.weight(nFrac).height(14.dp).background(CyanInfo))
        }
        Spacer(Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MetricStatPill("P(BULLISH)", "${"%.1f".format(probs.directionalBullishPct)}%", EmeraldVerified, Modifier.weight(1f))
            MetricStatPill("P(BEARISH)", "${"%.1f".format(probs.directionalBearishPct)}%", CoralDanger, Modifier.weight(1f))
            MetricStatPill("P(NEUTRAL)", "${"%.1f".format(probs.directionalNeutralPct)}%", CyanInfo, Modifier.weight(1f))
        }

        Spacer(Modifier.height(10.dp))
        Surface(
            color = (if (isCal) EmeraldVerified else AmberWarning).copy(alpha = 0.14f),
            border = BorderStroke(1.dp, (if (isCal) EmeraldVerified else AmberWarning).copy(alpha = 0.4f)),
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(10.dp)) {
                Text(
                    text = probs.calibrationStatus.label,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isCal) EmeraldVerified else AmberWarning,
                    fontWeight = FontWeight.Bold
                )
                Text(probs.calibrationNote, style = MaterialTheme.typography.bodySmall)
            }
        }

        Spacer(Modifier.height(10.dp))
        Text(
            text = if (lang == AppLanguage.BM) "4 Metrik Diasingkan (Seksyen 3):" else "4 Strictly Separated Measures:",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = "1. Kebarangkalian Arah: Bullish ${"%.1f".format(probs.directionalBullishPct)}% / Bearish ${"%.1f".format(probs.directionalBearishPct)}% / Neutral ${"%.1f".format(probs.directionalNeutralPct)}%",
            style = MaterialTheme.typography.bodySmall
        )
        Text(
            text = "2. Kebarangkalian Sasaran Tercapai: ${probs.targetReachedProbabilityPct?.let { "%.1f%%".format(it) } ?: "[UNAVAILABLE]"}",
            style = MaterialTheme.typography.bodySmall
        )
        Text(
            text = "3. Keyakinan Model: ${probs.modelConfidenceLabel}",
            style = MaterialTheme.typography.bodySmall
        )
        Text(
            text = "4. Kualiti Data (${result.horizon.sourceTimeframe.label}): ${probs.dataQuality.label} (${result.candleSource})",
            style = MaterialTheme.typography.bodySmall
        )
    }
}

@Composable
private fun PriceDistributionCard(
    dist: PriceDistributionEstimate?,
    quoteAsset: String,
    horizon: QuantumHorizon,
    uncertaintyLabel: String,
    expectedRr: Double?,
    lang: AppLanguage
) {
    InstitutionalCard(elevated = true) {
        SectionHeaderRow(
            title = if (lang == AppLanguage.BM) "Taburan Harga & Risiko — ${horizon.code} (Seksyen 4)" else "Price Distribution — ${horizon.code}",
            subtitle = "Ketidakpastian: $uncertaintyLabel${expectedRr?.let { " • R:R ${"%.2f".format(it)}" } ?: ""}",
            icon = Icons.Filled.ShowChart,
            iconTint = CyanInfo
        )

        if (dist == null) {
            Text(
                text = "[UNAVAILABLE] Data lilin sejarah tidak mencukupi untuk mengira julat taburan P10–P90.",
                style = MaterialTheme.typography.bodySmall,
                color = AmberWarning
            )
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MetricStatPill(
                    "JANGKA PULANGAN",
                    "${"%+.2f".format(dist.expectedReturnPct)}%",
                    if (dist.expectedReturnPct >= 0) EmeraldVerified else CoralDanger,
                    Modifier.weight(1f)
                )
                MetricStatPill(
                    "HARGA JANGKAAN",
                    "$quoteAsset ${formatCompactPrice(dist.expectedPrice)}",
                    CyanInfo,
                    Modifier.weight(1f)
                )
                MetricStatPill(
                    "MEDIAN (P50)",
                    "$quoteAsset ${formatCompactPrice(dist.medianPrice)}",
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                MetricStatPill("P10", formatCompactPrice(dist.p10Price), CoralDanger, Modifier.weight(1f))
                MetricStatPill("P25", formatCompactPrice(dist.p25Price), AmberWarning, Modifier.weight(1f))
                MetricStatPill("P75", formatCompactPrice(dist.p75Price), EmeraldVerified, Modifier.weight(1f))
                MetricStatPill("P90", formatCompactPrice(dist.p90Price), EmeraldVerified, Modifier.weight(1f))
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MetricStatPill("VOLATILITI", "${"%.2f".format(dist.expectedVolatilityPct)}%", modifier = Modifier.weight(1f))
                MetricStatPill("MAE (RISIKO)", "-${"%.2f".format(dist.maeEstimatePct)}%", CoralDanger, Modifier.weight(1f))
                MetricStatPill("MFE (POTENSI)", "+${"%.2f".format(dist.mfeEstimatePct)}%", EmeraldVerified, Modifier.weight(1f))
            }
        }
    }
}

private fun formatCompactPrice(price: Double): String = when {
    price >= 10_000.0 -> "%,.0f".format(price)
    price >= 100.0 -> "%,.2f".format(price)
    else -> "%,.4f".format(price)
}

@Composable
private fun ScenarioEngineCard(
    result: HorizonForecastResult,
    lang: AppLanguage
) {
    InstitutionalCard(elevated = true) {
        SectionHeaderRow(
            title = if (lang == AppLanguage.BM) "Enjin 3 Senario — ${result.horizon.code} (Seksyen 8)" else "Scenario Engine — ${result.horizon.code}",
            subtitle = if (lang == AppLanguage.BM) "Syarat pencetus, bukti, sasaran & paras batal" else "Triggers, evidence, target & invalidation",
            icon = Icons.Filled.Warning,
            iconTint = AmberWarning
        )
        ScenarioRowBlock(result.bullishScenario, EmeraldVerified)
        Spacer(Modifier.height(8.dp))
        ScenarioRowBlock(result.bearishScenario, CoralDanger)
        Spacer(Modifier.height(8.dp))
        ScenarioRowBlock(result.neutralScenario, CyanInfo)
    }
}

@Composable
private fun ScenarioRowBlock(
    scenario: QuantumScenario,
    accent: Color
) {
    Surface(
        color = accent.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = scenario.directionLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = accent,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = scenario.expectedDuration,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(3.dp))
            Text("Pencetus: ${scenario.triggerCondition}", style = MaterialTheme.typography.bodySmall)
            Text(
                text = "Sasaran: ${scenario.targetPrice} • Batal: ${scenario.invalidationLevel}",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (scenario.supportingEvidence.isNotEmpty()) {
                Text(
                    text = "Bukti: ${scenario.supportingEvidence.joinToString(" | ")}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (scenario.changeRisks.isNotEmpty()) {
                Text(
                    text = "Risiko berubah: ${scenario.changeRisks.joinToString("; ")}",
                    style = MaterialTheme.typography.labelSmall,
                    color = AmberWarning
                )
            }
        }
    }
}
