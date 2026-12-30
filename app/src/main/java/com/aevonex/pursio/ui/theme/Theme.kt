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

private fun light(tx: Long, mut: Long, pri: Long, priText: Long, acc: Long, snack: Long, onPri: Long = 0xFFFFFF) = PTokens(
    false, c(PAMPAS), Color.White, c(PAMPAS), c(tx), c(mut), c(pri), c(priText), c(onPri), c(acc), c(onPri),
    c(0x1E7A46), c(0x9A3B0F), c(PAMPAS_LINE), Color.White, c(snack), Color.White, c(0xE0552B), c(0x2E9E6E), c(0x7A55C7),
)

private fun dark(pri: Long, acc: Long = pri) = PTokens(
    true, c(0x121214), c(0x1B1B1E), c(0x26262A), c(0xF2F2F3), c(0x8F8F97),
    c(pri), c(pri), c(0x0A0B10), c(acc), c(0x1A0A00),
    c(0x4FD0A0), c(0xF5A070), c(0x2E2E33), c(0x26262A), c(0x26262A), c(0xF2F2F3),
    c(0xF59560), c(0x4FD0A0), c(0xB592E8),
)

/** Every light theme sits on the same warm beige (Pampas), exactly as every dark theme sits on the same charcoal.
 *  The colour themes are all built like the orange one: one vivid colour for buttons, highlights and the pouch,
 *  with the text and snackbar tinted towards it. Graphite is the exception: near-black with a red-orange accent. */
private const val PAMPAS = 0xF4F3EEL
private const val PAMPAS_LINE = 0xE4E0D4L

object Themes {
    val families = listOf("orange", "red", "porcelain", "matcha", "honey", "purple", "pink", "cyan", "lagoon", "graphite")
    /** The ids are what is stored on the phone, so older ones keep their names; only the labels are new. */
    fun label(f: String) = when (known(f)) {
        "porcelain" -> "Blue"; "matcha" -> "Green"; "honey" -> "Yellow"; "lagoon" -> "Ocean green"
        else -> known(f).replaceFirstChar { it.uppercase() }
    }
    /** A theme that no longer exists becomes its nearest relative. */
    fun known(f: String) = if (f == "cocoa") "orange" else if (f in families) f else "porcelain"
    fun tokens(family: String, dark: Boolean): PTokens = if (dark) when (known(family)) {
        "orange" -> dark(0xF59A4D)
        "red" -> dark(0xFF6F66)
        "matcha" -> dark(0x5FCB74)
        "honey" -> dark(0xF5C542)
        "purple" -> dark(0xA98BFF)
        "pink" -> dark(0xFF6FAE)
        "cyan" -> dark(0x3CC8E8)
        "lagoon" -> dark(0x2FC9A0)
        "graphite" -> dark(0xE6E6E8, 0xFF6B45)
        else -> dark(0x7E9BFF)
    } else when (known(family)) {
        "orange" -> light(0x231710, 0x6E5A4C, 0xD4580A, 0xB04607, 0xE8590C, 0x2A1A10)
        "red" -> light(0x2A0F0F, 0x70494A, 0xD32F2F, 0xB02424, 0xE03A3A, 0x2A1010)
        "matcha" -> light(0x10231A, 0x506356, 0x22863A, 0x1B6E30, 0x279643, 0x10231A)
        "honey" -> light(0x261D05, 0x6B5C2E, 0xF2B705, 0x856200, 0xF2B705, 0x261D05, onPri = 0x231A00)
        "purple" -> light(0x1D1530, 0x625A78, 0x7441E0, 0x5F31C2, 0x8350EE, 0x1D1530)
        "pink" -> light(0x2B0F1E, 0x7A4C62, 0xD6246E, 0xB3185A, 0xE4357D, 0x2B0F1E)
        "cyan" -> light(0x07222A, 0x49666E, 0x067A99, 0x05647E, 0x0889AC, 0x07222A)
        "lagoon" -> light(0x08231D, 0x48665E, 0x087F66, 0x066852, 0x0A9175, 0x08231D)
        "graphite" -> light(0x141414, 0x5E5E62, 0x1F1F23, 0x1F1F23, 0xFF4D2E, 0x141414)
        else -> light(0x14161F, 0x5B6275, 0x2F5BE8, 0x2448C4, 0x3D6AF5, 0x14161F)
    }
}

val LocalTokens = staticCompositionLocalOf { Themes.tokens("porcelain", false) }
object PT { val c: PTokens @Composable get() = LocalTokens.current }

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
        MaterialTheme(colorScheme = scheme, typography = Type, content = content)
    }
}

/** Money going out is always red, money coming in is always green ([PTokens.ok]), in every theme. */
val PTokens.neg: Color get() = if (dark) Color(0xFFFF6B6B) else Color(0xFFC62828)
