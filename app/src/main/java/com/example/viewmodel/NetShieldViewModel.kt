package com.example.viewmodel

import android.app.Application
import android.content.Intent
import android.graphics.drawable.Drawable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.FirewallConfig
import com.example.data.FirewallLogEntry
import com.example.data.FirewallRepository
import com.example.data.FirewallRuntimeState
import com.example.data.GameAppInfo
import com.example.data.LogLevel
import com.example.data.RootCheckResult
import com.example.firewall.FirewallStateHolder
import com.example.firewall.ShellScriptExecutor
import com.example.monitor.GameAutomationService
import com.example.monitor.PermissionHelper
import com.example.monitor.PermissionStatus
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class GameFilter {
    ALL,
    GAMES,
    SELECTED
}

data class NetShieldUiState(
    val config: FirewallConfig = FirewallConfig(),
    val runtime: FirewallRuntimeState = FirewallRuntimeState(),
    val permissions: PermissionStatus = PermissionStatus(),
    val rootStatus: RootCheckResult = RootCheckResult(),
    val apps: List<GameAppInfo> = emptyList(),
    val isLoadingApps: Boolean = true,
    val searchQuery: String = "",
    val gameFilter: GameFilter = GameFilter.ALL,
    val showSystemApps: Boolean = false,
    val logs: List<FirewallLogEntry> = emptyList()
)

sealed interface UiEvent {
    data class ShowMessage(val message: String) : UiEvent
    data object OpenUsageSettings : UiEvent
    data object RequestLegacyStoragePermission : UiEvent
    data object RequestNotificationPermission : UiEvent
}

class NetShieldViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = FirewallRepository(application.applicationContext)
    private val iconCache = mutableMapOf<String, Drawable?>()

    private val _uiState = MutableStateFlow(NetShieldUiState())
    val uiState: StateFlow<NetShieldUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<UiEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<UiEvent> = _events.asSharedFlow()

    private var pendingMasterStartOnResume = false
    private var pendingAutoActivateOnResume = false
    private var pendingAutoDeactivateOnResume = false

    init {
        refreshPermissions()
        testRootShell(silent = true)

        viewModelScope.launch {
            var checkedAutoStart = false
            repository.configFlow.collect { config ->
                _uiState.update { it.copy(config = config) }
                if (!checkedAutoStart) {
                    checkedAutoStart = true
                    if (config.shouldRunService && !FirewallStateHolder.runtimeState.value.isMonitoring) {
                        val ctx = getApplication<Application>()
                        if (PermissionHelper.hasUsageStatsPermission(ctx) || config.useRootShell) {
                            GameAutomationService.start(ctx)
                        }
                    }
                }
                loadInstalledApps(config)
            }
        }

        viewModelScope.launch {
            FirewallStateHolder.runtimeState.collect { runtime ->
                _uiState.update { it.copy(runtime = runtime) }
            }
        }

        viewModelScope.launch {
            FirewallStateHolder.logs.collect { logs ->
                _uiState.update { it.copy(logs = logs) }
            }
        }
    }

    fun refreshPermissions() {
        val ctx = getApplication<Application>()
        val status = PermissionHelper.checkAll(ctx)
        _uiState.update { it.copy(permissions = status) }

        // If user just returned from Usage Access Settings after tapping Shield or a switch, auto-complete it!
        if (status.usageStatsGranted) {
            if (pendingMasterStartOnResume) {
                pendingMasterStartOnResume = false
                toggleMasterService()
                return
            }
            if (pendingAutoActivateOnResume) {
                pendingAutoActivateOnResume = false
                setAutoActivateEnabled(true)
            }
            if (pendingAutoDeactivateOnResume) {
                pendingAutoDeactivateOnResume = false
                setAutoDeactivateEnabled(true)
            }
        }
    }

    fun testRootShell(silent: Boolean = false) {
        viewModelScope.launch {
            val result = ShellScriptExecutor.checkRootAccess()
            _uiState.update { it.copy(rootStatus = result) }
            if (!silent) {
                if (result.isAvailable) {
                    FirewallStateHolder.log(LogLevel.SUCCESS, "SHELL", "Root verificado: ${result.details}")
                    _events.tryEmit(UiEvent.ShowMessage("Root autorizado (${result.details})!"))
                } else {
                    FirewallStateHolder.log(LogLevel.WARNING, "SHELL", "Root indisponível: ${result.details}")
                    _events.tryEmit(UiEvent.ShowMessage("Root (su) indisponível: ${result.details}"))
                }
            }
        }
    }

    fun refreshInstalledApps() {
        _uiState.update { it.copy(isLoadingApps = true) }
        loadInstalledApps(_uiState.value.config)
    }

    private fun loadInstalledApps(config: FirewallConfig) {
        viewModelScope.launch {
            val loaded = repository.loadLaunchableApps(config)
            _uiState.update { it.copy(apps = loaded, isLoadingApps = false) }
        }
    }

    fun getAppIcon(packageName: String): Drawable? {
        return iconCache.getOrPut(packageName) {
            repository.loadAppIcon(packageName)
        }
    }

    fun onSearchQueryChanged(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun onGameFilterChanged(filter: GameFilter) {
        _uiState.update { it.copy(gameFilter = filter) }
    }

    fun onToggleShowSystemApps() {
        _uiState.update { it.copy(showSystemApps = !it.showSystemApps) }
    }

    fun toggleMasterService() {
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            val currentCfg = repository.configFlow.first()
            val isRunning = FirewallStateHolder.runtimeState.value.isMonitoring || currentCfg.shouldRunService

            if (isRunning) {
                stopMasterService(revertIfActive = false)
            } else {
                var perms = PermissionHelper.checkAll(ctx)
                if (!perms.usageStatsGranted && currentCfg.useRootShell) {
                    val grantedViaRoot = ShellScriptExecutor.grantUsageStatsViaRoot(ctx.packageName)
                    if (grantedViaRoot) {
                        perms = PermissionHelper.checkAll(ctx)
                    }
                }
                _uiState.update { it.copy(permissions = perms) }

                if (!perms.usageStatsGranted) {
                    pendingMasterStartOnResume = true
                    _events.tryEmit(
                        UiEvent.ShowMessage("Autorize o Acesso de Uso para iniciar o serviço (se já aparecer ligado, desative e ligue novamente).")
                    )
                    _events.tryEmit(UiEvent.OpenUsageSettings)
                    return@launch
                }

                if (!perms.notificationsGranted) {
                    _events.tryEmit(UiEvent.RequestNotificationPermission)
                }

                // If both switches were off, turn both on when starting via Shield; otherwise keep user's exact toggle choices
                if (!currentCfg.isAnyAutomationEnabled) {
                    repository.setAutoActivateEnabled(true)
                    repository.setAutoDeactivateEnabled(true)
                } else {
                    repository.setServiceMasterEnabled(true)
                }

                GameAutomationService.start(ctx)
                _events.tryEmit(
                    UiEvent.ShowMessage("Serviço INICIADO — monitorando apps/jogos em 1º plano!")
                )
            }
        }
    }

    fun stopMasterService(revertIfActive: Boolean) {
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            pendingMasterStartOnResume = false
            val currentCfg = repository.configFlow.first()
            val runtime = FirewallStateHolder.runtimeState.value
            repository.setServiceMasterEnabled(false)
            GameAutomationService.stop(ctx, revertIfActive = false)

            if (revertIfActive) {
                val result = ShellScriptExecutor.executeDeactivate(
                    context = ctx,
                    config = currentCfg,
                    gamePackage = runtime.activeGamePackage ?: currentCfg.selectedGamePackages.firstOrNull(),
                    gameLabel = runtime.activeGameLabel
                )
                if (result.success) {
                    _events.tryEmit(
                        UiEvent.ShowMessage("Serviço parado e reversão concluída (exit 0) em ${result.durationMs}ms.")
                    )
                } else {
                    _events.tryEmit(
                        UiEvent.ShowMessage(
                            "Serviço parado, mas a reversão falhou (exit ${result.exitCode}). Verifique o Console."
                        )
                    )
                }
            } else {
                _events.tryEmit(
                    UiEvent.ShowMessage("Serviço PARADO — nenhum script será executado automaticamente.")
                )
            }
        }
    }

    fun setStartOnBoot(enable: Boolean) {
        viewModelScope.launch {
            repository.setStartOnBoot(enable)
            val msg = if (enable) {
                "Iniciar com o Android ATIVADO (retoma o serviço após reiniciar se o Escudo estiver ligado)."
            } else {
                "Iniciar com o Android DESATIVADO."
            }
            _events.tryEmit(UiEvent.ShowMessage(msg))
        }
    }

    fun setAutoActivateEnabled(enable: Boolean) {
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            if (enable) {
                var perms = PermissionHelper.checkAll(ctx)
                if (!perms.usageStatsGranted && _uiState.value.config.useRootShell) {
                    val grantedViaRoot = ShellScriptExecutor.grantUsageStatsViaRoot(ctx.packageName)
                    if (grantedViaRoot) {
                        perms = PermissionHelper.checkAll(ctx)
                        if (perms.usageStatsGranted) {
                            FirewallStateHolder.log(
                                LogLevel.SUCCESS,
                                "PERM",
                                "Acesso de Uso concedido automaticamente via appops (root)"
                            )
                        }
                    }
                }
                _uiState.update { it.copy(permissions = perms) }

                if (!perms.usageStatsGranted) {
                    pendingAutoActivateOnResume = true
                    _events.tryEmit(
                        UiEvent.ShowMessage("Autorize o Acesso de Uso para o NetShield Gaming (se já aparecer ligado, desative e ligue novamente).")
                    )
                    _events.tryEmit(UiEvent.OpenUsageSettings)
                    return@launch
                }

                if (!perms.notificationsGranted) {
                    _events.tryEmit(UiEvent.RequestNotificationPermission)
                }
            } else {
                pendingAutoActivateOnResume = false
            }

            repository.setAutoActivateEnabled(enable)
            val latestConfig = repository.configFlow.first()
            val willMonitor = latestConfig.autoActivateEnabled || latestConfig.autoDeactivateEnabled
            if (willMonitor) {
                GameAutomationService.start(ctx)
            } else {
                GameAutomationService.stop(ctx, revertIfActive = false)
            }
            val msg = if (enable) {
                "Autoexecução ao abrir em 1º plano ATIVADA."
            } else {
                "Autoexecução ao abrir DESATIVADA."
            }
            _events.tryEmit(UiEvent.ShowMessage(msg))
        }
    }

    fun setAutoDeactivateEnabled(enable: Boolean) {
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            if (enable) {
                var perms = PermissionHelper.checkAll(ctx)
                if (!perms.usageStatsGranted && _uiState.value.config.useRootShell) {
                    val grantedViaRoot = ShellScriptExecutor.grantUsageStatsViaRoot(ctx.packageName)
                    if (grantedViaRoot) {
                        perms = PermissionHelper.checkAll(ctx)
                        if (perms.usageStatsGranted) {
                            FirewallStateHolder.log(
                                LogLevel.SUCCESS,
                                "PERM",
                                "Acesso de Uso concedido automaticamente via appops (root)"
                            )
                        }
                    }
                }
                _uiState.update { it.copy(permissions = perms) }

                if (!perms.usageStatsGranted) {
                    pendingAutoDeactivateOnResume = true
                    _events.tryEmit(
                        UiEvent.ShowMessage("Autorize o Acesso de Uso para detectar minimização (se já aparecer ligado, desative e ligue novamente).")
                    )
                    _events.tryEmit(UiEvent.OpenUsageSettings)
                    return@launch
                }

                if (!perms.notificationsGranted) {
                    _events.tryEmit(UiEvent.RequestNotificationPermission)
                }
            } else {
                pendingAutoDeactivateOnResume = false
            }

            repository.setAutoDeactivateEnabled(enable)
            val latestConfig = repository.configFlow.first()
            val willMonitor = latestConfig.autoActivateEnabled || latestConfig.autoDeactivateEnabled
            if (willMonitor) {
                GameAutomationService.start(ctx)
            } else {
                GameAutomationService.stop(ctx, revertIfActive = false)
            }
            val msg = if (enable) {
                "Autodesativação (reversão) ao minimizar ATIVADA."
            } else {
                "Autodesativação ao minimizar DESATIVADA."
            }
            _events.tryEmit(UiEvent.ShowMessage(msg))
        }
    }

    fun selectLegacyScriptFile(path: String, isActivateScript: Boolean) {
        viewModelScope.launch {
            if (isActivateScript) {
                repository.setActivateScriptPath(path)
            } else {
                repository.setDeactivateScriptPath(path)
            }

            // Also load its contents into the viewer/editor if readable
            val content = ShellScriptExecutor.readScriptFileContent(
                filePath = path,
                allowRootFallback = _uiState.value.config.useRootShell
            )
            if (!content.isNullOrBlank()) {
                val cfg = _uiState.value.config
                if (isActivateScript) {
                    repository.saveScripts(content, cfg.deactivateScript)
                } else {
                    repository.saveScripts(cfg.activateScript, content)
                }
            }

            val label = if (isActivateScript) "Ativação" else "Reversão/Desativação"
            FirewallStateHolder.log(
                LogLevel.SUCCESS,
                "SCRIPT",
                "Arquivo de $label selecionado: $path"
            )
            _events.tryEmit(UiEvent.ShowMessage("Script de $label definido: $path"))
        }
    }

    fun clearSelectedScriptPath(isActivateScript: Boolean) {
        viewModelScope.launch {
            if (isActivateScript) {
                repository.setActivateScriptPath("")
            } else {
                repository.setDeactivateScriptPath("")
            }
            _events.tryEmit(UiEvent.ShowMessage("Usando o script interno salvo no editor."))
        }
    }

    fun runActivateScriptNow(targetPackage: String? = null) {
        val ctx = getApplication<Application>()
        val cfg = _uiState.value.config
        val chosenPkg = targetPackage ?: cfg.selectedGamePackages.firstOrNull()
        val label = chosenPkg?.let { repository.resolveAppLabel(it, cfg) } ?: "Execução Manual"

        viewModelScope.launch {
            val result = ShellScriptExecutor.executeActivate(
                context = ctx,
                config = cfg,
                gamePackage = chosenPkg,
                gameLabel = label,
                isManual = true
            )
            if (result.success) {
                _events.tryEmit(UiEvent.ShowMessage("Script ATIVAR concluído (exit 0) em ${result.durationMs}ms"))
            } else {
                _events.tryEmit(
                    UiEvent.ShowMessage(
                        "Falha ao executar ATIVAR (exit ${result.exitCode}): ${result.stderr.lineSequence().firstOrNull() ?: "verifique o Console"}"
                    )
                )
            }
        }
    }

    fun runDeactivateScriptNow() {
        val ctx = getApplication<Application>()
        val cfg = _uiState.value.config
        val runtime = _uiState.value.runtime

        viewModelScope.launch {
            val result = ShellScriptExecutor.executeDeactivate(
                context = ctx,
                config = cfg,
                gamePackage = runtime.activeGamePackage ?: cfg.selectedGamePackages.firstOrNull(),
                gameLabel = runtime.activeGameLabel
            )
            if (result.success) {
                _events.tryEmit(UiEvent.ShowMessage("Script REVERSÃO concluído (exit 0) em ${result.durationMs}ms"))
            } else {
                _events.tryEmit(
                    UiEvent.ShowMessage(
                        "Falha ao executar REVERSÃO (exit ${result.exitCode}): ${result.stderr.lineSequence().firstOrNull() ?: "verifique o Console"}"
                    )
                )
            }
        }
    }

    fun launchGame(packageName: String) {
        val ctx = getApplication<Application>()
        val launchIntent = ctx.packageManager.getLaunchIntentForPackage(packageName)
        if (launchIntent != null) {
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            ctx.startActivity(launchIntent)
        } else {
            _events.tryEmit(UiEvent.ShowMessage("Este app/jogo não está instalado neste dispositivo."))
        }
    }

    fun toggleGameSelected(packageName: String) {
        viewModelScope.launch {
            val added = repository.toggleGameSelection(packageName)
            val cfg = _uiState.value.config
            val label = repository.resolveAppLabel(packageName, cfg)
            val uid = repository.resolveAppUid(packageName, cfg.useRootShell)
            if (added) {
                val uidMsg = uid?.let { "UID $it detectado automaticamente" } ?: "UID será resolvido ao abrir"
                FirewallStateHolder.log(LogLevel.SUCCESS, "UID", "$label selecionado ($packageName) → $uidMsg")
                _events.tryEmit(UiEvent.ShowMessage("$label adicionado • $uidMsg"))
            }
        }
    }

    fun toggleCompanionAllowed(packageName: String) {
        viewModelScope.launch {
            val added = repository.toggleCompanionAllowed(packageName)
            val cfg = _uiState.value.config
            val label = repository.resolveAppLabel(packageName, cfg)
            val uid = repository.resolveAppUid(packageName, cfg.useRootShell)
            if (added) {
                val uidMsg = uid?.let { "UID $it liberado automaticamente" } ?: "UID detectado em execução"
                FirewallStateHolder.log(LogLevel.INFO, "UID", "$label liberado no firewall → $uidMsg")
                _events.tryEmit(UiEvent.ShowMessage("$label liberado • $uidMsg"))
            }
        }
    }

    fun toggleVpnApp(packageName: String) {
        viewModelScope.launch {
            val cfg = _uiState.value.config
            val label = repository.resolveAppLabel(packageName, cfg)
            val uid = repository.resolveAppUid(packageName, cfg.useRootShell)
            val selected = repository.toggleVpnApp(packageName, uid)
            if (selected) {
                val uidMsg = uid?.let { "UID $it" } ?: "detectado ao executar"
                FirewallStateHolder.log(LogLevel.SUCCESS, "UID", "App VPN definido: $label ($uidMsg)")
                _events.tryEmit(UiEvent.ShowMessage("Minha VPN: $label ($uidMsg) detectada!"))
            } else {
                _events.tryEmit(UiEvent.ShowMessage("App VPN desmarcado."))
            }
        }
    }

    fun addCustomGamePackage(label: String, packageName: String) {
        viewModelScope.launch {
            repository.addGamePackage(packageName, label)
            val uid = repository.resolveAppUid(packageName.trim(), _uiState.value.config.useRootShell)
            val uidSuffix = uid?.let { " • UID $it detectado" } ?: ""
            FirewallStateHolder.log(
                LogLevel.INFO,
                "APPS",
                "Pacote adicionado à automação: ${label.ifBlank { packageName }} ($packageName)$uidSuffix"
            )
            _events.tryEmit(UiEvent.ShowMessage("Pacote adicionado$uidSuffix"))
        }
    }

    fun applyCodAndPubgPresets() {
        viewModelScope.launch {
            repository.applyCodAndPubgPresets()
            FirewallStateHolder.log(
                LogLevel.INFO,
                "APPS",
                "Presets de COD Mobile e PUBG Mobile adicionados"
            )
            _events.tryEmit(UiEvent.ShowMessage("Presets de COD Mobile e PUBG Mobile adicionados!"))
        }
    }

    fun saveScripts(activateScript: String, deactivateScript: String) {
        viewModelScope.launch {
            repository.saveScripts(activateScript, deactivateScript)
            FirewallStateHolder.log(
                LogLevel.SUCCESS,
                "SCRIPT",
                "Scripts internos salvos com sucesso"
            )
            _events.tryEmit(UiEvent.ShowMessage("Scripts salvos com sucesso!"))
        }
    }

    fun updateScriptOptions(
        useRootShell: Boolean? = null,
        autoInjectDetectedUids: Boolean? = null,
        enableFirewallUid: Boolean? = null,
        enableQosQdisc: Boolean? = null,
        enableSysctl: Boolean? = null,
        enableWifiPerf: Boolean? = null,
        enableScreen43: Boolean? = null,
        screenSize: String? = null,
        screenDensity: String? = null,
        vpnUid: String? = null,
        extraFixedUids: String? = null,
        minimizeGraceSeconds: Int? = null,
        deactivateOnScreenOff: Boolean? = null
    ) {
        viewModelScope.launch {
            repository.updateScriptOptions(
                useRootShell = useRootShell,
                autoInjectDetectedUids = autoInjectDetectedUids,
                enableFirewallUid = enableFirewallUid,
                enableQosQdisc = enableQosQdisc,
                enableSysctl = enableSysctl,
                enableWifiPerf = enableWifiPerf,
                enableScreen43 = enableScreen43,
                screenSize = screenSize,
                screenDensity = screenDensity,
                vpnUid = vpnUid,
                extraFixedUids = extraFixedUids,
                minimizeGraceSeconds = minimizeGraceSeconds,
                deactivateOnScreenOff = deactivateOnScreenOff
            )
        }
    }

    fun clearLogs() {
        FirewallStateHolder.clearLogs()
    }
}
