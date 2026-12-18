package com.example.data

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.os.Build
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.firewall.ShellScriptExecutor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

val Context.netShieldDataStore: DataStore<Preferences> by preferencesDataStore(name = "netshield_prefs_v2")

class FirewallRepository(private val context: Context) {

    private object Keys {
        val SERVICE_MASTER_ENABLED = booleanPreferencesKey("service_master_enabled")
        val START_ON_BOOT = booleanPreferencesKey("start_on_boot")
        val AUTO_ACTIVATE_ENABLED = booleanPreferencesKey("auto_activate_enabled")
        val AUTO_DEACTIVATE_ENABLED = booleanPreferencesKey("auto_deactivate_enabled")
        val ACTIVATE_SCRIPT_PATH = stringPreferencesKey("activate_script_path")
        val DEACTIVATE_SCRIPT_PATH = stringPreferencesKey("deactivate_script_path")
        val SELECTED_GAMES = stringSetPreferencesKey("selected_games")
        val COMPANION_ALLOWED = stringSetPreferencesKey("companion_allowed_packages")
        val VPN_PACKAGE_NAME = stringPreferencesKey("vpn_package_name")
        val AUTO_INJECT_UIDS = booleanPreferencesKey("auto_inject_detected_uids")
        val CUSTOM_LABELS = stringSetPreferencesKey("custom_game_labels")
        val USE_ROOT_SHELL = booleanPreferencesKey("use_root_shell")
        val ENABLE_FIREWALL_UID = booleanPreferencesKey("enable_firewall_uid")
        val ENABLE_QOS_QDISC = booleanPreferencesKey("enable_qos_qdisc")
        val ENABLE_SYSCTL = booleanPreferencesKey("enable_sysctl")
        val ENABLE_WIFI_PERF = booleanPreferencesKey("enable_wifi_perf")
        val ENABLE_SCREEN_43 = booleanPreferencesKey("enable_screen_43")
        val SCREEN_SIZE = stringPreferencesKey("screen_size")
        val SCREEN_DENSITY = stringPreferencesKey("screen_density")
        val VPN_UID = stringPreferencesKey("vpn_uid")
        val EXTRA_FIXED_UIDS = stringPreferencesKey("extra_fixed_uids")
        val MINIMIZE_GRACE_SEC = intPreferencesKey("minimize_grace_seconds")
        val DEACTIVATE_SCREEN_OFF = booleanPreferencesKey("deactivate_screen_off")
        val ACTIVATE_SCRIPT = stringPreferencesKey("activate_script")
        val DEACTIVATE_SCRIPT = stringPreferencesKey("deactivate_script")
    }

    val configFlow: Flow<FirewallConfig> = context.netShieldDataStore.data.map { prefs ->
        val defaultSelected = getDefaultSelected()

        val labelEntries = prefs[Keys.CUSTOM_LABELS].orEmpty()
        val labelMap = buildMap {
            labelEntries.forEach { encoded ->
                val idx = encoded.indexOf('|')
                if (idx > 0) {
                    put(encoded.substring(0, idx), encoded.substring(idx + 1))
                }
            }
        }

        val autoActivate = prefs[Keys.AUTO_ACTIVATE_ENABLED] ?: false
        val autoDeactivate = prefs[Keys.AUTO_DEACTIVATE_ENABLED] ?: false
        val masterEnabled = prefs[Keys.SERVICE_MASTER_ENABLED] ?: (autoActivate || autoDeactivate)

        FirewallConfig(
            serviceMasterEnabled = masterEnabled,
            startOnBoot = prefs[Keys.START_ON_BOOT] ?: false,
            autoActivateEnabled = autoActivate,
            autoDeactivateEnabled = autoDeactivate,
            activateScriptPath = prefs[Keys.ACTIVATE_SCRIPT_PATH] ?: "",
            deactivateScriptPath = prefs[Keys.DEACTIVATE_SCRIPT_PATH] ?: "",
            selectedGamePackages = prefs[Keys.SELECTED_GAMES] ?: defaultSelected,
            companionAllowedPackages = prefs[Keys.COMPANION_ALLOWED] ?: emptySet(),
            vpnPackageName = prefs[Keys.VPN_PACKAGE_NAME] ?: "",
            autoInjectDetectedUids = prefs[Keys.AUTO_INJECT_UIDS] ?: true,
            customGameLabels = labelMap,
            useRootShell = prefs[Keys.USE_ROOT_SHELL] ?: true,
            enableFirewallUid = prefs[Keys.ENABLE_FIREWALL_UID] ?: true,
            enableQosQdisc = prefs[Keys.ENABLE_QOS_QDISC] ?: true,
            enableSysctl = prefs[Keys.ENABLE_SYSCTL] ?: true,
            enableWifiPerf = prefs[Keys.ENABLE_WIFI_PERF] ?: true,
            enableScreen43 = prefs[Keys.ENABLE_SCREEN_43] ?: false,
            screenSize = prefs[Keys.SCREEN_SIZE] ?: "2160x2880",
            screenDensity = prefs[Keys.SCREEN_DENSITY] ?: "560",
            vpnUid = prefs[Keys.VPN_UID] ?: "",
            extraFixedUids = prefs[Keys.EXTRA_FIXED_UIDS] ?: "",
            minimizeGraceSeconds = prefs[Keys.MINIMIZE_GRACE_SEC] ?: 2,
            deactivateOnScreenOff = prefs[Keys.DEACTIVATE_SCREEN_OFF] ?: true,
            activateScript = prefs[Keys.ACTIVATE_SCRIPT] ?: DefaultScripts.DEFAULT_ACTIVATE_SCRIPT,
            deactivateScript = prefs[Keys.DEACTIVATE_SCRIPT] ?: DefaultScripts.DEFAULT_DEACTIVATE_SCRIPT
        )
    }

    suspend fun setServiceMasterEnabled(enabled: Boolean) {
        context.netShieldDataStore.edit { it[Keys.SERVICE_MASTER_ENABLED] = enabled }
    }

    suspend fun setStartOnBoot(enabled: Boolean) {
        context.netShieldDataStore.edit { it[Keys.START_ON_BOOT] = enabled }
    }

    suspend fun setAutoActivateEnabled(enabled: Boolean) {
        context.netShieldDataStore.edit { prefs ->
            prefs[Keys.AUTO_ACTIVATE_ENABLED] = enabled
            if (enabled) {
                prefs[Keys.SERVICE_MASTER_ENABLED] = true
            } else if (prefs[Keys.AUTO_DEACTIVATE_ENABLED] != true) {
                prefs[Keys.SERVICE_MASTER_ENABLED] = false
            }
        }
    }

    suspend fun setAutoDeactivateEnabled(enabled: Boolean) {
        context.netShieldDataStore.edit { prefs ->
            prefs[Keys.AUTO_DEACTIVATE_ENABLED] = enabled
            if (enabled) {
                prefs[Keys.SERVICE_MASTER_ENABLED] = true
            } else if (prefs[Keys.AUTO_ACTIVATE_ENABLED] != true) {
                prefs[Keys.SERVICE_MASTER_ENABLED] = false
            }
        }
    }

    suspend fun setActivateScriptPath(path: String) {
        context.netShieldDataStore.edit { it[Keys.ACTIVATE_SCRIPT_PATH] = path.trim() }
    }

    suspend fun setDeactivateScriptPath(path: String) {
        context.netShieldDataStore.edit { it[Keys.DEACTIVATE_SCRIPT_PATH] = path.trim() }
    }

    suspend fun toggleGameSelection(packageName: String): Boolean {
        var added = false
        context.netShieldDataStore.edit { prefs ->
            val current = (prefs[Keys.SELECTED_GAMES] ?: getDefaultSelected()).toMutableSet()
            if (current.add(packageName)) {
                added = true
            } else {
                current.remove(packageName)
                added = false
            }
            prefs[Keys.SELECTED_GAMES] = current
        }
        return added
    }

    suspend fun addGamePackage(packageName: String, label: String) {
        val cleanPkg = packageName.trim()
        val cleanLabel = label.trim().ifEmpty { cleanPkg }
        if (cleanPkg.isEmpty()) return
        context.netShieldDataStore.edit { prefs ->
            val current = (prefs[Keys.SELECTED_GAMES] ?: getDefaultSelected()).toMutableSet()
            current.add(cleanPkg)
            prefs[Keys.SELECTED_GAMES] = current

            val labels = prefs[Keys.CUSTOM_LABELS].orEmpty()
                .filterNot { it.startsWith("$cleanPkg|") }
                .toMutableSet()
            labels.add("$cleanPkg|$cleanLabel")
            prefs[Keys.CUSTOM_LABELS] = labels
        }
    }

    suspend fun toggleCompanionAllowed(packageName: String): Boolean {
        var added = false
        context.netShieldDataStore.edit { prefs ->
            val current = prefs[Keys.COMPANION_ALLOWED].orEmpty().toMutableSet()
            if (current.add(packageName)) {
                added = true
            } else {
                current.remove(packageName)
                added = false
            }
            prefs[Keys.COMPANION_ALLOWED] = current
        }
        return added
    }

    suspend fun toggleVpnApp(packageName: String, detectedUid: Int?): Boolean {
        var selectedAsVpn = false
        context.netShieldDataStore.edit { prefs ->
            val currentVpn = prefs[Keys.VPN_PACKAGE_NAME] ?: ""
            if (currentVpn == packageName) {
                prefs[Keys.VPN_PACKAGE_NAME] = ""
                prefs[Keys.VPN_UID] = ""
                selectedAsVpn = false
            } else {
                prefs[Keys.VPN_PACKAGE_NAME] = packageName
                if (detectedUid != null) {
                    prefs[Keys.VPN_UID] = detectedUid.toString()
                }
                selectedAsVpn = true
            }
        }
        return selectedAsVpn
    }

    suspend fun applyCodAndPubgPresets() {
        context.netShieldDataStore.edit { prefs ->
            val current = (prefs[Keys.SELECTED_GAMES] ?: emptySet()).toMutableSet()
            current.add("com.activision.callofduty.shooter")
            current.add("com.garena.game.codm")
            current.add("com.tencent.ig")
            current.add("com.pubg.krmobile")
            prefs[Keys.SELECTED_GAMES] = current
        }
    }

    suspend fun updateScriptOptions(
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
        context.netShieldDataStore.edit { prefs ->
            useRootShell?.let { prefs[Keys.USE_ROOT_SHELL] = it }
            autoInjectDetectedUids?.let { prefs[Keys.AUTO_INJECT_UIDS] = it }
            enableFirewallUid?.let { prefs[Keys.ENABLE_FIREWALL_UID] = it }
            enableQosQdisc?.let { prefs[Keys.ENABLE_QOS_QDISC] = it }
            enableSysctl?.let { prefs[Keys.ENABLE_SYSCTL] = it }
            enableWifiPerf?.let { prefs[Keys.ENABLE_WIFI_PERF] = it }
            enableScreen43?.let { prefs[Keys.ENABLE_SCREEN_43] = it }
            screenSize?.let { prefs[Keys.SCREEN_SIZE] = it.trim() }
            screenDensity?.let { prefs[Keys.SCREEN_DENSITY] = it.trim() }
            vpnUid?.let { prefs[Keys.VPN_UID] = it.trim() }
            extraFixedUids?.let { prefs[Keys.EXTRA_FIXED_UIDS] = it.trim() }
            minimizeGraceSeconds?.let { prefs[Keys.MINIMIZE_GRACE_SEC] = it.coerceIn(0, 15) }
            deactivateOnScreenOff?.let { prefs[Keys.DEACTIVATE_SCREEN_OFF] = it }
        }
    }

    suspend fun saveScripts(activateScript: String, deactivateScript: String) {
        context.netShieldDataStore.edit { prefs ->
            prefs[Keys.ACTIVATE_SCRIPT] = activateScript
            prefs[Keys.DEACTIVATE_SCRIPT] = deactivateScript
        }
    }

    suspend fun resolveAppUid(packageName: String, allowRootFallback: Boolean = true): Int? =
        withContext(Dispatchers.IO) {
            val fromPm = runCatching {
                context.packageManager.getApplicationInfo(packageName, 0).uid
            }.getOrNull()
            if (fromPm != null) return@withContext fromPm

            if (allowRootFallback) {
                ShellScriptExecutor.resolveUidViaRoot(packageName)
            } else {
                null
            }
        }

    suspend fun loadLaunchableApps(config: FirewallConfig): List<GameAppInfo> =
        withContext(Dispatchers.IO) {
            val pm = context.packageManager
            val installedMap = linkedMapOf<String, GameAppInfo>()
            val presetMap = KnownGamePresets.presets.associateBy { it.packageName }

            fun isGameApp(pkg: String, label: String, appInfo: ApplicationInfo?): Boolean {
                val isCategoryGame = if (appInfo != null) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        appInfo.category == ApplicationInfo.CATEGORY_GAME
                    } else {
                        @Suppress("DEPRECATION")
                        (appInfo.flags and ApplicationInfo.FLAG_IS_GAME) != 0
                    }
                } else false
                val matchesKeyword = KnownGamePresets.knownGameKeywords.any { kw ->
                    pkg.contains(kw, ignoreCase = true) || label.contains(kw, ignoreCase = true)
                }
                return isCategoryGame || matchesKeyword || presetMap.containsKey(pkg)
            }

            fun isBackgroundSystemService(appInfo: ApplicationInfo?, hasLauncherIcon: Boolean): Boolean {
                if (hasLauncherIcon || appInfo == null) return false
                val isSys = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                val isUpdatedSys = (appInfo.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
                return isSys && !isUpdatedSys
            }

            fun putInstalledApp(
                pkg: String,
                appInfo: ApplicationInfo,
                preferredLabel: String? = null,
                hasLauncherIcon: Boolean = false
            ) {
                if (pkg == context.packageName) return
                if (installedMap.containsKey(pkg)) return
                val label = preferredLabel?.takeIf { it.isNotBlank() }
                    ?: runCatching { pm.getApplicationLabel(appInfo).toString() }
                        .getOrNull()?.takeIf { it.isNotBlank() }
                    ?: presetMap[pkg]?.displayName
                    ?: config.customGameLabels[pkg]
                    ?: pkg

                installedMap[pkg] = GameAppInfo(
                    packageName = pkg,
                    label = label,
                    uid = appInfo.uid,
                    isGame = isGameApp(pkg, label, appInfo),
                    isInstalled = true,
                    isPreset = presetMap.containsKey(pkg),
                    isSelectedForAutomation = pkg in config.selectedGamePackages,
                    isCompanionAllowed = pkg in config.companionAllowedPackages,
                    isVpnApp = pkg == config.vpnPackageName,
                    isSystemApp = isBackgroundSystemService(appInfo, hasLauncherIcon)
                )
            }

            // 1. Standard & Leanback launchable apps (every app/game in the device app drawer)
            val launcherIntents = listOf(
                Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),
                Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER)
            )
            for (intent in launcherIntents) {
                val resolved = runCatching {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        pm.queryIntentActivities(
                            intent,
                            PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_ALL.toLong())
                        )
                    } else {
                        @Suppress("DEPRECATION")
                        pm.queryIntentActivities(intent, PackageManager.MATCH_ALL)
                    }
                }.getOrDefault(emptyList())

                for (ri in resolved) {
                    val pkg = ri.activityInfo?.packageName ?: continue
                    val appInfo = ri.activityInfo?.applicationInfo ?: continue
                    val label = runCatching { ri.loadLabel(pm)?.toString() }.getOrNull()
                    putInstalledApp(pkg, appInfo, label, hasLauncherIcon = true)
                }
            }

            // 2. Installed VPN apps (via VpnService query)
            val vpnServices = runCatching {
                val vpnIntent = Intent("android.net.VpnService")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.queryIntentServices(
                        vpnIntent,
                        PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_ALL.toLong())
                    )
                } else {
                    @Suppress("DEPRECATION")
                    pm.queryIntentServices(vpnIntent, PackageManager.MATCH_ALL)
                }
            }.getOrDefault(emptyList())
            for (ri in vpnServices) {
                val pkg = ri.serviceInfo?.packageName ?: continue
                val appInfo = ri.serviceInfo?.applicationInfo ?: continue
                putInstalledApp(pkg, appInfo, hasLauncherIcon = true)
            }

            // 3. All other visible installed applications from PackageManager
            val visibleApps = runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.getInstalledApplications(PackageManager.ApplicationInfoFlags.of(0L))
                } else {
                    @Suppress("DEPRECATION")
                    pm.getInstalledApplications(0)
                }
            }.getOrDefault(emptyList())
            for (appInfo in visibleApps) {
                val hasLaunch = pm.getLaunchIntentForPackage(appInfo.packageName) != null
                putInstalledApp(appInfo.packageName, appInfo, hasLauncherIcon = hasLaunch)
            }

            // 4. Root fallback: catch any third-party apps hidden by OEM restrictions
            val rootUidMap = if (config.useRootShell) {
                ShellScriptExecutor.readAllPackageUidsViaRoot()
            } else {
                emptyMap()
            }
            if (config.useRootShell && rootUidMap.isNotEmpty()) {
                val thirdPartyPkgs = ShellScriptExecutor.listThirdPartyPackagesViaRoot()
                for (pkg in thirdPartyPkgs) {
                    if (pkg == context.packageName || installedMap.containsKey(pkg)) continue
                    val appInfo = runCatching { pm.getApplicationInfo(pkg, 0) }.getOrNull()
                    if (appInfo != null) {
                        putInstalledApp(pkg, appInfo)
                    } else {
                        val label = presetMap[pkg]?.displayName
                            ?: config.customGameLabels[pkg]
                            ?: pkg.substringAfterLast('.').replaceFirstChar { it.uppercase() }
                        installedMap[pkg] = GameAppInfo(
                            packageName = pkg,
                            label = label,
                            uid = rootUidMap[pkg],
                            isGame = isGameApp(pkg, label, null),
                            isInstalled = true,
                            isPreset = presetMap.containsKey(pkg),
                            isSelectedForAutomation = pkg in config.selectedGamePackages,
                            isCompanionAllowed = pkg in config.companionAllowedPackages,
                            isVpnApp = pkg == config.vpnPackageName,
                            isSystemApp = false
                        )
                    }
                }
            }

            // 5. Keep any user-selected or custom-added packages visible even if currently uninstalled
            val keptPackages = (config.selectedGamePackages +
                config.companionAllowedPackages +
                config.customGameLabels.keys +
                listOfNotNull(config.vpnPackageName.takeIf { it.isNotBlank() })).toSet()

            for (pkg in keptPackages) {
                if (installedMap.containsKey(pkg)) continue
                val directInfo = runCatching { pm.getApplicationInfo(pkg, 0) }.getOrNull()
                if (directInfo != null) {
                    putInstalledApp(pkg, directInfo)
                } else {
                    val rootUid = rootUidMap[pkg]
                    val label = config.customGameLabels[pkg]
                        ?: presetMap[pkg]?.displayName
                        ?: pkg
                    installedMap[pkg] = GameAppInfo(
                        packageName = pkg,
                        label = label,
                        uid = rootUid,
                        isGame = isGameApp(pkg, label, null),
                        isInstalled = rootUid != null,
                        isPreset = presetMap.containsKey(pkg),
                        isSelectedForAutomation = pkg in config.selectedGamePackages,
                        isCompanionAllowed = pkg in config.companionAllowedPackages,
                        isVpnApp = pkg == config.vpnPackageName,
                        isSystemApp = false
                    )
                }
            }

            installedMap.values.sortedWith(
                compareByDescending<GameAppInfo> { it.isSelectedForAutomation }
                    .thenByDescending { it.isVpnApp }
                    .thenByDescending { it.isCompanionAllowed }
                    .thenByDescending { it.isInstalled }
                    .thenByDescending { !it.isSystemApp }
                    .thenByDescending { it.isGame }
                    .thenBy { it.label.lowercase() }
            )
        }

    fun resolveAppLabel(packageName: String, config: FirewallConfig): String {
        config.customGameLabels[packageName]?.let { return it }
        KnownGamePresets.presets.firstOrNull { it.packageName == packageName }?.let {
            return it.displayName
        }
        return runCatching {
            val info = context.packageManager.getApplicationInfo(packageName, 0)
            context.packageManager.getApplicationLabel(info).toString()
        }.getOrDefault(packageName)
    }

    fun loadAppIcon(packageName: String): Drawable? = runCatching {
        context.packageManager.getApplicationIcon(packageName)
    }.getOrNull()

    private fun getDefaultSelected(): Set<String> = KnownGamePresets.presets
        .filter { it.defaultSelected }
        .map { it.packageName }
        .filter { pkg ->
            runCatching { context.packageManager.getApplicationInfo(pkg, 0) }.isSuccess
        }
        .toSet()
}
