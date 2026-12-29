package com.fixcobalt.app.net

import android.content.Context
import android.content.Intent
import android.os.SystemClock
import androidx.core.content.FileProvider
import com.fixcobalt.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.IOException
import java.security.MessageDigest

data class UpdateInfo(
    val versionCode: Int,
    val versionName: String,
    val sha256: String,
    val apkUrl: String,
    val apkName: String,
    val notes: String,
    val htmlUrl: String,
)

sealed interface UpdateCheckResult {
    data class UpToDate(val latestVersionName: String) : UpdateCheckResult
    data class Available(val info: UpdateInfo) : UpdateCheckResult
}

class UpdateException(message: String) : Exception(message)

/**
 * Atualização estilo UpTide: consulta a release móvel `dev-latest` no GitHub,
 * baixa o APK, confere o SHA-256 e abre o instalador do Android.
 */
object Updater {
    private const val USER_AGENT = "FixCobalt-Mobile"
    private const val RELEASE_TAG = "dev-latest"

    suspend fun checkForUpdate(currentVersionCode: Int): UpdateCheckResult = withContext(Dispatchers.IO) {
        val repo = BuildConfig.GITHUB_REPO
        val apiUrl = "https://api.github.com/repos/$repo/releases/tags/$RELEASE_TAG"
        val (code, body) = try {
            Http.getText(apiUrl, USER_AGENT, "application/vnd.github+json")
        } catch (e: IOException) {
            throw UpdateException("Sem conexão com o GitHub: ${e.message ?: "falha de rede"}")
        }

        if (code == 404) {
            throw UpdateException("Ainda não existe uma release \"$RELEASE_TAG\" publicada em github.com/$repo.")
        }
        if (code == 403) {
            throw UpdateException("O GitHub limitou as consultas agora (HTTP 403). Tente novamente em alguns minutos.")
        }
        if (code !in 200..299) {
            throw UpdateException("O GitHub respondeu HTTP $code ao consultar a release.")
        }

        val release = try {
            JSONObject(body)
        } catch (_: Exception) {
            throw UpdateException("Resposta inválida do GitHub.")
        }

        val assets = release.optJSONArray("assets")
        var upbridgeAssetUrl: String? = null
        var apkAssetName: String? = null
        var apkAssetUrl: String? = null
        if (assets != null) {
            for (i in 0 until assets.length()) {
                val asset = assets.optJSONObject(i) ?: continue
                val name = asset.optString("name")
                val url = asset.optString("browser_download_url")
                if (name == "upbridge.json") upbridgeAssetUrl = url
                if (name.endsWith(".apk", ignoreCase = true)) {
                    apkAssetName = name
                    apkAssetUrl = url
                }
            }
        }

        if (upbridgeAssetUrl.isNullOrBlank()) {
            throw UpdateException("A release \"$RELEASE_TAG\" não tem o arquivo upbridge.json.")
        }

        val (manifestCode, manifestBody) = try {
            Http.getText(upbridgeAssetUrl, USER_AGENT, "application/octet-stream")
        } catch (e: IOException) {
            throw UpdateException("Não foi possível baixar o upbridge.json: ${e.message ?: "falha de rede"}")
        }
        if (manifestCode !in 200..299) {
            throw UpdateException("O GitHub respondeu HTTP $manifestCode ao baixar o upbridge.json.")
        }

        val manifest = try {
            JSONObject(manifestBody)
        } catch (_: Exception) {
            throw UpdateException("O upbridge.json da release está inválido.")
        }

        val remoteVersionCode = manifest.optInt("versionCode", 0)
        val remoteVersionName = manifest.optString("versionName").ifBlank { remoteVersionCode.toString() }
        val sha256 = manifest.optString("sha256").trim().lowercase()
        val apkName = manifest.optString("apk").ifBlank { apkAssetName ?: "FixCobalt.apk" }
        if (remoteVersionCode <= 0 || sha256.length != 64) {
            throw UpdateException("O upbridge.json não tem versionCode/sha256 válidos.")
        }

        // Prefere o asset com o nome informado no manifesto; senão usa o primeiro .apk encontrado.
        var chosenApkUrl: String? = null
        var chosenApkName = apkName
        if (assets != null) {
            for (i in 0 until assets.length()) {
                val asset = assets.optJSONObject(i) ?: continue
                if (asset.optString("name") == apkName) {
                    chosenApkUrl = asset.optString("browser_download_url")
                    chosenApkName = asset.optString("name")
                    break
                }
            }
        }
        if (chosenApkUrl.isNullOrBlank()) {
            chosenApkUrl = apkAssetUrl
            chosenApkName = apkAssetName ?: apkName
        }
        if (chosenApkUrl.isNullOrBlank()) {
            throw UpdateException("A release \"$RELEASE_TAG\" não tem nenhum APK anexado.")
        }

        val notes = release.optString("body", "").trim().take(1500)
        val htmlUrl = release.optString("html_url", "https://github.com/$repo/releases/tag/$RELEASE_TAG")

        if (remoteVersionCode <= currentVersionCode) {
            return@withContext UpdateCheckResult.UpToDate(remoteVersionName)
        }

        UpdateCheckResult.Available(
            UpdateInfo(
                versionCode = remoteVersionCode,
                versionName = remoteVersionName,
                sha256 = sha256,
                apkUrl = chosenApkUrl,
                apkName = chosenApkName,
                notes = notes,
                htmlUrl = htmlUrl,
            )
        )
    }

    suspend fun downloadApk(
        context: Context,
        info: UpdateInfo,
        onProgress: (downloaded: Long, total: Long) -> Unit,
    ): File = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "updates").apply { mkdirs() }
        val safeName = info.apkName.replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "FixCobalt.apk" }
        val finalFile = File(dir, "FixCobalt-${info.versionName.replace(Regex("[^A-Za-z0-9._-]"), "_")}.apk")
        val partFile = File(dir, "$safeName.part")
        if (partFile.exists()) partFile.delete()

        val connection = try {
            Http.open(info.apkUrl, USER_AGENT, "application/octet-stream", readTimeoutMs = 90_000)
        } catch (e: IOException) {
            throw UpdateException("Não foi possível baixar o APK: ${e.message ?: "falha de rede"}")
        }

        var downloadedTotal = 0L
        try {
            val total = connection.contentLengthLong
            connection.inputStream.use { input ->
                partFile.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var lastReport = 0L
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        downloadedTotal += read
                        val now = SystemClock.elapsedRealtime()
                        if (now - lastReport >= 180 || (total > 0 && downloadedTotal >= total)) {
                            lastReport = now
                            withContext(Dispatchers.Main) { onProgress(downloadedTotal, total) }
                        }
                    }
                    output.flush()
                    withContext(Dispatchers.Main) { onProgress(downloadedTotal, total) }
                }
            }
        } catch (t: Throwable) {
            partFile.delete()
            if (t is UpdateException) throw t
            throw UpdateException("Falha durante o download do APK: ${t.message ?: t.javaClass.simpleName}")
        } finally {
            connection.disconnect()
        }

        if (downloadedTotal <= 0L) {
            partFile.delete()
            throw UpdateException("O APK baixado veio vazio.")
        }

        val actual = sha256Of(partFile)
        if (!actual.equals(info.sha256, ignoreCase = true)) {
            partFile.delete()
            throw UpdateException("SHA-256 do APK não confere. Download descartado por segurança.")
        }

        if (finalFile.exists()) finalFile.delete()
        if (!partFile.renameTo(finalFile)) {
            partFile.delete()
            throw UpdateException("Não foi possível preparar o APK baixado.")
        }
        finalFile
    }

    fun installApk(context: Context, file: File) {
        if (!file.exists()) throw UpdateException("O APK baixado não está mais disponível. Baixe novamente.")
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    private fun sha256Of(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}
