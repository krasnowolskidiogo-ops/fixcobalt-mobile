# Changelog — FixCobalt Mobile

Todas as versões do app Android nativo do FixCobalt. O tutorial dentro do app
(`ui/Tutorial.kt`) e o arquivo `docs/TUTORIAL.md` são revisados a cada versão.

## v1.0.0 (código 1) — 2026-12-29

Primeira versão Android nativa do FixCobalt (o app de PC fica em `D:\fixembed-cobalt`).

- App próprio com ícone, feito em Kotlin + Jetpack Compose, com núcleo em Rust via JNI.
  Sem WebView, sem PWA e sem servidor local.
- Alvo de compartilhamento do Android (`ACTION_SEND` + `text/plain`): recebe links
  pelo menu Compartilhar, abre na aba Salvar e resolve automaticamente.
- Resolvedores portados do app de PC: X/Twitter (FxTwitter + VxTwitter), TikTok
  (TikWM/VxTikTok), Reddit (JSON, old.reddit, PullPush, OpenGraph e Rxddit),
  Bluesky (ATProto + FxBsky), Instagram (Cobalt + InstaFix/DDInstagram),
  Cobalt API v10 (YouTube, Shorts, sites genéricos) e arquivo direto.
- Modo automático/áudio/sem som, qualidade máx/1080p/720p/480p/360p e opção
  "Baixar automaticamente".
- Download nativo para as coleções do Android: Movies/FixCobalt, Pictures/FixCobalt,
  Music/FixCobalt e Download/FixCobalt, com progresso, cancelamento e nomes únicos.
- Resultado com prévia (player de vídeo), "Copiar link corrigido", "Baixar mídia" e
  todas as opções de download devolvidas pelo motor.
- Histórico local (até 40 itens) com re-resolver, copiar, abrir, remover e limpar.
- Aba FixEmbed com conversão offline e tabela de domínios; aba Motores com a
  arquitetura e links dos repositórios.
- Ajustes: instância Cobalt própria + API key (salvos só no aparelho), versão sempre
  visível, tutorial, avisos de direitos autorais/privacidade e "Sobre".
- Atualização dentro do app: botão "Atualizar agora" consulta a release `dev-latest`
  no GitHub, baixa `upbridge.json` + APK, confere SHA-256 e abre o instalador.
- Núcleo Rust com 16 testes unitários; APK release assinado com chave guardada fora
  do repositório.

### Avisos desta versão

- Instâncias públicas do Cobalt mudam com frequência e podem exigir API key/Turnstile.
  O fallback público desta versão é `rue-cobalt.xenon.zone`; para YouTube/Shorts e
  sites genéricos, configurar uma instância própria em Ajustes é o caminho confiável.
- Instagram e Reddit bloqueiam IPs com frequência; os fallbacks do app mostram o
  resultado real e podem falhar dependendo da rede.
- Baixe apenas conteúdo que você tem direito de usar (uso pessoal, conteúdo próprio,
  domínio público ou autorizado). O app não hospeda mídia nem remove DRM.
