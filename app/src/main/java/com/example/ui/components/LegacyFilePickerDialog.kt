package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.firewall.LegacyFileEntry
import com.example.firewall.ShellScriptExecutor
import com.example.ui.theme.EmeraldShield
import com.example.ui.theme.ObsidianContainer
import com.example.ui.theme.ObsidianDeep
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.TacticalCyan
import java.io.File

/**
 * Real Legacy Filesystem Browser Dialog (NO SAF / OpenDocument).
 * Browses `/storage/emulated/0`, `Download`, `Documents`, `/data/local/tmp`, etc.
 * directly via java.io.File with automatic `su` fallback for restricted paths.
 */
@Composable
fun LegacyFilePickerDialog(
    title: String,
    initialPath: String,
    storagePermissionGranted: Boolean,
    useRootFallback: Boolean,
    onRequestStoragePermission: () -> Unit,
    onFileSelected: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val startDir = remember(initialPath) {
        val parent = initialPath.takeIf { it.isNotBlank() }?.let { File(it).parent }
        parent?.takeIf { it.isNotBlank() } ?: "/storage/emulated/0"
    }

    var currentDir by remember { mutableStateOf(startDir) }
    var entries by remember { mutableStateOf<List<LegacyFileEntry>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var manualPath by remember { mutableStateOf(initialPath) }

    LaunchedEffect(currentDir, storagePermissionGranted, useRootFallback) {
        isLoading = true
        entries = ShellScriptExecutor.listDirectoryEntries(
            directoryPath = currentDir,
            allowRootFallback = useRootFallback
        )
        isLoading = false
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp),
            shape = MaterialTheme.shapes.extraLarge,
            color = ObsidianSurface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Header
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
                            imageVector = Icons.Filled.FolderOpen,
                            contentDescription = null,
                            tint = EmeraldShield,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.btn_cancel))
                    }
                }

                // Quick Folder Shortcuts
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val shortcuts = listOf(
                        "Interno" to "/storage/emulated/0",
                        "Download" to "/storage/emulated/0/Download",
                        "Documents" to "/storage/emulated/0/Documents",
                        "/data/local/tmp" to "/data/local/tmp"
                    )
                    shortcuts.forEach { (label, path) ->
                        AssistChip(
                            onClick = { currentDir = path },
                            label = { Text(label) }
                        )
                    }
                }

                // Storage Permission Banner if not granted yet
                if (!storagePermissionGranted) {
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = SignalAmber.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, SignalAmber.copy(alpha = 0.45f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Permissão de armazenamento pendente",
                                style = MaterialTheme.typography.bodySmall,
                                color = SignalAmber,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            FilledTonalButton(
                                onClick = onRequestStoragePermission,
                                modifier = Modifier.height(48.dp)
                            ) {
                                Text("Autorizar")
                            }
                        }
                    }
                }

                // Current Path Bar + Up Button
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = ObsidianDeep,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = {
                                val parent = File(currentDir).parent
                                if (!parent.isNullOrBlank()) {
                                    currentDir = parent
                                }
                            },
                            enabled = currentDir != "/"
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.legacy_picker_up),
                                tint = TacticalCyan
                            )
                        }
                        Text(
                            text = currentDir,
                            style = MaterialTheme.typography.labelSmall,
                            color = TacticalCyan,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Directory File List
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 200.dp, max = 320.dp)
                ) {
                    when {
                        isLoading -> {
                            CircularProgressIndicator(
                                color = EmeraldShield,
                                modifier = Modifier.align(Alignment.Center)
                            )
                        }
                        entries.isEmpty() -> {
                            Text(
                                text = stringResource(R.string.legacy_picker_empty),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .padding(16.dp)
                            )
                        }
                        else -> {
                            LazyColumn(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                items(entries, key = { it.fullPath }) { entry ->
                                    val isShellScript = !entry.isDirectory &&
                                        (entry.name.endsWith(".sh", ignoreCase = true) ||
                                            entry.name.endsWith(".txt", ignoreCase = true))
                                    Surface(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                if (entry.isDirectory) {
                                                    currentDir = entry.fullPath
                                                } else {
                                                    onFileSelected(entry.fullPath)
                                                }
                                            }
                                            .testTag("legacy_entry_${entry.name}"),
                                        shape = MaterialTheme.shapes.small,
                                        color = if (isShellScript) {
                                            EmeraldShield.copy(alpha = 0.09f)
                                        } else {
                                            ObsidianContainer
                                        }
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = when {
                                                    entry.isDirectory -> Icons.Filled.Folder
                                                    isShellScript -> Icons.Filled.Terminal
                                                    else -> Icons.Filled.Description
                                                },
                                                contentDescription = null,
                                                tint = when {
                                                    entry.isDirectory -> SignalAmber
                                                    isShellScript -> EmeraldShield
                                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                                },
                                                modifier = Modifier.size(20.dp)
                                            )
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = entry.name,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = if (isShellScript) EmeraldShield else MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                entry.sizeBytes?.let { bytes ->
                                                    val sizeLabel = if (bytes >= 1024) "${bytes / 1024} KB" else "$bytes B"
                                                    Text(
                                                        text = sizeLabel,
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
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Direct Manual Path Entry (Legacy path input)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = manualPath,
                        onValueChange = { manualPath = it },
                        placeholder = { Text(stringResource(R.string.legacy_picker_manual_hint)) },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("legacy_manual_path_input")
                    )
                    Button(
                        onClick = { onFileSelected(manualPath.trim()) },
                        enabled = manualPath.trim().startsWith("/"),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("legacy_confirm_path_button"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = EmeraldShield,
                            contentColor = ObsidianDeep
                        )
                    ) {
                        Text(stringResource(R.string.legacy_picker_confirm_path))
                    }
                }
            }
        }
    }
}
