package com.fixcobalt.app.ui

import android.view.ViewGroup
import android.widget.MediaController
import android.widget.VideoView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.fixcobalt.app.FixCobaltViewModel
import com.fixcobalt.app.core.Core
import com.fixcobalt.app.core.DownloadOption
import com.fixcobalt.app.core.MediaResult

@Composable
fun SaveScreen(vm: FixCobaltViewModel, notify: (String) -> Unit) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val platform = remember(vm.input) { Core.detectPlatform(vm.input) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(top = 8.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ScreenTitle(
            title = "baixador universal",
            subtitle = "cole ou compartilhe um link. sem anúncios nem rastreadores; usa resolvedores externos para extrair a mídia.",
        )

        // ------------------------------------------------------------------
        // Entrada do link + ações
        // ------------------------------------------------------------------
        Panel {
            OutlinedTextField(
                value = vm.input,
                onValueChange = { vm.input = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = {
                    Text(
                        text = "Cole o link do vídeo ou o texto compartilhado…",
                        color = CobaltMuted.copy(alpha = 0.7f),
                        fontSize = 14.sp,
                    )
                },
                trailingIcon = {
                    if (vm.input.isNotEmpty()) {
                        IconButton(onClick = { vm.input = "" }) {
                            Icon(Icons.Filled.Close, contentDescription = "Limpar campo", tint = CobaltMuted)
                        }
                    }
                },
                minLines = 2,
                maxLines = 4,
                shape = RoundedCornerShape(12.dp),
                colors = fixTextFieldColors(),
            )
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (platform != null) {
                    Pill("Plataforma: ${platform.name}", CobaltBlue, Color(0x263B82F6))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "detecção local",
                        style = MaterialTheme.typography.labelSmall,
                        color = CobaltMuted,
                    )
                } else {
                    Text(
                        text = "Nenhum link detectado ainda",
                        style = MaterialTheme.typography.labelSmall,
                        color = CobaltMuted,
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SecondaryButton(
                    text = "Colar",
                    icon = AppIcons.Clipboard,
                    onClick = {
                        val text = clipboard.getText()?.text
                        if (text.isNullOrBlank()) {
                            notify("A área de transferência está vazia. Copie o link no app de origem primeiro.")
                        } else {
                            vm.pasteText(text)
                        }
                    },
                    modifier = Modifier.weight(1f),
                )
                PrimaryButton(
                    text = if (vm.resolving) "Resolvendo…" else "Resolver",
                    icon = AppIcons.Bolt,
                    onClick = { vm.resolve() },
                    enabled = !vm.resolving && vm.input.isNotBlank(),
                    loading = vm.resolving,
                    modifier = Modifier.weight(1.35f),
                )
            }
        }

        // ------------------------------------------------------------------
        // Modo, qualidade e download automático
        // ------------------------------------------------------------------
        Panel {
            Text(
                text = "MODO",
                style = MaterialTheme.typography.labelSmall,
                color = CobaltMuted,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.6.sp,
            )
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ModeChip("Automático", "auto", vm, Modifier.weight(1f))
                ModeChip("Áudio", "audio", vm, Modifier.weight(1f))
                ModeChip("Sem som", "mute", vm, Modifier.weight(1f))
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = "QUALIDADE",
                style = MaterialTheme.typography.labelSmall,
                color = CobaltMuted,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.6.sp,
            )
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(
                    "max" to "Máx (HD/4K)",
                    "1080" to "1080p",
                    "720" to "720p",
                    "480" to "480p",
                    "360" to "360p",
                ).forEach { (value, label) ->
                    SelectableChip(
                        label = label,
                        selected = vm.quality == value,
                        onClick = { vm.quality = value },
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { vm.updateAutoDownload(!vm.autoDownload) },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Baixar automaticamente", style = MaterialTheme.typography.titleSmall, color = CobaltText)
                    Text(
                        text = "baixa a opção principal assim que o link for resolvido",
                        style = MaterialTheme.typography.bodySmall,
                        color = CobaltMuted,
                    )
                }
                Spacer(Modifier.width(10.dp))
                Switch(
                    checked = vm.autoDownload,
                    onCheckedChange = { vm.updateAutoDownload(it) },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = CobaltBlue,
                        checkedBorderColor = CobaltBlue,
                        uncheckedThumbColor = CobaltMuted,
                        uncheckedTrackColor = CobaltCardHigh,
                        uncheckedBorderColor = CobaltBorder,
                    ),
                )
            }
        }

        // ------------------------------------------------------------------
        // Estados: carregando / erro / vazio / resultado
        // ------------------------------------------------------------------
        if (vm.resolving) {
            Panel(background = CobaltBgElevated) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = CobaltBlue)
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text("Consultando API FixEmbed…", style = MaterialTheme.typography.titleSmall, color = CobaltText)
                        Text(
                            text = "roteando pelo motor da plataforma detectada",
                            style = MaterialTheme.typography.bodySmall,
                            color = CobaltMuted,
                        )
                    }
                }
            }
        }

        vm.error?.let { message ->
            NoticeBox(
                title = "Não foi possível resolver",
                text = message,
                accent = CobaltRed,
                background = CobaltRedSoft.copy(alpha = 0.55f),
            )
        }

        val result = vm.result
        if (result != null) {
            ResultCard(vm, result, notify)
        } else if (!vm.resolving && vm.error == null) {
            EmptyIntroCard()
        }
    }
}

@Composable
private fun ModeChip(label: String, value: String, vm: FixCobaltViewModel, modifier: Modifier = Modifier) {
    val selected = vm.mode == value
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) Color(0x333B82F6) else CobaltBgElevated)
            .border(1.dp, if (selected) CobaltBlue else CobaltBorder, RoundedCornerShape(10.dp))
            .clickable { vm.mode = value }
            .padding(vertical = 9.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = if (selected) Color(0xFFBFDBFE) else CobaltMuted,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
        )
    }
}

@Composable
private fun EmptyIntroCard() {
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0x263B82F6)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(AppIcons.Bolt, contentDescription = null, tint = CobaltBlue, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.width(10.dp))
            Column {
                Text("Pronto para baixar", style = MaterialTheme.typography.titleMedium, color = CobaltText)
                Text(
                    text = "Compartilhe um link de qualquer app direto para o FixCobalt ou cole aqui.",
                    style = MaterialTheme.typography.bodySmall,
                    color = CobaltMuted,
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        Text(
            text = "PLATAFORMAS COM MOTOR DEDICADO",
            style = MaterialTheme.typography.labelSmall,
            color = CobaltMuted,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.6.sp,
        )
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            listOf("X / Twitter", "TikTok", "Reddit", "Bluesky", "Instagram", "YouTube & Shorts").forEach {
                Pill(it, Color(0xFFE4E4E7), CobaltCardHigh)
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Outros sites (SoundCloud, Vimeo, Twitch Clips, Pinterest, Bilibili…) passam pela API do Cobalt — configure uma instância própria em Ajustes para mais estabilidade. Links diretos (.mp4, .mp3, .webm…) também funcionam.",
            style = MaterialTheme.typography.bodySmall,
            color = CobaltMuted,
        )
    }
}

@Composable
private fun ResultCard(vm: FixCobaltViewModel, result: MediaResult, notify: (String) -> Unit) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var showVideo by remember(result.previewUrl) { mutableStateOf(false) }

    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Pill(result.platform, Color(0xFFBFDBFE), Color(0x333B82F6))
            Spacer(Modifier.width(8.dp))
            Text(
                text = result.engine,
                style = MaterialTheme.typography.labelSmall,
                color = CobaltMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        }

        if (result.author.isNotBlank() || result.avatar.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(CobaltCardHigh),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = result.author.trim().removePrefix("@").take(1).uppercase().ifEmpty { "?" },
                        color = CobaltBlue,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                    )
                    if (result.avatar.isNotBlank()) {
                        AsyncImage(
                            model = result.avatar,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.matchParentSize(),
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = result.author,
                    style = MaterialTheme.typography.titleSmall,
                    color = CobaltText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        if (result.title.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = result.title,
                style = MaterialTheme.typography.bodyMedium,
                color = CobaltText.copy(alpha = 0.92f),
                maxLines = 5,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Spacer(Modifier.height(12.dp))
        PreviewBox(result) { showVideo = true }

        // Link FixEmbed
        val fixLink = result.fixEmbedUrl.ifBlank { vm.resolvedLink }
        Spacer(Modifier.height(12.dp))
        Text(
            text = "LINK FIXEMBED",
            style = MaterialTheme.typography.labelSmall,
            color = CobaltMuted,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.6.sp,
        )
        Spacer(Modifier.height(4.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(CobaltBgElevated)
                .border(1.dp, CobaltBorder, RoundedCornerShape(10.dp))
                .padding(start = 10.dp, end = 2.dp, top = 2.dp, bottom = 2.dp),
        ) {
            Text(
                text = fixLink,
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFF93C5FD),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            IconAction(
                icon = AppIcons.Copy,
                contentDescription = "Copiar link FixEmbed",
                onClick = {
                    copyToClipboard(clipboard, fixLink)
                    notify("Link FixEmbed copiado.")
                },
            )
            IconAction(
                icon = AppIcons.OpenExternal,
                contentDescription = "Abrir link FixEmbed",
                onClick = { openUrl(context, fixLink, notify) },
            )
        }

        // Ações principais
        val primary = result.downloads.firstOrNull { it.primary } ?: result.downloads.firstOrNull()
        val busy = vm.downloadingUrl != null
        Spacer(Modifier.height(12.dp))
        PrimaryButton(
            text = if (busy) "Baixando…" else "Baixar mídia",
            icon = AppIcons.Download,
            onClick = {
                if (primary != null) vm.startDownload(primary) else notify("Nenhuma mídia disponível para baixar.")
            },
            enabled = primary != null && !busy,
            loading = busy,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(8.dp))
        SecondaryButton(
            text = "Copiar link corrigido",
            icon = AppIcons.Copy,
            onClick = {
                copyToClipboard(clipboard, fixLink)
                notify("Link corrigido copiado.")
            },
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "Abrir link original",
                style = MaterialTheme.typography.labelMedium,
                color = CobaltBlue,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { openUrl(context, vm.resolvedLink.ifBlank { result.fixEmbedUrl }, notify) }
                    .padding(horizontal = 8.dp, vertical = 6.dp),
            )
            Text(
                text = "Abrir FixEmbed no navegador",
                style = MaterialTheme.typography.labelMedium,
                color = CobaltBlue,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { openUrl(context, fixLink, notify) }
                    .padding(horizontal = 8.dp, vertical = 6.dp),
            )
        }

        // Progresso do download
        val activeUrl = vm.downloadingUrl
        if (activeUrl != null) {
            Spacer(Modifier.height(10.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(CobaltBgElevated)
                    .border(1.dp, CobaltBorder, RoundedCornerShape(12.dp))
                    .padding(10.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = CobaltBlue)
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = "Baixando: ${vm.downloadLabel}",
                            style = MaterialTheme.typography.labelMedium,
                            color = CobaltText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = progressLabel(vm.downloadDone, vm.downloadTotal),
                            style = MaterialTheme.typography.labelSmall,
                            color = CobaltMuted,
                        )
                    }
                    Text(
                        text = "Cancelar",
                        style = MaterialTheme.typography.labelMedium,
                        color = CobaltRed,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { vm.cancelDownload() }
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                    )
                }
                Spacer(Modifier.height(8.dp))
                if (vm.downloadTotal > 0L) {
                    LinearProgressIndicator(
                        progress = { (vm.downloadDone.toFloat() / vm.downloadTotal.toFloat()).coerceIn(0f, 1f) },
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
        }

        // Mídia salva
        val saved = vm.savedMedia
        if (saved != null) {
            Spacer(Modifier.height(10.dp))
            NoticeBox(
                title = "Mídia salva",
                text = "${saved.relativeFolder}/${saved.displayName} • ${formatBytes(saved.sizeBytes)}",
                accent = CobaltGreen,
                background = CobaltGreenSoft.copy(alpha = 0.5f),
                icon = Icons.Filled.CheckCircle,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SecondaryButton(
                        text = "Abrir",
                        icon = AppIcons.OpenExternal,
                        onClick = { openSavedMedia(context, saved, notify) },
                        modifier = Modifier.weight(1f),
                    )
                    SecondaryButton(
                        text = "Copiar caminho",
                        icon = AppIcons.Copy,
                        onClick = {
                            copyToClipboard(clipboard, "${saved.relativeFolder}/${saved.displayName}")
                            notify("Caminho do arquivo copiado.")
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        // Erro de download
        vm.downloadError?.let { message ->
            Spacer(Modifier.height(10.dp))
            NoticeBox(
                title = "Falha no download",
                text = message,
                accent = CobaltRed,
                background = CobaltRedSoft.copy(alpha = 0.55f),
            ) {
                SecondaryButton(
                    text = "Fechar aviso",
                    onClick = { vm.downloadError = null },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        // Opções de download
        Spacer(Modifier.height(14.dp))
        Text(
            text = "OPÇÕES DE DOWNLOAD (${result.downloads.size})",
            style = MaterialTheme.typography.labelSmall,
            color = CobaltMuted,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.6.sp,
        )
        Spacer(Modifier.height(8.dp))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            result.downloads.forEach { option ->
                DownloadOptionRow(vm, option)
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Os arquivos vão para Movies/FixCobalt (vídeos), Pictures/FixCobalt (imagens), Music/FixCobalt (áudios) ou Download/FixCobalt (outros). Baixe apenas conteúdo que você tem direito de usar.",
            style = MaterialTheme.typography.labelSmall,
            color = CobaltMuted.copy(alpha = 0.85f),
        )
    }

    if (showVideo) {
        VideoPreviewDialog(url = result.previewUrl, onDismiss = { showVideo = false })
    }
}

@Composable
private fun PreviewBox(result: MediaResult, onPlay: () -> Unit) {
    val canPlay = result.previewType == "video" &&
        result.previewUrl.startsWith("http") &&
        !result.previewUrl.contains(".m3u8")
    val imageUrl = when {
        result.thumbnail.isNotBlank() -> result.thumbnail
        result.previewType == "image" && result.previewUrl.startsWith("http") -> result.previewUrl
        else -> ""
    }
    val gradient = Brush.linearGradient(listOf(Color(0xFF141420), Color(0xFF1E1E32)))
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .clip(RoundedCornerShape(12.dp))
            .background(gradient)
            .then(if (canPlay) Modifier.clickable(onClick = onPlay) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        if (imageUrl.isNotBlank()) {
            AsyncImage(
                model = imageUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize(),
            )
        }
        if (canPlay) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(Color(0x99000000)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = "Reproduzir prévia",
                    tint = Color.White,
                    modifier = Modifier.size(32.dp),
                )
            }
            Box(modifier = Modifier.align(Alignment.TopStart).padding(8.dp)) {
                Pill("Prévia", Color.White, Color(0x99000000))
            }
        }
        if (imageUrl.isBlank() && !canPlay) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(AppIcons.Movie, contentDescription = null, tint = CobaltMuted, modifier = Modifier.size(32.dp))
                Spacer(Modifier.height(4.dp))
                Text("Prévia indisponível para esta mídia", style = MaterialTheme.typography.labelSmall, color = CobaltMuted)
            }
        }
    }
}

@Composable
private fun DownloadOptionRow(vm: FixCobaltViewModel, option: DownloadOption) {
    val isDownloadingThis = vm.downloadingUrl == option.url
    val isSavedThis = vm.savedForUrl == option.url && vm.savedMedia != null
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(CobaltBgElevated)
            .border(
                width = 1.dp,
                color = if (option.primary) CobaltBlue.copy(alpha = 0.55f) else CobaltBorder,
                shape = RoundedCornerShape(12.dp),
            )
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = typeIcon(option.type),
            contentDescription = null,
            tint = typeColor(option.type),
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = option.label,
                style = MaterialTheme.typography.titleSmall,
                color = CobaltText,
                fontSize = 13.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = option.ext.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = CobaltBlue,
                    fontWeight = FontWeight.SemiBold,
                )
                option.qualityHeight?.let { height ->
                    Text("  •  ${height}p", style = MaterialTheme.typography.labelSmall, color = CobaltMuted)
                }
                if (option.primary) {
                    Text("  •  recomendado", style = MaterialTheme.typography.labelSmall, color = CobaltGreen)
                }
                if (isSavedThis) {
                    Text("  •  salvo", style = MaterialTheme.typography.labelSmall, color = CobaltGreen)
                }
            }
        }
        Spacer(Modifier.width(8.dp))
        SmallButton(
            text = "Baixar",
            icon = AppIcons.Download,
            onClick = { vm.startDownload(option) },
            enabled = vm.downloadingUrl == null,
            loading = isDownloadingThis,
            primary = option.primary,
        )
    }
}

private fun typeIcon(type: String): ImageVector = when (type) {
    "audio" -> AppIcons.Music
    "image" -> AppIcons.Image
    "video" -> AppIcons.Movie
    else -> AppIcons.Download
}

private fun typeColor(type: String): Color = when (type) {
    "audio" -> CobaltGreen
    "image" -> CobaltAmber
    else -> CobaltBlue
}

@Composable
private fun VideoPreviewDialog(url: String, onDismiss: () -> Unit) {
    var videoView by remember { mutableStateOf<VideoView?>(null) }
    DisposableEffect(Unit) {
        onDispose { videoView?.stopPlayback() }
    }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Color.Black)
                .border(1.dp, CobaltBorder, RoundedCornerShape(16.dp))
                .padding(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.Black),
            ) {
                AndroidView(
                    modifier = Modifier.matchParentSize(),
                    factory = { ctx ->
                        VideoView(ctx).apply {
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT,
                            )
                            val controller = MediaController(ctx)
                            controller.setAnchorView(this)
                            setMediaController(controller)
                            setOnPreparedListener { mp ->
                                mp.isLooping = true
                                start()
                            }
                            setOnErrorListener { _, _, _ -> true }
                            setVideoPath(url)
                            videoView = this
                        }
                    },
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Prévia do vídeo (se não carregar, use Baixar mídia)",
                    color = Color.White.copy(alpha = 0.86f),
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 4.dp),
                )
                Spacer(Modifier.width(8.dp))
                SecondaryButton(text = "Fechar", onClick = onDismiss)
            }
        }
    }
}
