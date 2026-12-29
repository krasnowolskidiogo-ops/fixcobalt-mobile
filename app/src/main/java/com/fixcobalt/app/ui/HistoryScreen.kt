package com.fixcobalt.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.fixcobalt.app.FixCobaltViewModel
import com.fixcobalt.app.data.HistoryEntry

@Composable
fun HistoryScreen(vm: FixCobaltViewModel, notify: (String) -> Unit) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var confirmClear by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(top = 8.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ScreenTitle(
            title = "Histórico",
            subtitle = "${vm.history.size} ${if (vm.history.size == 1) "item" else "itens"} • máximo de 40 • salvo só neste aparelho",
            trailing = {
                if (vm.history.isNotEmpty()) {
                    SmallButton(
                        text = "Limpar",
                        icon = Icons.Filled.Delete,
                        onClick = { confirmClear = true },
                    )
                }
            },
        )

        if (vm.history.isEmpty()) {
            Panel {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(CobaltCardHigh),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(AppIcons.History, contentDescription = null, tint = CobaltMuted, modifier = Modifier.size(26.dp))
                    }
                    Spacer(Modifier.size(10.dp))
                    Text("Nada por aqui ainda", style = MaterialTheme.typography.titleMedium, color = CobaltText)
                    Spacer(Modifier.size(4.dp))
                    Text(
                        text = "Os links resolvidos aparecem aqui para você baixar ou copiar o link corrigido de novo, sem precisar procurar no app de origem.",
                        style = MaterialTheme.typography.bodySmall,
                        color = CobaltMuted,
                    )
                }
            }
        }

        vm.history.forEach { entry ->
            HistoryCard(
                entry = entry,
                onResolve = { vm.resolveFromHistory(entry) },
                onCopyFix = {
                    val value = entry.fixEmbedUrl.ifBlank { entry.url }
                    copyToClipboard(clipboard, value)
                    notify("Link copiado.")
                },
                onCopyOriginal = {
                    copyToClipboard(clipboard, entry.url)
                    notify("Link original copiado.")
                },
                onOpen = { openUrl(context, entry.fixEmbedUrl.ifBlank { entry.url }, notify) },
                onDelete = {
                    vm.removeHistory(entry)
                    notify("Item removido do histórico.")
                },
            )
        }

        if (vm.history.isNotEmpty()) {
            NoticeBox(
                title = "Sobre o histórico",
                text = "O app não envia o histórico para nenhum servidor nosso. Ao tocar em \"Resolver de novo\", o link é enviado novamente aos motores externos, como em uma nova consulta.",
                accent = CobaltBlue,
                background = Color(0x1A3B82F6),
                icon = AppIcons.Shield,
            )
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            containerColor = CobaltCard,
            titleContentColor = CobaltText,
            textContentColor = CobaltMuted,
            title = { Text("Limpar histórico?") },
            text = { Text("Todos os ${vm.history.size} itens salvos neste aparelho serão removidos. Essa ação não pode ser desfeita.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmClear = false
                    vm.clearHistory()
                    notify("Histórico limpo.")
                }) {
                    Text("Limpar tudo", color = CobaltRed)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) {
                    Text("Cancelar", color = CobaltBlue)
                }
            },
        )
    }
}

@Composable
private fun HistoryCard(
    entry: HistoryEntry,
    onResolve: () -> Unit,
    onCopyFix: () -> Unit,
    onCopyOriginal: () -> Unit,
    onOpen: () -> Unit,
    onDelete: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(CobaltCard)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Pill(entry.platform, Color(0xFFBFDBFE), Color(0x333B82F6))
            Spacer(Modifier.width(8.dp))
            Text(
                text = formatDate(entry.dateMillis),
                style = MaterialTheme.typography.labelSmall,
                color = CobaltMuted,
                modifier = Modifier.weight(1f),
            )
            IconAction(
                icon = Icons.Filled.Delete,
                contentDescription = "Remover do histórico",
                tint = CobaltRed,
                onClick = onDelete,
                modifier = Modifier.size(34.dp),
            )
        }
        Text(
            text = entry.title,
            style = MaterialTheme.typography.titleSmall,
            color = CobaltText,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (entry.engine.isNotBlank()) {
            Text(
                text = "Motor: ${entry.engine}",
                style = MaterialTheme.typography.labelSmall,
                color = CobaltMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (entry.fixEmbedUrl.isNotBlank() && entry.fixEmbedUrl != entry.url) {
            Text(
                text = "FixEmbed: ${entry.fixEmbedUrl}",
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFF93C5FD),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            text = entry.url,
            style = MaterialTheme.typography.labelSmall,
            color = CobaltMuted,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.size(2.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SmallButton(
                text = "Resolver de novo",
                icon = AppIcons.Bolt,
                primary = true,
                onClick = onResolve,
                modifier = Modifier.weight(1f),
            )
            SmallButton(
                text = "Abrir",
                icon = AppIcons.OpenExternal,
                onClick = onOpen,
                modifier = Modifier.weight(1f),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "Copiar link corrigido",
                style = MaterialTheme.typography.labelMedium,
                color = CobaltBlue,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onCopyFix)
                    .padding(horizontal = 6.dp, vertical = 5.dp),
            )
            Text(
                text = "Copiar link original",
                style = MaterialTheme.typography.labelMedium,
                color = CobaltBlue,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onCopyOriginal)
                    .padding(horizontal = 6.dp, vertical = 5.dp),
            )
        }
    }
}
