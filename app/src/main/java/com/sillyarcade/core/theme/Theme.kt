package com.sillyarcade.core.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object ArcadeColors {
    val Primary = Color(0xFF6200EE)
    val PrimaryVariant = Color(0xFF3700B3)
    val Secondary = Color(0xFF03DAC6)
    val SecondaryVariant = Color(0xFF018786)
    val Background = Color(0xFF121212)
    val Surface = Color(0xFF1E1E1E)
    val Error = Color(0xFFCF6679)
    val OnPrimary = Color(0xFFFFFFFF)
    val OnSecondary = Color(0xFF000000)
    val OnBackground = Color(0xFFFFFFFF)
    val OnSurface = Color(0xFFFFFFFF)
    val OnError = Color(0xFF000000)

    val AccentPink = Color(0xFFFF006E)
    val AccentCyan = Color(0xFF00F5FF)
    val AccentLime = Color(0xFFCCFF00)
    val AccentOrange = Color(0xFFFF9F00)
    val AccentPurple = Color(0xFFBC13FE)

    val Game1Color = AccentPink
    val Game2Color = AccentCyan
    val Game3Color = AccentLime
    val Game4Color = AccentOrange
    val Game5Color = AccentPurple

    val ParticleColors = listOf(
        AccentPink, AccentCyan, AccentLime, AccentOrange, AccentPurple,
        Color(0xFFFFFFFF), Color(0xFFFFEB3B)
    )
}

val DarkColorScheme = darkColorScheme(
    primary = ArcadeColors.Primary,
    primaryContainer = ArcadeColors.PrimaryVariant,
    secondary = ArcadeColors.Secondary,
    secondaryContainer = ArcadeColors.SecondaryVariant,
    tertiary = ArcadeColors.AccentPink,
    tertiaryContainer = ArcadeColors.AccentPurple,
    error = ArcadeColors.Error,
    background = ArcadeColors.Background,
    surface = ArcadeColors.Surface,
    surfaceVariant = Color(0xFF2C2C2C),
    onPrimary = ArcadeColors.OnPrimary,
    onSecondary = ArcadeColors.OnSecondary,
    onBackground = ArcadeColors.OnBackground,
    onSurface = ArcadeColors.OnSurface,
    onError = ArcadeColors.OnError,
    outline = Color(0xFF7F7F7F),
    outlineVariant = Color(0xFF4A4A4A),
    shadow = Color(0xFF000000),
    scrim = Color(0xFF000000),
    inverseSurface = Color(0xFFE6E6E6),
    inverseOnSurface = Color(0xFF1A1A1A),
    inversePrimary = ArcadeColors.PrimaryVariant
)

val LightColorScheme = lightColorScheme(
    primary = ArcadeColors.Primary,
    primaryContainer = Color(0xFFE8E0FF),
    secondary = ArcadeColors.SecondaryVariant,
    secondaryContainer = Color(0xFFCCF9F7),
    tertiary = ArcadeColors.AccentPink,
    tertiaryContainer = Color(0xFFFFD1E3),
    error = ArcadeColors.Error,
    background = Color(0xFFFAFAFA),
    surface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFFE7E0EC),
    onPrimary = ArcadeColors.OnPrimary,
    onSecondary = ArcadeColors.OnSecondary,
    onBackground = Color(0xFF1C1B1F),
    onSurface = Color(0xFF1C1B1F),
    onError = ArcadeColors.OnError,
    outline = Color(0xFF79747E),
    outlineVariant = Color(0xFFCAC4D0),
    shadow = Color(0xFF000000),
    scrim = Color(0xFF000000),
    inverseSurface = Color(0xFF313033),
    inverseOnSurface = Color(0xFFF4EFF4),
    inversePrimary = Color(0xFFD0BCFF)
)

@Composable
fun SillyArcadeTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = ArcadeTypography,
        shapes = ArcadeShapes,
        content = content
    )
}

object ArcadeTypography {
    val displayLarge = androidx.compose.material3.TextStyle(
        fontFamily = androidx.compose.ui.text.font.FontFamily.Default,
        fontWeight = androidx.compose.ui.text.font.FontWeight.ExtraBold,
        fontSize = 56.sp,
        letterSpacing = -1.5.sp,
        lineHeight = 64.sp
    )
    val displayMedium = androidx.compose.material3.TextStyle(
        fontFamily = androidx.compose.ui.text.font.FontFamily.Default,
        fontWeight = androidx.compose.ui.text.font.FontWeight.ExtraBold,
        fontSize = 44.sp,
        letterSpacing = 0.sp,
        lineHeight = 52.sp
    )
    val displaySmall = androidx.compose.material3.TextStyle(
        fontFamily = androidx.compose.ui.text.font.FontFamily.Default,
        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
        fontSize = 36.sp,
        letterSpacing = 0.sp,
        lineHeight = 44.sp
    )
    val headlineLarge = androidx.compose.material3.TextStyle(
        fontFamily = androidx.compose.ui.text.font.FontFamily.Default,
        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
        fontSize = 32.sp,
        letterSpacing = 0.sp,
        lineHeight = 40.sp
    )
    val headlineMedium = androidx.compose.material3.TextStyle(
        fontFamily = androidx.compose.ui.text.font.FontFamily.Default,
        fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
        fontSize = 28.sp,
        letterSpacing = 0.sp,
        lineHeight = 36.sp
    )
    val headlineSmall = androidx.compose.material3.TextStyle(
        fontFamily = androidx.compose.ui.text.font.FontFamily.Default,
        fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
        fontSize = 24.sp,
        letterSpacing = 0.sp,
        lineHeight = 32.sp
    )
    val titleLarge = androidx.compose.material3.TextStyle(
        fontFamily = androidx.compose.ui.text.font.FontFamily.Default,
        fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
        fontSize = 22.sp,
        letterSpacing = 0.sp,
        lineHeight = 28.sp
    )
    val titleMedium = androidx.compose.material3.TextStyle(
        fontFamily = androidx.compose.ui.text.font.FontFamily.Default,
        fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
        fontSize = 16.sp,
        letterSpacing = 0.15.sp,
        lineHeight = 24.sp
    )
    val titleSmall = androidx.compose.material3.TextStyle(
        fontFamily = androidx.compose.ui.text.font.FontFamily.Default,
        fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
        fontSize = 14.sp,
        letterSpacing = 0.1.sp,
        lineHeight = 20.sp
    )
    val bodyLarge = androidx.compose.material3.TextStyle(
        fontFamily = androidx.compose.ui.text.font.FontFamily.Default,
        fontWeight = androidx.compose.ui.text.font.FontWeight.Normal,
        fontSize = 16.sp,
        letterSpacing = 0.5.sp,
        lineHeight = 24.sp
    )
    val bodyMedium = androidx.compose.material3.TextStyle(
        fontFamily = androidx.compose.ui.text.font.FontFamily.Default,
        fontWeight = androidx.compose.ui.text.font.FontWeight.Normal,
        fontSize = 14.sp,
        letterSpacing = 0.25.sp,
        lineHeight = 20.sp
    )
    val labelLarge = androidx.compose.material3.TextStyle(
        fontFamily = androidx.compose.ui.text.font.FontFamily.Default,
        fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
        fontSize = 14.sp,
        letterSpacing = 0.1.sp,
        lineHeight = 20.sp
    )
    val labelMedium = androidx.compose.material3.TextStyle(
        fontFamily = androidx.compose.ui.text.font.FontFamily.Default,
        fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
        fontSize = 12.sp,
        letterSpacing = 0.5.sp,
        lineHeight = 16.sp
    )
    val labelSmall = androidx.compose.material3.TextStyle(
        fontFamily = androidx.compose.ui.text.font.FontFamily.Default,
        fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
        fontSize = 11.sp,
        letterSpacing = 0.5.sp,
        lineHeight = 16.sp
    )
}

object ArcadeShapes {
    val extraSmall = androidx.compose.foundation.shape.RoundedCornerShape(4.dp)
    val small = androidx.compose.foundation.shape.RoundedCornerShape(8.dp)
    val medium = androidx.compose.foundation.shape.RoundedCornerShape(16.dp)
    val large = androidx.compose.foundation.shape.RoundedCornerShape(24.dp)
    val extraLarge = androidx.compose.foundation.shape.RoundedCornerShape(32.dp)
    val full = androidx.compose.foundation.shape.RoundedCornerShape(9999.dp)
    val pill = androidx.compose.foundation.shape.RoundedCornerShape(50.dp)
}