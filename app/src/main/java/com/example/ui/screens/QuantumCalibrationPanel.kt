package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.filled.TrackChanges
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.QuantumForecastEntity
import com.example.data.model.AdvancedMarketFactors
import com.example.data.model.AiEnsembleSummary
import com.example.data.model.AppLanguage
import com.example.data.model.EvidenceTag
import com.example.data.model.NewsIntelligenceReport
import com.example.data.model.QuantumCalibrationDashboard
import com.example.ui.components.EvidenceTagChip
import com.example.ui.components.InstitutionalCard
import com.example.ui.components.MetricStatPill
import com.example.ui.components.SectionHeaderRow
import com.example.ui.i18n.LunoStrings
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.CyanInfo
import com.example.ui.theme.EmeraldVerified

@Composable
fun QuantumAdvancedFactorsCard(
    factors: AdvancedMarketFactors,
    lang: AppLanguage
) {
    InstitutionalCard(elevated = true) {
        SectionHeaderRow(
            title = if (lang == AppLanguage.BM) "Analisis Pasaran Lanjutan (Seksyen 5 & 12)" else "Advanced Market Structure",
            subtitle = factors.doubleCountGuardNote,
            icon = Icons.Filled.Analytics,
            iconTint = CyanInfo
        )

        FactorKeyValueRow("BOS / Struktur", factors.bosSignal)
        FactorKeyValueRow("CHoCH / Peralihan", factors.chochSignal)
        FactorKeyValueRow("Liquidity Sweep", factors.liquiditySweepSignal)
        FactorKeyValueRow("False Breakout", factors.falseBreakoutSignal)
        FactorKeyValueRow("Volume Profile POC", factors.volumeProfilePoc)
        FactorKeyValueRow("Imbangan Buku Pesanan", factors.orderBookImbalance)
        FactorKeyValueRow("Spread Semasa", factors.spreadBpsText)
        FactorKeyValueRow("Volume Delta", factors.volumeDeltaText)
        FactorKeyValueRow("Korelasi BTC", factors.btcCorrelationText)
        FactorKeyValueRow("Korelasi Aset Silang", factors.crossAssetCorrelationText)
        FactorKeyValueRow("Funding Rate", factors.fundingRateText, highlightUnavailable = true)
        FactorKeyValueRow("Open Interest", factors.openInterestText, highlightUnavailable = true)
        FactorKeyValueRow("Zon Sokongan", factors.supportZoneText)
        FactorKeyValueRow("Zon Rintangan", factors.resistanceZoneText)

        if (factors.technicalObservations.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
            Spacer(Modifier.height(8.dp))
            Text(
                text = if (lang == AppLanguage.BM) "Pengasingan Bukti ([OBSERVED] vs [INFERRED])" else "Evidence Separation",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(6.dp))
            factors.technicalObservations.forEach { claim ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    EvidenceTagChip(tag = claim.tag)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = claim.text,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun FactorKeyValueRow(
    label: String,
    value: String,
    highlightUnavailable: Boolean = false
) {
    val isUnavail = highlightUnavailable || value.contains("[UNAVAILABLE]")
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.42f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = if (isUnavail) AmberWarning else MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(0.58f)
        )
    }
}

@Composable
fun QuantumEnsembleAndNewsCard(
    ensemble: AiEnsembleSummary,
    newsIntel: NewsIntelligenceReport,
    lang: AppLanguage
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        InstitutionalCard(
            accentColor = if (ensemble.modelsDisagree) CoralDanger else CyanInfo,
            elevated = true
        ) {
            SectionHeaderRow(
                title = if (lang == AppLanguage.BM) "Ensembel AI (DeepSeek + Gemini)" else "AI Ensemble (DeepSeek + Gemini)",
                subtitle = if (ensemble.modelsDisagree) {
                    if (lang == AppLanguage.BM) "PERCANGGAHAN DIKESAN — TIADA PERSETUJUAN PAKSA" else "DISAGREEMENT PRESERVED"
                } else {
                    if (lang == AppLanguage.BM) "Stage-1 Pemantauan + Stage-3 Semakan Mendalam" else "Stage-1 Monitoring + Stage-3 Deep Audit"
                },
                icon = Icons.Filled.Hub,
                iconTint = if (ensemble.modelsDisagree) CoralDanger else CyanInfo
            )

            if (ensemble.modelsDisagree && !ensemble.disagreementReason.isNullOrBlank()) {
                Surface(
                    color = CoralDanger.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, CoralDanger.copy(alpha = 0.45f)),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.Warning, contentDescription = null, tint = CoralDanger)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = ensemble.disagreementReason,
                            style = MaterialTheme.typography.bodySmall,
                            color = CoralDanger,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
            }

            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Text(
                        text = "DeepSeek / Stage-1 (${ensemble.deepSeekDirection ?: "N/A"})",
                        style = MaterialTheme.typography.labelLarge,
                        color = CyanInfo,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(ensemble.deepSeekSummary, style = MaterialTheme.typography.bodySmall)
                }
            }
            Spacer(Modifier.height(8.dp))
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Text(
                        text = "Gemini / Stage-3 (${ensemble.geminiDirection ?: if (ensemble.geminiInvoked) "DISAHKAN" else "TIDAK DIPANGGIL"})",
                        style = MaterialTheme.typography.labelLarge,
                        color = EmeraldVerified,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(ensemble.geminiSummary, style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        InstitutionalCard(
            accentColor = if (newsIntel.hasCriticalUnverifiedNews) AmberWarning else CyanInfo.copy(alpha = 0.6f)
        ) {
            SectionHeaderRow(
                title = if (lang == AppLanguage.BM) "Perisikan Berita & Makro (Seksyen 6)" else "News & Macro Intelligence",
                subtitle = newsIntel.macroSummary,
                icon = Icons.Filled.Newspaper,
                iconTint = if (newsIntel.hasCriticalUnverifiedNews) AmberWarning else CyanInfo
            )
            Text(
                text = newsIntel.caveatNote,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
            if (newsIntel.items.isEmpty()) {
                Text(
                    text = "[UNAVAILABLE] Tiada item berita berkaitan dimuatkan.",
                    style = MaterialTheme.typography.bodySmall,
                    color = AmberWarning
                )
            } else {
                newsIntel.items.take(5).forEach { item ->
                    val vColor = if (item.verificationTag == EvidenceTag.UNVERIFIED) AmberWarning else EmeraldVerified
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                        border = BorderStroke(1.dp, vColor.copy(alpha = 0.35f)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${item.categoryTag} • ${item.publisher}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "${item.ageHours}j lalu",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    softWrap = false
                                )
                                Spacer(Modifier.width(6.dp))
                                EvidenceTagChip(tag = item.verificationTag)
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(item.headline, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.height(3.dp))
                            Text(item.pricedInAssessment, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(item.impactOnBtcAndAlts, style = MaterialTheme.typography.labelSmall, color = CyanInfo)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun QuantumCalibrationLedgerCard(
    dashboard: QuantumCalibrationDashboard,
    records: List<QuantumForecastEntity>,
    timezoneId: String,
    lang: AppLanguage
) {
    InstitutionalCard(accentColor = CyanInfo, elevated = true) {
        SectionHeaderRow(
            title = if (lang == AppLanguage.BM) "Kalibrasi Ramalan Kekal (Seksyen 9)" else "Immutable Calibration Dashboard",
            subtitle = dashboard.statusNote,
            icon = Icons.Filled.TrackChanges,
            iconTint = CyanInfo
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MetricStatPill("REKOD", "${dashboard.totalRecords}", modifier = Modifier.weight(1f))
            MetricStatPill(
                "KETEPATAN",
                dashboard.directionalAccuracyPct?.let { "%.1f%%".format(it) } ?: "N/A",
                valueColor = EmeraldVerified,
                modifier = Modifier.weight(1f)
            )
            MetricStatPill(
                "BRIER",
                dashboard.brierScore?.let { "%.3f".format(it) } ?: "N/A",
                valueColor = CyanInfo,
                modifier = Modifier.weight(1f)
            )
            MetricStatPill(
                "LOG LOSS",
                dashboard.logLoss?.let { "%.3f".format(it) } ?: "N/A",
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MetricStatPill(
                "MAE HARGA",
                dashboard.maeAbsolute?.let { "%.2f".format(it) } ?: "N/A",
                modifier = Modifier.weight(1f)
            )
            MetricStatPill(
                "RMSE HARGA",
                dashboard.rmseAbsolute?.let { "%.2f".format(it) } ?: "N/A",
                modifier = Modifier.weight(1f)
            )
            MetricStatPill(
                "DINILAI / TUNGGU",
                "${dashboard.evaluatedRecords} / ${dashboard.pendingRecords}",
                modifier = Modifier.weight(1f)
            )
        }

        if (dashboard.calibrationCurve.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = "Calibration Curve (Ramalan vs Kekerapan Sebenar)",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold
            )
            dashboard.calibrationCurve.forEach { pt ->
                FactorKeyValueRow(
                    label = "${pt.binLabel} (n=${pt.count})",
                    value = "Ramal ${"%.1f".format(pt.avgPredictedPct)}% vs Sebenar ${"%.1f".format(pt.observedFrequencyPct)}%"
                )
            }
        }

        if (dashboard.byHorizon.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Text("Prestasi Mengikut Horizon", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            dashboard.byHorizon.forEach { h ->
                FactorKeyValueRow(
                    label = "${h.groupLabel} (n=${h.count})",
                    value = "Acc ${h.directionalAccuracyPct?.let { "%.1f%%".format(it) } ?: "N/A"} · Brier ${h.brierScore?.let { "%.3f".format(it) } ?: "N/A"}"
                )
            }
        }

        if (dashboard.byRegime.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Text("Prestasi Mengikut Regim Pasaran", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            dashboard.byRegime.forEach { r ->
                FactorKeyValueRow(
                    label = "${r.groupLabel} (n=${r.count})",
                    value = "Acc ${r.directionalAccuracyPct?.let { "%.1f%%".format(it) } ?: "N/A"} · Brier ${r.brierScore?.let { "%.3f".format(it) } ?: "N/A"}"
                )
            }
        }

        if (records.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Lejar Kekal Terkini (${records.size} — tidak boleh dipadam/diubah)",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(6.dp))
            records.take(10).forEach { rec ->
                val statusColor: Color = when (rec.outcomeStatus) {
                    "BULLISH" -> EmeraldVerified
                    "BEARISH" -> CoralDanger
                    "NEUTRAL" -> CyanInfo
                    "EXPIRED_UNAVAILABLE" -> AmberWarning
                    else -> MaterialTheme.colorScheme.primary
                }
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                    border = BorderStroke(1.dp, statusColor.copy(alpha = 0.35f)),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp)
                ) {
                    Column(modifier = Modifier.padding(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${rec.pair} • ${rec.horizonCode} • ${rec.actionDecision}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = rec.outcomeStatus,
                                style = MaterialTheme.typography.labelSmall,
                                color = statusColor,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = "P(Bull ${"%.0f".format(rec.pBullish * 100)}% | Bear ${"%.0f".format(rec.pBearish * 100)}% | Neut ${"%.0f".format(rec.pNeutral * 100)}%) • Jangkaan ${"%,.2f".format(rec.expectedPrice)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "${rec.quantumId} • Tamat ${LunoStrings.formatUtcOrLocal(rec.expiryAtUtcMs, timezoneId)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
