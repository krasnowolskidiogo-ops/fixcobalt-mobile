use serde::{Deserialize, Serialize};

/// Uma opção de download retornada por um resolvedor.
#[derive(Debug, Clone, Serialize, Deserialize, PartialEq)]
pub struct DownloadOption {
    pub label: String,
    pub url: String,
    pub ext: String,
    /// "video" | "audio" | "image"
    #[serde(rename = "type")]
    pub kind: String,
    pub primary: bool,
    /// Altura aproximada do vídeo (usada para o filtro de qualidade).
    #[serde(rename = "qualityHeight", skip_serializing_if = "Option::is_none")]
    pub quality_height: Option<u32>,
}

impl DownloadOption {
    pub fn new(label: &str, url: &str, ext: &str, kind: &str, primary: bool) -> Self {
        Self {
            label: label.to_string(),
            url: url.to_string(),
            ext: ext.to_string(),
            kind: kind.to_string(),
            primary,
            quality_height: None,
        }
    }

    pub fn with_height(mut self, height: u32) -> Self {
        self.quality_height = Some(height);
        self
    }
}

/// Resultado completo de uma extração.
#[derive(Debug, Clone, Serialize, Deserialize, PartialEq)]
#[serde(rename_all = "camelCase")]
pub struct ResolveResult {
    pub platform: String,
    pub engine: String,
    pub author: String,
    pub avatar: String,
    pub title: String,
    pub preview_url: String,
    pub preview_type: String,
    pub thumbnail: String,
    pub fix_embed_url: String,
    pub filename_base: String,
    pub downloads: Vec<DownloadOption>,
}

/// Configurações de uma extração.
#[derive(Debug, Clone, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct ResolveOptions {
    pub mode: String,
    pub quality: String,
    pub cobalt_url: String,
    pub cobalt_key: String,
}

impl Default for ResolveOptions {
    fn default() -> Self {
        Self {
            mode: "auto".to_string(),
            quality: "max".to_string(),
            cobalt_url: String::new(),
            cobalt_key: String::new(),
        }
    }
}

impl ResolveOptions {
    pub fn sanitized(&self) -> Self {
        let mode = match self.mode.trim().to_ascii_lowercase().as_str() {
            "audio" => "audio",
            "mute" => "mute",
            _ => "auto",
        };
        let quality = match self.quality.trim().to_ascii_lowercase().as_str() {
            "1080" => "1080",
            "720" => "720",
            "480" => "480",
            "360" => "360",
            _ => "max",
        };
        Self {
            mode: mode.to_string(),
            quality: quality.to_string(),
            cobalt_url: self.cobalt_url.trim().to_string(),
            cobalt_key: self.cobalt_key.trim().to_string(),
        }
    }
}

/// Envelope devolvido à ponte JNI e à CLI.
#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct ResolveEnvelope {
    pub ok: bool,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub result: Option<ResolveResult>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub error: Option<String>,
}

impl ResolveEnvelope {
    pub fn success(result: ResolveResult) -> Self {
        Self {
            ok: true,
            result: Some(result),
            error: None,
        }
    }

    pub fn failure(message: impl Into<String>) -> Self {
        Self {
            ok: false,
            result: None,
            error: Some(message.into()),
        }
    }
}
