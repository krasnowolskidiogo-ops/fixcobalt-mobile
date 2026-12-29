package com.fixcobalt.app

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.fixcobalt.app.core.Core
import com.fixcobalt.app.core.DownloadOption
import com.fixcobalt.app.core.MediaResult
import com.fixcobalt.app.core.ResolveOutcome
import com.fixcobalt.app.data.HistoryEntry
import com.fixcobalt.app.data.Prefs
import com.fixcobalt.app.net.Downloader
import com.fixcobalt.app.net.SavedMedia
import com.fixcobalt.app.net.UpdateCheckResult
import com.fixcobalt.app.net.UpdateException
import com.fixcobalt.app.net.UpdateInfo
import com.fixcobalt.app.net.Updater
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

enum class AppTab(val label: String) {
    SAVE("Salvar"),
    FIXEMBED("FixEmbed"),
    ENGINES("Motores"),
    HISTORY("Histórico"),
    SETTINGS("Ajustes"),
}

sealed interface UpdateUiState {
    data object Idle : UpdateUiState
    data object Checking : UpdateUiState
    data class UpToDate(val versionName: String) : UpdateUiState
    data class Available(val info: UpdateInfo) : UpdateUiState
    data class Downloading(val info: UpdateInfo, val downloaded: Long, val total: Long) : UpdateUiState
    data class ReadyToInstall(val info: UpdateInfo, val file: File, val needsPermission: Boolean) : UpdateUiState
    data class Installing(val info: UpdateInfo, val file: File) : UpdateUiState
    data class Failed(val message: String) : UpdateUiState
}

class FixCobaltViewModel(app: Application) : AndroidViewModel(app) {
    private val prefs = Prefs(app)

    // Navegação e formulário de resolução
    var tab by mutableStateOf(AppTab.SAVE)
    var input by mutableStateOf("")
    var mode by mutableStateOf("auto")
    var quality by mutableStateOf("max")
    var autoDownload by mutableStateOf(prefs.autoDownload)
        private set
    var resolving by mutableStateOf(false)
        private set
    var result by mutableStateOf<MediaResult?>(null)
        private set
    var resolvedLink by mutableStateOf("")
        private set
    var error by mutableStateOf<String?>(null)
    var history by mutableStateOf(prefs.loadHistory())
        private set

    // Download de mídia
    var downloadingUrl by mutableStateOf<String?>(null)
        private set
    var downloadLabel by mutableStateOf("")
        private set
    var downloadDone by mutableStateOf(0L)
        private set
    var downloadTotal by mutableStateOf(0L)
        private set
    var downloadError by mutableStateOf<String?>(null)
    var savedMedia by mutableStateOf<SavedMedia?>(null)
        private set
    var savedForUrl by mutableStateOf<String?>(null)
        private set
    private var downloadJob: Job? = null

    // Instância Cobalt
    var cobaltUrlField by mutableStateOf(prefs.cobaltUrl)
    var cobaltKeyField by mutableStateOf(prefs.cobaltKey)
    var savedCobaltUrl by mutableStateOf(prefs.cobaltUrl)
        private set
    private var savedCobaltKey by mutableStateOf(prefs.cobaltKey)
        private set

    // Atualização in-app
    var update by mutableStateOf<UpdateUiState>(UpdateUiState.Idle)
        private set

    fun updateAutoDownload(value: Boolean) {
        autoDownload = value
        prefs.autoDownload = value
    }

    /** Recebe texto compartilhado por outro app (ACTION_SEND) ou "Colar". */
    fun handleIncomingText(text: String?) {
        val cleaned = text?.trim().orEmpty()
        if (cleaned.isEmpty()) return
        tab = AppTab.SAVE
        input = cleaned
        resolve()
    }

    fun pasteText(text: String?) {
        val cleaned = text?.trim().orEmpty()
        if (cleaned.isEmpty()) {
            result = null
            error = "A área de transferência está vazia. Copie o link no app de origem primeiro."
            return
        }
        input = cleaned
        resolve()
    }

    fun resolve() {
        val text = input.trim()
        if (text.isEmpty()) {
            result = null
            error = "Cole ou compartilhe um link primeiro."
            return
        }
        if (resolving) return
        val link = Core.extractUrl(text)
        if (link.isEmpty()) {
            result = null
            error = "Nenhum link http(s) foi encontrado no texto. Copie o link do vídeo ou use Compartilhar direto do app de origem."
            return
        }

        resolving = true
        error = null
        result = null
        resolvedLink = link
        savedMedia = null
        savedForUrl = null
        downloadError = null
        val snapMode = mode
        val snapQuality = quality
        val snapUrl = savedCobaltUrl
        val snapKey = savedCobaltKey

        viewModelScope.launch {
            val outcome = withContext(Dispatchers.IO) {
                Core.resolve(link, snapMode, snapQuality, snapUrl, snapKey)
            }
            resolving = false
            when (outcome) {
                is ResolveOutcome.Success -> {
                    val fixed = withPreviewFallback(link, outcome.result)
                    result = fixed
                    error = null
                    history = prefs.appendHistory(
                        HistoryEntry(
                            platform = fixed.platform,
                            engine = fixed.engine,
                            title = fixed.title.ifBlank { link },
                            url = link,
                            fixEmbedUrl = fixed.fixEmbedUrl,
                            dateMillis = System.currentTimeMillis(),
                        )
                    )
                    if (autoDownload) {
                        val primary = fixed.downloads.firstOrNull { it.primary } ?: fixed.downloads.firstOrNull()
                        if (primary != null) startDownload(primary)
                    }
                }
                is ResolveOutcome.Failure -> {
                    result = null
                    error = outcome.message
                }
            }
        }
    }

    private fun withPreviewFallback(link: String, r: MediaResult): MediaResult {
        if (r.thumbnail.isNotBlank()) return r
        if (r.platform.contains("YouTube", ignoreCase = true)) {
            val id = youtubeId(link)
            if (id != null) return r.copy(thumbnail = "https://i.ytimg.com/vi/$id/hqdefault.jpg")
        }
        return r
    }

    private fun youtubeId(link: String): String? = runCatching {
        val uri = Uri.parse(link)
        val host = uri.host.orEmpty().lowercase()
        val candidate = when {
            host.contains("youtu.be") -> uri.pathSegments.firstOrNull()
            !uri.getQueryParameter("v").isNullOrBlank() -> uri.getQueryParameter("v")
            uri.pathSegments.any { it == "shorts" || it == "embed" || it == "live" } -> uri.pathSegments.lastOrNull()
            else -> null
        }
        candidate?.takeIf { it.matches(Regex("[A-Za-z0-9_-]{6,}")) }
    }.getOrNull()

    // -----------------------------------------------------------------------
    // Download de mídia
    // -----------------------------------------------------------------------

    fun startDownload(option: DownloadOption) {
        if (downloadJob?.isActive == true) return
        val current = result ?: return
        val index = current.downloads.indexOfFirst { it.url == option.url }.coerceAtLeast(0)
        val filename = Downloader.buildFilename(current.filenameBase, index, option.ext)
        downloadingUrl = option.url
        downloadLabel = option.label
        downloadDone = 0L
        downloadTotal = 0L
        downloadError = null
        savedMedia = null
        savedForUrl = null

        downloadJob = viewModelScope.launch {
            try {
                val saved = Downloader.download(
                    context = getApplication(),
                    url = option.url,
                    filename = filename,
                    ext = option.ext,
                    kind = option.type,
                ) { done, total ->
                    downloadDone = done
                    downloadTotal = total
                }
                savedMedia = saved
                savedForUrl = option.url
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                downloadError = "Falha ao baixar \"${option.label}\": ${t.message ?: t.javaClass.simpleName}"
            } finally {
                downloadingUrl = null
                downloadJob = null
            }
        }
    }

    fun cancelDownload() {
        downloadJob?.cancel()
        downloadJob = null
        downloadingUrl = null
    }

    // -----------------------------------------------------------------------
    // Histórico
    // -----------------------------------------------------------------------

    fun resolveFromHistory(entry: HistoryEntry) {
        tab = AppTab.SAVE
        input = entry.url
        resolve()
    }

    fun removeHistory(entry: HistoryEntry) {
        val updated = prefs.loadHistory().filterNot { it == entry }
        prefs.saveHistory(updated)
        history = updated
    }

    fun clearHistory() {
        prefs.clearHistory()
        history = emptyList()
    }

    // -----------------------------------------------------------------------
    // Instância Cobalt
    // -----------------------------------------------------------------------

    /** Salva a instância Cobalt e devolve null em caso de sucesso ou a mensagem de erro. */
    fun saveCobaltSettings(): String? {
        val url = cobaltUrlField.trim()
        val key = cobaltKeyField.trim()
        if (url.isNotEmpty()) {
            val lower = url.lowercase()
            if (!lower.startsWith("https://") && !lower.startsWith("http://")) {
                return "A URL da instância Cobalt precisa começar com https:// (ou http:// apenas em rede local)."
            }
            if (url.any { it.isWhitespace() }) return "A URL da instância Cobalt contém espaços."
        }
        prefs.cobaltUrl = url
        prefs.cobaltKey = key
        savedCobaltUrl = url
        savedCobaltKey = key
        cobaltUrlField = url
        cobaltKeyField = key
        return null
    }

    fun clearCobaltFields() {
        cobaltUrlField = ""
        cobaltKeyField = ""
    }

    // -----------------------------------------------------------------------
    // Atualização in-app (GitHub dev-latest + upbridge.json)
    // -----------------------------------------------------------------------

    /** Botão "Atualizar agora": verifica, baixa, confere SHA-256 e abre o instalador. */
    fun updateNow() {
        when (val u = update) {
            is UpdateUiState.ReadyToInstall -> {
                if (u.needsPermission) openInstallPermissionSettings() else installPending(u.info, u.file)
            }
            is UpdateUiState.Installing -> installPending(u.info, u.file)
            is UpdateUiState.Available -> startUpdateDownload(u.info)
            is UpdateUiState.Checking, is UpdateUiState.Downloading -> Unit
            else -> checkForUpdates(autoDownload = true)
        }
    }

    fun checkForUpdates(autoDownload: Boolean = false) {
        when (update) {
            is UpdateUiState.Checking, is UpdateUiState.Downloading -> return
            else -> Unit
        }
        update = UpdateUiState.Checking
        viewModelScope.launch {
            try {
                val outcome = withContext(Dispatchers.IO) {
                    Updater.checkForUpdate(BuildConfig.VERSION_CODE)
                }
                when (outcome) {
                    is UpdateCheckResult.UpToDate -> update = UpdateUiState.UpToDate(outcome.latestVersionName)
                    is UpdateCheckResult.Available -> {
                        update = UpdateUiState.Available(outcome.info)
                        if (autoDownload) startUpdateDownload(outcome.info)
                    }
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                update = UpdateUiState.Failed(friendlyUpdateError(t))
            }
        }
    }

    private fun startUpdateDownload(info: UpdateInfo) {
        update = UpdateUiState.Downloading(info, 0L, 0L)
        viewModelScope.launch {
            try {
                val file = Updater.downloadApk(getApplication(), info) { done, total ->
                    val cur = update
                    if (cur is UpdateUiState.Downloading) {
                        update = cur.copy(downloaded = done, total = total)
                    }
                }
                val needsPermission = !canInstallPackages()
                update = UpdateUiState.ReadyToInstall(info, file, needsPermission)
                if (!needsPermission) installPending(info, file)
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                update = UpdateUiState.Failed(friendlyUpdateError(t))
            }
        }
    }

    private fun canInstallPackages(): Boolean =
        getApplication<Application>().packageManager.canRequestPackageInstalls()

    private fun installPending(info: UpdateInfo, file: File) {
        if (!canInstallPackages()) {
            update = UpdateUiState.ReadyToInstall(info, file, needsPermission = true)
            openInstallPermissionSettings()
            return
        }
        update = UpdateUiState.Installing(info, file)
        try {
            Updater.installApk(getApplication(), file)
        } catch (t: Throwable) {
            update = UpdateUiState.Failed("Não foi possível abrir o instalador do Android: ${t.message ?: t.javaClass.simpleName}")
        }
    }

    fun openInstallPermissionSettings() {
        val app = getApplication<Application>()
        val direct = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${app.packageName}"),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            app.startActivity(direct)
        } catch (_: Throwable) {
            try {
                app.startActivity(
                    Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            } catch (_: Throwable) {
                update = UpdateUiState.Failed(
                    "Não foi possível abrir as configurações de instalação de apps desconhecidos neste aparelho."
                )
            }
        }
    }

    /** Chamado em onResume: se o usuário liberou a instalação, atualiza o estado. */
    fun onAppResume() {
        val cur = update
        if (cur is UpdateUiState.ReadyToInstall && cur.needsPermission && canInstallPackages()) {
            update = cur.copy(needsPermission = false)
        }
    }

    private fun friendlyUpdateError(t: Throwable): String = when (t) {
        is UpdateException -> t.message ?: "Falha na atualização."
        else -> "Falha na atualização (${t.javaClass.simpleName}): ${t.message ?: "erro desconhecido"}"
    }
}
