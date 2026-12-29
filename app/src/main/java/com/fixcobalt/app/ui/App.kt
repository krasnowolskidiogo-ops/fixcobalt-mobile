package com.fixcobalt.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fixcobalt.app.AppTab
import com.fixcobalt.app.BuildConfig
import com.fixcobalt.app.FixCobaltViewModel
import kotlinx.coroutines.launch

@Composable
fun FixCobaltApp(vm: FixCobaltViewModel) {
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val notify: (String) -> Unit = { message ->
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(
                message = message,
                withDismissAction = false,
                duration = SnackbarDuration.Short,
            )
        }
    }

    Scaffold(
        containerColor = CobaltBg,
        snackbarHost = {
            SnackbarHost(snackbarHostState) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = CobaltCardHigh,
                    contentColor = CobaltText,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                )
            }
        },
        topBar = { AppTopBar() },
        bottomBar = { AppBottomBar(vm) },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            when (vm.tab) {
                AppTab.SAVE -> SaveScreen(vm, notify)
                AppTab.FIXEMBED -> FixEmbedScreen(vm, notify)
                AppTab.ENGINES -> EnginesScreen(vm, notify)
                AppTab.HISTORY -> HistoryScreen(vm, notify)
                AppTab.SETTINGS -> SettingsScreen(vm, notify)
            }
        }
    }
}

@Composable
private fun AppTopBar() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(CobaltBgElevated),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(Brush.linearGradient(listOf(CobaltBlue, Color(0xFF1D4ED8)))),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = AppIcons.Bolt,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(22.dp),
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = "fixcobalt",
                        style = MaterialTheme.typography.titleLarge,
                        color = CobaltText,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.3).sp,
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "mobile",
                        style = MaterialTheme.typography.labelSmall,
                        color = CobaltBlue,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(bottom = 3.dp),
                    )
                }
                Text(
                    text = "baixador universal & fixembed",
                    style = MaterialTheme.typography.labelSmall,
                    color = CobaltMuted,
                )
            }
            Pill("v${BuildConfig.VERSION_NAME}", Color(0xFFBFDBFE), Color(0x333B82F6))
        }
        HorizontalDivider(thickness = 1.dp, color = CobaltBorder)
    }
}

@Composable
private fun AppBottomBar(vm: FixCobaltViewModel) {
    NavigationBar(
        containerColor = CobaltBgElevated,
        contentColor = CobaltMuted,
        tonalElevation = 0.dp,
    ) {
        AppTab.entries.forEach { tab ->
            val selected = vm.tab == tab
            NavigationBarItem(
                selected = selected,
                onClick = { vm.tab = tab },
                icon = {
                    Icon(
                        imageVector = tabIcon(tab),
                        contentDescription = tab.label,
                        modifier = Modifier.size(21.dp),
                    )
                },
                label = {
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 1,
                    )
                },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = Color(0xFFBFDBFE),
                    selectedTextColor = Color(0xFFBFDBFE),
                    indicatorColor = Color(0x333B82F6),
                    unselectedIconColor = CobaltMuted,
                    unselectedTextColor = CobaltMuted,
                ),
            )
        }
    }
}

private fun tabIcon(tab: AppTab): ImageVector = when (tab) {
    AppTab.SAVE -> AppIcons.Download
    AppTab.FIXEMBED -> AppIcons.Link
    AppTab.ENGINES -> AppIcons.Tune
    AppTab.HISTORY -> AppIcons.History
    AppTab.SETTINGS -> Icons.Filled.Settings
}
