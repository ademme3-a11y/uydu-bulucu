package com.uydubulucu.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.graphics.Color

private val Colors = darkColorScheme(
    primary = Color(0xFF5CC8FF),
    onPrimary = Color(0xFF00232F),
    background = Color(0xFF0B1D33),
    onBackground = Color(0xFFE8EEF5),
    surface = Color(0xFF13293F),
    onSurface = Color(0xFFE8EEF5),
    surfaceVariant = Color(0xFF1B3550),
    onSurfaceVariant = Color(0xFFB9C7D6),
    secondary = Color(0xFFFFB020),
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = Colors) {
                UyduBulucuApp()
            }
        }
    }
}
