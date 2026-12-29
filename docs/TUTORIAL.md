# Tutorial — FixCobalt Mobile v1.0.0

Este documento é a versão em Markdown do tutorial que aparece dentro do app
(Ajustes → Tutorial). Ele é **revisado e atualizado a cada versão**; o CI falha se
o texto não citar a versão atual de `version.properties`.

## 1. Primeira abertura

- O FixCobalt é um app Android nativo (Kotlin + Jetpack Compose) com núcleo em Rust.
  Não precisa de login, conta nem servidor próprio do desenvolvedor.
- O acesso à internet é usado para consultar os motores de extração, baixar a mídia
  escolhida e verificar atualizações no GitHub.
- A versão fica sempre visível no topo do app e em Ajustes → Sobre.

## 2. Compartilhar um link de outro app

1. No X, TikTok, Instagram, Reddit, Bluesky, YouTube ou no navegador, toque em
   **Compartilhar**.
2. Escolha **FixCobalt**.
3. O app abre na aba **Salvar**, extrai o primeiro link `http(s)` do texto
   compartilhado e resolve automaticamente.
4. Se o texto compartilhado não tiver link, nada é resolvido — o app avisa em vez de
   consultar à toa.

## 3. Colar ou digitar um link

- Na aba **Salvar**, toque em **Colar** para usar a área de transferência (o app já
  tenta resolver em seguida) ou escreva/cole o link no campo e toque em **Resolver**.
- A plataforma detectada aparece logo abaixo do campo, com detecção local (offline).
- O botão **Resolver** só fica ativo quando há texto no campo.

## 4. Modo, qualidade e download automático

- **Modo:**
  - **Automático** — vídeo com som quando disponível;
  - **Áudio** — prioriza MP3/trilha de áudio;
  - **Sem som** — vídeos mudos quando o motor oferece.
- **Qualidade:** Máx (HD/4K), 1080p, 720p, 480p ou 360p. O filtro escolhe apenas entre
  as opções que o motor devolveu — se o motor não separar por resolução, a opção
  disponível é mantida.
- **Baixar automaticamente:** baixa a opção principal assim que o link é resolvido.
  Começa desligado; a escolha fica salva neste aparelho.

## 5. Baixar, copiar e abrir a mídia

- No cartão do resultado:
  - toque na **prévia** para assistir ao vídeo quando o formato permitir;
  - **Baixar mídia** salva a opção principal;
  - **Copiar link corrigido** copia o link FixEmbed (ex.: `fxtwitter.com/...`);
  - **Opções de download** mostram todas as variações devolvidas pelo motor
    (MP4, MP3, imagens, slides), cada uma com seu botão **Baixar**.
- **Destinos:**
  - `Movies/FixCobalt` — vídeos;
  - `Pictures/FixCobalt` — imagens;
  - `Music/FixCobalt` — áudios;
  - `Download/FixCobalt` — outros formatos (`.m3u8`, `.gif`…).
  Os arquivos entram nas coleções padrão do Android e aparecem na galeria quando o
  formato é compatível.
- Um download por vez. Durante o download você vê o progresso e pode **Cancelar**; se
  falhar, o arquivo incompleto é apagado e o app mostra a mensagem real do erro.
- Ao terminar, o aviso **Mídia salva** permite **Abrir** o arquivo ou **Copiar caminho**.

## 6. FixEmbed (offline)

- A aba **FixEmbed** converte links do X/Twitter, TikTok, Instagram, Reddit, Bluesky e
  YouTube em domínios de embed: `fxtwitter.com`, `vxtiktok.com`, `ddinstagram.com`,
  `rxddit.com`, `fxbsky.app`, `koutube.com` e alternativas.
- Tudo é calculado no aparelho, sem internet.
- Toque em **Copiar** e cole o link no Discord, Telegram, WhatsApp ou X para o vídeo
  aparecer direto no chat. A tabela de domínios também copia `https://dominio` com um toque.
- Esses domínios são projetos open-source independentes e podem mudar ou sair do ar.
  O FixCobalt só monta os links; nenhum conteúdo é hospedado aqui.

## 7. Motores e instância Cobalt

- Cada plataforma tem um motor dedicado (a aba **Motores** explica cada um e abre o
  repositório no GitHub): FxTwitter, VxTwitter, TikWM/VxTikTok, FxReddit/Rxddit,
  InstaFix/DDInstagram, Bluesky ATProto, Cobalt v10 e arquivo direto.
- YouTube, Shorts e sites genéricos usam o protocolo da API do **Cobalt (v10)**.
- Em **Ajustes → Instância Cobalt (opcional)** você pode informar a URL de uma
  instância própria (ex.: `https://cobalt.exemplo.com/`) e a API key, se ela exigir.
  A key fica somente neste aparelho, em armazenamento privado do app.
- Sem instância própria, o app tenta instâncias públicas de fallback — a primeira é
  `rue-cobalt.xenon.zone`. Instâncias públicas mudam com frequência, podem exigir
  chave/Turnstile ou sair do ar. Se YouTube ou outros sites falharem, configurar uma
  instância própria é a solução mais confiável.

## 8. Atualizar pelo próprio app

1. Abra **Ajustes → Atualizações** e toque em **Atualizar agora**.
2. O app consulta a release `dev-latest` em
   `github.com/krasnowolskidiogo-ops/fixcobalt-mobile`, lê o `upbridge.json`, baixa o
   `FixCobalt.apk` e confere o SHA-256.
3. Na primeira atualização o Android pode pedir para permitir "instalar apps
   desconhecidos" para o FixCobalt. Toque em **Permitir instalação**, ative a
   permissão nas Configurações e volte: o botão muda para **Instalar atualização**.
4. Confirme a instalação na tela do Android. A chave de assinatura é sempre a mesma,
   então a atualização instala por cima sem apagar histórico, ajustes ou chave Cobalt.
5. Se o SHA-256 não bater, o APK é descartado e nada é instalado. Se você já está na
   versão mais recente, o app informa "Você está atualizado".

## 9. Histórico

- A aba **Histórico** guarda os últimos 40 links resolvidos com sucesso, só neste aparelho.
- Em cada item: **Resolver de novo**, **Abrir**, **Copiar link corrigido**,
  **Copiar link original** e remover. O botão **Limpar** apaga tudo após confirmação.
- O app não envia o histórico para nenhum servidor nosso. "Resolver de novo" envia o
  link aos motores externos como em uma nova consulta.

## 10. Problemas comuns

- **Instagram ou Reddit não resolvem:** essas plataformas bloqueiam IPs com frequência.
  O app tenta fallbacks (Cobalt, APIs de arquivo, OpenGraph e Rxddit/DDInstagram) e
  mostra o resultado real. Se o link não abrir, tente outra rede ou uma instância
  Cobalt própria.
- **YouTube falha no Cobalt público:** instâncias públicas costumam exigir API key ou
  Turnstile. Configure a sua em Ajustes.
- **Download interrompido ou HTTP 403/404:** o link de mídia expirou (comum em CDNs do
  X/TikTok). Resolva o link de novo e baixe em seguida.
- **Instalador bloqueado:** permita apps desconhecidos para o FixCobalt, como no item 8.
- **Prévia de vídeo não carrega:** use **Baixar mídia** e abra o arquivo na galeria.

## 11. Direitos autorais e uso pessoal

- O FixCobalt **não hospeda vídeos nem remove DRM**. Ele apenas consulta APIs e links
  públicos para facilitar o download de conteúdo que você tem direito de salvar
  (conteúdo próprio, domínio público, licenças abertas ou autorização do autor).
- Respeite os **Termos de Uso** de cada plataforma e a legislação de direitos autorais
  do seu país. Não use o app para redistribuir conteúdo de terceiros sem permissão.

## Novidades desta versão (v1.0.0)

- Primeira versão Android nativa do FixCobalt: app próprio com ícone, sem WebView e sem PWA.
- Núcleo em Rust (JNI) com os mesmos resolvedores do app de PC: X/Twitter, TikTok,
  Reddit, Bluesky, Instagram, Cobalt e links diretos.
- Alvo de compartilhamento: receba links pelo menu Compartilhar do Android.
- Download direto para a galeria/Downloads, histórico local (até 40 itens), FixEmbed
  offline e aba Motores.
- Atualização integrada pelo GitHub (release `dev-latest` + `upbridge.json`) com
  verificação SHA-256.
- Aviso: instâncias públicas do Cobalt podem falhar; configure uma instância própria
  em Ajustes.
