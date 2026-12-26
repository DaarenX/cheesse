package xyz.daaren.cheesse

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import xyz.daaren.cheesse.di.AppDependencies
import xyz.daaren.cheesse.ui.App

class MainActivity : ComponentActivity() {
    private val dependencies get() = (application as CheesseApplication).dependencies

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // A recreated activity still has the intent that it was started with.
        if (savedInstanceState == null) openLobbyLink(intent)

        setContent {
            App(dependencies)
        }
    }

    /** The app was already running when the link was opened. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        openLobbyLink(intent)
    }

    private fun openLobbyLink(intent: Intent) {
        // Android repeats the last intent when the app is opened from the list of recent apps.
        val isRepeated = intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0
        if (intent.action != Intent.ACTION_VIEW || isRepeated) return
        intent.dataString?.let(dependencies::openLobbyLink)
    }
}

@Preview
@Composable
fun AppAndroidPreview() {
    App(AppDependencies())
}
