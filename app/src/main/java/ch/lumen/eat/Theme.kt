package ch.lumen.eat

import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.LocalActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

enum class Mode(val label: String) { DARK("Dunkel"), LIGHT("Hell"), SYSTEM("Wie System") }

val LocalPalette = compositionLocalOf { Palette(ACCENTS.keys.first(), true) }

private fun Palette.scheme(): ColorScheme {
    fun c(i: Int) = Color(i)
    val base = if (night) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = c(primary), onPrimary = c(onPrimary), primaryContainer = c(primaryC), onPrimaryContainer = c(onPrimaryC), inversePrimary = c(primary),
        secondary = c(primary), onSecondary = c(onPrimary), secondaryContainer = c(primaryC), onSecondaryContainer = c(onPrimaryC),
        tertiary = c(tertiary), onTertiary = c(onTertiary), tertiaryContainer = c(tertiaryC), onTertiaryContainer = c(onTertiaryC),
        background = c(bg), onBackground = c(text), surface = c(bg), onSurface = c(text), surfaceVariant = c(cardHi), onSurfaceVariant = c(textDim),
        surfaceTint = Color.Transparent, inverseSurface = c(cardHighest), inverseOnSurface = c(text),
        surfaceContainerLowest = c(bg), surfaceContainerLow = c(card), surfaceContainer = c(card),
        surfaceContainerHigh = c(cardHi), surfaceContainerHighest = c(cardHighest),
        outline = c(textFaint), outlineVariant = c(line),
    )
}

@OptIn(ExperimentalTextApi::class)
private fun flex(weight: Int, width: Float) = Font(
    R.font.roboto_flex, FontWeight(weight),
    variationSettings = FontVariation.Settings(FontVariation.weight(weight), FontVariation.width(width)),
)

/** Breite, kräftige Ziffern und Titel wie in Lumen Drive, normale Breite für Text. */
val Display = FontFamily(flex(700, 118f))
private val Title = FontFamily(flex(650, 108f))
private val Body = FontFamily(flex(400, 100f), flex(500, 100f), flex(600, 100f))

private val Type = Typography().run {
    val t = FontWeight(650)
    copy(
        headlineLarge = headlineLarge.copy(fontFamily = Title, fontWeight = t, fontSize = 30.sp, lineHeight = 36.sp),
        headlineMedium = headlineMedium.copy(fontFamily = Title, fontWeight = t, fontSize = 26.sp),
        headlineSmall = headlineSmall.copy(fontFamily = Title, fontWeight = t, fontSize = 22.sp),
        titleLarge = titleLarge.copy(fontFamily = Title, fontWeight = t, fontSize = 20.sp),
        titleMedium = titleMedium.copy(fontFamily = Body, fontWeight = FontWeight(600), fontSize = 17.sp),
        titleSmall = titleSmall.copy(fontFamily = Body, fontWeight = FontWeight(600)),
        bodyLarge = bodyLarge.copy(fontFamily = Body, letterSpacing = 0.sp),
        bodyMedium = bodyMedium.copy(fontFamily = Body, letterSpacing = 0.sp),
        bodySmall = bodySmall.copy(fontFamily = Body, fontSize = 13.sp, letterSpacing = 0.sp),
        labelLarge = labelLarge.copy(fontFamily = Body, fontWeight = FontWeight(600)),
        labelMedium = labelMedium.copy(fontFamily = Body, fontWeight = FontWeight(500), fontSize = 13.sp),
    )
}

@Composable
fun EatTheme(accent: Int, mode: Mode, content: @Composable () -> Unit) {
    val night = when (mode) { Mode.DARK -> true; Mode.LIGHT -> false; Mode.SYSTEM -> isSystemInDarkTheme() }
    val palette = remember(accent, night) { Palette(accent, night) }
    val activity = LocalActivity.current as? ComponentActivity
    SideEffect {
        val none = android.graphics.Color.TRANSPARENT
        val bars = if (night) SystemBarStyle.dark(none) else SystemBarStyle.light(none, none)
        activity?.enableEdgeToEdge(bars, bars)
    }
    androidx.compose.runtime.CompositionLocalProvider(LocalPalette provides palette) {
        MaterialTheme(
            colorScheme = remember(palette) { palette.scheme() },
            typography = Type,
            shapes = Shapes(
                small = RoundedCornerShape(12.dp), medium = RoundedCornerShape(18.dp),
                large = RoundedCornerShape(30.dp), extraLarge = RoundedCornerShape(32.dp),
            ),
            content = content,
        )
    }
}

/** Lumen-Logo „Lichtspalt“ im 184er-Raster; der Spalt trägt die Akzentfarbe. */
@Composable
fun Logo(modifier: Modifier) {
    val p = LocalPalette.current
    val tile = if (p.night) Color(0xFFEDEBE7) else Color(0xFF15181D)
    Canvas(modifier) {
        scale(size.width / 184f, size.height / 184f, Offset.Zero) {
            val full = Size(184f, 184f)
            clipPath(Path().apply { addRoundRect(RoundRect(Rect(Offset.Zero, full), CornerRadius(40f))) }) {
                drawRect(Color(p.seed), size = full)
                drawRect(tile, size = Size(107f, 184f))
                drawPath(Path().apply { moveTo(128f, 0f); lineTo(184f, 0f); lineTo(184f, 168f); lineTo(172.8f, 168f); close() }, tile)
            }
        }
    }
}
