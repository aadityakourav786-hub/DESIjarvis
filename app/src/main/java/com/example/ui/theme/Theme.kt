package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val JarvisDarkColorScheme = darkColorScheme(
    primary = ElectricCyan,
    onPrimary = VoidBlack,
    primaryContainer = DeepAzure,
    onPrimaryContainer = CyanSoft,
    secondary = AzurePulse,
    onSecondary = IceWhite,
    secondaryContainer = HudSurfaceElevated,
    onSecondaryContainer = CyanSoft,
    tertiary = AmberGuard,
    onTertiary = VoidBlack,
    tertiaryContainer = ColorTokens.AmberContainer,
    onTertiaryContainer = AmberGuard,
    background = VoidBlack,
    onBackground = IceWhite,
    surface = DeepSpaceNavy,
    onSurface = IceWhite,
    surfaceVariant = HudSurface,
    onSurfaceVariant = SlateCyan,
    outline = HudBorder,
    outlineVariant = HudSurfaceElevated,
    error = CoralAlert,
    onError = VoidBlack
)

private object ColorTokens {
    val AmberContainer = androidx.compose.ui.graphics.Color(0xFF2B2108)
}

val JarvisShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun DesiJarvisTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = JarvisDarkColorScheme,
        typography = JarvisTypography,
        shapes = JarvisShapes,
        content = content
    )
}
