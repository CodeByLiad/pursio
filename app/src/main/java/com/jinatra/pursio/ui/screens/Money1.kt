@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.jinatra.pursio.ui.screens

import androidx.compose.runtime.saveable.rememberSaveable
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jinatra.pursio.MainVm
import com.jinatra.pursio.core.Dates
import com.jinatra.pursio.core.Money
import com.jinatra.pursio.data.*
import com.jinatra.pursio.engine.BudgetEngine
import com.jinatra.pursio.ui.components.*
import com.jinatra.pursio.ui.theme.PT
import com.jinatra.pursio.ui.theme.neg
import com.jinatra.pursio.ui.theme.SmallShape
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.launch

// ---------------------------------------------------------------- Add / edit transaction
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddTxnScreen(vm: MainVm, editId: String?, onDone: () -> Unit) {
    val t = PT.c
    val cats by vm.categories.collectAsState(); val accts by vm.accounts.collectAsState()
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
    val from = acct ?: accts.firstOrNull()?.id
    // A transfer moves the same amount, so it only works between accounts in the same currency.
    val fromCur = accts.firstOrNull { it.id == from }?.currency
    val toOptions = accts.filter { it.id != from && it.currency == fromCur }
    val to = toAcct?.takeIf { id -> toOptions.any { it.id == id } } ?: toOptions.firstOrNull()?.id
    val canTransfer = accts.any { a -> accts.any { b -> b.id != a.id && b.currency == a.currency } }
    val valid = parsed != null && parsed > 0 && (kind != "transfer" || (from != null && to != null && from != to))
    val shown = cats.filter { it.kind == if (kind == "income") "income" else "expense" }
    val day = Dates.toDate(at)
    ScreenScaffold(if (existing != null) "Edit transaction" else "Add transaction", onDone) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(top = 8.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            if (existing == null || !isTransfer) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                buildList { add("expense" to "Expense"); add("income" to "Income"); if (existing == null && canTransfer) add("transfer" to "Transfer") }.forEach { (k, l) ->
                    Chip(kind == k, { kind = k; cat = null }, { Text(l) }, Modifier.heightIn(min = 48.dp))
                }
            }
            PCard {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Field(amount, { amount = it }, "Amount ($cur)", keyboard = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        isError = amount.isNotEmpty() && !valid, supporting = if (amount.isNotEmpty() && parsed == null) "Enter a positive number with up to ${Money.digits(cur)} decimals" else null)
                    if (kind != "transfer") Field(merchant, { merchant = it }, if (kind == "income") "From" else "Where")
                    if (kind == "transfer" && !isTransfer) {
                        Dropdown("From account", accts.filter { a -> a.id != to && accts.any { b -> b.id != a.id && b.currency == a.currency } }.map { it.id to it.name }, from, { acct = it; toAcct = null })
                        Dropdown("To account", toOptions.map { it.id to it.name }, to, { toAcct = it })
                    } else if (accts.size > 1 && !isTransfer) Dropdown("Account", accts.map { it.id to it.name }, from, { acct = it })
                }
            }
            if (kind != "transfer") PCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Category", color = t.mut, style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        shown.forEach { c -> Chip(cat == c.id, { cat = c.id }, { Text(c.name) }, Modifier.heightIn(min = 48.dp)) }
                    }
                }
            }
            PCard {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Date", color = t.mut, style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Chip(day == Dates.today(), { at = System.currentTimeMillis() }, { Text("Today") }, Modifier.heightIn(min = 48.dp))
                        Chip(day == Dates.today().minusDays(1), { at = System.currentTimeMillis() - 86_400_000L }, { Text("Yesterday") }, Modifier.heightIn(min = 48.dp))
                        Chip(day != Dates.today() && day != Dates.today().minusDays(1), { picking = true }, { Text(if (day != Dates.today() && day != Dates.today().minusDays(1)) day.toString() else "Pick a date") }, Modifier.heightIn(min = 48.dp))
                    }
                    if (existing == null && kind != "transfer") ToggleRow("Repeat every month", "On the ${Dates.ordinal(day.dayOfMonth)}, added for you", repeat) { repeat = it }
                    Field(note, { note = it }, "Note (optional)")
                    if (existing != null && existing.source != "manual") Text("Added from ${existing.source}. Change anything that is wrong.", color = t.mut, style = MaterialTheme.typography.bodySmall)
                    if (existing != null) TextAction("Delete transaction") { confirmDel = true }
                }
            }
        }
        Box(Modifier.padding(20.dp).navigationBarsPadding().imePadding()) {
            PrimaryButton(if (existing != null) "Save changes" else "Save", {
                when {
                    kind == "transfer" -> vm.transfer(from!!, to!!, parsed!!, note.trim(), at)
                    existing != null && isTransfer -> vm.editTransfer(existing, parsed!!, note.trim(), at)
                    existing != null -> vm.saveTxn(existing.copy(kind = kind, accountId = from ?: existing.accountId, amountMinor = parsed!!, merchant = merchant.trim(), categoryId = cat, note = note.trim(), occurredAt = at))
                    else -> {
                        vm.addExpense(from ?: accts.first().id, parsed!!, merchant.trim(), cat, note.trim(), kind, at)
                        if (repeat) vm.addRecurring(com.jinatra.pursio.data.RecurringE(accountId = from ?: accts.first().id, kind = kind, amountMinor = parsed, categoryId = cat,
                            merchant = merchant.trim(), dayOfMonth = Dates.toDate(at).dayOfMonth, lastRunKey = Dates.ymKey(Dates.toDate(at))))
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

// ---------------------------------------------------------------- Transactions
@Composable
fun TxnsScreen(vm: MainVm, onBack: () -> Unit, onEdit: (String) -> Unit) {
    val t = PT.c
    val all by vm.allTxns.collectAsState(); val cats by vm.categories.collectAsState()
    var q by rememberSaveable { mutableStateOf("") }
    val snack = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val list = all.filter { it.kind != "transfer_in" && (q.isBlank() || it.merchant.contains(q, true) || vm.catName(it.categoryId).contains(q, true)) }
    Box {
        ScreenScaffold("Transactions", onBack) {
            Column(Modifier.padding(horizontal = 20.dp)) {
                Field(q, { q = it }, "Search")
                Spacer(Modifier.height(10.dp))
                if (list.isEmpty()) EmptyState(if (q.isBlank()) "No transactions yet" else "Nothing matches", if (q.isBlank()) "Tap + on Home to add one." else "Try another word.")
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
                    items(list, key = { it.id }) { tx ->
                        val state = rememberSwipeToDismissBoxState(confirmValueChange = {
                            if (it != SwipeToDismissBoxValue.Settled) {
                                val rows = all.filter { it.id == tx.id || it.id == tx.id + "-in" }
                                vm.deleteTxn(tx.id)
                                scope.launch { if (snack.showSnackbar("Deleted ${tx.merchant.ifBlank { "transaction" }}", "Undo") == SnackbarResult.ActionPerformed) rows.forEach { vm.undoDelete(it) } }
                                true
                            } else false
                        })
                        SwipeToDismissBox(state, backgroundContent = {
                            Box(Modifier.fillMaxSize().clip(SmallShape).background(t.warn.copy(alpha = .25f)).padding(horizontal = 20.dp), contentAlignment = Alignment.CenterEnd) {
                                Icon(Icons.Rounded.Delete, "Delete", tint = t.warn)
                            }
                        }) { TxnRow(tx, vm, cats) { onEdit(tx.id) } }
                    }
                }
            }
        }
        SnackbarHost(snack, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 90.dp))
    }
}

// ---------------------------------------------------------------- Plan: budget + goals
@Composable
fun PlanScreen(vm: MainVm, onGoal: (String?) -> Unit, onBudget: () -> Unit, onAi: () -> Unit) {
    val t = PT.c
    val cur = vm.settings.value.currency
    val budgets by vm.budgets.collectAsState(); val cats by vm.categories.collectAsState()
    val txns by vm.thisMonthTxns.collectAsState(); val goals by vm.goals.collectAsState()
    val st by vm.settings.collectAsState()
    val spentBy = txns.filter { it.kind == "expense" }.groupBy { it.categoryId }.mapValues { e -> e.value.sumOf { it.amountMinor } }
    val total = budgets.firstOrNull { it.categoryId == null }
    LazyColumn(Modifier.fillMaxSize().background(t.bg).statusBarsPadding(), contentPadding = PaddingValues(20.dp, 8.dp, 20.dp, 130.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Text("Plan", color = t.tx, style = MaterialTheme.typography.headlineMedium) }
        item {
            PCard(onClick = onBudget) {
                Text("This month", color = t.mut, style = MaterialTheme.typography.labelLarge)
                val spent = spentBy.values.sum()
                if (total == null) { Text("No budget yet", color = t.tx, style = MaterialTheme.typography.titleMedium); Text("Tap to set one.", color = t.mut) }
                else {
                    Text("${Money.format(spent, cur)} of ${Money.format(total.limitMinor, cur)}", color = t.tx, style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(8.dp)); Meter(spent, total.limitMinor); Spacer(Modifier.height(6.dp))
                    Text(if (total.limitMinor >= spent) "${Money.format(total.limitMinor - spent, cur)} left" else "${Money.format(spent - total.limitMinor, cur)} over budget", color = if (total.limitMinor >= spent) t.mut else t.neg, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        item {
            PCard {
                ToggleRow("Auto-adjust my daily limit", "Changes stay within 20% a day. Nothing changes until you approve your first plan.", st.autoAdjust) { v -> vm.edit { autoAdjust = v } }
                if (!st.planApproved && total != null) { Spacer(Modifier.height(4.dp)); PrimaryButton("Approve this plan", { vm.approvePlan() }) }
                if (st.planApproved) Text("Plan approved", color = t.ok, style = MaterialTheme.typography.labelLarge)
            }
        }
        item { SectionLabel("Categories") }
        items(cats.filter { it.kind == "expense" }, key = { it.id }) { c ->
            val lim = budgets.firstOrNull { it.categoryId == c.id }?.limitMinor
            val spent = spentBy[c.id] ?: 0L
            CatBudgetRow(c, spent, lim, cur) { amt -> vm.setCategoryBudget(c.id, amt) }
        }
        item { SectionLabel("Savings goals") }
        if (goals.isEmpty()) item { PCard { EmptyState("No goals yet", "Save for a laptop, a trip, or a rainy day.", "Add a goal") { onGoal(null) } } }
        items(goals, key = { it.id }) { g ->
            PCard(onClick = { onGoal(g.id) }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(g.name, color = t.tx, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    Text("${Money.format(g.savedMinor, cur)} / ${Money.format(g.targetMinor, cur)}", color = t.mut, style = MaterialTheme.typography.bodyMedium)
                }
                Spacer(Modifier.height(8.dp)); Meter(g.savedMinor, g.targetMinor, good = true)
                g.deadline?.let { d ->
                    val months = ChronoUnit.MONTHS.between(Dates.today(), Dates.toDate(d)).toInt().coerceAtLeast(1)
                    val per = BudgetEngine.monthlyForGoal(g.targetMinor, g.savedMinor, months)
                    Text(if (per == 0L) "Reached" else "Save ${Money.format(per, cur)} a month to reach it by ${Dates.toDate(d)}", color = t.mut, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 6.dp))
                }
            }
        }
        item { GhostButton("Add a goal", { onGoal(null) }, Modifier.fillMaxWidth()) }
        item { GhostButton("Ask AI to plan my month", onAi, Modifier.fillMaxWidth()) }
    }
}

@Composable
fun Meter(value: Long, max: Long, good: Boolean = false) {
    val t = PT.c
    val over = !good && value > max
    val frac = if (max <= 0) 0f else (value.toFloat() / max).coerceIn(0f, 1f)
    Box(Modifier.fillMaxWidth().height(8.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(4.dp)).background(t.line)) {
        if (frac > 0f) Box(Modifier.fillMaxWidth(frac).fillMaxHeight().clip(androidx.compose.foundation.shape.RoundedCornerShape(4.dp)).background(if (over) t.warn else t.pri))
    }
}

@Composable
private fun CatBudgetRow(c: CategoryE, spent: Long, limit: Long?, cur: String, onSet: (Long) -> Unit) {
    val t = PT.c
    var edit by rememberSaveable { mutableStateOf(false) }
    PCard(onClick = { edit = true }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CatBubble(c, 40); Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(c.name, color = t.tx, style = MaterialTheme.typography.titleMedium)
                Text(if (limit == null) "${Money.format(spent, cur)} spent \u00B7 no limit" else "${Money.format(spent, cur)} of ${Money.format(limit, cur)}", color = t.mut, style = MaterialTheme.typography.bodySmall)
            }
        }
        if (limit != null) { Spacer(Modifier.height(8.dp)); Meter(spent, limit) }
    }
    if (edit) AmountDialog("${c.name} limit", cur, limit, onDismiss = { edit = false }) { onSet(it); edit = false }
}

@Composable
fun AmountDialog(title: String, cur: String, initial: Long?, onDismiss: () -> Unit, onSave: (Long) -> Unit) {
    var s by rememberSaveable { mutableStateOf(initial?.let { Money.plain(it, cur) } ?: "") }
    val v = Money.parse(s, cur)
    AlertDialog(onDismissRequest = onDismiss, title = { Text(title) },
        text = { Field(s, { s = it }, "Amount ($cur)", keyboard = KeyboardOptions(keyboardType = KeyboardType.Decimal), isError = s.isNotEmpty() && v == null, supporting = if (initial != null) "Set 0 to remove" else null) },
        confirmButton = { TextButton({ onSave(v ?: 0) }, enabled = v != null) { Text("Save") } },
        dismissButton = { TextButton(onDismiss) { Text("Cancel") } })
}

@Composable
fun BudgetEditScreen(vm: MainVm, onDone: () -> Unit) {
    val cur = vm.settings.value.currency
    val b by vm.budgets.collectAsState()
    val cur0 = b.firstOrNull { it.categoryId == null }?.limitMinor
    var s by rememberSaveable { mutableStateOf(cur0?.let { Money.plain(it, cur) } ?: "") }
    val v = Money.parse(s, cur)
    ScreenScaffold("Monthly budget", onDone) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text("How much can you spend this month, after rent and savings? Pursio spreads it over the days left.", color = PT.c.mut, style = MaterialTheme.typography.bodyLarge)
            Field(s, { s = it }, "Monthly budget ($cur)", keyboard = KeyboardOptions(keyboardType = KeyboardType.Decimal), isError = s.isNotEmpty() && (v == null || v <= 0))
            PrimaryButton("Save", { vm.setBudget(v!!); onDone() }, enabled = v != null && v > 0)
        }
    }
}

@Composable
fun GoalEditScreen(vm: MainVm, id: String?, onDone: () -> Unit) {
    val cur = vm.settings.value.currency
    val goals by vm.goals.collectAsState()
    val g = goals.firstOrNull { it.id == id }
    var name by rememberSaveable { mutableStateOf(g?.name ?: "") }
    var target by rememberSaveable { mutableStateOf(g?.let { Money.plain(it.targetMinor, cur) } ?: "") }
    var months by rememberSaveable { mutableStateOf(g?.deadline?.let { ChronoUnit.MONTHS.between(Dates.today(), Dates.toDate(it)).toString() } ?: "") }
    var add by rememberSaveable { mutableStateOf("") }
    val tv = Money.parse(target, cur); val av = Money.parse(add, cur)
    ScreenScaffold(if (g == null) "New goal" else g.name, onDone) {
        Column(Modifier.padding(20.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Field(name, { name = it }, "What are you saving for")
            Field(target, { target = it }, "Target ($cur)", keyboard = KeyboardOptions(keyboardType = KeyboardType.Decimal), isError = target.isNotEmpty() && (tv == null || tv <= 0))
            Field(months, { months = it.filter(Char::isDigit) }, "Months to reach it (optional)", keyboard = KeyboardOptions(keyboardType = KeyboardType.Number))
            PrimaryButton("Save goal", {
                val dl = months.toIntOrNull()?.let { Dates.startOfDay(Dates.today().plusMonths(it.toLong())) }
                vm.saveGoal((g ?: GoalE(name = name, targetMinor = 0)).copy(name = name.trim(), targetMinor = tv!!, deadline = dl)); onDone()
            }, enabled = name.isNotBlank() && tv != null && tv > 0)
            if (g != null) {
                HorizontalDivider(color = PT.c.line)
                Field(add, { add = it }, "Add to savings ($cur)", keyboard = KeyboardOptions(keyboardType = KeyboardType.Decimal), isError = add.isNotEmpty() && av == null)
                GhostButton("Add", { vm.contribute(g, av!!); add = ""; onDone() }, Modifier.fillMaxWidth(), enabled = av != null && av > 0)
                TextAction("Delete goal") { vm.deleteGoal(g.id); onDone() }
            }
        }
    }
}
