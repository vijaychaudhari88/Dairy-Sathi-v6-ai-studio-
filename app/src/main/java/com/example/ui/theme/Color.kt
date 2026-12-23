package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

// Brand & Traffic-Light Sunlight Tokens (WCAG AAA >= 7:1 on #FFFFFF)
val BrandBlue = Color(0xFF1D4ED8)
val BrandBlueContainer = Color(0xFFDBEAFE)
val BrandBlueOnContainer = Color(0xFF1E3A8A)

val HighVisOrange = Color(0xFFEA580C)
val HighVisOrangeContainer = Color(0xFFFFEDD5)
val HighVisOrangeOnContainer = Color(0xFF7C2D12)

val CriticalRed = Color(0xFFDC2626)
val CriticalRedSurface = Color(0xFFFEE2E2)
val CriticalRedOnSurface = Color(0xFF7F1D1D)

val UpcomingAmberText = Color(0xFFA16207)
val UpcomingAmberSurface = Color(0xFFFEF08A)

val HealthyGreen = Color(0xFF15803D)
val HealthyGreenSurface = Color(0xFFDCFCE7)
val HealthyGreenOnSurface = Color(0xFF14532D)

// Sunlight Mode Surfaces & Borders
val SunlightCanvas = Color(0xFFFFFFFF)
val SunlightCard = Color(0xFFF9FAFB)
val SunlightCardElevated = Color(0xFFF3F4F6)
val SunlightInk = Color(0xFF111827)
val SunlightMutedInk = Color(0xFF374151)
val SunlightStroke = Color(0xFF1F2937)
val SunlightSubtleStroke = Color(0xFF9CA3AF)

// OLED Red Night Vision Tokens (04:00 AM - 06:00 AM Barn Protection)
val NightVisionBlack = Color(0xFF000000)
val NightVisionCard = Color(0xFF0D0202)
val NightVisionCardAlt = Color(0xFF160404)
val NightVisionRedInk = Color(0xFFFF3B30)
val NightVisionMutedRed = Color(0xFFB91C1C)
val NightVisionBorder = Color(0xFF7F1D1D)

// Standard Indoor Light & Dark Tokens
val IndoorLightBg = Color(0xFFF8FAFC)
val IndoorLightCard = Color(0xFFFFFFFF)
val IndoorDarkBg = Color(0xFF0F172A)
val IndoorDarkCard = Color(0xFF1E293B)
val IndoorDarkInk = Color(0xFFF8FAFC)

// Transaction-Adaptive Finance Chrome
val FinanceExpenseAccent = Color(0xFFDC2626)
val FinanceIncomeAccent = Color(0xFF16A34A)
val FinanceDebtAccent = Color(0xFFD97706)

// Herd Group 8 High-Contrast Swatches
val GroupSwatches = listOf(
    Color(0xFF1D4ED8),
    Color(0xFF15803D),
    Color(0xFFEA580C),
    Color(0xFFDC2626),
    Color(0xFF7C3AED),
    Color(0xFF0F766E),
    Color(0xFFB45309),
    Color(0xFF334155)
)

@Immutable
data class DairyExtendedColors(
    val isNightVisionRed: Boolean,
    val isSunlight: Boolean,
    val structuralBorderWidth: Dp,
    val structuralBorderColor: Color,
    val mutedBorderColor: Color,
    val mutedInk: Color,
    val criticalRed: Color,
    val criticalSurface: Color,
    val criticalOnSurface: Color,
    val urgentOrange: Color,
    val urgentSurface: Color,
    val urgentOnSurface: Color,
    val upcomingAmberText: Color,
    val upcomingAmberSurface: Color,
    val healthyGreen: Color,
    val healthySurface: Color,
    val healthyOnSurface: Color,
    val financeExpenseAccent: Color,
    val financeIncomeAccent: Color,
    val financeDebtAccent: Color,
    val cardElevated: Color
)

val SunlightExtendedColors = DairyExtendedColors(
    isNightVisionRed = false,
    isSunlight = true,
    structuralBorderWidth = 2.dp,
    structuralBorderColor = SunlightStroke,
    mutedBorderColor = SunlightSubtleStroke,
    mutedInk = SunlightMutedInk,
    criticalRed = CriticalRed,
    criticalSurface = CriticalRedSurface,
    criticalOnSurface = CriticalRedOnSurface,
    urgentOrange = HighVisOrange,
    urgentSurface = HighVisOrangeContainer,
    urgentOnSurface = HighVisOrangeOnContainer,
    upcomingAmberText = UpcomingAmberText,
    upcomingAmberSurface = UpcomingAmberSurface,
    healthyGreen = HealthyGreen,
    healthySurface = HealthyGreenSurface,
    healthyOnSurface = HealthyGreenOnSurface,
    financeExpenseAccent = FinanceExpenseAccent,
    financeIncomeAccent = FinanceIncomeAccent,
    financeDebtAccent = FinanceDebtAccent,
    cardElevated = SunlightCardElevated
)

val NightVisionExtendedColors = DairyExtendedColors(
    isNightVisionRed = true,
    isSunlight = false,
    structuralBorderWidth = 1.5.dp,
    structuralBorderColor = NightVisionBorder,
    mutedBorderColor = NightVisionBorder,
    mutedInk = NightVisionMutedRed,
    criticalRed = NightVisionRedInk,
    criticalSurface = Color(0xFF2B0606),
    criticalOnSurface = NightVisionRedInk,
    urgentOrange = NightVisionRedInk,
    urgentSurface = Color(0xFF230505),
    urgentOnSurface = NightVisionRedInk,
    upcomingAmberText = NightVisionRedInk,
    upcomingAmberSurface = Color(0xFF1F0606),
    healthyGreen = NightVisionRedInk,
    healthySurface = Color(0xFF180404),
    healthyOnSurface = NightVisionRedInk,
    financeExpenseAccent = NightVisionRedInk,
    financeIncomeAccent = NightVisionRedInk,
    financeDebtAccent = NightVisionRedInk,
    cardElevated = NightVisionCardAlt
)

val LocalDairyColors = staticCompositionLocalOf { SunlightExtendedColors }
