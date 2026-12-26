package com.dt.linksanitizer.compose

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val LightColors = lightColorScheme(
    primary = Color(0xFF1565C0),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFDCEBFF),
    onPrimaryContainer = Color(0xFF1565C0),
    background = Color(0xFFF5F7FA),
    onBackground = Color(0xFF16202A),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF16202A),
    surfaceVariant = Color(0xFFEDF1F7),
    onSurfaceVariant = Color(0xFF5A6A7E),
    outline = Color(0xFFD5DCE6),
    tertiary = Color(0xFFB26A00),
    tertiaryContainer = Color(0xFFFFF4E0),
    onTertiaryContainer = Color(0xFFB26A00)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF64B5F6),
    onPrimary = Color(0xFF0B1F33),
    primaryContainer = Color(0xFF163554),
    onPrimaryContainer = Color(0xFF64B5F6),
    background = Color(0xFF0F141A),
    onBackground = Color(0xFFE8EEF5),
    surface = Color(0xFF182028),
    onSurface = Color(0xFFE8EEF5),
    surfaceVariant = Color(0xFF222C37),
    onSurfaceVariant = Color(0xFF9AA9B8),
    outline = Color(0xFF32404E),
    tertiary = Color(0xFFFFCC80),
    tertiaryContainer = Color(0xFF3A2910),
    onTertiaryContainer = Color(0xFFFFCC80)
)

@Composable
fun LinkSanitizerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }

        darkTheme -> DarkColors
        else -> LightColors
    }

    MaterialTheme(
        colorScheme = colorScheme,
        content = content
    )
}
