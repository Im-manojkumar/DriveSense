package com.drivesense.ai.ui.theme

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.drivesense.ai.R

/** Barlow (SIL Open Font License), a typeface modelled on highway signage. Condensed cut for large numerals. */
val Barlow = FontFamily(
    Font(R.font.barlow_regular, FontWeight.Normal),
    Font(R.font.barlow_medium, FontWeight.Medium),
    Font(R.font.barlow_semibold, FontWeight.SemiBold),
    Font(R.font.barlow_bold, FontWeight.Bold),
)

val BarlowCondensed = FontFamily(
    Font(R.font.barlow_condensed_medium, FontWeight.Medium),
    Font(R.font.barlow_condensed_semibold, FontWeight.SemiBold),
)

// DriveSense is a dashboard-style app intended for in-vehicle use: a single dark theme is used on purpose.
private val DriveScheme = darkColorScheme(
    primary = DriveColors.ElectricBlue,
    onPrimary = DriveColors.TextPrimary,
    secondary = DriveColors.Cyan,
    onSecondary = DriveColors.Navy,
    background = DriveColors.Navy,
    onBackground = DriveColors.TextPrimary,
    surface = DriveColors.Card,
    onSurface = DriveColors.TextPrimary,
    surfaceVariant = DriveColors.Raised,
    onSurfaceVariant = DriveColors.TextSecondary,
    outline = DriveColors.CardBorder,
    error = DriveColors.HighRisk,
)

private val DriveTypography = Typography(
    displayLarge = TextStyle(fontFamily = BarlowCondensed, fontWeight = FontWeight.SemiBold, fontSize = 46.sp, fontFeatureSettings = "tnum"),
    headlineLarge = TextStyle(fontFamily = BarlowCondensed, fontWeight = FontWeight.SemiBold, fontSize = 32.sp, fontFeatureSettings = "tnum"),
    headlineMedium = TextStyle(fontFamily = BarlowCondensed, fontWeight = FontWeight.SemiBold, fontSize = 26.sp, fontFeatureSettings = "tnum"),
    titleLarge = TextStyle(fontFamily = Barlow, fontWeight = FontWeight.SemiBold, fontSize = 20.sp),
    titleMedium = TextStyle(fontFamily = Barlow, fontWeight = FontWeight.SemiBold, fontSize = 16.sp),
    bodyLarge = TextStyle(fontFamily = Barlow, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 23.sp),
    bodyMedium = TextStyle(fontFamily = Barlow, fontWeight = FontWeight.Normal, fontSize = 14.5.sp, lineHeight = 20.sp),
    labelLarge = TextStyle(fontFamily = Barlow, fontWeight = FontWeight.SemiBold, fontSize = 16.sp),
    labelMedium = TextStyle(fontFamily = Barlow, fontWeight = FontWeight.Medium, fontSize = 13.sp),
    labelSmall = TextStyle(fontFamily = Barlow, fontWeight = FontWeight.Medium, fontSize = 12.sp, letterSpacing = 0.2.sp),
)

@Composable
fun DriveSenseTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = DriveScheme, typography = DriveTypography) {
        // Sets the default text colour for every screen. Without it, text outside a card renders black on the dark background.
        Surface(modifier = Modifier.fillMaxSize(), color = DriveColors.Navy, contentColor = DriveColors.TextPrimary, content = content)
    }
}
