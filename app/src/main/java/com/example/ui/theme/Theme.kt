package com.example.ui.theme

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

private val SportDarkColorScheme = darkColorScheme(
    primary = SportPrimary,
    secondary = SportSecondary,
    tertiary = SportTertiary,
    background = SportBg,
    surface = SportCardBg,
    onPrimary = Color.White,
    onSecondary = Color.White,
    onTertiary = Color(0xFF0C0E14),
    onBackground = SportOnBg,
    onSurface = SportOnSurface,
    surfaceVariant = Color(0xFF1E2533),
    onSurfaceVariant = Color(0xFF9CA3AF)
)

private val SportLightColorScheme = lightColorScheme(
    primary = SportPrimary,
    secondary = SportSecondary,
    tertiary = SportTertiary,
    background = Color(0xFFF9FAFB),
    surface = Color.White,
    onPrimary = Color.White,
    onSecondary = Color.White,
    onTertiary = Color(0xFF0C0E14),
    onBackground = Color(0xFF111827),
    onSurface = Color(0xFF1F2937),
    surfaceVariant = Color(0xFFF3F4F6),
    onSurfaceVariant = Color(0xFF4B5563)
)

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    // Set dynamicColor to false by default to ensure our highly custom Sporty theme is preserved beautifully
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> SportDarkColorScheme
        else -> SportLightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
