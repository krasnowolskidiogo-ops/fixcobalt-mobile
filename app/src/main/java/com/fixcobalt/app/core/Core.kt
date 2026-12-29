package com.fixcobalt.app.core

import org.json.JSONArray
import org.json.JSONObject

data class DownloadOption(
    val label: String,
    val url: String,
    val ext: String,
    val type: String,
    val primary: Boolean,
    val qualityHeight: Int?,
)

data class MediaResult(
    val platform: String,
    val engine: String,
    val author: String,
    val avatar: String,
    val title: String,
    val previewUrl: String,
    val previewType: String,
    val thumbnail: String,
    val fixEmbedUrl: String,
    val filenameBase: String,
    val downloads: List<DownloadOption>,
)

data class FixEmbedLink(val label: String, val url: String)

data class PlatformInfo(val id: String, val name: String, val repo: String)

sealed interface ResolveOutcome {
    data class Success(val result: MediaResult) : ResolveOutcome
    data class Failure(val message: String) : ResolveOutcome
}

/**
 * Fachada Kotlin do núcleo Rust. Toda a lógica de detecção de plataforma,
 * geração de links FixEmbed e extração de mídia fica no crate fixcobalt-core.
 */
object Core {
    fun version(): String = runCatching { RustCore.nativeVersion() }.getOrDefault("1.0.0").trim()

    fun extractUrl(text: String): String =
        runCatching { RustCore.nativeExtractUrl(text) }.getOrDefault("").trim()

    fun detectPlatform(input: String): PlatformInfo? {
        if (input.isBlank()) return null
        val raw = runCatching { RustCore.nativeDetectPlatform(input) }.getOrNull() ?: return null
        if (raw.isBlank() || raw == "null") return null
        return runCatching {
            val json = JSONObject(raw)
            val id = json.optString("id")
            if (id.isBlank()) null
            else PlatformInfo(id, json.optString("name"), json.optString("repo"))
        }.getOrNull()
    }

    fun fixEmbedLinks(input: String): List<FixEmbedLink> {
        if (input.isBlank()) return emptyList()
        val raw = runCatching { RustCore.nativeFixEmbedLinks(input) }.getOrNull() ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val item = array.optJSONObject(i) ?: continue
                    val url = item.optString("url")
                    if (url.isNotBlank()) add(FixEmbedLink(item.optString("label"), url))
                }
            }
        }.getOrDefault(emptyList())
    }

    fun resolve(
        input: String,
        mode: String,
        quality: String,
        cobaltUrl: String,
        cobaltKey: String,
    ): ResolveOutcome {
        val raw = runCatching {
            RustCore.nativeResolve(input, mode, quality, cobaltUrl, cobaltKey)
        }.getOrElse { error ->
            return ResolveOutcome.Failure(
                "Não foi possível chamar o núcleo nativo (${error.javaClass.simpleName}: ${error.message ?: "sem detalhes"})."
            )
        }

        return runCatching {
            val envelope = JSONObject(raw)
            val error = envelope.optString("error")
            val resultJson = envelope.optJSONObject("result")
            if (envelope.optBoolean("ok", false) && resultJson != null) {
                ResolveOutcome.Success(parseResult(resultJson))
            } else {
                ResolveOutcome.Failure(error.ifBlank { "Não foi possível extrair mídia deste link." })
            }
        }.getOrElse { error ->
            ResolveOutcome.Failure("Resposta inválida do núcleo Rust: ${error.message ?: "erro desconhecido"}")
        }
    }

    private fun parseResult(json: JSONObject): MediaResult {
        val downloads = mutableListOf<DownloadOption>()
        val array = json.optJSONArray("downloads") ?: JSONArray()
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            val url = item.optString("url")
            if (url.isBlank()) continue
            val quality = if (item.has("qualityHeight") && !item.isNull("qualityHeight")) {
                item.optInt("qualityHeight", 0).takeIf { it > 0 }
            } else {
                null
            }
            downloads.add(
                DownloadOption(
                    label = item.optString("label", "Baixar"),
                    url = url,
                    ext = item.optString("ext", "mp4"),
                    type = item.optString("type", "video"),
                    primary = item.optBoolean("primary", false),
                    qualityHeight = quality,
                )
            )
        }
        return MediaResult(
            platform = json.optString("platform", "Mídia"),
            engine = json.optString("engine", "FixCobalt"),
            author = json.optString("author"),
            avatar = json.optString("avatar"),
            title = json.optString("title"),
            previewUrl = json.optString("previewUrl"),
            previewType = json.optString("previewType", "video"),
            thumbnail = json.optString("thumbnail"),
            fixEmbedUrl = json.optString("fixEmbedUrl"),
            filenameBase = json.optString("filenameBase", "fixcobalt"),
            downloads = downloads,
        )
    }
}
