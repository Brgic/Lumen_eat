package ch.lumen.eat

import kotlin.math.atan2
import kotlin.math.cbrt
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/** Vorschläge für die Akzentfarbe, dieselben wie in Lumen Drive. */
val ACCENTS = linkedMapOf(
    0xFF7CB342.toInt() to "Hellgrün", 0xFF43A047.toInt() to "Grün", 0xFF26A69A.toInt() to "Mint", 0xFF00897B.toInt() to "Petrol",
    0xFF4CC3E0.toInt() to "Lumen-Türkis", 0xFF1E88E5.toInt() to "Blau", 0xFF3F51B5.toInt() to "Indigo", 0xFF7E57C2.toInt() to "Violett",
    0xFFAB47BC.toInt() to "Lila", 0xFFEC407A.toInt() to "Pink", 0xFFE53935.toInt() to "Rot", 0xFFFF7043.toInt() to "Koralle",
    0xFFFB8C00.toInt() to "Orange", 0xFFF2A93B.toInt() to "Bernstein", 0xFFFDD835.toInt() to "Gelb", 0xFFC0CA33.toInt() to "Limette",
    0xFF8D6E63.toInt() to "Braun", 0xFF90A4AE.toInt() to "Schiefer",
)

/**
 * Farbsystem von Lumen Drive: aus einer Akzentfarbe wird die ganze Palette berechnet,
 * Primär, Tertiär (Farbton +60°) und leicht eingefärbte Flächen, für Nacht und Tag.
 */
class Palette(val seed: Int, val night: Boolean) {
    private val lch = lch(seed)
    private val h = lch[2]
    private val neutral = lch[1] < 10
    private val pc = if (neutral) 6.0 else max(32.0, min(lch[1], 64.0))
    private val tc = if (neutral) 8.0 else 26.0
    private val nc = if (neutral) 2.0 else 4.0
    private val nvc = if (neutral) 3.0 else 7.0

    private fun p(dark: Int, light: Int) = tone(h, pc, (if (night) dark else light).toDouble())
    private fun t(dark: Int, light: Int) = tone((h + 60) % 360, tc, (if (night) dark else light).toDouble())
    private fun n(dark: Int, light: Int) = tone(h, nc, (if (night) dark else light).toDouble())
    private fun v(dark: Int, light: Int) = tone(h, nvc, (if (night) dark else light).toDouble())

    val primary = p(80, 40)
    val onPrimary = p(20, 100)
    val primaryC = p(30, 90)
    val onPrimaryC = p(92, 12)
    val tertiary = t(82, 40)
    val onTertiary = t(20, 100)
    val tertiaryC = t(30, 90)
    val onTertiaryC = t(92, 12)
    val bg = n(5, 97)
    val card = n(11, 93)
    val cardHi = n(17, 89)
    val cardHighest = n(23, 85)
    val text = n(92, 10)
    val textDim = v(78, 30)
    val textFaint = v(58, 48)
    val line = n(24, 82)
}

/** Farbe mit Farbton h, Buntheit c und Helligkeit l; die Buntheit wird bis in den sRGB-Raum reduziert. */
fun tone(h: Double, c: Double, l: Double): Int {
    if (l >= 100) return -1
    val r = Math.toRadians(h)
    var cc = c
    while (cc >= 0) {
        lab(l, cc * cos(r), cc * sin(r))?.let { return it }
        cc -= 1
    }
    return lab(l, 0.0, 0.0) ?: -1
}

fun lch(argb: Int): DoubleArray {
    fun lin(s: Int) = ((argb shr s and 0xFF) / 255.0).let { if (it <= 0.04045) it / 12.92 else ((it + 0.055) / 1.055).pow(2.4) }
    fun f(t: Double) = if (t > 216.0 / 24389) cbrt(t) else (24389.0 / 27 * t + 16) / 116
    val r = lin(16)
    val g = lin(8)
    val b = lin(0)
    val fx = f((0.4124 * r + 0.3576 * g + 0.1805 * b) / 0.95047)
    val fy = f(0.2126 * r + 0.7152 * g + 0.0722 * b)
    val fz = f((0.0193 * r + 0.1192 * g + 0.9505 * b) / 1.08883)
    val a = 500 * (fx - fy)
    val bb = 200 * (fy - fz)
    return doubleArrayOf(116 * fy - 16, hypot(a, bb), (Math.toDegrees(atan2(bb, a)) + 360) % 360)
}

/** null = ausserhalb des Farbraums */
private fun lab(l: Double, a: Double, b: Double): Int? {
    fun inv(t: Double) = if (t * t * t > 216.0 / 24389) t * t * t else (116 * t - 16) / (24389.0 / 27)
    val fy = (l + 16) / 116
    val x = 0.95047 * inv(fy + a / 500)
    val y = inv(fy)
    val z = 1.08883 * inv(fy - b / 200)
    val rgb = doubleArrayOf(
        3.2406 * x - 1.5372 * y - 0.4986 * z,
        -0.9689 * x + 1.8758 * y + 0.0415 * z,
        0.0557 * x - 0.2040 * y + 1.0570 * z,
    )
    if (rgb.any { it < -0.0005 || it > 1.0005 }) return null
    return rgb.fold(0xFF) { acc, v ->
        val c = v.coerceIn(0.0, 1.0)
        val s = if (c <= 0.0031308) 12.92 * c else 1.055 * c.pow(1 / 2.4) - 0.055
        (acc shl 8) or Math.round(s * 255).toInt()
    }
}
