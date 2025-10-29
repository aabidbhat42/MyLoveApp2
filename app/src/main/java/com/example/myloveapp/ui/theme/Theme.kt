package com.example.myloveapp.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

// Light color scheme - Soft, soothing, spiritual
private val LightColorScheme = lightColorScheme(
    primary = SoftGold,
    onPrimary = PureWhite,
    primaryContainer = SoftGoldLight,
    onPrimaryContainer = SoftGoldDark,
    
    secondary = LightTeal,
    onSecondary = PureWhite,
    secondaryContainer = LightTealLight,
    onSecondaryContainer = LightTealDark,
    
    tertiary = PastelPink,
    onTertiary = PureWhite,
    tertiaryContainer = PastelPinkLight,
    onTertiaryContainer = PastelPinkDark,
    
    background = SoftWhite,
    onBackground = Color(0xFF1C1B1F),
    
    surface = PureWhite,
    onSurface = Color(0xFF1C1B1F),
    surfaceVariant = PastelPinkLight,
    onSurfaceVariant = Color(0xFF49454F),
    
    error = Color(0xFFBA1A1A),
    onError = PureWhite,
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    
    outline = Color(0xFF79747E),
    outlineVariant = Color(0xFFCAC4D0),
    
    scrim = Color(0xFF000000),
    inverseSurface = Color(0xFF313033),
    inverseOnSurface = Color(0xFFF4EFF4),
    inversePrimary = SoftGold,
    surfaceTint = SoftGold
)

// Dark color scheme - Softer, warmer dark mode
private val DarkColorScheme = darkColorScheme(
    primary = SoftGoldLight,
    onPrimary = Color(0xFF3E2912),
    primaryContainer = SoftGoldDark,
    onPrimaryContainer = SoftGoldLight,
    
    secondary = LightTealLight,
    onSecondary = Color(0xFF003730),
    secondaryContainer = LightTealDark,
    onSecondaryContainer = LightTealLight,
    
    tertiary = PastelPinkLight,
    onTertiary = Color(0xFF3D2B30),
    tertiaryContainer = PastelPinkDark,
    onTertiaryContainer = PastelPinkLight,
    
    background = Color(0xFF1C1B1F),
    onBackground = SoftWhite,
    
    surface = Color(0xFF1C1B1F),
    onSurface = SoftWhite,
    surfaceVariant = Color(0xFF49454F),
    onSurfaceVariant = Color(0xFFCAC4D0),
    
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    
    outline = Color(0xFF938F99),
    outlineVariant = Color(0xFF49454F),
    
    scrim = Color(0xFF000000),
    inverseSurface = SoftWhite,
    inverseOnSurface = Color(0xFF313033),
    inversePrimary = SoftGold,
    surfaceTint = SoftGoldLight
)

@Composable
fun MyLoveAppTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    // Disable dynamic color to use our custom palette
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        // We're using our custom palette, so no dynamic colors
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }
    
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            window.statusBarColor = colorScheme.primary.toArgb()
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !darkTheme
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
