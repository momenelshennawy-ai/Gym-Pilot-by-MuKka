package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// =========================================================================
// Stealth Luxury Dark Mode Palette (Equinox & WHOOP inspired) — Strict Hexes
// =========================================================================

// Core Backgrounds & Surfaces
val CharcoalBg = Color(0xFF0F1115)          // Primary App Background
val SlateSurface = Color(0xFF1A1D24)        // Cards, Containers & Surface Elevations
val SlateElevated = Color(0xFF21252F)       // Elevated interactive pills / input fields
val CharcoalInset = Color(0xFF13161C)       // Recessed containers / thumbnail frames
val HairlineBorder = Color(0xFF262A34)      // Subtle 1dp card & divider borders
val HighContrastBorder = Color(0xFF454D5E)  // High-contrast accessibility border

// Signature Accents
val ElectricLime = Color(0xFFC8F558)        // Primary Accent: CTAs, Active Progress Rings, Chart Highlights
val ElectricLimeDim = Color(0x24C8F558)     // Subtle luminous wash (14% alpha)
val ElectricLimeGlow = Color(0x55C8F558)    // Radial glow halo

val ChampagneGold = Color(0xFFD4AF37)       // Secondary Accent: VIP Badges, PRs, Secondary Chart Lines
val ChampagneGoldDim = Color(0x26D4AF37)    // Subtle gold badge tint (15% alpha)
val ChampagneGoldGlow = Color(0x50D4AF37)   // Gold radial glow halo

// Typography & Iconography
val PureWhite = Color(0xFFFFFFFF)           // Primary headings & hero metrics
val CoolLightGray = Color(0xFF9CA3AF)       // Subtitles & labels
val MutedSlate = Color(0xFF6B7280)          // Inactive icons & quiet captions

// Semantic Status
val AlertCrimson = Color(0xFFEF4444)        // Trend down / destructive actions
val AlertCrimsonDim = Color(0x24EF4444)

// Day Accents (strictly within the Stealth Luxury Lime / Gold / Platinum system)
fun dayAccentColor(dayId: String): Color = when (dayId) {
    "day1" -> ElectricLime
    "day2" -> ChampagneGold
    "day3" -> PureWhite
    else -> ElectricLime
}

fun dayBadgeTint(dayId: String): Color = when (dayId) {
    "day1" -> ElectricLimeDim
    "day2" -> ChampagneGoldDim
    "day3" -> SlateElevated
    else -> ElectricLimeDim
}

fun muscleAccentColor(key: String, isPrimary: Boolean = true): Color {
    return if (isPrimary) ElectricLime else ChampagneGold
}
