package com.example.ui.screens

import android.graphics.drawable.Drawable
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.example.R
import com.example.data.GameAppInfo
import com.example.ui.theme.EmeraldShield
import com.example.ui.theme.ObsidianContainer
import com.example.ui.theme.ObsidianDeep
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.TacticalCyan
import com.example.viewmodel.GameFilter
import com.example.viewmodel.NetShieldUiState

@Composable
fun GamesScreen(
    uiState: NetShieldUiState,
    loadIcon: (String) -> Drawable?,
    onSearchQueryChanged: (String) -> Unit,
    onFilterChanged: (GameFilter) -> Unit,
    onToggleShowSystemApps: () -> Unit,
    onRefreshApps: () -> Unit,
    onToggleGameSelected: (String) -> Unit,
    onToggleCompanionAllowed: (String) -> Unit,
    onToggleVpnApp: (String) -> Unit,
    onAddCustomPackage: (String, String) -> Unit,
    onApplyCodPubgPresets: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showAddDialog by remember { mutableStateOf(false) }

    val baseVisibleApps = remember(uiState.apps, uiState.showSystemApps) {
        uiState.apps.filter { app ->
            uiState.showSystemApps ||
                !app.isSystemApp ||
                app.isSelectedForAutomation ||
                app.isCompanionAllowed ||
                app.isVpnApp ||
                app.isGame
        }
    }

    val installedCount = remember(baseVisibleApps) {
        baseVisibleApps.count { it.isInstalled }
    }
    val gamesCount = remember(baseVisibleApps) {
        baseVisibleApps.count { it.isGame }
    }
    val activeCount = remember(uiState.apps) {
        uiState.apps.count { it.isSelectedForAutomation || it.isCompanionAllowed || it.isVpnApp }
    }

    val autoDetectedSummary = remember(uiState.apps) {
        uiState.apps.filter {
            (it.isSelectedForAutomation || it.isVpnApp || it.isCompanionAllowed) && it.uid != null
        }
    }

    val filteredApps = remember(baseVisibleApps, uiState.searchQuery, uiState.gameFilter) {
        baseVisibleApps.filter { app ->
            val matchesFilter = when (uiState.gameFilter) {
                GameFilter.ALL -> true
                GameFilter.GAMES -> app.isGame || app.isSelectedForAutomation
                GameFilter.SELECTED -> app.isSelectedForAutomation || app.isCompanionAllowed || app.isVpnApp
            }
            val q = uiState.searchQuery.trim()
            val matchesQuery = q.isEmpty() ||
                app.label.contains(q, ignoreCase = true) ||
                app.packageName.contains(q, ignoreCase = true) ||
                (app.uid?.toString()?.contains(q) == true)
            matchesFilter && matchesQuery
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(modifier = Modifier.height(6.dp))

        // Device Installed Apps Header + Refresh Button
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Filled.PhoneAndroid,
                    contentDescription = null,
                    tint = EmeraldShield,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        text = "Apps instalados no aparelho ($installedCount)",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Toque em qualquer app/jogo para ativar o script com UID automático",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            IconButton(
                onClick = onRefreshApps,
                modifier = Modifier.testTag("refresh_apps_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Refresh,
                    contentDescription = stringResource(R.string.btn_refresh_apps),
                    tint = TacticalCyan
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Live Auto-Detected UIDs Strip (Zero manual UID hunting!)
        if (autoDetectedSummary.isNotEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = ObsidianContainer),
                border = BorderStroke(1.dp, EmeraldShield.copy(alpha = 0.35f))
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = null,
                            tint = EmeraldShield,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "UIDs detectados automaticamente (${autoDetectedSummary.size})",
                            style = MaterialTheme.typography.labelMedium,
                            color = EmeraldShield
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        autoDetectedSummary.forEach { app ->
                            val badgeColor = when {
                                app.isVpnApp -> SignalAmber
                                app.isSelectedForAutomation -> EmeraldShield
                                else -> TacticalCyan
                            }
                            val rolePrefix = when {
                                app.isVpnApp -> "VPN"
                                app.isSelectedForAutomation -> "AUTO"
                                else -> "LIVRE"
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = badgeColor.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.35f))
                            ) {
                                Text(
                                    text = "$rolePrefix • ${app.label.take(14)}: ${app.uid}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = badgeColor,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }

        OutlinedTextField(
            value = uiState.searchQuery,
            onValueChange = onSearchQueryChanged,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("games_search_input"),
            placeholder = { Text(stringResource(R.string.games_search_hint)) },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            trailingIcon = {
                if (uiState.searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onSearchQueryChanged("") }) {
                        Icon(Icons.Filled.Close, contentDescription = "Limpar busca")
                    }
                }
            },
            singleLine = true,
            shape = MaterialTheme.shapes.medium
        )

        Spacer(modifier = Modifier.height(8.dp))

        // Filter Chips (Default = Instalados)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterChip(
                selected = uiState.gameFilter == GameFilter.ALL,
                onClick = { onFilterChanged(GameFilter.ALL) },
                label = { Text("${stringResource(R.string.filter_all)} ($installedCount)") },
                modifier = Modifier.testTag("filter_all_chip"),
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedLabelColor = EmeraldShield
                )
            )
            FilterChip(
                selected = uiState.gameFilter == GameFilter.GAMES,
                onClick = { onFilterChanged(GameFilter.GAMES) },
                label = { Text("${stringResource(R.string.filter_games)} ($gamesCount)") },
                modifier = Modifier.testTag("filter_games_chip"),
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedLabelColor = EmeraldShield
                )
            )
            FilterChip(
                selected = uiState.gameFilter == GameFilter.SELECTED,
                onClick = { onFilterChanged(GameFilter.SELECTED) },
                label = { Text("${stringResource(R.string.filter_selected)} ($activeCount)") },
                modifier = Modifier.testTag("filter_selected_chip"),
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedLabelColor = EmeraldShield
                )
            )
            FilterChip(
                selected = uiState.showSystemApps,
                onClick = onToggleShowSystemApps,
                label = { Text(stringResource(R.string.filter_system_apps)) },
                modifier = Modifier.testTag("filter_system_chip"),
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = TacticalCyan.copy(alpha = 0.16f),
                    selectedLabelColor = TacticalCyan
                )
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilledTonalButton(
                onClick = onApplyCodPubgPresets,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("apply_presets_button"),
                shape = MaterialTheme.shapes.medium
            ) {
                Icon(Icons.Filled.Star, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.btn_presets),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            OutlinedButton(
                onClick = { showAddDialog = true },
                modifier = Modifier
                    .height(48.dp)
                    .testTag("add_package_button"),
                shape = MaterialTheme.shapes.medium
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(stringResource(R.string.btn_add_package))
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (uiState.isLoadingApps) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = EmeraldShield)
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Carregando aplicativos instalados...",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else if (filteredApps.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = ObsidianSurface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Apps,
                            contentDescription = null,
                            tint = TacticalCyan,
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = if (uiState.searchQuery.isNotBlank()) {
                                "Nenhum aplicativo encontrado para \"${uiState.searchQuery}\""
                            } else {
                                "Nenhum aplicativo nesta categoria."
                            },
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        FilledTonalButton(
                            onClick = {
                                onSearchQueryChanged("")
                                onFilterChanged(GameFilter.ALL)
                                if (!uiState.showSystemApps) onToggleShowSystemApps()
                            },
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text("Mostrar todos os apps do aparelho")
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filteredApps, key = { it.packageName }) { app ->
                    GameSelectionCard(
                        app = app,
                        iconDrawable = remember(app.packageName) {
                            if (app.isInstalled) loadIcon(app.packageName) else null
                        },
                        onToggleAutomation = { onToggleGameSelected(app.packageName) },
                        onToggleCompanionAllowed = { onToggleCompanionAllowed(app.packageName) },
                        onToggleVpnApp = { onToggleVpnApp(app.packageName) }
                    )
                }
            }
        }
    }

    if (showAddDialog) {
        AddCustomPackageDialog(
            onDismiss = { showAddDialog = false },
            onConfirm = { label, pkg ->
                onAddCustomPackage(label, pkg)
                showAddDialog = false
            }
        )
    }
}

@Composable
private fun GameSelectionCard(
    app: GameAppInfo,
    iconDrawable: Drawable?,
    onToggleAutomation: () -> Unit,
    onToggleCompanionAllowed: () -> Unit,
    onToggleVpnApp: () -> Unit
) {
    val iconBitmap = remember(iconDrawable) {
        iconDrawable?.let { runCatching { it.toBitmap(96, 96).asImageBitmap() }.getOrNull() }
    }

    Card(
        onClick = onToggleAutomation,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("game_card_${app.packageName}"),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = ObsidianSurface),
        border = BorderStroke(
            width = if (app.isSelectedForAutomation) 1.5.dp else 1.dp,
            color = when {
                app.isSelectedForAutomation -> EmeraldShield.copy(alpha = 0.7f)
                app.isVpnApp -> SignalAmber.copy(alpha = 0.6f)
                app.isCompanionAllowed -> TacticalCyan.copy(alpha = 0.45f)
                else -> MaterialTheme.colorScheme.outlineVariant
            }
        )
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (iconBitmap != null) {
                    Image(
                        bitmap = iconBitmap,
                        contentDescription = app.label,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(10.dp))
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (app.isGame) Icons.Filled.SportsEsports else Icons.Filled.Apps,
                            contentDescription = app.label,
                            tint = if (app.isSelectedForAutomation) EmeraldShield else TacticalCyan,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = app.label,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (app.uid != null) {
                            MiniTag(text = "UID ${app.uid}", color = EmeraldShield)
                        } else if (!app.isInstalled) {
                            MiniTag(text = "NÃO INSTALADO", color = SignalAmber)
                        }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = app.packageName,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (app.isGame) {
                            MiniTag(text = stringResource(R.string.badge_game), color = TacticalCyan)
                        } else if (app.isSystemApp) {
                            MiniTag(text = "SISTEMA", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Switch(
                    checked = app.isSelectedForAutomation,
                    onCheckedChange = { onToggleAutomation() },
                    modifier = Modifier.testTag("game_switch_${app.packageName}"),
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = ObsidianDeep,
                        checkedTrackColor = EmeraldShield
                    )
                )
            }

            if (app.isSelectedForAutomation) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "✓ Autoexecução ativa: script dispara ao abrir em 1º plano" +
                        (app.uid?.let { " (UID $it)" } ?: ""),
                    style = MaterialTheme.typography.labelSmall,
                    color = EmeraldShield
                )
            } else if (app.isInstalled) {
                // 1-tap auto-UID pills for Companion Apps (GG Mouse, Discord) & User's VPN App
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = app.isCompanionAllowed,
                        onClick = onToggleCompanionAllowed,
                        modifier = Modifier.testTag("companion_allow_${app.packageName}"),
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.Hub,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = {
                            Text(
                                text = if (app.isCompanionAllowed) "UID Liberado" else "Liberar Firewall",
                                maxLines = 1
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = TacticalCyan.copy(alpha = 0.16f),
                            selectedLabelColor = TacticalCyan,
                            selectedLeadingIconColor = TacticalCyan
                        )
                    )

                    FilterChip(
                        selected = app.isVpnApp,
                        onClick = onToggleVpnApp,
                        modifier = Modifier.testTag("vpn_app_${app.packageName}"),
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.VpnKey,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = {
                            Text(
                                text = if (app.isVpnApp) "Minha VPN ✓" else "Definir VPN",
                                maxLines = 1
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = SignalAmber.copy(alpha = 0.18f),
                            selectedLabelColor = SignalAmber,
                            selectedLeadingIconColor = SignalAmber
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun MiniTag(text: String, color: Color) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = color.copy(alpha = 0.14f)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

@Composable
private fun AddCustomPackageDialog(
    onDismiss: () -> Unit,
    onConfirm: (label: String, packageName: String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var pkg by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.dialog_add_pkg_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = stringResource(R.string.dialog_add_pkg_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.dialog_pkg_name_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = pkg,
                    onValueChange = { pkg = it },
                    label = { Text(stringResource(R.string.dialog_pkg_id_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(name, pkg) },
                enabled = pkg.trim().contains(".")
            ) {
                Text(stringResource(R.string.btn_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.btn_cancel))
            }
        }
    )
}
