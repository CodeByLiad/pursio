package com.aevonex.pursio.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import com.aevonex.pursio.R
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.shape.RoundedCornerShape

/** Design tokens from DESIGN.md. Every light theme sits on the same warm beige, every dark theme on the same charcoal. */
@Immutable
data class PTokens(
    val dark: Boolean,
    val bg: Color, val surf: Color, val surf2: Color,
    val tx: Color, val mut: Color,
    val pri: Color, val priText: Color, val onPri: Color,
    val acc: Color, val accOn: Color,
    val ok: Color, val warn: Color, val line: Color,
    val navBg: Color, val snackBg: Color, val snackTx: Color,
    val k1: Color, val k2: Color, val k3: Color,
    /** The partner colour of the theme, on the four buttons under the circle on Home, and what is written on it. */
    val small: Color, val onSmall: Color,
)

val AiViolet = Color(0xFF7B5CFA)

private fun c(h: Long) = Color(0xFF000000 or h)

private const val PAMPAS = 0xF4F3EEL
private const val PAMPAS_LINE = 0xE4E0D4L

/** WCAG contrast between two solid colours, 1 to 21. */
fun contrast(a: Color, b: Color): Float {
    val x = a.luminance(); val y = b.luminance()
    return (maxOf(x, y) + .05f) / (minOf(x, y) + .05f)
}

/** [colour] moved towards [ink] only as far as it takes to be readable on both grounds. */
private fun readable(colour: Color, ink: Color, a: Color, b: Color): Color =
    (0..20).asSequence().map { lerp(colour, ink, it / 20f) }.firstOrNull { contrast(it, a) >= 4.5f && contrast(it, b) >= 4.5f } ?: ink

object Themes {
    private class Pair(val id: String, val label: String, val first: Long, val partner: Long)

    /** The owner's colour pairs. Graphite is the exception and is built on its own below. */
    private val pairs = listOf(
        Pair("royalblue", "Royal blue", 0x014BAA, 0xF8F3F0),
        Pair("candyred", "Candy red", 0xFF1744, 0xE8FFF5),
        Pair("orange", "Orange", 0xEC5E27, 0xFDFDF1),
        Pair("blaze", "Blaze orange", 0xFF6700, 0x070D0D),
        Pair("winered", "Wine red", 0x7F011F, 0xF5EBD0),
        Pair("cherry", "Cherry", 0x890149, 0xF3F3E7),
        Pair("plum", "Plum", 0x381932, 0xFFF3E6),
        Pair("indigo", "Midnight indigo", 0x282B4A, 0xEEEBDA),
        Pair("ultraviolet", "Ultra violet", 0x7F00FF, 0xEFFF00),
        Pair("cyan", "Cyan", 0x00E5FF, 0x111111),
        Pair("forest", "Forest", 0x064734, 0xE0FFC2),
        Pair("neonvenom", "Neon venom", 0x39FF14, 0x1A1A1A),
        Pair("lime", "Lime", 0xC6FF33, 0x000000),
        Pair("richblack", "Rich black", 0x010B13, 0xEBF1F5),
    )
    const val DEFAULT = "royalblue"
    val families = pairs.map { it.id } + "graphite"

    /** Names used before 0.9.0, each moved to its nearest relative. */
    private val old = mapOf(
        "porcelain" to DEFAULT, "red" to "candyred", "matcha" to "forest", "lagoon" to "forest",
        "honey" to "blaze", "purple" to "ultraviolet", "pink" to "cherry", "cocoa" to "orange",
    )
    fun known(f: String) = if (f in families) f else old[f] ?: DEFAULT
    fun label(f: String) = known(f).let { id -> pairs.firstOrNull { it.id == id }?.label ?: "Graphite" }

    fun tokens(family: String, dark: Boolean): PTokens {
        val pair = pairs.firstOrNull { it.id == known(family) } ?: return graphite(dark)
        val bg = if (dark) c(0x121214) else c(PAMPAS)
        val surf = if (dark) c(0x1B1B1E) else Color.White
        val ink = if (dark) c(0xF2F2F3) else c(0x14161F)
        val a = c(pair.first); val b = c(pair.partner)
        // The big button takes the first colour, unless it would vanish into the background; then the two swap.
        val big = if (contrast(a, bg) >= 2f) a else b
        val small = if (big == a) b else a
        val strong = if (contrast(a, bg) >= contrast(b, bg)) a else b
        val acc = if (contrast(small, surf) >= 2f) small else ink
        return base(dark).copy(
            tx = if (contrast(strong, bg) >= 7f) strong else ink,
            pri = big, priText = readable(strong, ink, bg, surf), onPri = small,
            acc = acc, accOn = if (contrast(acc, Color.White) >= 3f) Color.White else c(0x121214),
            snackBg = small, snackTx = big, small = small, onSmall = big,
        )
    }

    private fun base(dark: Boolean) = if (dark) PTokens(
        true, c(0x121214), c(0x1B1B1E), c(0x26262A), c(0xF2F2F3), c(0x8F8F97),
        c(0xE6E6E8), c(0xE6E6E8), c(0x0A0B10), c(0xFF6B45), c(0x1A0A00),
        c(0x4FD0A0), c(0xF5A070), c(0x2E2E33), c(0x26262A), c(0x26262A), c(0xF2F2F3),
        c(0xF59560), c(0x4FD0A0), c(0xB592E8), c(0x1B1B1E), c(0xF2F2F3),
    ) else PTokens(
        false, c(PAMPAS), Color.White, c(PAMPAS), c(0x141414), c(0x5E5E62),
        c(0x1F1F23), c(0x1F1F23), Color.White, c(0xFF4D2E), Color.White,
        c(0x1E7A46), c(0x9A3B0F), c(PAMPAS_LINE), Color.White, c(0x141414), Color.White,
        c(0xE0552B), c(0x2E9E6E), c(0x7A55C7), Color.White, c(0x141414),
    )

    /** Near-black with a red-orange accent, as it has always been. */
    private fun graphite(dark: Boolean) = base(dark)
}

val LocalTokens = staticCompositionLocalOf { Themes.tokens(Themes.DEFAULT, false) }
object PT { val c: PTokens @Composable get() = LocalTokens.current }

/** Roundo, under the SIL Open Font License (assets/licenses). Signs it does not have, such as ৳, come from the phone's own font. */
private val Roundo = FontFamily(
    Font(R.font.roundo_regular, FontWeight.Normal), Font(R.font.roundo_medium, FontWeight.Medium),
    Font(R.font.roundo_semibold, FontWeight.SemiBold), Font(R.font.roundo_bold, FontWeight.Bold),
)

private fun Typography.inFont(f: FontFamily) = copy(
    displayLarge = displayLarge.copy(fontFamily = f), displayMedium = displayMedium.copy(fontFamily = f), displaySmall = displaySmall.copy(fontFamily = f),
    headlineLarge = headlineLarge.copy(fontFamily = f), headlineMedium = headlineMedium.copy(fontFamily = f), headlineSmall = headlineSmall.copy(fontFamily = f),
    titleLarge = titleLarge.copy(fontFamily = f), titleMedium = titleMedium.copy(fontFamily = f), titleSmall = titleSmall.copy(fontFamily = f),
    bodyLarge = bodyLarge.copy(fontFamily = f), bodyMedium = bodyMedium.copy(fontFamily = f), bodySmall = bodySmall.copy(fontFamily = f),
    labelLarge = labelLarge.copy(fontFamily = f), labelMedium = labelMedium.copy(fontFamily = f), labelSmall = labelSmall.copy(fontFamily = f),
)

/** Sizes in the Material type scale, 11sp minimum. */
private val Type = Typography(
    displayLarge = TextStyle(fontSize = 64.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-2).sp, lineHeight = 66.sp),
    displayMedium = TextStyle(fontSize = 48.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-1).sp, lineHeight = 56.sp),
    headlineLarge = TextStyle(fontSize = 32.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 40.sp),
    headlineMedium = TextStyle(fontSize = 24.sp, fontWeight = FontWeight.Bold, lineHeight = 32.sp),
    titleLarge = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.SemiBold, lineHeight = 28.sp),
    titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold, lineHeight = 24.sp),
    titleSmall = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold, lineHeight = 20.sp),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 16.sp),
    labelLarge = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Medium, lineHeight = 20.sp),
    labelMedium = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium, lineHeight = 16.sp),
    labelSmall = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Medium, lineHeight = 16.sp),
)

val CardShape = RoundedCornerShape(16.dp)
val SmallShape = RoundedCornerShape(16.dp)

@Composable
fun PursioTheme(family: String, mode: String, content: @Composable () -> Unit) {
    val dark = when (mode) { "dark" -> true; "light" -> false; else -> isSystemInDarkTheme() }
    val t = remember(family, dark) { Themes.tokens(family, dark) }
    val scheme = if (dark) darkColorScheme(
        primary = t.pri, onPrimary = t.onPri, secondary = t.acc, onSecondary = t.accOn, background = t.bg, onBackground = t.tx,
        surface = t.surf, onSurface = t.tx, surfaceVariant = t.surf2, onSurfaceVariant = t.mut, outline = t.line, error = t.warn,
        surfaceContainer = t.surf, surfaceContainerHigh = t.surf2, surfaceContainerHighest = t.surf2,
    ) else lightColorScheme(
        primary = t.priText, onPrimary = t.onPri, secondary = t.acc, onSecondary = t.accOn, background = t.bg, onBackground = t.tx,
        surface = t.surf, onSurface = t.tx, surfaceVariant = t.surf, onSurfaceVariant = t.mut, outline = t.line, error = t.warn,
        surfaceContainer = t.surf, surfaceContainerHigh = t.surf, surfaceContainerHighest = t.surf,
    )
    val view = androidx.compose.ui.platform.LocalView.current
    if (!view.isInEditMode) androidx.compose.runtime.SideEffect {
        // The status bar follows the app's own theme, not the phone's: light icons on a dark app, dark icons on a light one.
        val w = (view.context as? android.app.Activity)?.window
        if (w != null) androidx.core.view.WindowCompat.getInsetsController(w, view).apply { isAppearanceLightStatusBars = !dark; isAppearanceLightNavigationBars = !dark }
    }
    CompositionLocalProvider(LocalTokens provides t) {
        MaterialTheme(colorScheme = scheme, typography = Type.inFont(Roundo), content = content)
    }
}

/** Money going out is always red, money coming in is always green ([PTokens.ok]), in every theme. */
val PTokens.neg: Color get() = if (dark) Color(0xFFFF6B6B) else Color(0xFFC62828)
