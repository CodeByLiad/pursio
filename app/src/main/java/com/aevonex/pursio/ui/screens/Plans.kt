package com.aevonex.pursio.ui.screens

import com.aevonex.pursio.engine.GoalStamps

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.aevonex.pursio.MainVm
import com.aevonex.pursio.core.Dates
import com.aevonex.pursio.core.Money
import com.aevonex.pursio.data.InstalmentE
import com.aevonex.pursio.engine.Instalments
import com.aevonex.pursio.engine.Rates
import com.aevonex.pursio.ui.components.*
import com.aevonex.pursio.ui.theme.PT
import com.aevonex.pursio.ui.theme.SmallShape
import com.aevonex.pursio.ui.theme.neg
import java.time.Instant

internal fun kindName(k: String) = when (k) { "emi" -> "EMI or loan"; "dps" -> "DPS"; else -> "FDR" }
private fun kindHelp(k: String) = when (k) {
    "emi" -> "A fixed amount you pay each month until a loan or purchase is paid off."
    "dps" -> "A fixed amount you deposit each month. It grows with interest until the end of the term."
    else -> "A sum you deposit once and leave for a term. It grows with interest and is paid out at the end."
}

// ---------------------------------------------------------------- list
@Composable
fun PlansScreen(vm: MainVm, onBack: () -> Unit, onOpen: (String?) -> Unit) {
    val t = PT.c
    val cur = vm.settings.value.currency
    val plans by vm.instalments.collectAsState()
    ScreenScaffold("Instalment plans", onBack) {
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(16.dp, 4.dp, 16.dp, 32.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                val monthly = plans.filter { it.kind != "fdr" && it.paid < it.months }
                HeroTile("Each month", Money.format(monthly.sumOf { it.amountMinor }, cur), "${monthly.size} running ${if (monthly.size == 1) "plan" else "plans"}")
            }
            if (plans.isEmpty()) item { EmptyState("No plans yet", "Track an EMI, a DPS or an FDR. Pursio shows what is left to pay or what it will be worth when it matures.") }
            items(plans, key = { it.id }) { p ->
                val done = Instalments.isComplete(p.kind, p.months, p.paid, p.startAt, System.currentTimeMillis())
                PCard(onClick = { onOpen(p.id) }, gap = 8.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        LetterCoin(p.name); Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(p.name, color = t.tx, style = MaterialTheme.typography.titleMedium)
                            Text(kindName(p.kind) + if (p.kind != "fdr") " \u00B7 ${Money.format(p.amountMinor, cur)} a month" else " \u00B7 ${Money.format(p.amountMinor, cur)} deposited", color = t.mut, style = MaterialTheme.typography.bodySmall)
                        }
                        if (done) Icon(Icons.Rounded.CheckCircle, "Complete", tint = t.ok)
                    }
                    if (p.kind != "fdr") { Meter(p.paid.toLong(), p.months.toLong(), good = true); Text("${p.paid} of ${p.months} months", color = t.mut, style = MaterialTheme.typography.bodySmall) }
                    Text(summary(p, cur, done), color = if (done) t.ok else t.tx, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        BottomAction("Add a plan") { onOpen(null) }
    }
}

internal fun summary(p: InstalmentE, cur: String, done: Boolean): String = when {
    p.kind == "emi" -> if (done) "Paid off" else "${Money.format(Instalments.remaining(p.amountMinor, p.months, p.paid), cur)} left to pay"
    p.kind == "dps" -> if (done) "Matured: about ${Money.format(Instalments.dpsMaturity(p.amountMinor, p.months, p.rateBp), cur)}" else "About ${Money.format(Instalments.dpsMaturity(p.amountMinor, p.months, p.rateBp), cur)} at the end"
    else -> (if (done) "Matured: about " else "About ") + Money.format(Instalments.fdrMaturity(p.amountMinor, p.months, p.rateBp), cur) + if (done) "" else " on " + Dates.label(Instant.ofEpochMilli(p.startAt).atZone(Dates.zone).plusMonths(p.months.toLong()).toInstant().toEpochMilli()).substringBefore(",")
}

// ---------------------------------------------------------------- add / edit
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlanEditScreen(vm: MainVm, id: String?, initialKind: String? = null, onDone: () -> Unit) {
    val t = PT.c
    val cur = vm.settings.value.currency
    val existing = remember(id) { vm.instalments.value.firstOrNull { it.id == id } }
    var kind by rememberSaveable { mutableStateOf(existing?.kind ?: initialKind ?: "emi") }
    var name by rememberSaveable { mutableStateOf(existing?.name ?: "") }
    var amt by rememberSaveable { mutableStateOf(existing?.let { Money.plain(it.amountMinor, cur) } ?: "") }
    var months by rememberSaveable { mutableStateOf(existing?.months?.toString() ?: "12") }
    var rate by rememberSaveable { mutableStateOf(existing?.let { if (it.rateBp == 0) "" else (it.rateBp / 100.0).toString().removeSuffix(".0") } ?: "") }
    var day by rememberSaveable { mutableStateOf(existing?.dayOfMonth ?: Dates.today().dayOfMonth.coerceAtMost(28)) }
    var payAcct by rememberSaveable { mutableStateOf(existing?.accountId) }
    val accts by vm.accounts.collectAsState(); val bal by vm.balances.collectAsState()
    var confirmDel by rememberSaveable { mutableStateOf(false) }
    val av = Money.parse(amt, cur); val mv = months.toIntOrNull(); val rv = if (rate.isBlank()) 0.0 else rate.replace(',', '.').toDoubleOrNull()
    val valid = name.isNotBlank() && av != null && av > 0 && mv != null && mv in 1..600 && rv != null && rv in 0.0..60.0
    ScreenScaffold(if (existing == null) "New plan" else "Edit plan", onDone) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(top = 4.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            if (existing == null) SegPills(listOf("emi" to "EMI", "dps" to "DPS", "fdr" to "FDR"), kind) { kind = it }
            Text(kindHelp(kind), color = t.mut, style = MaterialTheme.typography.bodyMedium)
            AmountHero(amt, { amt = it }, cur, if (kind == "fdr") "Amount you deposit" else "Amount each month", if (kind == "emi") t.neg else t.priText, error = if (amt.isNotEmpty() && (av == null || av <= 0)) "Use a positive number" else null)
            FormCard("Name") { Field(name, { name = it.take(40) }, if (kind == "emi") "For example Phone or Car loan" else "For example City Bank DPS", leading = Icons.Rounded.EventRepeat) }
            FormCard("Term") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("6", "12", "24", "36", "60").forEach { m -> Chip(months == m, { months = m }, { Text(if (m == "12") "1 year" else if (m == "24") "2 years" else if (m == "36") "3 years" else if (m == "60") "5 years" else "6 months") }, Modifier.heightIn(min = 48.dp)) }
                }
                Field(months, { months = it.filter(Char::isDigit).take(3) }, "Or type the number of months", keyboard = KeyboardOptions(keyboardType = KeyboardType.Number), leading = Icons.Rounded.CalendarMonth)
            }
            if (kind != "emi") FormCard("Interest") {
                Field(rate, { rate = it.filter { c -> c.isDigit() || c == '.' || c == ',' }.take(5) }, "Yearly rate in percent", keyboard = KeyboardOptions(keyboardType = KeyboardType.Decimal), leading = Icons.Rounded.Percent,
                    supporting = "Leave blank for none. This is an estimate: banks may compound differently, so check their sheet.", isError = rv == null || rv > 60.0)
            }
            if (kind != "fdr") FormCard("Paid on day") { DayGrid(day) { day = it } }
            val open = accts.filter { !it.archived }
            if (kind == "emi" && open.size > 1) FormCard("Pay from") { AccountChips(open, bal, payAcct ?: open.first().id, { payAcct = it }) }
            if (valid) {
                val m = mv!!; val a = av!!; val bp = ((rv ?: 0.0) * 100).toInt()
                Row(Modifier.fillMaxWidth().clip(SmallShape).background(t.pri.copy(alpha = .12f)).padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Lightbulb, null, tint = t.priText); Spacer(Modifier.width(12.dp))
                    Text(when (kind) {
                        "emi" -> "You will pay ${Money.format(Instalments.totalPayable(a, m), cur)} in total over $m months."
                        "dps" -> "You deposit ${Money.format(a * m, cur)} and it grows to about ${Money.format(Instalments.dpsMaturity(a, m, bp), cur)}."
                        else -> "Your ${Money.format(a, cur)} grows to about ${Money.format(Instalments.fdrMaturity(a, m, bp), cur)} after $m months."
                    }, color = t.tx, style = MaterialTheme.typography.bodyMedium)
                }
            }
            if (existing != null && existing.kind != "fdr") {
                val done = existing.paid >= existing.months
                FormCard("Progress") {
                    Text("${existing.paid} of ${existing.months} months done", color = t.tx, style = MaterialTheme.typography.titleMedium)
                    Meter(existing.paid.toLong(), existing.months.toLong(), good = true)
                    if (done) Text(if (existing.kind == "emi") "Paid off." else "Complete. Matured.", color = t.ok, style = MaterialTheme.typography.bodyMedium)
                    else TonalButton(if (existing.kind == "emi") "Mark this month paid" else "Mark this month deposited", Icons.Rounded.Check, { vm.payInstalment(existing); onDone() }, Modifier.fillMaxWidth())
                    if (existing.kind == "emi" && !done) Text("Marking it paid also adds an expense for today, so your budget counts it.", color = t.mut, style = MaterialTheme.typography.bodySmall)
                }
            }
            if (existing != null) TextAction("Delete plan") { confirmDel = true }
        }
        Box(Modifier.padding(horizontal = 16.dp, vertical = 12.dp).navigationBarsPadding().imePadding()) {
            PrimaryButton(if (existing == null) "Add plan" else "Save changes", {
                vm.saveInstalment((existing ?: InstalmentE(kind = kind, name = "", amountMinor = 0, months = 1)).copy(kind = kind, name = name.trim(), amountMinor = av!!, months = mv!!,
                    dayOfMonth = day, rateBp = if (kind == "emi") 0 else (((rv ?: 0.0) * 100).toInt()), accountId = if (kind == "emi") payAcct else null))
                onDone()
            }, Modifier.fillMaxWidth(), enabled = valid)
        }
    }
    if (confirmDel && existing != null) AlertDialog(onDismissRequest = { confirmDel = false }, title = { Text("Delete ${existing.name}?") }, text = { Text("The plan is removed. Expenses already added stay.") },
        confirmButton = { TextButton({ vm.deleteInstalment(existing.id); confirmDel = false; onDone() }) { Text("Delete") } }, dismissButton = { TextButton({ confirmDel = false }) { Text("Cancel") } })
}

// ---------------------------------------------------------------- net worth
@Composable
fun NetWorthScreen(vm: MainVm, onBack: () -> Unit) {
    val t = PT.c
    val home = vm.settings.value.currency
    val accts by vm.accounts.collectAsState(); val bal by vm.balances.collectAsState(); val plans by vm.instalments.collectAsState()
    val goals by vm.goals.collectAsState(); val txns by vm.allTxns.collectAsState()
    var rates by remember { mutableStateOf(Rates.parse(vm.prefs.rates)) }
    var addAcct by rememberSaveable { mutableStateOf(false) }
    var editAcctId by rememberSaveable { mutableStateOf<String?>(null) }
    val live = accts.filter { !it.archived }
    val foreign = live.map { it.currency }.filter { it != home }.distinct()
    fun conv(minor: Long, cur: String) = Rates.convert(minor, cur, home, Money.digits(cur), Money.digits(home), rates)
    val accountsTotal = live.sumOf { a -> conv(bal[a.id] ?: 0L, a.currency) ?: 0L }
    val missing = live.filter { conv(bal[it.id] ?: 0L, it.currency) == null }
    val deposits = plans.filter { it.kind != "emi" }.sumOf { if (it.kind == "fdr") it.amountMinor else it.amountMinor * it.paid }
    val owed = plans.filter { it.kind == "emi" }.sumOf { Instalments.remaining(it.amountMinor, it.months, it.paid) }
    // Money set aside for open goals has left the accounts but is still yours.
    val inGoals = goals.sumOf { g -> GoalStamps.moved(txns.filter { it.id.startsWith(GoalStamps.prefix(g.id)) }) }
    val debts by vm.debts.collectAsState(); val debtPays by vm.debtPayments.collectAsState()
    fun debtLeft(direction: String) = debts.filter { it.direction == direction && !it.settled }.sumOf { d -> (d.amountMinor - debtPays.filter { it.debtId == d.id }.sumOf { it.amountMinor }).coerceAtLeast(0) }
    val owedToMe = debtLeft("lent"); val iOwe = debtLeft("borrowed")
    val net = accountsTotal + deposits + inGoals - owed + owedToMe - iOwe
    val editingAcct = live.firstOrNull { it.id == editAcctId }
    if (addAcct || editingAcct != null) AccountDialog(home, editingAcct, canArchive = live.size > 1, currentMinor = editingAcct?.let { bal[it.id] }, onDismiss = { addAcct = false; editAcctId = null }, { vm.archiveAccount(it); editAcctId = null }) { vm.saveAccount(it); addAcct = false; editAcctId = null }
    ScreenScaffold("Net worth", onBack) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(top = 4.dp, bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            HeroTile("You are worth", Money.format(net, home), "Accounts, DPS, FDR, goal savings and what people owe you, minus your EMIs and debts.")
            if (missing.isNotEmpty()) Text("${missing.joinToString { it.name }} ${if (missing.size == 1) "is" else "are"} not counted yet. Add a rate for ${missing.map { it.currency }.distinct().joinToString()} below.", color = t.warn, style = MaterialTheme.typography.bodyMedium)
            PCard(gap = 12.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) { Box(Modifier.weight(1f)) { Text("Accounts", color = t.mut, style = MaterialTheme.typography.labelLarge) }; TextAction("Add an account") { addAcct = true } }
                if (live.isNotEmpty()) Text("Tap an account to rename it or correct its balance.", color = t.mut, style = MaterialTheme.typography.bodySmall)
                if (live.isEmpty()) Text("No accounts yet.", color = t.mut)
                live.forEach { a ->
                    val b = bal[a.id] ?: 0L; val c = conv(b, a.currency)
                    Row(Modifier.fillMaxWidth().clip(SmallShape).clickable(role = androidx.compose.ui.semantics.Role.Button) { editAcctId = a.id }.heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(a.name, color = t.tx, style = MaterialTheme.typography.bodyLarge)
                            if (a.currency != home) Text(Money.format(b, a.currency), color = t.mut, style = MaterialTheme.typography.bodySmall)
                        }
                        Text(if (c == null) "No rate" else Money.format(c, home), color = if (c == null) t.warn else t.tx, style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
            val allTxns by vm.allTxns.collectAsState()
            val counted = live.filter { conv(0L, it.currency) != null }
            val months = com.aevonex.pursio.engine.History.inAccounts(counted.sumOf { conv(it.openingMinor, it.currency) ?: 0L }, counted, vm.totals(allTxns), java.time.YearMonth.now())
            if (months.size >= 2) PCard(gap = 8.dp) {
                Text("In your accounts, month by month", color = t.mut, style = MaterialTheme.typography.labelLarge)
                val peak = months.maxOf { kotlin.math.abs(it.second) }.coerceAtLeast(1L)
                months.forEach { (m, v) ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(m.month.getDisplayName(java.time.format.TextStyle.SHORT, java.util.Locale.getDefault()), color = t.mut, style = MaterialTheme.typography.bodySmall, modifier = Modifier.widthIn(min = 36.dp))
                        Box(Modifier.weight(1f)) { Box(Modifier.fillMaxWidth((kotlin.math.abs(v).toFloat() / peak).coerceIn(0.02f, 1f)).height(10.dp).clip(SmallShape).background(if (v < 0) t.neg else t.pri)) }
                        Text(Money.format(v, home), color = t.tx, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
            if (owedToMe > 0 || iOwe > 0) PCard(gap = 12.dp) {
                Text("Debts", color = t.mut, style = MaterialTheme.typography.labelLarge)
                if (owedToMe > 0) Row(verticalAlignment = Alignment.CenterVertically) { Text("Owed to you", color = t.tx, modifier = Modifier.weight(1f)); Text(Money.format(owedToMe, home), color = t.ok, style = MaterialTheme.typography.titleMedium) }
                if (iOwe > 0) Row(verticalAlignment = Alignment.CenterVertically) { Text("You owe", color = t.tx, modifier = Modifier.weight(1f)); Text("\u2212" + Money.format(iOwe, home), color = t.neg, style = MaterialTheme.typography.titleMedium) }
            }
            if (plans.isNotEmpty() || inGoals > 0) PCard(gap = 12.dp) {
                Text("Plans", color = t.mut, style = MaterialTheme.typography.labelLarge)
                if (inGoals > 0) Row(verticalAlignment = Alignment.CenterVertically) { Text("Set aside in savings goals", color = t.tx, modifier = Modifier.weight(1f)); Text(Money.format(inGoals, home), color = t.ok, style = MaterialTheme.typography.titleMedium) }
                if (deposits > 0) Row(verticalAlignment = Alignment.CenterVertically) { Text("Saved in DPS and FDR", color = t.tx, modifier = Modifier.weight(1f)); Text(Money.format(deposits, home), color = t.ok, style = MaterialTheme.typography.titleMedium) }
                if (owed > 0) Row(verticalAlignment = Alignment.CenterVertically) { Text("Left to pay on EMIs", color = t.tx, modifier = Modifier.weight(1f)); Text("\u2212" + Money.format(owed, home), color = t.neg, style = MaterialTheme.typography.titleMedium) }
            }
            if (foreign.isNotEmpty()) PCard(gap = 12.dp) {
                Text("Exchange rates", color = t.mut, style = MaterialTheme.typography.labelLarge)
                Text("Type what one unit is worth in $home. Pursio never looks rates up, so they only change when you change them.", color = t.mut, style = MaterialTheme.typography.bodySmall)
                foreign.forEach { c ->
                    var txt by remember(c) { mutableStateOf(rates[c]?.toString()?.removeSuffix(".0") ?: "") }
                    Field(txt, { v ->
                        txt = v.filter { ch -> ch.isDigit() || ch == '.' }.take(10)
                        val d = txt.toDoubleOrNull()
                        rates = if (d != null && d > 0) rates + (c to d) else rates - c
                        vm.edit { this.rates = Rates.toJson(rates) }
                    }, "1 $c = how many $home", keyboard = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                }
            }
        }
    }
}
