package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.ui.theme.EmeraldShield
import com.example.ui.theme.ObsidianContainer
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.TacticalCyan

private data class ProjectFeatureItem(
    val icon: ImageVector,
    val title: String,
    val description: String,
    val accent: Color
)

private val ProjectFeatures = listOf(
    ProjectFeatureItem(
        icon = Icons.Filled.Bolt,
        title = "Autoexecução em 1º Plano",
        description = "Detecta automaticamente quando um jogo ou aplicativo selecionado é aberto em primeiro plano e executa seu script de ativação (.sh).",
        accent = EmeraldShield
    ),
    ProjectFeatureItem(
        icon = Icons.Filled.Restore,
        title = "Autodesativação / Reversão ao Minimizar",
        description = "Ao minimizar, alternar de app ou bloquear a tela, executa automaticamente o script de reversão e reativa ao voltar para o jogo.",
        accent = TacticalCyan
    ),
    ProjectFeatureItem(
        icon = Icons.Filled.FolderOpen,
        title = "Seletor Legado de Arquivos (.sh)",
        description = "Navegue diretamente pelas pastas do aparelho (/storage/emulated/0, Download, /data/local/tmp) sem SAF para selecionar os dois scripts de ativação e desativação.",
        accent = SignalAmber
    ),
    ProjectFeatureItem(
        icon = Icons.Filled.SportsEsports,
        title = "Seleção Livre de Apps, Jogos e UIDs",
        description = "Escolha quais jogos ou apps instalados (COD Mobile, PUBG Mobile ou qualquer outro) entram na automação, com leitura real de UID e liberação de apps auxiliares (como sua VPN).",
        accent = EmeraldShield
    ),
    ProjectFeatureItem(
        icon = Icons.Filled.Terminal,
        title = "Execução Real via Shell (Sem VPN)",
        description = "Executa os comandos reais do seu script via su/sh (iptables, ip6tables, tc/CAKE/fq_codel, sysctl BBR, Wi-Fi low-latency e prioridades) sem criar túnel VPN que conflite com o seu.",
        accent = TacticalCyan
    ),
    ProjectFeatureItem(
        icon = Icons.Filled.Tune,
        title = "Módulos Opcionais e Console Real",
        description = "Ative ou desative blocos opcionais como Tela 4:3 (wm size/density), tolerância ao minimizar e acompanhe o retorno real (stdout, stderr e exitCode) em tempo real.",
        accent = SignalAmber
    )
)

@Composable
fun AboutScreen(
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. App Identity Hero Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.extraLarge,
                colors = CardDefaults.cardColors(containerColor = ObsidianContainer),
                border = BorderStroke(1.dp, EmeraldShield.copy(alpha = 0.45f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    EmeraldShield.copy(alpha = 0.18f),
                                    Color.Transparent
                                ),
                                center = Offset(180f, 100f),
                                radius = 480f
                            )
                        )
                        .padding(20.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Image(
                                painter = painterResource(id = R.drawable.ic_netshield_fg_1797543480434),
                                contentDescription = stringResource(R.string.app_name),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(RoundedCornerShape(16.dp))
                            )
                            Spacer(modifier = Modifier.width(16.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.app_name),
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = EmeraldShield.copy(alpha = 0.14f)
                                ) {
                                    Text(
                                        text = "${stringResource(R.string.about_version_label)} ${BuildConfig.VERSION_NAME}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = EmeraldShield,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }

                        Text(
                            text = stringResource(R.string.about_summary),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // 2. Developer Card (AzeitaoDEV)
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = ObsidianSurface),
                border = BorderStroke(1.dp, TacticalCyan.copy(alpha = 0.45f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = TacticalCyan.copy(alpha = 0.16f)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Person,
                            contentDescription = null,
                            tint = TacticalCyan,
                            modifier = Modifier
                                .padding(12.dp)
                                .size(24.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.about_dev_label).uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = TacticalCyan
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = stringResource(R.string.about_dev_name),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Icon(
                        imageVector = Icons.Filled.Code,
                        contentDescription = null,
                        tint = EmeraldShield,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        // 3. Project Features Section
        item {
            Text(
                text = stringResource(R.string.about_features_heading).uppercase(),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.padding(top = 4.dp, start = 4.dp)
            )
        }

        items(ProjectFeatures, key = { it.title }) { feature ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = ObsidianSurface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = feature.accent.copy(alpha = 0.14f)
                    ) {
                        Icon(
                            imageVector = feature.icon,
                            contentDescription = null,
                            tint = feature.accent,
                            modifier = Modifier
                                .padding(9.dp)
                                .size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = feature.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = feature.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}
