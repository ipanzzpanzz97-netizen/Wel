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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Dataset
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.text.input.VisualTransformation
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
    onAddCustomProvider: (String, AiProviderType, String, String, String, Boolean) -> Unit = { _, _, _, _, _, _ -> },
    onDeleteCustomProvider: (String) -> Unit = {},
    onUpdateProvider: (String, String, String, Boolean) -> Unit,
    onSetRoutineDefault: (String) -> Unit,
    onSetDeepReviewer: (String) -> Unit,
    onSaveKey: (String, String) -> Unit,
    onDeleteKey: (String) -> Unit,
    onTestConnection: (AiProviderConfig) -> Unit
) {
    val lang = state.language
    var showAddCustomForm by remember { mutableStateOf(false) }
    var customName by remember { mutableStateOf("") }
    var customBaseUrl by remember { mutableStateOf("https://api.openai.com/v1") }
    var customModelId by remember { mutableStateOf("gpt-4o-mini") }
    var customApiKey by remember { mutableStateOf("") }
    var customType by remember { mutableStateOf(AiProviderType.CUSTOM) }
    var customMakePrimary by remember { mutableStateOf(true) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Add Custom AI API Builder (Top & Prominent!)
        item {
            InstitutionalCard(accentColor = MaterialTheme.colorScheme.primary, elevated = true) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (lang == AppLanguage.BM) "API AI Custom & Pihak Ketiga" else "Custom & Third-Party AI APIs",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (lang == AppLanguage.BM) "Sambung OpenAI, OpenRouter, Groq, DeepSeek atau endpoint sendiri" else "Connect OpenAI, OpenRouter, Groq, DeepSeek or custom endpoints",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedButton(
                        onClick = { showAddCustomForm = !showAddCustomForm },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.testTag("toggle_add_custom_api_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (showAddCustomForm) (if (lang == AppLanguage.BM) "Tutup" else "Close") else (if (lang == AppLanguage.BM) "Tambah" else "Add"))
                    }
                }

                if (showAddCustomForm) {
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = customName,
                        onValueChange = { customName = it },
                        label = { Text(if (lang == AppLanguage.BM) "Nama Penyedia" else "Provider Name") },
                        placeholder = { Text("cth. Proxy AI Saya / OpenRouter") },
                        shape = RoundedCornerShape(12.dp),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("custom_api_name_input")
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = customType == AiProviderType.CUSTOM,
                            onClick = { customType = AiProviderType.CUSTOM },
                            label = { Text("OpenAI-Compatible") }
                        )
                        FilterChip(
                            selected = customType == AiProviderType.ANTHROPIC,
                            onClick = { customType = AiProviderType.ANTHROPIC },
                            label = { Text("Anthropic Claude") }
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(
                        value = customBaseUrl,
                        onValueChange = { customBaseUrl = it },
                        label = { Text("Base URL (HTTPS)") },
                        placeholder = { Text("https://api.openai.com/v1") },
                        shape = RoundedCornerShape(12.dp),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("custom_api_url_input")
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = customModelId,
                        onValueChange = { customModelId = it },
                        label = { Text("Model ID") },
                        placeholder = { Text("gpt-4o-mini / llama-3.3-70b-versatile") },
                        shape = RoundedCornerShape(12.dp),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("custom_api_model_input")
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = customApiKey,
                        onValueChange = { customApiKey = it },
                        label = { Text("API Key (Disulitkan Keystore)") },
                        visualTransformation = PasswordVisualTransformation(),
                        shape = RoundedCornerShape(12.dp),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("custom_api_key_input")
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = customMakePrimary,
                            onCheckedChange = { customMakePrimary = it }
                        )
                        Text(
                            text = if (lang == AppLanguage.BM) "Jadikan enjin utama sekarang" else "Set as active primary engine",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = {
                            onAddCustomProvider(
                                customName,
                                customType,
                                customBaseUrl,
                                customModelId,
                                customApiKey,
                                customMakePrimary
                            )
                            customName = ""
                            customApiKey = ""
                            showAddCustomForm = false
                        },
                        enabled = customBaseUrl.isNotBlank() && customModelId.isNotBlank(),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("save_custom_api_button")
                    ) {
                        Text(if (lang == AppLanguage.BM) "Simpan API Custom" else "Save Custom API")
                    }
                }

                if (!state.connectionTestStatus.isNullOrBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Surface(
                        color = CyanInfo.copy(alpha = 0.1f),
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

        // 2. Provider Config Cards (Sorted so active & custom appear cleanly)
        items(state.providers, key = { it.id }) { provider ->
            val savedSecret = remember(provider.id, state.secretRevision) {
                keyStoreManager.getSecret(provider.id) ?: ""
            }
            val maskedSecret = remember(provider.id, state.secretRevision) {
                keyStoreManager.getMaskedSecret(provider.id)
            }
            val hasSecret = remember(provider.id, state.secretRevision) {
                keyStoreManager.hasSecret(provider.id)
            }
            ProviderConfigCard(
                provider = provider,
                savedSecret = savedSecret,
                maskedSecret = maskedSecret,
                hasSecret = hasSecret,
                lang = lang,
                onUpdate = { m, u, en -> onUpdateProvider(provider.id, m, u, en) },
                onSetRoutine = { onSetRoutineDefault(provider.id) },
                onSetDeep = { onSetDeepReviewer(provider.id) },
                onSaveKey = { onSaveKey(provider.id, it) },
                onDeleteKey = { onDeleteKey(provider.id) },
                onDeleteCustom = { onDeleteCustomProvider(provider.id) },
                onTest = { onTestConnection(provider) }
            )
        }

        // 3. Language, Theme & Timezone
        item {
            InstitutionalCard {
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
                            modifier = Modifier.testTag("lang_chip_${l.code}")
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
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
                            text = if (lang == AppLanguage.BM) "Mod Gelap (Dark UI)" else "Dark Mode",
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

        // 4. Dual-Model Escalation Policy
        item {
            InstitutionalCard(accentColor = IndigoAccent) {
                SectionHeaderRow(
                    title = if (lang == AppLanguage.BM) "Polisi Penghalaan Gemini" else "Gemini Routing Policy",
                    subtitle = if (lang == AppLanguage.BM) "Pilih sama ada guna API Custom sahaja atau semakan Gemini" else "Use Custom API only or add Gemini review",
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
                            selectedContainerColor = IndigoAccent.copy(alpha = 0.14f),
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

        // 5. Keystore Security Note
        item {
            InstitutionalCard(accentColor = AmberWarning.copy(alpha = 0.6f)) {
                SectionHeaderRow(
                    title = if (lang == AppLanguage.BM) "Keselamatan Kunci API (Keystore)" else "API Key Security (Keystore)",
                    icon = Icons.Filled.Key,
                    iconTint = AmberWarning
                )
                Text(
                    text = if (lang == AppLanguage.BM) {
                        "Semua kunci API pihak ketiga disulitkan menggunakan Android Keystore AES/GCM pada peranti anda dan tidak pernah dimasukkan ke dalam log atau kod sumber."
                    } else {
                        "All third-party API keys are encrypted via Android Keystore AES/GCM on your device and never logged."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun ProviderConfigCard(
    provider: AiProviderConfig,
    savedSecret: String,
    maskedSecret: String,
    hasSecret: Boolean,
    lang: AppLanguage,
    onUpdate: (String, String, Boolean) -> Unit,
    onSetRoutine: () -> Unit,
    onSetDeep: () -> Unit,
    onSaveKey: (String) -> Unit,
    onDeleteKey: () -> Unit,
    onDeleteCustom: () -> Unit,
    onTest: () -> Unit
) {
    var modelText by remember(provider.id, provider.modelId) { mutableStateOf(provider.modelId) }
    var baseUrlText by remember(provider.id, provider.baseUrl) { mutableStateOf(provider.baseUrl) }
    var keyDraft by remember(provider.id, savedSecret) { mutableStateOf(savedSecret) }
    var showKey by remember(provider.id) { mutableStateOf(false) }
    var inlineSavedNotice by remember(provider.id) { mutableStateOf<String?>(null) }
    val isActiveRole = provider.isRoutineDefault || provider.isDeepReviewer

    InstitutionalCard(
        accentColor = if (isActiveRole && provider.enabled) EmeraldVerified else null,
        elevated = isActiveRole && provider.enabled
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
                        text = "Firebase AI Logic + App Check",
                        style = MaterialTheme.typography.labelSmall,
                        color = EmeraldVerified
                    )
                } else {
                    Text(
                        text = if (hasSecret) {
                            if (lang == AppLanguage.BM) "Tersimpan & Disulitkan: $maskedSecret" else "Saved & Encrypted: $maskedSecret"
                        } else {
                            if (lang == AppLanguage.BM) "Belum ada kunci API" else "No API key saved"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (hasSecret) EmeraldVerified else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = if (hasSecret) FontWeight.SemiBold else FontWeight.Normal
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
            Spacer(Modifier.height(8.dp))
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
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = keyDraft,
                onValueChange = {
                    keyDraft = it
                    inlineSavedNotice = null
                },
                label = { Text(if (lang == AppLanguage.BM) "Kunci API" else "API Key") },
                placeholder = { Text(if (lang == AppLanguage.BM) "Tampal kunci API di sini" else "Paste API key here") },
                visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = { showKey = !showKey }) {
                        Icon(
                            imageVector = if (showKey) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                            contentDescription = if (showKey) "Hide key" else "Show key"
                        )
                    }
                },
                shape = RoundedCornerShape(12.dp),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            val isUnchanged = hasSecret && keyDraft.trim() == savedSecret
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        onSaveKey(keyDraft)
                        inlineSavedNotice = if (lang == AppLanguage.BM) {
                            "Kunci berjaya disimpan & disulitkan."
                        } else {
                            "Key saved & encrypted."
                        }
                    },
                    enabled = keyDraft.isNotBlank() && !isUnchanged,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        if (isUnchanged) {
                            if (lang == AppLanguage.BM) "Sudah Disimpan" else "Saved"
                        } else {
                            if (lang == AppLanguage.BM) "Simpan Kunci" else "Save Key"
                        }
                    )
                }
                if (hasSecret) {
                    OutlinedButton(
                        onClick = {
                            onDeleteKey()
                            keyDraft = ""
                            inlineSavedNotice = null
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(if (lang == AppLanguage.BM) "Padam Kunci" else "Delete Key")
                    }
                }
            }
            if (!inlineSavedNotice.isNullOrBlank()) {
                Spacer(Modifier.height(8.dp))
                Surface(
                    color = EmeraldVerified.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, EmeraldVerified.copy(alpha = 0.4f)),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = EmeraldVerified, modifier = Modifier.size(16.dp))
                        Text(
                            text = inlineSavedNotice!!,
                            style = MaterialTheme.typography.labelSmall,
                            color = EmeraldVerified,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (provider.providerType == AiProviderType.GEMINI_FIREBASE) {
                FilterChip(
                    selected = provider.isDeepReviewer,
                    onClick = onSetDeep,
                    label = { Text(if (lang == AppLanguage.BM) "Pengulas Stage-3" else "Stage-3 Reviewer") }
                )
            } else {
                FilterChip(
                    selected = provider.isRoutineDefault,
                    onClick = onSetRoutine,
                    label = { Text(if (lang == AppLanguage.BM) "Jadikan Utama" else "Set Active") }
                )
            }
            OutlinedButton(
                onClick = onTest,
                shape = RoundedCornerShape(10.dp)
            ) { Text(if (lang == AppLanguage.BM) "Uji" else "Test") }

            if (provider.id.startsWith("custom_")) {
                OutlinedButton(
                    onClick = onDeleteCustom,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp)
                ) {
                    Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete", modifier = Modifier.size(16.dp), tint = CoralDanger)
                }
            }
        }
    }
}

@Composable
fun DataSourcesScreen(
    state: LunoUiState,
    keyStoreManager: SecureKeyStoreManager,
    onSaveLunoKeys: (String, String) -> Unit,
    onDeleteLunoKeys: () -> Unit = {},
    onRefresh: () -> Unit
) {
    val lang = state.language
    val savedKey = remember(state.secretRevision) { keyStoreManager.getSecret("luno_ro_key") ?: "" }
    val savedSecret = remember(state.secretRevision) { keyStoreManager.getSecret("luno_ro_secret") ?: "" }
    val hasSavedLunoKeys = savedKey.isNotBlank() && savedSecret.isNotBlank()
    val maskedKey = remember(state.secretRevision) { keyStoreManager.getMaskedSecret("luno_ro_key") }
    val maskedSecret = remember(state.secretRevision) { keyStoreManager.getMaskedSecret("luno_ro_secret") }

    var lunoKey by remember(savedKey) { mutableStateOf(savedKey) }
    var lunoSecret by remember(savedSecret) { mutableStateOf(savedSecret) }
    var showSecret by remember { mutableStateOf(false) }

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
            InstitutionalCard(accentColor = if (hasSavedLunoKeys) EmeraldVerified else AmberWarning) {
                SectionHeaderRow(
                    title = if (lang == AppLanguage.BM) "Kredensial Luno Baca-Sahaja" else "Optional Luno Read-Only Keys",
                    subtitle = if (lang == AppLanguage.BM) "Jangan sesekali beri kebenaran dagangan atau pengeluaran!" else "Never grant trade or withdrawal permissions!",
                    icon = Icons.Filled.Key,
                    iconTint = if (hasSavedLunoKeys) EmeraldVerified else AmberWarning
                )
                Surface(
                    color = (if (hasSavedLunoKeys) EmeraldVerified else MaterialTheme.colorScheme.surfaceVariant).copy(alpha = 0.12f),
                    border = BorderStroke(
                        1.dp,
                        (if (hasSavedLunoKeys) EmeraldVerified else MaterialTheme.colorScheme.outline).copy(alpha = 0.35f)
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (hasSavedLunoKeys) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = EmeraldVerified, modifier = Modifier.size(18.dp))
                        }
                        Text(
                            text = if (hasSavedLunoKeys) {
                                if (lang == AppLanguage.BM) {
                                    "Tersimpan & Disulitkan • Key: $maskedKey • Secret: $maskedSecret"
                                } else {
                                    "Saved & Encrypted • Key: $maskedKey • Secret: $maskedSecret"
                                }
                            } else {
                                if (lang == AppLanguage.BM) "Status: Tiada kunci Luno disimpan (mod awam sahaja)" else "Status: No Luno keys saved (public data only)"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = if (hasSavedLunoKeys) EmeraldVerified else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = if (hasSavedLunoKeys) FontWeight.SemiBold else FontWeight.Normal
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = lunoKey,
                    onValueChange = { lunoKey = it },
                    label = { Text("Luno API Key ID (Read-Only)") },
                    shape = RoundedCornerShape(12.dp),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = lunoSecret,
                    onValueChange = { lunoSecret = it },
                    label = { Text("Luno API Secret (Read-Only)") },
                    visualTransformation = if (showSecret) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showSecret = !showSecret }) {
                            Icon(
                                imageVector = if (showSecret) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                contentDescription = if (showSecret) "Hide secret" else "Show secret"
                            )
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                val isUnchanged = hasSavedLunoKeys &&
                    lunoKey.trim() == savedKey &&
                    lunoSecret.trim() == savedSecret
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { onSaveLunoKeys(lunoKey, lunoSecret) },
                        enabled = lunoKey.isNotBlank() && lunoSecret.isNotBlank() && !isUnchanged,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("save_luno_keys_button")
                    ) {
                        Text(
                            if (isUnchanged) {
                                if (lang == AppLanguage.BM) "Sudah Disimpan" else "Saved"
                            } else {
                                if (lang == AppLanguage.BM) "Simpan Kunci" else "Save Keys"
                            }
                        )
                    }
                    if (hasSavedLunoKeys) {
                        OutlinedButton(
                            onClick = {
                                onDeleteLunoKeys()
                                lunoKey = ""
                                lunoSecret = ""
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("delete_luno_keys_button")
                        ) {
                            Text(if (lang == AppLanguage.BM) "Padam" else "Delete")
                        }
                    }
                }
                if (!state.lunoKeySaveStatus.isNullOrBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = state.lunoKeySaveStatus,
                        style = MaterialTheme.typography.labelSmall,
                        color = EmeraldVerified,
                        fontWeight = FontWeight.SemiBold
                    )
                }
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
