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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.DefaultScripts
import com.example.ui.theme.CrimsonLock
import com.example.ui.theme.EmeraldShield
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.ObsidianContainer
import com.example.ui.theme.ObsidianDeep
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.TacticalCyan
import com.example.viewmodel.NetShieldUiState
import java.io.File
import kotlin.math.roundToInt

@Composable
fun ScriptsScreen(
    uiState: NetShieldUiState,
    onSaveScripts: (activateScript: String, deactivateScript: String) -> Unit,
    onOpenLegacyPicker: (isActivateScript: Boolean) -> Unit,
    onClearSelectedScriptPath: (isActivateScript: Boolean) -> Unit,
    onUpdateOptions: (
        useRootShell: Boolean?,
        autoInjectDetectedUids: Boolean?,
        enableFirewallUid: Boolean?,
        enableQosQdisc: Boolean?,
        enableSysctl: Boolean?,
        enableWifiPerf: Boolean?,
        enableScreen43: Boolean?,
        screenSize: String?,
        screenDensity: String?,
        vpnUid: String?,
        extraFixedUids: String?,
        minimizeGraceSeconds: Int?,
        deactivateOnScreenOff: Boolean?
    ) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var activateDraft by remember { mutableStateOf(uiState.config.activateScript) }
    var deactivateDraft by remember { mutableStateOf(uiState.config.deactivateScript) }
    var screenSizeDraft by remember { mutableStateOf(uiState.config.screenSize) }
    var screenDensityDraft by remember { mutableStateOf(uiState.config.screenDensity) }
    var vpnUidDraft by remember { mutableStateOf(uiState.config.vpnUid) }
    var extraUidsDraft by remember { mutableStateOf(uiState.config.extraFixedUids) }

    LaunchedEffect(uiState.config.activateScript) { activateDraft = uiState.config.activateScript }
    LaunchedEffect(uiState.config.deactivateScript) { deactivateDraft = uiState.config.deactivateScript }
    LaunchedEffect(uiState.config.screenSize) { screenSizeDraft = uiState.config.screenSize }
    LaunchedEffect(uiState.config.screenDensity) { screenDensityDraft = uiState.config.screenDensity }
    LaunchedEffect(uiState.config.vpnUid) { vpnUidDraft = uiState.config.vpnUid }
    LaunchedEffect(uiState.config.extraFixedUids) { extraUidsDraft = uiState.config.extraFixedUids }

    val currentScriptText = if (selectedTab == 0) activateDraft else deactivateDraft
    val currentExternalPath = if (selectedTab == 0) {
        uiState.config.activateScriptPath
    } else {
        uiState.config.deactivateScriptPath
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = stringResource(R.string.scripts_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // 1. Both Legacy File Selectors (Activate .sh & Deactivate/Reversion .sh)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                LegacyFileSelectorCard(
                    title = stringResource(R.string.label_activate_file),
                    selectedPath = uiState.config.activateScriptPath,
                    accentColor = EmeraldShield,
                    browseTestTag = "browse_activate_legacy_btn",
                    clearTestTag = "clear_activate_path_btn",
                    onBrowse = { onOpenLegacyPicker(true) },
                    onClear = { onClearSelectedScriptPath(true) }
                )

                LegacyFileSelectorCard(
                    title = stringResource(R.string.label_deactivate_file),
                    selectedPath = uiState.config.deactivateScriptPath,
                    accentColor = CrimsonLock,
                    browseTestTag = "browse_deactivate_legacy_btn",
                    clearTestTag = "clear_deactivate_path_btn",
                    onBrowse = { onOpenLegacyPicker(false) },
                    onClear = { onClearSelectedScriptPath(false) }
                )
            }
        }

        // 2. Built-in / Loaded Script Editor & Viewer
        item {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    modifier = Modifier.testTag("script_tab_activate")
                ) {
                    Text(stringResource(R.string.tab_activate_script))
                }
                SegmentedButton(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    modifier = Modifier.testTag("script_tab_deactivate")
                ) {
                    Text(stringResource(R.string.tab_deactivate_script))
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = ObsidianSurface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Code,
                                contentDescription = null,
                                tint = TacticalCyan,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (currentExternalPath.isNotBlank()) {
                                    File(currentExternalPath).name
                                } else if (selectedTab == 0) {
                                    "AtivarfirewallGamer.sh (interno)"
                                } else {
                                    "DesativarfirewallGamer.sh (interno)"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                color = TacticalCyan,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        OutlinedButton(
                            onClick = { onOpenLegacyPicker(selectedTab == 0) },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("import_script_button"),
                            contentPadding = PaddingValues(horizontal = 12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.FolderOpen,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.btn_browse_legacy),
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }

                    OutlinedTextField(
                        value = currentScriptText,
                        onValueChange = { updated ->
                            if (selectedTab == 0) activateDraft = updated else deactivateDraft = updated
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 210.dp, max = 340.dp)
                            .testTag("script_editor_input"),
                        textStyle = TextStyle(
                            fontFamily = MonoFontFamily,
                            fontSize = 11.5.sp,
                            lineHeight = 17.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        ),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = ObsidianDeep,
                            unfocusedContainerColor = ObsidianDeep,
                            focusedBorderColor = EmeraldShield,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                        ),
                        shape = MaterialTheme.shapes.medium
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { onSaveScripts(activateDraft, deactivateDraft) },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("save_script_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = EmeraldShield,
                                contentColor = ObsidianDeep
                            ),
                            shape = MaterialTheme.shapes.medium
                        ) {
                            Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.btn_save_script))
                        }

                        OutlinedButton(
                            onClick = {
                                if (selectedTab == 0) {
                                    activateDraft = DefaultScripts.DEFAULT_ACTIVATE_SCRIPT
                                } else {
                                    deactivateDraft = DefaultScripts.DEFAULT_DEACTIVATE_SCRIPT
                                }
                            },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("reset_script_button"),
                            shape = MaterialTheme.shapes.medium
                        ) {
                            Icon(Icons.Filled.RestartAlt, contentDescription = stringResource(R.string.btn_reset_script))
                        }
                    }
                }
            }
        }

        // 3. Execution Options & Optional Script Modules
        item {
            Text(
                text = stringResource(R.string.section_script_options).uppercase(),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.padding(start = 4.dp)
            )
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = ObsidianSurface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    RuleSwitchRow(
                        title = stringResource(R.string.opt_exec_mode_title),
                        description = stringResource(R.string.opt_exec_mode_desc),
                        checked = uiState.config.useRootShell,
                        testTag = "opt_use_root_switch",
                        onCheckedChange = {
                            onUpdateOptions(it, null, null, null, null, null, null, null, null, null, null, null, null)
                        }
                    )

                    RuleSwitchRow(
                        title = "Injetar UIDs Detectados Automaticamente",
                        description = "Substitui automaticamente UID_COD, UID_VPN e apps liberados pelos UIDs detectados na aba Apps/Jogos (sem alterar seu arquivo no disco)",
                        checked = uiState.config.autoInjectDetectedUids,
                        testTag = "opt_auto_inject_uids_switch",
                        onCheckedChange = {
                            onUpdateOptions(null, it, null, null, null, null, null, null, null, null, null, null, null)
                        }
                    )

                    RuleSwitchRow(
                        title = stringResource(R.string.rule_screen_off_title),
                        description = stringResource(R.string.rule_screen_off_desc),
                        checked = uiState.config.deactivateOnScreenOff,
                        testTag = "rule_screen_off_switch",
                        onCheckedChange = {
                            onUpdateOptions(null, null, null, null, null, null, null, null, null, null, null, null, it)
                        }
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = stringResource(R.string.rule_minimize_delay_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${uiState.config.minimizeGraceSeconds}s",
                                style = MaterialTheme.typography.labelLarge,
                                color = EmeraldShield
                            )
                        }
                        Text(
                            text = stringResource(R.string.rule_minimize_delay_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Slider(
                            value = uiState.config.minimizeGraceSeconds.toFloat(),
                            onValueChange = { value ->
                                onUpdateOptions(
                                    null, null, null, null, null, null, null,
                                    null, null, null, null, value.roundToInt(), null
                                )
                            },
                            valueRange = 0f..10f,
                            steps = 9,
                            colors = SliderDefaults.colors(
                                thumbColor = EmeraldShield,
                                activeTrackColor = EmeraldShield
                            )
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    RuleSwitchRow(
                        title = stringResource(R.string.opt_firewall_uid_title),
                        description = stringResource(R.string.opt_firewall_uid_desc),
                        checked = uiState.config.enableFirewallUid,
                        testTag = "opt_firewall_uid_switch",
                        onCheckedChange = {
                            onUpdateOptions(null, null, it, null, null, null, null, null, null, null, null, null, null)
                        }
                    )

                    RuleSwitchRow(
                        title = stringResource(R.string.opt_qos_dscp_title),
                        description = stringResource(R.string.opt_qos_dscp_desc),
                        checked = uiState.config.enableQosQdisc,
                        testTag = "opt_qos_switch",
                        onCheckedChange = {
                            onUpdateOptions(null, null, null, it, null, null, null, null, null, null, null, null, null)
                        }
                    )

                    RuleSwitchRow(
                        title = stringResource(R.string.opt_sysctl_title),
                        description = stringResource(R.string.opt_sysctl_desc),
                        checked = uiState.config.enableSysctl,
                        testTag = "opt_sysctl_switch",
                        onCheckedChange = {
                            onUpdateOptions(null, null, null, null, it, null, null, null, null, null, null, null, null)
                        }
                    )

                    RuleSwitchRow(
                        title = stringResource(R.string.opt_wifi_perf_title),
                        description = stringResource(R.string.opt_wifi_perf_desc),
                        checked = uiState.config.enableWifiPerf,
                        testTag = "opt_wifi_perf_switch",
                        onCheckedChange = {
                            onUpdateOptions(null, null, null, null, null, it, null, null, null, null, null, null, null)
                        }
                    )

                    RuleSwitchRow(
                        title = stringResource(R.string.opt_screen_4_3_title),
                        description = stringResource(R.string.opt_screen_4_3_desc),
                        checked = uiState.config.enableScreen43,
                        testTag = "opt_screen_43_switch",
                        onCheckedChange = {
                            onUpdateOptions(null, null, null, null, null, null, it, null, null, null, null, null, null)
                        }
                    )

                    if (uiState.config.enableScreen43) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = screenSizeDraft,
                                onValueChange = { screenSizeDraft = it },
                                label = { Text("wm size") },
                                singleLine = true,
                                modifier = Modifier.weight(1.2f)
                            )
                            OutlinedTextField(
                                value = screenDensityDraft,
                                onValueChange = { screenDensityDraft = it },
                                label = { Text("DPI") },
                                singleLine = true,
                                modifier = Modifier.weight(0.8f)
                            )
                            FilledTonalButton(
                                onClick = {
                                    onUpdateOptions(
                                        null, null, null, null, null, null, null,
                                        screenSizeDraft, screenDensityDraft,
                                        null, null, null, null
                                    )
                                },
                                modifier = Modifier.height(48.dp)
                            ) {
                                Text(stringResource(R.string.btn_save))
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "${stringResource(R.string.opt_vpn_uid_title)} (opcional)",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (uiState.config.vpnPackageName.isNotBlank()) {
                                "Detectado automaticamente via Apps/Jogos: ${uiState.config.vpnPackageName} (UID ${uiState.config.vpnUid.ifBlank { "auto" }})"
                            } else {
                                "Dica: marque sua VPN na aba Apps/Jogos com 'Definir VPN' para detectar o UID automaticamente."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (uiState.config.vpnPackageName.isNotBlank()) EmeraldShield else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = vpnUidDraft,
                                onValueChange = { vpnUidDraft = it },
                                placeholder = { Text("Automático via Apps/Jogos") },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("vpn_uid_input")
                            )
                            FilledTonalButton(
                                onClick = {
                                    onUpdateOptions(
                                        null, null, null, null, null, null, null,
                                        null, null, vpnUidDraft, null, null, null
                                    )
                                },
                                modifier = Modifier.height(48.dp)
                            ) {
                                Text(stringResource(R.string.btn_save))
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = stringResource(R.string.opt_extra_uids_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Apps marcados com 'Liberar Firewall' na aba Apps/Jogos entram automaticamente; use abaixo só se quiser adicionar UID manual.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = extraUidsDraft,
                                onValueChange = { extraUidsDraft = it },
                                placeholder = { Text("Automático via Apps/Jogos") },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("extra_uids_input")
                            )
                            FilledTonalButton(
                                onClick = {
                                    onUpdateOptions(
                                        null, null, null, null, null, null, null,
                                        null, null, null, extraUidsDraft, null, null
                                    )
                                },
                                modifier = Modifier.height(48.dp)
                            ) {
                                Text(stringResource(R.string.btn_save))
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}

@Composable
private fun LegacyFileSelectorCard(
    title: String,
    selectedPath: String,
    accentColor: Color,
    browseTestTag: String,
    clearTestTag: String,
    onBrowse: () -> Unit,
    onClear: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = ObsidianContainer),
        border = BorderStroke(
            1.dp,
            if (selectedPath.isNotBlank()) accentColor.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outline
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = if (selectedPath.isNotBlank()) {
                            selectedPath
                        } else {
                            stringResource(R.string.script_source_internal)
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selectedPath.isNotBlank()) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (selectedPath.isNotBlank()) {
                    IconButton(
                        onClick = onClear,
                        modifier = Modifier.testTag(clearTestTag)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = stringResource(R.string.btn_use_internal),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            FilledTonalButton(
                onClick = onBrowse,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag(browseTestTag),
                shape = MaterialTheme.shapes.medium
            ) {
                Icon(
                    imageVector = Icons.Filled.FolderOpen,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.btn_browse_legacy))
            }
        }
    }
}

@Composable
private fun RuleSwitchRow(
    title: String,
    description: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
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
        Spacer(modifier = Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag),
            colors = SwitchDefaults.colors(
                checkedThumbColor = ObsidianDeep,
                checkedTrackColor = EmeraldShield
            )
        )
    }
}
