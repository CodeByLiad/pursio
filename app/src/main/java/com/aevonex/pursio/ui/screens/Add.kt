@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.aevonex.pursio.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aevonex.pursio.MainVm
import com.aevonex.pursio.core.Dates
import com.aevonex.pursio.core.Money
import com.aevonex.pursio.data.*
import com.aevonex.pursio.engine.BudgetEngine
import com.aevonex.pursio.ui.components.*
import com.aevonex.pursio.ui.theme.PT
import com.aevonex.pursio.ui.theme.SmallShape
import com.aevonex.pursio.ui.theme.neg
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

// ---------------------------------------------------------------- Bill
@Composable
fun BillEditScreen(vm: MainVm, id: String?, onDone: () -> Unit) {
    val t = PT.c
    val cur = vm.settings.value.currency
    val bills by vm.bills.collectAsState(); val cats by vm.categories.collectAsState(); val accts by vm.accounts.collectAsState(); val bal by vm.balances.collectAsState()
    val b = bills.firstOrNull { it.id == id }
    var name by rememberSaveable { mutableStateOf(b?.name ?: "") }
    var amt by rememberSaveable { mutableStateOf(b?.let { Money.plain(it.amountMinor, cur) } ?: "") }
    var day by rememberSaveable { mutableStateOf(b?.dueDay ?: Dates.today().dayOfMonth.coerceAtMost(28)) }
    var tag by rememberSaveable { mutableStateOf(vm.categories.value.firstOrNull { it.id == (b?.categoryId ?: "c-bills") }?.name ?: "") }
    var once by rememberSaveable { mutableStateOf((b?.onceMonth ?: 0) != 0) }
    var onceKey by rememberSaveable { mutableStateOf(b?.onceMonth?.takeIf { it != 0 } ?: Dates.ymKey(Dates.today())) }
    var payAcct by rememberSaveable { mutableStateOf(b?.accountId) }
    var confirmDel by rememberSaveable { mutableStateOf(false) }
    val av = Money.parse(amt, cur)
    val onceYm = java.time.YearMonth.of(onceKey / 100, onceKey % 100)
    val onceLabel = onceYm.month.getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.getDefault()) + " " + onceYm.year
    ScreenScaffold(if (b == null) "New bill" else b.name, onDone) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(top = 4.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            SegPills(listOf("m" to "Every month", "o" to "Just once"), if (once) "o" else "m") { once = it == "o" }
            AmountHero(amt, { amt = it }, cur, if (once) "Amount" else "Amount each month", t.neg, error = if (amt.isNotEmpty() && (av == null || av <= 0)) "Use a positive number" else null)
            FormCard("Name") { Field(name, { name = it }, "For example Rent, Internet or Netflix", leading = Icons.Rounded.Receipt) }
            FormCard(if (once) "Due on" else "Due day each month") {
                if (once) DateField("Due on", onceYm.atDay(day.coerceIn(1, onceYm.lengthOfMonth())), { d -> onceKey = d.year * 100 + d.monthValue; day = d.dayOfMonth })
                else DayGrid(day) { day = it }
                Row(Modifier.fillMaxWidth().clip(SmallShape).background(t.pri.copy(alpha = .12f)).padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(if (once) Icons.Rounded.Event else Icons.Rounded.EventRepeat, null, tint = t.priText); Spacer(Modifier.width(8.dp))
                    Text(if (once) "Due once, on the ${Dates.ordinal(day)} of $onceLabel. It shows on Bills in that month and is gone once you pay it."
                        else "Due on the ${Dates.ordinal(day)} of every month. If bill reminders are on, Pursio reminds you ahead of time (set the days and time in Settings, Bill reminders).", color = t.tx, style = MaterialTheme.typography.bodyMedium)
                }
                if (!once) Text("Days run 1 to 28 so the bill falls due in every month, including February.", color = t.mut, style = MaterialTheme.typography.bodySmall)
            }
            FormCard { TagInput(tag, { tag = it }, cats.filter { it.kind == "expense" }.map { it.name }) }
            val open = accts.filter { !it.archived }
            if (open.size > 1) FormCard("Pay from") { AccountChips(open, bal, payAcct ?: open.first().id, { payAcct = it }); Text("When you tick this bill as paid, ${if (av != null) Money.format(av, cur) else "the amount"} leaves ${open.firstOrNull { it.id == (payAcct ?: open.first().id) }?.name ?: "this account"}.", color = PT.c.mut, style = MaterialTheme.typography.bodySmall) }
            if (b != null && !once) BillHistoryCard(vm, b, cur)
            if (b != null) TextAction("Delete bill") { confirmDel = true }
        }
        Box(Modifier.padding(horizontal = 16.dp, vertical = 12.dp).navigationBarsPadding().imePadding()) {
            PrimaryButton(if (b == null) "Add bill" else "Save changes", { vm.saveBill((b ?: BillE(name = "", amountMinor = 0, dueDay = 1)).copy(name = name.trim(), amountMinor = av!!, dueDay = day, categoryId = vm.tagId(tag, "expense") ?: "c-bills", onceMonth = if (once) onceKey else 0, accountId = payAcct)); onDone() },
                enabled = name.isNotBlank() && av != null && av > 0)
        }
    }
    if (confirmDel && b != null) AlertDialog(onDismissRequest = { confirmDel = false }, title = { Text("Delete ${b.name}?") }, text = { Text("Past payments stay in your entries.") },
        confirmButton = { TextButton({ vm.deleteBill(b.id); confirmDel = false; onDone() }) { Text("Delete", color = t.warn) } },
        dismissButton = { TextButton({ confirmDel = false }) { Text("Cancel") } })
}

/** The last twelve months of one bill, newest first: paid, skipped, or missed (nothing recorded while the bill was already being tracked). */
@Composable
private fun BillHistoryCard(vm: MainVm, b: BillE, cur: String) {
    val t = PT.c
    val all by vm.billEvents.collectAsState()
    val mine = all.filter { it.billId == b.id }
    val byMonth = mine.associateBy { it.monthKey }
    val thisMonth = java.time.YearMonth.from(Dates.today())
    val first = mine.minOfOrNull { it.monthKey }
    FormCard("History") {
        if (mine.isEmpty()) {
            Text("Nothing yet. Each month you mark this bill paid or skip it appears here.", color = t.mut, style = MaterialTheme.typography.bodyMedium)
            return@FormCard
        }
        val months = (0 until 12).map { thisMonth.minusMonths(it.toLong()) }.filter { first == null || it.year * 100 + it.monthValue >= first }
        months.forEach { ym ->
            val key = ym.year * 100 + ym.monthValue
            val e = byMonth[key]
            val label = ym.month.getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.getDefault()) + " " + ym.year
            Row(Modifier.fillMaxWidth().heightIn(min = 44.dp), verticalAlignment = Alignment.CenterVertically) {
                val (icon, tint, word) = when {
                    e?.status == "paid" -> Triple(Icons.Rounded.CheckCircle, t.ok, Money.format(e.amountMinor, cur))
                    e?.status == "skipped" -> Triple(Icons.Rounded.SkipNext, t.mut, "Skipped")
                    key == thisMonth.year * 100 + thisMonth.monthValue -> Triple(Icons.Rounded.Schedule, t.mut, "Not yet")
                    else -> Triple(Icons.Rounded.ErrorOutline, t.warn, "Missed")
                }
                Icon(icon, null, tint = tint); Spacer(Modifier.width(12.dp))
                Text(label, color = t.tx, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                Text(word, color = if (e?.status == "paid") t.tx else tint, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

// ---------------------------------------------------------------- Repeating item (salary, subscription)
@Composable
fun RepeatEditScreen(vm: MainVm, id: String?, startKind: String? = null, onDone: () -> Unit) {
    val t = PT.c
    val cur = vm.settings.value.currency
    val list by vm.recurring.collectAsState(); val cats by vm.categories.collectAsState(); val accts by vm.accounts.collectAsState(); val bal by vm.balances.collectAsState()
    val r = list.firstOrNull { it.id == id }
    var kind by rememberSaveable { mutableStateOf(r?.kind ?: startKind ?: "expense") }
    var name by rememberSaveable { mutableStateOf(r?.merchant ?: "") }
    var amt by rememberSaveable { mutableStateOf(r?.let { Money.plain(it.amountMinor, cur) } ?: "") }
    var day by rememberSaveable { mutableStateOf(r?.dayOfMonth?.coerceAtMost(28) ?: Dates.today().dayOfMonth.coerceAtMost(28)) }
    var tag by rememberSaveable { mutableStateOf(vm.categories.value.firstOrNull { it.id == r?.categoryId }?.name ?: "") }
    var acct by rememberSaveable { mutableStateOf(r?.accountId) }
    var confirmDel by rememberSaveable { mutableStateOf(false) }
    var askFirst by rememberSaveable { mutableStateOf(r?.askFirst ?: ((r?.kind ?: startKind ?: "expense") == "income")) }
    var endsOn by rememberSaveable { mutableStateOf(r?.endsOn?.takeIf { it > 0 }) }
    val av = Money.parse(amt, cur)
    val from = acct ?: accts.firstOrNull()?.id
    // Coming from a tab that already says income or expense, the title and the form say the same
    // thing, and the picker is gone: choosing again on the next screen was the confusing part.
    val titled = when {
        r != null -> if (r.kind == "income") "Edit monthly income" else "Edit monthly expense"
        startKind == "income" -> "New monthly income"
        startKind == "expense" -> "New monthly expense"
        else -> "New repeating item"
    }
    ScreenScaffold(titled, onDone) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(top = 4.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            if (startKind == null && r == null) SegPills(listOf("expense" to "Subscription or expense", "income" to "Income"), kind) { kind = it; tag = "" }
            AmountHero(amt, { amt = it }, cur, "Amount each month", if (kind == "income") t.ok else t.neg, error = if (amt.isNotEmpty() && (av == null || av <= 0)) "Use a positive number" else null)
            FormCard("Name") { Field(name, { name = it }, if (kind == "income") "For example Salary or Allowance" else "For example Spotify or Gym", leading = Icons.Rounded.Repeat) }
            FormCard("Added on day") {
                DayGrid(day) { day = it }
                Text(if (askFirst) "On the ${Dates.ordinal(day)} of every month Pursio asks you on Home, using the account below." else "Pursio adds it to your entries on the ${Dates.ordinal(day)} of every month, using the account below.", color = t.mut, style = MaterialTheme.typography.bodySmall)
                if (accts.size > 1) { Text(if (kind == "income") "Paid into" else "Paid from", color = t.mut, style = MaterialTheme.typography.labelLarge); AccountChips(accts, bal, from, { acct = it }) }
            }
            FormCard { TagInput(tag, { tag = it }, cats.filter { it.kind == if (kind == "income") "income" else "expense" }.map { it.name }) }
            FormCard("Ask me first") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(if (kind == "income") "On pay day, ask if it arrived. Nothing is added until you say yes." else "On the due day, ask if you paid. Nothing is added until you say yes.", color = t.mut, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                    Spacer(Modifier.width(12.dp))
                    androidx.compose.material3.Switch(askFirst, { askFirst = it }, Modifier.semantics { contentDescription = "Ask me first" })
                }
            }
            FormCard("Ends") {
                DateField("Last payment on", endsOn?.let { java.time.LocalDate.ofEpochDay(it) }, { endsOn = it.toEpochDay() }, empty = "Never ends", onClear = { endsOn = null })
            }
            if (r != null) TextAction("Stop repeating") { confirmDel = true }
        }
        Box(Modifier.padding(horizontal = 16.dp, vertical = 12.dp).navigationBarsPadding().imePadding()) {
            PrimaryButton(if (r != null) "Save changes" else if (kind == "income") "Add monthly income" else "Add monthly expense", {
                vm.addRecurring((r ?: RecurringE(accountId = from ?: "", kind = kind, amountMinor = 0, categoryId = null, merchant = "", dayOfMonth = day,
                    lastRunKey = Dates.ymKey(Dates.today().let { d -> if (day > d.dayOfMonth || (askFirst && day == d.dayOfMonth)) d.minusMonths(1) else d }))).copy(accountId = from ?: "", kind = kind, amountMinor = av!!, categoryId = vm.tagId(tag, if (kind == "income") "income" else "expense"), merchant = name.trim(), dayOfMonth = day, askFirst = askFirst, endsOn = endsOn ?: 0L))
                onDone()
            }, enabled = name.isNotBlank() && av != null && av > 0 && from != null)
        }
    }
    if (confirmDel && r != null) AlertDialog(onDismissRequest = { confirmDel = false }, title = { Text("Stop repeating ${r.merchant}?") }, text = { Text("Past entries stay. Nothing new is added.") },
        confirmButton = { TextButton({ vm.deleteRecurring(r.id); confirmDel = false; onDone() }) { Text("Stop", color = t.warn) } },
        dismissButton = { TextButton({ confirmDel = false }) { Text("Cancel") } })
}

// ---------------------------------------------------------------- Category
@Composable
fun CategoryEditScreen(vm: MainVm, idArg: String, onDone: () -> Unit) {
    val t = PT.c
    val cats by vm.categories.collectAsState(); val txns by vm.allTxns.collectAsState()
    val c = cats.firstOrNull { it.id == idArg }
    var name by rememberSaveable { mutableStateOf(c?.name ?: "") }
    var kind by rememberSaveable { mutableStateOf(c?.kind ?: if (idArg == "new-income") "income" else "expense") }
    var icon by rememberSaveable { mutableStateOf(c?.icon ?: "other") }
    var hue by rememberSaveable { mutableStateOf(c?.hue ?: 200) }
    var confirmDel by rememberSaveable { mutableStateOf(false) }
    val uses = if (c == null) 0 else txns.count { it.categoryId == c.id }
    val dup = cats.any { it.id != c?.id && it.kind == kind && it.name.equals(name.trim(), true) }
    ScreenScaffold(if (c == null) "New tag" else "Edit tag", onDone) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(top = 4.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(Modifier.fillMaxWidth().clip(com.aevonex.pursio.ui.theme.CardShape).background(t.surf).padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                CatBubble(CategoryE(name = name, kind = kind, hue = hue, icon = icon), 64); Spacer(Modifier.width(16.dp))
                Column { Text(name.ifBlank { "Tag name" }, color = if (name.isBlank()) t.mut else t.tx, style = MaterialTheme.typography.titleLarge); Text(if (kind == "income") "Income" else "Expense", color = t.mut, style = MaterialTheme.typography.bodyMedium) }
            }
            if (c == null) SegPills(listOf("expense" to "Expense", "income" to "Income"), kind) { kind = it }
            FormCard("Name") { Field(name, { name = it.take(20) }, "Tag name", isError = dup, supporting = if (dup) "You already have one with this name" else null, leading = Icons.Rounded.Label) }
            FormCard("Icon") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    categoryIconKeys.forEach { k ->
                        val on = k == icon
                        Box(Modifier.size(48.dp).clip(SmallShape).background(if (on) t.pri.copy(alpha = .16f) else t.bg).border(if (on) 2.dp else 1.dp, if (on) t.pri else t.line, SmallShape)
                            .clickable(role = Role.Button) { icon = k }.semantics { contentDescription = "Icon $k" + if (on) ", selected" else "" }, contentAlignment = Alignment.Center) {
                            Icon(categoryIcon(k), null, tint = if (on) t.priText else t.mut)
                        }
                    }
                }
            }
            FormCard("Colour") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0, 20, 45, 90, 140, 170, 200, 230, 270, 300, 330).forEach { h ->
                        val on = h == hue
                        Box(Modifier.size(40.dp).clip(androidx.compose.foundation.shape.CircleShape).background(hueColor(h, false)).border(if (on) 3.dp else 0.dp, t.tx, androidx.compose.foundation.shape.CircleShape)
                            .clickable(role = Role.Button) { hue = h }.semantics { contentDescription = "Colour $h" + if (on) ", selected" else "" }, contentAlignment = Alignment.Center) {
                            if (on) Icon(Icons.Rounded.Check, null, tint = t.tx, modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }
            if (c != null) TextAction("Delete tag") { confirmDel = true }
        }
        Box(Modifier.padding(horizontal = 16.dp, vertical = 12.dp).navigationBarsPadding().imePadding()) {
            PrimaryButton(if (c == null) "Create tag" else "Save changes", { vm.saveCategory((c ?: CategoryE(name = "", kind = kind, hue = hue, icon = icon)).copy(name = name.trim(), hue = hue, icon = icon)); onDone() }, enabled = name.isNotBlank() && !dup)
        }
    }
    if (confirmDel && c != null) AlertDialog(onDismissRequest = { confirmDel = false }, title = { Text("Delete ${c.name}?") },
        text = { Text(if (uses > 0) "$uses entries use it. They stay, and show with no tag. Its budget limit is removed." else "Its budget limit, if any, is removed.") },
        confirmButton = { TextButton({ vm.deleteCategory(c.id); confirmDel = false; onDone() }) { Text("Delete", color = t.warn) } },
        dismissButton = { TextButton({ confirmDel = false }) { Text("Cancel") } })
}
