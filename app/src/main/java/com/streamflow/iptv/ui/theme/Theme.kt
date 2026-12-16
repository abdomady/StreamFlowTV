package com.streamflow.iptv.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val DarkCinemaColorScheme = darkColorScheme(
    primary = StreamFlowColors.AccentPrimary,
    onPrimary = StreamFlowColors.TextInverse,
    primaryContainer = StreamFlowColors.AccentPrimaryContainer,
    onPrimaryContainer = StreamFlowColors.TextPrimary,
    secondary = StreamFlowColors.AccentSecondary,
    onSecondary = StreamFlowColors.TextInverse,
    secondaryContainer = StreamFlowColors.AccentSecondaryContainer,
    onSecondaryContainer = StreamFlowColors.TextPrimary,
    background = StreamFlowColors.Canvas,
    onBackground = StreamFlowColors.TextPrimary,
    surface = StreamFlowColors.Surface,
    onSurface = StreamFlowColors.TextPrimary,
    surfaceVariant = StreamFlowColors.SurfaceMuted,
    onSurfaceVariant = StreamFlowColors.TextSecondary,
    outline = StreamFlowColors.BorderSubtle,
    outlineVariant = StreamFlowColors.BorderStrong,
    error = StreamFlowColors.Error,
    onError = StreamFlowColors.TextInverse,
    errorContainer = StreamFlowColors.ErrorContainer,
    onErrorContainer = StreamFlowColors.TextPrimary,
)

@Composable
fun StreamFlowTVTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = DarkCinemaColorScheme
    val formFactor = rememberDeviceFormFactor()
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            window.statusBarColor = colorScheme.background.toArgb()
            window.navigationBarColor = colorScheme.background.toArgb()
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !darkTheme
            WindowCompat.getInsetsController(window, view).isAppearanceLightNavigationBars = !darkTheme
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = streamFlowTypography(formFactor),
        content = content,
    )
}
