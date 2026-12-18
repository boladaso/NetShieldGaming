package com.example.firewall

import android.content.Context
import com.example.data.FirewallConfig
import com.example.data.LogLevel
import com.example.data.RootCheckResult
import com.example.data.ScriptExecutionResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.util.concurrent.TimeUnit

data class LegacyFileEntry(
    val name: String,
    val fullPath: String,
    val isDirectory: Boolean,
    val sizeBytes: Long? = null
)

/**
 * Executes the user's real shell scripts directly via ProcessBuilder ("su" or "sh").
 * - Automatically detects real UIDs for the active game, VPN app, and allowed companion apps
 *   so the user never has to manually look up or type UID numbers.
 * - Reads and executes external `.sh` files chosen via the Legacy File Browser directly from disk,
 *   optionally injecting the auto-detected UIDs in-memory (without modifying the original file).
 */
object ShellScriptExecutor {

    private val executionMutex = Mutex()

    suspend fun checkRootAccess(): RootCheckResult = withContext(Dispatchers.IO) {
        try {
            val process = ProcessBuilder("su", "-c", "id")
                .redirectErrorStream(true)
                .start()
            val finished = process.waitFor(5, TimeUnit.SECONDS)
            if (!finished) {
                process.destroyForcibly()
                return@withContext RootCheckResult(
                    checked = true,
                    isAvailable = false,
                    details = "Timeout ao aguardar resposta do su"
                )
            }
            val output = BufferedReader(InputStreamReader(process.inputStream))
                .use { it.readText().trim() }
            val ok = process.exitValue() == 0 && output.contains("uid=0")
            RootCheckResult(
                checked = true,
                isAvailable = ok,
                details = if (ok) output else output.ifBlank { "Exit code ${process.exitValue()}" }
            )
        } catch (e: Exception) {
            RootCheckResult(
                checked = true,
                isAvailable = false,
                details = e.message ?: "Binário su não encontrado neste dispositivo"
            )
        }
    }

    /**
     * Reads `/data/system/packages.list` in a single fast `su` call to map packageName -> uid
     * for apps not exposed via standard launcher queries.
     */
    suspend fun readAllPackageUidsViaRoot(): Map<String, Int> = withContext(Dispatchers.IO) {
        runCatching {
            val process = ProcessBuilder("su", "-c", "awk '{print \$1, \$2}' /data/system/packages.list 2>/dev/null")
                .start()
            val finished = process.waitFor(4, TimeUnit.SECONDS)
            if (!finished) {
                process.destroyForcibly()
                return@runCatching emptyMap()
            }
            if (process.exitValue() != 0) return@runCatching emptyMap()
            val map = HashMap<String, Int>(256)
            BufferedReader(InputStreamReader(process.inputStream)).use { reader ->
                reader.forEachLine { line ->
                    val parts = line.trim().split(' ')
                    if (parts.size >= 2) {
                        val uid = parts[1].toIntOrNull()
                        if (uid != null) map[parts[0]] = uid
                    }
                }
            }
            map
        }.getOrDefault(emptyMap())
    }

    suspend fun resolveUidViaRoot(packageName: String): Int? = withContext(Dispatchers.IO) {
        if (packageName.isBlank()) return@withContext null
        runCatching {
            val safePkg = packageName.replace("'", "")
            val process = ProcessBuilder(
                "su",
                "-c",
                "awk -v p='$safePkg' '\$1==p {print \$2; exit}' /data/system/packages.list 2>/dev/null"
            ).start()
            val finished = process.waitFor(3, TimeUnit.SECONDS)
            if (!finished) {
                process.destroyForcibly()
                return@runCatching null
            }
            BufferedReader(InputStreamReader(process.inputStream))
                .use { it.readText().trim().toIntOrNull() }
        }.getOrNull()
    }

    /**
     * Lists all third-party (user-installed) packages via `su -c pm list packages -3`
     * so installed games/apps are never missed even on restrictive OEMs.
     */
    suspend fun listThirdPartyPackagesViaRoot(): Set<String> = withContext(Dispatchers.IO) {
        runCatching {
            val process = ProcessBuilder("su", "-c", "pm list packages -3 2>/dev/null").start()
            val finished = process.waitFor(4, TimeUnit.SECONDS)
            if (!finished) {
                process.destroyForcibly()
                return@runCatching emptySet()
            }
            if (process.exitValue() != 0) return@runCatching emptySet()
            val result = LinkedHashSet<String>()
            BufferedReader(InputStreamReader(process.inputStream)).use { reader ->
                reader.forEachLine { line ->
                    val trimmed = line.trim()
                    if (trimmed.startsWith("package:")) {
                        val pkg = trimmed.removePrefix("package:").trim()
                        if (pkg.isNotEmpty()) result.add(pkg)
                    }
                }
            }
            result
        }.getOrDefault(emptySet())
    }

    /**
     * Grants `GET_USAGE_STATS` via `appops set` when Root is available, resolving OEM
     * settings glitches where the UI toggle appears enabled while AppOps stays MODE_DEFAULT.
     */
    suspend fun grantUsageStatsViaRoot(packageName: String): Boolean = withContext(Dispatchers.IO) {
        if (packageName.isBlank()) return@withContext false
        runCatching {
            val safePkg = packageName.replace(Regex("[^a-zA-Z0-9._]"), "")
            val process = ProcessBuilder(
                "su",
                "-c",
                "appops set $safePkg GET_USAGE_STATS allow 2>/dev/null"
            ).start()
            val finished = process.waitFor(4, TimeUnit.SECONDS)
            if (!finished) {
                process.destroyForcibly()
                return@runCatching false
            }
            process.exitValue() == 0
        }.getOrDefault(false)
    }

    /**
     * Reads the current real foreground package directly via `dumpsys activity` / `dumpsys window`
     * when Root is enabled, serving as a 100% reliable fallback when OEM ROMs restrict UsageEvents.
     */
    suspend fun getForegroundPackageViaRoot(): String? = withContext(Dispatchers.IO) {
        runCatching {
            val cmd = "dumpsys activity activities 2>/dev/null | grep -m1 -E 'topResumedActivity=|mResumedActivity:' || " +
                "dumpsys window 2>/dev/null | grep -m1 -E 'mCurrentFocus|mFocusedApp'"
            val process = ProcessBuilder("su", "-c", cmd).start()
            val finished = process.waitFor(2, TimeUnit.SECONDS)
            if (!finished) {
                process.destroyForcibly()
                return@runCatching null
            }
            val output = BufferedReader(InputStreamReader(process.inputStream)).use { it.readText() }
            val match = Regex("""\s([a-zA-Z0-9_]+(?:\.[a-zA-Z0-9_]+)+)/""").find(output)
            match?.groupValues?.getOrNull(1)
        }.getOrNull()
    }

    suspend fun listDirectoryEntries(
        directoryPath: String,
        allowRootFallback: Boolean = true
    ): List<LegacyFileEntry> = withContext(Dispatchers.IO) {
        val cleanDir = directoryPath.trimEnd('/').ifEmpty { "/" }
        val dirFile = File(cleanDir)

        val directList = runCatching { dirFile.listFiles() }.getOrNull()
        if (directList != null && directList.isNotEmpty()) {
            return@withContext directList
                .filter { !it.name.startsWith(".") }
                .map { f ->
                    LegacyFileEntry(
                        name = f.name,
                        fullPath = f.absolutePath,
                        isDirectory = f.isDirectory,
                        sizeBytes = if (f.isFile) f.length() else null
                    )
                }
                .sortedWith(
                    compareByDescending<LegacyFileEntry> { it.isDirectory }
                        .thenByDescending { it.name.endsWith(".sh", ignoreCase = true) }
                        .thenBy { it.name.lowercase() }
                )
        }

        if (!allowRootFallback) return@withContext emptyList()

        runCatching {
            val escaped = cleanDir.replace("'", "'\\''")
            val process = ProcessBuilder("su", "-c", "ls -1Ap '$escaped' 2>/dev/null")
                .redirectErrorStream(false)
                .start()
            val finished = process.waitFor(5, TimeUnit.SECONDS)
            if (!finished) {
                process.destroyForcibly()
                return@runCatching emptyList()
            }
            val lines = BufferedReader(InputStreamReader(process.inputStream))
                .use { it.readLines() }

            lines
                .map { it.trim() }
                .filter { it.isNotEmpty() && !it.startsWith(".") }
                .map { rawName ->
                    val isDir = rawName.endsWith("/")
                    val name = rawName.removeSuffix("/")
                    val full = if (cleanDir == "/") "/$name" else "$cleanDir/$name"
                    LegacyFileEntry(
                        name = name,
                        fullPath = full,
                        isDirectory = isDir,
                        sizeBytes = null
                    )
                }
                .sortedWith(
                    compareByDescending<LegacyFileEntry> { it.isDirectory }
                        .thenByDescending { it.name.endsWith(".sh", ignoreCase = true) }
                        .thenBy { it.name.lowercase() }
                )
        }.getOrDefault(emptyList())
    }

    suspend fun readScriptFileContent(
        filePath: String,
        allowRootFallback: Boolean = true
    ): String? = withContext(Dispatchers.IO) {
        val file = File(filePath)
        val direct = runCatching {
            if (file.exists() && file.canRead()) file.readText() else null
        }.getOrNull()
        if (direct != null) return@withContext direct

        if (!allowRootFallback) return@withContext null

        runCatching {
            val escaped = filePath.replace("'", "'\\''")
            val process = ProcessBuilder("su", "-c", "cat '$escaped'")
                .start()
            val finished = process.waitFor(5, TimeUnit.SECONDS)
            if (!finished) {
                process.destroyForcibly()
                return@runCatching null
            }
            if (process.exitValue() == 0) {
                BufferedReader(InputStreamReader(process.inputStream)).use { it.readText() }
            } else {
                null
            }
        }.getOrNull()
    }

    suspend fun executeActivate(
        context: Context,
        config: FirewallConfig,
        gamePackage: String?,
        gameLabel: String,
        isManual: Boolean
    ): ScriptExecutionResult = executionMutex.withLock {
        val gameUid = resolveUidSmart(context, gamePackage, config.useRootShell)
        val resolvedVpnUid = resolveVpnUidSmart(context, config)
        val companionUidsList = config.companionAllowedPackages
            .mapNotNull { resolveUidSmart(context, it, config.useRootShell)?.toString() }
        val companionUids = companionUidsList.joinToString(" ")

        val externalPath = config.activateScriptPath.trim()
        val rawScript = if (externalPath.isNotEmpty()) {
            val diskContent = readScriptFileContent(externalPath, allowRootFallback = config.useRootShell)
            if (diskContent == null) {
                val err = "Arquivo de ativação não encontrado ou sem permissão: $externalPath"
                FirewallStateHolder.log(LogLevel.ERROR, "ATIVAR", err)
                FirewallStateHolder.updateState {
                    it.copy(
                        isExecuting = false,
                        lastExitCode = 127,
                        lastErrorOutput = err,
                        lastActionTimestamp = FirewallStateHolder.currentTimeLabel()
                    )
                }
                return@withLock ScriptExecutionResult(false, 127, "", err, 0L)
            }
            diskContent
        } else {
            config.activateScript
        }

        val withUids = if (config.autoInjectDetectedUids) {
            applyAutoDetectedUidsInMemory(
                script = rawScript,
                activeGamePkg = gamePackage,
                activeGameUid = gameUid,
                vpnUid = resolvedVpnUid,
                firstCompanionUid = companionUidsList.firstOrNull()
            )
        } else {
            rawScript
        }
        val finalScript = applyModuleTogglesInMemory(
            script = withUids,
            config = config,
            isActivate = true
        )

        val sourceLabel = if (externalPath.isNotEmpty()) File(externalPath).name else "script interno"
        FirewallStateHolder.updateState { it.copy(isExecuting = true) }
        FirewallStateHolder.log(
            LogLevel.INFO,
            "EXEC",
            "ATIVAR ($sourceLabel) → $gameLabel [UID=${gameUid ?: "auto"}]" +
                (resolvedVpnUid.takeIf { it.isNotBlank() }?.let { " • VPN=$it" } ?: "") +
                (companionUids.takeIf { it.isNotBlank() }?.let { " • Extras=$it" } ?: "") +
                (if (!config.enableScreen43) " • Tela 4:3 OFF" else " • Tela ${config.screenSize}")
        )

        val result = runRawScript(
            rawScript = finalScript,
            useRootShell = config.useRootShell,
            envVars = buildEnvMap(config, gamePackage, gameUid, resolvedVpnUid, companionUids)
        )

        logResultLines("ATIVAR", result)

        val timeNow = FirewallStateHolder.currentTimeLabel()
        FirewallStateHolder.updateState { state ->
            state.copy(
                isExecuting = false,
                isScriptActive = result.success,
                activeGamePackage = if (result.success) gamePackage else state.activeGamePackage,
                activeGameLabel = if (result.success) gameLabel else state.activeGameLabel,
                activeGameUid = if (result.success) gameUid else state.activeGameUid,
                lastExitCode = result.exitCode,
                lastDurationMs = result.durationMs,
                lastAuditOutput = result.stdout,
                lastErrorOutput = result.stderr,
                lastActionTimestamp = timeNow,
                isManualOverride = if (result.success) isManual else false
            )
        }
        result
    }

    suspend fun executeDeactivate(
        context: Context,
        config: FirewallConfig,
        gamePackage: String?,
        gameLabel: String?
    ): ScriptExecutionResult = executionMutex.withLock {
        val gameUid = resolveUidSmart(context, gamePackage, config.useRootShell)
        val resolvedVpnUid = resolveVpnUidSmart(context, config)
        val companionUidsList = config.companionAllowedPackages
            .mapNotNull { resolveUidSmart(context, it, config.useRootShell)?.toString() }
        val companionUids = companionUidsList.joinToString(" ")

        val externalPath = config.deactivateScriptPath.trim()
        val rawScript = if (externalPath.isNotEmpty()) {
            val diskContent = readScriptFileContent(externalPath, allowRootFallback = config.useRootShell)
            if (diskContent == null) {
                val err = "Arquivo de desativação não encontrado ou sem permissão: $externalPath"
                FirewallStateHolder.log(LogLevel.ERROR, "REVERTER", err)
                FirewallStateHolder.updateState {
                    it.copy(
                        isExecuting = false,
                        lastExitCode = 127,
                        lastErrorOutput = err,
                        lastActionTimestamp = FirewallStateHolder.currentTimeLabel()
                    )
                }
                return@withLock ScriptExecutionResult(false, 127, "", err, 0L)
            }
            diskContent
        } else {
            config.deactivateScript
        }

        val withUids = if (config.autoInjectDetectedUids) {
            applyAutoDetectedUidsInMemory(
                script = rawScript,
                activeGamePkg = gamePackage,
                activeGameUid = gameUid,
                vpnUid = resolvedVpnUid,
                firstCompanionUid = companionUidsList.firstOrNull()
            )
        } else {
            rawScript
        }
        val finalScript = applyModuleTogglesInMemory(
            script = withUids,
            config = config,
            isActivate = false
        )

        val sourceLabel = if (externalPath.isNotEmpty()) File(externalPath).name else "script interno"
        FirewallStateHolder.updateState { it.copy(isExecuting = true) }
        FirewallStateHolder.log(
            LogLevel.INFO,
            "EXEC",
            "REVERSÃO ($sourceLabel)" +
                (gameLabel?.let { " → $it [UID=${gameUid ?: "auto"}]" } ?: "")
        )

        val result = runRawScript(
            rawScript = finalScript,
            useRootShell = config.useRootShell,
            envVars = buildEnvMap(config, gamePackage, gameUid, resolvedVpnUid, companionUids)
        )

        logResultLines("REVERTER", result)

        val timeNow = FirewallStateHolder.currentTimeLabel()
        FirewallStateHolder.updateState { state ->
            state.copy(
                isExecuting = false,
                isScriptActive = if (result.success) false else state.isScriptActive,
                activeGamePackage = if (result.success) null else state.activeGamePackage,
                activeGameLabel = if (result.success) null else state.activeGameLabel,
                activeGameUid = if (result.success) null else state.activeGameUid,
                lastExitCode = result.exitCode,
                lastDurationMs = result.durationMs,
                lastAuditOutput = result.stdout,
                lastErrorOutput = result.stderr,
                lastActionTimestamp = timeNow,
                isManualOverride = false
            )
        }
        result
    }

    /**
     * Controls ONLY the optional Tela 4:3 (`wm size` / `wm density`) lines in-memory
     * (without touching the original `.sh` file on disk or altering any other user commands).
     * Uses POSIX no-op `:` so conditionals/loops never break shell syntax.
     */
    private fun applyModuleTogglesInMemory(
        script: String,
        config: FirewallConfig,
        isActivate: Boolean
    ): String {
        var out = script

        if (!config.enableScreen43) {
            out = Regex("""(?m)^(\s*)wm\s+(?:size|density)\s+\S+.*$""").replace(out) { m ->
                "${m.groupValues[1]}: # [NetShield: Tela 4:3 desativada]"
            }
            if (isActivate) {
                out = Regex("""(?m)^(\s*)echo\s+"Tela\s*\|.*4:3.*"$""").replace(out) { m ->
                    """${m.groupValues[1]}echo "Tela | Original (Tela 4:3 desativada no app)""""
                }
            } else {
                out = out.replace("Tela: resetada", "Tela: mantida (4:3 OFF)")
            }
        } else if (isActivate) {
            val desiredSize = config.screenSize.trim()
            val desiredDensity = config.screenDensity.trim()
            if (desiredSize.matches(Regex("""^\d+x\d+$"""))) {
                out = Regex("""(?m)^(\s*wm\s+size\s+)\d+x\d+(.*)$""").replace(out) { m ->
                    "${m.groupValues[1]}$desiredSize${m.groupValues[2]}"
                }
            }
            if (desiredDensity.matches(Regex("""^\d+$"""))) {
                out = Regex("""(?m)^(\s*wm\s+density\s+)\d+(.*)$""").replace(out) { m ->
                    "${m.groupValues[1]}$desiredDensity${m.groupValues[2]}"
                }
            }
        }

        return out
    }

    /**
     * Automatically replaces hardcoded UID_COD / UID_VPN / UID_GGM and game-mode package
     * in-memory right before execution (never alters the user's file on disk), so their
     * existing `.sh` works seamlessly for COD Mobile, PUBG Mobile, or ANY app they selected!
     */
    private fun applyAutoDetectedUidsInMemory(
        script: String,
        activeGamePkg: String?,
        activeGameUid: Int?,
        vpnUid: String,
        firstCompanionUid: String?
    ): String {
        var out = script
        if (activeGameUid != null) {
            out = Regex("""(?m)^(\s*UID_COD=)["']?[0-9]+["']?\s*$""").replace(out) { m ->
                "${m.groupValues[1]}\"$activeGameUid\""
            }
        }
        if (vpnUid.isNotBlank()) {
            out = Regex("""(?m)^(\s*UID_VPN=)["']?[0-9]+["']?\s*$""").replace(out) { m ->
                "${m.groupValues[1]}\"$vpnUid\""
            }
        }
        if (!firstCompanionUid.isNullOrBlank()) {
            out = Regex("""(?m)^(\s*UID_GGM=)["']?[0-9]+["']?\s*$""").replace(out) { m ->
                "${m.groupValues[1]}\"$firstCompanionUid\""
            }
        }
        if (!activeGamePkg.isNullOrBlank()) {
            out = Regex("""(cmd\s+game\s+mode\s+(?:performance|standard)\s+)com\.activision\.callofduty\.shooter""").replace(out) { m ->
                "${m.groupValues[1]}$activeGamePkg"
            }
        }
        return out
    }

    private suspend fun runRawScript(
        rawScript: String,
        useRootShell: Boolean,
        envVars: Map<String, String>
    ): ScriptExecutionResult = withContext(Dispatchers.IO) {
        val startMs = System.currentTimeMillis()
        val scriptBody = unwrapSuHeredocIfNeeded(rawScript, useRootShell)

        val fullPayload = buildString {
            envVars.forEach { (k, v) ->
                val safeVal = v.replace("'", "'\\''")
                append("export ").append(k).append("='").append(safeVal).append("'\n")
            }
            append(scriptBody)
            if (!scriptBody.endsWith("\n")) append("\n")
            append("exit\n")
        }

        try {
            val command = if (useRootShell) listOf("su") else listOf("sh")
            val process = ProcessBuilder(command).start()

            OutputStreamWriter(process.outputStream).use { writer ->
                writer.write(fullPayload)
                writer.flush()
            }

            val stdoutBuilder = StringBuilder()
            val stderrBuilder = StringBuilder()

            val outThread = Thread {
                BufferedReader(InputStreamReader(process.inputStream)).use { reader ->
                    reader.forEachLine { line -> stdoutBuilder.appendLine(line) }
                }
            }
            val errThread = Thread {
                BufferedReader(InputStreamReader(process.errorStream)).use { reader ->
                    reader.forEachLine { line -> stderrBuilder.appendLine(line) }
                }
            }
            outThread.start()
            errThread.start()

            val finished = process.waitFor(30, TimeUnit.SECONDS)
            if (!finished) {
                process.destroyForcibly()
            }
            outThread.join(2000)
            errThread.join(2000)

            val duration = System.currentTimeMillis() - startMs
            val exitCode = if (finished) process.exitValue() else -124
            val stdout = stdoutBuilder.toString().trim()
            val stderr = if (!finished) {
                (stderrBuilder.toString().trim() + "\nTimeout após 30s").trim()
            } else {
                stderrBuilder.toString().trim()
            }

            ScriptExecutionResult(
                success = finished && exitCode == 0,
                exitCode = exitCode,
                stdout = stdout,
                stderr = stderr,
                durationMs = duration
            )
        } catch (e: Exception) {
            val duration = System.currentTimeMillis() - startMs
            ScriptExecutionResult(
                success = false,
                exitCode = -1,
                stdout = "",
                stderr = e.message ?: "Erro ao iniciar processo shell",
                durationMs = duration
            )
        }
    }

    private fun unwrapSuHeredocIfNeeded(raw: String, useRootShell: Boolean): String {
        if (!useRootShell) return raw
        val normalized = raw.replace("\r\n", "\n").trim()
        val lines = normalized.lines()
        if (lines.size < 2) return normalized

        val firstLine = lines.first().trim()
        val heredocRegex = Regex("""^su\s+-c\s+['"]?sh(\s+-s)?['"]?\s*<<\s*['"]?([A-Za-z0-9_]+)['"]?\s*$""")
        val match = heredocRegex.matchEntire(firstLine) ?: return normalized
        val delimiter = match.groupValues[2]

        val lastLine = lines.last().trim()
        return if (lastLine == delimiter) {
            lines.subList(1, lines.size - 1).joinToString("\n")
        } else {
            lines.drop(1).joinToString("\n")
        }
    }

    private fun buildEnvMap(
        config: FirewallConfig,
        gamePackage: String?,
        gameUid: Int?,
        resolvedVpnUid: String,
        companionUids: String
    ): Map<String, String> = mapOf(
        "GAME_PKG" to (gamePackage ?: ""),
        "GAME_UID" to (gameUid?.toString() ?: ""),
        "VPN_PKG" to config.vpnPackageName.trim(),
        "VPN_UID" to resolvedVpnUid,
        "EXTRA_UIDS" to companionUids,
        "MANUAL_EXTRA_UIDS" to config.extraFixedUids.trim(),
        "ENABLE_FIREWALL_UID" to if (config.enableFirewallUid) "1" else "0",
        "ENABLE_QOS_QDISC" to if (config.enableQosQdisc) "1" else "0",
        "ENABLE_SYSCTL" to if (config.enableSysctl) "1" else "0",
        "ENABLE_WIFI_PERF" to if (config.enableWifiPerf) "1" else "0",
        "ENABLE_SCREEN_4_3" to if (config.enableScreen43) "1" else "0",
        "SCREEN_SIZE" to config.screenSize.trim().ifBlank { "2160x2880" },
        "SCREEN_DENSITY" to config.screenDensity.trim().ifBlank { "560" }
    )

    private suspend fun resolveVpnUidSmart(context: Context, config: FirewallConfig): String {
        if (config.vpnPackageName.isNotBlank()) {
            resolveUidSmart(context, config.vpnPackageName, config.useRootShell)?.let {
                return it.toString()
            }
        }
        return config.vpnUid.trim()
    }

    private suspend fun resolveUidSmart(
        context: Context,
        packageName: String?,
        allowRootFallback: Boolean
    ): Int? {
        if (packageName.isNullOrBlank()) return null
        val fromPm = runCatching {
            context.packageManager.getApplicationInfo(packageName, 0).uid
        }.getOrNull()
        if (fromPm != null) return fromPm
        return if (allowRootFallback) resolveUidViaRoot(packageName) else null
    }

    private fun logResultLines(tag: String, result: ScriptExecutionResult) {
        if (result.stdout.isNotBlank()) {
            result.stdout.lines().forEach { line ->
                if (line.isNotBlank()) {
                    FirewallStateHolder.log(
                        if (result.success) LogLevel.SUCCESS else LogLevel.INFO,
                        tag,
                        line
                    )
                }
            }
        }
        if (result.stderr.isNotBlank()) {
            result.stderr.lines().forEach { line ->
                if (line.isNotBlank()) {
                    FirewallStateHolder.log(LogLevel.ERROR, "$tag:ERR", line)
                }
            }
        }
        FirewallStateHolder.log(
            if (result.success) LogLevel.SUCCESS else LogLevel.ERROR,
            tag,
            "Finalizado • exitCode=${result.exitCode} • ${result.durationMs} ms"
        )
    }
}
