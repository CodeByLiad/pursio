@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.jinatra.pursio.ui.screens

import androidx.compose.runtime.saveable.rememberSaveable
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.jinatra.pursio.MainVm
import com.jinatra.pursio.core.Dates
import com.jinatra.pursio.core.Money
import com.jinatra.pursio.data.*
import com.jinatra.pursio.ui.components.*
import com.jinatra.pursio.ui.theme.PT
import com.jinatra.pursio.ui.theme.neg
import kotlinx.coroutines.launch
import java.io.File
import java.time.YearMonth

// ---------------------------------------------------------------- Bills
@Composable
fun BillsScreen(vm: MainVm, onEdit: (String?) -> Unit) {
    val t = PT.c
    val cur = vm.settings.value.currency
    val bills by vm.bills.collectAsState()
    val key = Dates.ymKey(Dates.today())
    val due = bills.filter { it.lastPaidMonth != key }.sortedBy { it.dueDay }
    val paid = bills.filter { it.lastPaidMonth == key }
    val today = Dates.today().dayOfMonth
    LazyColumn(Modifier.fillMaxSize().background(t.bg).statusBarsPadding(), contentPadding = PaddingValues(20.dp, 8.dp, 20.dp, 130.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { Text("Bills", color = t.tx, style = MaterialTheme.typography.headlineMedium) }
        item { Text("${Money.format(due.sumOf { it.amountMinor }, cur)} still due this month", color = t.mut, style = MaterialTheme.typography.bodyLarge) }
        if (bills.isEmpty()) item { PCard { EmptyState("No bills yet", "Add rent, internet or a subscription and Pursio reminds you.", "Add a bill") { onEdit(null) } } }
        item { if (due.isNotEmpty()) SectionLabel("Due") }
        items(due, key = { it.id }) { b ->
            val late = b.dueDay < today
            PCard(onClick = { onEdit(b.id) }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(b.name, color = t.tx, style = MaterialTheme.typography.titleMedium)
                        Text(if (late) "Was due on the ${ordinal(b.dueDay)}" else "Due on the ${ordinal(b.dueDay)}", color = if (late) t.warn else t.mut, style = MaterialTheme.typography.bodySmall)
                    }
                    Text(Money.format(b.amountMinor, cur), color = t.tx, style = MaterialTheme.typography.titleMedium)
                }
                Spacer(Modifier.height(8.dp))
                GhostButton("Mark paid", { vm.payBill(b) }, Modifier.fillMaxWidth())
            }
        }
        item { if (paid.isNotEmpty()) SectionLabel("Paid this month") }
        items(paid, key = { "p" + it.id }) { b ->
            PCard(onClick = { onEdit(b.id) }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Check, null, tint = t.ok); Spacer(Modifier.width(10.dp))
                    Text(b.name, color = t.tx, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    Text(Money.format(b.amountMinor, cur), color = t.mut, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        item { GhostButton("Add a bill", { onEdit(null) }, Modifier.fillMaxWidth()) }
    }
}
private fun ordinal(n: Int) = Dates.ordinal(n)

@Composable
fun BillEditScreen(vm: MainVm, id: String?, onDone: () -> Unit) {
    val cur = vm.settings.value.currency
    val bills by vm.bills.collectAsState()
    val b = bills.firstOrNull { it.id == id }
    var name by rememberSaveable { mutableStateOf(b?.name ?: "") }
    var amt by rememberSaveable { mutableStateOf(b?.let { Money.plain(it.amountMinor, cur) } ?: "") }
    var day by rememberSaveable { mutableStateOf(b?.dueDay?.toString() ?: "") }
    val av = Money.parse(amt, cur); val dv = day.toIntOrNull()
    ScreenScaffold(if (b == null) "New bill" else b.name, onDone) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Field(name, { name = it }, "Name")
            Field(amt, { amt = it }, "Amount ($cur)", keyboard = KeyboardOptions(keyboardType = KeyboardType.Decimal), isError = amt.isNotEmpty() && av == null)
            Field(day, { day = it.filter(Char::isDigit).take(2) }, "Day of the month (1 to 28)", keyboard = KeyboardOptions(keyboardType = KeyboardType.Number), isError = day.isNotEmpty() && (dv == null || dv !in 1..28))
            PrimaryButton("Save", { vm.saveBill((b ?: BillE(name = "", amountMinor = 0, dueDay = 1, categoryId = "c-bills")).copy(name = name.trim(), amountMinor = av!!, dueDay = dv!!)); onDone() },
                enabled = name.isNotBlank() && av != null && av > 0 && dv != null && dv in 1..28)
            if (b != null) TextAction("Delete bill") { vm.deleteBill(b.id); onDone() }
        }
    }
}

// ---------------------------------------------------------------- More hub
@Composable
fun MoreScreen(vm: MainVm, go: (String) -> Unit) {
    val t = PT.c
    val rev by vm.reviews.collectAsState()
    Column(Modifier.fillMaxSize().background(t.bg).statusBarsPadding().verticalScroll(rememberScrollState()).padding(20.dp, 8.dp, 20.dp, 130.dp)) {
        Text("More", color = t.tx, style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(12.dp))
        PCard {
            NavRow(Icons.Rounded.AccountBalanceWallet, "Accounts", "Cash, bank and cards") { go("accounts") }
            NavRow(Icons.AutoMirrored.Rounded.ReceiptLong, "Transactions", "Search and edit") { go("txns") }
            NavRow(Icons.Rounded.MarkEmailUnread, "Needs review", if (rev.isEmpty()) "Nothing waiting" else "${rev.size} waiting") { go("review") }
            NavRow(Icons.Rounded.BarChart, "Reports", "Where your money went") { go("reports") }
            NavRow(Icons.Rounded.Repeat, "Repeating", "Salary, rent and other monthly items") { go("repeating") }
            NavRow(Icons.Rounded.Group, "Split expenses", "Groups, shares and settling up") { go("split") }
            NavRow(Icons.Rounded.Handshake, "Debts and loans", "Lent and borrowed") { go("debts") }
        }
        Spacer(Modifier.height(12.dp))
        PCard {
            NavRow(Icons.Rounded.AutoAwesome, "Pursio AI", "Plan with your own key or a local model") { go("ai") }
            NavRow(Icons.Rounded.Settings, "Settings", "Theme, lock, data") { go("settings") }
            NavRow(Icons.Rounded.PrivacyTip, "Privacy policy", "What stays on this phone") { go("privacy") }
            NavRow(Icons.Rounded.Favorite, "Support Pursio", "Free and open source") { go("support") }
        }
    }
}

// ---------------------------------------------------------------- Accounts
@Composable
fun AccountsScreen(vm: MainVm, onBack: () -> Unit) {
    val t = PT.c
    val accts by vm.accounts.collectAsState(); val bal by vm.balances.collectAsState()
    var add by rememberSaveable { mutableStateOf(false) }
    ScreenScaffold("Accounts", onBack) {
        Column(Modifier.padding(horizontal = 20.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            val groups = accts.groupBy { it.currency }
            groups.forEach { (cur, list) ->
                Text("Total in $cur", color = t.mut, style = MaterialTheme.typography.labelLarge)
                Text(Money.format(list.sumOf { bal[it.id] ?: 0L }, cur), color = t.tx, style = MaterialTheme.typography.headlineMedium)
            }
            accts.forEach { a ->
                PCard { Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) { Text(a.name, color = t.tx, style = MaterialTheme.typography.titleMedium); Text(a.type.replaceFirstChar { it.uppercase() } + " \u00B7 " + a.currency, color = t.mut, style = MaterialTheme.typography.bodySmall) }
                    Text(Money.format(bal[a.id] ?: 0, a.currency), color = t.tx, style = MaterialTheme.typography.titleMedium)
                } }
            }
            GhostButton("Add an account", { add = true }, Modifier.fillMaxWidth())
        }
    }
    if (add) AddAccountDialog(vm.settings.value.currency, { add = false }) { vm.saveAccount(it); add = false }
}

@Composable
private fun AddAccountDialog(defCur: String, onDismiss: () -> Unit, onSave: (AccountE) -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }; var cur by rememberSaveable { mutableStateOf(defCur) }; var open by rememberSaveable { mutableStateOf("") }
    var type by rememberSaveable { mutableStateOf("bank") }
    val ov = if (open.isBlank()) 0L else Money.parse(open, cur)
    AlertDialog(onDismissRequest = onDismiss, title = { Text("New account") }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Field(name, { name = it }, "Name")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf("cash", "bank", "card", "wallet").forEach { Chip(type == it, { type = it }, { Text(it) }) } }
            Field(cur, { cur = it.uppercase().take(3) }, "Currency code")
            Field(open, { open = it }, "Opening balance", keyboard = KeyboardOptions(keyboardType = KeyboardType.Decimal), isError = ov == null)
        }
    }, confirmButton = { TextButton({ onSave(AccountE(name = name.trim(), type = type, currency = cur, openingMinor = ov ?: 0)) }, enabled = name.isNotBlank() && cur.length == 3 && ov != null) { Text("Save") } },
        dismissButton = { TextButton(onDismiss) { Text("Cancel") } })
}

// ---------------------------------------------------------------- Review queue
@Composable
fun ReviewScreen(vm: MainVm, onBack: () -> Unit) {
    val t = PT.c
    val rev by vm.reviews.collectAsState(); val cats by vm.categories.collectAsState()
    val cur = vm.settings.value.currency
    ScreenScaffold("Needs review", onBack) {
        LazyColumn(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
            if (rev.isEmpty()) item { EmptyState("All clear", "Messages Pursio could not read with confidence show up here.") }
            items(rev, key = { it.id }) { r ->
                var cat by rememberSaveable { mutableStateOf<String?>(null) }
                PCard {
                    Text(r.merchant, color = t.tx, style = MaterialTheme.typography.titleMedium)
                    Text((if (r.amountMinor < 0) "+" else "") + Money.format(kotlin.math.abs(r.amountMinor), cur) + " \u00B7 from ${if (r.source == "sms") "an SMS" else "a ${r.source}"}", color = if (r.amountMinor < 0) t.ok else t.neg, style = MaterialTheme.typography.bodyMedium)
                    Text("\u201C${r.rawText}\u201D", color = t.mut, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(vertical = 6.dp))
                    @OptIn(ExperimentalLayoutApi::class)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { cats.filter { it.kind == if (r.amountMinor < 0) "income" else "expense" }.forEach { c -> Chip(cat == c.id, { cat = c.id }, { Text(c.name) }, Modifier.heightIn(min = 48.dp)) } }
                    Row { TextAction("Ignore") { vm.dismissReview(r.id) }; Spacer(Modifier.weight(1f)); TextAction(if (r.amountMinor < 0) "Add income" else "Add expense") { vm.acceptReview(r, cat) } }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- Debts
@Composable
fun DebtsScreen(vm: MainVm, onBack: () -> Unit) {
    val t = PT.c
    val debts by vm.debts.collectAsState(); val cur = vm.settings.value.currency
    var add by rememberSaveable { mutableStateOf(false) }
    val owedToMe = debts.filter { !it.settled && it.direction == "lent" }.sumOf { it.amountMinor }
    val iOwe = debts.filter { !it.settled && it.direction == "borrowed" }.sumOf { it.amountMinor }
    ScreenScaffold("Debts and loans", onBack) {
        Column(Modifier.padding(horizontal = 20.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            PCard { Row { Column(Modifier.weight(1f)) { Text("Owed to you", color = t.mut, style = MaterialTheme.typography.labelLarge); Text(Money.format(owedToMe, cur), color = t.ok, style = MaterialTheme.typography.titleLarge) }
                Column(Modifier.weight(1f)) { Text("You owe", color = t.mut, style = MaterialTheme.typography.labelLarge); Text(Money.format(iOwe, cur), color = t.neg, style = MaterialTheme.typography.titleLarge) } } }
            if (debts.isEmpty()) EmptyState("Nothing here", "Track money you lent or borrowed so it is not forgotten.")
            debts.forEach { d ->
                PCard { Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(d.person, color = t.tx, style = MaterialTheme.typography.titleMedium)
                        Text((if (d.direction == "lent") "You lent" else "You borrowed") + (d.dueDate?.let { " \u00B7 back by ${Dates.toDate(it)}" } ?: "") + if (d.settled) " \u00B7 settled" else "", color = t.mut, style = MaterialTheme.typography.bodySmall)
                    }
                    Text(Money.format(d.amountMinor, cur), color = if (d.settled) t.mut else if (d.direction == "lent") t.ok else t.neg, style = MaterialTheme.typography.titleMedium)
                }
                    Row { if (!d.settled) TextAction("Mark settled") { vm.saveDebt(d.copy(settled = true)) }; Spacer(Modifier.weight(1f)); TextAction("Delete") { vm.deleteDebt(d.id) } } }
            }
            GhostButton("Add", { add = true }, Modifier.fillMaxWidth())
        }
    }
    if (add) {
        var who by rememberSaveable { mutableStateOf("") }; var amt by rememberSaveable { mutableStateOf("") }; var dir by rememberSaveable { mutableStateOf("lent") }
        val v = Money.parse(amt, cur)
        AlertDialog(onDismissRequest = { add = false }, title = { Text("New entry") }, text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Chip(dir == "lent", { dir = "lent" }, { Text("I lent") }); Chip(dir == "borrowed", { dir = "borrowed" }, { Text("I borrowed") }) }
                Field(who, { who = it }, "Person"); Field(amt, { amt = it }, "Amount", keyboard = KeyboardOptions(keyboardType = KeyboardType.Decimal), isError = amt.isNotEmpty() && v == null)
            }
        }, confirmButton = { TextButton({ vm.saveDebt(DebtE(person = who.trim(), direction = dir, amountMinor = v!!)); add = false }, enabled = who.isNotBlank() && v != null && v > 0) { Text("Save") } },
            dismissButton = { TextButton({ add = false }) { Text("Cancel") } })
    }
}

// ---------------------------------------------------------------- Reports
@Composable
fun ReportsScreen(vm: MainVm, onBack: () -> Unit) {
    val t = PT.c
    val cur = vm.settings.value.currency
    val ym by vm.month.collectAsState(); val txns by vm.monthTxns.collectAsState(); val cats by vm.categories.collectAsState()
    val exp = txns.filter { it.kind == "expense" }; val inc = txns.filter { it.kind == "income" }
    val by = exp.groupBy { it.categoryId }.mapValues { e -> e.value.sumOf { it.amountMinor } }.entries.sortedByDescending { it.value }
    val top = by.firstOrNull()?.value ?: 1L
    ScreenScaffold("Reports", onBack) {
        Column(Modifier.padding(horizontal = 20.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton({ vm.month.value = ym.minusMonths(1) }, Modifier.size(48.dp)) { Icon(Icons.Rounded.ChevronLeft, "Previous month", tint = t.tx) }
                Text("${ym.month.name.lowercase().replaceFirstChar { it.uppercase() }} ${ym.year}", color = t.tx, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                IconButton({ vm.month.value = ym.plusMonths(1) }, Modifier.size(48.dp), enabled = ym < YearMonth.now()) { Icon(Icons.Rounded.ChevronRight, "Next month", tint = if (ym < YearMonth.now()) t.tx else t.line) }
            }
            PCard { Row {
                Column(Modifier.weight(1f)) { Text("Spent", color = t.mut, style = MaterialTheme.typography.labelLarge); Text(Money.format(exp.sumOf { it.amountMinor }, cur), color = t.neg, style = MaterialTheme.typography.titleLarge) }
                Column(Modifier.weight(1f)) { Text("Income", color = t.mut, style = MaterialTheme.typography.labelLarge); Text(Money.format(inc.sumOf { it.amountMinor }, cur), color = t.ok, style = MaterialTheme.typography.titleLarge) }
            } }
            SectionLabel("By category")
            if (by.isEmpty()) EmptyState("No spending this month", "Nothing to chart yet.")
            by.forEach { (cid, v) ->
                val c = cats.firstOrNull { it.id == cid }
                PCard { Row(verticalAlignment = Alignment.CenterVertically) { CatBubble(c, 36); Spacer(Modifier.width(10.dp)); Text(c?.name ?: "Uncategorised", color = t.tx, modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium); Text(Money.format(v, cur), color = t.tx, style = MaterialTheme.typography.titleMedium) }
                    Spacer(Modifier.height(6.dp)); Meter(v, top) }
            }
        }
    }
}

// ---------------------------------------------------------------- Repeating items
@Composable
fun RepeatingScreen(vm: MainVm, onBack: () -> Unit) {
    val t = PT.c
    val list by vm.recurring.collectAsState(); val cur = vm.settings.value.currency
    ScreenScaffold("Repeating", onBack) {
        Column(Modifier.padding(horizontal = 20.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Pursio adds these for you each month. Turn one on from Add transaction with \u201CRepeat every month\u201D.", color = t.mut, style = MaterialTheme.typography.bodyMedium)
            if (list.isEmpty()) EmptyState("Nothing repeats yet", "Salary, rent or a subscription can be added for you each month.")
            list.forEach { r ->
                PCard { Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(r.merchant.ifBlank { if (r.kind == "income") "Income" else "Expense" }, color = t.tx, style = MaterialTheme.typography.titleMedium)
                        Text("Every month on the ${Dates.ordinal(r.dayOfMonth)}", color = t.mut, style = MaterialTheme.typography.bodySmall)
                    }
                    Text(Money.format(if (r.kind == "income") r.amountMinor else -r.amountMinor, cur, signed = r.kind == "income"), color = if (r.kind == "income") t.ok else t.neg, style = MaterialTheme.typography.titleMedium)
                }
                    Row { Spacer(Modifier.weight(1f)); TextAction("Stop repeating") { vm.deleteRecurring(r.id) } } }
            }
        }
    }
}
