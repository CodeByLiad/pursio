@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.aevonex.pursio.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aevonex.pursio.MainVm
import com.aevonex.pursio.core.Dates
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material.icons.rounded.Add
import com.aevonex.pursio.data.RecurringE
import com.aevonex.pursio.core.Money
import com.aevonex.pursio.data.*
import com.aevonex.pursio.ui.components.*
import com.aevonex.pursio.ui.theme.PT
import com.aevonex.pursio.ui.theme.SmallShape
import com.aevonex.pursio.ui.theme.neg
import java.time.format.DateTimeFormatter

private fun shortDate(d: java.time.LocalDate) = d.format(DateTimeFormatter.ofPattern(if (d.year == Dates.today().year) "d MMM" else "d MMM yyyy"))

// ---------------------------------------------------------------- Bills, repeating items, debts
/** One line of the month: a bill, a one-off bill, or this month's EMI instalment, treated alike. */
private class DueRow(
    val key: String, val name: String, val amount: Long, val date: java.time.LocalDate, val tag: String,
    val bill: BillE?, val plan: InstalmentE?, val skipped: Boolean,
)

@Composable
fun BillsScreen(vm: MainVm, onBack: () -> Unit, onBill: (String?) -> Unit, onPlan: (String?) -> Unit) {
    val t = PT.c
    val cur = vm.settings.value.currency
    val bills by vm.bills.collectAsState()
    val plans by vm.instalments.collectAsState()
    val events by vm.billEvents.collectAsState()
    val today = Dates.today()
    val key = Dates.ymKey(today)
    val ym = java.time.YearMonth.from(today)
    fun skipped(b: BillE) = events.any { it.billId == b.id && it.monthKey == key && it.status == "skipped" }
    val dueRows = mutableListOf<DueRow>(); val doneRows = mutableListOf<DueRow>()
    bills.forEach { b ->
        val month = if (b.onceMonth != 0) java.time.YearMonth.of(b.onceMonth / 100, b.onceMonth % 100) else ym
        val r = DueRow("b" + b.id, b.name, b.amountMinor, month.atDay(b.dueDay.coerceIn(1, if (b.onceMonth != 0) month.lengthOfMonth() else 28)), if (b.onceMonth != 0) " \u00B7 One time" else "", b, null, skipped(b))
        if (b.dueIn(key)) dueRows += r else if (b.doneIn(key)) doneRows += r
    }
    plans.filter { it.kind == "emi" && it.paid < it.months || it.kind == "emi" && it.lastPaidMonth == key }.forEach { p ->
        val r = DueRow("p" + p.id, p.name, p.amountMinor, ym.atDay(p.dayOfMonth.coerceIn(1, 28)), " \u00B7 EMI ${(if (p.lastPaidMonth == key) p.paid else p.paid + 1).coerceAtMost(p.months)} of ${p.months}", null, p, false)
        if (p.lastPaidMonth == key) doneRows += r else dueRows += r
    }
    dueRows.sortBy { it.date }; doneRows.sortBy { it.date }
    val total = dueRows.size + doneRows.size
    val paidSum = doneRows.filter { !it.skipped }.sumOf { it.amount }
    val leftSum = dueRows.sumOf { it.amount }
    var calendar by rememberSaveable { mutableStateOf(false) }
    var picked by rememberSaveable { mutableStateOf<Int?>(null) }
    val thisMonth = (dueRows + doneRows).filter { java.time.YearMonth.from(it.date) == ym }
    val shownDue = dueRows.filter { !calendar || picked == null || (java.time.YearMonth.from(it.date) == ym && it.date.dayOfMonth == picked) }
    val shownDone = doneRows.filter { !calendar || picked == null || (java.time.YearMonth.from(it.date) == ym && it.date.dayOfMonth == picked) }
    ScreenScaffold("Bills", onBack) {
    LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(16.dp, 4.dp, 16.dp, 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Left to pay and paid so far, side by side with one bar under them (Copilot, Plum).
        item {
            HeroTile("Unpaid", Money.format(leftSum, cur),
                if (total == 0) "Nothing tracked yet" else if (dueRows.isEmpty()) "Everything is paid. Paid ${Money.format(paidSum, cur)}." else "${dueRows.size} of $total to pay \u00B7 paid ${Money.format(paidSum, cur)}",
                if (total > 0) paidSum.toFloat() / (paidSum + leftSum).coerceAtLeast(1L) else null)
        }
        if (total == 0) item { EmptyState("No bills yet", "Add rent, internet, a phone plan or an EMI and Pursio keeps track of what is due.", "New bill") { onBill(null) } }
        if (total > 0) item {
            Row { Spacer(Modifier.weight(1f)); TextAction(if (calendar) "Hide calendar" else "Show calendar") { calendar = !calendar; picked = null } }
            if (calendar) BillCalendar(ym, today.dayOfMonth, thisMonth.filter { r -> dueRows.any { it.key == r.key } }.map { it.date.dayOfMonth }.toSet(),
                thisMonth.filter { r -> doneRows.any { it.key == r.key } }.map { it.date.dayOfMonth }.toSet(), picked) { d -> picked = if (picked == d) null else d }
        }
        if (calendar && picked != null && shownDue.isEmpty() && shownDone.isEmpty()) item { Text("Nothing due on the ${Dates.ordinal(picked!!)}.", color = t.mut) }
        if (shownDue.isNotEmpty()) item { SectionLabel("Still to pay") }
        items(shownDue, key = { it.key }) { r ->
            val diff = java.time.temporal.ChronoUnit.DAYS.between(today, r.date).toInt()
            val late = diff < 0
            var menu by remember { mutableStateOf(false) }
            PCard(onClick = { if (r.bill != null) onBill(r.bill.id) else onPlan(r.plan!!.id) }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    DayBadge(r.date.dayOfMonth, late)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(r.name, color = t.tx, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                        Text(
                            when { late -> "Late by ${-diff} ${if (-diff == 1) "day" else "days"}"; diff == 0 -> "Due today"; else -> "Due in $diff ${if (diff == 1) "day" else "days"}" } + r.tag,
                            color = if (late || diff == 0) t.warn else t.mut, style = MaterialTheme.typography.bodySmall, maxLines = 2,
                        )
                    }
                    Text(Money.format(r.amount, cur), color = t.tx, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                    // One tap to pay, which is what this screen is for. Skip hides in the menu.
                    IconButton({ if (r.bill != null) vm.payBill(r.bill) else vm.payInstalment(r.plan!!) }, Modifier.size(48.dp)) { Icon(Icons.Rounded.CheckCircle, "Mark ${r.name} paid", tint = t.priText) }
                    Box {
                        IconButton({ menu = true }, Modifier.size(40.dp)) { Icon(Icons.Rounded.MoreVert, "More for ${r.name}", tint = t.mut) }
                        DropdownMenu(menu, { menu = false }) {
                            if (r.bill != null) DropdownMenuItem({ Text("Skip") }, { menu = false; vm.skipBill(r.bill) })
                            DropdownMenuItem({ Text(if (r.bill != null) "Edit bill" else "Edit EMI") }, { menu = false; if (r.bill != null) onBill(r.bill.id) else onPlan(r.plan!!.id) })
                        }
                    }
                }
            }
        }
        if (shownDone.isNotEmpty()) item { SectionLabel("Done this month") }
        items(shownDone, key = { "d" + it.key }) { r ->
            PCard(onClick = { if (r.bill != null) onBill(r.bill.id) else onPlan(r.plan!!.id) }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    DayBadge(r.date.dayOfMonth, false, muted = true)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(r.name, color = t.mut, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(if (r.skipped) Icons.Rounded.SkipNext else Icons.Rounded.Check, null, tint = if (r.skipped) t.mut else t.ok, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text((if (r.skipped) "Skipped" else "Paid") + r.tag, color = if (r.skipped) t.mut else t.ok, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    Text(Money.format(r.amount, cur), color = t.mut, style = MaterialTheme.typography.bodyMedium, maxLines = 1)
                }
            }
        }
    }
    BottomAction("New bill") { onBill(null) }
    }
}

/** This month at a glance: a dot under each day something is due, filled while it is still unpaid. */
@Composable
private fun BillCalendar(month: java.time.YearMonth, today: Int, due: Set<Int>, done: Set<Int>, picked: Int?, onPick: (Int) -> Unit) {
    val t = PT.c
    val cells: List<Int?> = List(month.atDay(1).dayOfWeek.value - 1) { null } + (1..month.lengthOfMonth()).toList()
    PCard(gap = 4.dp) {
        Row { listOf("M", "T", "W", "T", "F", "S", "S").forEach { Text(it, color = t.mut, style = MaterialTheme.typography.labelMedium, textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.weight(1f)) } }
        cells.chunked(7).forEach { week ->
            Row {
                (0 until 7).forEach { i ->
                    val d = week.getOrNull(i)
                    if (d == null) Spacer(Modifier.weight(1f)) else {
                        val state = if (d in due) ", bill due" else if (d in done) ", bill paid" else ""
                        Column(Modifier.weight(1f).heightIn(min = 48.dp).clip(RoundedCornerShape(12.dp)).background(if (picked == d) t.pri.copy(alpha = .18f) else androidx.compose.ui.graphics.Color.Transparent)
                            .clickable(role = androidx.compose.ui.semantics.Role.Button) { onPick(d) }.semantics { contentDescription = "Day $d$state" },
                            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                            Text(d.toString(), color = if (d == today) t.priText else t.tx, fontWeight = if (d == today) androidx.compose.ui.text.font.FontWeight.ExtraBold else null, style = MaterialTheme.typography.bodyMedium)
                            Box(Modifier.size(6.dp).clip(androidx.compose.foundation.shape.CircleShape).background(if (d in due) t.warn else if (d in done) t.line else androidx.compose.ui.graphics.Color.Transparent))
                        }
                    }
                }
            }
        }
    }
}

/** The due day as a small tile, so the list reads like a calendar down the left edge. */
@Composable
private fun DayBadge(day: Int, late: Boolean, muted: Boolean = false) {
    val t = PT.c
    val fg = if (late) t.warn else if (muted) t.mut else t.priText
    Column(Modifier.size(48.dp).clip(SmallShape).background(fg.copy(alpha = .12f)), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text("$day", color = fg, style = MaterialTheme.typography.titleMedium)
        Text("due", color = fg, fontSize = 11.sp)
    }
}

@Composable
fun RepeatScreen(vm: MainVm, onBack: () -> Unit, onEdit: (String?, String) -> Unit) {
    val t = PT.c
    // One list holding both sides of the month, which is how Quicken, Origin and Monarch all do
    // it: income reads green and signed, expenses plain, and the two are never kept apart in
    // places that then have to be kept in step with each other. Each section adds its own kind,
    // so arriving from "Coming in" never asks you to say income a second time.
    val list by vm.recurring.collectAsState()
    val cur = vm.settings.value.currency
    val income = list.filter { it.kind == "income" }
    val out = list.filter { it.kind != "income" }
    val inSum = income.sumOf { it.amountMinor }
    val outSum = out.sumOf { it.amountMinor }

    @Composable
    fun row(r: RecurringE) {
        val inc = r.kind == "income"
        PCard(onClick = { onEdit(r.id, r.kind) }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                LetterCoin(r.merchant.ifBlank { if (inc) "Income" else "Expense" }); Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(r.merchant.ifBlank { if (inc) "Income" else "Expense" }, color = t.tx, style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(4.dp))
                    val ended = r.endsOn > 0 && r.endsOn < Dates.today().toEpochDay()
                    Text("Every month on the ${Dates.ordinal(r.dayOfMonth)}" + (if (ended) " · Ended" else if (r.askFirst) " · asks you first" else " · adds itself") +
                        (if (!ended && r.endsOn > 0) " · ends " + java.time.LocalDate.ofEpochDay(r.endsOn).format(java.time.format.DateTimeFormatter.ofPattern("MMM yyyy")) else ""), color = t.mut, style = MaterialTheme.typography.bodySmall)
                }
                Text(
                    Money.format(if (inc) r.amountMinor else -r.amountMinor, cur, signed = inc),
                    color = if (inc) t.ok else t.neg, style = MaterialTheme.typography.titleMedium,
                )
            }
        }
    }

    ScreenScaffold("Recurring", onBack) {
    LazyColumn(Modifier.weight(1f).navigationBarsPadding(), contentPadding = PaddingValues(16.dp, 4.dp, 16.dp, 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            val left = inSum - outSum
            HeroTile("Coming in each month", Money.format(inSum, cur),
                "Going out ${Money.format(outSum, cur)} \u00B7 ${if (left >= 0) "left over" else "short"} ${Money.format(kotlin.math.abs(left), cur)}")
        }
        item { SectionLabel("Coming in") }
        items(income, key = { it.id }) { row(it) }
        item { TonalButton("Add monthly income", Icons.Rounded.Add, { onEdit(null, "income") }, Modifier.fillMaxWidth()) }

        item { SectionLabel("Going out") }
        items(out, key = { it.id }) { row(it) }
        item { TonalButton("Add a repeating expense", Icons.Rounded.Add, { onEdit(null, "expense") }, Modifier.fillMaxWidth()) }
    }
    }
}

@Composable
fun DebtsScreen(vm: MainVm, onBack: () -> Unit, onOpen: (String) -> Unit) {
    val t = PT.c
    val debts by vm.debts.collectAsState(); val pays by vm.debtPayments.collectAsState(); val cur = vm.settings.value.currency
    fun left(d: DebtE) = if (d.settled) 0L else (d.amountMinor - pays.filter { it.debtId == d.id }.sumOf { it.amountMinor }).coerceAtLeast(0)
    val owedToMe = debts.filter { it.direction == "lent" }.sumOf { left(it) }
    val iOwe = debts.filter { it.direction == "borrowed" }.sumOf { left(it) }
    ScreenScaffold("Debts", onBack) {
    LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(16.dp, 4.dp, 16.dp, 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { HeroTile("Owed to you", Money.format(owedToMe, cur), "You owe ${Money.format(iOwe, cur)}") }
        if (debts.isEmpty()) item { EmptyState("Nothing here", "Track money you lent or borrowed, record each payment, and see it reach zero.") }
        items(debts.sortedBy { it.settled }, key = { it.id }) { d ->
            val rem = left(d); val paidSum = d.amountMinor - rem; val lent = d.direction == "lent"
            PCard(onClick = { onOpen(d.id) }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    LetterCoin(d.person); Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(d.person, color = t.tx, style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(4.dp))
                        Text((if (lent) "You lent" else "You borrowed") + (d.dueDate?.let { " \u00B7 back by ${shortDate(Dates.toDate(it))}" } ?: "") + if (d.settled) " \u00B7 settled" else "", color = t.mut, style = MaterialTheme.typography.bodySmall)
                    }
                    Text(Money.format(rem, cur), color = if (d.settled) t.mut else if (lent) t.ok else t.neg, style = MaterialTheme.typography.titleMedium)
                }
                if (!d.settled && paidSum > 0) { Spacer(Modifier.height(8.dp)); Meter(paidSum, d.amountMinor, good = true); Text("${Money.format(paidSum, cur)} of ${Money.format(d.amountMinor, cur)} paid back", color = t.mut, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp)) }
            }
        }
    }
    BottomAction("Add a debt or loan") { onOpen("new") }
    }
}

// ---------------------------------------------------------------- One debt: form when new, tracker when it exists
@Composable
fun DebtScreen(vm: MainVm, id: String, onDone: () -> Unit) {
    val t = PT.c
    val cur = vm.settings.value.currency
    val debts by vm.debts.collectAsState(); val allPays by vm.debtPayments.collectAsState()
    val d = debts.firstOrNull { it.id == id }
    var editing by rememberSaveable { mutableStateOf(d == null) }
    var dir by rememberSaveable { mutableStateOf(d?.direction ?: "lent") }
    var who by rememberSaveable { mutableStateOf(d?.person ?: "") }
    var amt by rememberSaveable { mutableStateOf(d?.let { Money.plain(it.amountMinor, cur) } ?: "") }
    var due by rememberSaveable { mutableStateOf(d?.dueDate) }
    var payDialog by rememberSaveable { mutableStateOf(false) }
    // Which account the money moves through; none means only the debt is recorded.
    val accounts by vm.accounts.collectAsState()
    val homeAccounts = accounts.filter { it.currency == cur }
    var from by rememberSaveable { mutableStateOf<String?>(null) }
    var payAll by rememberSaveable { mutableStateOf(false) }
    var confirmDel by rememberSaveable { mutableStateOf(false) }
    val av = Money.parse(amt, cur)
    val pays = allPays.filter { it.debtId == id }
    val paidSum = pays.sumOf { it.amountMinor }
    val remaining = if (d == null) 0L else if (d.settled) 0L else (d.amountMinor - paidSum).coerceAtLeast(0)
    if (d == null && id != "new") { ScreenScaffold("Debt", onDone) { EmptyState("Not found", "It may have been deleted.") }; return }
    ScreenScaffold(if (d == null) "New debt or loan" else d.person, onDone) {
        if (editing) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(top = 4.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                SegPills(listOf("lent" to "I lent money", "borrowed" to "I borrowed"), dir) { dir = it }
                AmountHero(amt, { amt = it }, cur, if (dir == "lent") "They owe you" else "You owe them", if (dir == "lent") t.ok else t.neg, error = if (amt.isNotEmpty() && (av == null || av <= 0)) "Use a positive number" else null)
                FormCard("Who") { Field(who, { who = it }, "Person's name", leading = Icons.Rounded.Person) }
                if (d == null && homeAccounts.isNotEmpty()) FormCard(if (dir == "lent") "Take it from" else "Put it into") {
                    AccountChips(homeAccounts, from) { from = it }
                }
                FormCard("Pay back by (optional)") {
                    DateField("Pay back on", due?.let { Dates.toDate(it) }, { d -> due = Dates.fromPickerMillis(d.atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli()) }, empty = "No date", onClear = { due = null })
                }
            }
            Box(Modifier.padding(horizontal = 16.dp, vertical = 12.dp).navigationBarsPadding().imePadding()) {
                PrimaryButton(if (d == null) "Save" else "Save changes", {
                    vm.saveDebt((d ?: DebtE(person = "", direction = dir, amountMinor = 0)).copy(person = who.trim(), direction = dir, amountMinor = av!!, dueDate = due, settled = d?.settled == true && av <= paidSum), if (d == null) from else null)
                    if (d == null) onDone() else editing = false
                }, enabled = who.isNotBlank() && av != null && av > 0)
            }
        } else if (d != null) {
            val lent = d.direction == "lent"
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(top = 4.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                FormCard {
                    Text(if (d.settled) "Settled" else if (lent) "${d.person} still owes you" else "You still owe ${d.person}", color = t.mut, style = MaterialTheme.typography.labelLarge)
                    Text(Money.format(remaining, cur), color = if (d.settled) t.ok else if (lent) t.ok else t.neg, style = MaterialTheme.typography.displayLarge.copy(fontSize = 48.sp))
                    Meter(if (d.settled) d.amountMinor else paidSum, d.amountMinor, good = true)
                    Text("${Money.format(if (d.settled) d.amountMinor else paidSum, cur)} of ${Money.format(d.amountMinor, cur)} paid back" + (d.dueDate?.let { " \u00B7 due ${shortDate(Dates.toDate(it))}" } ?: ""), color = t.mut, style = MaterialTheme.typography.bodyMedium)
                    if (!d.settled) { TonalButton("Add payment", Icons.Rounded.Add, { payAll = false; payDialog = true }); TextAction("Mark as fully paid") { payAll = true; payDialog = true } }
                    else TextAction("Reopen") { vm.saveDebt(d.copy(settled = false)) }
                }
                if (pays.isNotEmpty()) FormCard("Payments") {
                    pays.forEach { p ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) { Text(Money.format(p.amountMinor, cur), color = t.tx, style = MaterialTheme.typography.titleMedium); Text(shortDate(Dates.toDate(p.occurredAt)), color = t.mut, style = MaterialTheme.typography.bodySmall) }
                            var confirm by remember(p.id) { mutableStateOf(false) }
                            TextAction("Remove") { confirm = true }
                            if (confirm) ConfirmDialog("Remove this payment?", "${Money.format(p.amountMinor, cur)} becomes owed again.", "Remove", { confirm = false }) { vm.removeDebtPayment(d, p.id) }
                        }
                    }
                }
                Row { TextAction("Edit details") { editing = true }; Spacer(Modifier.weight(1f)); TextAction("Delete") { confirmDel = true } }
            }
        }
    }
    if (payDialog && d != null) {
        var text by rememberSaveable { mutableStateOf(if (payAll) Money.plain(remaining, cur) else "") }
        val v = Money.parse(text, cur)
        AlertDialog(onDismissRequest = { payDialog = false }, title = { Text("Payment") }, text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Field(text, { text = it }, "Amount", keyboard = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal))
                if (homeAccounts.isNotEmpty()) {
                    Text(if (d.direction == "lent") "Put it into" else "Take it from", style = MaterialTheme.typography.labelLarge)
                    AccountChips(homeAccounts, from) { from = it }
                }
            }
        }, confirmButton = { TextButton({ vm.payDebt(d, v!!.coerceAtMost(remaining), from); payDialog = false }, enabled = v != null && v > 0) { Text("Save") } },
            dismissButton = { TextButton({ payDialog = false }) { Text("Cancel") } })
    }
    if (confirmDel && d != null) AlertDialog(onDismissRequest = { confirmDel = false }, title = { Text("Delete this entry?") }, text = { Text("${d.person} and its payment history are removed.") },
        confirmButton = { TextButton({ vm.deleteDebt(d.id); confirmDel = false; onDone() }) { Text("Delete", color = t.warn) } },
        dismissButton = { TextButton({ confirmDel = false }) { Text("Cancel") } })
}

// ---------------------------------------------------------------- Categories
@Composable
fun CategoriesScreen(vm: MainVm, onBack: () -> Unit, onOpen: (String) -> Unit) {
    val t = PT.c
    val cats by vm.categories.collectAsState(); val txns by vm.allTxns.collectAsState()
    var kind by rememberSaveable { mutableStateOf("expense") }
    ScreenScaffold("Tags", onBack) {
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(16.dp, 4.dp, 16.dp, 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item { SegPills(listOf("expense" to "Expense", "income" to "Income"), kind) { kind = it } }
            items(cats.filter { it.kind == kind }, key = { it.id }) { c ->
                val n = txns.count { it.categoryId == c.id }
                PCard(onClick = { onOpen(c.id) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CatBubble(c, 44); Spacer(Modifier.width(16.dp))
                        Column(Modifier.weight(1f)) { Text(c.name, color = t.tx, style = MaterialTheme.typography.titleMedium); Text(if (n == 1) "1 entry" else "$n entries", color = t.mut, style = MaterialTheme.typography.bodySmall) }
                        Icon(Icons.Rounded.ChevronRight, null, tint = t.mut)
                    }
                }
            }
        }
        BottomAction(if (kind == "income") "New income tag" else "New expense tag") { onOpen(if (kind == "income") "new-income" else "new") }
    }
}

// ---------------------------------------------------------------- Full menu
@Composable
fun MoreScreen(vm: MainVm, onBack: () -> Unit, go: (String) -> Unit) {
    val t = PT.c
    val rev by vm.reviews.collectAsState()
    val items = listOf(
        "Accounts" to "accounts", "Entries" to "txns", "Bills" to "bills", "EMI / Deposits" to "plans",
        "Recurring" to "repeating", "Debts" to "debts", "Split" to "split", "Budget" to "budgets",
        "Goals" to "savings", "Tags" to "categories", "Net worth" to "networth", "Reports" to "reports",
        "Review" to "review", "Ask AI" to "ai", "Settings" to "settings",
    )
    ScreenScaffold("All features", onBack) {
        LazyColumn(Modifier.weight(1f).navigationBarsPadding(), contentPadding = PaddingValues(16.dp, 4.dp, 16.dp, 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(items, key = { it.second }) { (name, route) ->
                PCard(onClick = { go(route) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(t.pri.copy(alpha = .12f)), contentAlignment = Alignment.Center) {
                            Icon(featureIcon(route), null, tint = t.priText, modifier = Modifier.size(22.dp))
                        }
                        Spacer(Modifier.width(12.dp))
                        Text(name, color = t.tx, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        if (route == "review" && rev.isNotEmpty()) Text("${rev.size} waiting", color = t.mut, style = MaterialTheme.typography.bodySmall)
                        Icon(Icons.Rounded.ChevronRight, null, tint = t.mut)
                    }
                }
            }
        }
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun AccountChips(accounts: List<com.aevonex.pursio.data.AccountE>, chosen: String?, onPick: (String?) -> Unit) {
    androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        com.aevonex.pursio.ui.components.Chip(chosen == null, { onPick(null) }, { Text("No account") })
        accounts.forEach { a -> com.aevonex.pursio.ui.components.Chip(chosen == a.id, { onPick(a.id) }, { Text(a.name) }) }
    }
}

private fun featureIcon(route: String) = when (route) {
    "accounts" -> Icons.Rounded.AccountBalanceWallet
    "txns" -> Icons.Rounded.ReceiptLong
    "bills" -> Icons.Rounded.Receipt
    "plans" -> Icons.Rounded.AccountBalance
    "repeating" -> Icons.Rounded.Repeat
    "debts" -> Icons.Rounded.Handshake
    "split" -> Icons.Rounded.Group
    "budgets" -> Icons.Rounded.PieChart
    "savings" -> Icons.Rounded.Savings
    "categories" -> Icons.Rounded.Sell
    "networth" -> Icons.Rounded.TrendingUp
    "reports" -> Icons.Rounded.BarChart
    "review" -> Icons.Rounded.Inbox
    "ai" -> Icons.Rounded.AutoAwesome
    else -> Icons.Rounded.Settings
}
