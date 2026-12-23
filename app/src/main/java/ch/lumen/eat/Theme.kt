package ch.lumen.eat

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val Yellow = Color(0xFFFFD60A)
val Ink = Color(0xFF16181C)
val Red = Color(0xFFD3131C)

private val Light = lightColorScheme(
    primary = Ink, onPrimary = Color.White, primaryContainer = Yellow, onPrimaryContainer = Ink,
    secondary = Ink, onSecondary = Color.White, secondaryContainer = Yellow, onSecondaryContainer = Ink,
    tertiary = Red, onTertiary = Color.White, error = Red, onError = Color.White, errorContainer = Red, onErrorContainer = Color.White,
    background = Color.White, onBackground = Ink, surface = Color.White, onSurface = Ink, onSurfaceVariant = Color(0xFF5C5B55),
    surfaceVariant = Color(0xFFEFEDE6), surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFF7F5EF),
    surfaceContainer = Color(0xFFF4F2EA), surfaceContainerHigh = Color(0xFFEFEDE6), surfaceContainerHighest = Color(0xFFE8E5DC),
    outline = Color(0xFF8B897F), outlineVariant = Color(0xFFD9D6CB), surfaceTint = Color.Transparent,
    inverseSurface = Color(0xFF30333A), inverseOnSurface = Color.White, inversePrimary = Yellow,
)
private val Dark = darkColorScheme(
    primary = Yellow, onPrimary = Ink, primaryContainer = Yellow, onPrimaryContainer = Ink,
    secondary = Yellow, onSecondary = Ink, secondaryContainer = Yellow, onSecondaryContainer = Ink,
    tertiary = Color(0xFFFF6B66), onTertiary = Ink, error = Color(0xFFFF6B66), onError = Ink, errorContainer = Red, onErrorContainer = Color.White,
    background = Color(0xFF111317), onBackground = Color(0xFFEDEBE7), surface = Color(0xFF111317), onSurface = Color(0xFFEDEBE7),
    onSurfaceVariant = Color(0xFFB5B3AB), surfaceVariant = Color(0xFF2A2C31), surfaceContainerLowest = Color(0xFF0C0E11),
    surfaceContainerLow = Color(0xFF181A1F), surfaceContainer = Color(0xFF1C1F24), surfaceContainerHigh = Color(0xFF25282E),
    surfaceContainerHighest = Color(0xFF30333A), outline = Color(0xFF8B897F), outlineVariant = Color(0xFF3C3F45), surfaceTint = Color.Transparent,
    inverseSurface = Color(0xFF30333A), inverseOnSurface = Color.White, inversePrimary = Yellow,
)

@OptIn(ExperimentalTextApi::class)
private fun flex(weight: Int, width: Float) = Font(
    R.font.roboto_flex, FontWeight(weight),
    variationSettings = FontVariation.Settings(FontVariation.weight(weight), FontVariation.width(width)),
)

/** Breite, kräftige Schrift für Titel und Zahlen, normale für Text. */
val Display = FontFamily(flex(800, 88f))
private val Body = FontFamily(flex(400, 100f), flex(500, 100f), flex(650, 100f))

private val Type = Typography().run {
    copy(
        headlineLarge = headlineLarge.copy(fontFamily = Display, fontWeight = FontWeight(800), lineHeight = 36.sp),
        headlineMedium = headlineMedium.copy(fontFamily = Display, fontWeight = FontWeight(800)),
        headlineSmall = headlineSmall.copy(fontFamily = Display, fontWeight = FontWeight(800)),
        titleLarge = titleLarge.copy(fontFamily = Display, fontWeight = FontWeight(800)),
        titleMedium = titleMedium.copy(fontFamily = Body, fontWeight = FontWeight(650), fontSize = 17.sp),
        titleSmall = titleSmall.copy(fontFamily = Body, fontWeight = FontWeight(650)),
        bodyLarge = bodyLarge.copy(fontFamily = Body),
        bodyMedium = bodyMedium.copy(fontFamily = Body),
        bodySmall = bodySmall.copy(fontFamily = Body, fontSize = 13.sp),
        labelLarge = labelLarge.copy(fontFamily = Body, fontWeight = FontWeight(650)),
        labelMedium = labelMedium.copy(fontFamily = Body, fontWeight = FontWeight(500), fontSize = 13.sp),
    )
}

@Composable
fun EatTheme(content: @Composable () -> Unit) = MaterialTheme(
    colorScheme = if (isSystemInDarkTheme()) Dark else Light,
    typography = Type,
    shapes = Shapes(
        small = RoundedCornerShape(12.dp), medium = RoundedCornerShape(18.dp),
        large = RoundedCornerShape(26.dp), extraLarge = RoundedCornerShape(32.dp),
    ),
    content = content,
)
