package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.example.ui.components.liquid.LocalLiquidGlassAnimations
import com.example.ui.components.liquid.LocalLiquidGlassEnabled

private val DarkColorScheme =
  darkColorScheme(
    primary = GeoPrimary,
    onPrimary = GeoOnPrimary,
    primaryContainer = Color(0xFF003282),
    onPrimaryContainer = Color(0xFFD8E2FF),
    secondary = GeoPrimary,
    onSecondary = GeoOnPrimary,
    secondaryContainer = Color(0xFF003282),
    onSecondaryContainer = Color(0xFFD8E2FF),
    tertiary = GeoOutline,
    background = Color(0xFF121316),
    onBackground = Color(0xFFE2E2E6),
    surface = Color(0xFF1A1C20),
    onSurface = Color(0xFFE2E2E6),
    surfaceVariant = Color(0xFF282B33),
    onSurfaceVariant = Color(0xFFC4C6CF),
    outline = Color(0xFF8E9099),
    outlineVariant = Color(0xFF44474E),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    surfaceTint = Color.Transparent
  )

private val LightColorScheme =
  lightColorScheme(
    primary = GeoPrimary,
    onPrimary = GeoOnPrimary,
    primaryContainer = GeoPrimaryContainer,
    onPrimaryContainer = GeoOnPrimaryContainer,
    secondary = GeoPrimary,
    onSecondary = GeoOnPrimary,
    secondaryContainer = GeoPrimaryContainer,
    onSecondaryContainer = GeoOnPrimaryContainer,
    background = GeoBackground,
    onBackground = GeoOnBackground,
    surface = GeoSurface,
    onSurface = GeoOnSurface,
    surfaceVariant = GeoSurfaceVariant,
    onSurfaceVariant = GeoOnSurfaceVariant,
    outline = GeoOutline,
    outlineVariant = Color(0xFFE0E2EC),
    errorContainer = GeoErrorContainer,
    onErrorContainer = GeoOnErrorContainer,
    surfaceTint = Color.Transparent
  )

@Composable
fun MyApplicationTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  dynamicColor: Boolean = false,
  primaryColorOverride: Long? = null,
  liquidGlassEnabled: Boolean = false,
  animationsEnabled: Boolean = true,
  content: @Composable () -> Unit,
) {
  val baseColorScheme =
    when {
      dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
        val context = LocalContext.current
        if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
      }

      liquidGlassEnabled && !darkTheme -> LightColorScheme.copy(
          background = IosLightGroupedBackground,
          surface = IosLightListRowBackground,
          outlineVariant = IosLightSeparator
      )
      liquidGlassEnabled && darkTheme -> DarkColorScheme.copy(
          background = IosDarkGroupedBackground,
          surface = IosDarkListRowBackground,
          outlineVariant = IosDarkSeparator
      )
      darkTheme -> DarkColorScheme
      else -> LightColorScheme
    }

  val colorScheme = if (primaryColorOverride != null) {
      val customPrimary = Color(primaryColorOverride)
      val isLight = customPrimary.luminance() > 0.5f
      val onPrim = if (isLight) Color.Black else Color.White
      val primContainer = if (darkTheme) customPrimary.copy(alpha = 0.35f) else customPrimary.copy(alpha = 0.18f)
      val onPrimContainer = if (darkTheme) Color.White else customPrimary

      baseColorScheme.copy(
          primary = customPrimary,
          onPrimary = onPrim,
          secondary = customPrimary,
          onSecondary = onPrim,
          primaryContainer = primContainer,
          onPrimaryContainer = onPrimContainer,
          secondaryContainer = primContainer,
          onSecondaryContainer = onPrimContainer,
          surfaceTint = Color.Transparent
      )
  } else {
      baseColorScheme.copy(surfaceTint = Color.Transparent)
  }

  CompositionLocalProvider(
    LocalLayoutDirection provides LayoutDirection.Ltr,
    LocalLiquidGlassEnabled provides liquidGlassEnabled,
    LocalLiquidGlassAnimations provides animationsEnabled
  ) {
    MaterialTheme(colorScheme = colorScheme, typography = Typography, content = content)
  }
}
