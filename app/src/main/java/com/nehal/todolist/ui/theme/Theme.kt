package com.nehal.todolist.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.nehal.todolist.settings.ThemeMode

private val LightColors = lightColorScheme(
    primary = Color(0xFF2E7D5B),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFB7E4CC),
    onPrimaryContainer = Color(0xFF00210F),
    secondary = Color(0xFF4F6354),
    secondaryContainer = Color(0xFFD2E8D7),
    background = Color(0xFFF7FBF6),
    surface = Color(0xFFF7FBF6),
    onSurface = Color(0xFF191C19),
    onSurfaceVariant = Color(0xFF424940),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF9CD5B4),
    onPrimary = Color(0xFF003824),
    primaryContainer = Color(0xFF15513A),
    onPrimaryContainer = Color(0xFFB7F1CF),
    secondary = Color(0xFFB6CCBA),
    secondaryContainer = Color(0xFF384C3C),
    background = Color(0xFF111411),
    surface = Color(0xFF111411),
    onSurface = Color(0xFFE1E3DE),
    onSurfaceVariant = Color(0xFFC1C9BF),
)

@Composable
fun ToDoTheme(themeMode: ThemeMode, content: @Composable () -> Unit) {
    val dark = when (themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    MaterialTheme(colorScheme = if (dark) DarkColors else LightColors, content = content)
}
