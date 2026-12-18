@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.aevonex.pursio.ui.screens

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

// ---------------------------------------------------------------- Bills hub: bills, repeating items, debts
@Composable
fun BillsScreen(vm: MainVm, onBill: (String?) -> Unit, onPlan: (String?) -> Unit, onRepeat: (String?, String) -> Unit, onDebt: (String) -> Unit) {
    val t = PT.c
    val seg by vm.billsSeg.collectAsState()
    Column(Modifier.fillMaxSize().background(t.bg)) {
        SegPills(listOf("0" to "This month", "1" to "Repeating", "2" to "Debts"), seg.toString(), Modifier.padding(horizontal = 20.dp, vertical = 4.dp)) { vm.billsSeg.value = it.toInt() }
        when (seg) { 0 -> BillsPane(vm, onBill, onPlan); 1 -> RepeatPane(vm, onRepeat); else -> DebtsPane(vm, onDebt) }
    }
}

/** One line of the month: a bill, a one-off bill, or this month's EMI instalment, treated alike. */
private class DueRow(
    val key: String, val name: String, val amount: Long, val date: java.time.LocalDate, val tag: String,
    val bill: BillE?, val plan: InstalmentE?, val skipped: Boolean,
)

@Composable
private fun BillsPane(vm: MainVm, onEdit: (String?) -> Unit, onPlan: (String?) -> Unit) {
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
        val r = DueRow("b" + b.id, b.name, b.amountMinor, month.atDay(b.dueDay.coerceIn(1, 28)), if (b.onceMonth != 0) " \u00B7 One time" else "", b, null, skipped(b))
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
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp, 12.dp, 20.dp, 130.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Left to pay and paid so far, side by side with one bar under them (Copilot, Plum).
        item {
            PCard(gap = 10.dp) {
                Row(verticalAlignment = Alignment.Top) {
                    Column(Modifier.weight(1f)) {
                        Text("Left to pay", color = t.mut, style = MaterialTheme.typography.labelLarge)
                        Text(Money.format(leftSum, cur), color = t.tx, style = MaterialTheme.typography.headlineMedium, maxLines = 1)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Paid so far", color = t.mut, style = MaterialTheme.typography.labelLarge)
                        Text(Money.format(paidSum, cur), color = t.ok, style = MaterialTheme.typography.titleLarge, maxLines = 1)
                    }
                }
                if (total > 0) Meter(paidSum, (paidSum + leftSum).coerceAtLeast(1L), good = true)
                Text(if (total == 0) "Nothing tracked yet" else if (dueRows.isEmpty()) "Everything is paid. Nice." else "${dueRows.size} of $total to pay", color = t.mut, style = MaterialTheme.typography.bodyMedium)
            }
        }
        if (total == 0) item { EmptyState("No bills yet", "Add rent, internet, a phone plan or an EMI and Pursio keeps track of what is due.", "Add a bill") { onEdit(null) } }
        if (dueRows.isNotEmpty()) item { SectionLabel("Still to pay") }
        items(dueRows, key = { it.key }) { r ->
            val diff = java.time.temporal.ChronoUnit.DAYS.between(today, r.date).toInt()
            val late = diff < 0
            var menu by remember { mutableStateOf(false) }
            PCard(onClick = { if (r.bill != null) onEdit(r.bill.id) else onPlan(r.plan!!.id) }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    DayBadge(r.date.dayOfMonth, late)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(r.name, color = t.tx, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                        Text(
                            when { late -> "Overdue by ${-diff} ${if (-diff == 1) "day" else "days"}"; diff == 0 -> "Due today"; else -> "Due in $diff ${if (diff == 1) "day" else "days"}" } + r.tag,
                            color = if (late || diff == 0) t.warn else t.mut, style = MaterialTheme.typography.bodySmall, maxLines = 1,
                        )
                    }
                    Text(Money.format(r.amount, cur), color = t.tx, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                    // One tap to pay, which is what this screen is for. Skip hides in the menu.
                    IconButton({ if (r.bill != null) vm.payBill(r.bill) else vm.payInstalment(r.plan!!) }, Modifier.size(48.dp)) { Icon(Icons.Rounded.CheckCircle, "Mark ${r.name} paid", tint = t.priText) }
                    Box {
                        IconButton({ menu = true }, Modifier.size(40.dp)) { Icon(Icons.Rounded.MoreVert, "More for ${r.name}", tint = t.mut) }
                        DropdownMenu(menu, { menu = false }) {
                            if (r.bill != null) DropdownMenuItem({ Text("Skip this month") }, { menu = false; vm.skipBill(r.bill) })
                            DropdownMenuItem({ Text(if (r.bill != null) "Edit bill" else "Edit EMI") }, { menu = false; if (r.bill != null) onEdit(r.bill.id) else onPlan(r.plan!!.id) })
                        }
                    }
                }
            }
        }
        if (doneRows.isNotEmpty()) item { SectionLabel("Done this month") }
        items(doneRows, key = { "d" + it.key }) { r ->
            PCard(onClick = { if (r.bill != null) onEdit(r.bill.id) else onPlan(r.plan!!.id) }) {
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
}

/** The due day as a small tile, so the list reads like a calendar down the left edge. */
@Composable
private fun DayBadge(day: Int, late: Boolean, muted: Boolean = false) {
    val t = PT.c
    val fg = if (late) t.warn else if (muted) t.mut else t.priText
    Column(Modifier.size(48.dp).clip(SmallShape).background(fg.copy(alpha = .12f)), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text("$day", color = fg, style = MaterialTheme.typography.titleMedium)
        Text("due", color = fg, fontSize = 10.sp)
    }
}

@Composable
private fun RepeatPane(vm: MainVm, onEdit: (String?, String) -> Unit) {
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
                IconBadge(Icons.Rounded.Repeat, if (inc) t.ok else t.neg); Spacer(Modifier.width(12.dp))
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

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp, 12.dp, 20.dp, 130.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            PCard(gap = 6.dp) {
                Text("Every month", color = t.mut, style = MaterialTheme.typography.labelLarge)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Coming in", color = t.mut, style = MaterialTheme.typography.bodySmall)
                        Text(Money.format(inSum, cur), color = t.ok, style = MaterialTheme.typography.titleMedium)
                    }
                    Column(Modifier.weight(1f)) {
                        Text("Going out", color = t.mut, style = MaterialTheme.typography.bodySmall)
                        Text(Money.format(outSum, cur), color = t.tx, style = MaterialTheme.typography.titleMedium)
                    }
                }
                HorizontalDivider(color = t.line)
                val left = inSum - outSum
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(if (left >= 0) "Left over" else "Short", color = t.mut, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    Text(Money.format(kotlin.math.abs(left), cur), color = if (left >= 0) t.ok else t.neg, style = MaterialTheme.typography.titleMedium)
                }
            }
        }
        item { SectionLabel("Coming in") }
        items(income, key = { it.id }) { row(it) }
        item { TonalButton("Add monthly income", Icons.Rounded.Add, { onEdit(null, "income") }, Modifier.fillMaxWidth()) }

        item { SectionLabel("Going out") }
        items(out, key = { it.id }) { row(it) }
        item { TonalButton("Add a repeating expense", Icons.Rounded.Add, { onEdit(null, "expense") }, Modifier.fillMaxWidth()) }
    }
}

@Composable
private fun DebtsPane(vm: MainVm, onOpen: (String) -> Unit) {
    val t = PT.c
    val debts by vm.debts.collectAsState(); val pays by vm.debtPayments.collectAsState(); val cur = vm.settings.value.currency
    fun left(d: DebtE) = if (d.settled) 0L else (d.amountMinor - pays.filter { it.debtId == d.id }.sumOf { it.amountMinor }).coerceAtLeast(0)
    val owedToMe = debts.filter { it.direction == "lent" }.sumOf { left(it) }
    val iOwe = debts.filter { it.direction == "borrowed" }.sumOf { left(it) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp, 12.dp, 20.dp, 130.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { PCard { Row {
            Column(Modifier.weight(1f)) { Text("Owed to you", color = t.mut, style = MaterialTheme.typography.labelLarge); Text(Money.format(owedToMe, cur), color = t.ok, style = MaterialTheme.typography.titleLarge) }
            Column(Modifier.weight(1f)) { Text("You owe", color = t.mut, style = MaterialTheme.typography.labelLarge); Text(Money.format(iOwe, cur), color = t.neg, style = MaterialTheme.typography.titleLarge) }
        } } }
        item { PrimaryButton("Add a debt or loan", { onOpen("new") }) }
        if (debts.isEmpty()) item { EmptyState("Nothing here", "Track money you lent or borrowed, record each payment, and see it reach zero.") }
        items(debts.sortedBy { it.settled }, key = { it.id }) { d ->
            val rem = left(d); val paidSum = d.amountMinor - rem; val lent = d.direction == "lent"
            PCard(onClick = { onOpen(d.id) }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconBadge(if (lent) Icons.Rounded.CallMade else Icons.Rounded.CallReceived, if (lent) t.ok else t.neg); Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(d.person, color = t.tx, style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(4.dp))
                        Text((if (lent) "You lent" else "You borrowed") + (d.dueDate?.let { " \u00B7 back by ${shortDate(Dates.toDate(it))}" } ?: "") + if (d.settled) " \u00B7 settled" else "", color = t.mut, style = MaterialTheme.typography.bodySmall)
                    }
                    Text(Money.format(rem, cur), color = if (d.settled) t.mut else if (lent) t.ok else t.neg, style = MaterialTheme.typography.titleMedium)
                }
                if (!d.settled && paidSum > 0) { Spacer(Modifier.height(10.dp)); Meter(paidSum, d.amountMinor, good = true); Text("${Money.format(paidSum, cur)} of ${Money.format(d.amountMinor, cur)} paid back", color = t.mut, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp)) }
            }
        }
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
    var picking by rememberSaveable { mutableStateOf(false) }
    var payDialog by rememberSaveable { mutableStateOf(false) }
    var confirmDel by rememberSaveable { mutableStateOf(false) }
    val av = Money.parse(amt, cur)
    val pays = allPays.filter { it.debtId == id }
    val paidSum = pays.sumOf { it.amountMinor }
    val remaining = if (d == null) 0L else if (d.settled) 0L else (d.amountMinor - paidSum).coerceAtLeast(0)
    if (d == null && id != "new") { ScreenScaffold("Debt", onDone) { EmptyState("Not found", "It may have been deleted.") }; return }
    ScreenScaffold(if (d == null) "New debt or loan" else d.person, onDone) {
        if (editing) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(top = 4.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                SegPills(listOf("lent" to "I lent money", "borrowed" to "I borrowed"), dir) { dir = it }
                AmountHero(amt, { amt = it }, cur, if (dir == "lent") "They owe you" else "You owe them", if (dir == "lent") t.ok else t.neg, error = if (amt.isNotEmpty() && (av == null || av <= 0)) "Use a positive number" else null)
                FormCard("Who") { Field(who, { who = it }, "Person's name", leading = Icons.Rounded.Person) }
                FormCard("Pay back by (optional)") {
                    SegPills(listOf("none" to "No date", "pick" to (due?.let { shortDate(Dates.toDate(it)) } ?: "Pick a date")), if (due == null) "none" else "pick") { if (it == "none") due = null else picking = true }
                }
            }
            Box(Modifier.padding(horizontal = 20.dp, vertical = 12.dp).navigationBarsPadding().imePadding()) {
                PrimaryButton(if (d == null) "Save" else "Save changes", {
                    vm.saveDebt((d ?: DebtE(person = "", direction = dir, amountMinor = 0)).copy(person = who.trim(), direction = dir, amountMinor = av!!, dueDate = due, settled = d?.settled == true && av <= paidSum))
                    if (d == null) onDone() else editing = false
                }, enabled = who.isNotBlank() && av != null && av > 0)
            }
        } else if (d != null) {
            val lent = d.direction == "lent"
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(top = 4.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                FormCard {
                    Text(if (d.settled) "Settled" else if (lent) "${d.person} still owes you" else "You still owe ${d.person}", color = t.mut, style = MaterialTheme.typography.labelLarge)
                    Text(Money.format(remaining, cur), color = if (d.settled) t.ok else if (lent) t.ok else t.neg, style = MaterialTheme.typography.displayLarge.copy(fontSize = 44.sp))
                    Meter(if (d.settled) d.amountMinor else paidSum, d.amountMinor, good = true)
                    Text("${Money.format(if (d.settled) d.amountMinor else paidSum, cur)} of ${Money.format(d.amountMinor, cur)} paid back" + (d.dueDate?.let { " \u00B7 due ${shortDate(Dates.toDate(it))}" } ?: ""), color = t.mut, style = MaterialTheme.typography.bodyMedium)
                    if (!d.settled) { TonalButton(if (lent) "Record a payment received" else "Record a payment I made", Icons.Rounded.Add, { payDialog = true }); TextAction("Mark as fully paid") { vm.payDebt(d, remaining) } }
                    else TextAction("Reopen") { vm.saveDebt(d.copy(settled = false)) }
                }
                if (pays.isNotEmpty()) FormCard("Payments") {
                    pays.forEach { p ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) { Text(Money.format(p.amountMinor, cur), color = t.tx, style = MaterialTheme.typography.titleMedium); Text(shortDate(Dates.toDate(p.occurredAt)), color = t.mut, style = MaterialTheme.typography.bodySmall) }
                            TextAction("Remove") { vm.removeDebtPayment(d, p.id) }
                        }
                    }
                }
                Row { TextAction("Edit details") { editing = true }; Spacer(Modifier.weight(1f)); TextAction("Delete") { confirmDel = true } }
            }
        }
    }
    if (picking) {
        val ds = rememberDatePickerState(initialSelectedDateMillis = Dates.toPickerMillis(due ?: System.currentTimeMillis()))
        DatePickerDialog({ picking = false }, confirmButton = { TextButton({ ds.selectedDateMillis?.let { due = Dates.fromPickerMillis(it) }; picking = false }) { Text("OK") } },
            dismissButton = { TextButton({ picking = false }) { Text("Cancel") } }) { DatePicker(ds) }
    }
    if (payDialog && d != null) AmountDialog("Payment amount", cur, null, { payDialog = false }) { v -> if (v > 0) vm.payDebt(d, v.coerceAtMost(remaining)); payDialog = false }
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
    ScreenScaffold("Categories", onBack) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp, 4.dp, 20.dp, 32.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item { SegPills(listOf("expense" to "Expense", "income" to "Income"), kind) { kind = it } }
            item { PrimaryButton(if (kind == "income") "New income category" else "New expense category", { onOpen(if (kind == "income") "new-income" else "new") }) }
            items(cats.filter { it.kind == kind }, key = { it.id }) { c ->
                val n = txns.count { it.categoryId == c.id }
                PCard(onClick = { onOpen(c.id) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CatBubble(c, 44); Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) { Text(c.name, color = t.tx, style = MaterialTheme.typography.titleMedium); Text(if (n == 1) "1 transaction" else "$n transactions", color = t.mut, style = MaterialTheme.typography.bodySmall) }
                        Icon(Icons.Rounded.ChevronRight, null, tint = t.mut)
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- More
@Composable
fun MoreScreen(vm: MainVm, go: (String) -> Unit) {
    val t = PT.c
    val rev by vm.reviews.collectAsState()
    Column(Modifier.fillMaxSize().background(t.bg).verticalScroll(rememberScrollState()).padding(20.dp, 8.dp, 20.dp, 130.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        PCard {
            NavRow(Icons.Rounded.AccountBalanceWallet, "Accounts", "Cash, bank and cards") { go("accounts") }
            NavRow(Icons.AutoMirrored.Rounded.ReceiptLong, "Transactions", "Search, filter and edit") { go("txns") }
            NavRow(Icons.Rounded.MarkEmailUnread, "Needs review", if (rev.isEmpty()) "Nothing waiting" else "${rev.size} waiting") { go("review") }
            NavRow(Icons.Rounded.BarChart, "Reports", "Where your money went") { go("reports") }
            NavRow(Icons.Rounded.Category, "Categories", "Add and customise") { go("categories") }
            NavRow(Icons.Rounded.Group, "Split expenses", "Groups, shares and settling up") { go("split") }
            NavRow(Icons.Rounded.EventRepeat, "Instalment plans", "EMI, DPS and FDR") { go("plans") }
            NavRow(Icons.Rounded.AccountBalance, "Net worth", "All accounts, with your own exchange rates") { go("networth") }
        }
        PCard { NavRow(Icons.Rounded.AutoAwesome, "Pursio AI", "Chat, history and setup") { go("ai") } }
    }
}
