package com.aistudio.lifetrackhub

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
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            var themeMode by remember { mutableStateOf(ThemeMode.SYSTEM) }
            LifeTrackTheme(themeMode = themeMode) {
                AppNavigation(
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
}
