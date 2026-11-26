package com.rizpdf.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.rizpdf.app.data.RecentStore
import com.rizpdf.app.data.SettingsStore
import com.rizpdf.app.ui.theme.RizPdfTheme

class MainActivity : ComponentActivity() {

    val recentStore by lazy { RecentStore(applicationContext) }
    val settingsStore by lazy { SettingsStore(applicationContext) }

    private var currentScreen by mutableStateOf<Screen>(Screen.Beranda)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIntent(intent)
        setContent {
            RizPdfTheme {
                RizPdfApp(
                    currentScreen = currentScreen,
                    onNavigate = { currentScreen = it }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        if (intent?.action != Intent.ACTION_VIEW) return
        val uri = intent.data ?: return
        runCatching {
            contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val nama = uri.lastPathSegment?.substringAfterLast('/') ?: uri.toString()
        currentScreen = Screen.Reader(uri = uri.toString(), nama = nama)
    }
}
