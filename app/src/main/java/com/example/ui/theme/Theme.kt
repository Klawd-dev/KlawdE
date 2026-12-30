package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext

val LocalGradeColors = staticCompositionLocalOf { DarkGradeColors }
val LocalIsAmoled = staticCompositionLocalOf { true }

@Composable
fun KlawdETheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    amoled: Boolean = true,
    dynamicColor: Boolean = false,
    palette: ThemePalette = ThemePalette.VOLT_INDIGO,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val baseScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> when (palette) {
            ThemePalette.VOLT_INDIGO -> VoltIndigoDark
            ThemePalette.OCEAN_MINT -> OceanMintDark
            ThemePalette.CORAL_SUNSET -> CoralSunsetDark
        }
        else -> VoltIndigoLight
    }

    val finalScheme = if (darkTheme && amoled) baseScheme.toAmoled() else baseScheme
    val gradeColors = if (darkTheme) DarkGradeColors else LightGradeColors

    CompositionLocalProvider(
        LocalGradeColors provides gradeColors,
        LocalIsAmoled provides (darkTheme && amoled),
    ) {
        MaterialTheme(
            colorScheme = finalScheme,
            typography = KlawdETypography,
            shapes = KlawdEShapes,
            content = content,
        )
    }
}
