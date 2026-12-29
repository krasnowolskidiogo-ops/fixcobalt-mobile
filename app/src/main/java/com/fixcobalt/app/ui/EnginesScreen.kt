package com.fixcobalt.app.ui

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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fixcobalt.app.AppTab
import com.fixcobalt.app.FixCobaltViewModel

private data class EngineInfo(
    val icon: ImageVector,
    val name: String,
    val role: String,
    val tint: Color,
    val description: String,
    val repo: String?,
)

private val engines = listOf(
    EngineInfo(
        icon = AppIcons.Bolt,
        name = "FixTweet / FxTwitter API",
        role = "Principal",
        tint = CobaltBlue,
        description = "Extração direta de vídeos MP4 em várias resoluções, GIFs, fotos e posts com múltiplas mídias do X/Twitter via api.fxtwitter.com. É o primeiro motor usado em links x.com e twitter.com.",
        repo = "FixTweet/FxTwitter",
    ),
    EngineInfo(
        icon = AppIcons.Bolt,
        name = "BetterTwitFix / VxTwitter",
        role = "Fallback",
        tint = CobaltAmber,
        description = "Assume links do X/Twitter quando o FxTwitter não devolve mídia. Usa api.vxtwitter.com e gera links vxtwitter.com.",
        repo = "dylanpdx/BetterTwitFix",
    ),
    EngineInfo(
        icon = AppIcons.Movie,
        name = "VxTikTok / TikWM Engine",
        role = "Principal",
        tint = CobaltBlue,
        description = "Baixa vídeos do TikTok em HD sem marca d'água, MP4 padrão, áudio original em MP3 e carrosséis de fotos. Também aceita links vxtiktok.com, tnktok.com e tfxktok.com, convertendo para tiktok.com antes de consultar.",
        repo = "dylanpdx/vxtiktok",
    ),
    EngineInfo(
        icon = AppIcons.Movie,
        name = "FxReddit / Rxddit + JSON API",
        role = "Principal",
        tint = CobaltBlue,
        description = "Extrai vídeos hospedados no v.redd.it, com faixa de áudio separada e stream com som via Rxddit. Tenta o JSON do Reddit, old.reddit, PullPush, tags OpenGraph do Rxddit e, por fim, o link direto d.rxddit.com.",
        repo = "MinnDevelopment/fxreddit",
    ),
    EngineInfo(
        icon = AppIcons.Image,
        name = "InstaFix / DDInstagram",
        role = "Fallback",
        tint = CobaltAmber,
        description = "Usado quando o Cobalt não resolve Reels e Posts do Instagram. Extrai tags og:video e streams diretos via ddinstagram.com, sem login.",
        repo = "Wikidepia/InstaFix",
    ),
    EngineInfo(
        icon = AppIcons.Cloud,
        name = "Bluesky ATProto + FxBsky",
        role = "Principal",
        tint = CobaltBlue,
        description = "Fala direto com a API pública do Bluesky (public.api.bsky.app): resolve o handle, busca o post e obtém o vídeo pelo blob original ou o stream HLS. Também gera links fxbsky.app e vxbsky.app.",
        repo = "bluesky-social/atproto",
    ),
    EngineInfo(
        icon = AppIcons.Globe,
        name = "Cobalt API Protocol (v10)",
        role = "Genérico",
        tint = CobaltBlue,
        description = "Motor universal para YouTube, Shorts, SoundCloud, Vimeo, Twitch Clips, Pinterest, Bilibili e mais. Usa primeiro a instância configurada em Ajustes (com API key opcional) e depois instâncias públicas de fallback, como rue-cobalt.xenon.zone.",
        repo = "imputnet/cobalt",
    ),
    EngineInfo(
        icon = AppIcons.Download,
        name = "Arquivo Direto",
        role = "Direto",
        tint = CobaltGreen,
        description = "Links que já apontam para um arquivo (.mp4, .webm, .m3u8, .mp3, .jpg…) são baixados diretamente, sem passar por nenhum resolvedor.",
        repo = null,
    ),
)

@Composable
fun EnginesScreen(vm: FixCobaltViewModel, notify: (String) -> Unit) {
    val context = LocalContext.current
    val ownInstance = vm.savedCobaltUrl.isNotBlank()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(top = 8.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ScreenTitle(
            title = "Motores",
            subtitle = "arquitetura multi-motor (open-source): roteamento automático entre APIs públicas FixEmbed, Cobalt e download direto.",
        )

        Panel(
            background = if (ownInstance) CobaltGreenSoft.copy(alpha = 0.4f) else CobaltCard,
            border = if (ownInstance) CobaltGreen.copy(alpha = 0.5f) else CobaltBorder,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = AppIcons.Cloud,
                    contentDescription = null,
                    tint = if (ownInstance) CobaltGreen else CobaltAmber,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = if (ownInstance) "Instância Cobalt própria ativa" else "Usando fallback público do Cobalt",
                        style = MaterialTheme.typography.titleSmall,
                        color = CobaltText,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = if (ownInstance) {
                            vm.savedCobaltUrl
                        } else {
                            "Fallback: rue-cobalt.xenon.zone e outras instâncias públicas. Elas podem exigir chave, Turnstile ou sair do ar sem aviso."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = CobaltMuted,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SecondaryButton(
                    text = if (ownInstance) "Trocar instância" else "Configurar instância",
                    icon = AppIcons.Tune,
                    onClick = { vm.tab = AppTab.SETTINGS },
                    modifier = Modifier.weight(1f),
                )
                SecondaryButton(
                    text = "Site do Cobalt",
                    icon = AppIcons.OpenExternal,
                    onClick = { openUrl(context, "https://github.com/imputnet/cobalt", notify) },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        Panel {
            Text(
                text = "COMO O ROTEAMENTO FUNCIONA",
                style = MaterialTheme.typography.labelSmall,
                color = CobaltMuted,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.6.sp,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "O núcleo em Rust identifica a plataforma pelo domínio e escolhe o motor dedicado. Se o motor principal falhar, os fallbacks são tentados na ordem. YouTube, Shorts e sites sem motor dedicado vão para o Cobalt; links de arquivo são baixados direto. O modo (automático, áudio ou sem som) e a qualidade escolhidos na aba Salvar filtram as opções antes de chegar à tela.",
                style = MaterialTheme.typography.bodySmall,
                color = CobaltText.copy(alpha = 0.88f),
            )
        }

        Text(
            text = "MOTORES INTEGRADOS (${engines.size})",
            style = MaterialTheme.typography.labelSmall,
            color = CobaltMuted,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.6.sp,
        )

        engines.forEach { engine ->
            Panel {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(engine.tint.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(engine.icon, contentDescription = null, tint = engine.tint, modifier = Modifier.size(21.dp))
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = engine.name,
                            style = MaterialTheme.typography.titleSmall,
                            color = CobaltText,
                            fontSize = 14.sp,
                        )
                        Spacer(Modifier.height(3.dp))
                        Pill(engine.role, engine.tint, engine.tint.copy(alpha = 0.16f))
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = engine.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = CobaltText.copy(alpha = 0.86f),
                )
                Spacer(Modifier.height(8.dp))
                if (engine.repo != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(CobaltBgElevated)
                            .border(1.dp, CobaltBorder, RoundedCornerShape(10.dp))
                            .clickable { openUrl(context, "https://github.com/${engine.repo}", notify) }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(AppIcons.Globe, contentDescription = null, tint = CobaltMuted, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(7.dp))
                        Text(
                            text = "github.com/${engine.repo}",
                            style = MaterialTheme.typography.labelMedium,
                            color = CobaltBlue,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Icon(AppIcons.OpenExternal, contentDescription = "Abrir repositório", tint = CobaltMuted, modifier = Modifier.size(15.dp))
                    }
                } else {
                    Text(
                        text = "Sem dependência externa: o download é feito direto do servidor de origem.",
                        style = MaterialTheme.typography.labelSmall,
                        color = CobaltMuted,
                    )
                }
            }
        }

        NoticeBox(
            title = "Privacidade",
            text = "O FixCobalt não tem servidor próprio. Ao resolver um link, ele é enviado apenas ao motor escolhido (APIs públicas do FixEmbed, instância Cobalt configurada/pública ou o próprio servidor do arquivo). Histórico e ajustes ficam somente neste aparelho.",
            accent = CobaltBlue,
            background = Color(0x1A3B82F6),
            icon = AppIcons.Shield,
        )
    }
}
