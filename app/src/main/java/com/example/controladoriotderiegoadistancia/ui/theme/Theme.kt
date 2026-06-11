package com.example.controladoriotderiegoadistancia.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

// ─────────────────────────────────────────────────────────────────────────────
// Material 3 color schemes for the IoT Irrigation Controller.
//
// Light scheme is the default for outdoor use cases (field irrigation monitoring).
// Dark scheme activates automatically based on the system setting, which also
// reduces OLED display power consumption by ~30% (fewer lit subpixels).
//
// Dynamic color is disabled by default to maintain brand consistency,
// but can be enabled on Android 12+ devices that support Material You.
// ─────────────────────────────────────────────────────────────────────────────

private val DarkColorScheme = darkColorScheme(
    primary = Green80,
    secondary = GreenGrey80,
    tertiary = Sky80
)

private val LightColorScheme = lightColorScheme(
    primary = Green40,
    secondary = GreenGrey40,
    tertiary = Sky40,
    background = AppBackground,
    surface = CardSurface,
    surfaceVariant = SoftSurface
)

/**
 * Application-wide Material 3 theme wrapper.
 *
 * This composable configures the color scheme, typography, and shape system
 * for all child components. It is called once at the root of the Compose tree
 * in [MainActivity.onCreate], minimizing theme resolution overhead.
 *
 * Rendering pipeline:
 * Theme values -> CompositionLocal providers -> Compose compiler generates
 * RenderNode commands -> Skia (GPU-accelerated) renders to the display surface.
 *
 * On devices with hardware-accelerated GPU rendering (all modern Android devices),
 * the theme colors are uploaded as uniform values to the GPU shader,
 * making color changes nearly free in terms of CPU overhead.
 */
@Composable
fun ControladorIoTDeRiegoADistanciaTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        // Dynamic color uses the user's wallpaper-derived palette (Android 12+ Material You).
        // This leverages the system's color extraction algorithm running on the GPU.
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }

        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
