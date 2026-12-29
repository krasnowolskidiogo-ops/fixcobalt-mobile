//! Resolvedores de mídia do FixCobalt Mobile.
//!
//! Porte fiel das regras de `js/resolvers.js` do app de PC, com:
//! - HTTP via `ureq` + `rustls` (sem OpenSSL);
//! - instância Cobalt configurável + fallback público;
//! - erros claros em português quando um motor falha ou muda.

use crate::links::{
    detect_platform, extract_first_url, filter_by_quality_and_mode, generate_fix_embed_links,
    normalize_input,
};
use crate::model::{DownloadOption, ResolveOptions, ResolveResult};
use serde_json::{json, Value};
use std::time::{Duration, SystemTime, UNIX_EPOCH};
use url::Url;

const UA_BROWSER: &str = "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36";
const UA_DISCORD: &str = "Mozilla/5.0 (compatible; Discordbot/2.0; +https://discordapp.com)";

/// Instâncias públicas usadas como fallback quando o usuário não configura uma própria.
/// A primeira é a que está funcionando sem chave/turnstile na data desta versão; as demais
/// são mantidas na ordem do app de PC para o caso de voltarem ao ar.
pub const PUBLIC_COBALT_INSTANCES: &[&str] = &[
    "https://rue-cobalt.xenon.zone/",
    "https://cobalt-api.kwiatekmiki.com/",
    "https://cobalt-api.aejvz.dev/",
    "https://dl01.epicode.dev/api/cobalt",
];

fn now_millis() -> u128 {
    SystemTime::now()
        .duration_since(UNIX_EPOCH)
        .map(|d| d.as_millis())
        .unwrap_or(0)
}

fn urlencode(input: &str) -> String {
    url::form_urlencoded::byte_serialize(input.as_bytes()).collect()
}

fn host_of(raw: &str) -> String {
    Url::parse(raw)
        .ok()
        .and_then(|u| u.host_str().map(|h| h.to_ascii_lowercase()))
        .unwrap_or_else(|| raw.to_string())
}

fn str_at<'a>(value: &'a Value, pointer: &str) -> &'a str {
    value.pointer(pointer).and_then(Value::as_str).unwrap_or("")
}

fn new_agent(timeout_secs: u64) -> ureq::Agent {
    ureq::AgentBuilder::new()
        .timeout_connect(Duration::from_secs(10))
        .timeout(Duration::from_secs(timeout_secs))
        .redirects(8)
        .user_agent(UA_BROWSER)
        .build()
}

#[derive(Debug, Clone)]
struct HttpError {
    status: Option<u16>,
    detail: String,
}

impl std::fmt::Display for HttpError {
    fn fmt(&self, f: &mut std::fmt::Formatter<'_>) -> std::fmt::Result {
        match self.status {
            Some(code) => write!(f, "HTTP {code}"),
            None => write!(f, "{}", self.detail),
        }
    }
}

fn http_error(err: ureq::Error) -> HttpError {
    match err {
        ureq::Error::Status(code, response) => {
            let body = response.into_string().unwrap_or_default();
            let mut detail = format!("HTTP {code}");
            if let Ok(json) = serde_json::from_str::<Value>(&body) {
                let code_str = json
                    .pointer("/error/code")
                    .and_then(Value::as_str)
                    .or_else(|| json.get("error").and_then(Value::as_str))
                    .or_else(|| json.get("msg").and_then(Value::as_str))
                    .unwrap_or("");
                if !code_str.is_empty() {
                    detail.push(' ');
                    detail.push_str(code_str);
                }
            }
            HttpError {
                status: Some(code),
                detail,
            }
        }
        ureq::Error::Transport(transport) => HttpError {
            status: None,
            detail: transport.to_string(),
        },
    }
}

fn get_json(agent: &ureq::Agent, url: &str, accept: &str) -> Result<Value, HttpError> {
    let response = agent
        .get(url)
        .set("Accept", accept)
        .call()
        .map_err(http_error)?;
    response.into_json::<Value>().map_err(|err| HttpError {
        status: None,
        detail: format!("resposta inválida: {err}"),
    })
}

fn get_text(agent: &ureq::Agent, url: &str, accept: &str, user_agent: Option<&str>) -> Result<String, HttpError> {
    let mut request = agent.get(url).set("Accept", accept);
    if let Some(ua) = user_agent {
        request = request.set("User-Agent", ua);
    }
    let response = request.call().map_err(http_error)?;
    response.into_string().map_err(|err| HttpError {
        status: None,
        detail: format!("resposta inválida: {err}"),
    })
}

fn post_json(
    agent: &ureq::Agent,
    url: &str,
    headers: &[(&str, &str)],
    body: &Value,
) -> Result<Value, HttpError> {
    let mut request = agent
        .post(url)
        .set("Accept", "application/json")
        .set("Content-Type", "application/json");
    for (name, value) in headers {
        request = request.set(name, value);
    }
    let response = request.send_json(body.clone()).map_err(http_error)?;
    response.into_json::<Value>().map_err(|err| HttpError {
        status: None,
        detail: format!("resposta inválida: {err}"),
    })
}

fn short_error(message: impl std::fmt::Display) -> String {
    let text = message.to_string();
    let cleaned: String = text.split_whitespace().collect::<Vec<_>>().join(" ");
    if cleaned.chars().count() > 180 {
        let truncated: String = cleaned.chars().take(177).collect();
        format!("{truncated}...")
    } else if cleaned.is_empty() {
        "erro desconhecido".to_string()
    } else {
        cleaned
    }
}

// ---------------------------------------------------------------------------
// X / Twitter (FxTwitter + VxTwitter)
// ---------------------------------------------------------------------------

fn extract_twitter_id(raw: &str) -> Option<String> {
    let lower = raw.to_ascii_lowercase();
    for marker in ["status/", "statuses/"] {
        if let Some(pos) = lower.find(marker) {
            let digits: String = raw[pos + marker.len()..]
                .chars()
                .take_while(|c| c.is_ascii_digit())
                .collect();
            if !digits.is_empty() {
                return Some(digits);
            }
        }
    }
    None
}

/// Procura `/<largura>x<altura>/` na URL do vídeo e devolve (texto, altura).
fn extract_resolution(url: &str) -> Option<(String, u32)> {
    let bytes = url.as_bytes();
    let mut i = 0;
    while i < bytes.len() {
        if bytes[i] == b'/' {
            let mut j = i + 1;
            let w_start = j;
            while j < bytes.len() && bytes[j].is_ascii_digit() {
                j += 1;
            }
            if j > w_start && j < bytes.len() && bytes[j] == b'x' {
                let h_start = j + 1;
                j = h_start;
                while j < bytes.len() && bytes[j].is_ascii_digit() {
                    j += 1;
                }
                if j > h_start && j < bytes.len() && bytes[j] == b'/' {
                    let w = &url[w_start..h_start - 1];
                    let h = &url[h_start..j];
                    if let Ok(height) = h.parse::<u32>() {
                        return Some((format!("{w}x{h}"), height));
                    }
                }
            }
        }
        i += 1;
    }
    None
}

fn resolve_twitter(raw_url: &str, options: &ResolveOptions) -> Result<ResolveResult, String> {
    let tweet_id = extract_twitter_id(raw_url)
        .ok_or_else(|| "Não foi possível identificar o ID do post do X/Twitter no link.".to_string())?;
    let agent = new_agent(25);
    let fx_error: String;

    match get_json(
        &agent,
        &format!("https://api.fxtwitter.com/status/{tweet_id}"),
        "application/json",
    ) {
        Ok(data) => {
            if let Some(tweet) = data.get("tweet").filter(|t| t.is_object()) {
                if let Some(result) = twitter_result_from_fx(tweet, &tweet_id, options) {
                    return Ok(result);
                }
                fx_error = "post sem mídia disponível".to_string();
            } else {
                fx_error = "resposta sem o objeto do post".to_string();
            }
        }
        Err(err) => fx_error = short_error(err),
    }

    let vx_url = format!("https://api.vxtwitter.com/Twitter/status/{tweet_id}");
    match get_json(&agent, &vx_url, "application/json") {
        Ok(vx) => {
            if let Some(result) = twitter_result_from_vx(&vx, &tweet_id, options) {
                return Ok(result);
            }
            Err(format!(
                "Este post do X/Twitter não contém vídeos ou mídias disponíveis (FxTwitter: {fx_error})."
            ))
        }
        Err(vx_err) => Err(format!(
            "Não foi possível obter a mídia do X/Twitter. FxTwitter: {fx_error}; VxTwitter: {}. O post pode ser privado ou os serviços mudaram.",
            short_error(vx_err)
        )),
    }
}

fn twitter_result_from_fx(tweet: &Value, tweet_id: &str, options: &ResolveOptions) -> Option<ResolveResult> {
    let videos = tweet
        .pointer("/media/videos")
        .and_then(Value::as_array)
        .cloned()
        .unwrap_or_default();
    let all_media = tweet
        .pointer("/media/all")
        .and_then(Value::as_array)
        .cloned()
        .unwrap_or_default();

    let mut downloads: Vec<DownloadOption> = Vec::new();

    for (idx, video) in videos.iter().enumerate() {
        let prefix = if videos.len() > 1 {
            format!("Vídeo {} ", idx + 1)
        } else {
            String::new()
        };
        let variants: Vec<&Value> = video
            .get("variants")
            .and_then(Value::as_array)
            .map(|items| {
                items
                    .iter()
                    .filter(|v| {
                        v.get("content_type").and_then(Value::as_str) == Some("video/mp4")
                            && v.get("url").and_then(Value::as_str).is_some_and(|u| !u.is_empty())
                    })
                    .collect()
            })
            .unwrap_or_default();

        if !variants.is_empty() {
            let mut sorted = variants;
            sorted.sort_by(|a, b| {
                let ba = a.get("bitrate").and_then(Value::as_f64).unwrap_or(0.0);
                let bb = b.get("bitrate").and_then(Value::as_f64).unwrap_or(0.0);
                bb.partial_cmp(&ba).unwrap_or(std::cmp::Ordering::Equal)
            });
            for (v_idx, variant) in sorted.iter().enumerate() {
                let url = variant.get("url").and_then(Value::as_str).unwrap_or("");
                let resolution = extract_resolution(url);
                let res_text = resolution
                    .as_ref()
                    .map(|(text, _)| text.clone())
                    .unwrap_or_else(|| {
                        if v_idx == 0 {
                            "HD Máx".to_string()
                        } else {
                            format!("Opção {}", v_idx + 1)
                        }
                    });
                let height = resolution.as_ref().map(|(_, h)| *h).unwrap_or(1080);
                downloads.push(
                    DownloadOption::new(
                        &format!("{prefix}MP4 ({res_text})"),
                        url,
                        "mp4",
                        "video",
                        idx == 0 && v_idx == 0,
                    )
                    .with_height(height),
                );
            }
        } else if let Some(url) = video.get("url").and_then(Value::as_str).filter(|u| !u.is_empty()) {
            let width = video
                .get("width")
                .and_then(Value::as_u64)
                .map(|w| w.to_string())
                .unwrap_or_else(|| "HD".to_string());
            let height = video.get("height").and_then(Value::as_u64).unwrap_or(0);
            let height_text = if height > 0 { height.to_string() } else { String::new() };
            downloads.push(
                DownloadOption::new(
                    &format!("{prefix}Vídeo MP4 ({width}x{height_text})"),
                    url,
                    "mp4",
                    "video",
                    idx == 0,
                )
                .with_height(if height > 0 { height as u32 } else { 1080 }),
            );
        }
    }

    if downloads.is_empty() && !all_media.is_empty() {
        for (idx, media) in all_media.iter().enumerate() {
            let Some(url) = media.get("url").and_then(Value::as_str).filter(|u| !u.is_empty()) else {
                continue;
            };
            let media_type = media.get("type").and_then(Value::as_str).unwrap_or("photo");
            let is_photo = media_type == "photo";
            downloads.push(DownloadOption::new(
                &format!(
                    "Mídia {} ({})",
                    idx + 1,
                    if is_photo { "Imagem JPG" } else { "Arquivo" }
                ),
                url,
                if is_photo { "jpg" } else { "mp4" },
                if is_photo { "image" } else { "video" },
                idx == 0,
            ));
        }
    }

    if downloads.is_empty() {
        return None;
    }

    downloads.push(DownloadOption::new(
        "Stream Direto (d.fxtwitter)",
        &format!("https://d.fxtwitter.com/i/status/{tweet_id}.mp4"),
        "mp4",
        "video",
        false,
    ));

    let screen_name = str_at(tweet, "/author/screen_name");
    let author_name = str_at(tweet, "/author/name");
    let author = if !author_name.is_empty() || !screen_name.is_empty() {
        format!("{} (@{})", author_name, screen_name)
    } else {
        "@twitter".to_string()
    };
    let thumbnail = videos
        .first()
        .and_then(|v| v.get("thumbnail_url"))
        .and_then(Value::as_str)
        .or_else(|| {
            all_media
                .first()
                .and_then(|m| m.get("thumbnail_url"))
                .and_then(Value::as_str)
        })
        .unwrap_or("")
        .to_string();
    let preview_url = downloads[0].url.clone();
    let preview_type = downloads[0].kind.clone();
    let text = str_at(tweet, "/text");
    let title = if text.is_empty() {
        format!("Post #{tweet_id}")
    } else {
        text.to_string()
    };
    let screen_or_i = if screen_name.is_empty() { "i" } else { screen_name };
    let screen_or_video = if screen_name.is_empty() { "video" } else { screen_name };

    filter_by_quality_and_mode(&mut downloads, &options.mode, &options.quality);

    Some(ResolveResult {
        platform: "X / Twitter".to_string(),
        engine: "FixTweet/FxTwitter API".to_string(),
        author,
        avatar: str_at(tweet, "/author/avatar_url").to_string(),
        title,
        preview_url,
        preview_type,
        thumbnail,
        fix_embed_url: format!("https://fxtwitter.com/{screen_or_i}/status/{tweet_id}"),
        filename_base: format!("twitter_{screen_or_video}_{tweet_id}"),
        downloads,
    })
}

fn twitter_result_from_vx(vx: &Value, tweet_id: &str, options: &ResolveOptions) -> Option<ResolveResult> {
    let media = vx.get("media_extended").and_then(Value::as_array)?;
    if media.is_empty() {
        return None;
    }

    let mut downloads: Vec<DownloadOption> = Vec::new();
    for (idx, item) in media.iter().enumerate() {
        let Some(url) = item.get("url").and_then(Value::as_str).filter(|u| !u.is_empty()) else {
            continue;
        };
        let media_type = item.get("type").and_then(Value::as_str).unwrap_or("video");
        let is_image = media_type == "image";
        downloads.push(DownloadOption::new(
            &format!(
                "{} {}",
                if is_image { "Imagem" } else { "Vídeo MP4" },
                idx + 1
            ),
            url,
            if is_image { "jpg" } else { "mp4" },
            if is_image { "image" } else { "video" },
            idx == 0,
        ));
    }
    if downloads.is_empty() {
        return None;
    }

    let user_name = str_at(vx, "/user_name");
    let screen_name = str_at(vx, "/user_screen_name");
    let thumbnail = media
        .first()
        .and_then(|m| m.get("thumbnail_url"))
        .and_then(Value::as_str)
        .unwrap_or("")
        .to_string();
    let preview_url = downloads[0].url.clone();
    let preview_type = downloads[0].kind.clone();
    let text = str_at(vx, "/text");
    let preview = downloads[0].url.clone();
    let _ = preview;
    filter_by_quality_and_mode(&mut downloads, &options.mode, &options.quality);
    let screen_or_user = if screen_name.is_empty() { "user" } else { screen_name };
    let screen_or_media = if screen_name.is_empty() { "media" } else { screen_name };

    Some(ResolveResult {
        platform: "X / Twitter".to_string(),
        engine: "dylanpdx/BetterTwitFix (VxTwitter)".to_string(),
        author: format!("{user_name} (@{screen_or_user})"),
        avatar: str_at(vx, "/user_profile_image_url").to_string(),
        title: if text.is_empty() {
            format!("Post #{tweet_id}")
        } else {
            text.to_string()
        },
        preview_url,
        preview_type,
        thumbnail,
        fix_embed_url: format!("https://vxtwitter.com/{screen_or_user}/status/{tweet_id}"),
        filename_base: format!("vxtwitter_{screen_or_media}_{tweet_id}"),
        downloads,
    })
}

// ---------------------------------------------------------------------------
// TikTok (TikWM API + VxTikTok / tnktok)
// ---------------------------------------------------------------------------

fn absolute_tikwm_url(value: &str) -> String {
    if value.starts_with("http://") || value.starts_with("https://") {
        value.to_string()
    } else if value.starts_with('/') {
        format!("https://www.tikwm.com{value}")
    } else {
        format!("https://www.tikwm.com/{value}")
    }
}

fn normalize_tiktok_url(raw_url: &str) -> String {
    let mut normalized = raw_url.to_string();
    for (from, to) in [
        ("vxtiktok.com", "www.tiktok.com"),
        ("tnktok.com", "www.tiktok.com"),
        ("tfxktok.com", "www.tiktok.com"),
    ] {
        if let Ok(url) = Url::parse(&normalized) {
            if let Some(host) = url.host_str() {
                if host.to_ascii_lowercase().contains(from) {
                    let replaced = normalized.replacen(host, to, 1);
                    normalized = replaced;
                }
            }
        }
    }
    normalized
}

fn resolve_tiktok(raw_url: &str, options: &ResolveOptions) -> Result<ResolveResult, String> {
    let normalized_url = normalize_tiktok_url(raw_url);
    let api_url = format!(
        "https://www.tikwm.com/api/?url={}&hd=1",
        urlencode(&normalized_url)
    );
    let agent = new_agent(30);
    let json = get_json(&agent, &api_url, "application/json")
        .map_err(|err| format!("Não foi possível contatar o motor TikTok ({}).", short_error(err)))?;

    if json.get("code").and_then(Value::as_i64) != Some(0) {
        let msg = json
            .get("msg")
            .and_then(Value::as_str)
            .filter(|m| !m.is_empty())
            .unwrap_or("Não foi possível extrair o vídeo deste link do TikTok.");
        return Err(msg.to_string());
    }
    let d = json
        .get("data")
        .filter(|v| v.is_object())
        .ok_or_else(|| "O motor TikTok respondeu sem dados do vídeo.".to_string())?;

    let mut downloads: Vec<DownloadOption> = Vec::new();
    let hdplay = d.get("hdplay").and_then(Value::as_str).unwrap_or("");
    let play = d.get("play").and_then(Value::as_str).unwrap_or("");
    let music = d.get("music").and_then(Value::as_str).unwrap_or("");
    let wmplay = d.get("wmplay").and_then(Value::as_str).unwrap_or("");

    if !hdplay.is_empty() {
        downloads.push(
            DownloadOption::new(
                "Vídeo HD (Sem Marca d'Água)",
                &absolute_tikwm_url(hdplay),
                "mp4",
                "video",
                options.mode != "audio",
            )
            .with_height(1080),
        );
    }
    if !play.is_empty() {
        downloads.push(
            DownloadOption::new(
                "Vídeo MP4 (Sem Marca d'Água)",
                &absolute_tikwm_url(play),
                "mp4",
                "video",
                hdplay.is_empty() && options.mode != "audio",
            )
            .with_height(720),
        );
    }
    if !music.is_empty() {
        downloads.push(DownloadOption::new(
            "Áudio Original (MP3)",
            &absolute_tikwm_url(music),
            "mp3",
            "audio",
            options.mode == "audio",
        ));
    }
    if !wmplay.is_empty() {
        downloads.push(
            DownloadOption::new(
                "Vídeo com Marca d'Água",
                &absolute_tikwm_url(wmplay),
                "mp4",
                "video",
                false,
            )
            .with_height(540),
        );
    }

    if let Some(images) = d.get("images").and_then(Value::as_array) {
        let had_videos = !downloads.is_empty();
        for (idx, image) in images.iter().filter_map(Value::as_str).enumerate() {
            downloads.push(DownloadOption::new(
                &format!("Foto {} (Slide)", idx + 1),
                image,
                "jpg",
                "image",
                idx == 0 && !had_videos,
            ));
        }
    }

    if downloads.is_empty() {
        return Err("O TikTok não retornou nenhum vídeo, áudio ou imagem para este link.".to_string());
    }

    let fix_links = generate_fix_embed_links(&normalized_url);
    let preview_url = downloads[0].url.clone();
    let preview_type = downloads[0].kind.clone();
    let id = d.get("id").and_then(Value::as_str).unwrap_or("");
    let unique_id = str_at(d, "/author/unique_id");
    let nickname = str_at(d, "/author/nickname");
    let author = if !nickname.is_empty() || !unique_id.is_empty() {
        format!("{nickname} (@{unique_id})")
    } else {
        "@tiktok".to_string()
    };
    let title = d
        .get("title")
        .and_then(Value::as_str)
        .filter(|t| !t.is_empty())
        .map(str::to_string)
        .unwrap_or_else(|| format!("TikTok #{}", if id.is_empty() { "video" } else { id }));
    let id_or_ts = if id.is_empty() {
        now_millis().to_string()
    } else {
        id.to_string()
    };
    let user_or_video = if unique_id.is_empty() { "video" } else { unique_id };

    filter_by_quality_and_mode(&mut downloads, &options.mode, &options.quality);

    Ok(ResolveResult {
        platform: "TikTok".to_string(),
        engine: "VxTikTok / TikWM Engine".to_string(),
        author,
        avatar: str_at(d, "/author/avatar").to_string(),
        title,
        preview_url,
        preview_type,
        thumbnail: d.get("cover").and_then(Value::as_str).unwrap_or("").to_string(),
        fix_embed_url: fix_links
            .first()
            .map(|l| l.url.clone())
            .unwrap_or_else(|| normalized_url.clone()),
        filename_base: format!("tiktok_{user_or_video}_{id_or_ts}"),
        downloads,
    })
}

// ---------------------------------------------------------------------------
// Reddit (JSON API + PullPush + Rxddit/OpenGraph fallback)
// ---------------------------------------------------------------------------

fn reddit_normalized_base(raw_url: &str) -> (String, Option<String>) {
    let raw = normalize_input(raw_url);
    let Ok(mut url) = Url::parse(&raw) else {
        return (raw, None);
    };
    let host = url.host_str().unwrap_or("").to_ascii_lowercase();
    let post_id = url
        .path_segments()
        .and_then(|segments| {
            let parts: Vec<String> = segments.map(str::to_string).collect();
            if let Some(pos) = parts.iter().position(|p| p.eq_ignore_ascii_case("comments")) {
                parts.get(pos + 1).cloned()
            } else if host == "redd.it" {
                parts.first().cloned()
            } else {
                None
            }
        })
        .filter(|s| !s.is_empty());

    let is_short = host == "redd.it" || host.ends_with(".redd.it");
    if host.contains("rxddit.com") || host.contains("vxreddit.com") {
        let _ = url.set_host(Some("www.reddit.com"));
    }
    url.set_query(None);
    url.set_fragment(None);
    let mut base = url.to_string();
    while base.ends_with('/') {
        base.pop();
    }
    if is_short {
        if let Some(id) = &post_id {
            base = format!("https://www.reddit.com/comments/{id}");
        }
    }
    (base, post_id)
}

fn reddit_result_from_post(post: &Value, raw_url: &str, options: &ResolveOptions) -> Option<ResolveResult> {
    let reddit_video = post
        .pointer("/secure_media/reddit_video")
        .filter(|v| v.is_object())
        .or_else(|| post.pointer("/media/reddit_video").filter(|v| v.is_object()))
        .or_else(|| {
            post.pointer("/crosspost_parent_list/0/secure_media/reddit_video")
                .filter(|v| v.is_object())
        });

    let mut downloads: Vec<DownloadOption> = Vec::new();
    let permalink = post.get("permalink").and_then(Value::as_str).unwrap_or("");
    let rx_permalink = if permalink.is_empty() {
        String::new()
    } else {
        format!("https://rxddit.com{permalink}")
    };
    let direct_rx = if permalink.is_empty() {
        String::new()
    } else {
        format!("https://d.rxddit.com{permalink}")
    };

    let fallback_url = reddit_video
        .and_then(|v| v.get("fallback_url"))
        .and_then(Value::as_str)
        .unwrap_or("");
    let height = reddit_video
        .and_then(|v| v.get("height"))
        .and_then(Value::as_u64)
        .unwrap_or(720) as u32;

    if !fallback_url.is_empty() {
        let video_url = fallback_url.split('?').next().unwrap_or(fallback_url).to_string();
        let base_url = match video_url.rfind('/') {
            Some(pos) => video_url[..pos].to_string(),
            None => String::new(),
        };

        if !direct_rx.is_empty() {
            downloads.push(
                DownloadOption::new(
                    &format!("Vídeo MP4 com Áudio (Rxddit {height}p)"),
                    &direct_rx,
                    "mp4",
                    "video",
                    options.mode != "audio",
                )
                .with_height(height),
            );
        }
        downloads.push(
            DownloadOption::new(
                &format!("Stream de Vídeo ({height}p)"),
                &video_url,
                "mp4",
                "video",
                downloads.is_empty(),
            )
            .with_height(height),
        );
        if !base_url.is_empty() {
            downloads.push(DownloadOption::new(
                "Faixa de Áudio (DASH_AUDIO_128.mp4)",
                &format!("{base_url}/DASH_AUDIO_128.mp4"),
                "mp4",
                "audio",
                options.mode == "audio",
            ));
        }
    } else if let Some(media_url) = post
        .get("url_overridden_by_dest")
        .and_then(Value::as_str)
        .filter(|u| !u.is_empty())
    {
        let is_gif = media_url.to_ascii_lowercase().ends_with(".gif");
        downloads.push(DownloadOption::new(
            "Mídia Original",
            media_url,
            if is_gif { "gif" } else { "jpg" },
            "image",
            true,
        ));
    }

    if downloads.is_empty() {
        return None;
    }

    let preview_type = downloads[0].kind.clone();
    let preview_url = if !fallback_url.is_empty() {
        fallback_url.to_string()
    } else {
        downloads[0].url.clone()
    };
    let author_name = post.get("author").and_then(Value::as_str).unwrap_or("reddit");
    let subreddit = post.get("subreddit").and_then(Value::as_str).unwrap_or("all");
    let post_id = post.get("id").and_then(Value::as_str).unwrap_or("");
    let id_or_ts = if post_id.is_empty() {
        now_millis().to_string()
    } else {
        post_id.to_string()
    };
    let sub_or_post = if post.get("subreddit").and_then(Value::as_str).is_some() {
        subreddit
    } else {
        "post"
    };
    let thumbnail = post
        .get("thumbnail")
        .and_then(Value::as_str)
        .filter(|t| t.starts_with("http"))
        .unwrap_or("")
        .to_string();
    let title = post
        .get("title")
        .and_then(Value::as_str)
        .filter(|t| !t.is_empty())
        .unwrap_or("Post do Reddit")
        .to_string();

    filter_by_quality_and_mode(&mut downloads, &options.mode, &options.quality);

    Some(ResolveResult {
        platform: "Reddit".to_string(),
        engine: "FxReddit (Rxddit) + Reddit JSON".to_string(),
        author: format!("u/{author_name} (r/{subreddit})"),
        avatar: String::new(),
        title,
        preview_url,
        preview_type,
        thumbnail,
        fix_embed_url: if rx_permalink.is_empty() {
            raw_url.to_string()
        } else {
            rx_permalink
        },
        filename_base: format!("reddit_{sub_or_post}_{id_or_ts}"),
        downloads,
    })
}

fn reddit_post_from_json(json: &Value) -> Option<Value> {
    json.pointer("/0/data/children/0/data")
        .filter(|v| v.is_object())
        .cloned()
}

fn reddit_og_fallback(base_url: &str, agent: &ureq::Agent, options: &ResolveOptions) -> Option<ResolveResult> {
    let display_url = base_url.replace("https://www.reddit.com", "https://rxddit.com");
    let path_part = Url::parse(&display_url).ok()?;
    let mut path = path_part.path().to_string();
    if let Some(q) = path_part.query() {
        path.push('?');
        path.push_str(q);
    }
    let fix_url = format!("https://rxddit.com{path}");
    let html = get_text(agent, &fix_url, "text/html,application/xhtml+xml", Some(UA_DISCORD)).ok()?;
    let tags = parse_meta_tags(&html);
    let video = meta_content(&tags, &["og:video:secure_url", "og:video", "twitter:player:stream"]);
    let image = meta_content(&tags, &["og:image", "twitter:image"]);
    let video_url = video.map(|v| resolve_against(&fix_url, &v)).unwrap_or_default();
    let image_url = image.map(|v| resolve_against(&fix_url, &v)).unwrap_or_default();
    if video_url.is_empty() && image_url.is_empty() {
        return None;
    }
    let title = meta_content(&tags, &["og:description", "og:title"]).unwrap_or_else(|| "Vídeo do Reddit".to_string());
    let author = meta_content(&tags, &["twitter:title", "og:site_name"]).unwrap_or_else(|| "Reddit".to_string());
    let mut downloads = Vec::new();
    if !video_url.is_empty() {
        downloads.push(DownloadOption::new(
            "Baixar Vídeo MP4 (FixEmbed Stream)",
            &video_url,
            "mp4",
            "video",
            true,
        ));
    } else if !image_url.is_empty() {
        downloads.push(DownloadOption::new(
            "Baixar Imagem (Original)",
            &image_url,
            "jpg",
            "image",
            true,
        ));
    }
    if downloads.is_empty() {
        return None;
    }
    let preview_url = if !video_url.is_empty() { video_url.clone() } else { image_url.clone() };
    let preview_type = if !video_url.is_empty() { "video" } else { "image" };
    filter_by_quality_and_mode(&mut downloads, &options.mode, &options.quality);
    Some(ResolveResult {
        platform: "Reddit".to_string(),
        engine: "FixEmbed OpenGraph Scraper (Discordbot)".to_string(),
        author,
        avatar: String::new(),
        title,
        preview_url,
        preview_type: preview_type.to_string(),
        thumbnail: image_url,
        fix_embed_url: fix_url,
        filename_base: format!("reddit_{}", now_millis()),
        downloads,
    })
}

fn reddit_fallback_result(base_url: &str, options: &ResolveOptions) -> ResolveResult {
    let rx_url = base_url.replace("https://www.reddit.com", "https://rxddit.com");
    let direct_url = base_url.replace("https://www.reddit.com", "https://d.rxddit.com");
    let mut downloads = vec![DownloadOption::new(
        "Vídeo MP4 (via d.rxddit.com)",
        &direct_url,
        "mp4",
        "video",
        true,
    )];
    filter_by_quality_and_mode(&mut downloads, &options.mode, &options.quality);
    ResolveResult {
        platform: "Reddit".to_string(),
        engine: "MinnDevelopment/fxreddit (Rxddit)".to_string(),
        author: "u/reddit".to_string(),
        avatar: String::new(),
        title: "Vídeo do Reddit via Rxddit".to_string(),
        preview_url: direct_url,
        preview_type: "video".to_string(),
        thumbnail: String::new(),
        fix_embed_url: rx_url,
        filename_base: format!("reddit_{}", now_millis()),
        downloads,
    }
}

fn resolve_reddit(raw_url: &str, options: &ResolveOptions) -> Result<ResolveResult, String> {
    let (base_url, post_id) = reddit_normalized_base(raw_url);
    let agent = new_agent(22);
    let json_urls = [
        format!("{base_url}.json?raw_json=1"),
        format!("https://old.reddit.com{}.json?raw_json=1", Url::parse(&base_url).map(|u| u.path().to_string()).unwrap_or_default()),
    ];

    for json_url in &json_urls {
        if let Ok(json) = get_json(&agent, json_url, "application/json") {
            if let Some(post) = reddit_post_from_json(&json) {
                if let Some(result) = reddit_result_from_post(&post, raw_url, options) {
                    return Ok(result);
                }
            }
        }
    }

    // Fallback 2: API de arquivo PullPush (útil quando o Reddit bloqueia o IP do celular).
    if let Some(id) = &post_id {
        let pullpush = format!("https://api.pullpush.io/reddit/search/submission/?ids={}", urlencode(id));
        if let Ok(json) = get_json(&agent, &pullpush, "application/json") {
            if let Some(post) = json.pointer("/data/0").filter(|v| v.is_object()) {
                if let Some(result) = reddit_result_from_post(post, raw_url, options) {
                    return Ok(result);
                }
            }
        }
    }

    // Fallback 3: tags OpenGraph do Rxddit com User-Agent de bot (mesma ideia do server.js).
    if let Some(result) = reddit_og_fallback(&base_url, &agent, options) {
        return Ok(result);
    }

    // Fallback 4: link direto d.rxddit.com (mesmo comportamento do app de PC).
    Ok(reddit_fallback_result(&base_url, options))
}

// ---------------------------------------------------------------------------
// Bluesky (ATProto público + FxBsky)
// ---------------------------------------------------------------------------

fn bsky_handle_and_rkey(raw_url: &str) -> Option<(String, String)> {
    let url = Url::parse(&normalize_input(raw_url)).ok()?;
    let parts: Vec<String> = url
        .path_segments()?
        .filter(|s| !s.is_empty())
        .map(|s| s.to_string())
        .collect();
    let profile_pos = parts.iter().position(|p| p.eq_ignore_ascii_case("profile"))?;
    let handle = parts.get(profile_pos + 1)?.clone();
    let post_pos = parts.iter().position(|p| p.eq_ignore_ascii_case("post"))?;
    let rkey = parts.get(post_pos + 1)?.clone();
    if handle.is_empty() || rkey.is_empty() {
        return None;
    }
    Some((handle, rkey))
}

fn resolve_bluesky(raw_url: &str, options: &ResolveOptions) -> Result<ResolveResult, String> {
    let (handle_or_did, rkey) = bsky_handle_and_rkey(raw_url).ok_or_else(|| {
        "Formato de link do Bluesky inválido. Use bsky.app/profile/usuario/post/id".to_string()
    })?;
    let agent = new_agent(25);

    let did = if handle_or_did.starts_with("did:") {
        handle_or_did.clone()
    } else {
        let resolve_url = format!(
            "https://public.api.bsky.app/xrpc/com.atproto.identity.resolveHandle?handle={}",
            urlencode(&handle_or_did)
        );
        let data = get_json(&agent, &resolve_url, "application/json").map_err(|err| {
            format!(
                "Não foi possível resolver o usuário do Bluesky ({}).",
                short_error(err)
            )
        })?;
        data.get("did")
            .and_then(Value::as_str)
            .filter(|s| !s.is_empty())
            .ok_or_else(|| "O Bluesky não retornou o DID deste usuário.".to_string())?
            .to_string()
    };

    let at_uri = format!("at://{did}/app.bsky.feed.post/{rkey}");
    let thread_url = format!(
        "https://public.api.bsky.app/xrpc/app.bsky.feed.getPostThread?uri={}&depth=0",
        urlencode(&at_uri)
    );
    let thread = get_json(&agent, &thread_url, "application/json").map_err(|err| {
        format!(
            "Não foi possível buscar os dados do post no Bluesky ({}).",
            short_error(err)
        )
    })?;
    let post = thread
        .pointer("/thread/post")
        .filter(|p| p.is_object())
        .ok_or_else(|| "Post do Bluesky não encontrado (pode ter sido apagado ou ser privado).".to_string())?;

    let embed = post.get("embed").unwrap_or(&Value::Null);
    let mut downloads: Vec<DownloadOption> = Vec::new();

    let video_cid = post
        .pointer("/record/embed/video/ref/$link")
        .and_then(Value::as_str)
        .or_else(|| {
            post.pointer("/record/embed/media/video/ref/$link")
                .and_then(Value::as_str)
        })
        .unwrap_or("");

    if !video_cid.is_empty() {
        let raw_blob_url = format!(
            "https://bsky.social/xrpc/com.atproto.sync.getBlob?did={}&cid={}",
            urlencode(&did),
            urlencode(video_cid)
        );
        downloads.push(DownloadOption::new(
            "Vídeo MP4 Original (ATProto Blob Direto)",
            &raw_blob_url,
            "mp4",
            "video",
            true,
        ));
    }

    if let Some(playlist) = embed.get("playlist").and_then(Value::as_str).filter(|s| !s.is_empty()) {
        downloads.push(DownloadOption::new(
            "Stream HLS (m3u8)",
            playlist,
            "m3u8",
            "video",
            downloads.is_empty(),
        ));
    }

    if let Some(images) = embed.get("images").and_then(Value::as_array) {
        for (idx, image) in images.iter().enumerate() {
            let Some(url) = image.get("fullsize").and_then(Value::as_str).filter(|s| !s.is_empty()) else {
                continue;
            };
            downloads.push(DownloadOption::new(
                &format!("Imagem {} (Fullsize)", idx + 1),
                url,
                "jpg",
                "image",
                idx == 0 && downloads.is_empty(),
            ));
        }
    }

    if downloads.is_empty() {
        return Err("Este post do Bluesky não possui mídia de vídeo ou imagem.".to_string());
    }

    let handle = post
        .pointer("/author/handle")
        .and_then(Value::as_str)
        .filter(|s| !s.is_empty())
        .unwrap_or(&handle_or_did)
        .to_string();
    let display_name = str_at(post, "/author/displayName");
    let title = post
        .pointer("/record/text")
        .and_then(Value::as_str)
        .filter(|s| !s.is_empty())
        .map(str::to_string)
        .unwrap_or_else(|| format!("Post Bluesky #{rkey}"));
    let preview_url = downloads[0].url.clone();
    let preview_type = if downloads[0].kind == "image" { "image" } else { "video" }.to_string();
    let handle_for_file = handle.replace('.', "_");

    filter_by_quality_and_mode(&mut downloads, &options.mode, &options.quality);

    Ok(ResolveResult {
        platform: "Bluesky".to_string(),
        engine: "ATProto API + FxBsky".to_string(),
        author: format!("{display_name} (@{handle})"),
        avatar: str_at(post, "/author/avatar").to_string(),
        title,
        preview_url,
        preview_type,
        thumbnail: embed.get("thumbnail").and_then(Value::as_str).unwrap_or("").to_string(),
        fix_embed_url: format!("https://fxbsky.app/profile/{handle}/post/{rkey}"),
        filename_base: format!("bsky_{handle_for_file}_{rkey}"),
        downloads,
    })
}

// ---------------------------------------------------------------------------
// Cobalt API (v10) + fallback público
// ---------------------------------------------------------------------------

fn cobalt_extension(filename: &str, is_audio: bool) -> String {
    filename
        .rsplit_once('.')
        .map(|(_, ext)| ext.to_ascii_lowercase())
        .filter(|ext| {
            matches!(
                ext.as_str(),
                "mp4" | "webm" | "mov" | "mkv" | "m4v" | "mp3" | "m4a" | "ogg" | "opus" | "wav" | "aac" | "flac"
            )
        })
        .unwrap_or_else(|| if is_audio { "mp3".to_string() } else { "mp4".to_string() })
}

fn query_cobalt(
    agent: &ureq::Agent,
    raw_url: &str,
    options: &ResolveOptions,
    api_url: &str,
    api_key: &str,
) -> Result<ResolveResult, String> {
    let parsed = Url::parse(api_url).map_err(|_| "endereço inválido".to_string())?;
    if parsed.scheme() != "http" && parsed.scheme() != "https" {
        return Err("endereço precisa começar com https://".to_string());
    }
    let host = parsed.host_str().unwrap_or("cobalt").to_string();

    let mut headers: Vec<(&str, &str)> = Vec::new();
    let auth_header;
    if !api_key.is_empty() {
        auth_header = if api_key.starts_with("Api-Key") || api_key.starts_with("Bearer") {
            api_key.to_string()
        } else {
            format!("Api-Key {api_key}")
        };
        headers.push(("Authorization", auth_header.as_str()));
    }

    let body = json!({
        "url": raw_url,
        "videoQuality": if options.quality == "max" { "max".to_string() } else { options.quality.clone() },
        "audioFormat": "mp3",
        "downloadMode": options.mode,
    });
    let data = post_json(agent, api_url, &headers, &body).map_err(|err| short_error(err))?;

    if let Some(url) = data.get("url").and_then(Value::as_str).filter(|u| !u.is_empty()) {
        let status = data.get("status").and_then(Value::as_str).unwrap_or("stream");
        let filename = data.get("filename").and_then(Value::as_str).unwrap_or("");
        let is_audio = options.mode == "audio";
        let ext = cobalt_extension(filename, is_audio);
        let filename_base = if filename.is_empty() {
            format!("cobalt_{}", now_millis())
        } else {
            filename.rsplit_once('.').map(|(base, _)| base.to_string()).unwrap_or_else(|| filename.to_string())
        };
        let kind = if is_audio { "audio" } else { "video" };
        let preview_type = if is_audio { "audio" } else { "video" };
        let fix_url = generate_fix_embed_links(raw_url)
            .first()
            .map(|l| l.url.clone())
            .unwrap_or_else(|| raw_url.to_string());
        let platform = detect_platform(raw_url)
            .map(|p| p.name)
            .unwrap_or_else(|| "Mídia".to_string());
        let mut downloads = vec![DownloadOption::new(
            &format!("Download Direto ({status})"),
            url,
            &ext,
            kind,
            true,
        )];
        filter_by_quality_and_mode(&mut downloads, &options.mode, &options.quality);
        return Ok(ResolveResult {
            platform,
            engine: format!("Cobalt API ({host})"),
            author: "cobalt.tools protocol".to_string(),
            avatar: String::new(),
            title: if filename.is_empty() { raw_url.to_string() } else { filename.to_string() },
            preview_url: url.to_string(),
            preview_type: preview_type.to_string(),
            thumbnail: String::new(),
            fix_embed_url: fix_url,
            filename_base,
            downloads,
        });
    }

    if let Some(picker) = data.get("picker").and_then(Value::as_array).filter(|p| !p.is_empty()) {
        let mut downloads = Vec::new();
        for (idx, item) in picker.iter().enumerate() {
            let Some(url) = item.get("url").and_then(Value::as_str).filter(|u| !u.is_empty()) else {
                continue;
            };
            let item_type = item.get("type").and_then(Value::as_str).unwrap_or("video");
            let is_photo = item_type == "photo";
            downloads.push(DownloadOption::new(
                &format!("Item {} ({item_type})", idx + 1),
                url,
                if is_photo { "jpg" } else { "mp4" },
                if is_photo { "image" } else { "video" },
                idx == 0,
            ));
        }
        if !downloads.is_empty() {
            let preview_url = downloads[0].url.clone();
            let preview_type = if downloads[0].kind == "image" { "image" } else { "video" };
            let fix_url = generate_fix_embed_links(raw_url)
                .first()
                .map(|l| l.url.clone())
                .unwrap_or_else(|| raw_url.to_string());
            let platform = detect_platform(raw_url)
                .map(|p| p.name)
                .unwrap_or_else(|| "Galeria".to_string());
            let thumbnail = picker
                .first()
                .and_then(|item| item.get("thumb"))
                .and_then(Value::as_str)
                .unwrap_or("")
                .to_string();
            filter_by_quality_and_mode(&mut downloads, &options.mode, &options.quality);
            return Ok(ResolveResult {
                platform,
                engine: format!("Cobalt API ({host})"),
                author: "Galeria Multi-Mídia".to_string(),
                avatar: String::new(),
                title: raw_url.to_string(),
                preview_url,
                preview_type: preview_type.to_string(),
                thumbnail,
                fix_embed_url: fix_url,
                filename_base: format!("cobalt_picker_{}", now_millis()),
                downloads,
            });
        }
    }

    let status = data.get("status").and_then(Value::as_str).unwrap_or("desconhecido");
    Err(format!("sem link de mídia (status: {status})"))
}

fn try_cobalt(raw_url: &str, options: &ResolveOptions) -> Result<Option<ResolveResult>, Vec<String>> {
    let agent = new_agent(50);
    let mut errors: Vec<String> = Vec::new();
    let mut attempted = 0usize;

    if !options.cobalt_url.is_empty() {
        attempted += 1;
        match query_cobalt(&agent, raw_url, options, &options.cobalt_url, &options.cobalt_key) {
            Ok(result) => return Ok(Some(result)),
            Err(err) => errors.push(format!("{}: {}", host_of(&options.cobalt_url), short_error(err))),
        }
    }

    for instance in PUBLIC_COBALT_INSTANCES {
        attempted += 1;
        match query_cobalt(&agent, raw_url, options, instance, "") {
            Ok(result) => return Ok(Some(result)),
            Err(err) => errors.push(format!("{}: {}", host_of(instance), short_error(err))),
        }
    }

    if attempted == 0 {
        errors.push("nenhuma instância configurada".to_string());
    }
    Err(errors)
}

// ---------------------------------------------------------------------------
// Instagram (Cobalt + InstaFix / DDInstagram)
// ---------------------------------------------------------------------------

fn instagram_shortcode(raw_url: &str) -> Option<String> {
    let url = Url::parse(&normalize_input(raw_url)).ok()?;
    let parts: Vec<&str> = url.path_segments()?.filter(|s| !s.is_empty()).collect();
    for (idx, part) in parts.iter().enumerate() {
        if matches!(part.to_ascii_lowercase().as_str(), "p" | "reel" | "reels" | "tv") {
            if let Some(code) = parts.get(idx + 1) {
                if !code.is_empty() {
                    return Some((*code).to_string());
                }
            }
        }
    }
    None
}

fn resolve_instagram(raw_url: &str, options: &ResolveOptions) -> Result<ResolveResult, String> {
    let shortcode = instagram_shortcode(raw_url);

    match try_cobalt(raw_url, options) {
        Ok(Some(result)) => return Ok(result),
        Ok(None) => {}
        Err(errors) => {
            if let Some(code) = &shortcode {
                // Fallback direto via InstaFix/DDInstagram, como no app de PC.
                let dd_video_url = format!("https://ddinstagram.com/videos/{code}/1");
                let kk_video_url = format!("https://kkinstagram.com/p/{code}/");
                let mut downloads = vec![
                    DownloadOption::new(
                        "Baixar Vídeo MP4 (via InstaFix / DDInstagram)",
                        &dd_video_url,
                        "mp4",
                        "video",
                        true,
                    ),
                    DownloadOption::new(
                        "Abrir Embed KKInstagram",
                        &kk_video_url,
                        "mp4",
                        "video",
                        false,
                    ),
                ];
                filter_by_quality_and_mode(&mut downloads, &options.mode, &options.quality);
                return Ok(ResolveResult {
                    platform: "Instagram".to_string(),
                    engine: "Wikidepia/InstaFix (DDInstagram)".to_string(),
                    author: "@instagram".to_string(),
                    avatar: String::new(),
                    title: format!("Instagram Reel/Post #{code}"),
                    preview_url: dd_video_url.clone(),
                    preview_type: "video".to_string(),
                    thumbnail: format!("https://ddinstagram.com/images/{code}/1"),
                    fix_embed_url: format!("https://ddinstagram.com/reel/{code}"),
                    filename_base: format!("instagram_{code}"),
                    downloads,
                });
            }
            return Err(format!(
                "O Instagram não pôde ser resolvido agora. Cobalt: {}. Verifique o link (Reel ou Post) ou configure uma instância Cobalt em Ajustes.",
                errors.join("; ")
            ));
        }
    }

    Err(
        "Link do Instagram não reconhecido. Use um link de Reel ou Post (/reel/... ou /p/...)."
            .to_string(),
    )
}

// ---------------------------------------------------------------------------
// YouTube / genéricos / arquivo direto
// ---------------------------------------------------------------------------

fn resolve_direct(raw_url: &str, options: &ResolveOptions) -> ResolveResult {
    let url = Url::parse(&normalize_input(raw_url)).ok();
    let path = url.as_ref().map(|u| u.path()).unwrap_or("");
    let ext = path
        .rsplit_once('.')
        .map(|(_, ext)| ext.to_ascii_lowercase())
        .filter(|e| !e.is_empty())
        .unwrap_or_else(|| "mp4".to_string());
    let is_audio = matches!(ext.as_str(), "mp3" | "m4a" | "ogg" | "wav");
    let host = url
        .as_ref()
        .and_then(|u| u.host_str())
        .unwrap_or("")
        .to_string();
    let file_name = path.rsplit('/').next().filter(|s| !s.is_empty()).unwrap_or("midia");
    let title = percent_decode(file_name);
    let mut downloads = vec![DownloadOption::new(
        &format!("Baixar Arquivo (.{ext})"),
        raw_url,
        &ext,
        if is_audio { "audio" } else { "video" },
        true,
    )];
    filter_by_quality_and_mode(&mut downloads, &options.mode, &options.quality);
    ResolveResult {
        platform: "Arquivo Direto".to_string(),
        engine: "Direct Media Stream".to_string(),
        author: host,
        avatar: String::new(),
        title: if title.is_empty() { "midia".to_string() } else { title },
        preview_url: raw_url.to_string(),
        preview_type: if is_audio { "audio" } else { "video" }.to_string(),
        thumbnail: String::new(),
        fix_embed_url: raw_url.to_string(),
        filename_base: format!("direct_{}", now_millis()),
        downloads,
    }
}

fn percent_decode(input: &str) -> String {
    let bytes = input.as_bytes();
    let mut out: Vec<u8> = Vec::with_capacity(bytes.len());
    let mut i = 0;
    while i < bytes.len() {
        if bytes[i] == b'%' && i + 2 < bytes.len() {
            let hex = &input[i + 1..i + 3];
            if let Ok(value) = u8::from_str_radix(hex, 16) {
                out.push(value);
                i += 3;
                continue;
            }
        }
        out.push(bytes[i]);
        i += 1;
    }
    String::from_utf8_lossy(&out).into_owned()
}

fn resolve_generic(raw_url: &str, options: &ResolveOptions) -> Result<ResolveResult, String> {
    let platform = detect_platform(raw_url);
    if platform.as_ref().is_some_and(|p| p.id == "direct") {
        return Ok(resolve_direct(raw_url, options));
    }

    match try_cobalt(raw_url, options) {
        Ok(Some(result)) => return Ok(result),
        Ok(None) => {}
        Err(errors) => {
            let is_youtube = platform.as_ref().is_some_and(|p| p.id == "youtube");
            let prefix = if is_youtube {
                "Não foi possível baixar do YouTube"
            } else {
                "Este site não foi resolvido pelos motores FixEmbed e o Cobalt falhou"
            };
            let hint = if options.cobalt_url.is_empty() {
                " Configure uma instância Cobalt própria em Ajustes (instâncias públicas mudam com frequência)."
            } else {
                " Verifique a instância configurada em Ajustes e tente novamente."
            };
            return Err(format!("{prefix}. Detalhes: {}.{hint}", errors.join("; ")));
        }
    }

    Err("Nenhum motor conseguiu extrair mídia deste link.".to_string())
}

// ---------------------------------------------------------------------------
// OpenGraph (parser puro, usado em fallbacks HTML)
// ---------------------------------------------------------------------------

fn decode_html_entities(input: &str) -> String {
    let mut out = input
        .replace("&amp;", "&")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("&apos;", "'")
        .replace("&lt;", "<")
        .replace("&gt;", ">");
    // Entidades numéricas simples (&#34; / &#x27;).
    while let Some(start) = out.find("&#") {
        let rest = &out[start + 2..];
        let Some(end) = rest.find(';').filter(|end| *end <= 8) else {
            break;
        };
        let entity = &rest[..end];
        let code = if let Some(hex) = entity.strip_prefix('x').or_else(|| entity.strip_prefix('X')) {
            u32::from_str_radix(hex, 16).ok()
        } else {
            entity.parse::<u32>().ok()
        };
        let Some(ch) = code.and_then(char::from_u32) else {
            break;
        };
        let mut replacement = String::with_capacity(out.len());
        replacement.push_str(&out[..start]);
        replacement.push(ch);
        replacement.push_str(&rest[end + 1..]);
        out = replacement;
    }
    out
}

/// Lê todas as tags `<meta ...>` do HTML e devolve os atributos (nome minúsculo → valor).
fn parse_meta_tags(html: &str) -> Vec<Vec<(String, String)>> {
    let lower = html.to_ascii_lowercase();
    let bytes = html.as_bytes();
    let mut tags: Vec<Vec<(String, String)>> = Vec::new();
    let mut cursor = 0usize;

    while let Some(rel) = lower[cursor..].find("<meta") {
        let start = cursor + rel;
        let after = start + 5;
        // Precisa ser a tag <meta seguida de espaço, / ou >.
        if let Some(next) = bytes.get(after) {
            if !next.is_ascii_whitespace() && *next != b'/' && *next != b'>' {
                cursor = after;
                continue;
            }
        } else {
            break;
        }
        let Some(rel_end) = lower[after..].find('>') else {
            break;
        };
        let end = after + rel_end;
        let inside = &html[after..end];
        let mut attrs: Vec<(String, String)> = Vec::new();
        let chars: Vec<(usize, char)> = inside.char_indices().collect();
        let mut i = 0usize;
        while i < chars.len() {
            while i < chars.len() && (chars[i].1.is_whitespace() || chars[i].1 == '/') {
                i += 1;
            }
            if i >= chars.len() {
                break;
            }
            let name_start = chars[i].0;
            while i < chars.len() && !chars[i].1.is_whitespace() && chars[i].1 != '=' && chars[i].1 != '/' {
                i += 1;
            }
            let name_end = if i < chars.len() { chars[i].0 } else { inside.len() };
            let name = inside[name_start..name_end].to_ascii_lowercase();
            while i < chars.len() && chars[i].1.is_whitespace() {
                i += 1;
            }
            if name.is_empty() || i >= chars.len() || chars[i].1 != '=' {
                continue;
            }
            i += 1;
            while i < chars.len() && chars[i].1.is_whitespace() {
                i += 1;
            }
            if i >= chars.len() {
                break;
            }
            let value: String;
            if chars[i].1 == '"' || chars[i].1 == '\'' {
                let quote = chars[i].1;
                let value_start = chars[i].0 + 1;
                i += 1;
                let mut value_end = inside.len();
                while i < chars.len() {
                    if chars[i].1 == quote {
                        value_end = chars[i].0;
                        i += 1;
                        break;
                    }
                    i += 1;
                }
                value = inside[value_start..value_end].to_string();
            } else {
                let value_start = chars[i].0;
                while i < chars.len() && !chars[i].1.is_whitespace() {
                    i += 1;
                }
                let value_end = if i < chars.len() { chars[i].0 } else { inside.len() };
                value = inside[value_start..value_end].to_string();
            }
            attrs.push((name, decode_html_entities(&value)));
        }
        if !attrs.is_empty() {
            tags.push(attrs);
        }
        cursor = end + 1;
    }
    tags
}

fn meta_content(tags: &[Vec<(String, String)>], keys: &[&str]) -> Option<String> {
    for key in keys {
        for attrs in tags {
            let property = attrs
                .iter()
                .find(|(name, _)| name == "property" || name == "name")
                .map(|(_, value)| value.as_str());
            if property == Some(*key) {
                if let Some((_, content)) = attrs.iter().find(|(name, _)| name == "content") {
                    if !content.is_empty() {
                        return Some(content.clone());
                    }
                }
            }
        }
    }
    None
}

fn resolve_against(base: &str, value: &str) -> String {
    match Url::parse(base).and_then(|b| b.join(value)) {
        Ok(url) => url.to_string(),
        Err(_) => value.to_string(),
    }
}

// ---------------------------------------------------------------------------
// Entrada principal
// ---------------------------------------------------------------------------

/// Roteia qualquer link para o motor correto.
pub fn resolve(raw_url: &str, options: &ResolveOptions) -> Result<ResolveResult, String> {
    let options = options.sanitized();
    let cleaned = extract_first_url(raw_url).unwrap_or_else(|| raw_url.trim().to_string());
    let platform = detect_platform(&cleaned).ok_or_else(|| {
        "Por favor, insira um link válido (começando com http:// ou https://).".to_string()
    })?;

    match platform.id.as_str() {
        "twitter" => resolve_twitter(&cleaned, &options),
        "tiktok" => resolve_tiktok(&cleaned, &options),
        "reddit" => resolve_reddit(&cleaned, &options),
        "bluesky" => resolve_bluesky(&cleaned, &options),
        "instagram" => resolve_instagram(&cleaned, &options),
        _ => resolve_generic(&cleaned, &options),
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn extracts_twitter_id() {
        assert_eq!(
            extract_twitter_id("https://x.com/user/status/12345?s=20").as_deref(),
            Some("12345")
        );
        assert_eq!(
            extract_twitter_id("https://twitter.com/i/statuses/999").as_deref(),
            Some("999")
        );
        assert_eq!(extract_twitter_id("https://x.com/user"), None);
    }

    #[test]
    fn extracts_video_resolution() {
        assert_eq!(
            extract_resolution("https://video.twimg.com/amplify_video/1/vid/avc1/1280x720/abc.mp4"),
            Some(("1280x720".to_string(), 720))
        );
        assert_eq!(extract_resolution("https://video.twimg.com/abc.mp4"), None);
    }

    #[test]
    fn parses_meta_tags_in_any_order() {
        let html = r#"<html><head>
            <meta content="https://cdn.example/video.mp4?a=1&amp;b=2" property="og:video" />
            <meta name="og:description" content="Título &quot;legal&quot;">
            <meta property='og:image' content='https://cdn.example/img.jpg'>
        </head></html>"#;
        let tags = parse_meta_tags(html);
        assert_eq!(
            meta_content(&tags, &["og:video"]).as_deref(),
            Some("https://cdn.example/video.mp4?a=1&b=2")
        );
        assert_eq!(
            meta_content(&tags, &["og:description"]).as_deref(),
            Some("Título \"legal\"")
        );
        assert_eq!(
            meta_content(&tags, &["og:image"]).as_deref(),
            Some("https://cdn.example/img.jpg")
        );
    }

    #[test]
    fn instagram_shortcode_from_variants() {
        assert_eq!(
            instagram_shortcode("https://www.instagram.com/reel/C4x8q5OPX6Z/?igsh=abc").as_deref(),
            Some("C4x8q5OPX6Z")
        );
        assert_eq!(
            instagram_shortcode("https://ddinstagram.com/p/ABC_123/").as_deref(),
            Some("ABC_123")
        );
        assert_eq!(instagram_shortcode("https://www.instagram.com/user/"), None);
    }

    #[test]
    fn bluesky_handle_and_rkey() {
        assert_eq!(
            bsky_handle_and_rkey("https://bsky.app/profile/bsky.app/post/3kabc?x=1"),
            Some(("bsky.app".to_string(), "3kabc".to_string()))
        );
        assert_eq!(bsky_handle_and_rkey("https://bsky.app/profile/bsky.app"), None);
    }

    #[test]
    fn reddit_normalization() {
        let (base, id) = reddit_normalized_base("https://rxddit.com/r/aww/comments/abc123/title/?utm=1");
        assert_eq!(base, "https://www.reddit.com/r/aww/comments/abc123/title");
        assert_eq!(id.as_deref(), Some("abc123"));
        let (short_base, short_id) = reddit_normalized_base("https://redd.it/abc123");
        assert_eq!(short_base, "https://www.reddit.com/comments/abc123");
        assert_eq!(short_id.as_deref(), Some("abc123"));
    }

    #[test]
    fn cobalt_extension_prefers_filename() {
        assert_eq!(cobalt_extension("video.mp4", false), "mp4");
        assert_eq!(cobalt_extension("song.mp3", true), "mp3");
        assert_eq!(cobalt_extension("", true), "mp3");
        assert_eq!(cobalt_extension("estranho.bin", false), "mp4");
    }

    #[test]
    fn percent_decode_handles_utf8() {
        assert_eq!(percent_decode("meu%20v%C3%ADdeo.mp4"), "meu vídeo.mp4");
    }
}
