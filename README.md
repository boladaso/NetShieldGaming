# NetShield Gaming

Automatizador real de scripts shell (`.sh`) em primeiro plano para Android com foco em jogos competitivos — projetado para aplicar regras de firewall por UID, QoS, sysctl de baixa latência e otimizações agressivas de CPU/GPU/threads ao abrir seus jogos e reverter tudo automaticamente ao minimizar, **sem criar VPN** e **sem usar SAF**.

**Desenvolvedor:** AzeitaoDEV  
**Application ID:** `com.aistudio.netshieldgaming.vxkqrm`  
**Android mínimo:** API 24 (Android 7.0) • **Alvo/Compilação:** API 37  
**Linguagem & UI:** Kotlin + Jetpack Compose (Material Design 3 adaptativo com `NavigationBar` / `NavigationRail`)

---

## Principais Funcionalidades

### 1. Controle Mestre pelo Escudo + Autoexecução em 1º Plano
- **Botão Escudo clicável (`INICIAR` / `PARAR`):** inicia ou pausa o monitoramento em primeiro plano (`GameAutomationService`) sem apagar suas preferências das chaves.
- **Proteção contra "ficar sem internet":** ao tocar no Escudo para parar o serviço enquanto o firewall/script ainda está ativo, o app exibe um diálogo de segurança permitindo escolher entre **"Parar e executar reversão"**, **"Só parar o serviço"** ou **"Cancelar"**.
- **Chaves independentes:**
  - **Autoexecução ao Abrir (1º Plano):** dispara o script de ativação ao detectar um app/jogo selecionado em primeiro plano.
  - **Autodesativação ao Minimizar:** executa o script de reversão após a tolerância configurável (0s a 10s) ou ao bloquear a tela.
  - **Iniciar com o Android (`BOOT_COMPLETED`):** retoma automaticamente o serviço de monitoramento ao reiniciar o aparelho caso o Escudo estivesse ligado.
- **Proteção contra overlays transitórios:** ignora temporariamente janelas do sistema (`SystemUI`, barra de volume/notificações, teclados IME, painéis gamer `GameAssist`/`GameTools`, janelas flutuantes) para não disparar reversão acidental no meio da partida.

### 2. Detecção Automática de Apps, Jogos e UIDs
- Lista todos os aplicativos instalados no aparelho (com suporte a presets de **COD Mobile** e **PUBG Mobile**, filtro de jogos, busca por nome/pacote/UID e opção de exibir apps do sistema).
- Fallback via root (`pm list packages -3` e `/data/system/packages.list`) para garantir listagem completa mesmo em ROMs restritivas.
- **Injeção automática de UIDs em memória:** substitui automaticamente `UID_COD`, `UID_VPN`, `UID_GGM` e `cmd game mode` com os UIDs reais detectados na aba **Apps/Jogos**, sem alterar seus arquivos `.sh` no disco.
- Ações em 1 toque por app: **Selecionar para Automação**, **Liberar Firewall (UID extra)** e **Definir VPN (fila prioritária 1:1)**.

### 3. Seletor Legado de `.sh` (sem SAF) e Editor Integrado
- Explorador de pastas legado embutido no app (com fallback via `su`) para escolher diretamente seus arquivos `.sh` de ativação e reversão no armazenamento do aparelho.
- Editor interno na aba **Scripts**: permite colar, editar ou restaurar os scripts padrão (inclusive aceitando blocos `su -c 'sh -s' << 'EOF' ... EOF`, que o executor desenrola automaticamente).
- **Controle inteligente de Tela 4:3 (`wm size` / `wm density`):** quando a chave **Tela 4:3 Personalizada** está desligada, o app neutraliza em memória apenas os comandos `wm size` e `wm density` (tanto no script interno quanto em arquivos `.sh` importados, sem modificar o arquivo no disco e sem interferir em nenhum outro comando do script).

### 4. Scripts Padrão Alinhados ao Modo Agressivo
Os scripts internos padrão (disponíveis em **Scripts → Restaurar original**) implementam:
- **Sysctl agressivo de rede e memória:** `bbr`, `fq_codel`, `tcp_low_latency=1`, `tcp_autocorking=0`, `tcp_slow_start_after_idle=0`, `tcp_notsent_lowat=16384`, `udp_rmem_min`/`udp_wmem_min=16384`, `netdev_budget=600`, buffers até `8 MB` (com backup automático em `/data/local/tmp/.codm_buf_orig`), `vm.swappiness=10` e `tcp_rmem`/`tcp_wmem`.
- **Escalonador `tc` estrito:** prioriza `prio` 4 bandas + `fq_codel` na interface física (com fallback para `cake diffserv4` e `fq_codel`) + `fq_codel` no túnel VPN (`tun`/`wg`) quando ativo.
- **QoS DSCP (`CODM_QOS`) + Firewall por UID (`CODM_FW`):** em IPv4 e IPv6 (`iptables`/`ip6tables`), garantindo fila `1:1` para a VPN sem alterar DSCP, prioridade máxima para UDP do jogo (`EF`), TCP/DNS/DoT (`AF41`), e bloqueio de apps de usuário `10000-99999` fora da whitelist.
- **Performance agressiva de CPU, GPU e Térmico:** `wifi_scan_always_enabled=0`, `ble_scan_always_enabled=0`, Wi-Fi low latency, PSM off via `iw`, `cmd power set-fixed-performance-mode-enabled true`, `cmd thermalservice override-status 0`, `cmd game mode performance`, governor `performance` nos núcleos de CPU, trava de GPU Adreno (`/sys/class/kgsl/kgsl-3d0`) e `renice -n -20` + `ionice -c 1 -n 0` em todas as threads (`/proc/$PID/task/*`) dos processos-alvo.
- **Reversão completa:** restaura buffers originais, sysctl, `qdisc` (interface física e túnel), remove chains `CODM_QOS` e `CODM_FW`, reativa scans/PSM, reseta `thermalservice`, devolve governor dinâmico da CPU (`walt`/`schedutil`/`interactive`/`ondemand`) e GPU Adreno (`msm-adreno-tz`, `max_pwrlevel`), normaliza `renice`/`ionice` das threads e reseta tela/DPI se a Tela 4:3 estiver ativada.

### 5. Console Real e Telemetria
- Captura em tempo real de `stdout`, `stderr`, `exitCode` (`0` = sucesso) e duração em milissegundos (`ms`) com timeout de 30s (preparado para loops de `renice` em centenas de threads).
- Cartão de auditoria na tela inicial e console dedicado na aba **Console** com limpeza rápida.

### 6. Gestão Inteligente de Permissões
- Verificação real de **Root (`su`)**, **Acesso de Uso (`PACKAGE_USAGE_STATS`)** com tentativa automática via `appops` root + fallback `dumpsys`, **Armazenamento Legado**, **Notificações** e **Otimização de Bateria (Sem Restrição)**.
- **Interface limpa:** cada permissão desaparece automaticamente da seção **Permissões e Acesso Real** assim que é autorizada; quando todas estão liberadas, a seção inteira fica oculta (reaparecendo apenas se alguma permissão for revogada, como após reiniciar com root temporário).

---

## Segurança em Dispositivos com Root Temporário

O **NetShield Gaming** é **100% seguro para aparelhos com root temporário**:
- **Nunca** monta nem modifica partições `/system`, `/vendor`, `/odm` ou `/product`.
- Todas as configurações do app ficam exclusivamente em armazenamento interno privado (`DataStore`).
- Os scripts atuam somente em nós voláteis de kernel/sistema (`/proc/sys/...`, `/sys/devices/system/cpu/...`, `/sys/class/kgsl/...`, `iptables`, `tc`, `cmd`, `settings`, `wm`, `renice`/`ionice`) e backup temporário em `/data/local/tmp/`.
- Caso o aparelho reinicie, todas as alterações voláteis de kernel/firewall retornam automaticamente ao padrão de fábrica.

---

## Arquitetura do Projeto

```text
app/src/main/java/com/example/
├── MainActivity.kt                    # Shell Compose adaptativo (NavigationBar / NavigationRail + NavHost)
├── data/
│   ├── FirewallModels.kt              # Modelos de estado, presets de jogos e scripts padrão (DefaultScripts)
│   └── FirewallRepository.kt          # Persistência via DataStore e enumeração real de apps/UIDs instalados
├── firewall/
│   ├── FirewallStateHolder.kt         # Estado em tempo real (StateFlow) e buffer de logs do console
│   └── ShellScriptExecutor.kt         # Executor real (su/sh), injeção de UIDs, controle de Tela 4:3 e leitor legado
├── monitor/
│   ├── GameAutomationService.kt       # Foreground Service de monitoramento em 1º plano (UsageStats + root fallback)
│   ├── BootCompletedReceiver.kt       # Retoma o serviço após BOOT_COMPLETED / MY_PACKAGE_REPLACED
│   └── PermissionHelper.kt            # Verificação e intents reais de Uso, Armazenamento, Notificações e Bateria
├── ui/
│   ├── components/
│   │   └── LegacyFilePickerDialog.kt  # Explorador legado de pastas/arquivos .sh (sem SAF)
│   ├── screens/
│   │   ├── DashboardScreen.kt         # Painel principal, Escudo mestre, telemetria, auditoria e permissões pendentes
│   │   ├── GamesScreen.kt             # Lista de apps instalados, presets, seleção, whitelist e VPN
│   │   ├── ScriptsScreen.kt           # Seleção de .sh, editor de scripts e opções de módulos
│   │   ├── LogsScreen.kt              # Console real (stdout/stderr)
│   │   └── AboutScreen.kt             # Informações do app e créditos (AzeitaoDEV)
│   └── theme/
│       ├── Color.kt                   # Paleta Obsidian / EmeraldShield / TacticalCyan / CrimsonLock
│       ├── Theme.kt                   # Tema Material 3 escuro tático
│       └── Type.kt                    # Tipografia com fonte monoespaçada para console e scripts
└── viewmodel/
    └── NetShieldViewModel.kt          # Orquestração MVVM de permissões, serviço, apps e scripts
```

---

## Permissões Utilizadas (`AndroidManifest.xml`)

| Permissão | Finalidade |
| :--- | :--- |
| `PACKAGE_USAGE_STATS` | Detectar qual aplicativo/jogo está em primeiro plano e quando foi minimizado |
| `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_SPECIAL_USE` | Manter o monitoramento ativo continuamente em segundo plano |
| `POST_NOTIFICATIONS` | Exibir a notificação de status do serviço em primeiro plano (Android 13+) |
| `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` | Permitir retirar o app da otimização de bateria para evitar encerramento pelo sistema |
| `RECEIVE_BOOT_COMPLETED` | Retomar o serviço automaticamente após reiniciar o aparelho (quando ativado pelo usuário) |
| `READ_EXTERNAL_STORAGE` / `MANAGE_EXTERNAL_STORAGE` | Navegar nas pastas pelo seletor legado e ler arquivos `.sh` sem SAF |

> **Observação:** O aplicativo **não** declara nem utiliza `BIND_VPN_SERVICE` — sua VPN própria continua livre e priorizada na fila `1:1`.

---

## Build & ProGuard / R8

O projeto está configurado com **R8 (`isMinifyEnabled = true` e `isShrinkResources = true`)** no build `release`, com regras dedicadas em `app/proguard-rules.pro` preservando componentes Android (`MainActivity`, `GameAutomationService`, `BootCompletedReceiver`), ViewModels, DataStore e Coroutines.

### Comandos úteis (Gradle)
```bash
# Compilar APK Debug
./gradlew :app:assembleDebug

# Compilar APK Release com R8/ProGuard
./gradlew :app:assembleRelease

# Validar apenas a minificação R8
./gradlew :app:minifyReleaseWithR8
```

---

## Uso Rápido

1. Abra o **NetShield Gaming** e conceda as permissões exibidas no painel (assim que autorizadas, a seção de permissões se oculta automaticamente).
2. Na aba **Apps/Jogos**, selecione os jogos que devem ativar o script, marque sua VPN em **Definir VPN** e libere apps auxiliares (ex: GG Mouse, Discord) em **Liberar Firewall**.
3. Na aba **Scripts**, selecione seus arquivos `.sh` pelo explorador legado ou utilize/edite o script interno padrão (se quiser usar o texto do editor interno, remova o arquivo externo clicando no `X`).
4. Ajuste se deseja **Tela 4:3 Personalizada** ligada ou desligada e defina a **Tolerância ao Minimizar**.
5. No **Painel**, toque no **Escudo** para iniciar o monitoramento e abra o seu jogo!
