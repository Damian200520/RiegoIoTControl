package com.example.controladoriotderiegoadistancia.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// ─────────────────────────────────────────────────────────────────────────────
// Typography configuration for the IoT Irrigation Controller.
//
// Uses the system default font family (Roboto on most Android devices) to:
// 1. Avoid bundling custom font files (reduces APK size by ~200-500KB)
// 2. Leverage the system font cache (already loaded in memory by the OS)
// 3. Ensure consistent rendering with the rest of the Android UI
//
// Text rendering pipeline:
// Typography styles -> Compose Text composable -> TextLayoutResult ->
// Skia paint operations -> GPU glyph atlas -> Display buffer
//
// The glyph atlas is cached in GPU texture memory, so repeated text rendering
// of the same characters is essentially free (no CPU re-rasterization needed).
// ─────────────────────────────────────────────────────────────────────────────

val Typography = Typography(
    bodyLarge = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.5.sp
    )
)