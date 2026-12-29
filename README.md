# FixCobalt Mobile

Versão Android nativa do **FixCobalt** (o app de PC fica em `D:\fixembed-cobalt`).
Feito em **Kotlin + Jetpack Compose** com núcleo em **Rust via JNI** — sem WebView,
sem PWA e sem servidor local. O app tem ícone próprio, alvo de compartilhamento do
Android e download nativo para a galeria/Downloads.

- **Repositório:** https://github.com/krasnowolskidiogo-ops/fixcobalt-mobile
- **Release atual (canal `dev-latest`):** https://github.com/krasnowolskidiogo-ops/fixcobalt-mobile/releases/tag/dev-latest
- **Tutorial:** [`docs/TUTORIAL.md`](docs/TUTORIAL.md) (o mesmo conteúdo fica dentro do app em Ajustes → Tutorial)
- **Changelog:** [`docs/CHANGELOG.md`](docs/CHANGELOG.md)

## Recursos

- **Compartilhar para o FixCobalt** (`ACTION_SEND` + `text/plain`): recebe o texto
  compartilhado, extrai o primeiro link http(s), abre na aba **Salvar** e resolve.
- **Resolvedores do app de PC portados para Rust:**
  - X / Twitter: FxTwitter (principal) → VxTwitter (fallback)
  - TikTok: TikWM / VxTikTok (HD sem marca d'água, MP4 padrão, MP3, fotos)
  - Reddit: JSON, old.reddit, PullPush, OpenGraph do Rxddit e link direto `d.rxddit.com`
  - Bluesky: API pública ATProto + links FxBsky/VxBsky
  - Instagram: Cobalt → InstaFix / DDInstagram
  - YouTube, Shorts e sites genéricos: protocolo da API Cobalt v10
    (instância própria configurada → fallback público `rue-cobalt.xenon.zone` → outras)
  - Links diretos de arquivo (`.mp4`, `.webm`, `.m3u8`, `.mp3`, imagens…)
- **Modo** automático / áudio / sem som, **qualidade** máx (HD/4K) / 1080p / 720p /
  480p / 360p e **Baixar automaticamente**.
- **Resultado** com prévia (player de vídeo nativo), **Copiar link corrigido**,
  **Baixar mídia**, link FixEmbed com copiar/abrir e todas as opções devolvidas pelo motor.
- **Download nativo** via MediaStore, um por vez, com progresso, cancelamento e nomes
  únicos: vídeos em `Movies/FixCobalt`, imagens em `Pictures/FixCobalt`, áudios em
  `Music/FixCobalt`, outros formatos em `Download/FixCobalt`.
- **Histórico local** (máx. 40 itens) com re-resolver, copiar, abrir, remover e limpar.
- **FixEmbed offline**: gera domínios de embed (fxtwitter, vxtiktok, ddinstagram,
  rxddit, fxbsky, koutube…) sem usar a internet e mostra a tabela de domínios.
- **Motores**: explica a arquitetura multi-motor e abre o repositório de cada projeto.
- **Ajustes**: instância Cobalt própria + API key (salvas só no aparelho), tutorial,
  avisos de direitos autorais/privacidade, versão sempre visível e **Atualizar agora**.
- **Atualização dentro do app**: verifica a release `dev-latest`, baixa `upbridge.json`
  + `FixCobalt.apk`, confere o SHA-256, pede permissão de instalar apps desconhecidos
  quando necessário e abre o instalador. A mesma chave de assinatura é mantida entre as
  versões, então a instalação é por cima e preserva histórico, ajustes e API key.

## Estrutura

```
fixcobalt-mobile/
├─ app/                              App Android (Kotlin + Compose)
│  ├─ build.gradle.kts               versão lida de version.properties; assinatura por env vars
│  └─ src/main/
│     ├─ AndroidManifest.xml         ACTION_SEND text/plain, singleTask, FileProvider
│     └─ java/com/fixcobalt/app/
│        ├─ MainActivity.kt          edge-to-edge, share intent, onResume do updater
│        ├─ FixCobaltViewModel.kt    estado, resolução, downloads, histórico, update
│        ├─ core/                    RustCore.java (JNI) + Core.kt (fachada e modelos)
│        ├─ data/Prefs.kt            ajustes + histórico JSON (máx. 40)
│        ├─ net/                     Http.kt, Downloader.kt (MediaStore), Updater.kt
│        └─ ui/                      Theme, AppIcons, Components, Utils, telas e Tutorial
├─ rust-core/                        Núcleo Rust (cdylib + rlib + CLI)
│  ├─ Cargo.toml / Cargo.lock
│  └─ src/{lib.rs, model.rs, links.rs, resolvers.rs, bin/cli.rs}
├─ scripts/
│  ├─ generate_icons.py              gera ícones Android a partir de art/icon-source.png
│  └─ generate_upbridge.py           gera o upbridge.json da release dev-latest
├─ docs/{TUTORIAL.md, CHANGELOG.md, RELEASE_NOTES.md}
├─ version.properties                VERSION_CODE e VERSION_NAME (fonte única)
└─ .github/workflows/android-release.yml
```

## Como compilar

### Requisitos

- JDK 17
- Android SDK 35 (`platforms;android-35`, `build-tools;35.0.0`) e NDK `28.2.13676358`
- Rust estável com os alvos Android:
  `rustup target add aarch64-linux-android armv7-linux-androideabi x86_64-linux-android`
- `cargo-ndk` 4.1.2: `cargo install cargo-ndk --version 4.1.2 --locked`

### Núcleo Rust

```powershell
cd rust-core
cargo test                          # 16 testes unitários
cargo ndk -t arm64-v8a -t armeabi-v7a -t x86_64 -o ..\app\src\main\jniLibs build --release
```

Gera `libfixcobalt_core.so` em `app/src/main/jniLibs/{arm64-v8a,armeabi-v7a,x86_64}`
(ignorado pelo git; o CI reconstrói a cada release).

### App Android

```powershell
$env:JAVA_HOME = 'C:\Users\Users\AppData\Local\AndroidDev\jdk17'
$env:ANDROID_HOME = 'C:\Users\Users\AppData\Local\AndroidDev\sdk'
$env:ANDROID_SDK_ROOT = $env:ANDROID_HOME

# APK de debug (sem assinatura de release)
.\gradlew.bat :app:assembleDebug

# APK de release assinado (chaves ficam FORA do repositório)
$env:FIXCOBALT_KEYSTORE = 'C:\caminho\fora\do\repo\fixcobalt-release.jks'
$env:FIXCOBALT_KEYSTORE_PASSWORD = '...'
$env:FIXCOBALT_KEY_ALIAS = 'fixcobalt'
$env:FIXCOBALT_KEY_PASSWORD = '...'
.\gradlew.bat :app:assembleRelease
```

Sem as variáveis `FIXCOBALT_*` o Gradle gera um APK de release não assinado (não serve
para instalar/atualizar). O keystore e as senhas **nunca** entram no repositório.

## Versão e atualização

- `version.properties` é a fonte única de `VERSION_CODE` e `VERSION_NAME` (os mesmos
  valores vão para o APK, para o `upbridge.json` e para o texto do app).
- O CI valida que `docs/RELEASE_NOTES.md`, `docs/TUTORIAL.md` e `docs/CHANGELOG.md` citam
  a versão atual, e o tutorial dentro do app (`ui/Tutorial.kt`) lê a versão do
  `BuildConfig` e deve ter as novidades revisadas a cada versão.
- A cada release: suba `VERSION_CODE` em 1, atualize `VERSION_NAME`, `docs/CHANGELOG.md`,
  `docs/RELEASE_NOTES.md`, `docs/TUTORIAL.md` e `ui/Tutorial.kt`; faça push em `main`.
- O workflow `Android Release` roda os testes Rust, compila o `.so` para as 3 ABIs,
  monta o APK release assinado, gera `dist/FixCobalt.apk` + `dist/upbridge.json`
  (com `versionCode`, `versionName`, `sha256`, `size`, `notes`) e publica/atualiza a
  release móvel **`dev-latest`** com `--clobber`.

### Secrets do GitHub Actions

| Secret | Conteúdo |
| --- | --- |
| `FIXCOBALT_KEYSTORE_BASE64` | keystore `.jks` em base64 (`[Convert]::ToBase64String([IO.File]::ReadAllBytes($jks))`) |
| `FIXCOBALT_KEYSTORE_PASSWORD` | senha do keystore |
| `FIXCOBALT_KEY_ALIAS` | alias da chave (`fixcobalt`) |
| `FIXCOBALT_KEY_PASSWORD` | senha da chave |

## Decisões técnicas

- **Rust** faz detecção de plataforma, geração de links FixEmbed, filtro de modo/qualidade
  e toda a rede dos resolvedores (`ureq` 2.12 com `rustls`), exposto por JNI com
  `catch_unwind` (pânico nunca atravessa a JNI). O Kotlin cuida de UI, MediaStore,
  armazenamento local, Coil e do instalador de atualização.
- **Cobalt**: o protocolo v10 faz `POST {url, videoQuality, audioFormat: "mp3",
  downloadMode}`; a API key vai no cabeçalho `Authorization` (`Api-Key <chave>` ou o
  valor cru, como `Bearer …`). Sem instância própria, o app usa fallbacks públicos
  (hoje `rue-cobalt.xenon.zone` e instâncias antigas do app de PC) e mostra o erro real
  de cada uma. Instâncias públicas são instáveis; a instância própria é o caminho confiável.
- **Download** usa MediaStore com `IS_PENDING=1` durante a gravação e só publica o
  arquivo ao terminar; em falha/cancelamento o pendente é apagado.
- **Atualização** usa `Updater.checkForUpdate` → `upbridge.json` da release `dev-latest`
  → download para `filesDir/updates/` → verificação SHA-256 → `FileProvider` →
  `ACTION_VIEW` com `application/vnd.android.package-archive`.
- **Ícones** das abas são vetores próprios em `ui/AppIcons.kt` (o pacote
  `material-icons-core` não traz Download/Link/Tune/History etc.).

## Privacidade, direitos autorais e uso responsável

- O app não tem servidor próprio. Histórico, ajustes e API key ficam somente no aparelho.
- Links consultados são enviados apenas aos motores escolhidos (APIs públicas FixEmbed,
  Cobalt configurado/público ou servidor do arquivo). O GitHub é acessado apenas para
  atualizações.
- O FixCobalt não hospeda vídeos nem remove DRM. Baixe apenas conteúdo que você tem
  direito de usar (conteúdo próprio, domínio público, licença aberta ou autorizado) e
  respeite os Termos de Uso das plataformas e a legislação de direitos autorais do seu país.
- Projetos de terceiros citados: FxTwitter, BetterTwitFix/VxTwitter, vxtiktok, TikWM,
  fxreddit/Rxddit, InstaFix/DDInstagram, FxEmbed, bluesky-social/atproto, imputnet/cobalt.
