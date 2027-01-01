@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.aevonex.pursio.ui.components

import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aevonex.pursio.data.CategoryE
import com.aevonex.pursio.ui.theme.CardShape
import com.aevonex.pursio.ui.theme.PT
import com.aevonex.pursio.ui.theme.SmallShape

val categoryIconKeys = listOf("food", "coffee", "cart", "bus", "car", "bill", "home", "bag", "health", "fitness", "fun", "game", "music", "edu", "book", "work", "phone", "wifi", "travel", "gift", "pets", "kids", "savings", "cash", "heart", "other")

fun categoryIcon(key: String): ImageVector = when (key) {
    "food" -> Icons.Rounded.Restaurant; "cart" -> Icons.Rounded.ShoppingCart; "bus" -> Icons.Rounded.DirectionsBus
    "bill" -> Icons.Rounded.Receipt; "bag" -> Icons.Rounded.ShoppingBag; "health" -> Icons.Rounded.MedicalServices
    "fun" -> Icons.Rounded.Movie; "edu" -> Icons.Rounded.School; "cash" -> Icons.Rounded.Payments
    "home" -> Icons.Rounded.Home; "coffee" -> Icons.Rounded.LocalCafe; "gift" -> Icons.Rounded.CardGiftcard; "travel" -> Icons.Rounded.Flight
    "phone" -> Icons.Rounded.PhoneAndroid; "fitness" -> Icons.Rounded.FitnessCenter; "car" -> Icons.Rounded.DirectionsCar; "pets" -> Icons.Rounded.Pets
    "savings" -> Icons.Rounded.Savings; "kids" -> Icons.Rounded.ChildCare; "music" -> Icons.Rounded.MusicNote; "game" -> Icons.Rounded.SportsEsports
    "work" -> Icons.Rounded.Work; "book" -> Icons.Rounded.MenuBook; "wifi" -> Icons.Rounded.Wifi; "heart" -> Icons.Rounded.Favorite
    else -> Icons.Rounded.Category
}

/** Category colour from a hue: pale tint on light, deeper tint on dark. Identity colour, not data. */
fun hueColor(hue: Int, dark: Boolean): Color = Color.hsv(hue.toFloat(), if (dark) .45f else .35f, if (dark) .85f else .75f)

@Composable
fun CatBubble(cat: CategoryE?, size: Int = 44) {
    val t = PT.c
    val base = hueColor(cat?.hue ?: 0, t.dark)
    Box(Modifier.size(size.dp).clip12().background(base.copy(alpha = if (t.dark) .22f else .18f)), contentAlignment = Alignment.Center) {
        Icon(categoryIcon(cat?.icon ?: "other"), null, tint = if (t.dark) base else base.copy(alpha = 1f).darken(), modifier = Modifier.size((size * .5f).dp))
    }
}
private fun Color.darken() = Color(red * .55f, green * .55f, blue * .55f, alpha)
private fun Modifier.clip12() = this.clip(SmallShape)

/** Every screen's header is this tall and every heading is set the same, so moving between screens never shifts anything. */
val HeaderHeight = 64.dp

@Composable
fun HeaderTitle(text: String, modifier: Modifier = Modifier, brand: Boolean = false) {
    Text(text, color = PT.c.tx, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
        style = MaterialTheme.typography.headlineSmall.copy(fontSize = 24.sp, lineHeight = 32.sp, fontWeight = if (brand) FontWeight.ExtraBold else FontWeight.Bold, letterSpacing = if (brand) (-0.5).sp else 0.sp),
        modifier = modifier.semantics { heading() })
}

@Composable
fun ScreenScaffold(title: String, onBack: (() -> Unit)?, actions: @Composable RowScope.() -> Unit = {}, content: @Composable ColumnScope.() -> Unit) {
    val t = PT.c
    // Inside a sheet the screen behind keeps the status bar, and you close instead of going back.
    if (LocalInSheet.current) {
        Column(Modifier.fillMaxSize().background(t.bg)) {
            Row(Modifier.fillMaxWidth().height(56.dp).padding(start = 24.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                HeaderTitle(title, Modifier.weight(1f))
                actions()
                if (onBack != null) IconButton(onClick = onBack, Modifier.size(48.dp)) { Icon(Icons.Rounded.Close, "Close", tint = t.tx) }
            }
            content()
        }
        return
    }
    Column(Modifier.fillMaxSize().background(t.bg).statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().height(HeaderHeight).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (onBack != null) IconButton(onClick = onBack, Modifier.size(48.dp)) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = t.tx) }
            else Spacer(Modifier.width(16.dp))
            HeaderTitle(title, Modifier.weight(1f))
            actions()
        }
        content()
    }
}

@Composable
fun PCard(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, gap: androidx.compose.ui.unit.Dp = 0.dp, content: @Composable ColumnScope.() -> Unit) {
    val t = PT.c
    val m = modifier.fillMaxWidth().clip(CardShape).background(t.surf)
        .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
    Column(m.padding(16.dp), verticalArrangement = Arrangement.spacedBy(gap), content = content)
}

@Composable
fun SectionLabel(text: String) {
    Text(text, color = PT.c.mut, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp))
}

@Composable
fun Tag(text: String, icon: ImageVector? = null) {
    val t = PT.c
    Row(Modifier.clip(RoundedCornerShape(6.dp)).background(t.bg).padding(horizontal = 8.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) { Icon(icon, null, tint = t.mut, modifier = Modifier.size(12.dp)); Spacer(Modifier.width(4.dp)) }
        Text(text, color = t.mut, fontSize = 11.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun PrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val t = PT.c
    Button(onClick, modifier.heightIn(min = 56.dp).fillMaxWidth(), enabled = enabled, shape = PocketShape,
        colors = ButtonDefaults.buttonColors(containerColor = t.pri, contentColor = t.onPri, disabledContainerColor = t.line, disabledContentColor = t.mut)) {
        Text(text, style = MaterialTheme.typography.labelLarge, fontSize = 16.sp)
    }
}

@Composable
fun GhostButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val t = PT.c
    FilledTonalButton(onClick, modifier.heightIn(min = 48.dp), enabled = enabled, shape = SmallShape,
        colors = ButtonDefaults.filledTonalButtonColors(containerColor = t.pri.copy(alpha = .16f), contentColor = t.priText, disabledContainerColor = t.line.copy(alpha = .4f), disabledContentColor = t.mut)) { Text(text, style = MaterialTheme.typography.labelLarge) }
}

@Composable
fun TextAction(text: String, tint: Color? = null, onClick: () -> Unit) {
    // A real button: a soft tinted pill, so it reads as something to press. The outer box keeps the 48 dp touch target.
    val t = PT.c
    Box(Modifier.heightIn(min = 48.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onClick), contentAlignment = Alignment.Center) {
        Text(text, color = tint ?: t.priText, style = MaterialTheme.typography.labelLarge, maxLines = 1,
            modifier = Modifier.clip(CircleShape).background((tint ?: t.pri).copy(alpha = .12f)).heightIn(min = 36.dp).wrapContentHeight(Alignment.CenterVertically).padding(horizontal = 16.dp))
    }
}

@Composable
fun Field(value: String, onChange: (String) -> Unit, label: String, modifier: Modifier = Modifier, keyboard: androidx.compose.foundation.text.KeyboardOptions = androidx.compose.foundation.text.KeyboardOptions.Default, singleLine: Boolean = true, maxLines: Int = 1, supporting: String? = null, isError: Boolean = false, visual: Boolean = false, leading: ImageVector? = null, hint: String? = null, onDone: (() -> Unit)? = null) {
    val t = PT.c
    val focus = androidx.compose.ui.platform.LocalFocusManager.current
    // A single-line field scrolls sideways forever; a multi-line one wraps, grows to maxLines and
    // then scrolls inside itself. Callers that want the second ask for it, because most fields in
    // the app (an amount, a name) are genuinely one line and should stay that way.
    var focused by remember { mutableStateOf(false) }
    // Material hides a placeholder until the field is tapped, so an empty resting field carries its hint in the label.
    val resting = hint != null && value.isEmpty() && !focused
    OutlinedTextField(value, onChange, modifier.fillMaxWidth().onFocusChanged { focused = it.isFocused },
        label = { Text(if (resting) "$label \u00B7 $hint" else label, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) }, singleLine = singleLine,
        maxLines = if (singleLine) 1 else maxLines, shape = SmallShape,
        placeholder = hint?.let { { Text(it, color = t.mut) } },
        leadingIcon = leading?.let { ic -> { Icon(ic, null, tint = t.mut) } },
        keyboardActions = onDone?.let { done -> androidx.compose.foundation.text.KeyboardActions(onDone = { done(); focus.clearFocus() }) } ?: androidx.compose.foundation.text.KeyboardActions.Default,
        keyboardOptions = if (visual) keyboard.copy(keyboardType = androidx.compose.ui.text.input.KeyboardType.Password) else keyboard, isError = isError,
        visualTransformation = if (visual) androidx.compose.ui.text.input.PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
        supportingText = supporting?.let { { Text(it) } },
        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = t.pri, unfocusedBorderColor = t.line, focusedLabelColor = t.priText,
            unfocusedLabelColor = t.mut, focusedTextColor = t.tx, unfocusedTextColor = t.tx, cursorColor = t.pri, focusedContainerColor = t.surf, unfocusedContainerColor = t.surf))
}

/** The two lines of a settings row: a heavier title, and a second line large enough to read easily. */
@Composable
private fun RowText(title: String, sub: String?) {
    val t = PT.c
    Text(title, color = t.tx, style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp))
    if (sub != null) Text(sub, color = t.mut, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium), modifier = Modifier.padding(top = 2.dp))
}

@Composable
fun ToggleRow(title: String, sub: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    val t = PT.c
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(role = Role.Switch) { onChange(!checked) }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            RowText(title, sub)
        }
        Switch(checked, null, colors = SwitchDefaults.colors(checkedTrackColor = t.pri, checkedThumbColor = t.onPri, uncheckedTrackColor = t.line, uncheckedThumbColor = t.mut, uncheckedBorderColor = t.line))
    }
}

@Composable
fun NavRow(icon: ImageVector, title: String, sub: String? = null, onClick: () -> Unit) {
    val t = PT.c
    Row(Modifier.fillMaxWidth().heightIn(min = 60.dp).clickable(role = Role.Button, onClick = onClick).padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(40.dp).clip(SmallShape).background(t.bg), contentAlignment = Alignment.Center) { Icon(icon, null, tint = t.priText, modifier = Modifier.size(22.dp)) }
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            RowText(title, sub)
        }
        Icon(Icons.Rounded.ChevronRight, null, tint = t.mut)
    }
}

@Composable
fun EmptyState(title: String, body: String, action: String? = null, onAction: (() -> Unit)? = null) {
    val t = PT.c
    Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(title, color = t.tx, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(4.dp))
        Text(body, color = t.mut, style = MaterialTheme.typography.bodyMedium)
        if (action != null && onAction != null) { Spacer(Modifier.height(8.dp)); TextAction(action, onClick = onAction) }
    }
}

@Composable
fun Dot(color: Color, size: Int = 8) = Box(Modifier.size(size.dp).clip(CircleShape).background(color))

/** Selection chip in the theme's colours (replaces Material's default lavender). */
@Composable
fun Chip(selected: Boolean, onClick: () -> Unit, label: @Composable () -> Unit, modifier: Modifier = Modifier) {
    val t = PT.c
    FilterChip(selected, onClick, label, modifier, shape = SmallShape,
        colors = FilterChipDefaults.filterChipColors(
            containerColor = t.surf, labelColor = t.tx, selectedContainerColor = t.pri.copy(alpha = .2f), selectedLabelColor = t.priText),
        border = FilterChipDefaults.filterChipBorder(true, selected, borderColor = t.line, selectedBorderColor = t.pri))
}

/** A dropdown that shows one chosen option; options are (id, label). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Dropdown(label: String, options: List<Pair<String, String>>, selected: String?, onSelect: (String) -> Unit, modifier: Modifier = Modifier) {
    val t = PT.c
    var open by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(open, { open = it }, modifier) {
        OutlinedTextField(options.firstOrNull { it.first == selected }?.second ?: "", {}, Modifier.menuAnchor().fillMaxWidth(), readOnly = true,
            label = { Text(label) }, trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(open) }, shape = SmallShape, singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = t.pri, unfocusedBorderColor = t.line, focusedLabelColor = t.priText,
                unfocusedLabelColor = t.mut, focusedTextColor = t.tx, unfocusedTextColor = t.tx, focusedContainerColor = t.surf, unfocusedContainerColor = t.surf))
        ExposedDropdownMenu(open, { open = false }, Modifier.background(t.surf, SmallShape).padding(vertical = 4.dp), shape = SmallShape,
            containerColor = t.surf, tonalElevation = 0.dp, shadowElevation = 6.dp) {
            options.forEach { (id, l) ->
                val on = id == selected
                DropdownMenuItem({ Text(l, color = if (on) t.priText else t.tx, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal, style = MaterialTheme.typography.bodyLarge) },
                    { onSelect(id); open = false },
                    Modifier.padding(horizontal = 8.dp).heightIn(min = 48.dp).background(if (on) t.pri.copy(alpha = .14f) else Color.Transparent, RoundedCornerShape(12.dp)),
                    trailingIcon = if (on) ({ Icon(Icons.Rounded.Check, null, tint = t.priText) }) else null)
            }
        }
    }
}

/** Fixed header for the four tab screens: it stays put while the content below scrolls. */
@Composable
fun AppTopBar(title: String, big: Boolean, reviewCount: Int, onBell: () -> Unit, onSettings: () -> Unit, name: String = "", avatarVersion: Long = 0L, onProfile: () -> Unit = {}) {
    val t = PT.c
    Row(Modifier.fillMaxWidth().background(t.bg).statusBarsPadding().heightIn(min = HeaderHeight).padding(start = 24.dp, end = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        if (big) {
            // Home: the profile picture and greeting take the place of the app name, inside the same 64 dp bar.
            val hello = com.aevonex.pursio.engine.Greeting.of(java.time.LocalDateTime.now())
            Row(Modifier.weight(1f).heightIn(min = 48.dp).clip(SmallShape).clickable(role = Role.Button, onClick = onProfile)
                .semantics { contentDescription = "$hello, ${name.ifBlank { "User" }}. Open profile" }, verticalAlignment = Alignment.CenterVertically) {
                Avatar(name, avatarVersion, 40.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(hello, color = t.mut, style = MaterialTheme.typography.labelLarge.copy(fontSize = 15.sp), maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                    Text(name.ifBlank { "User" }, color = t.tx, style = MaterialTheme.typography.headlineMedium.copy(fontSize = 26.sp, lineHeight = 30.sp), maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                }
            }
        } else HeaderTitle(title, Modifier.weight(1f), brand = false)
        BarIcon(Icons.Rounded.Notifications, if (reviewCount > 0) "Notifications, $reviewCount to review" else "Notifications", onBell, badge = reviewCount > 0)
        Spacer(Modifier.width(8.dp))
        BarIcon(Icons.Rounded.Settings, "Settings", onSettings)
    }
}

@Composable
private fun BarIcon(icon: ImageVector, desc: String, onClick: () -> Unit, badge: Boolean = false) {
    val t = PT.c
    Box(Modifier.size(48.dp).clip(SmallShape).background(t.surf).clickable(role = Role.Button, onClick = onClick).semantics { contentDescription = desc }, contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = t.tx, modifier = Modifier.size(22.dp))
        if (badge) Box(Modifier.align(Alignment.TopEnd).padding(8.dp).size(9.dp).clip(CircleShape).background(t.acc))
    }
}

/** A filled button in the theme's quiet tint: visible, but second to the primary action. */
@Composable
fun TonalButton(text: String, icon: ImageVector?, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val t = PT.c
    Button(onClick, modifier.heightIn(min = 52.dp).fillMaxWidth(), enabled = enabled, shape = SmallShape,
        colors = ButtonDefaults.buttonColors(containerColor = t.pri.copy(alpha = .16f), contentColor = t.priText, disabledContainerColor = t.line, disabledContentColor = t.mut)) {
        if (icon != null) { Icon(icon, null, Modifier.size(20.dp)); Spacer(Modifier.width(8.dp)) }
        Text(text, style = MaterialTheme.typography.labelLarge, fontSize = 16.sp)
    }
}

/** Solid violet call to action for anything that opens the AI. */
@Composable
fun VioletButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Button(onClick, modifier.heightIn(min = 52.dp).fillMaxWidth(), shape = SmallShape,
        colors = ButtonDefaults.buttonColors(containerColor = com.aevonex.pursio.ui.theme.AiViolet, contentColor = Color.White)) {
        Icon(Icons.Rounded.AutoAwesome, null, Modifier.size(20.dp)); Spacer(Modifier.width(8.dp))
        Text(text, style = MaterialTheme.typography.labelLarge, fontSize = 16.sp)
    }
}

/** True while a screen is shown as a sheet over another one. */
val LocalInSheet = androidx.compose.runtime.compositionLocalOf { false }

/** The shape of the pouch's pockets: snug on top, round underneath. */
val PocketShape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 32.dp, bottomEnd = 32.dp)

/** The pouch-shaped tile at the top of a screen: the one number that screen is about. */
@Composable
fun HeroTile(label: String, value: String, under: String? = null, progress: Float? = null) {
    val t = PT.c
    val shape = PocketShape
    Column(
        Modifier.fillMaxWidth().clip(shape).background(t.pri)
            .drawBehind {
                val inset = 7.dp.toPx()
                drawRoundRect(t.onPri.copy(alpha = .4f), androidx.compose.ui.geometry.Offset(inset, inset),
                    androidx.compose.ui.geometry.Size(size.width - 2 * inset, size.height - 2 * inset),
                    androidx.compose.ui.geometry.CornerRadius(22.dp.toPx()),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(1.5.dp.toPx(), pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx()))))
            }
            .semantics(mergeDescendants = true) {}.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 24.dp),
    ) {
        Text(label, color = t.onPri, style = MaterialTheme.typography.labelLarge)
        Text(value, color = t.onPri, style = MaterialTheme.typography.headlineLarge, maxLines = 1)
        if (progress != null) {
            Box(Modifier.padding(vertical = 8.dp).fillMaxWidth().height(10.dp).clip(CircleShape).background(t.onPri.copy(alpha = .3f))) {
                Box(Modifier.fillMaxHeight().fillMaxWidth(progress.coerceIn(0f, 1f)).background(t.onPri))
            }
        }
        if (under != null) Text(under, color = t.onPri, style = MaterialTheme.typography.bodyMedium)
    }
}

private val coinColors = listOf(Color(0xFFFFD23F), Color(0xFF9DC3F5), Color(0xFFA8E0CF), Color(0xFFF4A9C0), Color(0xFFE9B7A0), Color(0xFFCBB7F5))

/** A round coin with the first letter of a name: the same colour for the same name. */
@Composable
fun LetterCoin(name: String) {
    Box(Modifier.size(40.dp).clip(CircleShape).background(coinColors[Math.floorMod(name.hashCode(), coinColors.size)]), contentAlignment = Alignment.Center) {
        Text(name.trim().take(1).uppercase(), color = Color(0xFF231710), style = MaterialTheme.typography.titleMedium)
    }
}

/** A screen's one main button, pinned under the thumb. */
@Composable
fun BottomAction(text: String, onClick: () -> Unit) {
    Box(Modifier.padding(horizontal = 16.dp, vertical = 8.dp).navigationBarsPadding()) { PrimaryButton(text, onClick) }
}

/** A short add or edit form in a sheet: title, fields, and one main button that stays under the thumb. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FormSheet(title: String, action: String, enabled: Boolean, onDismiss: () -> Unit, onSave: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val t = PT.c
    ModalBottomSheet(onDismiss, Modifier.statusBarsPadding(), sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = t.bg) {
        Column(Modifier.fillMaxWidth().imePadding()) {
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(title, color = t.tx, style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
                content()
            }
            Box(Modifier.padding(horizontal = 16.dp, vertical = 16.dp).navigationBarsPadding()) { PrimaryButton(action, onSave, enabled = enabled) }
        }
    }
}

/** A line that says what just happened, with the way back. */
@Composable
fun UndoBar(message: String, onUndo: () -> Unit, modifier: Modifier = Modifier) {
    val t = PT.c
    Row(
        modifier.statusBarsPadding().padding(12.dp).fillMaxWidth().clip(SmallShape).background(t.snackBg).heightIn(min = 52.dp).padding(start = 16.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(message, color = t.snackTx, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
        TextAction("Undo", t.snackTx, onUndo)
    }
}

/** Asked before anything is removed that cannot be typed back in a moment. */
@Composable
fun ConfirmDialog(title: String, text: String, action: String, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(onDismissRequest = onDismiss, title = { Text(title) }, text = { Text(text) },
        confirmButton = { TextButton({ onDismiss(); onConfirm() }) { Text(action) } },
        dismissButton = { TextButton(onDismiss) { Text("Cancel") } })
}
