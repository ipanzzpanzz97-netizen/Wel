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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.CurrencyExchange
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.AppLanguage
import com.example.ui.components.DataQualityBadge
import com.example.ui.components.InstitutionalCard
import com.example.ui.components.MetricStatPill
import com.example.ui.components.SectionHeaderRow
import com.example.ui.i18n.LunoStrings
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.EmeraldVerified
import com.example.ui.viewmodel.LunoUiState

@Composable
fun MarketsScreen(
    state: LunoUiState,
    onSelectPair: (String) -> Unit,
    onRefresh: () -> Unit,
    onOpenDiscovery: () -> Unit = {}
) {
    val lang = state.language
    var query by remember { mutableStateOf("") }
    val filtered = state.tickers.filter {
        query.isBlank() || it.pair.contains(query, ignoreCase = true) || it.baseAsset.contains(query, ignoreCase = true)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = if (lang == AppLanguage.BM) "Pasaran Luno Langsung" else "Live Luno Markets",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${filtered.size} ${if (lang == AppLanguage.BM) "pasaran aktif" else "active pairs"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(
                        onClick = onOpenDiscovery,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("markets_open_discovery_button")
                    ) {
                        Icon(Icons.Filled.Radar, contentDescription = null, modifier = Modifier.padding(end = 4.dp))
                        Text(if (lang == AppLanguage.BM) "Radar AI" else "Discovery", maxLines = 1)
                    }
                    IconButton(
                        onClick = onRefresh,
                        modifier = Modifier.testTag("markets_refresh_button")
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = LunoStrings.refresh(lang))
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                placeholder = { Text(if (lang == AppLanguage.BM) "Cari pasangan (XBT, ETH, SOL, MYR...)" else "Search pair (XBT, ETH, SOL, MYR...)") },
                shape = RoundedCornerShape(14.dp),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("markets_search_input")
            )
        }

        // Pro Order-Book Depth Visualizer
        item {
            val ob = state.orderBook
            InstitutionalCard(elevated = true) {
                SectionHeaderRow(
                    title = "${state.selectedPair} — ${if (lang == AppLanguage.BM) "Kedalaman Buku Pesanan" else "Order-Book Depth"}",
                    subtitle = if (lang == AppLanguage.BM) {
                        "Snapshot titik-masa — pesanan boleh dibatalkan bila-bila masa"
                    } else {
                        "Point-in-time snapshot — resting orders may cancel"
                    },
                    icon = Icons.Filled.Book
                )
                if (ob != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MetricStatPill("STATUS", ob.stateLabel, modifier = Modifier.weight(1f))
                        MetricStatPill("SPREAD", "${"%.1f".format(ob.spreadBps)} bps", modifier = Modifier.weight(1f))
                        MetricStatPill(
                            "IMBANGAN",
                            "%+.2f".format(ob.imbalanceRatio),
                            valueColor = if (ob.imbalanceRatio >= 0) EmeraldVerified else CoralDanger,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(Modifier.height(10.dp))

                    val maxVol = maxOf(
                        ob.bids.take(5).maxOfOrNull { it.volume } ?: 1.0,
                        ob.asks.take(5).maxOfOrNull { it.volume } ?: 1.0
                    ).coerceAtLeast(1e-6)

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("BIDS (BELI)", style = MaterialTheme.typography.labelSmall, color = EmeraldVerified, fontWeight = FontWeight.Bold)
                            ob.bids.take(5).forEach { b ->
                                val frac = (b.volume / maxVol).toFloat().coerceIn(0.05f, 1f)
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(24.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(frac)
                                            .fillMaxHeight()
                                            .align(Alignment.CenterEnd)
                                            .background(EmeraldVerified.copy(alpha = 0.18f))
                                    )
                                    Row(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(horizontal = 6.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("%.4f".format(b.volume), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text("%,.2f".format(b.price), style = MaterialTheme.typography.labelMedium, color = EmeraldVerified, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }

                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("ASKS (JUAL)", style = MaterialTheme.typography.labelSmall, color = CoralDanger, fontWeight = FontWeight.Bold)
                            ob.asks.take(5).forEach { a ->
                                val frac = (a.volume / maxVol).toFloat().coerceIn(0.05f, 1f)
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(24.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(frac)
                                            .fillMaxHeight()
                                            .align(Alignment.CenterStart)
                                            .background(CoralDanger.copy(alpha = 0.18f))
                                    )
                                    Row(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(horizontal = 6.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("%,.2f".format(a.price), style = MaterialTheme.typography.labelMedium, color = CoralDanger, fontWeight = FontWeight.Bold)
                                        Text("%.4f".format(a.volume), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                } else {
                    Text(
                        text = if (lang == AppLanguage.BM) "Snapshot buku pesanan tidak tersedia." else "Order-book snapshot unavailable.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Recent Time & Sales Tape
        if (state.recentTrades.isNotEmpty()) {
            item {
                InstitutionalCard {
                    SectionHeaderRow(
                        title = if (lang == AppLanguage.BM) "Pita Dagangan Terkini (Time & Sales)" else "Recent Trades Tape",
                        icon = Icons.Filled.SwapVert
                    )
                    state.recentTrades.take(6).forEach { tr ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 3.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                color = (if (tr.isBuy) EmeraldVerified else CoralDanger).copy(alpha = 0.14f),
                                shape = RoundedCornerShape(4.dp)
                            ) {
                                Text(
                                    text = if (tr.isBuy) "BELI" else "JUAL",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (tr.isBuy) EmeraldVerified else CoralDanger,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                            Text("%,.2f".format(tr.price), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                            Text("%.5f".format(tr.volume), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                InstitutionalCard {
                    Text(
                        text = state.marketError ?: if (lang == AppLanguage.BM) "Tiada pasangan pasaran ditemui." else "No market pairs found.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        } else {
            items(filtered, key = { it.pair }) { t ->
                val isSelected = t.pair == state.selectedPair
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectPair(t.pair) }
                        .testTag("market_card_${t.pair}"),
                    shape = MaterialTheme.shapes.medium,
                    color = if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        1.dp,
                        if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.7f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(
                                    Icons.Filled.CurrencyExchange,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(8.dp)
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(t.pair, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Spacer(Modifier.width(8.dp))
                                    DataQualityBadge(t.qualityState)
                                }
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = "Bid ${"%,.0f".format(t.bidPrice)} / Ask ${"%,.0f".format(t.askPrice)} • ${"%.1f".format(t.spreadBps)} bps",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "${t.quoteAsset} ${"%,.2f".format(t.lastPrice)}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Vol ${"%.1f".format(t.volume24hBase)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}
