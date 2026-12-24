package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = DeepTeal,
    onPrimary = Color.White,
    primaryContainer = DeepTealContainer,
    onPrimaryContainer = OnDeepTealContainer,
    secondary = CoralAmber,
    onSecondary = Color.White,
    secondaryContainer = CoralSoft,
    onSecondaryContainer = OnCoralContainer,
    tertiary = SageGreen,
    onTertiary = Color.White,
    tertiaryContainer = SageSoft,
    onTertiaryContainer = OnSageContainer,
    background = SandstoneBg,
    onBackground = InkDark,
    surface = SandstoneSurface,
    onSurface = InkDark,
    surfaceVariant = SandstoneSurfaceVariant,
    onSurfaceVariant = InkMuted,
    outline = OutlineWarm,
)

private val DarkColorScheme = darkColorScheme(
    primary = TealBright,
    onPrimary = DeepTeal,
    primaryContainer = DeepTealLight,
    onPrimaryContainer = DeepTealContainer,
    secondary = CoralBright,
    onSecondary = OnCoralContainer,
    secondaryContainer = Color(0xFF5A250E),
    onSecondaryContainer = CoralSoft,
    tertiary = SageBright,
    onTertiary = OnSageContainer,
    tertiaryContainer = Color(0xFF15472E),
    onTertiaryContainer = SageSoft,
    background = DarkBg,
    onBackground = LightInk,
    surface = DarkSurface,
    onSurface = LightInk,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = LightInkMuted,
    outline = DarkOutline,
)

val RaahiShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun RaahiTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = RaahiTypography,
        shapes = RaahiShapes,
        content = content
    )
}
