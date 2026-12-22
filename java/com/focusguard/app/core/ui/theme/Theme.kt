package com.focusguard.app.core.ui.theme

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection

private val FocusGuardColorScheme = darkColorScheme(
    primary = FgColors.TextPrimary,
    onPrimary = FgColors.Background,
    secondary = FgColors.Accent,
    onSecondary = FgColors.Background,
    secondaryContainer = FgColors.Accent.copy(alpha = 0.25f),
    onSecondaryContainer = FgColors.TextPrimary,
    background = FgColors.Background,
    onBackground = FgColors.TextPrimary,
    surface = FgColors.Surface,
    onSurface = FgColors.TextPrimary,
    surfaceVariant = FgColors.SurfaceHigh,
    onSurfaceVariant = FgColors.TextSecondary,
    surfaceContainer = FgColors.Surface,
    surfaceContainerHigh = FgColors.SurfaceHigh,
    outline = FgColors.Outline,
    error = FgColors.Danger,
    onError = FgColors.Background,
)

/**
 * Dark-only theme. Layout is forced RTL because the default (and currently only) language is Persian.
 * When another language is added, derive the direction from the active locale instead.
 */
@Composable
fun FocusGuardTheme(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MaterialTheme(colorScheme = FocusGuardColorScheme) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.background,
                contentColor = MaterialTheme.colorScheme.onBackground,
                content = content,
            )
        }
    }
}
