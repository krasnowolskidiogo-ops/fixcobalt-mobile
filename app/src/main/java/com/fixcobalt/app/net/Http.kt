package com.fixcobalt.app.net

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

internal object Http {
    const val BROWSER_UA =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

    /**
     * Abre uma conexão GET seguindo redirecionamentos (inclusive http -> https) manualmente.
     * Lança IOException com mensagem em português para respostas fora de 2xx.
     */
    fun open(
        rawUrl: String,
        userAgent: String = BROWSER_UA,
        accept: String = "*/*",
        connectTimeoutMs: Int = 20_000,
        readTimeoutMs: Int = 60_000,
    ): HttpURLConnection {
        var current = parseUrl(rawUrl)
        for (attempt in 0 until 9) {
            val connection = (current.openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = connectTimeoutMs
                readTimeout = readTimeoutMs
                requestMethod = "GET"
                setRequestProperty("User-Agent", userAgent)
                setRequestProperty("Accept", accept)
                setRequestProperty("Accept-Encoding", "identity")
            }
            val code = try {
                connection.responseCode
            } catch (e: IOException) {
                connection.disconnect()
                throw IOException("Sem conexão com ${current.host}: ${e.message ?: "falha de rede"}")
            }
            if (code in 300..399) {
                val location = connection.getHeaderField("Location")
                connection.disconnect()
                if (location.isNullOrBlank()) {
                    throw IOException("O servidor respondeu HTTP $code sem endereço de redirecionamento.")
                }
                current = try {
                    URL(current, location)
                } catch (e: Exception) {
                    throw IOException("Endereço de redirecionamento inválido.")
                }
                if (current.protocol != "http" && current.protocol != "https") {
                    throw IOException("Redirecionamento para protocolo não permitido.")
                }
                continue
            }
            if (code !in 200..299) {
                val detail = runCatching {
                    connection.errorStream?.bufferedReader()?.use { reader ->
                        reader.readText().take(600)
                    }
                }.getOrNull().orEmpty()
                connection.disconnect()
                throw IOException("O servidor respondeu HTTP $code.${if (detail.isNotBlank()) " $detail" else ""}".trim())
            }
            return connection
        }
        throw IOException("Muitos redirecionamentos ao acessar o servidor.")
    }

    /** GET simples que devolve (código HTTP, corpo em texto), sem lançar para respostas 4xx/5xx. */
    fun getText(
        rawUrl: String,
        userAgent: String,
        accept: String = "*/*",
        connectTimeoutMs: Int = 15_000,
        readTimeoutMs: Int = 20_000,
    ): Pair<Int, String> {
        val url = parseUrl(rawUrl)
        val connection = (url.openConnection() as HttpURLConnection).apply {
            instanceFollowRedirects = false
            connectTimeout = connectTimeoutMs
            readTimeout = readTimeoutMs
            requestMethod = "GET"
            setRequestProperty("User-Agent", userAgent)
            setRequestProperty("Accept", accept)
        }
        try {
            var current = url
            var conn = connection
            for (attempt in 0 until 6) {
                val code = conn.responseCode
                if (code in 300..399) {
                    val location = conn.getHeaderField("Location")
                    conn.disconnect()
                    if (location.isNullOrBlank()) return code to ""
                    current = URL(current, location)
                    conn = (current.openConnection() as HttpURLConnection).apply {
                        instanceFollowRedirects = false
                        connectTimeout = connectTimeoutMs
                        readTimeout = readTimeoutMs
                        requestMethod = "GET"
                        setRequestProperty("User-Agent", userAgent)
                        setRequestProperty("Accept", accept)
                    }
                    continue
                }
                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
                return code to body
            }
            return 0 to ""
        } finally {
            connection.disconnect()
        }
    }

    private fun parseUrl(rawUrl: String): URL {
        val url = try {
            URL(rawUrl.trim())
        } catch (e: Exception) {
            throw IOException("Link inválido.")
        }
        if (url.protocol != "http" && url.protocol != "https") {
            throw IOException("Apenas links http:// ou https:// são aceitos.")
        }
        return url
    }
}
