@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.aevonex.pursio.ui.screens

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
import androidx.compose.material.icons.rounded.Check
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
import com.aevonex.pursio.MainVm
import com.aevonex.pursio.core.Dates
import com.aevonex.pursio.core.Money
import com.aevonex.pursio.data.*
import com.aevonex.pursio.engine.BudgetEngine
import com.aevonex.pursio.ui.components.*
import com.aevonex.pursio.ui.theme.PT
import com.aevonex.pursio.ui.theme.neg
import com.aevonex.pursio.ui.theme.SmallShape
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.launch

// ---------------------------------------------------------------- Transactions
@Composable
fun TxnsScreen(vm: MainVm, onBack: () -> Unit, onEdit: (String) -> Unit) {
    val t = PT.c
    val all by vm.allTxns.collectAsState(); val cats by vm.categories.collectAsState()
    var q by rememberSaveable { mutableStateOf("") }
    val snack = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var f by rememberSaveable { mutableStateOf("all") }
    val list = all.filter { it.kind != "transfer_in" && (f == "all" || (f == "expense" && it.kind == "expense") || (f == "income" && it.kind == "income") || (f == "transfer" && it.kind == "transfer_out")) && (q.isBlank() || it.merchant.contains(q, true) || vm.catName(it.categoryId).contains(q, true)) }
    Box {
        ScreenScaffold("Transactions", onBack) {
            Column(Modifier.padding(horizontal = 20.dp)) {
                Field(q, { q = it }, "Search", leading = Icons.Rounded.Search)
                Spacer(Modifier.height(10.dp))
                SegPills(listOf("all" to "All", "expense" to "Spent", "income" to "Income", "transfer" to "Moved"), f) { f = it }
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
fun PlanScreen(vm: MainVm, onGoal: (String?) -> Unit, onBudget: () -> Unit, onAi: () -> Unit, onCategories: () -> Unit, onRepeating: () -> Unit = {}) {
    val t = PT.c
    val cur = vm.settings.value.currency
    val budgets by vm.budgets.collectAsState(); val cats by vm.categories.collectAsState()
    val txns by vm.thisMonthTxns.collectAsState(); val goals by vm.goals.collectAsState()
    val st by vm.settings.collectAsState()
    val repeats by vm.recurring.collectAsState()
    val spentBy = txns.filter { it.kind == "expense" }.groupBy { it.categoryId }.mapValues { e -> e.value.sumOf { it.amountMinor } }
    val total = budgets.firstOrNull { it.categoryId == null }
    LazyColumn(Modifier.fillMaxSize().background(t.bg), contentPadding = PaddingValues(20.dp, 12.dp, 20.dp, 130.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
        // Income against outgoings in one place. Monthly income lives on this screen and the
        // repeating expenses live under Bills, so without this the two halves of the month were
        // never visible together -- and a plan you cannot see both sides of is not a plan.
        item {
            val incomeSum = repeats.filter { it.kind == "income" }.sumOf { it.amountMinor }
            val outSum = repeats.filter { it.kind != "income" }.sumOf { it.amountMinor }
            PCard(onClick = onRepeating, gap = 6.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Every month", color = t.mut, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                    Icon(Icons.Rounded.ChevronRight, null, tint = t.mut)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Coming in", color = t.mut, style = MaterialTheme.typography.bodySmall)
                        Text(Money.format(incomeSum, cur), color = t.ok, style = MaterialTheme.typography.titleMedium)
                    }
                    Column(Modifier.weight(1f)) {
                        Text("Going out", color = t.mut, style = MaterialTheme.typography.bodySmall)
                        Text(Money.format(outSum, cur), color = t.tx, style = MaterialTheme.typography.titleMedium)
                    }
                }
                HorizontalDivider(color = t.line)
                val left = incomeSum - outSum
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(if (left >= 0) "Left to budget" else "Short this month", color = t.mut, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    Text(Money.format(kotlin.math.abs(left), cur), color = if (left >= 0) t.ok else t.neg, style = MaterialTheme.typography.titleMedium)
                }
                if (incomeSum == 0L && outSum == 0L) Text(
                    "Nothing repeating yet. Add your salary and your monthly costs under Bills, Repeating.",
                    color = t.mut, style = MaterialTheme.typography.bodySmall,
                )
            }
        }
        item { VioletButton("Ask AI to plan my month", onAi) }
        item { Row(verticalAlignment = Alignment.CenterVertically) { Box(Modifier.weight(1f)) { SectionLabel("Categories") }; TextAction("Manage", onCategories) } }
        // Only the categories that are actually part of this month: something was spent in them,
        // or a limit was set on them. The seeded list is every category the app ships with, and
        // showing all of them meant nine identical rows of "0.00 spent, no limit" that said
        // nothing and pushed the savings goals off the bottom of the screen. Manage still lists
        // every one, which is where you go to see or edit the full set.
        val planCats = cats.filter { c ->
            c.kind == "expense" && ((spentBy[c.id] ?: 0L) != 0L || budgets.any { it.categoryId == c.id })
        }
        if (planCats.isEmpty()) item {
            EmptyState("No spending yet this month", "Categories appear here once you spend in them or set a limit.", "Set a limit", onCategories)
        }
        items(planCats, key = { it.id }) { c ->
            val lim = budgets.firstOrNull { it.categoryId == c.id }?.limitMinor
            val spent = spentBy[c.id] ?: 0L
            CatBudgetRow(c, spent, lim, cur) { amt -> vm.setCategoryBudget(c.id, amt) }
        }
        item { SectionLabel("Savings goals") }
        item { PrimaryButton("Add a goal", { onGoal(null) }) }
        if (goals.isEmpty()) item { EmptyState("No goals yet", "Save for a laptop, a trip, or a rainy day.") }
        items(goals, key = { it.id }) { g ->
            PCard(onClick = { onGoal(g.id) }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(g.name, color = t.tx, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    Text("${Money.format(g.savedMinor, cur)} / ${Money.format(g.targetMinor, cur)}", color = t.mut, style = MaterialTheme.typography.bodyMedium)
                }
                Spacer(Modifier.height(8.dp)); Meter(g.savedMinor, g.targetMinor, good = true)
                val done = g.targetMinor > 0 && g.savedMinor >= g.targetMinor
                Spacer(Modifier.height(8.dp))
                if (done) Row(verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Rounded.CheckCircle, null, tint = t.ok, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Goal reached", color = t.ok, style = MaterialTheme.typography.labelLarge) }
                else Text("${Money.format(g.targetMinor - g.savedMinor, cur)} to go", color = t.mut, style = MaterialTheme.typography.bodySmall)
                if (!done) g.deadline?.let { d ->
                    val months = ChronoUnit.MONTHS.between(Dates.today(), Dates.toDate(d)).toInt().coerceAtLeast(1)
                    val per = BudgetEngine.monthlyForGoal(g.targetMinor, g.savedMinor, months)
                    Text(if (per == 0L) "Reached" else "Save ${Money.format(per, cur)} a month to reach it by ${Dates.toDate(d).format(java.time.format.DateTimeFormatter.ofPattern("MMM yyyy"))}", color = t.mut, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 6.dp))
                }
            }
        }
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
                Spacer(Modifier.height(4.dp))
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
    val t = PT.c
    val cur = vm.settings.value.currency
    val b by vm.budgets.collectAsState()
    val repeats by vm.recurring.collectAsState()
    val cur0 = b.firstOrNull { it.categoryId == null }?.limitMinor
    var s by rememberSaveable { mutableStateOf(cur0?.let { Money.plain(it, cur) } ?: "") }
    val v = Money.parse(s, cur)
    // Pursio already knows what comes in and what repeats, so it can do the subtraction the old
    // copy asked the reader to do in their head. "After rent and savings" told you to exclude
    // things without saying which, and without offering the figure it was describing.
    val income = repeats.filter { it.kind == "income" }.sumOf { it.amountMinor }
    val fixed = repeats.filter { it.kind != "income" }.sumOf { it.amountMinor }
    val suggestion = (income - fixed).takeIf { it > 0 && income > 0 }
    ScreenScaffold("Monthly budget", onDone) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(
                "This is your everyday spending money for the month: what is left once your repeating costs are paid, before anything you put aside. Pursio divides it across the days left and adjusts as you spend.",
                color = t.mut, style = MaterialTheme.typography.bodyLarge,
            )
            if (suggestion != null) PCard(gap = 6.dp) {
                Text("Based on what you have added", color = t.mut, style = MaterialTheme.typography.labelLarge)
                Text("${Money.format(income, cur)} coming in, ${Money.format(fixed, cur)} repeating costs.", color = t.mut, style = MaterialTheme.typography.bodySmall)
                Text(Money.format(suggestion, cur), color = t.tx, style = MaterialTheme.typography.headlineSmall)
                TonalButton("Use ${Money.format(suggestion, cur)}", Icons.Rounded.Check, { s = Money.plain(suggestion, cur) }, Modifier.fillMaxWidth())
            }
            Field(s, { s = it }, "Monthly budget ($cur)", keyboard = KeyboardOptions(keyboardType = KeyboardType.Decimal), isError = s.isNotEmpty() && (v == null || v <= 0))
            PrimaryButton("Save", { vm.setBudget(v!!); onDone() }, enabled = v != null && v > 0)
        }
    }
}

