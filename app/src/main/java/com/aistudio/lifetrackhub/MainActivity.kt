package com.aistudio.lifetrackhub

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.aistudio.lifetrackhub.ui.AppNavigation
import com.aistudio.lifetrackhub.ui.theme.LifeTrackTheme
import com.aistudio.lifetrackhub.ui.theme.ThemeMode

class MainActivity : ComponentActivity() {
    private var pendingLaunchAction by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Consume launch intent only on fresh creation so rotation does not re-trigger it.
        if (savedInstanceState == null) {
            handleLaunchIntent(intent)
        }
        enableEdgeToEdge()
        setContent {
            var themeMode by remember { mutableStateOf(ThemeMode.SYSTEM) }
            LifeTrackTheme(themeMode = themeMode) {
                AppNavigation(
                    launchAction = pendingLaunchAction,
                    onLaunchActionHandled = { pendingLaunchAction = null },
                    onPreferencesChanged = { prefs ->
                        themeMode = when (prefs.themeMode) {
                            "light" -> ThemeMode.LIGHT
                            "dark" -> ThemeMode.DARK
                            else -> ThemeMode.SYSTEM
                        }
                    }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleLaunchIntent(intent)
    }

    private fun handleLaunchIntent(intent: Intent?) {
        val action = intent?.action ?: return
        if (action in AppIntents.ALL_LAUNCH_ACTIONS) {
            pendingLaunchAction = action
            intent.action = null
        }
    }
}
