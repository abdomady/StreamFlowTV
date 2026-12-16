package com.streamflow.iptv.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object StreamFlowTypeTokens {
    val displayMobile = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 34.sp, lineHeight = 40.sp)
    val headlineMobile = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 28.sp, lineHeight = 34.sp)
    val titleMobile = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 28.sp)
    val bodyLargeMobile = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 16.sp, lineHeight = 24.sp)
    val bodyMobile = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp)
    val labelMobile = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp)
    val captionMobile = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 16.sp)

    val displayTv = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 44.sp, lineHeight = 52.sp)
    val headlineTv = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 32.sp, lineHeight = 40.sp)
    val titleTv = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 24.sp, lineHeight = 32.sp)
    val bodyLargeTv = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 20.sp, lineHeight = 28.sp)
    val bodyTv = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 18.sp, lineHeight = 26.sp)
    val labelTv = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 16.sp, lineHeight = 22.sp)
    val captionTv = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp)
}

fun streamFlowTypography(formFactor: DeviceFormFactor): Typography = if (formFactor == DeviceFormFactor.TV) {
    Typography(
        displaySmall = StreamFlowTypeTokens.displayTv,
        headlineMedium = StreamFlowTypeTokens.headlineTv,
        titleLarge = StreamFlowTypeTokens.titleTv,
        bodyLarge = StreamFlowTypeTokens.bodyLargeTv,
        bodyMedium = StreamFlowTypeTokens.bodyTv,
        labelLarge = StreamFlowTypeTokens.labelTv,
        labelMedium = StreamFlowTypeTokens.captionTv,
    )
} else {
    Typography(
        displaySmall = StreamFlowTypeTokens.displayMobile,
        headlineMedium = StreamFlowTypeTokens.headlineMobile,
        titleLarge = StreamFlowTypeTokens.titleMobile,
        bodyLarge = StreamFlowTypeTokens.bodyLargeMobile,
        bodyMedium = StreamFlowTypeTokens.bodyMobile,
        labelLarge = StreamFlowTypeTokens.labelMobile,
        labelMedium = StreamFlowTypeTokens.captionMobile,
    )
}

val StreamFlowTypography = streamFlowTypography(DeviceFormFactor.MOBILE)
