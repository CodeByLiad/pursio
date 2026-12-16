package com.jinatra.pursio.ui.theme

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
    val families = listOf("porcelain", "matcha", "lagoon")
    fun label(f: String) = f.replaceFirstChar { it.uppercase() }
    fun tokens(family: String, dark: Boolean): PTokens = if (dark) when (family) {
        "matcha" -> dark(0x6DB36A, 0xF2822E)
        "lagoon" -> dark(0x2FB3B5, 0xFF7F5F)
        else -> dark(0x6F86FF, 0xFF6B45)
    } else when (family) {
        "matcha" -> light(0xEFF3E4, 0xFBFCF6, 0x14201A, 0x5C665D, 0x2E6A39, 0x256A30, 0xF0701F, 0x256A30, 0xB4510F, 0xDDE3D0, 0x10231A)
        "lagoon" -> light(0xE4F3F2, 0xFFFFFF, 0x0A2224, 0x4F6769, 0x0B8A8F, 0x08696D, 0xFF7A59, 0x086B4C, 0xB4421F, 0xCBE3E1, 0x0A2A2C)
        else -> light(0xECEFF5, 0xFFFFFF, 0x14161F, 0x5B6275, 0x3452FF, 0x2A44E0, 0xFF5A36, 0x0A7650, 0xB43A1C, 0xD8DDEA, 0x14161F)
    }
}

val LocalTokens = staticCompositionLocalOf { Themes.tokens("porcelain", false) }
object PT { val c: PTokens @Composable get() = LocalTokens.current }

/** Sizes in the Material type scale, 11sp minimum. */
private val Type = Typography(
    displayLarge = TextStyle(fontSize = 64.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-2).sp, lineHeight = 66.sp),
    headlineMedium = TextStyle(fontSize = 24.sp, fontWeight = FontWeight.Bold, lineHeight = 30.sp),
    titleLarge = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.SemiBold, lineHeight = 26.sp),
    titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold, lineHeight = 22.sp),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 16.sp),
    labelLarge = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Medium),
    labelMedium = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium),
    labelSmall = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Medium),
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
    CompositionLocalProvider(LocalTokens provides t) {
        MaterialTheme(colorScheme = scheme, typography = Type, content = content)
    }
}

/** Money going out is always red, money coming in is always green ([PTokens.ok]), in every theme. */
val PTokens.neg: Color get() = if (dark) Color(0xFFFF6B6B) else Color(0xFFC62828)
