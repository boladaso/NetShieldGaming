package com.example.data

enum class LogLevel {
    INFO,
    SUCCESS,
    WARNING,
    ERROR
}

data class FirewallLogEntry(
    val id: Long,
    val timestamp: String,
    val level: LogLevel,
    val source: String,
    val message: String
)

data class GamePreset(
    val packageName: String,
    val displayName: String,
    val categoryTag: String,
    val defaultSelected: Boolean = false
)

object KnownGamePresets {
    val presets: List<GamePreset> = listOf(
        GamePreset(
            packageName = "com.activision.callofduty.shooter",
            displayName = "Call of Duty: Mobile (Global)",
            categoryTag = "FPS",
            defaultSelected = true
        ),
        GamePreset(
            packageName = "com.tencent.ig",
            displayName = "PUBG Mobile (Global)",
            categoryTag = "Battle Royale",
            defaultSelected = true
        ),
        GamePreset(
            packageName = "com.garena.game.codm",
            displayName = "Call of Duty: Mobile (Garena)",
            categoryTag = "FPS"
        ),
        GamePreset(
            packageName = "com.pubg.krmobile",
            displayName = "PUBG Mobile (KR)",
            categoryTag = "Battle Royale"
        ),
        GamePreset(
            packageName = "com.vng.pubgmobile",
            displayName = "PUBG Mobile (VN)",
            categoryTag = "Battle Royale"
        ),
        GamePreset(
            packageName = "com.dts.freefireth",
            displayName = "Free Fire",
            categoryTag = "Battle Royale"
        ),
        GamePreset(
            packageName = "com.dts.freefiremax",
            displayName = "Free Fire MAX",
            categoryTag = "Battle Royale"
        ),
        GamePreset(
            packageName = "com.proximabeta.mf.uamo",
            displayName = "Arena Breakout",
            categoryTag = "FPS"
        ),
        GamePreset(
            packageName = "com.mobile.legends",
            displayName = "Mobile Legends: Bang Bang",
            categoryTag = "MOBA"
        )
    )

    val knownGameKeywords = listOf(
        "cod", "callofduty", "pubg", "tencent.ig", "freefire", "garena",
        "activision", "supercell", "mihoyo", "riotgames", "mobile.legends",
        "proximabeta", "gameloft", "ea.gp", "epicgames", "roblox", "minecraft",
        "brawlstars", "clash", "stumble", "valorant", "warzone", "bloodstrike"
    )
}

data class GameAppInfo(
    val packageName: String,
    val label: String,
    val uid: Int?,
    val isGame: Boolean,
    val isInstalled: Boolean,
    val isPreset: Boolean,
    val isSelectedForAutomation: Boolean,
    val isCompanionAllowed: Boolean,
    val isVpnApp: Boolean = false,
    val isSystemApp: Boolean = false
)

data class FirewallConfig(
    val serviceMasterEnabled: Boolean = false,
    val startOnBoot: Boolean = false,
    val autoActivateEnabled: Boolean = false,
    val autoDeactivateEnabled: Boolean = false,
    val activateScriptPath: String = "",
    val deactivateScriptPath: String = "",
    val selectedGamePackages: Set<String> = setOf(
        "com.activision.callofduty.shooter",
        "com.tencent.ig"
    ),
    val companionAllowedPackages: Set<String> = emptySet(),
    val vpnPackageName: String = "",
    val autoInjectDetectedUids: Boolean = true,
    val customGameLabels: Map<String, String> = emptyMap(),
    val useRootShell: Boolean = true,
    val enableFirewallUid: Boolean = true,
    val enableQosQdisc: Boolean = true,
    val enableSysctl: Boolean = true,
    val enableWifiPerf: Boolean = true,
    val enableScreen43: Boolean = false,
    val screenSize: String = "2160x2880",
    val screenDensity: String = "560",
    val vpnUid: String = "",
    val extraFixedUids: String = "",
    val minimizeGraceSeconds: Int = 2,
    val deactivateOnScreenOff: Boolean = true,
    val activateScript: String = DefaultScripts.DEFAULT_ACTIVATE_SCRIPT,
    val deactivateScript: String = DefaultScripts.DEFAULT_DEACTIVATE_SCRIPT
) {
    val isAnyAutomationEnabled: Boolean get() = autoActivateEnabled || autoDeactivateEnabled
    val shouldRunService: Boolean get() = serviceMasterEnabled && isAnyAutomationEnabled
}

data class RootCheckResult(
    val checked: Boolean = false,
    val isAvailable: Boolean = false,
    val details: String = "Não verificado"
)

data class ScriptExecutionResult(
    val success: Boolean,
    val exitCode: Int,
    val stdout: String,
    val stderr: String,
    val durationMs: Long
)

data class FirewallRuntimeState(
    val isMonitoring: Boolean = false,
    val isScriptActive: Boolean = false,
    val isExecuting: Boolean = false,
    val activeGamePackage: String? = null,
    val activeGameLabel: String? = null,
    val activeGameUid: Int? = null,
    val lastForegroundPackage: String? = null,
    val lastExitCode: Int? = null,
    val lastDurationMs: Long? = null,
    val lastAuditOutput: String = "",
    val lastErrorOutput: String = "",
    val lastActionTimestamp: String? = null,
    val isManualOverride: Boolean = false
)

object DefaultScripts {
    val DEFAULT_ACTIVATE_SCRIPT = """
get_uid() {
  PKG="${'$'}1"
  U=${'$'}(awk -v p="${'$'}PKG" '${'$'}1==p {print ${'$'}2; exit}' /data/system/packages.list 2>/dev/null)
  [ -z "${'$'}U" ] && U=${'$'}(dumpsys package "${'$'}PKG" 2>/dev/null | awk -F= '/userId=|appId=/{split(${'$'}2,a," "); print a[1]; exit}' | tr -d '\r')
  echo "${'$'}U"
}

IFACE=${'$'}(ip route get 1.1.1.1 2>/dev/null | awk '{for(i=1;i<=NF;i++) if(${'$'}i=="dev"){print ${'$'}(i+1); exit}}')
[ -z "${'$'}IFACE" ] && IFACE="wlan0"

# Garante a interface fisica (ex: wlan0) ignorando tuneis e dummy0
PHYS_IFACE="${'$'}IFACE"
case "${'$'}IFACE" in
  tun*|wg*|ppp*|dummy*)
    PHYS_IFACE=${'$'}(ip route show table all 2>/dev/null | awk '/^default /{for(i=1;i<=NF;i++) if(${'$'}i=="dev" && ${'$'}(i+1) !~ /^(tun|wg|ppp|lo|dummy)/){print ${'$'}(i+1); exit}}')
    [ -z "${'$'}PHYS_IFACE" ] && PHYS_IFACE="wlan0"
    ;;
esac

# UID dinamico do jogo em 1o plano (injetado pelo app ou resolvido via pacote)
ACTIVE_PKG="${'$'}{GAME_PKG:-com.activision.callofduty.shooter}"
UID_GAME="${'$'}GAME_UID"
[ -z "${'$'}UID_GAME" ] && UID_GAME=${'$'}(get_uid "${'$'}ACTIVE_PKG")
[ -z "${'$'}UID_GAME" ] && UID_GAME="10595"

# UIDs extras configurados (ex: sua VPN, GG Mouse e apps liberados no app)
UID_VPN="${'$'}{VPN_UID:-10565}"
EXTRA_LIST="${'$'}EXTRA_UIDS ${'$'}MANUAL_EXTRA_UIDS"

# UIDs auxiliares (evitam erro "sem internet" no jogo e na VPN)
UID_SPD=${'$'}(get_uid "org.zwanoo.android.speedtest")
UID_TMX=${'$'}(get_uid "com.termux")
UID_GMS=${'$'}(get_uid "com.google.android.gms")
UID_GSF=${'$'}(get_uid "com.google.android.gsf")
UID_GPG=${'$'}(get_uid "com.google.android.play.games")
UID_WBV=${'$'}(get_uid "com.google.android.webview")
UID_CAP=${'$'}(get_uid "com.google.android.captiveportallogin")
[ -z "${'$'}UID_CAP" ] && UID_CAP=${'$'}(get_uid "com.android.captiveportallogin")

# Salva os buffers originais de fabrica na primeira ativacao
BAK_FILE="/data/local/tmp/.codm_buf_orig"
if [ ! -f "${'$'}BAK_FILE" ]; then
  ORIG_RMEM=${'$'}(cat /proc/sys/net/core/rmem_max 2>/dev/null)
  ORIG_WMEM=${'$'}(cat /proc/sys/net/core/wmem_max 2>/dev/null)
  [ -n "${'$'}ORIG_RMEM" ] && [ -n "${'$'}ORIG_WMEM" ] && printf '%s %s\n' "${'$'}ORIG_RMEM" "${'$'}ORIG_WMEM" > "${'$'}BAK_FILE"
fi

# 1. Sysctl agressivo de rede e memoria (SEM busy_read e busy_poll)
if [ "${'$'}{ENABLE_SYSCTL:-1}" = "1" ]; then
  for PARAM in \
    "net.ipv4.tcp_fastopen=1" \
    "net.ipv4.tcp_timestamps=1" \
    "net.ipv4.tcp_sack=1" \
    "net.ipv4.tcp_tw_reuse=1" \
    "net.ipv4.tcp_ecn=0" \
    "net.ipv4.tcp_low_latency=1" \
    "net.ipv4.tcp_autocorking=0" \
    "net.ipv4.tcp_slow_start_after_idle=0" \
    "net.ipv4.tcp_notsent_lowat=16384" \
    "net.ipv4.udp_rmem_min=16384" \
    "net.ipv4.udp_wmem_min=16384" \
    "net.core.default_qdisc=fq_codel" \
    "net.ipv4.tcp_congestion_control=bbr" \
    "net.core.netdev_max_backlog=4096" \
    "net.core.netdev_budget=600" \
    "net.core.rmem_default=262144" \
    "net.core.wmem_default=262144" \
    "net.core.rmem_max=8388608" \
    "net.core.wmem_max=8388608" \
    "vm.swappiness=10"
  do
    sysctl -w "${'$'}PARAM" >/dev/null 2>&1
  done

  echo "4096 262144 8388608" > /proc/sys/net/ipv4/tcp_rmem 2>/dev/null
  echo "4096 262144 8388608" > /proc/sys/net/ipv4/tcp_wmem 2>/dev/null
fi

# 2. Escalonador estrito (prio 4 bandas primeiro para garantir prioridade real da VPN)
QDISC_MODE="desativado"
USE_CLASSIFY="0"
if [ "${'$'}{ENABLE_QOS_QDISC:-1}" = "1" ]; then
  QDISC_MODE="padrao_kernel"
  tc qdisc del dev "${'$'}PHYS_IFACE" root 2>/dev/null

  if tc qdisc replace dev "${'$'}PHYS_IFACE" root handle 1: prio bands 4 priomap 2 2 2 2 2 2 0 0 2 2 2 2 2 2 2 2 2>/dev/null; then
    for B in 1 2 3 4; do
      tc qdisc replace dev "${'$'}PHYS_IFACE" parent 1:${'$'}B fq_codel 2>/dev/null
    done
    QDISC_MODE="prio_4bandas_fq_codel"
    USE_CLASSIFY="1"
  elif tc qdisc replace dev "${'$'}PHYS_IFACE" root cake diffserv4 2>/dev/null; then
    QDISC_MODE="cake_diffserv4"
  elif tc qdisc replace dev "${'$'}PHYS_IFACE" root fq_codel 2>/dev/null; then
    QDISC_MODE="fq_codel_wmm"
  fi

  if [ "${'$'}IFACE" != "${'$'}PHYS_IFACE" ]; then
    tc qdisc replace dev "${'$'}IFACE" root fq_codel 2>/dev/null
  fi
fi

# 3. Classes de Servico + Firewall por UID
FW_ACT="OFF"
for IPT in iptables ip6tables; do
  if [ "${'$'}{ENABLE_QOS_QDISC:-1}" = "1" ]; then
    ${'$'}IPT -t mangle -N CODM_QOS 2>/dev/null
    ${'$'}IPT -t mangle -F CODM_QOS
    while ${'$'}IPT -t mangle -D OUTPUT -j CODM_QOS 2>/dev/null; do :; done

    ${'$'}IPT -t mangle -A CODM_QOS -o lo -j RETURN

    # VPN: fila local 1:1 (prioridade maxima sem alterar DSCP)
    if [ -n "${'$'}UID_VPN" ]; then
      [ "${'$'}USE_CLASSIFY" = "1" ] && ${'$'}IPT -t mangle -A CODM_QOS -o "${'$'}PHYS_IFACE" -m owner --uid-owner "${'$'}UID_VPN" -j CLASSIFY --set-class 1:1 2>/dev/null
      ${'$'}IPT -t mangle -A CODM_QOS -m owner --uid-owner "${'$'}UID_VPN" -j RETURN
    fi

    # Classe 1 (Voice / AC_VO): Jogo ativo UDP
    ${'$'}IPT -t mangle -A CODM_QOS -p udp -m owner --uid-owner "${'$'}UID_GAME" -j DSCP --set-dscp-class EF 2>/dev/null
    [ "${'$'}USE_CLASSIFY" = "1" ] && ${'$'}IPT -t mangle -A CODM_QOS -o "${'$'}PHYS_IFACE" -p udp -m owner --uid-owner "${'$'}UID_GAME" -j CLASSIFY --set-class 1:1 2>/dev/null
    ${'$'}IPT -t mangle -A CODM_QOS -p udp -m owner --uid-owner "${'$'}UID_GAME" -j RETURN

    # Classe 2 (Video / AC_VI): Jogo ativo TCP, DNS e DoT/DoQ
    ${'$'}IPT -t mangle -A CODM_QOS -p tcp -m owner --uid-owner "${'$'}UID_GAME" -j DSCP --set-dscp-class AF41 2>/dev/null
    [ "${'$'}USE_CLASSIFY" = "1" ] && ${'$'}IPT -t mangle -A CODM_QOS -o "${'$'}PHYS_IFACE" -p tcp -m owner --uid-owner "${'$'}UID_GAME" -j CLASSIFY --set-class 1:2 2>/dev/null
    ${'$'}IPT -t mangle -A CODM_QOS -p tcp -m owner --uid-owner "${'$'}UID_GAME" -j RETURN

    for P in udp tcp; do
      for PORT in 53 853; do
        ${'$'}IPT -t mangle -A CODM_QOS -p ${'$'}P --dport ${'$'}PORT -j DSCP --set-dscp-class AF41 2>/dev/null
        [ "${'$'}USE_CLASSIFY" = "1" ] && ${'$'}IPT -t mangle -A CODM_QOS -o "${'$'}PHYS_IFACE" -p ${'$'}P --dport ${'$'}PORT -j CLASSIFY --set-class 1:2 2>/dev/null
        ${'$'}IPT -t mangle -A CODM_QOS -p ${'$'}P --dport ${'$'}PORT -j RETURN
      done
    done

    # Classe 4 (Bulk): Daemons de sistema
    ${'$'}IPT -t mangle -A CODM_QOS -m owner --uid-owner 0-9999 -j DSCP --set-dscp-class CS1 2>/dev/null
    [ "${'$'}USE_CLASSIFY" = "1" ] && ${'$'}IPT -t mangle -A CODM_QOS -o "${'$'}PHYS_IFACE" -m owner --uid-owner 0-9999 -j CLASSIFY --set-class 1:4 2>/dev/null
    ${'$'}IPT -t mangle -A CODM_QOS -m owner --uid-owner 0-9999 -j RETURN

    # Classe 3 (Best Effort): Demais apps liberados
    [ "${'$'}USE_CLASSIFY" = "1" ] && ${'$'}IPT -t mangle -A CODM_QOS -o "${'$'}PHYS_IFACE" -j CLASSIFY --set-class 1:3 2>/dev/null

    ${'$'}IPT -t mangle -I OUTPUT 1 -j CODM_QOS
  fi

  # Firewall por UID (cobre interface fisica e tuneis VPN)
  if [ "${'$'}{ENABLE_FIREWALL_UID:-1}" = "1" ]; then
    ${'$'}IPT -N CODM_FW 2>/dev/null
    ${'$'}IPT -F CODM_FW
    while ${'$'}IPT -D OUTPUT -j CODM_FW 2>/dev/null; do :; done

    ${'$'}IPT -A CODM_FW -o lo -j RETURN
    for P in udp tcp; do
      for PORT in 53 853; do
        ${'$'}IPT -A CODM_FW -p ${'$'}P --dport ${'$'}PORT -j RETURN
      done
    done
    ${'$'}IPT -A CODM_FW -m owner --uid-owner 0-9999 -j RETURN

    for U in "${'$'}UID_GAME" "${'$'}UID_VPN" ${'$'}EXTRA_LIST "${'$'}UID_SPD" "${'$'}UID_TMX" "${'$'}UID_GMS" "${'$'}UID_GSF" "${'$'}UID_GPG" "${'$'}UID_WBV" "${'$'}UID_CAP"; do
      [ -n "${'$'}U" ] && ${'$'}IPT -A CODM_FW -m owner --uid-owner "${'$'}U" -j RETURN
    done

    if ${'$'}IPT -A CODM_FW -o "${'$'}PHYS_IFACE" -m owner --uid-owner 10000-99999 -j REJECT 2>/dev/null; then
      ACT="REJECT"
    else
      ACT="DROP"
      ${'$'}IPT -A CODM_FW -o "${'$'}PHYS_IFACE" -m owner --uid-owner 10000-99999 -j DROP
    fi
    [ "${'$'}IPT" = "iptables" ] && FW_ACT="${'$'}ACT"
    ${'$'}IPT -A CODM_FW -o tun+ -m owner --uid-owner 10000-99999 -j "${'$'}ACT" 2>/dev/null
    ${'$'}IPT -A CODM_FW -o wg+ -m owner --uid-owner 10000-99999 -j "${'$'}ACT" 2>/dev/null
    ${'$'}IPT -I OUTPUT 1 -j CODM_FW
  fi
done

# 4. Wi-Fi de baixa latencia + CPU/GPU/Termico agressivos
PSM_STATUS="ignorado"
GPU_GOV="padrao"
if [ "${'$'}{ENABLE_WIFI_PERF:-1}" = "1" ]; then
  cmd netpolicy set restrict-background false 2>/dev/null
  for U in "${'$'}UID_GAME" "${'$'}UID_VPN" ${'$'}EXTRA_LIST "${'$'}UID_SPD" "${'$'}UID_GMS"; do
    [ -n "${'$'}U" ] && cmd netpolicy add restrict-background-whitelist "${'$'}U" 2>/dev/null
  done

  settings put global wifi_scan_always_enabled 0 2>/dev/null
  settings put global ble_scan_always_enabled 0 2>/dev/null
  cmd wifi force-hi-perf-mode disabled 2>/dev/null
  cmd wifi force-low-latency-mode enabled 2>/dev/null

  PSM_STATUS="sem_iw"
  if command -v iw >/dev/null 2>&1; then
    iw dev "${'$'}PHYS_IFACE" set power_save off 2>/dev/null
    PSM_STATUS=${'$'}(iw dev "${'$'}PHYS_IFACE" get power_save 2>/dev/null | awk '{print ${'$'}NF}')
    [ -z "${'$'}PSM_STATUS" ] && PSM_STATUS="nao_suportado"
  fi

  cmd power set-fixed-performance-mode-enabled true 2>/dev/null
  cmd thermalservice override-status 0 2>/dev/null
  cmd game mode performance "${'$'}ACTIVE_PKG" 2>/dev/null

  # Trava todos os nucleos de CPU em performance
  for CPU in /sys/devices/system/cpu/cpu[0-9]*; do
    echo "performance" > "${'$'}CPU/cpufreq/scaling_governor" 2>/dev/null
  done

  # Trava GPU Adreno (Snapdragon) no clock maximo
  if [ -d /sys/class/kgsl/kgsl-3d0 ]; then
    echo "performance" > /sys/class/kgsl/kgsl-3d0/devfreq/governor 2>/dev/null
    echo 1 > /sys/class/kgsl/kgsl-3d0/force_clk_on 2>/dev/null
    echo 1 > /sys/class/kgsl/kgsl-3d0/force_bus_on 2>/dev/null
    echo 1 > /sys/class/kgsl/kgsl-3d0/force_rail_on 2>/dev/null
    echo 0 > /sys/class/kgsl/kgsl-3d0/min_pwrlevel 2>/dev/null
    echo 0 > /sys/class/kgsl/kgsl-3d0/max_pwrlevel 2>/dev/null
    GPU_GOV=${'$'}(cat /sys/class/kgsl/kgsl-3d0/devfreq/governor 2>/dev/null)
  fi

  # Prioridade maxima (-20) em TODAS as threads do jogo, extras e VPN
  for TARGET_U in "${'$'}UID_GAME" "${'$'}UID_VPN" ${'$'}EXTRA_LIST; do
    [ -z "${'$'}TARGET_U" ] && continue
    for PID in ${'$'}(ps -A -o UID,PID 2>/dev/null | awk -v u="${'$'}TARGET_U" '${'$'}1==u {print ${'$'}2}'); do
      ionice -c 1 -n 0 -p "${'$'}PID" >/dev/null 2>&1
      for TID in /proc/"${'$'}PID"/task/*; do
        TID="${'$'}{TID##*/}"
        renice -n -20 "${'$'}TID" >/dev/null 2>&1
      done
    done
  done
fi

# 5. Tela 4:3 opcional (ativa somente se marcada nas opcoes)
TELA_INFO="Original (Tela 4:3 desativada)"
if [ "${'$'}{ENABLE_SCREEN_4_3:-0}" = "1" ]; then
  wm size "${'$'}{SCREEN_SIZE:-2160x2880}"
  wm density "${'$'}{SCREEN_DENSITY:-560}"
  TELA_INFO="4:3 Alta (${'$'}{SCREEN_SIZE:-2160x2880} / DPI ${'$'}{SCREEN_DENSITY:-560})"
fi

# 6. Auditoria real
CC_ATUAL=${'$'}(cat /proc/sys/net/ipv4/tcp_congestion_control 2>/dev/null)
CPU_GOV=${'$'}(cat /sys/devices/system/cpu/cpu0/cpufreq/scaling_governor 2>/dev/null)
RMEM_ATUAL=${'$'}(cat /proc/sys/net/core/rmem_max 2>/dev/null)
WMEM_ATUAL=${'$'}(cat /proc/sys/net/core/wmem_max 2>/dev/null)
DSCP_OK="NAO"
iptables -t mangle -S CODM_QOS 2>/dev/null | grep -q "DSCP" && DSCP_OK="SIM"

echo "=== ATIVADO (MODO AGRESSIVO) ==="
echo "Jogo: ${'$'}ACTIVE_PKG (UID: ${'$'}UID_GAME) | VPN UID: ${'$'}UID_VPN"
echo "Interface: ${'$'}IFACE (Fisica: ${'$'}PHYS_IFACE) | Qdisc: ${'$'}QDISC_MODE | TCP: ${'$'}CC_ATUAL"
echo "CPU Gov: ${'$'}CPU_GOV | GPU Gov: ${'$'}GPU_GOV | Wi-Fi PSM: ${'$'}PSM_STATUS"
echo "Buffers Max | rmem_max: ${'$'}RMEM_ATUAL | wmem_max: ${'$'}WMEM_ATUAL"
echo "DSCP aceito: ${'$'}DSCP_OK | Firewall: ${'$'}FW_ACT"
echo "Tela | ${'$'}TELA_INFO"
""".trimIndent()

    val DEFAULT_DEACTIVATE_SCRIPT = """
get_uid() {
  PKG="${'$'}1"
  U=${'$'}(awk -v p="${'$'}PKG" '${'$'}1==p {print ${'$'}2; exit}' /data/system/packages.list 2>/dev/null)
  [ -z "${'$'}U" ] && U=${'$'}(dumpsys package "${'$'}PKG" 2>/dev/null | awk -F= '/userId=|appId=/{split(${'$'}2,a," "); print a[1]; exit}' | tr -d '\r')
  echo "${'$'}U"
}

IFACE=${'$'}(ip route get 1.1.1.1 2>/dev/null | awk '{for(i=1;i<=NF;i++) if(${'$'}i=="dev"){print ${'$'}(i+1); exit}}')
[ -z "${'$'}IFACE" ] && IFACE="wlan0"

PHYS_IFACE="${'$'}IFACE"
case "${'$'}IFACE" in
  tun*|wg*|ppp*|dummy*)
    PHYS_IFACE=${'$'}(ip route show table all 2>/dev/null | awk '/^default /{for(i=1;i<=NF;i++) if(${'$'}i=="dev" && ${'$'}(i+1) !~ /^(tun|wg|ppp|lo|dummy)/){print ${'$'}(i+1); exit}}')
    [ -z "${'$'}PHYS_IFACE" ] && PHYS_IFACE="wlan0"
    ;;
esac

# UIDs para limpeza de whitelist e prioridades
ACTIVE_PKG="${'$'}{GAME_PKG:-com.activision.callofduty.shooter}"
UID_GAME="${'$'}GAME_UID"
[ -z "${'$'}UID_GAME" ] && UID_GAME=${'$'}(get_uid "${'$'}ACTIVE_PKG")
[ -z "${'$'}UID_GAME" ] && UID_GAME="10595"

UID_VPN="${'$'}{VPN_UID:-10565}"
EXTRA_LIST="${'$'}EXTRA_UIDS ${'$'}MANUAL_EXTRA_UIDS"

# 1. Restaura buffers originais e sysctl padrao
BAK_FILE="/data/local/tmp/.codm_buf_orig"
if [ -f "${'$'}BAK_FILE" ]; then
  read -r ORIG_RMEM ORIG_WMEM < "${'$'}BAK_FILE"
  [ -n "${'$'}ORIG_RMEM" ] && sysctl -w "net.core.rmem_max=${'$'}ORIG_RMEM" >/dev/null 2>&1
  [ -n "${'$'}ORIG_WMEM" ] && sysctl -w "net.core.wmem_max=${'$'}ORIG_WMEM" >/dev/null 2>&1
  rm -f "${'$'}BAK_FILE"
else
  sysctl -w "net.core.rmem_max=2097152" >/dev/null 2>&1
  sysctl -w "net.core.wmem_max=2097152" >/dev/null 2>&1
fi

for PARAM in \
  "net.ipv4.tcp_low_latency=0" \
  "net.ipv4.tcp_autocorking=1" \
  "net.ipv4.tcp_slow_start_after_idle=1" \
  "net.ipv4.tcp_notsent_lowat=4294967295" \
  "net.ipv4.udp_rmem_min=4096" \
  "net.ipv4.udp_wmem_min=4096" \
  "net.ipv4.tcp_ecn=2" \
  "net.ipv4.tcp_congestion_control=cubic" \
  "net.core.netdev_max_backlog=1000" \
  "net.core.netdev_budget=300" \
  "net.core.rmem_default=212992" \
  "net.core.wmem_default=212992" \
  "vm.swappiness=60"
do
  sysctl -w "${'$'}PARAM" >/dev/null 2>&1
done

echo "4096 131072 6291456" > /proc/sys/net/ipv4/tcp_rmem 2>/dev/null
echo "4096 16384 4194304" > /proc/sys/net/ipv4/tcp_wmem 2>/dev/null

# 2. Remove escalonadores (qdisc) da interface fisica e do tunel
tc qdisc del dev "${'$'}PHYS_IFACE" root 2>/dev/null
[ "${'$'}IFACE" != "${'$'}PHYS_IFACE" ] && tc qdisc del dev "${'$'}IFACE" root 2>/dev/null

# 3. Remove regras de QoS e Firewall
for IPT in iptables ip6tables; do
  while ${'$'}IPT -t mangle -D OUTPUT -j CODM_QOS 2>/dev/null; do :; done
  ${'$'}IPT -t mangle -F CODM_QOS 2>/dev/null
  ${'$'}IPT -t mangle -X CODM_QOS 2>/dev/null

  while ${'$'}IPT -D OUTPUT -j CODM_FW 2>/dev/null; do :; done
  ${'$'}IPT -F CODM_FW 2>/dev/null
  ${'$'}IPT -X CODM_FW 2>/dev/null
done

# 4. Restaura Wi-Fi, Energia, Termico e Modo Jogo
settings put global wifi_scan_always_enabled 1 2>/dev/null
settings put global ble_scan_always_enabled 1 2>/dev/null
cmd wifi force-low-latency-mode disabled 2>/dev/null

PSM_STATUS="sem_iw"
if command -v iw >/dev/null 2>&1; then
  iw dev "${'$'}PHYS_IFACE" set power_save on 2>/dev/null
  PSM_STATUS=${'$'}(iw dev "${'$'}PHYS_IFACE" get power_save 2>/dev/null | awk '{print ${'$'}NF}')
  [ -z "${'$'}PSM_STATUS" ] && PSM_STATUS="nao_suportado"
fi

cmd power set-fixed-performance-mode-enabled false 2>/dev/null
cmd thermalservice reset 2>/dev/null
cmd game mode standard "${'$'}ACTIVE_PKG" 2>/dev/null

# Restaura governor dinamico da CPU (walt/schedutil/interactive/ondemand)
for CPU in /sys/devices/system/cpu/cpu[0-9]*; do
  AVAIL=${'$'}(cat "${'$'}CPU/cpufreq/scaling_available_governors" 2>/dev/null)
  for G in walt schedutil interactive ondemand; do
    case " ${'$'}AVAIL " in
      *" ${'$'}G "*)
        echo "${'$'}G" > "${'$'}CPU/cpufreq/scaling_governor" 2>/dev/null
        break
        ;;
    esac
  done
done

# Restaura GPU Adreno para escala dinamica padrao
GPU_GOV="padrao"
if [ -d /sys/class/kgsl/kgsl-3d0 ]; then
  echo "msm-adreno-tz" > /sys/class/kgsl/kgsl-3d0/devfreq/governor 2>/dev/null
  echo 0 > /sys/class/kgsl/kgsl-3d0/force_clk_on 2>/dev/null
  echo 0 > /sys/class/kgsl/kgsl-3d0/force_bus_on 2>/dev/null
  echo 0 > /sys/class/kgsl/kgsl-3d0/force_rail_on 2>/dev/null
  echo 0 > /sys/class/kgsl/kgsl-3d0/min_pwrlevel 2>/dev/null
  NUM_LVL=${'$'}(cat /sys/class/kgsl/kgsl-3d0/num_pwrlevels 2>/dev/null)
  [ -n "${'$'}NUM_LVL" ] && [ "${'$'}NUM_LVL" -gt 0 ] 2>/dev/null && echo ${'$'}((NUM_LVL - 1)) > /sys/class/kgsl/kgsl-3d0/max_pwrlevel 2>/dev/null
  GPU_GOV=${'$'}(cat /sys/class/kgsl/kgsl-3d0/devfreq/governor 2>/dev/null)
fi

# Restaura prioridade padrao de todas as threads
for TARGET_U in "${'$'}UID_GAME" "${'$'}UID_VPN" ${'$'}EXTRA_LIST; do
  [ -z "${'$'}TARGET_U" ] && continue
  for PID in ${'$'}(ps -A -o UID,PID 2>/dev/null | awk -v u="${'$'}TARGET_U" '${'$'}1==u {print ${'$'}2}'); do
    ionice -c 2 -n 4 -p "${'$'}PID" >/dev/null 2>&1
    for TID in /proc/"${'$'}PID"/task/*; do
      TID="${'$'}{TID##*/}"
      renice -n 0 "${'$'}TID" >/dev/null 2>&1
    done
  done
done

# 5. Restaura tela e DPI de fabrica (se Tela 4:3 estava ativada)
TELA_REVERT="mantida (4:3 OFF)"
if [ "${'$'}{ENABLE_SCREEN_4_3:-0}" = "1" ]; then
  wm size reset
  wm density reset
  TELA_REVERT="resetada"
fi

# 6. Auditoria de reversao
CC_ATUAL=${'$'}(cat /proc/sys/net/ipv4/tcp_congestion_control 2>/dev/null)
CPU_GOV=${'$'}(cat /sys/devices/system/cpu/cpu0/cpufreq/scaling_governor 2>/dev/null)
RMEM_ATUAL=${'$'}(cat /proc/sys/net/core/rmem_max 2>/dev/null)
WMEM_ATUAL=${'$'}(cat /proc/sys/net/core/wmem_max 2>/dev/null)

echo "=== REVERTIDO ==="
echo "Interface: ${'$'}IFACE (Fisica: ${'$'}PHYS_IFACE) | TCP: ${'$'}CC_ATUAL | Wi-Fi PSM: ${'$'}PSM_STATUS"
echo "CPU Gov: ${'$'}CPU_GOV | GPU Gov: ${'$'}GPU_GOV"
echo "Buffers Max | rmem_max: ${'$'}RMEM_ATUAL | wmem_max: ${'$'}WMEM_ATUAL"
echo "Firewall/QoS: removidos | Termico: padrao | Tela: ${'$'}TELA_REVERT"
""".trimIndent()
}
