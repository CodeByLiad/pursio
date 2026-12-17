@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.aevonex.pursio.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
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
fun AmountHero(value: String, onChange: (String) -> Unit, currency: String, label: String, tint: Color, error: String? = null, modifier: Modifier = Modifier) {
    val t = PT.c
    Column(modifier.fillMaxWidth().clip(CardShape).background(t.surf).padding(horizontal = 20.dp, vertical = 18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, color = t.mut, style = MaterialTheme.typography.labelLarge)
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.Center) {
            Text(currency, color = t.mut, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(end = 8.dp, bottom = 10.dp))
            BasicTextField(value, { v -> onChange(v.filter { c -> c.isDigit() || c == '.' || c == ',' }.take(14)) }, singleLine = true,
                textStyle = TextStyle(color = tint, fontSize = 48.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Start, letterSpacing = (-1).sp),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), cursorBrush = SolidColor(tint),
                modifier = Modifier.widthIn(min = 90.dp, max = 240.dp).semantics { contentDescription = "$label in $currency" },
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
    Column(Modifier.fillMaxWidth().clip(CardShape).background(t.surf).padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        if (title != null) Text(title, color = t.mut, style = MaterialTheme.typography.labelLarge)
        content()
    }
}

/** Category picker as a grid of icon tiles, four to a row, with an optional "New" tile. */
@Composable
fun CategoryGrid(cats: List<CategoryE>, selected: String?, onSelect: (String?) -> Unit, onNew: (() -> Unit)?) {
    val t = PT.c
    val tiles: List<CategoryE?> = cats + if (onNew != null) listOf(null) else emptyList()
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        tiles.chunked(4).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { c ->
                    val on = c != null && c.id == selected
                    Column(Modifier.weight(1f).clip(SmallShape).background(if (on) t.pri.copy(alpha = .14f) else t.bg)
                        .border(if (on) 2.dp else 1.dp, if (on) t.pri else t.line, SmallShape)
                        .clickable(role = Role.Button) { if (c == null) onNew?.invoke() else onSelect(if (on) null else c.id) }
                        .semantics { contentDescription = (c?.name ?: "New category") + if (on) ", selected" else "" }
                        .padding(vertical = 10.dp, horizontal = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        if (c == null) Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(t.surf), contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Add, null, tint = t.priText) }
                        else CatBubble(c, 40)
                        Spacer(Modifier.height(6.dp))
                        Text(c?.name ?: "New", color = if (on) t.priText else t.tx, fontSize = 12.sp, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                    }
                }
                repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** Pick a day of the month (1 to 28) from a small calendar-like grid. */
@Composable
fun DayGrid(selected: Int?, onSelect: (Int) -> Unit) {
    val t = PT.c
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        (1..28).chunked(7).forEach { week ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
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
