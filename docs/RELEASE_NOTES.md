# FixCobalt Mobile — v1.0.0 (código 1)

Primeira versão Android nativa do FixCobalt, publicada no canal móvel `dev-latest`.
O botão **Atualizar agora** em Ajustes → Atualizações baixa e instala esta versão.

## O que vem nesta versão

- App próprio (Kotlin + Jetpack Compose) com núcleo em Rust via JNI — sem WebView, sem PWA, sem servidor local.
- Compartilhe um link de qualquer app (X/Twitter, TikTok, Reddit, Bluesky, Instagram, YouTube, navegador): o FixCobalt abre em **Salvar** e resolve na hora.
- Modo automático / áudio / sem som, qualidade máx (HD/4K) até 360p e "Baixar automaticamente".
- **Copiar link corrigido**, **Baixar mídia**, prévia de vídeo e todas as opções de download com progresso e cancelamento.
- Arquivos salvos em Movies/FixCobalt, Pictures/FixCobalt, Music/FixCobalt ou Download/FixCobalt.
- Histórico local (até 40 itens), FixEmbed offline com tabela de domínios, aba Motores e Ajustes com instância Cobalt própria + API key.
- Tutorial dentro do app (revisado a cada versão) e avisos de direitos autorais e privacidade.
- **Atualizar agora**: consulta `releases/tag/dev-latest`, baixa `FixCobalt.apk` + `upbridge.json`, confere o SHA-256 e abre o instalador do Android. A mesma chave de assinatura é mantida nas próximas versões, então a instalação é por cima e preserva histórico e ajustes.

## Avisos

- **Cobalt público**: o fallback desta versão é `rue-cobalt.xenon.zone`. Instâncias públicas podem exigir API key/Turnstile ou sair do ar; para YouTube/Shorts e sites genéricos, configure uma instância própria em Ajustes.
- **Instagram e Reddit** bloqueiam IPs com frequência; o app tenta fallbacks e mostra o erro real se todos falharem.
- **Direitos autorais**: baixe apenas conteúdo que você tem direito de usar. O FixCobalt não hospeda vídeos nem remove DRM.

## Verificação

- APK: `FixCobalt.apk` (assinado; SHA-256 em `upbridge.json`)
- Android 10 ou superior (API 29+) • ABIs: arm64-v8a, armeabi-v7a, x86_64
