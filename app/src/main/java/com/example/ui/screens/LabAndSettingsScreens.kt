package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Dataset
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.local.AuditLogEntity
import com.example.data.local.ExperimentEntity
import com.example.data.model.AiProviderConfig
import com.example.data.model.AiProviderType
import com.example.data.model.AppLanguage
import com.example.data.model.GeminiEscalationMode
import com.example.security.SecureKeyStoreManager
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
fun AiSettingsScreen(
    state: LunoUiState,
    keyStoreManager: SecureKeyStoreManager,
    onSetLanguage: (AppLanguage) -> Unit,
    onToggleTheme: () -> Unit,
    onSetTimezone: (String) -> Unit,
    onSetEscalationMode: (GeminiEscalationMode) -> Unit,
    onUpdateProvider: (String, String, String, Boolean) -> Unit,
    onSetRoutineDefault: (String) -> Unit,
    onSetDeepReviewer: (String) -> Unit,
    onSaveKey: (String, String) -> Unit,
    onDeleteKey: (String) -> Unit,
    onTestConnection: (AiProviderConfig) -> Unit
) {
    val lang = state.language
    var riskAck by remember { mutableStateOf(keyStoreManager.hasAcknowledgedDeviceKeyRisk()) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Language, Theme & Timezone
        item {
            InstitutionalCard(elevated = true) {
                SectionHeaderRow(
                    title = if (lang == AppLanguage.BM) "Bahasa, Tema & Zon Masa" else "Language, Theme & Timezone",
                    icon = Icons.Filled.Language,
                    iconTint = CyanInfo
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppLanguage.entries.forEach { l ->
                        FilterChip(
                            selected = state.language == l,
                            onClick = { onSetLanguage(l) },
                            label = { Text(l.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CyanInfo.copy(alpha = 0.16f),
                                selectedLabelColor = CyanInfo
                            ),
                            modifier = Modifier.testTag("lang_chip_${l.code}")
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Surface(
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.6f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (lang == AppLanguage.BM) "Mod Gelap Terminal (Dark UI)" else "Terminal Dark Mode",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Switch(
                            checked = state.darkTheme,
                            onCheckedChange = { onToggleTheme() },
                            modifier = Modifier.testTag("theme_switch")
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Asia/Kuala_Lumpur" to "MYT (Kuala Lumpur)", "UTC" to "UTC").forEach { (tz, label) ->
                        FilterChip(
                            selected = state.timezoneId == tz,
                            onClick = { onSetTimezone(tz) },
                            label = { Text(label) }
                        )
                    }
                }
            }
        }

        // 2. Dual-Model Escalation Policy (DeepSeek + Gemini)
        item {
            InstitutionalCard(accentColor = IndigoAccent) {
                SectionHeaderRow(
                    title = if (lang == AppLanguage.BM) "Polisi Penghalaan Dwi-Model" else "Dual-Model Routing Policy",
                    subtitle = if (lang == AppLanguage.BM) "Kawal bilakah Gemini Stage-3 dipanggil" else "Control when Gemini Stage-3 is escalated",
                    icon = Icons.Filled.Security,
                    iconTint = IndigoAccent
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MetricStatPill(
                        label = "GEMINI HARIAN",
                        value = "${state.geminiCallsToday} / ${state.geminiDailyLimit}",
                        valueColor = EmeraldVerified,
                        modifier = Modifier.weight(1f)
                    )
                    MetricStatPill(
                        label = "PENYEDIA AKTIF",
                        value = "${state.providers.count { it.enabled }} / ${state.providers.size}",
                        valueColor = CyanInfo,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(10.dp))
                GeminiEscalationMode.entries.forEach { mode ->
                    FilterChip(
                        selected = state.escalationMode == mode,
                        onClick = { onSetEscalationMode(mode) },
                        label = { Text(if (lang == AppLanguage.BM) mode.labelBm else mode.labelEn) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = IndigoAccent.copy(alpha = 0.16f),
                            selectedLabelColor = IndigoAccent
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp)
                            .testTag("escalation_chip_${mode.name}")
                    )
                }
            }
        }

        // 3. Section 140 APK Key Security Notice
        item {
            InstitutionalCard(accentColor = AmberWarning) {
                SectionHeaderRow(
                    title = if (lang == AppLanguage.BM) "Keselamatan Kunci API Peranti (Seksyen 140)" else "Device API Key Security Notice",
                    icon = Icons.Filled.Key,
                    iconTint = AmberWarning
                )
                Text(
                    text = if (lang == AppLanguage.BM) {
                        "Gemini melalui Firebase AI Logic tidak memerlukan kunci API. Untuk penyedia pihak ketiga (seperti DeepSeek), kunci disulitkan dalam Android Keystore. Namun, kunci pada peranti ujian persendirian masih berisiko jika APK dinyahkompil. Jangan kongsi APK mengandungi kunci peribadi anda."
                    } else {
                        "Gemini via Firebase AI Logic requires NO API key. Third-party keys (such as DeepSeek) are encrypted via Android Keystore, but device-side keys remain for personal testing only."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = riskAck,
                        onCheckedChange = {
                            riskAck = it
                            keyStoreManager.setAcknowledgedDeviceKeyRisk(it)
                        },
                        modifier = Modifier.testTag("device_key_ack_checkbox")
                    )
                    Text(
                        text = if (lang == AppLanguage.BM) "Saya faham risiko kunci pada peranti" else "I understand device key risks",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                if (!state.connectionTestStatus.isNullOrBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Surface(
                        color = CyanInfo.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = state.connectionTestStatus,
                            style = MaterialTheme.typography.labelMedium,
                            color = CyanInfo,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            }
        }

        // 4. Universal AI Provider Cards
        items(state.providers, key = { it.id }) { provider ->
            ProviderConfigCard(
                provider = provider,
                maskedSecret = keyStoreManager.getMaskedSecret(provider.id),
                hasSecret = keyStoreManager.hasSecret(provider.id),
                canEditSecret = riskAck,
                onUpdate = { m, u, en -> onUpdateProvider(provider.id, m, u, en) },
                onSetRoutine = { onSetRoutineDefault(provider.id) },
                onSetDeep = { onSetDeepReviewer(provider.id) },
                onSaveKey = { onSaveKey(provider.id, it) },
                onDeleteKey = { onDeleteKey(provider.id) },
                onTest = { onTestConnection(provider) }
            )
        }
    }
}

@Composable
private fun ProviderConfigCard(
    provider: AiProviderConfig,
    maskedSecret: String,
    hasSecret: Boolean,
    canEditSecret: Boolean,
    onUpdate: (String, String, Boolean) -> Unit,
    onSetRoutine: () -> Unit,
    onSetDeep: () -> Unit,
    onSaveKey: (String) -> Unit,
    onDeleteKey: () -> Unit,
    onTest: () -> Unit
) {
    var modelText by remember(provider.id) { mutableStateOf(provider.modelId) }
    var baseUrlText by remember(provider.id) { mutableStateOf(provider.baseUrl) }
    var keyDraft by remember(provider.id) { mutableStateOf("") }
    val isActiveRole = provider.isRoutineDefault || provider.isDeepReviewer

    InstitutionalCard(
        accentColor = if (isActiveRole) EmeraldVerified else null,
        elevated = isActiveRole
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = provider.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                if (provider.providerType == AiProviderType.GEMINI_FIREBASE) {
                    Text(
                        "Firebase AI Logic + App Check (Tanpa kunci API)",
                        style = MaterialTheme.typography.labelSmall,
                        color = EmeraldVerified
                    )
                } else {
                    Text(
                        "Status Kunci: $maskedSecret",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Switch(
                checked = provider.enabled,
                onCheckedChange = { onUpdate(modelText, baseUrlText, it) }
            )
        }

        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = modelText,
            onValueChange = {
                modelText = it
                onUpdate(it, baseUrlText, provider.enabled)
            },
            label = { Text("Model ID") },
            shape = RoundedCornerShape(12.dp),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        if (provider.providerType != AiProviderType.GEMINI_FIREBASE) {
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = baseUrlText,
                onValueChange = {
                    baseUrlText = it
                    onUpdate(modelText, it, provider.enabled)
                },
                label = { Text("Base URL (HTTPS)") },
                shape = RoundedCornerShape(12.dp),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = keyDraft,
                onValueChange = { keyDraft = it },
                label = { Text("Kunci API Baharu (Disulitkan Keystore)") },
                visualTransformation = PasswordVisualTransformation(),
                enabled = canEditSecret,
                shape = RoundedCornerShape(12.dp),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        onSaveKey(keyDraft)
                        keyDraft = ""
                    },
                    enabled = canEditSecret && keyDraft.isNotBlank(),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                ) { Text("Simpan Kunci") }
                if (hasSecret) {
                    OutlinedButton(
                        onClick = onDeleteKey,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Padam Kunci")
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterChip(
                selected = provider.isRoutineDefault,
                onClick = onSetRoutine,
                label = { Text("Rutin Stage-1") }
            )
            if (provider.providerType == AiProviderType.GEMINI_FIREBASE) {
                FilterChip(
                    selected = provider.isDeepReviewer,
                    onClick = onSetDeep,
                    label = { Text("Pengulas Stage-3") }
                )
            }
            OutlinedButton(
                onClick = onTest,
                shape = RoundedCornerShape(10.dp)
            ) { Text("Uji") }
        }
    }
}

@Composable
fun DataSourcesScreen(
    state: LunoUiState,
    keyStoreManager: SecureKeyStoreManager,
    onSaveLunoKeys: (String, String) -> Unit,
    onRefresh: () -> Unit
) {
    val lang = state.language
    var lunoKey by remember { mutableStateOf("") }
    var lunoSecret by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ProHeroSurface(glowColor = CyanInfo) {
                SectionHeaderRow(
                    title = if (lang == AppLanguage.BM) "Kesihatan Sumber Data & Luno API" else "Data Source Health & Luno API",
                    subtitle = state.candleSourceNote,
                    icon = Icons.Filled.Dataset,
                    iconTint = CyanInfo
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MetricStatPill(
                        label = "TOKEN LUNO",
                        value = "${state.rateLimiterTokens}/240",
                        valueColor = EmeraldVerified,
                        modifier = Modifier.weight(1f)
                    )
                    MetricStatPill(
                        label = "PANGGILAN",
                        value = "${state.rateLimiterStats.first}",
                        modifier = Modifier.weight(1f)
                    )
                    MetricStatPill(
                        label = "DISEKAT",
                        value = "${state.rateLimiterStats.second}",
                        valueColor = if (state.rateLimiterStats.second > 0) AmberWarning else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                }
                state.qualityAudit?.let { qa ->
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MetricStatPill(
                            label = "AUDIT",
                            value = qa.overallState.label,
                            valueColor = CyanInfo,
                            modifier = Modifier.weight(1f)
                        )
                        MetricStatPill(
                            label = "LILIN SAH",
                            value = "${qa.validCandleCount}",
                            valueColor = EmeraldVerified,
                            modifier = Modifier.weight(1f)
                        )
                        MetricStatPill(
                            label = "DITOLAK / GAP",
                            value = "${qa.rejectedCandleCount}/${qa.missingIntervalCount}",
                            valueColor = if (qa.rejectedCandleCount > 0) AmberWarning else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = onRefresh,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text(LunoStrings.refresh(lang))
                }
            }
        }

        item {
            InstitutionalCard(accentColor = AmberWarning) {
                SectionHeaderRow(
                    title = if (lang == AppLanguage.BM) "Kredensial Luno Baca-Sahaja" else "Optional Luno Read-Only Keys",
                    subtitle = if (lang == AppLanguage.BM) "Jangan sesekali beri kebenaran dagangan atau pengeluaran!" else "Never grant trade or withdrawal permissions!",
                    icon = Icons.Filled.Key,
                    iconTint = AmberWarning
                )
                Text(
                    text = "Status Luno Key: ${keyStoreManager.getMaskedSecret("luno_ro_key")}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = lunoKey,
                    onValueChange = { lunoKey = it },
                    label = { Text("Luno API Key ID (Read-Only)") },
                    shape = RoundedCornerShape(12.dp),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = lunoSecret,
                    onValueChange = { lunoSecret = it },
                    label = { Text("Luno API Secret (Read-Only)") },
                    visualTransformation = PasswordVisualTransformation(),
                    shape = RoundedCornerShape(12.dp),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = {
                        onSaveLunoKeys(lunoKey, lunoSecret)
                        lunoKey = ""
                        lunoSecret = ""
                    },
                    enabled = lunoKey.isNotBlank() && lunoSecret.isNotBlank(),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) { Text(if (lang == AppLanguage.BM) "Simpan Kunci Luno Baca-Sahaja" else "Save Read-Only Luno Keys") }
            }
        }

        item {
            InstitutionalCard {
                SectionHeaderRow(
                    title = if (lang == AppLanguage.BM) "Pemantauan Kawal Selia Malaysia (SC)" else "Malaysia Regulatory Context (SC)",
                    icon = Icons.Filled.Security,
                    iconTint = EmeraldVerified
                )
                Text(
                    "Rujukan rasmi: Suruhanjaya Sekuriti Malaysia (https://www.sc.com.my/regulation/guidelines/digital-assets). Aplikasi ini adalah penyelidikan & simulasi pendidikan sahaja, bukan nasihat kewangan peribadi atau pengendali pasaran berdaftar.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun ResearchLabScreen(
    state: LunoUiState,
    experiments: List<ExperimentEntity>,
    onRunBacktest: (Int, Int, Double, Double) -> Unit
) {
    val lang = state.language
    var fastEma by remember { mutableStateOf("12") }
    var slowEma by remember { mutableStateOf("26") }
    var feeBps by remember { mutableStateOf("25") }
    var slipBps by remember { mutableStateOf("15") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ProHeroSurface(glowColor = EmeraldVerified) {
                SectionHeaderRow(
                    title = if (lang == AppLanguage.BM) "Makmal Ujian Belakang Walk-Forward" else "Walk-Forward Backtest Lab",
                    subtitle = if (lang == AppLanguage.BM) "Pisahan kronologi 65% latihan / 35% ujian luar sampel" else "Chronological 65% train / 35% out-of-sample split",
                    icon = Icons.Filled.Science,
                    iconTint = EmeraldVerified
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = fastEma,
                        onValueChange = { fastEma = it },
                        label = { Text("EMA Pantas") },
                        shape = RoundedCornerShape(12.dp),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = slowEma,
                        onValueChange = { slowEma = it },
                        label = { Text("EMA Perlahan") },
                        shape = RoundedCornerShape(12.dp),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = feeBps,
                        onValueChange = { feeBps = it },
                        label = { Text("Yuran (bps)") },
                        shape = RoundedCornerShape(12.dp),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = slipBps,
                        onValueChange = { slipBps = it },
                        label = { Text("Gelinciran (bps)") },
                        shape = RoundedCornerShape(12.dp),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = {
                        onRunBacktest(
                            fastEma.toIntOrNull() ?: 12,
                            slowEma.toIntOrNull() ?: 26,
                            feeBps.toDoubleOrNull() ?: 25.0,
                            slipBps.toDoubleOrNull() ?: 15.0
                        )
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("run_backtest_button")
                ) { Text(if (lang == AppLanguage.BM) "Jalankan Eksperimen Luar Sampel" else "Run Out-of-Sample Experiment") }
            }
        }

        state.latestBacktest?.let { bt ->
            val passColor = if (bt.passedOutOfSampleGate) EmeraldVerified else CoralDanger
            item {
                InstitutionalCard(accentColor = passColor, elevated = true) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = bt.experimentId,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Surface(
                            color = passColor.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, passColor.copy(alpha = 0.45f)),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = if (bt.passedOutOfSampleGate) "LULUS PINTU UJIAN" else "DITOLAK / GAGAL",
                                style = MaterialTheme.typography.labelSmall,
                                color = passColor,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MetricStatPill(
                            label = "BERSIH",
                            value = "%+.2f%%".format(bt.netReturnPct),
                            valueColor = if (bt.netReturnPct >= 0) EmeraldVerified else CoralDanger,
                            modifier = Modifier.weight(1f)
                        )
                        MetricStatPill(
                            label = "BUY & HOLD",
                            value = "%+.2f%%".format(bt.buyAndHoldReturnPct),
                            modifier = Modifier.weight(1f)
                        )
                        MetricStatPill(
                            label = "MAX DD",
                            value = "%.2f%%".format(bt.maxDrawdownPct),
                            valueColor = AmberWarning,
                            modifier = Modifier.weight(1f)
                        )
                        MetricStatPill(
                            label = "PROFIT F.",
                            value = "%.2f".format(bt.profitFactor),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Tempoh Ujian: ${bt.testCandles} lilin | Dagangan: ${bt.totalTrades} (Menang ${bt.winCount} / Kalah ${bt.lossCount}) | Sharpe*: ${"%.2f".format(bt.sharpeWithCaveat)}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        text = "Kos Yuran: ${"%.2f".format(bt.totalFeesPaidMyr)} | Gelinciran: ${"%.2f".format(bt.totalSlippagePaidMyr)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = bt.rejectionReason ?: bt.caveatNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            Text(
                text = if (lang == AppLanguage.BM) "Daftar Eksperimen (Termasuk Gagal)" else "Experiment Registry (Including Failed)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }
        items(experiments, key = { it.experimentId }) { exp ->
            val expColor = if (exp.status == "VALIDATED") EmeraldVerified else CoralDanger
            InstitutionalCard(accentColor = expColor.copy(alpha = 0.55f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${exp.pair} (${exp.timeframe}) • ${exp.experimentId}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Surface(
                        color = expColor.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = exp.status,
                            style = MaterialTheme.typography.labelSmall,
                            color = expColor,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(exp.hypothesis, style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Bersih ${"%+.2f%%".format(exp.netReturnPct)} vs B&H ${"%+.2f%%".format(exp.buyHoldReturnPct)} • DD ${"%.2f%%".format(exp.maxDrawdownPct)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = exp.failureOrCaveatReason,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun AuditLogsScreen(
    state: LunoUiState,
    logs: List<AuditLogEntity>,
    onRunInjectionTest: () -> Unit,
    onClearLogs: () -> Unit
) {
    val lang = state.language
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ProHeroSurface(glowColor = CoralDanger) {
                SectionHeaderRow(
                    title = if (lang == AppLanguage.BM) "Ujian Pertahanan Suntikan Prompt" else "Prompt-Injection Defense Suite",
                    subtitle = if (lang == AppLanguage.BM) "Audit input luar & penapisan rahsia" else "External input audit & secret redaction",
                    icon = Icons.Filled.AdminPanelSettings,
                    iconTint = CoralDanger
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = onRunInjectionTest,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("run_injection_test_button")
                    ) { Text(if (lang == AppLanguage.BM) "Uji Keselamatan" else "Run Security Test") }
                    OutlinedButton(
                        onClick = onClearLogs,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("clear_audit_logs_button")
                    ) { Text(if (lang == AppLanguage.BM) "Padam Log" else "Clear Logs") }
                }
                if (state.injectionTestResults.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    state.injectionTestResults.forEach { (name, passed) ->
                        val resColor = if (passed) EmeraldVerified else CoralDanger
                        Surface(
                            color = resColor.copy(alpha = 0.1f),
                            border = BorderStroke(1.dp, resColor.copy(alpha = 0.35f)),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp)
                        ) {
                            Text(
                                text = "${if (passed) "LULUS" else "GAGAL"} — $name",
                                style = MaterialTheme.typography.labelMedium,
                                color = resColor,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }

        items(logs, key = { it.id }) { log ->
            InstitutionalCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = CyanInfo.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = "${log.category} • ${log.outputStatus}",
                            style = MaterialTheme.typography.labelSmall,
                            color = CyanInfo,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                    Text(
                        text = LunoStrings.formatUtcOrLocal(log.timestampUtcMs, state.timezoneId),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "${log.provider} (${log.modelId}) • ${log.latencyMs}ms • ~${log.estimatedTokens} tok",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(2.dp))
                Text(log.summary, style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "Eskalasi: ${log.escalationTrigger}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
