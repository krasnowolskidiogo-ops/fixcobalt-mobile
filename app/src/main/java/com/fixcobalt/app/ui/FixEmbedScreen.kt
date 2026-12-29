package com.fixcobalt.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fixcobalt.app.FixCobaltViewModel
import com.fixcobalt.app.core.Core

private data class DomainRow(
    val platform: String,
    val primary: List<String>,
    val alternatives: List<String>,
    val repo: String,
    val repoUrl: String?,
)

private val domainRows = listOf(
    DomainRow(
        platform = "X / Twitter",
        primary = listOf("fxtwitter.com", "fixupx.com"),
        alternatives = listOf("vxtwitter.com", "twittpr.com"),
        repo = "FixTweet/FxTwitter",
        repoUrl = "https://github.com/FixTweet/FxTwitter",
    ),
    DomainRow(
        platform = "TikTok",
        primary = listOf("vxtiktok.com"),
        alternatives = listOf("tnktok.com", "tfxktok.com"),
        repo = "dylanpdx/vxtiktok",
        repoUrl = "https://github.com/dylanpdx/vxtiktok",
    ),
    DomainRow(
        platform = "Instagram",
        primary = listOf("ddinstagram.com"),
        alternatives = listOf("instafix.app", "kkinstagram.com"),
        repo = "Wikidepia/InstaFix",
        repoUrl = "https://github.com/Wikidepia/InstaFix",
    ),
    DomainRow(
        platform = "Reddit / redd.it",
        primary = listOf("rxddit.com"),
        alternatives = listOf("vxreddit.com"),
        repo = "MinnDevelopment/fxreddit",
        repoUrl = "https://github.com/MinnDevelopment/fxreddit",
    ),
    DomainRow(
        platform = "Bluesky",
        primary = listOf("fxbsky.app"),
        alternatives = listOf("vxbsky.app", "bskyx.app"),
        repo = "FxEmbed (FxBsky / VxBsky)",
        repoUrl = "https://github.com/FxEmbed/FxEmbed",
    ),
    DomainRow(
        platform = "YouTube",
        primary = listOf("koutube.com"),
        alternatives = emptyList(),
        repo = "FixEmbed (Koutube)",
        repoUrl = null,
    ),
)

@Composable
fun FixEmbedScreen(vm: FixCobaltViewModel, notify: (String) -> Unit) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var text by remember { mutableStateOf("") }
    val links = remember(text) { Core.fixEmbedLinks(text) }
    val platform = remember(text) { Core.detectPlatform(text) }
    val hasLink = remember(text) { Core.extractUrl(text).isNotEmpty() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(top = 8.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ScreenTitle(
            title = "FixEmbed",
            subtitle = "gerador & preview offline: transforme links em embeds com vídeo direto para Discord, Telegram e WhatsApp.",
        )

        Panel {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = {
                    Text(
                        text = "Cole um link do X, TikTok, Instagram, Reddit, Bluesky ou YouTube…",
                        color = CobaltMuted.copy(alpha = 0.7f),
                        fontSize = 14.sp,
                    )
                },
                trailingIcon = {
                    if (text.isNotEmpty()) {
                        IconButton(onClick = { text = "" }) {
                            Icon(Icons.Filled.Close, contentDescription = "Limpar", tint = CobaltMuted)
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
                    Pill(platform.name, CobaltBlue, Color(0x263B82F6))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "conversão local, sem usar a internet",
                        style = MaterialTheme.typography.labelSmall,
                        color = CobaltMuted,
                    )
                } else {
                    Text(
                        text = "A detecção e a conversão acontecem no próprio aparelho.",
                        style = MaterialTheme.typography.labelSmall,
                        color = CobaltMuted,
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SecondaryButton(
                    text = "Colar",
                    icon = AppIcons.Clipboard,
                    onClick = {
                        val pasted = clipboard.getText()?.text
                        if (pasted.isNullOrBlank()) {
                            notify("A área de transferência está vazia.")
                        } else {
                            text = pasted
                        }
                    },
                    modifier = Modifier.weight(1f),
                )
                SecondaryButton(
                    text = "Limpar",
                    icon = Icons.Filled.Close,
                    onClick = { text = "" },
                    enabled = text.isNotEmpty(),
                    modifier = Modifier.weight(1f),
                )
            }
        }

        when {
            text.isBlank() -> {
                NoticeBox(
                    title = "Como funciona",
                    text = "Cole um link original (ex.: x.com/usuario/status/123) e o FixEmbed gera os domínios alternativos que exibem o vídeo direto no Discord, Telegram, WhatsApp e X. O link original nunca é alterado.",
                    accent = CobaltBlue,
                    background = Color(0x1A3B82F6),
                    icon = AppIcons.Link,
                )
            }
            links.isEmpty() && hasLink -> {
                NoticeBox(
                    title = "Nenhum domínio FixEmbed reconhecido",
                    text = "Este link não pertence a uma plataforma com domínio FixEmbed conhecido (X/Twitter, TikTok, Instagram, Reddit, Bluesky ou YouTube). Ele ainda pode ser resolvido na aba Salvar.",
                    accent = CobaltAmber,
                    background = CobaltAmberSoft.copy(alpha = 0.4f),
                    icon = Icons.Filled.Close,
                )
            }
            links.isNotEmpty() -> {
                Text(
                    text = "LINKS GERADOS (${links.size})",
                    style = MaterialTheme.typography.labelSmall,
                    color = CobaltMuted,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.6.sp,
                )
                links.forEach { link ->
                    Panel(background = CobaltCard) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = AppIcons.Link,
                                contentDescription = null,
                                tint = CobaltBlue,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = link.label,
                                style = MaterialTheme.typography.titleSmall,
                                color = CobaltText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = link.url,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF93C5FD),
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SmallButton(
                                text = "Copiar",
                                icon = AppIcons.Copy,
                                primary = true,
                                onClick = {
                                    copyToClipboard(clipboard, link.url)
                                    notify("\"${link.label}\" copiado.")
                                },
                            )
                            SmallButton(
                                text = "Abrir",
                                icon = AppIcons.OpenExternal,
                                onClick = { openUrl(context, link.url, notify) },
                            )
                        }
                    }
                }
            }
        }

        // Tabela de domínios
        Panel {
            Text("Tabela de domínios FixEmbed suportados", style = MaterialTheme.typography.titleMedium, color = CobaltText)
            Spacer(Modifier.height(2.dp))
            Text(
                text = "Toque em um domínio para copiar https://dominio. Em cada plataforma, o domínio principal aparece em destaque.",
                style = MaterialTheme.typography.bodySmall,
                color = CobaltMuted,
            )
            Spacer(Modifier.height(10.dp))
            domainRows.forEachIndexed { index, row ->
                if (index > 0) {
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 10.dp),
                        thickness = 1.dp,
                        color = CobaltBorder,
                    )
                }
                Text(row.platform, style = MaterialTheme.typography.titleSmall, color = CobaltText)
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    row.primary.forEach { domain ->
                        DomainChip(domain = domain, primary = true) {
                            copyToClipboard(clipboard, "https://$domain")
                            notify("https://$domain copiado.")
                        }
                    }
                    row.alternatives.forEach { domain ->
                        DomainChip(domain = domain, primary = false) {
                            copyToClipboard(clipboard, "https://$domain")
                            notify("https://$domain copiado.")
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Repositório: ${row.repo}",
                        style = MaterialTheme.typography.labelSmall,
                        color = CobaltMuted,
                        modifier = Modifier.weight(1f),
                    )
                    if (row.repoUrl != null) {
                        SmallButton(
                            text = "GitHub",
                            icon = AppIcons.OpenExternal,
                            onClick = { openUrl(context, row.repoUrl, notify) },
                        )
                    }
                }
            }
        }

        NoticeBox(
            title = "Serviços de terceiros",
            text = "Os domínios FixEmbed são projetos open-source independentes deste app e podem mudar ou sair do ar sem aviso. O FixCobalt apenas monta os links; nenhum conteúdo é hospedado aqui.",
            accent = CobaltAmber,
            background = CobaltAmberSoft.copy(alpha = 0.35f),
            icon = AppIcons.Globe,
        )
    }
}

@Composable
private fun DomainChip(domain: String, primary: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(if (primary) Color(0x263B82F6) else CobaltCardHigh)
            .border(1.dp, if (primary) CobaltBlue.copy(alpha = 0.7f) else CobaltBorder, RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        Text(
            text = domain,
            style = MaterialTheme.typography.labelMedium,
            color = if (primary) Color(0xFFBFDBFE) else CobaltMuted,
            fontWeight = if (primary) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
        )
    }
}
