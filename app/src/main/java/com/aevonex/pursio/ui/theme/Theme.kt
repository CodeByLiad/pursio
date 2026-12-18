package com.aevonex.pursio.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.shape.RoundedCornerShape

/** Design tokens from DESIGN.md. Ten themes, each with a light version on one shared beige and a dark version on one shared charcoal. */
@Immutable
class PTokens(
    val dark: Boolean,
    val bg: Color, val surf: Color, val surf2: Color,
    val tx: Color, val mut: Color,
    val pri: Color, val priText: Color, val onPri: Color,
    val acc: Color, val accOn: Color,
    val ok: Color, val warn: Color, val line: Color,
    val navBg: Color, val snackBg: Color, val snackTx: Color,
    val k1: Color, val k2: Color, val k3: Color,
)

val AiViolet = Color(0xFF7B5CFA)

private fun c(h: Long) = Color(0xFF000000 or h)

private fun light(bg: Long, surf: Long, tx: Long, mut: Long, pri: Long, priText: Long, acc: Long, ok: Long, warn: Long, line: Long, snack: Long) = PTokens(
    false, c(bg), c(surf), c(bg), c(tx), c(mut), c(pri), c(priText), Color.White, c(acc), Color.White,
    c(ok), c(warn), c(line), Color.White, c(snack), Color.White, c(0xE0552B), c(0x2E9E6E), c(0x7A55C7),
)

private fun dark(pri: Long, acc: Long) = PTokens(
    true, c(0x121214), c(0x1B1B1E), c(0x26262A), c(0xF2F2F3), c(0x8F8F97),
    c(pri), c(pri), c(0x0A0B10), c(acc), c(0x1A0A00),
    c(0x4FD0A0), c(0xF5A070), c(0x2E2E33), c(0x26262A), c(0x26262A), c(0xF2F2F3),
    c(0xF59560), c(0x4FD0A0), c(0xB592E8),
)

/** Every light theme sits on the same warm beige (Pampas), exactly as every dark theme sits on the same charcoal.
 *  A theme only changes its main colour, accent and the small tints that follow them. */
private const val PAMPAS = 0xF4F3EEL
private const val PAMPAS_LINE = 0xE4E0D4L

object Themes {
    val families = listOf("porcelain", "matcha", "lagoon", "orange", "red", "purple", "pink", "honey", "graphite", "cocoa")
    fun label(f: String) = when (f) {
        "orange" -> "Saffron"; "red" -> "Cinnabar"; "purple" -> "Wisteria"; "pink" -> "Blush"
        else -> f.replaceFirstChar { it.uppercase() }
    }
    fun tokens(family: String, dark: Boolean): PTokens = if (dark) when (family) {
        "matcha" -> dark(0x6DB36A, 0xF2822E)
        "lagoon" -> dark(0x2FB3B5, 0xFF7F5F)
        "orange" -> dark(0xF59A4D, 0xF2822E)
        "red" -> dark(0xFF6B5E, 0xFF9A1F)
        "purple" -> dark(0xA98BFF, 0x8F6BF5)
        "pink" -> dark(0xFF5FA2, 0xB27CF0)
        "honey" -> dark(0xE8B52E, 0xF07A3A)
        "graphite" -> dark(0xE6E6E8, 0xFF6B45)
        "cocoa" -> dark(0xD29A6C, 0xE8604C)
        else -> dark(0x6F86FF, 0xFF6B45)
    } else when (family) {
        "matcha" -> light(PAMPAS,  0xFFFFFFL, 0x14201AL, 0x5C665DL, 0x2E6A39L, 0x256A30L, 0xF0701FL, 0x256A30L, 0xB4510FL, PAMPAS_LINE, 0x10231AL)
        "orange" -> light(PAMPAS,  0xFFFFFFL, 0x231710L, 0x6E5A4CL, 0xD4580AL, 0xB04607L, 0xE8590CL, 0x1E7A46L, 0x9A3B0FL, PAMPAS_LINE, 0x2A1A10L)
        "red" -> light(PAMPAS,  0xFFFFFFL, 0x2A0C0EL, 0x734547L, 0xC4121FL, 0xA8101BL, 0xFF8A00L, 0x1E7A46L, 0x8F2A1AL, PAMPAS_LINE, 0x2A0C0EL)
        "purple" -> light(PAMPAS,  0xFFFFFFL, 0x1D1530L, 0x625A78L, 0x6B46D6L, 0x5A36BDL, 0x7C4DE8L, 0x1E7A46L, 0x9A3B0FL, PAMPAS_LINE, 0x1D1530L)
        "pink" -> light(PAMPAS,  0xFFFFFFL, 0x2B0F1EL, 0x7A4C62L, 0xE0116BL, 0xB8104FL, 0x7B2CBFL, 0x1E7A46L, 0x9A3B0FL, PAMPAS_LINE, 0x2B0F1EL)
        "lagoon" -> light(PAMPAS,  0xFFFFFFL, 0x0A2224L, 0x4F6769L, 0x0B8A8FL, 0x08696DL, 0xFF7A59L, 0x086B4CL, 0xB4421FL, PAMPAS_LINE, 0x0A2A2CL)
        "honey" -> light(PAMPAS,  0xFFFFFFL, 0x2A2008L, 0x6F6030L, 0xB07A00L, 0x8A5F00L, 0xE2531FL, 0x1E7A46L, 0x9A3B0FL, PAMPAS_LINE, 0x2A2008L)
        "graphite" -> light(PAMPAS,  0xFFFFFFL, 0x141414L, 0x5E5E62L, 0x1F1F23L, 0x1F1F23L, 0xFF4D2EL, 0x1E7A46L, 0x9A3B0FL, PAMPAS_LINE, 0x141414L)
        "cocoa" -> light(PAMPAS,  0xFFFFFFL, 0x2A1A12L, 0x755F52L, 0x7A4B2AL, 0x6A3F22L, 0xC0392BL, 0x1E7A46L, 0x9A3B0FL, PAMPAS_LINE, 0x2A1A12L)
        else -> light(PAMPAS,  0xFFFFFFL, 0x14161FL, 0x5B6275L, 0x3452FFL, 0x2A44E0L, 0xFF5A36L, 0x0A7650L, 0xB43A1CL, PAMPAS_LINE, 0x14161FL)
    }
}

val LocalTokens = staticCompositionLocalOf { Themes.tokens("porcelain", false) }
object PT { val c: PTokens @Composable get() = LocalTokens.current }

/** Sizes in the Material type scale, 11sp minimum. */
private val Type = Typography(
    displayLarge = TextStyle(fontSize = 64.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-2).sp, lineHeight = 66.sp),
    headlineMedium = TextStyle(fontSize = 24.sp, fontWeight = FontWeight.Bold, lineHeight = 32.sp),
    titleLarge = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.SemiBold, lineHeight = 28.sp),
    titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold, lineHeight = 24.sp),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 16.sp),
    labelLarge = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Medium, lineHeight = 20.sp),
    labelMedium = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium, lineHeight = 16.sp),
    labelSmall = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Medium, lineHeight = 16.sp),
)

val CardShape = RoundedCornerShape(20.dp)
val SmallShape = RoundedCornerShape(14.dp)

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
        MaterialTheme(colorScheme = scheme, typography = Type, content = content)
    }
}

/** Money going out is always red, money coming in is always green ([PTokens.ok]), in every theme. */
val PTokens.neg: Color get() = if (dark) Color(0xFFFF6B6B) else Color(0xFFC62828)
