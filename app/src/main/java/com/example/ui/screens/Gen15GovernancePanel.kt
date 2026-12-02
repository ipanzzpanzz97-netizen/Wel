package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.filled.TrackChanges
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.ModelGovernanceEntity
import com.example.data.local.PointInTimeSnapshotEntity
import com.example.data.model.AppLanguage
import com.example.data.model.DeploymentMode
import com.example.data.model.PrequentialMonitorSummary
import com.example.data.model.QuantumForecastReport
import com.example.ui.components.InstitutionalCard
import com.example.ui.components.MetricStatPill
import com.example.ui.components.SectionHeaderRow
import com.example.ui.i18n.LunoStrings
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.CyanInfo
import com.example.ui.theme.EmeraldVerified
import com.example.ui.theme.IndigoAccent

@Composable
fun Gen15GovernancePanel(
    report: QuantumForecastReport?,
    prequentialSummary: PrequentialMonitorSummary,
    modelVersions: List<ModelGovernanceEntity>,
    pitSnapshots: List<PointInTimeSnapshotEntity>,
    timezoneId: String,
    lang: AppLanguage,
    onPromoteChallenger: (String) -> Unit,
    onRollbackModel: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (report != null) {
            report.deploymentGate?.let { gate ->
                val gateColor = when (gate.mode) {
                    DeploymentMode.LIMITED_READY -> EmeraldVerified
                    DeploymentMode.SHADOW_MODE -> CyanInfo
                    DeploymentMode.NO_TRADE -> CoralDanger
                }
                InstitutionalCard(accentColor = gateColor, elevated = true) {
                    SectionHeaderRow(
                        title = if (lang == AppLanguage.BM) {
                            "Gerbang Pengeluaran 7-Perkara (GEN15 S12)"
                        } else {
                            "7-Point Deployment Gate (GEN15 S12)"
                        },
                        subtitle = "${gate.passedCount}/${gate.totalCount} lulus • ${if (lang == AppLanguage.BM) gate.mode.labelBm else gate.mode.labelEn}",
                        icon = Icons.Filled.Security,
                        iconTint = gateColor
                    )
                    Text(
                        text = gate.rationale,
                        style = MaterialTheme.typography.bodySmall,
                        color = gateColor,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(8.dp))
                    gate.items.forEach { item ->
                        val itemColor = if (item.passed) EmeraldVerified else CoralDanger
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 3.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = if (item.passed) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                                contentDescription = null,
                                tint = itemColor,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${item.gateNumber}. ${if (lang == AppLanguage.BM) item.titleBm else item.titleEn}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = itemColor
                                )
                                Text(
                                    text = item.detail,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            report.decisionUtility?.let { util ->
                InstitutionalCard(accentColor = IndigoAccent, elevated = true) {
                    SectionHeaderRow(
                        title = if (lang == AppLanguage.BM) {
                            "Utiliti Keputusan Bersih (GEN15 S3)"
                        } else {
                            "Decision-Utility Optimization (GEN15 S3)"
                        },
                        subtitle = "Pilihan: ${util.selectedAction.name} • Net Edge ${"%+.2f".format(util.netEdgePct)}% (Min ${"%.2f".format(util.minimumEdgeThresholdPct)}%)",
                        icon = Icons.Filled.Analytics,
                        iconTint = IndigoAccent
                    )
                    Text(
                        text = util.summaryNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    util.options.forEach { opt ->
                        val isChosen = opt.action == util.selectedAction
                        val rowAccent = when {
                            isChosen && opt.netUtilityPct > 0.0 -> EmeraldVerified
                            isChosen -> CyanInfo
                            !opt.feasible -> CoralDanger
                            else -> MaterialTheme.colorScheme.outline
                        }
                        Surface(
                            color = if (isChosen) rowAccent.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
                            border = BorderStroke(1.dp, rowAccent.copy(alpha = if (isChosen) 0.55f else 0.25f)),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 3.dp)
                        ) {
                            Column(modifier = Modifier.padding(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${opt.action.name}${if (isChosen) " (DIPILIH)" else ""}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isChosen) rowAccent else MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Net ${"%+.2f".format(opt.netUtilityPct)}%",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (opt.netUtilityPct >= 0.0) EmeraldVerified else CoralDanger
                                    )
                                }
                                Text(
                                    text = "Kasar ${"%+.2f".format(opt.expectedGrossReturnPct)}% • Kos Luno -${"%.2f".format(opt.transactionCostPct)}% • Penalti CVaR -${"%.2f".format(opt.tailRiskPenaltyPct)}%",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = opt.rationale,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            if (report.tailRisk != null || report.executionAudit != null) {
                InstitutionalCard(
                    accentColor = if (report.tailRisk?.limitBreached == true) CoralDanger else AmberWarning,
                    elevated = true
                ) {
                    SectionHeaderRow(
                        title = if (lang == AppLanguage.BM) {
                            "Risiko Ekor & Realiti Eksekusi (GEN15 S4 & S9)"
                        } else {
                            "Tail Risk & Execution Reality (GEN15 S4 & S9)"
                        },
                        subtitle = "Student-t df=${report.tailRisk?.studentTDf ?: 4} • Simulasi Luno 0.70% Maker",
                        icon = Icons.Filled.ShowChart,
                        iconTint = AmberWarning
                    )

                    report.tailRisk?.let { tr ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            MetricStatPill("VaR 95%", "-${"%.2f".format(tr.var95Pct)}%", AmberWarning, Modifier.weight(1f))
                            MetricStatPill("VaR 99%", "-${"%.2f".format(tr.var99Pct)}%", CoralDanger, Modifier.weight(1f))
                            MetricStatPill("CVaR 95%", "-${"%.2f".format(tr.cvar95Pct)}%", AmberWarning, Modifier.weight(1f))
                            MetricStatPill("CVaR 99%", "-${"%.2f".format(tr.cvar99Pct)}%", CoralDanger, Modifier.weight(1f))
                        }
                        Spacer(Modifier.height(8.dp))
                        Gen15KeyValRow("Ujian Jurang Harga (Gap)", "-${"%.2f".format(tr.gapStressLossPct)}%")
                        Gen15KeyValRow("Kejutan Spread", "${"%.1f".format(tr.spreadShockBps)} bps")
                        Gen15KeyValRow("Simulasi Flash Crash", "-${"%.2f".format(tr.flashCrashLossPct)}%")
                        Gen15KeyValRow("Kekurangan Kecairan", tr.liquidityDroughtNote)
                        if (tr.limitBreached && !tr.breachReason.isNullOrBlank()) {
                            Text(
                                text = "AMARAN HAD RISIKO: ${tr.breachReason}",
                                style = MaterialTheme.typography.labelSmall,
                                color = CoralDanger,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    report.executionAudit?.let { ex ->
                        Spacer(Modifier.height(8.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                        Spacer(Modifier.height(8.dp))
                        Gen15KeyValRow(
                            "Carta vs Bid / Ask",
                            "${ex.chartLastPrice?.let { "%,.2f".format(it) } ?: "N/A"} | B ${ex.bestBidPrice?.let { "%,.2f".format(it) } ?: "N/A"} / A ${ex.bestAskPrice?.let { "%,.2f".format(it) } ?: "N/A"}"
                        )
                        Gen15KeyValRow(
                            "Simulasi Isi Luno",
                            ex.simulatedFillPrice?.let { "${report.quoteAsset} %,.2f".format(it) } ?: "[UNAVAILABLE]"
                        )
                        Gen15KeyValRow("Fi Pusingan Luno", "${"%.2f".format(ex.roundTripFeePct)}% (0.35% × 2)")
                        Gen15KeyValRow("Anggaran Slippage", "${"%.1f".format(ex.simulatedSlippageBps)} bps")
                        Gen15KeyValRow("Isi Separa (Depth)", "${"%.0f".format(ex.partialFillRatioPct)}%")
                        Gen15KeyValRow("Risiko Gagal Order", ex.orderFailureRisk)
                        Text(
                            text = ex.limitFillAssumptionNote,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (report.adversarialAudit != null || report.multipleTesting != null) {
                InstitutionalCard(accentColor = CyanInfo) {
                    SectionHeaderRow(
                        title = if (lang == AppLanguage.BM) {
                            "Audit Adversari & Kawalan Ujian Berganda (S5 & S8)"
                        } else {
                            "Adversarial Critique & Multiple-Testing Control"
                        },
                        subtitle = report.adversarialAudit?.criticLabel ?: "Critic",
                        icon = Icons.Filled.Hub,
                        iconTint = CyanInfo
                    )
                    report.adversarialAudit?.let { adv ->
                        Text(
                            text = adv.opposingScenarioSummary,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium
                        )
                        if (adv.detectedBiases.isNotEmpty()) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Bias Dikesan: ${adv.detectedBiases.joinToString(", ")}",
                                style = MaterialTheme.typography.labelSmall,
                                color = AmberWarning,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (adv.invalidatingEvidence.isNotEmpty()) {
                            Spacer(Modifier.height(4.dp))
                            adv.invalidatingEvidence.forEach { ev ->
                                Text("• $ev", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    report.multipleTesting?.let { mt ->
                        Spacer(Modifier.height(8.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                        Spacer(Modifier.height(8.dp))
                        Gen15KeyValRow("Jumlah Percubaan (Trials)", "${mt.totalTrialsRecorded}")
                        Gen15KeyValRow("Embargo Walk-Forward", "${mt.purgedEmbargoCandles} lilin (Purged)")
                        Gen15KeyValRow("Lipatan CPCV", "${mt.cpcvFoldsEvaluated} fold")
                        Gen15KeyValRow("Risiko Bias Pemilihan", mt.selectionBiasRiskLabel)
                        Text(
                            text = mt.deflatedEdgeWarning,
                            style = MaterialTheme.typography.labelSmall,
                            color = AmberWarning
                        )
                        Text(
                            text = mt.untouchedHoldoutNote,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (report.dataLineage.isNotEmpty() || report.reproducibilityId != null) {
                InstitutionalCard(accentColor = EmeraldVerified) {
                    SectionHeaderRow(
                        title = if (lang == AppLanguage.BM) {
                            "Salasilah Data & Kebolehulangan SHA-256 (S1 & S11)"
                        } else {
                            "Data Lineage & SHA-256 Reproducibility"
                        },
                        subtitle = "Repro ID: ${report.reproducibilityId ?: "N/A"}",
                        icon = Icons.Filled.Timeline,
                        iconTint = EmeraldVerified
                    )
                    report.inputHashSha256?.let { hash ->
                        Text(
                            text = "SHA-256 Input: ${hash.take(24)}... (PIT Snapshot Terrekod: ${pitSnapshots.size})",
                            style = MaterialTheme.typography.labelSmall,
                            color = CyanInfo,
                            fontWeight = FontWeight.Medium
                        )
                        Spacer(Modifier.height(6.dp))
                    }
                    report.dataLineage.forEach { rec ->
                        val lagTxt = rec.lagMs?.let { "${it / 1000}s lag" } ?: "N/A"
                        Gen15KeyValRow(
                            label = "${rec.datasetName} (${rec.source})",
                            value = if (rec.conflictDetected) "KONFLIK • $lagTxt" else "Tersedia • $lagTxt",
                            valueColor = if (rec.conflictDetected) CoralDanger else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        // Prequential Drift Monitor (Sec 7)
        InstitutionalCard(
            accentColor = if (prequentialSummary.expectancyDecayAlert) CoralDanger else CyanInfo
        ) {
            SectionHeaderRow(
                title = if (lang == AppLanguage.BM) {
                    "Pemantauan Prequential & Drift (GEN15 S7)"
                } else {
                    "Prequential Monitoring & Drift"
                },
                subtitle = prequentialSummary.statusNote,
                icon = Icons.Filled.TrackChanges,
                iconTint = if (prequentialSummary.expectancyDecayAlert) CoralDanger else CyanInfo
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MetricStatPill("SELESAI", "${prequentialSummary.settledCount}", EmeraldVerified, Modifier.weight(1f))
                MetricStatPill("PENDING", "${prequentialSummary.pendingImmatureCount}", AmberWarning, Modifier.weight(1f))
                MetricStatPill(
                    "NO-TRADE",
                    "${"%.0f".format(prequentialSummary.noTradeRatePct)}%",
                    CyanInfo,
                    Modifier.weight(1f)
                )
                MetricStatPill(
                    "BRIER DRIFT",
                    prequentialSummary.calibrationDriftScore?.let { "%+.3f".format(it) } ?: "N/A",
                    if (prequentialSummary.expectancyDecayAlert) CoralDanger else MaterialTheme.colorScheme.onSurface,
                    Modifier.weight(1f)
                )
            }
        }

        // Model Governance & Instant Rollback (Sec 6)
        InstitutionalCard(accentColor = IndigoAccent, elevated = true) {
            SectionHeaderRow(
                title = if (lang == AppLanguage.BM) {
                    "Tadbir Urus Model & Rollback (GEN15 S6)"
                } else {
                    "Model Governance & Version Control"
                },
                subtitle = if (lang == AppLanguage.BM) {
                    "Champion/Challenger • Syarat >= 2 ujian disahkan sebelum naik taraf"
                } else {
                    "Champion/Challenger • Requires >= 2 validated tests to promote"
                },
                icon = Icons.Filled.Refresh,
                iconTint = IndigoAccent
            )
            if (modelVersions.isEmpty()) {
                Text(
                    text = "Versi Champion lalai sedang dimulakan...",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                modelVersions.take(5).forEach { mv ->
                    val roleColor = when {
                        mv.isActive -> EmeraldVerified
                        mv.role == "ROLLED_BACK" -> CoralDanger
                        else -> AmberWarning
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                        border = BorderStroke(1.dp, roleColor.copy(alpha = 0.4f)),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp)
                    ) {
                        Column(modifier = Modifier.padding(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${mv.versionId} • ${mv.modelName}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = if (mv.isActive) "${mv.role} (AKTIF)" else mv.role,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = roleColor,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = "Prompt ${mv.promptVersion} • ${mv.paramsSummary}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "${mv.changeReason} • ${LunoStrings.formatUtcOrLocal(mv.createdAtUtcMs, timezoneId)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (!mv.isActive && mv.role == "CHALLENGER") {
                                TextButton(
                                    onClick = { onPromoteChallenger(mv.versionId) },
                                    modifier = Modifier.testTag("promote_model_${mv.versionId}")
                                ) {
                                    Text(if (lang == AppLanguage.BM) "Uji & Naik Taraf Challenger" else "Promote Challenger")
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            OutlinedButton(
                onClick = onRollbackModel,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("rollback_model_button")
            ) {
                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (lang == AppLanguage.BM) "Rollback Segera ke Versi Terdahulu" else "Instant Rollback to Previous Version",
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun Gen15KeyValRow(
    label: String,
    value: String,
    valueColor: Color = MaterialTheme.colorScheme.onSurface
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.45f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = valueColor,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(0.55f)
        )
    }
}
