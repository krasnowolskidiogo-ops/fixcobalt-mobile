package com.fixcobalt.app.ui

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fixcobalt.app.BuildConfig
import com.fixcobalt.app.FixCobaltViewModel
import com.fixcobalt.app.UpdateUiState
import com.fixcobalt.app.core.Core

@Composable
fun SettingsScreen(vm: FixCobaltViewModel, notify: (String) -> Unit) {
    val context = LocalContext.current
    var showTutorial by remember { mutableStateOf(false) }
    var showKey by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(top = 8.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ScreenTitle(
            title = "Ajustes",
            subtitle = "atualizações, instância Cobalt, tutorial e informações legais — tudo salvo só neste aparelho.",
        )

        // ------------------------------------------------------------------
        // Identidade / versão
        // ------------------------------------------------------------------
        Panel {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(CobaltBlueSoft),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(AppIcons.Bolt, contentDescription = null, tint = Color(0xFFBFDBFE), modifier = Modifier.size(24.dp))
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("FixCobalt", style = MaterialTheme.typography.titleLarge, color = CobaltText)
                    Text(
                        text = "Versão ${BuildConfig.VERSION_NAME} (código ${BuildConfig.VERSION_CODE}) • núcleo Rust ${Core.version()}",
                        style = MaterialTheme.typography.bodySmall,
                        color = CobaltMuted,
                    )
                }
                Pill("v${BuildConfig.VERSION_NAME}", CobaltBlue, Color(0x263B82F6))
            }
        }

        // ------------------------------------------------------------------
        // Atualizações
        // ------------------------------------------------------------------
        val state = vm.update
        val busy = state is UpdateUiState.Checking || state is UpdateUiState.Downloading

        Panel {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(AppIcons.Update, contentDescription = null, tint = CobaltBlue, modifier = Modifier.size(19.dp))
                Spacer(Modifier.width(8.dp))
                Text("Atualizações", style = MaterialTheme.typography.titleMedium, color = CobaltText, modifier = Modifier.weight(1f))
                Pill("canal dev-latest", CobaltMuted, CobaltCardHigh)
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Versão instalada: v${BuildConfig.VERSION_NAME} (código ${BuildConfig.VERSION_CODE}). O APK novo é baixado do GitHub, conferido com SHA-256 e instalado por cima — histórico e ajustes são mantidos.",
                style = MaterialTheme.typography.bodySmall,
                color = CobaltMuted,
            )
            Spacer(Modifier.height(10.dp))

            when (state) {
                is UpdateUiState.Idle -> {
                    Text(
                        text = "Toque em Atualizar agora para consultar a release mais recente, baixar o APK e abrir o instalador do Android.",
                        style = MaterialTheme.typography.bodySmall,
                        color = CobaltText.copy(alpha = 0.9f),
                    )
                }
                is UpdateUiState.Checking -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = CobaltBlue)
                        Spacer(Modifier.width(8.dp))
                        Text("Consultando a release dev-latest no GitHub…", style = MaterialTheme.typography.bodySmall, color = CobaltText)
                    }
                }
                is UpdateUiState.UpToDate -> {
                    NoticeBox(
                        title = "Você está atualizado",
                        text = "A versão mais recente publicada no canal dev-latest é a v${state.versionName}.",
                        accent = CobaltGreen,
                        background = CobaltGreenSoft.copy(alpha = 0.4f),
                        icon = Icons.Filled.CheckCircle,
                    )
                }
                is UpdateUiState.Available -> {
                    NoticeBox(
                        title = "Nova versão v${state.info.versionName} disponível",
                        text = "Código ${state.info.versionCode} (instalado: ${BuildConfig.VERSION_CODE}) • ${state.info.apkName}",
                        accent = CobaltBlue,
                        background = Color(0x1A3B82F6),
                        icon = AppIcons.Update,
                    )
                    UpdateNotes(state.info.notes)
                }
                is UpdateUiState.Downloading -> {
                    Text(
                        text = "Baixando FixCobalt v${state.info.versionName}…",
                        style = MaterialTheme.typography.labelMedium,
                        color = CobaltText,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = progressLabel(state.downloaded, state.total),
                        style = MaterialTheme.typography.labelSmall,
                        color = CobaltMuted,
                    )
                    Spacer(Modifier.height(6.dp))
                    if (state.total > 0L) {
                        LinearProgressIndicator(
                            progress = { (state.downloaded.toFloat() / state.total.toFloat()).coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(999.dp)),
                            color = CobaltBlue,
                            trackColor = CobaltBorder,
                        )
                    } else {
                        LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(999.dp)),
                            color = CobaltBlue,
                            trackColor = CobaltBorder,
                        )
                    }
                }
                is UpdateUiState.ReadyToInstall -> {
                    if (state.needsPermission) {
                        NoticeBox(
                            title = "Permissão necessária",
                            text = "Para instalar a v${state.info.versionName}, permita \"instalar apps desconhecidos\" para o FixCobalt nas configurações do Android. Depois volte para este app e toque em Instalar atualização.",
                            accent = CobaltAmber,
                            background = CobaltAmberSoft.copy(alpha = 0.4f),
                            icon = Icons.Filled.Warning,
                        )
                    } else {
                        NoticeBox(
                            title = "Atualização pronta",
                            text = "FixCobalt v${state.info.versionName} baixado e verificado (SHA-256). Toque em Instalar atualização e confirme na tela do Android.",
                            accent = CobaltGreen,
                            background = CobaltGreenSoft.copy(alpha = 0.4f),
                            icon = Icons.Filled.CheckCircle,
                        )
                    }
                    UpdateNotes(state.info.notes)
                }
                is UpdateUiState.Installing -> {
                    NoticeBox(
                        title = "Instalador aberto",
                        text = "Confirme a instalação da v${state.info.versionName} na tela do sistema. Se fechou o instalador sem querer, toque em Abrir instalador novamente.",
                        accent = CobaltBlue,
                        background = Color(0x1A3B82F6),
                        icon = Icons.Filled.Info,
                    )
                }
                is UpdateUiState.Failed -> {
                    NoticeBox(
                        title = "Não foi possível atualizar",
                        text = state.message,
                        accent = CobaltRed,
                        background = CobaltRedSoft.copy(alpha = 0.55f),
                        icon = Icons.Filled.Warning,
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            // Botão principal "Atualizar agora" muda conforme o estado do fluxo.
            val actionLabel: String
            val actionEnabled: Boolean
            val actionLoading: Boolean
            val action: () -> Unit
            when (state) {
                is UpdateUiState.Checking -> {
                    actionLabel = "Verificando…"
                    actionEnabled = false
                    actionLoading = true
                    action = {}
                }
                is UpdateUiState.Downloading -> {
                    actionLabel = "Baixando atualização…"
                    actionEnabled = false
                    actionLoading = true
                    action = {}
                }
                is UpdateUiState.ReadyToInstall -> {
                    if (state.needsPermission) {
                        actionLabel = "Permitir instalação"
                        actionEnabled = true
                        actionLoading = false
                        action = { vm.openInstallPermissionSettings() }
                    } else {
                        actionLabel = "Instalar atualização"
                        actionEnabled = true
                        actionLoading = false
                        action = { vm.updateNow() }
                    }
                }
                is UpdateUiState.Installing -> {
                    actionLabel = "Abrir instalador novamente"
                    actionEnabled = true
                    actionLoading = false
                    action = { vm.updateNow() }
                }
                is UpdateUiState.Available -> {
                    actionLabel = "Atualizar agora"
                    actionEnabled = true
                    actionLoading = false
                    action = { vm.updateNow() }
                }
                is UpdateUiState.Failed -> {
                    actionLabel = "Tentar novamente"
                    actionEnabled = true
                    actionLoading = false
                    action = { vm.updateNow() }
                }
                is UpdateUiState.UpToDate, is UpdateUiState.Idle -> {
                    actionLabel = "Atualizar agora"
                    actionEnabled = true
                    actionLoading = false
                    action = { vm.updateNow() }
                }
            }
            PrimaryButton(
                text = actionLabel,
                icon = AppIcons.Update,
                onClick = action,
                enabled = actionEnabled,
                loading = actionLoading,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SecondaryButton(
                    text = "Verificar",
                    icon = Icons.Filled.Refresh,
                    onClick = { vm.checkForUpdates(autoDownload = false) },
                    enabled = !busy && state !is UpdateUiState.ReadyToInstall && state !is UpdateUiState.Installing,
                    modifier = Modifier.weight(1f),
                )
                SecondaryButton(
                    text = "Ver no GitHub",
                    icon = AppIcons.OpenExternal,
                    onClick = {
                        openUrl(context, "https://github.com/${BuildConfig.GITHUB_REPO}/releases/tag/dev-latest", notify)
                    },
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Fonte: github.com/${BuildConfig.GITHUB_REPO} • release dev-latest • upbridge.json com versionCode, versionName, APK e SHA-256. A mesma chave de assinatura é usada em todas as versões.",
                style = MaterialTheme.typography.labelSmall,
                color = CobaltMuted.copy(alpha = 0.9f),
            )
        }

        // ------------------------------------------------------------------
        // Instância Cobalt
        // ------------------------------------------------------------------
        Panel {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(AppIcons.Cloud, contentDescription = null, tint = CobaltBlue, modifier = Modifier.size(19.dp))
                Spacer(Modifier.width(8.dp))
                Text("Instância Cobalt (opcional)", style = MaterialTheme.typography.titleMedium, color = CobaltText)
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                val own = vm.savedCobaltUrl.isNotBlank()
                Pill(
                    text = if (own) "Instância própria" else "Fallback público",
                    color = if (own) CobaltGreen else CobaltAmber,
                    background = (if (own) CobaltGreen else CobaltAmber).copy(alpha = 0.16f),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (own) hostOf(vm.savedCobaltUrl) else "rue-cobalt.xenon.zone + outras",
                    style = MaterialTheme.typography.labelSmall,
                    color = CobaltMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Usada para YouTube, Shorts e sites genéricos (protocolo da API Cobalt v10). Deixe em branco para usar as instâncias públicas de fallback — elas mudam com frequência, podem exigir API key/Turnstile ou sair do ar. Para mais estabilidade, aponte para uma instância própria. A API key fica somente neste aparelho e nunca é enviada para nós.",
                style = MaterialTheme.typography.bodySmall,
                color = CobaltMuted,
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = vm.cobaltUrlField,
                onValueChange = { vm.cobaltUrlField = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("URL da instância Cobalt") },
                placeholder = { Text("https://sua-instancia-cobalt.exemplo/") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Next),
                colors = fixTextFieldColors(),
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = vm.cobaltKeyField,
                onValueChange = { vm.cobaltKeyField = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("API key (se a instância exigir)") },
                placeholder = { Text("Opcional") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                trailingIcon = {
                    Text(
                        text = if (showKey) "Ocultar" else "Mostrar",
                        style = MaterialTheme.typography.labelSmall,
                        color = CobaltBlue,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { showKey = !showKey }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                    )
                },
                colors = fixTextFieldColors(),
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PrimaryButton(
                    text = "Salvar",
                    icon = Icons.Filled.CheckCircle,
                    onClick = {
                        val error = vm.saveCobaltSettings()
                        if (error == null) {
                            notify("Configurações do Cobalt salvas.")
                        } else {
                            notify(error)
                        }
                    },
                    modifier = Modifier.weight(1f),
                )
                SecondaryButton(
                    text = "Limpar campos",
                    onClick = { vm.clearCobaltFields() },
                    enabled = vm.cobaltUrlField.isNotEmpty() || vm.cobaltKeyField.isNotEmpty(),
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Dica: use sempre https://. Ao salvar, a próxima resolução já usa a instância configurada; se ela falhar, o app tenta as instâncias públicas de fallback e mostra o erro real de cada uma.",
                style = MaterialTheme.typography.labelSmall,
                color = CobaltMuted,
            )
        }

        // ------------------------------------------------------------------
        // Comportamento
        // ------------------------------------------------------------------
        Panel {
            SettingSwitchRow(
                title = "Baixar automaticamente",
                subtitle = "baixa a opção principal assim que um link é resolvido",
                checked = vm.autoDownload,
                onCheckedChange = { vm.updateAutoDownload(it) },
            )
        }

        // ------------------------------------------------------------------
        // Tutorial, legal e privacidade
        // ------------------------------------------------------------------
        Panel {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(AppIcons.Shield, contentDescription = null, tint = CobaltBlue, modifier = Modifier.size(19.dp))
                Spacer(Modifier.width(8.dp))
                Text("Tutorial e legal", style = MaterialTheme.typography.titleMedium, color = CobaltText)
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(CobaltBgElevated)
                    .border(1.dp, CobaltBorder, RoundedCornerShape(12.dp))
                    .clickable { showTutorial = true }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "Tutorial do FixCobalt — v${BuildConfig.VERSION_NAME}",
                        style = MaterialTheme.typography.titleSmall,
                        color = CobaltText,
                    )
                    Text(
                        text = "Passo a passo de uso, compartilhamento, download, Cobalt e atualização. Revisado a cada versão.",
                        style = MaterialTheme.typography.bodySmall,
                        color = CobaltMuted,
                    )
                }
                Spacer(Modifier.width(8.dp))
                Icon(AppIcons.OpenExternal, contentDescription = "Abrir tutorial", tint = CobaltBlue, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = "Direitos autorais e uso pessoal",
                style = MaterialTheme.typography.titleSmall,
                color = CobaltText,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = "O FixCobalt não hospeda vídeos nem remove DRM. Ele apenas consulta APIs e links públicos para baixar conteúdo que você tem direito de usar (conteúdo próprio, domínio público, licença aberta ou autorização do autor). Respeite os Termos de Uso de cada plataforma e a legislação de direitos autorais do seu país; não redistribua conteúdo de terceiros sem permissão.",
                style = MaterialTheme.typography.bodySmall,
                color = CobaltMuted,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = "Privacidade",
                style = MaterialTheme.typography.titleSmall,
                color = CobaltText,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = "Histórico (máx. 40 itens), ajustes e API key ficam somente neste aparelho, em armazenamento privado do app. Nada é enviado para servidores do desenvolvedor. Os links consultados vão para os motores escolhidos (APIs públicas FixEmbed, Cobalt configurado/público ou servidor do arquivo) e o GitHub é acessado apenas para verificar e baixar atualizações.",
                style = MaterialTheme.typography.bodySmall,
                color = CobaltMuted,
            )
        }

        // ------------------------------------------------------------------
        // Sobre
        // ------------------------------------------------------------------
        Panel {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Info, contentDescription = null, tint = CobaltBlue, modifier = Modifier.size(19.dp))
                Spacer(Modifier.width(8.dp))
                Text("Sobre", style = MaterialTheme.typography.titleMedium, color = CobaltText)
            }
            Spacer(Modifier.height(8.dp))
            InfoRow("Aplicativo", "FixCobalt Mobile v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
            InfoRow("Núcleo", "Rust ${Core.version()} via JNI (arm64-v8a, armeabi-v7a, x86_64)")
            InfoRow("Interface", "Kotlin + Jetpack Compose • sem WebView")
            InfoRow("Android", "10 ou superior (API 29+)")
            InfoRow(
                label = "Repositório",
                value = "github.com/${BuildConfig.GITHUB_REPO}",
                onClick = { openUrl(context, "https://github.com/${BuildConfig.GITHUB_REPO}", notify) },
            )
            InfoRow(
                label = "Releases",
                value = "github.com/${BuildConfig.GITHUB_REPO}/releases",
                onClick = { openUrl(context, "https://github.com/${BuildConfig.GITHUB_REPO}/releases", notify) },
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Versão para celular do FixCobalt do PC. Motores, domínios FixEmbed e repositórios de terceiros estão citados nas abas Motores e FixEmbed. Ícones Material (Apache 2.0).",
                style = MaterialTheme.typography.labelSmall,
                color = CobaltMuted,
            )
        }
    }

    if (showTutorial) {
        TutorialDialog(onClose = { showTutorial = false })
    }
}

@Composable
private fun UpdateNotes(notes: String) {
    val clean = notes.trim()
    if (clean.isEmpty()) return
    Spacer(Modifier.height(8.dp))
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(CobaltBgElevated)
            .border(1.dp, CobaltBorder, RoundedCornerShape(12.dp))
            .padding(10.dp),
    ) {
        Text(
            text = "NOTAS DA VERSÃO",
            style = MaterialTheme.typography.labelSmall,
            color = CobaltMuted,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.6.sp,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = clean,
            style = MaterialTheme.typography.bodySmall,
            color = CobaltText.copy(alpha = 0.9f),
            maxLines = 12,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun InfoRow(label: String, value: String, onClick: (() -> Unit)? = null) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (onClick != null) {
                    Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onClick)
                } else {
                    Modifier
                }
            )
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = CobaltMuted,
            modifier = Modifier.width(92.dp),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = if (onClick != null) CobaltBlue else CobaltText,
            modifier = Modifier.weight(1f),
        )
    }
}

private fun hostOf(url: String): String = runCatching {
    Uri.parse(url).host
}.getOrNull()?.takeIf { it.isNotBlank() } ?: url
