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

// ---------------------------------------------------------------- Add / edit transaction
@Composable
fun AddTxnScreen(vm: MainVm, editId: String?, onNewCategory: () -> Unit, onDone: () -> Unit) {
    val t = PT.c
    val cats by vm.categories.collectAsState(); val accts by vm.accounts.collectAsState(); val bal by vm.balances.collectAsState()
    val cur = vm.settings.value.currency
    val existing = remember(editId) { editId?.let { id -> vm.allTxns.value.firstOrNull { it.id == id } } }
    val isTransfer = existing?.kind == "transfer_out"
    var kind by rememberSaveable { mutableStateOf(when (existing?.kind) { "income" -> "income"; "transfer_out" -> "transfer"; else -> "expense" }) }
    var amount by rememberSaveable { mutableStateOf(existing?.let { Money.plain(it.amountMinor, cur) } ?: "") }
    var merchant by rememberSaveable { mutableStateOf(existing?.merchant ?: "") }
    var note by rememberSaveable { mutableStateOf(existing?.note ?: "") }
    var cat by rememberSaveable { mutableStateOf(existing?.categoryId) }
    var acct by rememberSaveable { mutableStateOf(existing?.accountId) }
    var toAcct by rememberSaveable { mutableStateOf<String?>(null) }
    var at by rememberSaveable { mutableStateOf(existing?.occurredAt ?: System.currentTimeMillis()) }
    var picking by rememberSaveable { mutableStateOf(false) }
    var confirmDel by rememberSaveable { mutableStateOf(false) }
    var repeat by rememberSaveable { mutableStateOf(false) }
    val parsed = Money.parse(amount, cur)
    // A new transaction starts on the account you used last.
    val from = acct ?: (if (existing == null) vm.prefs.lastAccountId?.takeIf { id -> accts.any { it.id == id } } else null) ?: accts.firstOrNull()?.id
    // A transfer moves the same amount, so it only works between accounts in the same currency.
    val fromCur = accts.firstOrNull { it.id == from }?.currency
    val toOptions = accts.filter { it.id != from && it.currency == fromCur }
    val to = toAcct?.takeIf { id -> toOptions.any { it.id == id } } ?: toOptions.firstOrNull()?.id
    val canTransfer = accts.any { a -> accts.any { b -> b.id != a.id && b.currency == a.currency } }
    val valid = parsed != null && parsed > 0 && (kind != "transfer" || (from != null && to != null && from != to))
    val shown = cats.filter { it.kind == if (kind == "income") "income" else "expense" }
    val day = Dates.toDate(at)
    val dayId = when (day) { Dates.today() -> "today"; Dates.today().minusDays(1) -> "yday"; else -> "other" }
    val tint = when (kind) { "income" -> t.ok; "transfer" -> t.tx; else -> t.neg }
    ScreenScaffold(if (existing != null) "Edit transaction" else "Add transaction", onDone) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(top = 4.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            if (existing == null || !isTransfer) SegPills(buildList { add("expense" to "Expense"); add("income" to "Income"); if (existing == null && canTransfer) add("transfer" to "Transfer") }, kind) { kind = it; cat = null }
            AmountHero(amount, { amount = it }, cur, when (kind) { "income" -> "Money in"; "transfer" -> "Amount to move"; else -> "Money out" }, tint,
                error = if (amount.isNotEmpty() && parsed == null) "Use a positive number with up to ${Money.digits(cur)} decimals" else null)
            FormCard("Details") {
                if (kind != "transfer") Field(merchant, { merchant = it }, if (kind == "income") "From" else "Where", leading = if (kind == "income") Icons.Rounded.Person else Icons.Rounded.Storefront)
                if (kind == "transfer" && !isTransfer) {
                    Dropdown("From account", accts.filter { a -> a.id != to && accts.any { b -> b.id != a.id && b.currency == a.currency } }.map { it.id to it.name }, from, { acct = it; toAcct = null })
                    Dropdown("To account", toOptions.map { it.id to it.name }, to, { toAcct = it })
                } else if (accts.size > 1 && !isTransfer) { Text(if (kind == "income") "Paid into" else "Paid from", color = t.mut, style = MaterialTheme.typography.labelLarge); AccountChips(accts, bal, from, { acct = it }) }
                else Text("Account: ${accts.firstOrNull { it.id == from }?.name ?: ""}", color = t.mut, style = MaterialTheme.typography.bodyMedium)
            }
            if (kind != "transfer") FormCard("Category") { CategoryGrid(shown, cat, { cat = it }, onNewCategory) }
            FormCard("When") {
                SegPills(listOf("today" to "Today", "yday" to "Yesterday", "other" to if (dayId == "other") day.format(DateTimeFormatter.ofPattern("d MMM")) else "Pick a date"), dayId) {
                    when (it) { "today" -> at = System.currentTimeMillis(); "yday" -> at = System.currentTimeMillis() - 86_400_000L; else -> picking = true }
                }
                if (existing == null && kind != "transfer") ToggleRow("Repeat every month", "On the ${Dates.ordinal(day.dayOfMonth)}, added for you", repeat) { repeat = it }
                Field(note, { note = it }, "Note (optional)", leading = Icons.Rounded.EditNote)
                if (existing != null && existing.source != "manual") Text("Added from ${existing.source}. Change anything that is wrong.", color = t.mut, style = MaterialTheme.typography.bodySmall)
            }
            if (existing != null) TextAction("Delete transaction") { confirmDel = true }
        }
        Box(Modifier.padding(horizontal = 20.dp, vertical = 12.dp).navigationBarsPadding().imePadding()) {
            PrimaryButton(if (existing != null) "Save changes" else when (kind) { "income" -> "Save income"; "transfer" -> "Move money"; else -> "Save expense" }, {
                when {
                    kind == "transfer" -> vm.transfer(from!!, to!!, parsed!!, note.trim(), at)
                    existing != null && isTransfer -> vm.editTransfer(existing, parsed!!, note.trim(), at)
                    existing != null -> vm.saveTxn(existing.copy(kind = kind, accountId = from ?: existing.accountId, amountMinor = parsed!!, merchant = merchant.trim(), categoryId = cat, note = note.trim(), occurredAt = at))
                    else -> {
                        vm.prefs.lastAccountId = from
                        vm.addExpense(from ?: accts.first().id, parsed!!, merchant.trim(), cat, note.trim(), kind, at)
                        if (repeat) vm.addRecurring(RecurringE(accountId = from ?: accts.first().id, kind = kind, amountMinor = parsed, categoryId = cat,
                            merchant = merchant.trim(), dayOfMonth = Dates.toDate(at).dayOfMonth, lastRunKey = Dates.ymKey(Dates.toDate(at)), askFirst = kind == "income"))
                    }
                }
                onDone()
            }, enabled = valid && accts.isNotEmpty())
        }
    }
    if (confirmDel && existing != null) AlertDialog(onDismissRequest = { confirmDel = false }, title = { Text("Delete this transaction?") },
        text = { Text(if (isTransfer) "Both sides of the transfer are removed." else "It is removed from your balances and reports.") },
        confirmButton = { TextButton({ vm.deleteTxn(existing.id); confirmDel = false; onDone() }) { Text("Delete") } },
        dismissButton = { TextButton({ confirmDel = false }) { Text("Cancel") } })
    if (picking) {
        val ds = rememberDatePickerState(initialSelectedDateMillis = Dates.toPickerMillis(at))
        DatePickerDialog({ picking = false }, confirmButton = { TextButton({ ds.selectedDateMillis?.let { at = Dates.fromPickerMillis(it) }; picking = false }) { Text("OK") } },
            dismissButton = { TextButton({ picking = false }) { Text("Cancel") } }) { DatePicker(ds) }
    }
}

// ---------------------------------------------------------------- Goal
@Composable
fun GoalEditScreen(vm: MainVm, id: String?, onDone: () -> Unit) {
    val t = PT.c
    val cur = vm.settings.value.currency
    val goals by vm.goals.collectAsState()
    val g = goals.firstOrNull { it.id == id }
    var name by rememberSaveable { mutableStateOf(g?.name ?: "") }
    var target by rememberSaveable { mutableStateOf(g?.let { Money.plain(it.targetMinor, cur) } ?: "") }
    var months by rememberSaveable { mutableStateOf(g?.deadline?.let { ChronoUnit.MONTHS.between(Dates.today(), Dates.toDate(it)).coerceAtLeast(1).toString() } ?: "") }
    var add by rememberSaveable { mutableStateOf("") }
    var added by rememberSaveable { mutableStateOf<String?>(null) }
    var confirmDel by rememberSaveable { mutableStateOf(false) }
    val tv = Money.parse(target, cur); val av = Money.parse(add, cur); val mv = months.toIntOrNull()
    val saved = g?.savedMinor ?: 0L
    ScreenScaffold(if (g == null) "New goal" else g.name, onDone) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(top = 4.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            AmountHero(target, { target = it }, cur, "How much do you need", t.priText, error = if (target.isNotEmpty() && (tv == null || tv <= 0)) "Use a positive number" else null)
            FormCard("What for") { Field(name, { name = it }, "Name, for example Laptop or Trip", leading = Icons.Rounded.Flag) }
            FormCard("Reach it in") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("" to "No deadline", "3" to "3 months", "6" to "6 months", "12" to "1 year", "24" to "2 years").forEach { (v, l) -> Chip(months == v, { months = v }, { Text(l) }, Modifier.heightIn(min = 48.dp)) }
                }
                Field(months, { months = it.filter(Char::isDigit).take(3) }, "Or type the number of months", keyboard = KeyboardOptions(keyboardType = KeyboardType.Number), leading = Icons.Rounded.CalendarMonth)
                if (tv != null && tv > 0 && mv != null && mv > 0) {
                    val per = BudgetEngine.monthlyForGoal(tv, saved, mv)
                    Row(Modifier.fillMaxWidth().clip(SmallShape).background(t.pri.copy(alpha = .12f)).padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Lightbulb, null, tint = t.priText); Spacer(Modifier.width(10.dp))
                        Text(if (per == 0L) "Already there." else "Put away ${Money.format(per, cur)} a month to finish by ${Dates.today().plusMonths(mv.toLong()).format(DateTimeFormatter.ofPattern("MMM yyyy"))}.", color = t.tx, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            if (g != null) FormCard("Saved so far") {
                Text("${Money.format(g.savedMinor, cur)} of ${Money.format(g.targetMinor, cur)}", color = t.tx, style = MaterialTheme.typography.titleMedium)
                Meter(g.savedMinor, g.targetMinor, good = true)
                if (g.targetMinor > 0 && g.savedMinor >= g.targetMinor) Row(Modifier.fillMaxWidth().clip(SmallShape).background(t.ok.copy(alpha = .14f)).padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.CheckCircle, null, tint = t.ok); Spacer(Modifier.width(10.dp))
                    Text("Goal reached. You saved ${Money.format(g.savedMinor, cur)} for a target of ${Money.format(g.targetMinor, cur)}.", color = t.tx, style = MaterialTheme.typography.bodyMedium)
                } else Text("${Money.format(g.targetMinor - g.savedMinor, cur)} still to save.", color = t.mut, style = MaterialTheme.typography.bodyMedium)
                Field(add, { add = it; added = null }, "Add to savings ($cur)", keyboard = KeyboardOptions(keyboardType = KeyboardType.Decimal), isError = add.isNotEmpty() && av == null, leading = Icons.Rounded.Savings)
                TonalButton("Add to savings", Icons.Rounded.Add, { vm.contribute(g, av!!); added = Money.format(av, cur); add = "" }, enabled = av != null && av > 0)
                added?.let { Text("Added $it", color = t.ok, style = MaterialTheme.typography.bodyMedium) }
            }
            if (g != null) TextAction("Delete goal") { confirmDel = true }
        }
        Box(Modifier.padding(horizontal = 20.dp, vertical = 12.dp).navigationBarsPadding().imePadding()) {
            PrimaryButton(if (g == null) "Create goal" else "Save changes", {
                val dl = mv?.takeIf { it > 0 }?.let { Dates.startOfDay(Dates.today().plusMonths(it.toLong())) }
                vm.saveGoal((g ?: GoalE(name = name, targetMinor = 0)).copy(name = name.trim(), targetMinor = tv!!, deadline = dl)); onDone()
            }, enabled = name.isNotBlank() && tv != null && tv > 0)
        }
    }
    if (confirmDel && g != null) AlertDialog(onDismissRequest = { confirmDel = false }, title = { Text("Delete ${g.name}?") },
        text = { Text("The goal and its savings record are removed.") },
        confirmButton = { TextButton({ vm.deleteGoal(g.id); confirmDel = false; onDone() }) { Text("Delete", color = t.warn) } },
        dismissButton = { TextButton({ confirmDel = false }) { Text("Cancel") } })
}

// ---------------------------------------------------------------- Bill
@Composable
fun BillEditScreen(vm: MainVm, id: String?, onNewCategory: () -> Unit, onDone: () -> Unit) {
    val t = PT.c
    val cur = vm.settings.value.currency
    val bills by vm.bills.collectAsState(); val cats by vm.categories.collectAsState(); val accts by vm.accounts.collectAsState(); val bal by vm.balances.collectAsState()
    val b = bills.firstOrNull { it.id == id }
    var name by rememberSaveable { mutableStateOf(b?.name ?: "") }
    var amt by rememberSaveable { mutableStateOf(b?.let { Money.plain(it.amountMinor, cur) } ?: "") }
    var day by rememberSaveable { mutableStateOf(b?.dueDay ?: Dates.today().dayOfMonth.coerceAtMost(28)) }
    var cat by rememberSaveable { mutableStateOf(b?.categoryId ?: "c-bills") }
    var once by rememberSaveable { mutableStateOf((b?.onceMonth ?: 0) != 0) }
    var onceKey by rememberSaveable { mutableStateOf(b?.onceMonth?.takeIf { it != 0 } ?: Dates.ymKey(Dates.today())) }
    var payAcct by rememberSaveable { mutableStateOf(b?.accountId) }
    var confirmDel by rememberSaveable { mutableStateOf(false) }
    val av = Money.parse(amt, cur)
    val onceYm = java.time.YearMonth.of(onceKey / 100, onceKey % 100)
    val onceLabel = onceYm.month.getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.getDefault()) + " " + onceYm.year
    ScreenScaffold(if (b == null) "New bill" else b.name, onDone) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(top = 4.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            SegPills(listOf("m" to "Every month", "o" to "Just once"), if (once) "o" else "m") { once = it == "o" }
            AmountHero(amt, { amt = it }, cur, if (once) "Amount" else "Amount each month", t.neg, error = if (amt.isNotEmpty() && (av == null || av <= 0)) "Use a positive number" else null)
            FormCard("Name") { Field(name, { name = it }, "For example Rent, Internet or Netflix", leading = Icons.Rounded.Receipt) }
            FormCard(if (once) "Due on" else "Due day each month") {
                if (once) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    IconButton({ val p = onceYm.minusMonths(1); onceKey = p.year * 100 + p.monthValue }) { Icon(Icons.Rounded.ChevronLeft, "Earlier month") }
                    Text(onceLabel, color = t.tx, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                    IconButton({ val p = onceYm.plusMonths(1); onceKey = p.year * 100 + p.monthValue }) { Icon(Icons.Rounded.ChevronRight, "Later month") }
                }
                DayGrid(day) { day = it }
                Row(Modifier.fillMaxWidth().clip(SmallShape).background(t.pri.copy(alpha = .12f)).padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(if (once) Icons.Rounded.Event else Icons.Rounded.EventRepeat, null, tint = t.priText); Spacer(Modifier.width(10.dp))
                    Text(if (once) "Due once, on the ${Dates.ordinal(day)} of $onceLabel. It shows on Bills in that month and is gone once you pay it."
                        else "Due on the ${Dates.ordinal(day)} of every month. If bill reminders are on, Pursio reminds you ahead of time (set the days and time in Settings, Bill reminders).", color = t.tx, style = MaterialTheme.typography.bodyMedium)
                }
                if (!once) Text("Days run 1 to 28 so the bill falls due in every month, including February.", color = t.mut, style = MaterialTheme.typography.bodySmall)
            }
            FormCard("Category") { CategoryGrid(cats.filter { it.kind == "expense" }, cat, { cat = it ?: "c-bills" }, onNewCategory) }
            val open = accts.filter { !it.archived }
            if (open.size > 1) FormCard("Pay from") { AccountChips(open, bal, payAcct ?: open.first().id, { payAcct = it }); Text("When you tick this bill as paid, ${if (av != null) Money.format(av, cur) else "the amount"} leaves ${open.firstOrNull { it.id == (payAcct ?: open.first().id) }?.name ?: "this account"}.", color = PT.c.mut, style = MaterialTheme.typography.bodySmall) }
            if (b != null && !once) BillHistoryCard(vm, b, cur)
            if (b != null) TextAction("Delete bill") { confirmDel = true }
        }
        Box(Modifier.padding(horizontal = 20.dp, vertical = 12.dp).navigationBarsPadding().imePadding()) {
            PrimaryButton(if (b == null) "Add bill" else "Save changes", { vm.saveBill((b ?: BillE(name = "", amountMinor = 0, dueDay = 1)).copy(name = name.trim(), amountMinor = av!!, dueDay = day, categoryId = cat, onceMonth = if (once) onceKey else 0, accountId = payAcct)); onDone() },
                enabled = name.isNotBlank() && av != null && av > 0)
        }
    }
    if (confirmDel && b != null) AlertDialog(onDismissRequest = { confirmDel = false }, title = { Text("Delete ${b.name}?") }, text = { Text("Past payments stay in your transactions.") },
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
fun RepeatEditScreen(vm: MainVm, id: String?, startKind: String? = null, onNewCategory: () -> Unit, onDone: () -> Unit) {
    val t = PT.c
    val cur = vm.settings.value.currency
    val list by vm.recurring.collectAsState(); val cats by vm.categories.collectAsState(); val accts by vm.accounts.collectAsState(); val bal by vm.balances.collectAsState()
    val r = list.firstOrNull { it.id == id }
    var kind by rememberSaveable { mutableStateOf(r?.kind ?: startKind ?: "expense") }
    var name by rememberSaveable { mutableStateOf(r?.merchant ?: "") }
    var amt by rememberSaveable { mutableStateOf(r?.let { Money.plain(it.amountMinor, cur) } ?: "") }
    var day by rememberSaveable { mutableStateOf(r?.dayOfMonth?.coerceAtMost(28) ?: Dates.today().dayOfMonth.coerceAtMost(28)) }
    var cat by rememberSaveable { mutableStateOf(r?.categoryId) }
    var acct by rememberSaveable { mutableStateOf(r?.accountId) }
    var confirmDel by rememberSaveable { mutableStateOf(false) }
    var askFirst by rememberSaveable { mutableStateOf(r?.askFirst ?: ((r?.kind ?: startKind ?: "expense") == "income")) }
    var endsOn by rememberSaveable { mutableStateOf(r?.endsOn?.takeIf { it > 0 }) }
    var pickEnd by rememberSaveable { mutableStateOf(false) }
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
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(top = 4.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            if (startKind == null && r == null) SegPills(listOf("expense" to "Subscription or expense", "income" to "Income"), kind) { kind = it; cat = null }
            AmountHero(amt, { amt = it }, cur, "Amount each month", if (kind == "income") t.ok else t.neg, error = if (amt.isNotEmpty() && (av == null || av <= 0)) "Use a positive number" else null)
            FormCard("Name") { Field(name, { name = it }, if (kind == "income") "For example Salary or Allowance" else "For example Spotify or Gym", leading = Icons.Rounded.Repeat) }
            FormCard("Added on day") {
                DayGrid(day) { day = it }
                Text(if (askFirst) "On the ${Dates.ordinal(day)} of every month Pursio asks you on Home, using the account below." else "Pursio adds it to your transactions on the ${Dates.ordinal(day)} of every month, using the account below.", color = t.mut, style = MaterialTheme.typography.bodySmall)
                if (accts.size > 1) { Text(if (kind == "income") "Paid into" else "Paid from", color = t.mut, style = MaterialTheme.typography.labelLarge); AccountChips(accts, bal, from, { acct = it }) }
            }
            FormCard("Category") { CategoryGrid(cats.filter { it.kind == if (kind == "income") "income" else "expense" }, cat, { cat = it }, onNewCategory) }
            FormCard("Ask me first") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(if (kind == "income") "On pay day, ask if it arrived. Nothing is added until you say yes." else "On the due day, ask if you paid. Nothing is added until you say yes.", color = t.mut, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                    Spacer(Modifier.width(12.dp))
                    androidx.compose.material3.Switch(askFirst, { askFirst = it })
                }
            }
            FormCard("Ends") {
                SegPills(listOf("never" to "Never", "date" to "On a date"), if (endsOn == null) "never" else "date") { if (it == "never") endsOn = null else { if (endsOn == null) endsOn = Dates.today().plusYears(1).toEpochDay(); pickEnd = true } }
                endsOn?.let { Text("Last one is in " + java.time.LocalDate.ofEpochDay(it).format(java.time.format.DateTimeFormatter.ofPattern("MMMM yyyy")) + ". Tap On a date to change it.", color = t.mut, style = MaterialTheme.typography.bodySmall) }
            }
            if (r != null) TextAction("Stop repeating") { confirmDel = true }
        }
        Box(Modifier.padding(horizontal = 20.dp, vertical = 12.dp).navigationBarsPadding().imePadding()) {
            PrimaryButton(if (r != null) "Save changes" else if (kind == "income") "Add monthly income" else "Add monthly expense", {
                vm.addRecurring((r ?: RecurringE(accountId = from ?: "", kind = kind, amountMinor = 0, categoryId = null, merchant = "", dayOfMonth = day,
                    lastRunKey = Dates.ymKey(Dates.today().let { d -> if (day > d.dayOfMonth || (askFirst && day == d.dayOfMonth)) d.minusMonths(1) else d }))).copy(accountId = from ?: "", kind = kind, amountMinor = av!!, categoryId = cat, merchant = name.trim(), dayOfMonth = day, askFirst = askFirst, endsOn = endsOn ?: 0L))
                onDone()
            }, enabled = name.isNotBlank() && av != null && av > 0 && from != null)
        }
    }
    if (pickEnd) {
        val ds = rememberDatePickerState(initialSelectedDateMillis = Dates.toPickerMillis(Dates.startOfDay(java.time.LocalDate.ofEpochDay(endsOn ?: Dates.today().toEpochDay()))))
        DatePickerDialog({ pickEnd = false }, confirmButton = { TextButton({ ds.selectedDateMillis?.let { endsOn = Dates.fromPickerMillis(it).let { ms -> java.time.Instant.ofEpochMilli(ms).atZone(java.time.ZoneId.systemDefault()).toLocalDate().toEpochDay() } }; pickEnd = false }) { Text("OK") } },
            dismissButton = { TextButton({ pickEnd = false }) { Text("Cancel") } }) { DatePicker(ds) }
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
    ScreenScaffold(if (c == null) "New category" else "Edit category", onDone) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(top = 4.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(Modifier.fillMaxWidth().clip(com.aevonex.pursio.ui.theme.CardShape).background(t.surf).padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                CatBubble(CategoryE(name = name, kind = kind, hue = hue, icon = icon), 64); Spacer(Modifier.width(16.dp))
                Column { Text(name.ifBlank { "Category name" }, color = if (name.isBlank()) t.mut else t.tx, style = MaterialTheme.typography.titleLarge); Text(if (kind == "income") "Income" else "Expense", color = t.mut, style = MaterialTheme.typography.bodyMedium) }
            }
            if (c == null) SegPills(listOf("expense" to "Expense", "income" to "Income"), kind) { kind = it }
            FormCard("Name") { Field(name, { name = it.take(20) }, "Category name", isError = dup, supporting = if (dup) "You already have one with this name" else null, leading = Icons.Rounded.Label) }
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
                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    listOf(0, 20, 45, 90, 140, 170, 200, 230, 270, 300, 330).forEach { h ->
                        val on = h == hue
                        Box(Modifier.size(40.dp).clip(androidx.compose.foundation.shape.CircleShape).background(hueColor(h, false)).border(if (on) 3.dp else 0.dp, t.tx, androidx.compose.foundation.shape.CircleShape)
                            .clickable(role = Role.Button) { hue = h }.semantics { contentDescription = "Colour $h" + if (on) ", selected" else "" }, contentAlignment = Alignment.Center) {
                            if (on) Icon(Icons.Rounded.Check, null, tint = t.tx, modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }
            if (c != null) TextAction("Delete category") { confirmDel = true }
        }
        Box(Modifier.padding(horizontal = 20.dp, vertical = 12.dp).navigationBarsPadding().imePadding()) {
            PrimaryButton(if (c == null) "Create category" else "Save changes", { vm.saveCategory((c ?: CategoryE(name = "", kind = kind, hue = hue, icon = icon)).copy(name = name.trim(), hue = hue, icon = icon)); onDone() }, enabled = name.isNotBlank() && !dup)
        }
    }
    if (confirmDel && c != null) AlertDialog(onDismissRequest = { confirmDel = false }, title = { Text("Delete ${c.name}?") },
        text = { Text(if (uses > 0) "$uses transactions use it. They stay, and show as Uncategorised. Its budget limit is removed." else "Its budget limit, if any, is removed.") },
        confirmButton = { TextButton({ vm.deleteCategory(c.id); confirmDel = false; onDone() }) { Text("Delete", color = t.warn) } },
        dismissButton = { TextButton({ confirmDel = false }) { Text("Cancel") } })
}
