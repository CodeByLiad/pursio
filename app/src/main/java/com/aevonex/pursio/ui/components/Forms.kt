@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.aevonex.pursio.ui.components

import androidx.compose.runtime.remember
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aevonex.pursio.data.CategoryE
import com.aevonex.pursio.ui.theme.CardShape
import com.aevonex.pursio.ui.theme.PT
import com.aevonex.pursio.ui.theme.neg
import com.aevonex.pursio.ui.theme.SmallShape

/** The number is the point of these forms, so it is set large and coloured by what it does to your money. */
@Composable
fun AmountHero(value: String, onChange: (String) -> Unit, currency: String, label: String, tint: Color, error: String? = null, modifier: Modifier = Modifier, autoFocus: Boolean = false) {
    val t = PT.c
    // A new entry starts with the keyboard up; the short wait lets the screen finish sliding in.
    val focus = remember { androidx.compose.ui.focus.FocusRequester() }
    if (autoFocus) androidx.compose.runtime.LaunchedEffect(Unit) { kotlinx.coroutines.delay(300); focus.requestFocus() }
    Column(modifier.fillMaxWidth().clip(CardShape).background(t.surf).padding(horizontal = 16.dp, vertical = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, color = t.mut, style = MaterialTheme.typography.labelLarge)
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.Center) {
            Text(currency, color = t.mut, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(end = 8.dp, bottom = 8.dp))
            BasicTextField(value, { v -> onChange(v.filter { c -> c.isDigit() || c == '.' || c == ',' }.take(14)) }, singleLine = true,
                textStyle = TextStyle(color = tint, fontSize = 48.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Start, letterSpacing = (-1).sp),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), cursorBrush = SolidColor(tint),
                modifier = Modifier.widthIn(min = 90.dp, max = 240.dp).focusRequester(focus).semantics { contentDescription = "$label in $currency" },
                decorationBox = { inner -> Box { if (value.isEmpty()) Text("0.00", color = t.line, fontSize = 48.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-1).sp); inner() } })
        }
        if (error != null) Text(error, color = t.warn, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp))
    }
}

/** Full-width pill selector. Options are (id, label). */
@Composable
fun SegPills(options: List<Pair<String, String>>, selected: String, modifier: Modifier = Modifier, onSelect: (String) -> Unit) {
    val t = PT.c
    Row(modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(t.surf).padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        options.forEach { (id, label) ->
            val on = id == selected
            // Money out is red and money in is green, wherever these two options appear.
            val fill = when (id) { "expense" -> t.neg; "income" -> t.ok; else -> t.pri }
            val ink = if (id == "expense" || id == "income") (if (t.dark) Color(0xFF0A0B10) else Color.White) else t.onPri
            Box(Modifier.weight(1f).heightIn(min = 44.dp).clip(RoundedCornerShape(14.dp)).background(if (on) fill else Color.Transparent)
                .clickable(role = Role.Tab) { onSelect(id) }.semantics { contentDescription = label + if (on) ", selected" else "" }, contentAlignment = Alignment.Center) {
                Text(label, color = if (on) ink else t.mut, style = MaterialTheme.typography.labelLarge, fontWeight = if (on) FontWeight.Bold else FontWeight.Medium)
            }
        }
    }
}

/** A titled card that groups related fields, with room to breathe. */
@Composable
fun FormCard(title: String? = null, content: @Composable ColumnScope.() -> Unit) {
    val t = PT.c
    Column(Modifier.fillMaxWidth().clip(CardShape).background(t.surf).padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        if (title != null) Text(title, color = t.mut, style = MaterialTheme.typography.labelLarge)
        content()
    }
}

/** Category picker as small pills that wrap, each a little icon and a name, with an optional "New" pill. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CategoryGrid(cats: List<CategoryE>, selected: String?, onSelect: (String?) -> Unit, onNew: (() -> Unit)?) {
    val t = PT.c
    val pill = RoundedCornerShape(50)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        cats.forEach { c ->
            val on = c.id == selected
            Row(Modifier.heightIn(min = 36.dp).clip(pill).background(if (on) t.pri.copy(alpha = .14f) else t.bg)
                .border(if (on) 2.dp else 1.dp, if (on) t.pri else t.line, pill)
                .clickable(role = Role.Button) { onSelect(if (on) null else c.id) }
                .semantics { contentDescription = c.name + if (on) ", selected" else "" }
                .padding(start = 8.dp, end = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                CatBubble(c, 22); Spacer(Modifier.width(8.dp))
                Text(c.name, color = if (on) t.priText else t.tx, fontSize = 14.sp, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium, maxLines = 1)
            }
        }
        if (onNew != null) Row(Modifier.heightIn(min = 36.dp).clip(pill).border(1.dp, t.line, pill).clickable(role = Role.Button, onClick = onNew)
            .semantics { contentDescription = "New category" }.padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Add, null, tint = t.priText, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(4.dp))
            Text("New", color = t.priText, fontSize = 14.sp, fontWeight = FontWeight.Medium)
        }
    }
}

/** Pick a day of the month (1 to 28) from a small calendar-like grid. */
@Composable
fun DayGrid(selected: Int?, onSelect: (Int) -> Unit) {
    val t = PT.c
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        (1..28).chunked(7).forEach { week ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                week.forEach { d ->
                    val on = d == selected
                    Box(Modifier.weight(1f).aspectRatio(1f).clip(CircleShape).background(if (on) t.pri else Color.Transparent)
                        .clickable(role = Role.Button) { onSelect(d) }.semantics { contentDescription = "Day $d" + if (on) ", selected" else "" }, contentAlignment = Alignment.Center) {
                        Text("$d", color = if (on) t.onPri else t.tx, fontSize = 14.sp, fontWeight = if (on) FontWeight.Bold else FontWeight.Normal)
                    }
                }
            }
        }
    }
}

/** A small icon in a tinted square, used to head rows and previews. */
@Composable
fun IconBadge(icon: ImageVector, tint: Color, size: Int = 40) {
    Box(Modifier.size(size.dp).clip(RoundedCornerShape(12.dp)).background(tint.copy(alpha = .16f)), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = tint, modifier = Modifier.size((size * .52f).dp))
    }
}

/** Pick an account: one chip per account, each showing what is in it, so you see what is left before you pay. */
@Composable
fun AccountChips(accts: List<com.aevonex.pursio.data.AccountE>, bal: Map<String, Long>, selected: String?, onSelect: (String) -> Unit) {
    val t = PT.c
    Row(Modifier.fillMaxWidth().horizontalScroll(androidx.compose.foundation.rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        accts.forEach { a ->
            val on = a.id == selected
            Column(Modifier.widthIn(min = 132.dp).clip(RoundedCornerShape(16.dp)).background(if (on) t.pri else t.surf2)
                .clickable(role = Role.RadioButton) { onSelect(a.id) }.semantics { contentDescription = a.name + if (on) ", selected" else "" }.padding(horizontal = 16.dp, vertical = 12.dp)) {
                Text(a.name, color = if (on) t.onPri else t.tx, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                Text(com.aevonex.pursio.core.Money.format(bal[a.id] ?: 0L, a.currency), color = if (on) t.onPri.copy(alpha = .85f) else t.mut, style = MaterialTheme.typography.bodySmall, maxLines = 1)
            }
        }
    }
}

/**
 * One date field for the whole app. It looks like a text field with a calendar icon; tapping it opens the calendar,
 * and OK fills the field and closes the calendar. [value] null shows [empty]; with [onClear] a small x clears it.
 */
@Composable
fun DateField(label: String, value: java.time.LocalDate?, onPick: (java.time.LocalDate) -> Unit, modifier: Modifier = Modifier, empty: String = "Choose a date", onClear: (() -> Unit)? = null) {
    val t = PT.c
    var open by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
    val today = java.time.LocalDate.now()
    val text = value?.let {
        val rel = when (it) { today -> "Today, "; today.minusDays(1) -> "Yesterday, "; today.plusDays(1) -> "Tomorrow, "; else -> "" }
        val yr = if (it.year == today.year) "" else " yyyy"
        rel + it.format(java.time.format.DateTimeFormatter.ofPattern((if (rel.isEmpty()) "EEE, d MMM" else "d MMM") + yr))
    } ?: ""
    Box(modifier.fillMaxWidth()) {
        androidx.compose.material3.OutlinedTextField(text, {}, Modifier.fillMaxWidth(), readOnly = true, singleLine = true, shape = SmallShape,
            label = { Text(if (value == null) empty else label) },
            placeholder = null,
            leadingIcon = { Icon(Icons.Rounded.CalendarMonth, null, tint = t.mut) },
            trailingIcon = if (value != null && onClear != null) ({ androidx.compose.material3.IconButton(onClear) { Icon(Icons.Rounded.Close, "Clear date", tint = t.mut) } }) else null,
            colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(focusedBorderColor = t.pri, unfocusedBorderColor = t.line, focusedLabelColor = t.priText,
                unfocusedLabelColor = t.mut, focusedTextColor = t.tx, unfocusedTextColor = t.tx, focusedContainerColor = t.surf, unfocusedContainerColor = t.surf))
        // The text field swallows taps, so a transparent layer on top opens the calendar. The clear button sits outside it.
        Box(Modifier.matchParentSize().padding(end = if (value != null && onClear != null) 56.dp else 0.dp).clickable(role = Role.Button, onClickLabel = "Choose a date") { open = true }
            .semantics { contentDescription = label + (value?.let { ", " + text } ?: ", not set") })
    }
    if (open) {
        val start = (value ?: today).atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli()
        val ds = androidx.compose.material3.rememberDatePickerState(initialSelectedDateMillis = start)
        androidx.compose.material3.DatePickerDialog({ open = false },
            confirmButton = { androidx.compose.material3.TextButton({
                ds.selectedDateMillis?.let { onPick(java.time.Instant.ofEpochMilli(it).atZone(java.time.ZoneOffset.UTC).toLocalDate()) }
                open = false
            }) { Text("OK") } },
            dismissButton = { androidx.compose.material3.TextButton({ open = false }) { Text("Cancel") } }) { androidx.compose.material3.DatePicker(ds) }
    }
}

/**
 * Categories you can type into. Typing narrows the list; a name that matches nothing can be added
 * on the spot with [onCreate], which returns the new category's id.
 */
@OptIn(ExperimentalLayoutApi::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun CategoryPicker(cats: List<CategoryE>, selected: String?, onSelect: (String?) -> Unit, onCreate: (String) -> String) {
    var query by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf("") }
    val q = query.trim()
    val exact = cats.firstOrNull { it.name.equals(q, true) }
    // With nothing typed, the chosen one leads and a handful follow, so the sheet stays short.
    val shown = if (q.isEmpty()) cats.sortedBy { it.id != selected }.take(8) else cats.filter { it.name.contains(q, true) }
    fun pick(id: String?) { onSelect(id); query = "" }
    // While typing, keep the suggestions above the keyboard and the Save button.
    val view = androidx.compose.runtime.remember { androidx.compose.foundation.relocation.BringIntoViewRequester() }
    androidx.compose.runtime.LaunchedEffect(q) { if (q.isNotEmpty()) view.bringIntoView() }
    Column(Modifier.bringIntoViewRequester(view), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Field(query, { query = it.take(20) }, "Category", hint = "type to find or add",
            keyboard = KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Done),
            // The keyboard's tick takes the match, or makes the category when nothing matches.
            onDone = { if (q.isNotEmpty()) { val hit = exact ?: shown.singleOrNull(); if (hit != null) pick(hit.id) else if (shown.isEmpty()) pick(onCreate(q)) } })
        CategoryGrid(shown, selected, ::pick, null)
        if (q.isNotEmpty() && exact == null) Chip(false, { pick(onCreate(q)) }, { Text("+ New \u201C$q\u201D") }, Modifier.heightIn(min = 48.dp))
        else if (q.isEmpty() && cats.size > shown.size) Text("Type to see the other ${cats.size - shown.size}", color = PT.c.mut, style = MaterialTheme.typography.bodySmall)
    }
}
