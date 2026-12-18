package com.example.monitor

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.data.FirewallConfig
import com.example.data.FirewallRepository
import com.example.data.LogLevel
import com.example.firewall.FirewallStateHolder
import com.example.firewall.ShellScriptExecutor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Monitors foreground application transitions via UsageStatsManager and executes the user's
 * selected Activate / Deactivate scripts independently according to user toggles:
 * - autoActivateEnabled: runs Activate script when a selected app/game is open in foreground.
 * - autoDeactivateEnabled: runs Reversion/Deactivate script when minimized or exited.
 */
class GameAutomationService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private lateinit var repository: FirewallRepository
    private var latestConfig: FirewallConfig = FirewallConfig()
    private var monitorJob: Job? = null

    private var lastDetectedForegroundPkg: String? = null
    private var trackedForegroundTargetPkg: String? = null
    private var trackedForegroundTargetLabel: String? = null
    private var hasActivatedForCurrentSession: Boolean = false
    private var leftTargetTimestampMs: Long? = null
    private var screenInteractive: Boolean = true

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    screenInteractive = false
                    if (latestConfig.deactivateOnScreenOff &&
                        latestConfig.autoDeactivateEnabled &&
                        trackedForegroundTargetPkg != null
                    ) {
                        FirewallStateHolder.log(
                            LogLevel.INFO,
                            "AUTO",
                            "Tela bloqueada → executando autodesativação"
                        )
                        serviceScope.launch {
                            runAutoDeactivate()
                        }
                    }
                }
                Intent.ACTION_SCREEN_ON -> {
                    screenInteractive = true
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        repository = FirewallRepository(applicationContext)
        ensureNotificationChannel(this)

        val pm = getSystemService(PowerManager::class.java)
        screenInteractive = pm?.isInteractive ?: true

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
        }
        registerReceiver(screenReceiver, filter)

        serviceScope.launch {
            repository.configFlow.collect { cfg ->
                latestConfig = cfg
                if (!cfg.shouldRunService && monitorJob?.isActive == true) {
                    stopMonitoringAndCleanup(runDeactivateIfActive = false)
                }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP_MONITOR -> {
                val shouldRevert = intent.getBooleanExtra(EXTRA_REVERT_ON_STOP, false)
                stopMonitoringAndCleanup(runDeactivateIfActive = shouldRevert)
                return START_NOT_STICKY
            }
            else -> {
                startForegroundSafe(buildNotification(activeGameLabel = null))
                startMonitoringLoop()
            }
        }
        return START_STICKY
    }

    private fun startMonitoringLoop() {
        if (monitorJob?.isActive == true) return

        FirewallStateHolder.updateState { it.copy(isMonitoring = true) }
        FirewallStateHolder.log(
            LogLevel.SUCCESS,
            "AUTO",
            "Monitor de 1º plano iniciado • aguardando app/jogo selecionado"
        )

        monitorJob = serviceScope.launch {
            // Ensure real saved config (selected apps & toggles) is loaded before the first poll
            latestConfig = repository.configFlow.first()
            if (!latestConfig.shouldRunService) {
                stopMonitoringAndCleanup(runDeactivateIfActive = false)
                return@launch
            }

            val usageStatsManager = getSystemService(UsageStatsManager::class.java)
            var lastQueryEnd = System.currentTimeMillis() - 10_000L
            var silentTicks = 0

            while (isActive) {
                try {
                    val now = System.currentTimeMillis()
                    val queryStart = (lastQueryEnd - 500L).coerceAtLeast(now - 15_000L)
                    val events = usageStatsManager?.queryEvents(queryStart, now)
                    val event = UsageEvents.Event()

                    var newestForegroundPkg: String? = null
                    var newestTimestamp = 0L

                    if (events != null) {
                        while (events.hasNextEvent()) {
                            events.getNextEvent(event)
                            val isResume = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                event.eventType == UsageEvents.Event.ACTIVITY_RESUMED
                            } else {
                                @Suppress("DEPRECATION")
                                event.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND
                            }
                            if (isResume && event.timeStamp >= newestTimestamp && !event.packageName.isNullOrBlank()) {
                                newestTimestamp = event.timeStamp
                                newestForegroundPkg = event.packageName
                            }
                        }
                    }

                    lastQueryEnd = now

                    if (newestForegroundPkg != null) {
                        silentTicks = 0
                    } else {
                        silentTicks++
                        // Fallback when OEM ROMs restrict UsageEvents or game was already open
                        if (latestConfig.useRootShell && silentTicks >= 2) {
                            silentTicks = 0
                            val rootFg = ShellScriptExecutor.getForegroundPackageViaRoot()
                            if (!rootFg.isNullOrBlank()) {
                                newestForegroundPkg = rootFg
                            }
                        }
                    }

                    if (newestForegroundPkg != null &&
                        newestForegroundPkg != lastDetectedForegroundPkg
                    ) {
                        val ignoreOverlay = trackedForegroundTargetPkg != null &&
                            screenInteractive &&
                            newestForegroundPkg !in latestConfig.selectedGamePackages &&
                            isTransientSystemOverlay(newestForegroundPkg)

                        if (!ignoreOverlay) {
                            lastDetectedForegroundPkg = newestForegroundPkg
                            FirewallStateHolder.updateState {
                                it.copy(lastForegroundPackage = newestForegroundPkg)
                            }
                        }
                    }

                    evaluateAutomationState(now)
                } catch (e: Exception) {
                    FirewallStateHolder.log(
                        LogLevel.WARNING,
                        "AUTO",
                        "Erro ao ler eventos de uso: ${e.message}"
                    )
                }
                delay(POLL_INTERVAL_MS)
            }
        }
    }

    private suspend fun evaluateAutomationState(nowMs: Long) {
        val cfg = latestConfig
        val runtime = FirewallStateHolder.runtimeState.value
        if (runtime.isExecuting) return

        val fgPkg = lastDetectedForegroundPkg
        val targetPkg = fgPkg?.takeIf { screenInteractive && it in cfg.selectedGamePackages }

        if (targetPkg != null) {
            leftTargetTimestampMs = null

            val switchedTarget = trackedForegroundTargetPkg != targetPkg
            val label = repository.resolveAppLabel(targetPkg, cfg)
            trackedForegroundTargetPkg = targetPkg
            trackedForegroundTargetLabel = label

            if (cfg.autoActivateEnabled && (switchedTarget || !hasActivatedForCurrentSession || !runtime.isScriptActive)) {
                FirewallStateHolder.log(
                    LogLevel.SUCCESS,
                    "AUTO",
                    "$label aberto em 1º plano → executando script de ATIVAÇÃO"
                )
                val result = ShellScriptExecutor.executeActivate(
                    context = applicationContext,
                    config = cfg,
                    gamePackage = targetPkg,
                    gameLabel = label,
                    isManual = false
                )
                hasActivatedForCurrentSession = result.success
                if (result.success) {
                    updateNotification(activeGameLabel = label)
                }
            }
        } else if (trackedForegroundTargetPkg != null) {
            // Do not deactivate when a transient system overlay (volume, notification shade, game sidebar, IME) takes temporary focus
            if (screenInteractive && fgPkg != null && isTransientSystemOverlay(fgPkg)) {
                leftTargetTimestampMs = null
                return
            }

            val graceMs = cfg.minimizeGraceSeconds * 1000L
            val firstLeft = leftTargetTimestampMs ?: nowMs.also { leftTargetTimestampMs = it }
            if (nowMs - firstLeft >= graceMs) {
                val label = trackedForegroundTargetLabel ?: "App"
                if (cfg.autoDeactivateEnabled) {
                    FirewallStateHolder.log(
                        LogLevel.INFO,
                        "AUTO",
                        "$label minimizado (atual: ${fgPkg ?: "início"}) → executando script de REVERSÃO"
                    )
                    runAutoDeactivate()
                } else {
                    // User disabled auto-deactivate: clear foreground tracking without running revert
                    trackedForegroundTargetPkg = null
                    trackedForegroundTargetLabel = null
                    hasActivatedForCurrentSession = false
                    leftTargetTimestampMs = null
                    updateNotification(activeGameLabel = null)
                }
            }
        }
    }

    private suspend fun runAutoDeactivate() {
        val pkg = trackedForegroundTargetPkg
        val label = trackedForegroundTargetLabel
        trackedForegroundTargetPkg = null
        trackedForegroundTargetLabel = null
        hasActivatedForCurrentSession = false
        leftTargetTimestampMs = null

        ShellScriptExecutor.executeDeactivate(
            context = applicationContext,
            config = latestConfig,
            gamePackage = pkg,
            gameLabel = label
        )
        updateNotification(activeGameLabel = null)
    }

    private fun stopMonitoringAndCleanup(runDeactivateIfActive: Boolean) {
        monitorJob?.cancel()
        monitorJob = null

        serviceScope.launch {
            if (runDeactivateIfActive && trackedForegroundTargetPkg != null) {
                runAutoDeactivate()
            } else {
                trackedForegroundTargetPkg = null
                trackedForegroundTargetLabel = null
                hasActivatedForCurrentSession = false
                leftTargetTimestampMs = null
            }
            FirewallStateHolder.updateState { it.copy(isMonitoring = false) }
            FirewallStateHolder.log(LogLevel.INFO, "AUTO", "Monitor de 1º plano parado")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                stopForeground(STOP_FOREGROUND_REMOVE)
            } else {
                @Suppress("DEPRECATION")
                stopForeground(true)
            }
            stopSelf()
        }
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(screenReceiver) }
        monitorJob?.cancel()
        FirewallStateHolder.updateState { it.copy(isMonitoring = false) }
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun startForegroundSafe(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun updateNotification(activeGameLabel: String?) {
        val nm = getSystemService(NotificationManager::class.java)
        nm?.notify(NOTIFICATION_ID, buildNotification(activeGameLabel))
    }

    private fun buildNotification(activeGameLabel: String?): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getService(
            this,
            2,
            Intent(this, GameAutomationService::class.java).apply {
                action = ACTION_STOP_MONITOR
                putExtra(EXTRA_REVERT_ON_STOP, true)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = if (activeGameLabel != null) {
            getString(R.string.notif_active_title)
        } else {
            getString(R.string.notif_monitoring_title)
        }
        val text = if (activeGameLabel != null) {
            getString(R.string.notif_active_text, activeGameLabel)
        } else {
            getString(R.string.notif_monitoring_text)
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(text)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openIntent)
            .addAction(0, getString(R.string.btn_run_deactivate), stopIntent)
            .build()
    }

    companion object {
        const val CHANNEL_ID = "netshield_automation_channel"
        const val NOTIFICATION_ID = 4101
        const val POLL_INTERVAL_MS = 750L
        const val ACTION_START_MONITOR = "com.example.action.START_MONITOR"
        const val ACTION_STOP_MONITOR = "com.example.action.STOP_MONITOR"
        const val EXTRA_REVERT_ON_STOP = "extra_revert_on_stop"

        private val TRANSIENT_OVERLAY_PACKAGES = setOf(
            "com.android.systemui",
            "android",
            "com.android.permissioncontroller",
            "com.google.android.permissioncontroller",
            "com.android.packageinstaller",
            "com.google.android.packageinstaller",
            "com.samsung.android.game.gametools",
            "cn.nubia.gameassist",
            "com.zte.gameassist",
            "com.asus.gamewidget",
            "com.android.captiveportallogin",
            "com.google.android.captiveportallogin"
        )

        private fun isTransientSystemOverlay(packageName: String): Boolean {
            if (packageName in TRANSIENT_OVERLAY_PACKAGES) return true
            val lower = packageName.lowercase()
            return lower.contains("inputmethod") ||
                lower.contains("honeyboard") ||
                lower.contains("swiftkey") ||
                lower.contains("gboard") ||
                lower.contains("gameassist") ||
                lower.contains("gametools") ||
                lower.contains("floatingwindow")
        }

        fun ensureNotificationChannel(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val nm = context.getSystemService(NotificationManager::class.java)
                if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                    val channel = NotificationChannel(
                        CHANNEL_ID,
                        context.getString(R.string.notif_channel_name),
                        NotificationManager.IMPORTANCE_LOW
                    ).apply {
                        description = context.getString(R.string.notif_channel_desc)
                        setShowBadge(false)
                    }
                    nm.createNotificationChannel(channel)
                }
            }
        }

        fun start(context: Context) {
            val intent = Intent(context, GameAutomationService::class.java).apply {
                action = ACTION_START_MONITOR
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context, revertIfActive: Boolean = false) {
            val intent = Intent(context, GameAutomationService::class.java).apply {
                action = ACTION_STOP_MONITOR
                putExtra(EXTRA_REVERT_ON_STOP, revertIfActive)
            }
            context.startService(intent)
        }
    }
}
