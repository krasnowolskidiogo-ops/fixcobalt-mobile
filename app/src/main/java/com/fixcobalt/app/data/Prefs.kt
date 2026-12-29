package com.fixcobalt.app.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class HistoryEntry(
    val platform: String,
    val engine: String,
    val title: String,
    val url: String,
    val fixEmbedUrl: String,
    val dateMillis: Long,
)

/** Armazenamento local privado do app (SharedPreferences). Nada é enviado para servidores nossos. */
class Prefs(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences("fixcobalt_prefs", Context.MODE_PRIVATE)

    var autoDownload: Boolean
        get() = prefs.getBoolean("auto_download", false)
        set(value) = prefs.edit().putBoolean("auto_download", value).apply()

    var cobaltUrl: String
        get() = prefs.getString("cobalt_url", "").orEmpty()
        set(value) = prefs.edit().putString("cobalt_url", value).apply()

    var cobaltKey: String
        get() = prefs.getString("cobalt_key", "").orEmpty()
        set(value) = prefs.edit().putString("cobalt_key", value).apply()

    fun loadHistory(): List<HistoryEntry> {
        val raw = prefs.getString("history", "[]").orEmpty()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val item = array.optJSONObject(i) ?: continue
                    val url = item.optString("url")
                    if (url.isBlank()) continue
                    add(
                        HistoryEntry(
                            platform = item.optString("platform", "Mídia"),
                            engine = item.optString("engine"),
                            title = item.optString("title", url),
                            url = url,
                            fixEmbedUrl = item.optString("fixEmbedUrl"),
                            dateMillis = item.optLong("dateMillis", 0L),
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun saveHistory(entries: List<HistoryEntry>) {
        val array = JSONArray()
        entries.forEach { entry ->
            array.put(
                JSONObject()
                    .put("platform", entry.platform)
                    .put("engine", entry.engine)
                    .put("title", entry.title)
                    .put("url", entry.url)
                    .put("fixEmbedUrl", entry.fixEmbedUrl)
                    .put("dateMillis", entry.dateMillis)
            )
        }
        prefs.edit().putString("history", array.toString()).apply()
    }

    /** Acrescenta no topo, remove duplicata do mesmo link e limita a 40 itens (como no app de PC). */
    fun appendHistory(entry: HistoryEntry): List<HistoryEntry> {
        val updated = (listOf(entry) + loadHistory().filterNot { it.url == entry.url }).take(40)
        saveHistory(updated)
        return updated
    }

    fun clearHistory() {
        prefs.edit().remove("history").apply()
    }
}
