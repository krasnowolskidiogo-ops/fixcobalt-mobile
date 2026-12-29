//! Regras puras (sem rede) compartilhadas com o app FixCobalt do PC:
//! extração do primeiro link de um texto, detecção de plataforma,
//! geração dos links FixEmbed e filtro por modo/qualidade.

use crate::model::DownloadOption;
use serde::{Deserialize, Serialize};
use url::Url;

#[derive(Debug, Clone, Serialize, Deserialize, PartialEq)]
pub struct PlatformInfo {
    pub id: String,
    pub name: String,
    pub repo: String,
}

#[derive(Debug, Clone, Serialize, Deserialize, PartialEq)]
pub struct FixEmbedLink {
    pub label: String,
    pub url: String,
}

fn platform(id: &str, name: &str, repo: &str) -> PlatformInfo {
    PlatformInfo {
        id: id.to_string(),
        name: name.to_string(),
        repo: repo.to_string(),
    }
}

fn link(label: &str, url: String) -> FixEmbedLink {
    FixEmbedLink {
        label: label.to_string(),
        url,
    }
}

/// Extrai o primeiro link http(s) de um texto (ex.: texto compartilhado por outro app).
pub fn extract_first_url(text: &str) -> Option<String> {
    let lower = text.to_ascii_lowercase();
    let mut search_from = 0usize;

    while let Some(rel) = lower[search_from..].find("http") {
        let start = search_from + rel;
        let rest = &text[start..];
        let rest_lower = &lower[start..];
        let prefix_len = if rest_lower.starts_with("https://") {
            8
        } else if rest_lower.starts_with("http://") {
            7
        } else {
            search_from = start + 4;
            continue;
        };

        let mut end = text.len();
        for (offset, ch) in rest.char_indices().skip(prefix_len) {
            if ch.is_whitespace() || matches!(ch, '"' | '\'' | '<' | '>') {
                end = start + offset;
                break;
            }
        }

        // Remove pontuação final comum em textos compartilhados.
        let mut candidate = &text[start..end];
        while candidate.ends_with(['.', ',', ';', ':', '!', '?', ')', ']', '}']) {
            candidate = &candidate[..candidate.len() - 1];
        }
        if candidate.len() <= prefix_len {
            // "http://" ou "https://" sem host: continua procurando.
            search_from = start + 4;
            continue;
        }
        if Url::parse(candidate).is_ok() {
            return Some(candidate.to_string());
        }
        search_from = start + 4;
    }
    None
}

/// Normaliza a entrada do usuário: se houver um link no meio de um texto, usa-o.
pub fn normalize_input(text: &str) -> String {
    extract_first_url(text).unwrap_or_else(|| text.trim().to_string())
}

fn parse_http_url(raw_url: &str) -> Option<Url> {
    let normalized = normalize_input(raw_url);
    let parsed = Url::parse(&normalized).ok()?;
    if parsed.scheme() != "http" && parsed.scheme() != "https" {
        return None;
    }
    if parsed.host_str().unwrap_or("").is_empty() {
        return None;
    }
    Some(parsed)
}

fn normalized_host(url: &Url) -> String {
    let host = url.host_str().unwrap_or("").to_ascii_lowercase();
    host.strip_prefix("www.").unwrap_or(&host).to_string()
}

fn is_direct_media_path(path: &str) -> bool {
    let lower = path.to_ascii_lowercase();
    [".mp4", ".webm", ".mov", ".mp3", ".m4a", ".ogg"]
        .iter()
        .any(|ext| lower.ends_with(ext))
}

/// Detecta a plataforma a partir de qualquer URL.
pub fn detect_platform(raw_url: &str) -> Option<PlatformInfo> {
    let url = parse_http_url(raw_url)?;
    let host = normalized_host(&url);

    if host == "x.com"
        || host == "twitter.com"
        || host == "mobile.twitter.com"
        || host.ends_with("fxtwitter.com")
        || host.ends_with("vxtwitter.com")
        || host.ends_with("fixupx.com")
        || host.ends_with("twittpr.com")
    {
        return Some(platform("twitter", "X / Twitter", "FixTweet/FxTwitter"));
    }

    if host.contains("tiktok.com")
        || host.contains("vxtiktok.com")
        || host.contains("tnktok.com")
        || host.contains("tfxktok.com")
    {
        return Some(platform("tiktok", "TikTok", "dylanpdx/vxtiktok + TikWM"));
    }

    if host.contains("reddit.com")
        || host == "redd.it"
        || host.contains("rxddit.com")
        || host.contains("vxreddit.com")
    {
        return Some(platform("reddit", "Reddit", "MinnDevelopment/fxreddit"));
    }

    if host.contains("instagram.com")
        || host.contains("ddinstagram.com")
        || host.contains("kkinstagram.com")
        || host.contains("instafix.app")
    {
        return Some(platform("instagram", "Instagram", "Wikidepia/InstaFix"));
    }

    if host.contains("bsky.app") || host.contains("fxbsky.app") || host.contains("vxbsky.app") {
        return Some(platform("bluesky", "Bluesky", "ATProto + FxBsky"));
    }

    if host.contains("youtube.com") || host == "youtu.be" || host.contains("koutube.com") {
        return Some(platform("youtube", "YouTube", "imputnet/cobalt + yt-dlp"));
    }

    if host.contains("twitch.tv") {
        return Some(platform("twitch", "Twitch Clips", "TwitFix / yt-dlp"));
    }

    if is_direct_media_path(url.path()) {
        return Some(platform("direct", "Arquivo Direto", "Direct Stream"));
    }

    Some(platform(
        "generic",
        &host,
        "Universal OpenGraph / Cobalt / yt-dlp",
    ))
}

fn path_and_query(url: &Url) -> String {
    let mut out = url.path().to_string();
    if let Some(query) = url.query() {
        out.push('?');
        out.push_str(query);
    }
    out
}

/// Gera todas as variantes de links FixEmbed para Discord / Telegram / WhatsApp.
pub fn generate_fix_embed_links(raw_url: &str) -> Vec<FixEmbedLink> {
    let Some(platform) = detect_platform(raw_url) else {
        return Vec::new();
    };
    let Some(url) = parse_http_url(raw_url) else {
        return Vec::new();
    };
    let clean_path = url.path().to_string();
    let full = path_and_query(&url);

    match platform.id.as_str() {
        "twitter" => vec![
            link("FxTwitter (Padrão)", format!("https://fxtwitter.com{clean_path}")),
            link("FixupX (X.com Embed)", format!("https://fixupx.com{clean_path}")),
            link(
                "VxTwitter (BetterTwitFix)",
                format!("https://vxtwitter.com{clean_path}"),
            ),
            link(
                "Vídeo MP4 Direto (d.fxtwitter)",
                format!("https://d.fxtwitter.com{clean_path}"),
            ),
            link(
                "Apenas Texto (t.fxtwitter)",
                format!("https://t.fxtwitter.com{clean_path}"),
            ),
        ],
        "tiktok" => vec![
            link("VxTikTok (Embed Direto)", format!("https://vxtiktok.com{full}")),
            link("tnktok (fxtiktok)", format!("https://tnktok.com{full}")),
            link("tfxktok (Alternativo)", format!("https://tfxktok.com{full}")),
        ],
        "instagram" => vec![
            link("DDInstagram (InstaFix)", format!("https://ddinstagram.com{clean_path}")),
            link("KKInstagram (Embed)", format!("https://kkinstagram.com{clean_path}")),
        ],
        "reddit" => vec![
            link("Rxddit (FxReddit)", format!("https://rxddit.com{full}")),
            link("Stream Direto (d.rxddit)", format!("https://d.rxddit.com{full}")),
            link("VxReddit", format!("https://vxreddit.com{full}")),
        ],
        "bluesky" => vec![
            link("FxBsky (Embed Vídeo)", format!("https://fxbsky.app{clean_path}")),
            link("VxBsky (Alternativo)", format!("https://vxbsky.app{clean_path}")),
        ],
        "youtube" => vec![link(
            "Koutube (FixEmbed YouTube)",
            format!("https://koutube.com{full}"),
        )],
        _ => vec![link("Link Original", normalize_input(raw_url))],
    }
}

/// Sanitiza o nome-base do arquivo (sem extensão).
pub fn sanitize_filename_base(name: &str) -> String {
    let cleaned: String = name
        .chars()
        .map(|c| {
            if c.is_ascii_alphanumeric() || c == '_' || c == '-' {
                c
            } else {
                '_'
            }
        })
        .take(75)
        .collect();
    if cleaned.is_empty() {
        "fixcobalt".to_string()
    } else {
        cleaned
    }
}

/// Nome final do arquivo para uma opção de download.
pub fn download_filename(filename_base: &str, ext: &str) -> String {
    let base = sanitize_filename_base(filename_base);
    let ext = sanitize_extension(ext);
    format!("{base}.{ext}")
}

/// Mantém apenas letras/números na extensão e aplica um padrão seguro.
pub fn sanitize_extension(ext: &str) -> String {
    let cleaned: String = ext
        .chars()
        .filter(|c| c.is_ascii_alphanumeric())
        .take(5)
        .collect::<String>()
        .to_ascii_lowercase();
    if cleaned.is_empty() {
        "mp4".to_string()
    } else {
        cleaned
    }
}

/// Filtra ou prioriza opções conforme o modo (auto / audio / mute) e a qualidade escolhida.
/// Mesma semântica do `filterByQualityAndMode` do app de PC.
pub fn filter_by_quality_and_mode(downloads: &mut [DownloadOption], mode: &str, quality: &str) {
    if downloads.is_empty() {
        return;
    }

    if mode == "audio" {
        if let Some(index) = downloads.iter().position(|d| d.kind == "audio") {
            for item in downloads.iter_mut() {
                item.primary = false;
            }
            downloads[index].primary = true;
            return;
        }
    }

    if quality != "max" {
        if let Ok(target) = quality.parse::<u32>() {
            if let Some(index) = downloads
                .iter()
                .position(|d| matches!(d.quality_height, Some(h) if h <= target))
            {
                for item in downloads.iter_mut() {
                    item.primary = false;
                }
                downloads[index].primary = true;
            }
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn extracts_url_from_shared_text() {
        let text = "Olha esse vídeo: https://x.com/user/status/12345?s=20, muito bom!";
        assert_eq!(
            extract_first_url(text).as_deref(),
            Some("https://x.com/user/status/12345?s=20")
        );
        assert_eq!(extract_first_url("sem link aqui"), None);
        assert_eq!(extract_first_url("http://"), None);
    }

    #[test]
    fn detects_platforms_like_pc() {
        assert_eq!(detect_platform("https://x.com/a/status/1").unwrap().id, "twitter");
        assert_eq!(detect_platform("https://www.tiktok.com/@a/video/9").unwrap().id, "tiktok");
        assert_eq!(detect_platform("https://redd.it/abc").unwrap().id, "reddit");
        assert_eq!(
            detect_platform("https://www.instagram.com/reel/C4x8q5OPX6Z/").unwrap().id,
            "instagram"
        );
        assert_eq!(
            detect_platform("https://bsky.app/profile/bsky.app/post/3abc").unwrap().id,
            "bluesky"
        );
        assert_eq!(detect_platform("https://youtu.be/abc").unwrap().id, "youtube");
        assert_eq!(detect_platform("https://cdn.example.com/a.mp4").unwrap().id, "direct");
        assert_eq!(detect_platform("https://example.com/page").unwrap().id, "generic");
        assert_eq!(detect_platform("javascript:alert(1)"), None);
    }

    #[test]
    fn twitter_fixembed_variants() {
        let links = generate_fix_embed_links("https://twitter.com/user/status/123?s=20");
        assert_eq!(links.len(), 5);
        assert_eq!(links[0].url, "https://fxtwitter.com/user/status/123");
        assert_eq!(links[3].url, "https://d.fxtwitter.com/user/status/123");
        assert_eq!(links[4].url, "https://t.fxtwitter.com/user/status/123");
    }

    #[test]
    fn tiktok_and_reddit_keep_query() {
        let links = generate_fix_embed_links("https://www.tiktok.com/@a/video/9?is_from_webapp=1");
        assert_eq!(links[0].url, "https://vxtiktok.com/@a/video/9?is_from_webapp=1");
        let reddit = generate_fix_embed_links("https://www.reddit.com/r/aww/comments/abc/title/?utm=1");
        assert_eq!(reddit[0].url, "https://rxddit.com/r/aww/comments/abc/title/?utm=1");
    }

    #[test]
    fn generic_falls_back_to_original() {
        let links = generate_fix_embed_links("https://example.com/page?x=1");
        assert_eq!(links.len(), 1);
        assert_eq!(links[0].label, "Link Original");
        assert_eq!(links[0].url, "https://example.com/page?x=1");
    }

    #[test]
    fn sanitizes_filenames() {
        assert_eq!(
            download_filename("twitter_user_123", "mp4"),
            "twitter_user_123.mp4"
        );
        assert_eq!(sanitize_filename_base("../../etc/passwd"), "______etc_passwd");
        assert_eq!(sanitize_extension("MP4"), "mp4");
        assert_eq!(sanitize_extension(""), "mp4");
    }

    #[test]
    fn filter_prefers_audio_in_audio_mode() {
        let mut list = vec![
            DownloadOption::new("HD", "https://a/1.mp4", "mp4", "video", true).with_height(1080),
            DownloadOption::new("Audio", "https://a/1.mp3", "mp3", "audio", false),
            DownloadOption::new("SD", "https://a/2.mp4", "mp4", "video", false).with_height(480),
        ];
        filter_by_quality_and_mode(&mut list, "audio", "720");
        assert!(!list[0].primary);
        assert!(list[1].primary);
        assert!(!list[2].primary);
    }

    #[test]
    fn filter_respects_quality() {
        let mut list = vec![
            DownloadOption::new("HD", "https://a/1.mp4", "mp4", "video", true).with_height(1080),
            DownloadOption::new("SD", "https://a/2.mp4", "mp4", "video", false).with_height(480),
            DownloadOption::new("Audio", "https://a/1.mp3", "mp3", "audio", false),
        ];
        filter_by_quality_and_mode(&mut list, "auto", "720");
        assert!(!list[0].primary);
        assert!(list[1].primary);
        assert!(!list[2].primary);
    }
}
