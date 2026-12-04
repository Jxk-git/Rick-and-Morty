package com.jxk.devs.rickandmorty.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val PortalColorScheme = lightColorScheme(
    primary = PortalBlue,
    onPrimary = PortalWhite,
    primaryContainer = PortalBlueLight,
    onPrimaryContainer = PortalBlueDark,
    secondary = PortalBlueDark,
    onSecondary = PortalWhite,
    background = PortalWhite,
    onBackground = PortalText,
    surface = PortalWhite,
    onSurface = PortalText,
    surfaceVariant = PortalSurface,
    onSurfaceVariant = PortalMuted,
    outline = PortalOutline
)

@Composable
fun RickAndMortyTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = PortalColorScheme,
        typography = Typography,
        content = content
    )
}
