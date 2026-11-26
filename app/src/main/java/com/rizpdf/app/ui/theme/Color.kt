package com.rizpdf.app.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

val Teal10 = Color(0xFF002020)
val Teal20 = Color(0xFF003737)
val Teal30 = Color(0xFF004F50)
val Teal40 = Color(0xFF006769)
val Teal80 = Color(0xFF4DD9DC)
val Teal90 = Color(0xFF9FF0F3)
val Teal99 = Color(0xFFEFFDFD)

val TealContainer20 = Color(0xFF004F50)
val TealContainer90 = Color(0xFF9FF0F3)

val Secondary40 = Color(0xFF4A6364)
val Secondary80 = Color(0xFFB1CBCC)
val Secondary90 = Color(0xFFCCE8E9)
val SecondaryContainer20 = Color(0xFF334B4C)
val SecondaryContainer90 = Color(0xFFCCE8E9)

val Tertiary40 = Color(0xFF4B607C)
val Tertiary80 = Color(0xFFB3C8E8)
val Tertiary90 = Color(0xFFD0E4FF)
val TertiaryContainer20 = Color(0xFF334863)
val TertiaryContainer90 = Color(0xFFD0E4FF)

val Error40 = Color(0xFFBA1A1A)
val Error80 = Color(0xFFFFB4AB)
val Error90 = Color(0xFFFFDAD6)
val ErrorContainer10 = Color(0xFF410002)
val ErrorContainer90 = Color(0xFFFFDAD6)

val Neutral10 = Color(0xFF191C1C)
val Neutral20 = Color(0xFF2D3131)
val Neutral90 = Color(0xFFE0E3E3)
val Neutral95 = Color(0xFFEFF1F1)
val Neutral99 = Color(0xFFFAFDFD)
val NeutralVariant30 = Color(0xFF3F4949)
val NeutralVariant50 = Color(0xFF6F7979)
val NeutralVariant60 = Color(0xFF899393)
val NeutralVariant80 = Color(0xFFBEC8C9)
val NeutralVariant90 = Color(0xFFDAE4E5)

val LightColorScheme = lightColorScheme(
    primary = Teal40,
    onPrimary = Color.White,
    primaryContainer = TealContainer90,
    onPrimaryContainer = Teal10,
    secondary = Secondary40,
    onSecondary = Color.White,
    secondaryContainer = SecondaryContainer90,
    onSecondaryContainer = Color(0xFF051F20),
    tertiary = Tertiary40,
    onTertiary = Color.White,
    tertiaryContainer = TertiaryContainer90,
    onTertiaryContainer = Color(0xFF031C35),
    error = Error40,
    onError = Color.White,
    errorContainer = ErrorContainer90,
    onErrorContainer = ErrorContainer10,
    background = Neutral99,
    onBackground = Neutral10,
    surface = Neutral99,
    onSurface = Neutral10,
    surfaceVariant = NeutralVariant90,
    onSurfaceVariant = NeutralVariant30,
    outline = NeutralVariant50,
    outlineVariant = NeutralVariant80,
    inverseSurface = Neutral20,
    inverseOnSurface = Neutral95,
    inversePrimary = Teal80,
)

val DarkColorScheme = darkColorScheme(
    primary = Teal80,
    onPrimary = Teal20,
    primaryContainer = Teal30,
    onPrimaryContainer = Teal90,
    secondary = Secondary80,
    onSecondary = Color(0xFF1B3435),
    secondaryContainer = SecondaryContainer20,
    onSecondaryContainer = SecondaryContainer90,
    tertiary = Tertiary80,
    onTertiary = Color(0xFF1A324B),
    tertiaryContainer = TertiaryContainer20,
    onTertiaryContainer = TertiaryContainer90,
    error = Error80,
    onError = Color(0xFF690005),
    errorContainer = ErrorContainer10,
    onErrorContainer = Error90,
    background = Neutral10,
    onBackground = Neutral90,
    surface = Neutral10,
    onSurface = Neutral90,
    surfaceVariant = NeutralVariant30,
    onSurfaceVariant = NeutralVariant80,
    outline = NeutralVariant60,
    outlineVariant = NeutralVariant30,
    inverseSurface = Neutral90,
    inverseOnSurface = Neutral20,
    inversePrimary = Teal40,
)
