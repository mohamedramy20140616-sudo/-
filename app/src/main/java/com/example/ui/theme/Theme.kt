package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.data.AgeMode
import com.example.data.LocalLanguageCode

private val StudentLightColors = lightColorScheme(
    primary = TealPrimary,
    onPrimary = Color.White,
    primaryContainer = MintContainer,
    onPrimaryContainer = TealDeep,
    secondary = AmberGold,
    onSecondary = Color.White,
    secondaryContainer = AmberContainer,
    onSecondaryContainer = Color(0xFF4F2F00),
    background = StudentBgLight,
    onBackground = InkDark,
    surface = StudentSurfaceLight,
    onSurface = InkDark,
    surfaceVariant = Color(0xFFE5EEEC),
    onSurfaceVariant = InkMuted,
    error = ErrorRose
)

private val StudentDarkColors = darkColorScheme(
    primary = MintAccent,
    onPrimary = TealDeep,
    primaryContainer = TealPrimary,
    onPrimaryContainer = MintContainer,
    secondary = AmberGold,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF5A3706),
    onSecondaryContainer = AmberContainer,
    background = StudentBgDark,
    onBackground = Color(0xFFE6F0EF),
    surface = StudentSurfaceDark,
    onSurface = Color(0xFFE6F0EF),
    surfaceVariant = Color(0xFF1D3537),
    onSurfaceVariant = Color(0xFF9CB4B3),
    error = Color(0xFFFFB4AB)
)

private val KidsLightColors = lightColorScheme(
    primary = KidsCoral,
    onPrimary = Color.White,
    primaryContainer = KidsCoralContainer,
    onPrimaryContainer = Color(0xFF5D1910),
    secondary = KidsSky,
    onSecondary = Color.White,
    secondaryContainer = KidsSkyContainer,
    onSecondaryContainer = Color(0xFF0A3960),
    tertiary = KidsSun,
    background = KidsBgLight,
    onBackground = Color(0xFF2B1C16),
    surface = KidsSurfaceLight,
    onSurface = Color(0xFF2B1C16),
    surfaceVariant = Color(0xFFF7EBDD),
    onSurfaceVariant = Color(0xFF6B5347),
    error = ErrorRose
)

private val KidsDarkColors = darkColorScheme(
    primary = Color(0xFFFF9B8C),
    onPrimary = Color(0xFF5A160D),
    primaryContainer = KidsCoral,
    onPrimaryContainer = Color.White,
    secondary = Color(0xFF8CC8FF),
    onSecondary = Color(0xFF073155),
    secondaryContainer = KidsSky,
    onSecondaryContainer = Color.White,
    background = KidsBgDark,
    onBackground = Color(0xFFFCEFE7),
    surface = KidsSurfaceDark,
    onSurface = Color(0xFFFCEFE7),
    surfaceVariant = Color(0xFF3E2D25),
    onSurfaceVariant = Color(0xFFCDB4A8),
    error = Color(0xFFFFB4AB)
)

private val AdultLightColors = lightColorScheme(
    primary = AdultForest,
    onPrimary = Color.White,
    primaryContainer = AdultSageContainer,
    onPrimaryContainer = Color(0xFF103425),
    secondary = AdultSand,
    onSecondary = Color.White,
    secondaryContainer = AdultSandContainer,
    onSecondaryContainer = Color(0xFF452B0A),
    background = AdultBgLight,
    onBackground = Color(0xFF18221D),
    surface = AdultSurfaceLight,
    onSurface = Color(0xFF18221D),
    surfaceVariant = Color(0xFFE5EAE4),
    onSurfaceVariant = Color(0xFF4D5E54),
    error = ErrorRose
)

private val AdultDarkColors = darkColorScheme(
    primary = Color(0xFF8CD3B0),
    onPrimary = Color(0xFF0F3524),
    primaryContainer = AdultForest,
    onPrimaryContainer = AdultSageContainer,
    secondary = Color(0xFFE4BE84),
    onSecondary = Color(0xFF432A08),
    secondaryContainer = Color(0xFF5D3F12),
    onSecondaryContainer = AdultSandContainer,
    background = AdultBgDark,
    onBackground = Color(0xFFE4EDE7),
    surface = AdultSurfaceDark,
    onSurface = Color(0xFFE4EDE7),
    surfaceVariant = Color(0xFF28362F),
    onSurfaceVariant = Color(0xFFA0B4A8),
    error = Color(0xFFFFB4AB)
)

private fun omniShapes(ageMode: AgeMode): Shapes = when (ageMode) {
    AgeMode.KIDS -> Shapes(
        small = RoundedCornerShape(16.dp),
        medium = RoundedCornerShape(22.dp),
        large = RoundedCornerShape(28.dp)
    )
    AgeMode.STUDENT -> Shapes(
        small = RoundedCornerShape(12.dp),
        medium = RoundedCornerShape(18.dp),
        large = RoundedCornerShape(24.dp)
    )
    AgeMode.ADULT -> Shapes(
        small = RoundedCornerShape(14.dp),
        medium = RoundedCornerShape(20.dp),
        large = RoundedCornerShape(26.dp)
    )
}

@Composable
fun OmniLifeTheme(
    ageMode: AgeMode = AgeMode.STUDENT,
    languageCode: String = "ar",
    comfortText: Boolean = false,
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = when (ageMode) {
        AgeMode.KIDS -> if (darkTheme) KidsDarkColors else KidsLightColors
        AgeMode.STUDENT -> if (darkTheme) StudentDarkColors else StudentLightColors
        AgeMode.ADULT -> if (darkTheme) AdultDarkColors else AdultLightColors
    }
    val layoutDirection = if (languageCode == "ar") LayoutDirection.Rtl else LayoutDirection.Ltr

    CompositionLocalProvider(
        LocalLayoutDirection provides layoutDirection,
        LocalLanguageCode provides languageCode
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = buildOmniTypography(languageCode, comfortText),
            shapes = omniShapes(ageMode),
            content = content
        )
    }
}
