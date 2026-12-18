package com.example.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.SdStorage
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.GameAppInfo
import com.example.ui.theme.CrimsonLock
import com.example.ui.theme.EmeraldShield
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.ObsidianContainer
import com.example.ui.theme.ObsidianDeep
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.TacticalCyan
import com.example.viewmodel.NetShieldUiState
import java.io.File

@Composable
fun DashboardScreen(
    uiState: NetShieldUiState,
    onToggleMasterService: () -> Unit,
    onStopMasterService: (revertIfActive: Boolean) -> Unit,
    onToggleAutoActivate: (Boolean) -> Unit,
    onToggleAutoDeactivate: (Boolean) -> Unit,
    onToggleStartOnBoot: (Boolean) -> Unit,
    onRunActivateNow: (String?) -> Unit,
    onRunDeactivateNow: () -> Unit,
    onOpenLegacyPicker: (isActivateScript: Boolean) -> Unit,
    onTestRootShell: () -> Unit,
    onOpenUsageSettings: () -> Unit,
    onRequestStoragePermission: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onRequestBatteryOptimization: () -> Unit,
    onNavigateToGames: () -> Unit,
    onLaunchGame: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val selectedApps = uiState.apps.filter { it.isSelectedForAutomation }
    var batteryBannerDismissed by rememberSaveable { mutableStateOf(false) }
    var showStopActiveDialog by rememberSaveable { mutableStateOf(false) }

    val isServiceRunning = uiState.runtime.isMonitoring || uiState.config.shouldRunService
    val pendingRoot = !uiState.rootStatus.isAvailable
    val pendingUsage = !uiState.permissions.usageStatsGranted
    val pendingStorage = !uiState.permissions.storageGranted
    val pendingNotif = !uiState.permissions.notificationsGranted
    val pendingBattery = !uiState.permissions.batteryOptimizationIgnored
    val hasPendingPermissions = pendingRoot || pendingUsage || pendingStorage || pendingNotif || pendingBattery

    if (showStopActiveDialog) {
        AlertDialog(
            onDismissRequest = { showStopActiveDialog = false },
            containerColor = ObsidianSurface,
            icon = {
                Icon(
                    imageVector = Icons.Filled.WarningAmber,
                    contentDescription = null,
                    tint = SignalAmber,
                    modifier = Modifier.size(28.dp)
                )
            },
            title = {
                Text(
                    text = stringResource(R.string.dialog_stop_active_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = stringResource(R.string.dialog_stop_active_message),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = {
                            showStopActiveDialog = false
                            onStopMasterService(true)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("dialog_stop_and_revert_btn"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = EmeraldShield,
                            contentColor = ObsidianDeep
                        ),
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PowerSettingsNew,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.btn_stop_and_revert),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            showStopActiveDialog = false
                            onStopMasterService(false)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("dialog_stop_only_btn"),
                        border = BorderStroke(1.dp, CrimsonLock.copy(alpha = 0.7f)),
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Text(
                            text = stringResource(R.string.btn_stop_only),
                            style = MaterialTheme.typography.labelLarge,
                            color = CrimsonLock
                        )
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(
                    onClick = { showStopActiveDialog = false },
                    modifier = Modifier.testTag("dialog_stop_cancel_btn")
                ) {
                    Text(
                        text = stringResource(R.string.btn_cancel),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Hero Real Script Executor Status Card (Clickable Master Shield Button)
        item {
            TacticalHeroCard(
                isScriptActive = uiState.runtime.isScriptActive,
                isMonitoring = uiState.runtime.isMonitoring,
                isExecuting = uiState.runtime.isExecuting,
                activeGameLabel = uiState.runtime.activeGameLabel,
                activeGameUid = uiState.runtime.activeGameUid,
                onToggleMasterService = {
                    if (isServiceRunning && uiState.runtime.isScriptActive) {
                        showStopActiveDialog = true
                    } else {
                        onToggleMasterService()
                    }
                },
                onRunActivate = { onRunActivateNow(null) },
                onRunDeactivate = onRunDeactivateNow
            )
        }

        // 1.5. Battery Optimization Suggestion Banner (auto-hides once unrestricted)
        if (!uiState.permissions.batteryOptimizationIgnored && !batteryBannerDismissed) {
            item {
                BatteryOptimizationBanner(
                    onConfigure = onRequestBatteryOptimization,
                    onDismiss = { batteryBannerDismissed = true }
                )
            }
        }

        // 2. Real Execution Telemetry Row
        item {
            TelemetryStrip(
                lastExitCode = uiState.runtime.lastExitCode,
                lastDurationMs = uiState.runtime.lastDurationMs,
                selectedCount = uiState.config.selectedGamePackages.size,
                activeGameLabel = uiState.runtime.activeGameLabel
            )
        }

        // 3. Separate Auto-Execute (On Open) & Auto-Deactivate (On Minimize) Switches
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.section_automation_controls).uppercase(),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (uiState.runtime.isMonitoring) {
                            EmeraldShield.copy(alpha = 0.55f)
                        } else {
                            MaterialTheme.colorScheme.outline
                        }
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        AutomationSwitchRow(
                            icon = Icons.Filled.Bolt,
                            title = stringResource(R.string.auto_activate_title),
                            description = stringResource(R.string.auto_activate_desc),
                            checked = uiState.config.autoActivateEnabled,
                            accentColor = EmeraldShield,
                            testTag = "auto_activate_switch",
                            onCheckedChange = onToggleAutoActivate
                        )

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        AutomationSwitchRow(
                            icon = Icons.Filled.Restore,
                            title = stringResource(R.string.auto_deactivate_title),
                            description = stringResource(R.string.auto_deactivate_desc),
                            checked = uiState.config.autoDeactivateEnabled,
                            accentColor = TacticalCyan,
                            testTag = "auto_deactivate_switch",
                            onCheckedChange = onToggleAutoDeactivate
                        )

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        AutomationSwitchRow(
                            icon = Icons.Filled.RestartAlt,
                            title = stringResource(R.string.start_on_boot_title),
                            description = stringResource(R.string.start_on_boot_desc),
                            checked = uiState.config.startOnBoot,
                            accentColor = SignalAmber,
                            testTag = "start_on_boot_switch",
                            onCheckedChange = onToggleStartOnBoot
                        )
                    }
                }
            }
        }

        // 3.5. Quick Shortcut to Select Installed Apps & Games from Device
        item {
            Card(
                onClick = onNavigateToGames,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("dashboard_open_installed_apps_card"),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = ObsidianContainer),
                border = BorderStroke(1.dp, TacticalCyan.copy(alpha = 0.45f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = TacticalCyan.copy(alpha = 0.16f)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SportsEsports,
                            contentDescription = null,
                            tint = TacticalCyan,
                            modifier = Modifier
                                .padding(10.dp)
                                .size(24.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Selecionar Apps & Jogos Instalados",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        val installedTotal = uiState.apps.count { it.isInstalled && !it.isSystemApp }
                        Text(
                            text = if (selectedApps.isEmpty()) {
                                "Ver lista do aparelho ($installedTotal apps) e escolher quais disparam o script"
                            } else {
                                "${selectedApps.size} selecionado(s) • Toque para ver os $installedTotal apps do aparelho"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = "Abrir lista de apps instalados",
                        tint = TacticalCyan
                    )
                }
            }
        }

        // 4. Selected Activate & Deactivate Script Files (Legacy Picker Shortcut)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.section_selected_scripts).uppercase(),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )

                SelectedScriptSummaryCard(
                    label = stringResource(R.string.label_activate_file),
                    filePath = uiState.config.activateScriptPath,
                    accent = EmeraldShield,
                    testTag = "dashboard_pick_activate_btn",
                    onPickLegacy = { onOpenLegacyPicker(true) }
                )

                SelectedScriptSummaryCard(
                    label = stringResource(R.string.label_deactivate_file),
                    filePath = uiState.config.deactivateScriptPath,
                    accent = CrimsonLock,
                    testTag = "dashboard_pick_deactivate_btn",
                    onPickLegacy = { onOpenLegacyPicker(false) }
                )
            }
        }

        // 5. Real Shell Output (stdout/stderr)
        item {
            KernelAuditCard(
                stdout = uiState.runtime.lastAuditOutput,
                stderr = uiState.runtime.lastErrorOutput,
                timestamp = uiState.runtime.lastActionTimestamp,
                exitCode = uiState.runtime.lastExitCode
            )
        }

        // 6. Real Permissions & Access Status (auto-hides granted items and section once all are authorized)
        if (hasPendingPermissions) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(R.string.section_requirements).uppercase(),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )

                    if (pendingRoot) {
                        PermissionActionCard(
                            icon = Icons.Filled.AdminPanelSettings,
                            title = stringResource(R.string.perm_shell_title),
                            description = "${stringResource(R.string.perm_shell_desc_missing)} (${uiState.rootStatus.details})",
                            granted = false,
                            pendingLabel = stringResource(R.string.status_test),
                            testTag = "perm_shell_button",
                            onClick = onTestRootShell
                        )
                    }

                    if (pendingUsage) {
                        PermissionActionCard(
                            icon = Icons.Filled.Visibility,
                            title = stringResource(R.string.perm_usage_title),
                            description = stringResource(R.string.perm_usage_desc),
                            granted = false,
                            pendingLabel = stringResource(R.string.status_pending),
                            testTag = "perm_usage_button",
                            onClick = onOpenUsageSettings
                        )
                    }

                    if (pendingStorage) {
                        PermissionActionCard(
                            icon = Icons.Filled.SdStorage,
                            title = stringResource(R.string.perm_storage_title),
                            description = stringResource(R.string.perm_storage_desc),
                            granted = false,
                            pendingLabel = stringResource(R.string.status_pending),
                            testTag = "perm_storage_button",
                            onClick = onRequestStoragePermission
                        )
                    }

                    if (pendingNotif) {
                        PermissionActionCard(
                            icon = Icons.Filled.NotificationsActive,
                            title = stringResource(R.string.perm_notif_title),
                            description = stringResource(R.string.perm_notif_desc),
                            granted = false,
                            pendingLabel = stringResource(R.string.status_pending),
                            testTag = "perm_notif_button",
                            onClick = onRequestNotificationPermission
                        )
                    }

                    if (pendingBattery) {
                        PermissionActionCard(
                            icon = Icons.Filled.BatteryChargingFull,
                            title = stringResource(R.string.perm_battery_title),
                            description = stringResource(R.string.perm_battery_desc_missing),
                            granted = false,
                            pendingLabel = stringResource(R.string.status_pending),
                            testTag = "perm_battery_button",
                            onClick = onRequestBatteryOptimization
                        )
                    }
                }
            }
        }

        // 7. Configured Apps & Games
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, start = 4.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.section_quick_games).uppercase(),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
                FilledTonalButton(
                    onClick = onNavigateToGames,
                    modifier = Modifier.testTag("configure_games_button"),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = stringResource(R.string.btn_configure_games),
                        style = MaterialTheme.typography.labelMedium
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        if (selectedApps.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = ObsidianSurface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SportsEsports,
                            contentDescription = null,
                            tint = TacticalCyan,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = stringResource(R.string.empty_games_tip),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(selectedApps.take(6), key = { it.packageName }) { game ->
                QuickGameCard(
                    game = game,
                    isActiveNow = uiState.runtime.isScriptActive &&
                        uiState.runtime.activeGamePackage == game.packageName,
                    onRunForGame = { onRunActivateNow(game.packageName) },
                    onLaunch = { onLaunchGame(game.packageName) }
                )
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}

@Composable
private fun BatteryOptimizationBanner(
    onConfigure: () -> Unit,
    onDismiss: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("battery_optimization_banner"),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = SignalAmber.copy(alpha = 0.10f)),
        border = BorderStroke(1.dp, SignalAmber.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top
            ) {
                Icon(
                    imageVector = Icons.Filled.BatteryChargingFull,
                    contentDescription = null,
                    tint = SignalAmber,
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .size(22.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.banner_battery_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = SignalAmber,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = stringResource(R.string.banner_battery_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("dismiss_battery_banner_btn")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Dispensar aviso de bateria",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            FilledTonalButton(
                onClick = onConfigure,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 8.dp)
                    .height(48.dp)
                    .testTag("banner_disable_battery_opt_btn"),
                shape = MaterialTheme.shapes.medium,
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = SignalAmber.copy(alpha = 0.22f),
                    contentColor = SignalAmber
                )
            ) {
                Icon(
                    imageVector = Icons.Filled.BatteryChargingFull,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.btn_disable_battery_opt),
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}

@Composable
private fun AutomationSwitchRow(
    icon: ImageVector,
    title: String,
    description: String,
    checked: Boolean,
    accentColor: Color,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (checked) accentColor.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceContainerHigh
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (checked) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .padding(9.dp)
                        .size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(modifier = Modifier.width(10.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag),
            colors = SwitchDefaults.colors(
                checkedThumbColor = ObsidianDeep,
                checkedTrackColor = accentColor
            )
        )
    }
}

@Composable
private fun SelectedScriptSummaryCard(
    label: String,
    filePath: String,
    accent: Color,
    testTag: String,
    onPickLegacy: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = ObsidianSurface),
        border = BorderStroke(
            1.dp,
            if (filePath.isNotBlank()) accent.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = if (filePath.isNotBlank()) File(filePath).name else stringResource(R.string.script_source_internal),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (filePath.isNotBlank()) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (filePath.isNotBlank()) {
                    Text(
                        text = filePath,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(modifier = Modifier.width(10.dp))
            FilledTonalButton(
                onClick = onPickLegacy,
                modifier = Modifier
                    .height(48.dp)
                    .testTag(testTag),
                contentPadding = PaddingValues(horizontal = 12.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.FolderOpen,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.btn_choose_file), style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
private fun TacticalHeroCard(
    isScriptActive: Boolean,
    isMonitoring: Boolean,
    isExecuting: Boolean,
    activeGameLabel: String?,
    activeGameUid: Int?,
    onToggleMasterService: () -> Unit,
    onRunActivate: () -> Unit,
    onRunDeactivate: () -> Unit
) {
    val accentColor = when {
        isScriptActive -> EmeraldShield
        isMonitoring -> TacticalCyan
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    val statusText = when {
        isExecuting -> "EXECUTANDO..."
        isScriptActive -> stringResource(R.string.status_script_active)
        isMonitoring -> stringResource(R.string.status_automation_armed)
        else -> "SERVIÇO PARADO"
    }

    val subtitleText = when {
        isScriptActive && activeGameLabel != null ->
            "Script ativo para $activeGameLabel" + (activeGameUid?.let { " (UID $it)" } ?: "") +
                " • Toque no escudo para parar o serviço."
        isMonitoring ->
            "Monitorando apps selecionados em 1º plano. Toque no escudo para pausar/parar."
        else ->
            "Nenhum script será executado automaticamente. Toque no escudo para iniciar."
    }

    val shieldActionLabel = if (isMonitoring) "PARAR" else "INICIAR"
    val shieldContentDesc = if (isMonitoring) {
        "Parar serviço de automação"
    } else {
        "Iniciar serviço de automação"
    }

    val infiniteTransition = rememberInfiniteTransition(label = "radar_pulse")
    val pulseProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse_progress"
    )

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = ObsidianContainer),
        border = BorderStroke(
            1.2.dp,
            accentColor.copy(alpha = if (isScriptActive || isMonitoring) 0.55f else 0.25f)
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            accentColor.copy(alpha = if (isScriptActive) 0.22f else if (isMonitoring) 0.14f else 0.05f),
                            Color.Transparent
                        ),
                        center = Offset(240f, 120f),
                        radius = 520f
                    )
                )
                .padding(20.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            onClick = onToggleMasterService,
                            enabled = !isExecuting,
                            shape = CircleShape,
                            color = Color.Transparent,
                            modifier = Modifier
                                .size(76.dp)
                                .testTag("master_shield_toggle_button")
                        ) {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val center = Offset(size.width / 2f, size.height / 2f)
                                    val maxRadius = size.minDimension / 2f
                                    drawCircle(
                                        color = accentColor.copy(alpha = if (isMonitoring) 0.18f else 0.10f),
                                        radius = maxRadius * 0.74f,
                                        center = center
                                    )
                                    drawCircle(
                                        color = accentColor.copy(alpha = if (isMonitoring) 0.65f else 0.35f),
                                        radius = maxRadius * 0.74f,
                                        center = center,
                                        style = Stroke(width = 2.dp.toPx())
                                    )
                                    if (isScriptActive || isMonitoring) {
                                        val animRadius = maxRadius * (0.55f + 0.45f * pulseProgress)
                                        drawCircle(
                                            color = accentColor.copy(alpha = (1f - pulseProgress) * 0.55f),
                                            radius = animRadius,
                                            center = center,
                                            style = Stroke(width = 2.dp.toPx())
                                        )
                                    }
                                }
                                if (isExecuting) {
                                    CircularProgressIndicator(
                                        color = accentColor,
                                        strokeWidth = 2.5.dp,
                                        modifier = Modifier.size(28.dp)
                                    )
                                } else {
                                    Icon(
                                        imageVector = if (isScriptActive) Icons.Filled.Security else Icons.Filled.Shield,
                                        contentDescription = shieldContentDesc,
                                        tint = accentColor,
                                        modifier = Modifier.size(32.dp)
                                    )
                                }
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (isMonitoring) {
                                CrimsonLock.copy(alpha = 0.16f)
                            } else {
                                EmeraldShield.copy(alpha = 0.16f)
                            },
                            border = BorderStroke(
                                1.dp,
                                if (isMonitoring) CrimsonLock.copy(alpha = 0.45f) else EmeraldShield.copy(alpha = 0.45f)
                            )
                        ) {
                            Text(
                                text = shieldActionLabel,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (isMonitoring) CrimsonLock else EmeraldShield,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(16.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.dashboard_subtitle),
                            style = MaterialTheme.typography.labelSmall,
                            color = accentColor
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = subtitleText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onRunActivate,
                        enabled = !isExecuting,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("run_activate_button"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = EmeraldShield,
                            contentColor = ObsidianDeep
                        ),
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.btn_run_activate),
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    OutlinedButton(
                        onClick = onRunDeactivate,
                        enabled = !isExecuting,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("run_deactivate_button"),
                        border = BorderStroke(1.dp, CrimsonLock.copy(alpha = 0.75f)),
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PowerSettingsNew,
                            contentDescription = null,
                            tint = CrimsonLock,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.btn_run_deactivate),
                            style = MaterialTheme.typography.labelLarge,
                            color = CrimsonLock,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun KernelAuditCard(
    stdout: String,
    stderr: String,
    timestamp: String?,
    exitCode: Int?
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = ObsidianSurface),
        border = BorderStroke(
            1.dp,
            when {
                exitCode == null -> MaterialTheme.colorScheme.outlineVariant
                exitCode == 0 -> EmeraldShield.copy(alpha = 0.35f)
                else -> CrimsonLock.copy(alpha = 0.5f)
            }
        )
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.Terminal,
                        contentDescription = null,
                        tint = TacticalCyan,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.section_last_audit),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                if (timestamp != null) {
                    Text(
                        text = timestamp,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (stdout.isBlank() && stderr.isBlank()) {
                Text(
                    text = stringResource(R.string.audit_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.small,
                    color = ObsidianDeep
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (stdout.isNotBlank()) {
                            Text(
                                text = stdout,
                                fontFamily = MonoFontFamily,
                                fontSize = 11.sp,
                                lineHeight = 16.sp,
                                color = EmeraldShield
                            )
                        }
                        if (stderr.isNotBlank()) {
                            Text(
                                text = stderr,
                                fontFamily = MonoFontFamily,
                                fontSize = 11.sp,
                                lineHeight = 16.sp,
                                color = CrimsonLock
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TelemetryStrip(
    lastExitCode: Int?,
    lastDurationMs: Long?,
    selectedCount: Int,
    activeGameLabel: String?
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        TelemetryTile(
            label = stringResource(R.string.metric_exit_code),
            value = lastExitCode?.toString() ?: "—",
            subValue = lastDurationMs?.let { "${it} ms" } ?: "sem execução",
            accent = when (lastExitCode) {
                null -> MaterialTheme.colorScheme.onSurfaceVariant
                0 -> EmeraldShield
                else -> CrimsonLock
            },
            modifier = Modifier.weight(1f)
        )
        TelemetryTile(
            label = stringResource(R.string.metric_selected_games),
            value = "$selectedCount",
            subValue = "selecionados",
            accent = TacticalCyan,
            modifier = Modifier.weight(1f)
        )
        TelemetryTile(
            label = stringResource(R.string.metric_active_game),
            value = activeGameLabel?.take(10) ?: stringResource(R.string.metric_none),
            subValue = if (activeGameLabel != null) "ativo" else "livre",
            accent = EmeraldShield,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun TelemetryTile(
    label: String,
    value: String,
    subValue: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = ObsidianSurface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subValue,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun PermissionActionCard(
    icon: ImageVector,
    title: String,
    description: String,
    granted: Boolean,
    pendingLabel: String,
    testTag: String,
    onClick: () -> Unit
) {
    val badgeColor = if (granted) EmeraldShield else SignalAmber
    Card(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = ObsidianSurface),
        border = BorderStroke(
            1.dp,
            if (granted) EmeraldShield.copy(alpha = 0.25f) else SignalAmber.copy(alpha = 0.45f)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = badgeColor,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = badgeColor.copy(alpha = 0.15f)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (granted) Icons.Filled.CheckCircle else Icons.Filled.WarningAmber,
                        contentDescription = null,
                        tint = badgeColor,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (granted) stringResource(R.string.status_granted) else pendingLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = badgeColor,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickGameCard(
    game: GameAppInfo,
    isActiveNow: Boolean,
    onRunForGame: () -> Unit,
    onLaunch: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = ObsidianSurface),
        border = BorderStroke(
            1.dp,
            if (isActiveNow) EmeraldShield else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(
                        if (isActiveNow) EmeraldShield.copy(alpha = 0.2f)
                        else TacticalCyan.copy(alpha = 0.12f)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.SportsEsports,
                    contentDescription = null,
                    tint = if (isActiveNow) EmeraldShield else TacticalCyan,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = game.label,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val uidInfo = game.uid?.let { " • UID $it" } ?: " • Preset"
                Text(
                    text = "${game.packageName}$uidInfo",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (game.isInstalled) {
                FilledTonalButton(
                    onClick = onLaunch,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = "Abrir ${game.label}",
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Abrir", style = MaterialTheme.typography.labelMedium)
                }
            } else {
                OutlinedButton(
                    onClick = onRunForGame,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = if (isActiveNow) "Ativo" else "Ativar",
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }
    }
}
