package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val IpscDarkColorScheme =
  darkColorScheme(
    primary = Amber500,
    onPrimary = Slate950,
    primaryContainer = Amber950,
    onPrimaryContainer = Amber400,
    secondary = Slate400,
    onSecondary = Slate950,
    secondaryContainer = Slate800,
    onSecondaryContainer = Slate100,
    tertiary = Emerald400,
    onTertiary = Slate950,
    background = Slate900,
    onBackground = Slate100,
    surface = Slate900,
    onSurface = Slate100,
    surfaceVariant = Slate800,
    onSurfaceVariant = Slate200,
    outline = Slate700,
    error = Red400,
    onError = Slate950,
  )

private val IpscLightColorScheme =
  lightColorScheme(
    primary = Amber700,
    onPrimary = PureWhite,
    primaryContainer = Amber100,
    onPrimaryContainer = Amber950,
    secondary = Slate600,
    onSecondary = PureWhite,
    secondaryContainer = Slate200,
    onSecondaryContainer = Slate900,
    tertiary = Emerald700,
    onTertiary = PureWhite,
    background = Slate50,
    onBackground = Slate900,
    surface = PureWhite,
    onSurface = Slate900,
    surfaceVariant = Slate100,
    onSurfaceVariant = Slate700,
    outline = Slate300,
    error = Red700,
    onError = PureWhite,
  )

@Composable
fun IpscOfflineTheme(
  isLightMode: Boolean = false,
  content: @Composable () -> Unit,
) {
  val colorScheme = if (isLightMode) IpscLightColorScheme else IpscDarkColorScheme
  MaterialTheme(colorScheme = colorScheme, typography = Typography, content = content)
}
