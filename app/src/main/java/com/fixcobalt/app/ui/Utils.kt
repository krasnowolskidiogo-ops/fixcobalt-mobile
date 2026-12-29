package com.fixcobalt.app.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.platform.ClipboardManager
import androidx.compose.ui.text.AnnotatedString
import com.fixcobalt.app.net.SavedMedia
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun copyToClipboard(clipboard: ClipboardManager, text: String) {
    clipboard.setText(AnnotatedString(text))
}

/** Abre um link no navegador (ou app compatível). Nunca lança exceção para a UI. */
fun openUrl(context: Context, rawUrl: String, notify: (String) -> Unit) {
    val url = rawUrl.trim()
    if (url.isEmpty()) {
        notify("Nenhum link para abrir.")
        return
    }
    val fixed = if (url.startsWith("http://") || url.startsWith("https://")) url else "https://$url"
    try {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(fixed)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    } catch (_: Exception) {
        notify("Nenhum navegador disponível para abrir este link.")
    }
}

/** Abre a mídia salva no MediaStore com o app padrão do aparelho. */
fun openSavedMedia(context: Context, saved: SavedMedia, notify: (String) -> Unit) {
    val mime = context.contentResolver.getType(saved.uri) ?: "*/*"
    val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(saved.uri, mime)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    try {
        context.startActivity(intent)
    } catch (_: Exception) {
        notify("Arquivo salvo em ${saved.relativeFolder}/${saved.displayName}. Nenhum app deste aparelho abre este formato.")
    }
}

fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val units = arrayOf("B", "KB", "MB", "GB")
    var value = bytes.toDouble()
    var index = 0
    while (value >= 1024.0 && index < units.size - 1) {
        value /= 1024.0
        index++
    }
    return if (index == 0) {
        "$bytes B"
    } else {
        String.format(Locale("pt", "BR"), "%.1f %s", value, units[index])
    }
}

fun formatDate(millis: Long): String {
    if (millis <= 0L) return ""
    return SimpleDateFormat("dd/MM/yyyy HH:mm", Locale("pt", "BR")).format(Date(millis))
}
