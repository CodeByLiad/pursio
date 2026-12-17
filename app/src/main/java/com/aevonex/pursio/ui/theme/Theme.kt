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

/** Design tokens from DESIGN.md. Six themes: three light, and a dark counterpart that shares a charcoal base. */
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

object Themes {
    val families = listOf("porcelain", "matcha", "lagoon", "orange", "red", "purple", "pink")
    fun label(f: String) = f.replaceFirstChar { it.uppercase() }
    fun tokens(family: String, dark: Boolean): PTokens = if (dark) when (family) {
        "matcha" -> dark(0x6DB36A, 0xF2822E)
        "lagoon" -> dark(0x2FB3B5, 0xFF7F5F)
        "orange" -> dark(0xF59A4D, 0xF2822E)
        "red" -> dark(0xF0626C, 0xE5384A)
        "purple" -> dark(0xA98BFF, 0x8F6BF5)
        "pink" -> dark(0xF27AAE, 0xE8508F)
        else -> dark(0x6F86FF, 0xFF6B45)
    } else when (family) {
        "matcha" -> light(0xEFF3E4, 0xFBFCF6, 0x14201A, 0x5C665D, 0x2E6A39, 0x256A30, 0xF0701F, 0x256A30, 0xB4510F, 0xDDE3D0, 0x10231A)
        "orange" -> light(0xFBF0E6, 0xFFFFFF, 0x231710, 0x6E5A4C, 0xD4580A, 0xB04607, 0xE8590C, 0x1E7A46, 0x9A3B0F, 0xEBD9C9, 0x2A1A10)
        "red" -> light(0xFBEEEE, 0xFFFFFF, 0x2A1214, 0x6E5557, 0xC62A33, 0xB3202A, 0xE5384A, 0x1E7A46, 0x8F2A1A, 0xEBD3D4, 0x2A1214)
        "purple" -> light(0xF3EFFA, 0xFFFFFF, 0x1D1530, 0x625A78, 0x6B46D6, 0x5A36BD, 0x7C4DE8, 0x1E7A46, 0x9A3B0F, 0xDDD5EE, 0x1D1530)
        "pink" -> light(0xFCEFF4, 0xFFFFFF, 0x2B1220, 0x735563, 0xD6336F, 0xB8235A, 0xE83E86, 0x1E7A46, 0x9A3B0F, 0xEDD3DF, 0x2B1220)
        "lagoon" -> light(0xE4F3F2, 0xFFFFFF, 0x0A2224, 0x4F6769, 0x0B8A8F, 0x08696D, 0xFF7A59, 0x086B4C, 0xB4421F, 0xCBE3E1, 0x0A2A2C)
        else -> light(0xECEFF5, 0xFFFFFF, 0x14161F, 0x5B6275, 0x3452FF, 0x2A44E0, 0xFF5A36, 0x0A7650, 0xB43A1C, 0xD8DDEA, 0x14161F)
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
