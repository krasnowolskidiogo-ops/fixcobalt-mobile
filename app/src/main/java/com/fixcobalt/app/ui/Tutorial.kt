package com.fixcobalt.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.fixcobalt.app.BuildConfig

data class TutorialSection(
    val title: String,
    val paragraphs: List<String>,
)

/**
 * Tutorial exibido dentro do app. Deve ser revisado e atualizado a cada versão
 * (junto com docs/TUTORIAL.md e docs/CHANGELOG.md).
 */
fun tutorialSections(): List<TutorialSection> {
    val version = BuildConfig.VERSION_NAME
    return listOf(
        TutorialSection(
            title = "1. Primeira abertura",
            paragraphs = listOf(
                "O FixCobalt é um app Android nativo (Kotlin + Jetpack Compose) com núcleo em Rust. Não precisa de login, conta nem servidor próprio do desenvolvedor.",
                "O acesso à internet é usado para consultar os motores de extração, baixar a mídia escolhida e verificar atualizações no GitHub.",
            ),
        ),
        TutorialSection(
            title = "2. Compartilhar um link de outro app",
            paragraphs = listOf(
                "No X, TikTok, Instagram, Reddit, Bluesky, YouTube ou no navegador, toque em Compartilhar → FixCobalt.",
                "O app abre na aba Salvar, extrai o primeiro link http(s) do texto compartilhado e resolve automaticamente. Se o texto compartilhado não tiver link, nada é resolvido — o app avisa em vez de consultar à toa.",
            ),
        ),
        TutorialSection(
            title = "3. Colar ou digitar um link",
            paragraphs = listOf(
                "Na aba Salvar, toque em Colar para usar a área de transferência (o app já tenta resolver em seguida) ou escreva/cole o link no campo e toque em Resolver.",
                "A plataforma detectada aparece logo abaixo do campo, com detecção local (offline). O botão Resolver só fica ativo quando há texto no campo.",
            ),
        ),
        TutorialSection(
            title = "4. Modo, qualidade e download automático",
            paragraphs = listOf(
                "Modo: Automático (vídeo com som quando disponível), Áudio (prioriza MP3/trilha de áudio) ou Sem som (vídeos mudos quando o motor oferece).",
                "Qualidade: Máx (HD/4K), 1080p, 720p, 480p ou 360p. O filtro só escolhe entre as opções que o motor devolveu — se o motor não separar por resolução, a opção disponível é mantida.",
                "\"Baixar automaticamente\" baixa a opção principal assim que o link é resolvido. Começa desligado; fica salvo neste aparelho.",
            ),
        ),
        TutorialSection(
            title = "5. Baixar, copiar e abrir a mídia",
            paragraphs = listOf(
                "No cartão do resultado: toque na prévia para assistir ao vídeo quando o formato permitir. \"Baixar mídia\" salva a opção principal e \"Copiar link corrigido\" copia o link FixEmbed. As opções de download mostram todas as variações devolvidas pelo motor (MP4, MP3, imagens, slides).",
                "Destinos: Movies/FixCobalt (vídeos), Pictures/FixCobalt (imagens), Music/FixCobalt (áudios) e Download/FixCobalt (outros formatos, como .m3u8 e .gif). Os arquivos entram nas coleções padrão do Android e aparecem na galeria quando o formato é compatível.",
                "Um download por vez. Durante o download você vê o progresso e pode cancelar; se falhar, o arquivo incompleto é apagado e o app mostra a mensagem real do erro.",
            ),
        ),
        TutorialSection(
            title = "6. FixEmbed (offline)",
            paragraphs = listOf(
                "A aba FixEmbed converte links do X/Twitter, TikTok, Instagram, Reddit, Bluesky e YouTube em domínios de embed (fxtwitter.com, vxtiktok.com, ddinstagram.com, rxddit.com, fxbsky.app, koutube.com…).",
                "Tudo é calculado no aparelho, sem internet. Toque em Copiar e cole o link no Discord, Telegram, WhatsApp ou X para o vídeo aparecer direto no chat.",
            ),
        ),
        TutorialSection(
            title = "7. Motores e instância Cobalt",
            paragraphs = listOf(
                "Cada plataforma tem um motor dedicado (a aba Motores explica cada um e abre o repositório no GitHub). YouTube, Shorts e sites genéricos usam o protocolo da API do Cobalt (v10).",
                "Em Ajustes você pode informar a URL de uma instância Cobalt própria (ex.: https://cobalt.exemplo.com/) e a API key, se ela exigir. A key fica somente neste aparelho.",
                "Sem instância própria, o app tenta instâncias públicas de fallback — a primeira é rue-cobalt.xenon.zone. Instâncias públicas mudam com frequência, podem exigir chave/Turnstile ou sair do ar. Se YouTube ou outros sites falharem, configurar uma instância própria é a solução mais confiável.",
            ),
        ),
        TutorialSection(
            title = "8. Atualizar pelo próprio app",
            paragraphs = listOf(
                "Em Ajustes → Atualizações, toque em Atualizar agora. O app consulta a release dev-latest em github.com/${BuildConfig.GITHUB_REPO}, baixa o APK, confere o SHA-256 do upbridge.json e abre o instalador do Android.",
                "Na primeira atualização o Android pode pedir para permitir \"instalar apps desconhecidos\" para o FixCobalt. Toque em Permitir instalação, ative a permissão nas Configurações e volte: o botão muda para Instalar atualização.",
                "A chave de assinatura é sempre a mesma, então a atualização instala por cima sem apagar histórico, ajustes ou chave Cobalt. Se o SHA-256 não bater, o APK é descartado.",
            ),
        ),
        TutorialSection(
            title = "9. Problemas comuns",
            paragraphs = listOf(
                "Instagram ou Reddit não resolvem: essas plataformas bloqueiam IPs com frequência. O app tenta fallbacks (Cobalt, APIs de arquivo, OpenGraph e Rxddit/DDInstagram) e mostra o resultado real. Se o link não abrir, tente outra rede ou uma instância Cobalt própria.",
                "YouTube falha no Cobalt público: instâncias públicas costumam exigir API key ou Turnstile. Configure a sua em Ajustes.",
                "Download interrompido ou HTTP 403/404: o link de mídia expirou (comum em CDNs do X/TikTok). Resolva o link de novo e baixe em seguida.",
                "Instalador bloqueado: permita apps desconhecidos para o FixCobalt, como no item 8.",
                "Prévia de vídeo não carrega: use Baixar mídia e abra o arquivo na galeria.",
            ),
        ),
        TutorialSection(
            title = "10. Direitos autorais e uso pessoal",
            paragraphs = listOf(
                "O FixCobalt não hospeda vídeos nem remove DRM. Ele apenas consulta APIs e links públicos para facilitar o download de conteúdo que você tem direito de salvar (conteúdo próprio, domínio público, licenças abertas ou autorização do autor).",
                "Respeite os Termos de Uso de cada plataforma e a legislação de direitos autorais do seu país. Não use o app para redistribuir conteúdo de terceiros sem permissão.",
            ),
        ),
        TutorialSection(
            title = "Novidades desta versão (v$version)",
            paragraphs = listOf(
                "Primeira versão Android nativa do FixCobalt: app próprio com ícone, sem WebView e sem PWA.",
                "Núcleo em Rust (JNI) com os mesmos resolvedores do app de PC: X/Twitter, TikTok, Reddit, Bluesky, Instagram, Cobalt e links diretos.",
                "Alvo de compartilhamento: receba links pelo menu Compartilhar do Android.",
                "Download direto para a galeria/Downloads, histórico local (até 40 itens), FixEmbed offline e aba Motores.",
                "Atualização integrada pelo GitHub (release dev-latest + upbridge.json) com verificação SHA-256.",
                "Aviso: instâncias públicas do Cobalt podem falhar; configure uma instância própria em Ajustes.",
            ),
        ),
    )
}

@Composable
fun TutorialDialog(onClose: () -> Unit) {
    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(CobaltBg)
                .systemBarsPadding(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(CobaltBgElevated)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "Tutorial — v${BuildConfig.VERSION_NAME}",
                        style = MaterialTheme.typography.titleLarge,
                        color = CobaltText,
                    )
                    Text(
                        text = "Atualizado a cada versão do app",
                        style = MaterialTheme.typography.labelSmall,
                        color = CobaltMuted,
                    )
                }
                IconButton(onClick = onClose) {
                    Icon(Icons.Filled.Close, contentDescription = "Fechar tutorial", tint = CobaltText)
                }
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp)
                        .padding(top = 12.dp, bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    tutorialSections().forEach { section ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(CobaltCard)
                                .border(1.dp, CobaltBorder, RoundedCornerShape(14.dp))
                                .padding(12.dp),
                        ) {
                            Text(
                                text = section.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = CobaltText,
                                fontWeight = FontWeight.SemiBold,
                            )
                            section.paragraphs.forEach { paragraph ->
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = paragraph,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = CobaltText.copy(alpha = 0.88f),
                                    lineHeight = 18.sp,
                                )
                            }
                        }
                    }
                    Text(
                        text = "Tutorial e textos revisados para a versão ${BuildConfig.VERSION_NAME}. Consulte também README.md e docs/TUTORIAL.md no repositório.",
                        style = MaterialTheme.typography.labelSmall,
                        color = CobaltMuted,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                    )
                }
            }
        }
    }
}
