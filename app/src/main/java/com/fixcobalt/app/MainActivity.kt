package com.fixcobalt.app

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.fixcobalt.app.ui.FixCobaltApp
import com.fixcobalt.app.ui.FixCobaltTheme

class MainActivity : ComponentActivity() {
    private val viewModel: FixCobaltViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        handleShareIntent(intent)
        setContent {
            FixCobaltTheme {
                FixCobaltApp(viewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleShareIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        // Se o usuário liberou "instalar apps desconhecidos" nas configurações, reflete no estado.
        viewModel.onAppResume()
    }

    /** Recebe links compartilhados por outros apps (ACTION_SEND + text/plain). */
    private fun handleShareIntent(intent: Intent?) {
        if (intent == null) return
        if (intent.action == Intent.ACTION_SEND && intent.type?.startsWith("text/") == true) {
            val text = intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()
            if (!text.isNullOrBlank()) {
                viewModel.handleIncomingText(text)
            }
        }
    }
}
