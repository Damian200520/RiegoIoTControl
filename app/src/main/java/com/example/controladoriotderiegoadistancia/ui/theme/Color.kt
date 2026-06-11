package com.example.controladoriotderiegoadistancia.ui.theme

import androidx.compose.ui.graphics.Color

// ─────────────────────────────────────────────────────────────────────────────
// Color palette for the IoT Irrigation Controller application.
//
// Color selection rationale:
// - Green tones: Represent nature, agriculture, and "active/healthy" states
// - Blue tones: Represent water, connectivity, and informational states
// - Orange/Red tones: Represent warnings, errors, and critical alerts
//
// All colors use hex ARGB format (0xAARRGGBB) for compile-time constant evaluation.
// These are stored as inline val (no heap allocation), keeping memory overhead at zero.
// ─────────────────────────────────────────────────────────────────────────────

// Dark theme palette (for OLED displays — true blacks save battery on AMOLED screens)
val Green80 = Color(0xFFA5D6A7)
val GreenGrey80 = Color(0xFFB7CCB0)
val Sky80 = Color(0xFFB3E5FC)

// Light theme palette (for LCD displays — higher contrast for outdoor visibility)
val Green40 = Color(0xFF2E7D32)
val GreenGrey40 = Color(0xFF5C715E)
val Sky40 = Color(0xFF1565C0)

// Semantic surface colors for the light theme
val AppBackground = Color(0xFFF4F8F4)
val CardSurface = Color(0xFFFFFFFF)
val SoftSurface = Color(0xFFEAF3EA)

// Status indicator colors — consistent across light and dark themes for accessibility.
// These follow WCAG 2.1 contrast guidelines for text readability on white/dark backgrounds.
val StatusActive = Color(0xFF2E7D32)   // Green: irrigation is running
val StatusStopped = Color(0xFF1565C0)  // Blue: irrigation was stopped (informational)
val StatusWarning = Color(0xFFE65100)  // Orange: timeout or network degradation
val StatusError = Color(0xFFC62828)    // Red: server error or critical failure
