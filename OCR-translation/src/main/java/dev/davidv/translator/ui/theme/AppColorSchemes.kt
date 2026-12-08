package dev.davidv.translator.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

/**
 * Fixed app colours (no Material You): Google's standard settings palette — neutral
 * white / near-black surfaces with Google's blue as the accent, in light and dark mode.
 * Shared by the app, the translator screens and the overlay chrome so everything matches.
 */
object AppColorSchemes {
  val Light: ColorScheme =
    lightColorScheme(
      primary = Color(0xFF0B57D0),
      onPrimary = Color(0xFFFFFFFF),
      primaryContainer = Color(0xFFD3E3FD),
      onPrimaryContainer = Color(0xFF041E49),
      inversePrimary = Color(0xFFA8C7FA),
      secondary = Color(0xFF00639B),
      onSecondary = Color(0xFFFFFFFF),
      secondaryContainer = Color(0xFFC2E7FF),
      onSecondaryContainer = Color(0xFF001D35),
      tertiary = Color(0xFF146C2E),
      onTertiary = Color(0xFFFFFFFF),
      tertiaryContainer = Color(0xFFC4EED0),
      onTertiaryContainer = Color(0xFF072711),
      background = Color(0xFFFFFFFF),
      onBackground = Color(0xFF1F1F1F),
      surface = Color(0xFFFFFFFF),
      onSurface = Color(0xFF1F1F1F),
      surfaceVariant = Color(0xFFE1E3E1),
      onSurfaceVariant = Color(0xFF444746),
      surfaceTint = Color(0xFF0B57D0),
      inverseSurface = Color(0xFF303030),
      inverseOnSurface = Color(0xFFF2F2F2),
      outline = Color(0xFF747775),
      outlineVariant = Color(0xFFC4C7C5),
      surfaceBright = Color(0xFFFFFFFF),
      surfaceDim = Color(0xFFD3DBE5),
      surfaceContainerLowest = Color(0xFFFFFFFF),
      surfaceContainerLow = Color(0xFFF8FAFD),
      surfaceContainer = Color(0xFFF0F4F9),
      surfaceContainerHigh = Color(0xFFE9EEF6),
      surfaceContainerHighest = Color(0xFFDDE3EA),
    )

  val Dark: ColorScheme =
    darkColorScheme(
      primary = Color(0xFFA8C7FA),
      onPrimary = Color(0xFF062E6F),
      primaryContainer = Color(0xFF0842A0),
      onPrimaryContainer = Color(0xFFD3E3FD),
      inversePrimary = Color(0xFF0B57D0),
      secondary = Color(0xFF7FCFFF),
      onSecondary = Color(0xFF003355),
      secondaryContainer = Color(0xFF004A77),
      onSecondaryContainer = Color(0xFFC2E7FF),
      tertiary = Color(0xFF6DD58C),
      onTertiary = Color(0xFF0A3818),
      tertiaryContainer = Color(0xFF0F5223),
      onTertiaryContainer = Color(0xFFC4EED0),
      background = Color(0xFF131314),
      onBackground = Color(0xFFE3E3E3),
      surface = Color(0xFF131314),
      onSurface = Color(0xFFE3E3E3),
      surfaceVariant = Color(0xFF444746),
      onSurfaceVariant = Color(0xFFC4C7C5),
      surfaceTint = Color(0xFFA8C7FA),
      inverseSurface = Color(0xFFE3E3E3),
      inverseOnSurface = Color(0xFF303030),
      outline = Color(0xFF8E918F),
      outlineVariant = Color(0xFF444746),
      surfaceBright = Color(0xFF37393B),
      surfaceDim = Color(0xFF131314),
      surfaceContainerLowest = Color(0xFF0E0E0E),
      surfaceContainerLow = Color(0xFF1B1B1B),
      surfaceContainer = Color(0xFF1E1F20),
      surfaceContainerHigh = Color(0xFF282A2C),
      surfaceContainerHighest = Color(0xFF333537),
    )

  fun forDark(dark: Boolean): ColorScheme = if (dark) Dark else Light

  /**
   * Like Android's own Settings: the system colours (Material You, from the wallpaper)
   * on Android 12+, the neutral Google palette above on older versions.
   */
  fun system(
    context: android.content.Context,
    dark: Boolean,
  ): ColorScheme =
    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
      if (dark) androidx.compose.material3.dynamicDarkColorScheme(context)
      else androidx.compose.material3.dynamicLightColorScheme(context)
    } else {
      forDark(dark)
    }
}
