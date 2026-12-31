@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.aevonex.pursio.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aevonex.pursio.MainVm
import com.aevonex.pursio.core.Dates
import com.aevonex.pursio.core.Money
import com.aevonex.pursio.data.*
import com.aevonex.pursio.engine.BudgetEngine
import com.aevonex.pursio.engine.GoalStamps
import com.aevonex.pursio.ui.components.*
import com.aevonex.pursio.ui.theme.CardShape
import com.aevonex.pursio.ui.theme.PT
import com.aevonex.pursio.ui.theme.SmallShape
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale

/** A new goal shows its form; an existing one shows its stamp card. */
@Composable
fun GoalEditScreen(vm: MainVm, id: String?, onDone: () -> Unit) {
    val goals by vm.goals.collectAsState()
    val g = goals.firstOrNull { it.id == id }
    // The list can still be loading when a reminder opens a goal: wait rather than showing an empty "New goal" form.
    if (id != null && g == null) return
    var mode by rememberSaveable { mutableStateOf("card") }
    when {
        g == null -> GoalForm(vm, null, onDone, onDone)
        mode == "edit" -> GoalForm(vm, g, { mode = "card" }, onDone)
        mode == "add" || mode == "take" -> GoalMoney(vm, g, adding = mode == "add") { mode = "card" }
        else -> GoalCard(vm, g, onDone) { mode = it }
    }
}

@Composable
private fun GoalForm(vm: MainVm, g: GoalE?, onClose: () -> Unit, onDone: () -> Unit) {
    val t = PT.c
    val cur = vm.settings.value.currency
    var name by rememberSaveable { mutableStateOf(g?.name ?: "") }
    var target by rememberSaveable { mutableStateOf(g?.let { Money.plain(it.targetMinor, cur) } ?: "") }
    var months by rememberSaveable { mutableStateOf(g?.deadline?.let { ChronoUnit.MONTHS.between(Dates.today(), Dates.toDate(it)).coerceAtLeast(1).toString() } ?: "") }
    var confirmDel by rememberSaveable { mutableStateOf(false) }
    val tv = Money.parse(target, cur); val mv = months.toIntOrNull()
    ScreenScaffold(if (g == null) "New goal" else "Edit ${g.name}", onClose) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(top = 4.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            AmountHero(target, { target = it }, cur, "How much do you need", t.priText, error = if (target.isNotEmpty() && (tv == null || tv <= 0)) "Use a positive number" else null)
            FormCard("What for") { Field(name, { name = it }, "Name, for example Laptop or Trip", leading = Icons.Rounded.Flag) }
            FormCard("Reach it in") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("" to "No deadline", "3" to "3 months", "6" to "6 months", "12" to "1 year", "24" to "2 years").forEach { (v, l) -> Chip(months == v, { months = v }, { Text(l) }, Modifier.heightIn(min = 48.dp)) }
                }
                Field(months, { months = it.filter(Char::isDigit).take(3) }, "Or type the number of months", keyboard = KeyboardOptions(keyboardType = KeyboardType.Number), leading = Icons.Rounded.CalendarMonth)
                if (tv != null && tv > 0 && mv != null && mv > 0) {
                    val per = BudgetEngine.monthlyForGoal(tv, g?.savedMinor ?: 0L, mv)
                    Note(if (per == 0L) "Already there." else "Put away ${Money.format(per, cur)} a month to finish by ${Dates.today().plusMonths(mv.toLong()).format(DateTimeFormatter.ofPattern("MMM yyyy"))}.")
                }
            }
            if (g != null) TextAction("Delete goal") { confirmDel = true }
        }
        Box(Modifier.padding(horizontal = 16.dp, vertical = 12.dp).navigationBarsPadding().imePadding()) {
            PrimaryButton(if (g == null) "Create goal" else "Save changes", {
                val dl = mv?.takeIf { it > 0 }?.let { Dates.startOfDay(Dates.today().plusMonths(it.toLong())) }
                vm.saveGoal((g ?: GoalE(name = name, targetMinor = 0)).copy(name = name.trim(), targetMinor = tv!!, deadline = dl))
                if (g == null) onDone() else onClose()
            }, enabled = name.isNotBlank() && tv != null && tv > 0)
        }
    }
    if (confirmDel && g != null) AlertDialog(onDismissRequest = { confirmDel = false }, title = { Text("Delete ${g.name}?") },
        text = { Text("The goal and its stamps are removed, and the money you set aside goes back to the accounts it came from.") },
        confirmButton = { TextButton({ vm.deleteGoal(g.id); confirmDel = false; onDone() }) { Text("Delete", color = t.warn) } },
        dismissButton = { TextButton({ confirmDel = false }) { Text("Cancel") } })
}

/** A short coloured note. */
@Composable
private fun Note(text: String) {
    val t = PT.c
    Box(Modifier.fillMaxWidth().clip(SmallShape).background(t.pri.copy(alpha = .12f)).padding(16.dp)) { Text(text, color = t.tx, style = MaterialTheme.typography.bodyMedium) }
}

@Composable
private fun goalTxns(vm: MainVm, g: GoalE): List<TxnE> {
    val all by vm.allTxns.collectAsState()
    return remember(all, g.id) { all.filter { it.id.startsWith(GoalStamps.prefix(g.id)) } }
}

@Composable
private fun GoalCard(vm: MainVm, g: GoalE, onDone: () -> Unit, go: (String) -> Unit) {
    val t = PT.c
    val cur = vm.settings.value.currency
    val txns = goalTxns(vm, g)
    val days = remember(txns) { GoalStamps.days(txns) }
    val day by vm.dayTick.collectAsState()
    val done = g.targetMinor > 0 && g.savedMinor >= g.targetMinor
    ScreenScaffold(g.name, onDone, actions = { IconButton({ go("edit") }, Modifier.size(48.dp)) { Icon(Icons.Rounded.Edit, "Edit goal", tint = t.tx) } }) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(top = 4.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            PCard(gap = 8.dp) {
                Text(Money.format(g.savedMinor, cur), color = t.tx, style = MaterialTheme.typography.displayLarge.copy(fontSize = 40.sp, lineHeight = 44.sp))
                Meter(g.savedMinor, g.targetMinor, good = false)
                Text("of ${Money.format(g.targetMinor, cur)}" + if (done) "" else ", ${Money.format(g.targetMinor - g.savedMinor, cur)} to go", color = t.mut, style = MaterialTheme.typography.bodyMedium)
                if (!done) g.deadline?.let { d ->
                    val per = BudgetEngine.monthlyForGoal(g.targetMinor, g.savedMinor, ChronoUnit.MONTHS.between(Dates.today(), Dates.toDate(d)).toInt().coerceAtLeast(1))
                    Text("${Money.format(per, cur)} a month reaches it by ${Dates.toDate(d).format(DateTimeFormatter.ofPattern("MMM yyyy"))}", color = t.mut, style = MaterialTheme.typography.bodySmall)
                }
            }
            StampCard(days, day)
            Note(if (done) "Goal met. You kept your promise to yourself." else GoalStamps.cheer(days, GoalStamps.percent(g.savedMinor, g.targetMinor), day))
            if (g.savedMinor > 0) TextAction("Take money back") { go("take") }
        }
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp).navigationBarsPadding(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (done) {
                PrimaryButton("I bought it", { vm.finishGoal(g.id); onDone() })
                GhostButton("Add more", { go("add") }, Modifier.fillMaxWidth())
            } else PrimaryButton(if (day in days) "Add money" else "Stamp today", { go("add") })
        }
    }
}

/** This month as a loyalty card: one stamp for each day money was added. Empty days stay quiet. */
@Composable
private fun StampCard(days: Set<LocalDate>, today: LocalDate) {
    val t = PT.c
    val month = YearMonth.from(today)
    val count = days.count { YearMonth.from(it) == month }
    PCard(gap = 8.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(month.month.getDisplayName(TextStyle.FULL, Locale.getDefault()) + " stamps", color = t.tx, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Text("$count so far", color = t.mut, style = MaterialTheme.typography.bodySmall)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("M", "T", "W", "T", "F", "S", "S").forEach { Text(it, Modifier.weight(1f), color = t.mut, fontSize = 11.sp, textAlign = TextAlign.Center) }
        }
        val cells: List<Int?> = List(month.atDay(1).dayOfWeek.value - 1) { null } + (1..month.lengthOfMonth()).toList()
        cells.chunked(7).forEach { week ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                (0 until 7).forEach { i ->
                    val n = week.getOrNull(i)
                    if (n == null) Spacer(Modifier.weight(1f)) else {
                        val date = month.atDay(n)
                        val on = date in days
                        val say = "$n" + (if (on) ", stamped" else "") + (if (date == today) ", today" else "")
                        Box(Modifier.weight(1f).aspectRatio(1f)
                            .then(if (on) Modifier.rotate(-9f).clip(CircleShape).background(t.pri)
                                  else Modifier.border(if (date == today) 2.dp else 1.dp, if (date == today) t.pri else t.line, CircleShape))
                            .clearAndSetSemantics { contentDescription = say }, contentAlignment = Alignment.Center) {
                            if (on) Icon(Icons.Rounded.Check, null, tint = t.onPri, modifier = Modifier.size(18.dp))
                            else Text("$n", color = if (date == today) t.tx else t.mut, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

/** Move money between an account and the goal. */
@Composable
private fun GoalMoney(vm: MainVm, g: GoalE, adding: Boolean, onClose: () -> Unit) {
    val t = PT.c
    val cur = vm.settings.value.currency
    val all by vm.accounts.collectAsState(); val bal by vm.balances.collectAsState()
    val txns = goalTxns(vm, g)
    // Only accounts in the goal's currency, so an amount means the same on both sides.
    val accts = all.filter { !it.archived && it.currency == cur }
    var amount by rememberSaveable { mutableStateOf("") }
    var picked by rememberSaveable { mutableStateOf<String?>(null) }
    val v = Money.parse(amount, cur)?.takeIf { it > 0 }
    val left = (g.targetMinor - g.savedMinor).coerceAtLeast(0)
    fun has(a: AccountE) = bal[a.id] ?: 0L
    // Balances are only as right as what was entered. If no account covers the amount, warn instead of blocking every choice.
    val anyCovers = v == null || accts.any { has(it) >= v }
    fun usable(a: AccountE) = !adding || v == null || !anyCovers || has(a) >= v
    val from = accts.firstOrNull { it.id == picked && usable(it) } ?: accts.filter { usable(it) }.maxByOrNull { has(it) }
    val tooMuch = !adding && v != null && v > g.savedMinor
    val fromAccounts = GoalStamps.moved(txns).coerceAtLeast(0)
    val stampsToday = Dates.today() in GoalStamps.days(txns)
    ScreenScaffold(if (adding) "Add to ${g.name}" else "Take back from ${g.name}", onClose) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(top = 4.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            AmountHero(amount, { amount = it }, cur, if (adding) "How much" else "How much to take back", t.priText,
                error = if (tooMuch) "Only ${Money.format(g.savedMinor, cur)} is saved" else null, autoFocus = false)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (adding) {
                    listOf(g.targetMinor / 100, g.targetMinor / 20).map(::roundNice).filter { it > 0 && it < left }.distinct().forEach { q ->
                        Chip(v == q, { amount = Money.plain(q, cur) }, { Text(Money.format(q, cur)) }, Modifier.heightIn(min = 48.dp))
                    }
                    if (left > 0) Chip(v == left, { amount = Money.plain(left, cur) }, { Text("${Money.format(left, cur)} finishes it") }, Modifier.heightIn(min = 48.dp))
                } else if (g.savedMinor > 0) Chip(v == g.savedMinor, { amount = Money.plain(g.savedMinor, cur) }, { Text("All of it") }, Modifier.heightIn(min = 48.dp))
            }
            SectionLabel(if (adding) "Take it from" else "Put it into")
            if (accts.isEmpty()) Note("Add an account in $cur first, then you can set money aside from it.")
            accts.forEach { a ->
                val on = a.id == from?.id
                val ok = usable(a)
                val line = when {
                    !ok -> "Not enough, has ${Money.format(has(a), cur)}"
                    on && v != null && adding -> "${Money.format(has(a), cur)} now, ${Money.format(has(a) - v, cur)} after" + if (has(a) < v) ". Check this balance." else ""
                    on && v != null -> "${Money.format(has(a), cur)} now, ${Money.format(has(a) + minOf(v, fromAccounts), cur)} after"
                    else -> Money.format(has(a), cur)
                }
                Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).clip(CardShape).background(t.surf)
                    .then(if (on) Modifier.border(2.dp, t.pri, CardShape) else Modifier)
                    .clickable(enabled = ok, role = Role.RadioButton) { picked = a.id }
                    .semantics(mergeDescendants = true) { selected = on }.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(on, null, enabled = ok, colors = RadioButtonDefaults.colors(selectedColor = t.pri, unselectedColor = t.mut))
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(a.name, color = if (ok) t.tx else t.mut, style = MaterialTheme.typography.titleMedium)
                        Text(line, color = t.mut, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            if (adding) {
                if (!stampsToday) Note("Adds today's stamp.")
            } else if (v != null && v > fromAccounts) Note("${Money.format(minOf(v, g.savedMinor) - minOf(v, fromAccounts), cur)} was recorded before goals used accounts, so it only comes off the goal.")
        }
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp).navigationBarsPadding().imePadding(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PrimaryButton(
                if (v == null || from == null) (if (adding) "Add money" else "Take back")
                else if (adding) "Add ${Money.format(v, cur)} from ${from.name}" else "Put ${Money.format(v, cur)} into ${from.name}",
                { if (adding) vm.contribute(g, v!!, from!!.id) else vm.takeBack(g, v!!, from!!.id); onClose() },
                enabled = v != null && from != null && !tooMuch)
            if (adding) Text("Set aside, not counted as spending. You can take it back.", Modifier.fillMaxWidth(), color = t.mut, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
        }
    }
}

/** Cuts an amount to one leading digit, so the quick choices read as round numbers. */
private fun roundNice(minor: Long): Long {
    var step = 1L
    while (minor / step >= 10) step *= 10
    return minor / step * step
}
