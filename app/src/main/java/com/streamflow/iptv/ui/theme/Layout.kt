package com.streamflow.iptv.ui.theme

import android.app.UiModeManager
import android.content.Context
import android.content.res.Configuration
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.max

enum class DeviceFormFactor { TV, MOBILE }
enum class ScreenOrientation { PORTRAIT, LANDSCAPE }

@Composable
fun rememberScreenOrientation(): ScreenOrientation {
    val config = LocalConfiguration.current
    return if (config.screenWidthDp > config.screenHeightDp) ScreenOrientation.LANDSCAPE else ScreenOrientation.PORTRAIT
}

@Composable
fun rememberDeviceFormFactor(): DeviceFormFactor {
    val context = LocalContext.current
    val config = LocalConfiguration.current
    val uiModeManager = context.getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager
    val isTv = config.uiMode and Configuration.UI_MODE_TYPE_MASK == Configuration.UI_MODE_TYPE_TELEVISION ||
        uiModeManager?.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION
    return if (isTv) DeviceFormFactor.TV else DeviceFormFactor.MOBILE
}

@Composable
fun screenPaddingFor(formFactor: DeviceFormFactor): PaddingValues {
    val widthDp = LocalConfiguration.current.screenWidthDp
    val horizontal = when (formFactor) {
        DeviceFormFactor.TV -> StreamFlowSpacing.tvSafeHorizontal
        DeviceFormFactor.MOBILE -> if (widthDp >= 600) StreamFlowSpacing.mobileGutterWide else StreamFlowSpacing.mobileGutter
    }
    val vertical = when (formFactor) {
        DeviceFormFactor.TV -> StreamFlowSpacing.tvSafeVertical
        DeviceFormFactor.MOBILE -> StreamFlowSpacing.lg
    }
    return PaddingValues(horizontal = horizontal, vertical = vertical)
}

/**
 * Screen padding that preserves existing TV/mobile safe-zone gutters while also
 * respecting system bars and display cutouts in edge-to-edge layouts.
 */
@Composable
fun rememberScreenPadding(formFactor: DeviceFormFactor): PaddingValues {
    val layoutDirection = LocalLayoutDirection.current
    val safe = screenPaddingFor(formFactor)
    val insets = WindowInsets.systemBars.union(WindowInsets.displayCutout).asPaddingValues()
    return PaddingValues(
        start = max(insets.calculateStartPadding(layoutDirection), safe.calculateStartPadding(layoutDirection)),
        top = max(insets.calculateTopPadding(), safe.calculateTopPadding()),
        end = max(insets.calculateEndPadding(layoutDirection), safe.calculateEndPadding(layoutDirection)),
        bottom = max(insets.calculateBottomPadding(), safe.calculateBottomPadding()),
    )
}

@Composable
fun LtrContent(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr, content = content)
}

@Composable
fun adaptiveHorizontalSpacing(formFactor: DeviceFormFactor): Dp = when (formFactor) {
    DeviceFormFactor.TV -> StreamFlowSpacing.xl
    DeviceFormFactor.MOBILE -> if (LocalConfiguration.current.screenWidthDp >= 600) StreamFlowSpacing.xl else StreamFlowSpacing.lg
}
