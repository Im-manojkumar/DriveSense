package com.drivesense.ai.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * Instrument-cluster palette: a near-black base, one azure accent, and muted status colours that stay readable at a
 * glance without glowing. Names are kept from the first version so every screen picks the new values up.
 */
object DriveColors {
    val Navy = Color(0xFF0A0D12)       // app background
    val NavyLight = Color(0xFF0A0D12)  // same as Navy: the background is flat now
    val Card = Color(0xFF12171E)       // surfaces
    val Raised = Color(0xFF1A212B)     // controls and pressed surfaces
    val CardBorder = Color(0xFF232B36) // hairlines and dividers

    val ElectricBlue = Color(0xFF3B9BE8) // the single accent
    val Cyan = Color(0xFF8CC4F5)         // a light tint of the accent

    val Safe = Color(0xFF3DBE7A)
    val Attention = Color(0xFFE0B63C)
    val Warning = Color(0xFFEE8A3C)
    val HighRisk = Color(0xFFE5534B)

    val TextPrimary = Color(0xFFE9EDF2)
    val TextSecondary = Color(0xFF8E99A8)
    val TextTertiary = Color(0xFF5E6978)
}
