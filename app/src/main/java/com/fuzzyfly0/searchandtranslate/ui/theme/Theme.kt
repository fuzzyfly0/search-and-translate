/*
 *
 *  * Copyright (C) 2025 AKS-Labs (original author)
 *  *
 *  * This program is free software: you can redistribute it and/or modify
 *  * it under the terms of the GNU General Public License as published by
 *  * the Free Software Foundation, either version 3 of the License, or
 *  * (at your option) any later version.
 *  *
 *  * This program is distributed in the hope that it will be useful,
 *  * but WITHOUT ANY WARRANTY; without even the implied warranty of
 *  * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 *  * GNU General Public License for more details.
 *  *
 *  * You should have received a copy of the GNU General Public License
 *  * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 *
 */

package com.fuzzyfly0.searchandtranslate.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Density
import androidx.core.view.WindowCompat

private val DarkColorScheme = darkColorScheme(
    primary = Purple80,
    secondary = PurpleGrey80,
    tertiary = Pink80
)

private val LightColorScheme = lightColorScheme(
    primary = Purple40,
    secondary = PurpleGrey40,
    tertiary = Pink40

    /* Other default colors to override
    background = Color(0xFFFFFBFE),
    surface = Color(0xFFFFFBFE),
    onPrimary = Color.White,
    onSecondary = Color.White,
    onTertiary = Color.White,
    onBackground = Color(0xFF1C1B1F),
    onSurface = Color(0xFF1C1B1F),
    */
)

/** Maximum font scale factor the app will honour (1.3 = 130% of normal text size). */
private const val MAX_FONT_SCALE = 1.3f

@Composable
fun SearchAndTranslateTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    // Dynamic color is available on Android 12+
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit
) {
    // Like Android's own Settings: the system (Material You) colours on Android 12+,
    // the neutral Google palette before that. The overlay pills keep their own colours.
    val context = LocalContext.current
    val colorScheme =
        if (dynamicColor) dev.davidv.translator.ui.theme.AppColorSchemes.system(context, darkTheme)
        else dev.davidv.translator.ui.theme.AppColorSchemes.forDark(darkTheme)
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            // The assistant session's window isn't an activity: it keeps its own bars.
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            // Like Android's Settings: the status bar in the page's own background (the
            // overlay keeps it clear over its screenshot), dark icons in light mode.
            val translucent = view.context is com.fuzzyfly0.searchandtranslate.OverlayActivity
            window.statusBarColor =
                if (translucent) android.graphics.Color.TRANSPARENT else colorScheme.surface.toArgb()
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !darkTheme
        }
    }

    // Cap fontScale so that sp-based text doesn't grow unboundedly on devices
    // where the user has set very large display scale (150-200%).
    val currentDensity = LocalDensity.current
    val cappedDensity = if (currentDensity.fontScale > MAX_FONT_SCALE) {
        Density(
            density = currentDensity.density,
            fontScale = MAX_FONT_SCALE
        )
    } else {
        currentDensity
    }

    CompositionLocalProvider(LocalDensity provides cappedDensity) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content
        )
    }
}