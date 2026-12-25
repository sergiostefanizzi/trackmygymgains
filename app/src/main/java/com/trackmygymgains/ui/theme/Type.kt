package com.trackmygymgains.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private val Default = Typography()

/** Fixed-width digits, so running timers and loads do not jitter. */
private const val TABULAR_FIGURES = "tnum"

val Typography = Typography(
    displayLarge = Default.displayLarge.copy(
        fontWeight = FontWeight.Bold,
        letterSpacing = (-1).sp,
        fontFeatureSettings = TABULAR_FIGURES,
    ),
    displayMedium = Default.displayMedium.copy(
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.5).sp,
        fontFeatureSettings = TABULAR_FIGURES,
    ),
    displaySmall = Default.displaySmall.copy(
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.25).sp,
        fontFeatureSettings = TABULAR_FIGURES,
    ),
    headlineLarge = Default.headlineLarge.copy(
        fontWeight = FontWeight.ExtraBold,
        letterSpacing = (-0.5).sp,
    ),
    headlineMedium = Default.headlineMedium.copy(
        fontWeight = FontWeight.ExtraBold,
        letterSpacing = (-0.25).sp,
    ),
    headlineSmall = Default.headlineSmall.copy(
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.sp,
    ),
    titleLarge = Default.titleLarge.copy(
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.sp,
    ),
    titleMedium = Default.titleMedium.copy(
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.1.sp,
    ),
    titleSmall = Default.titleSmall.copy(
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.1.sp,
    ),
)
