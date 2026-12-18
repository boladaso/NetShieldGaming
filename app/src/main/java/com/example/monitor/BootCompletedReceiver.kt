package com.example.monitor

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.FirewallRepository
import com.example.data.LogLevel
import com.example.firewall.FirewallStateHolder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Restarts [GameAutomationService] automatically after device reboot (or app update)
 * when the user enabled "Iniciar com o Android" and left the Master Shield active.
 */
class BootCompletedReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED &&
            action != Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            return
        }

        val appContext = context.applicationContext
        val pendingResult = goAsync()

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val repo = FirewallRepository(appContext)
                val config = repo.configFlow.first()

                if (config.startOnBoot && config.shouldRunService) {
                    val hasPerm = PermissionHelper.hasUsageStatsPermission(appContext) || config.useRootShell
                    if (hasPerm) {
                        runCatching {
                            GameAutomationService.start(appContext)
                            FirewallStateHolder.log(
                                LogLevel.SUCCESS,
                                "BOOT",
                                "Serviço retomado automaticamente após inicialização do aparelho"
                            )
                        }.onFailure { err ->
                            FirewallStateHolder.log(
                                LogLevel.WARNING,
                                "BOOT",
                                "Não foi possível iniciar serviço no boot: ${err.message}"
                            )
                        }
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
