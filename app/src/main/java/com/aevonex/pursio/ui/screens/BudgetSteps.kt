package com.aevonex.pursio.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.aevonex.pursio.MainVm
import com.aevonex.pursio.core.Dates
import com.aevonex.pursio.core.Money
import com.aevonex.pursio.data.doneIn
import com.aevonex.pursio.data.dueIn
import com.aevonex.pursio.engine.isFixedCost
import com.aevonex.pursio.ui.components.*
import com.aevonex.pursio.ui.theme.PT
import java.time.YearMonth

/**
 * The budget in three short steps: what goes out every month (already filled in), what else you spend on,
 * then a check. Only the second is saved as the budget: bills and EMIs are set aside, so paying them
 * never shrinks what is left today.
 */
@Composable
fun BudgetEditScreen(vm: MainVm, onDone: () -> Unit) {
    val t = PT.c
    val cur = vm.settings.value.currency
    val bills by vm.bills.collectAsState(); val plans by vm.instalments.collectAsState()
    val repeats by vm.recurring.collectAsState(); val cats by vm.categories.collectAsState()
    val events by vm.billEvents.collectAsState()
    var step by rememberSaveable { mutableStateOf(0) }
    var adding by rememberSaveable { mutableStateOf("") }
    var typed by rememberSaveable { mutableStateOf("") }
    // Tag name to amount, as typed.
    var tags by rememberSaveable {
        val mine = vm.budgets.value.mapNotNull { b -> vm.categories.value.firstOrNull { it.id == b.categoryId && it.kind == "expense" }?.let { it.name to Money.plain(b.limitMinor, cur) } }
        mutableStateOf(mine.ifEmpty { listOf("Food" to "", "Transport" to "", "Shopping" to "") })
    }

    // A bill or EMI added from step one opens here, so the steps are still waiting afterwards.
    if (adding == "bill") { BillEditScreen(vm, null) { adding = "" }; return }
    if (adding == "emi") { PlanEditScreen(vm, null, "emi") { adding = "" }; return }

    val key = Dates.ymKey(Dates.today())
    val skipped = events.filter { it.monthKey == key && it.status == "skipped" }.map { it.billId }.toSet()
    val fixed: List<Triple<String, String, Long>> =
        bills.filter { (it.onceMonth == 0 || it.dueIn(key) || it.doneIn(key)) && it.id !in skipped }.map { Triple(it.name, "Bill, ${Dates.ordinal(it.dueDay)}", it.amountMinor) } +
        plans.filter { it.kind == "emi" && (it.paid < it.months || it.lastPaidMonth == key) }.map { Triple(it.name, "EMI ${it.paid} of ${it.months}", it.amountMinor) } +
        repeats.filter { it.kind == "expense" }.map { Triple(it.merchant, "Monthly, ${Dates.ordinal(it.dayOfMonth)}", it.amountMinor) }
    val fixedSum = fixed.sumOf { it.third }
    val parsed = tags.map { it.first to (Money.parse(it.second, cur) ?: 0L) }
    val everyday = parsed.sumOf { it.second }
    val salary = repeats.filter { it.kind == "income" }.sumOf { it.amountMinor }
    val dps = plans.filter { it.kind == "dps" && it.paid < it.months }.sumOf { it.amountMinor }
    val period = com.aevonex.pursio.engine.Period.of(Dates.today(), vm.settings.value.budgetDay)
    val days = period.days

    /** What was spent on each tag last month, to start from. */
    fun lastMonth(name: String): Long {
        val id = cats.firstOrNull { it.kind == "expense" && it.name.equals(name, true) }?.id ?: return 0L
        val prev = period.previous()
        return vm.totals(vm.allTxns.value).filter { it.categoryId == id && it.kind == "expense" && !isFixedCost(it) && Dates.toDate(it.occurredAt) in prev }.sumOf { it.amountMinor }
    }
    fun addTag(name: String) {
        val n = name.trim()
        if (n.isNotEmpty() && tags.none { it.first.equals(n, true) }) {
            val real = cats.firstOrNull { it.kind == "expense" && it.name.equals(n, true) }?.name ?: n
            tags = tags + (real to lastMonth(real).let { if (it > 0) Money.plain(it, cur) else "" })
        }
        typed = ""
    }

    ScreenScaffold("Budget", onDone) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            repeat(3) { Box(Modifier.weight(1f).height(5.dp).clip(RoundedCornerShape(3.dp)).background(if (it <= step) t.pri else t.line)) }
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            val question = when (step) {
                0 -> if (fixed.isEmpty()) "What goes out every month?" else "These go out every month. Anything missing?"
                1 -> "What else do you spend on?"
                else -> "You can spend ${Money.format(everyday / days, cur)} a day."
            }
            Text(question, color = t.tx, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            when (step) {
                0 -> {
                    if (fixed.isNotEmpty()) Card {
                        fixed.forEachIndexed { i, f -> if (i > 0) HorizontalDivider(color = t.line); Line(f.first, f.second, Money.format(f.third, cur)) }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextAction("+ New bill") { adding = "bill" }
                        TextAction("+ New EMI") { adding = "emi" }
                    }
                }
                1 -> {
                    Card {
                        tags.forEachIndexed { i, (name, amount) ->
                            if (i > 0) HorizontalDivider(color = t.line)
                            val last = lastMonth(name)
                            Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(name, color = t.tx, style = MaterialTheme.typography.titleMedium)
                                    val known = cats.any { it.kind == "expense" && it.name.equals(name, true) }
                                    Text(if (last > 0) "Last month ${Money.format(last, cur)}" else if (known) "Nothing last month" else "New tag", color = t.mut, style = MaterialTheme.typography.bodySmall)
                                }
                                BasicTextField(amount, { v -> tags = tags.toMutableList().also { it[i] = name to v.filter { c -> c.isDigit() || c == '.' || c == ',' }.take(12) } },
                                    Modifier.width(112.dp).semantics { contentDescription = "$name amount" }, singleLine = true,
                                    textStyle = MaterialTheme.typography.titleMedium.copy(color = t.tx, textAlign = TextAlign.End), cursorBrush = SolidColor(t.pri),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    decorationBox = { inner -> Box(Modifier.clip(RoundedCornerShape(12.dp)).background(t.bg).padding(horizontal = 12.dp, vertical = 12.dp), contentAlignment = Alignment.CenterEnd) {
                                        if (amount.isEmpty()) Text("0", color = t.mut, style = MaterialTheme.typography.titleMedium); inner()
                                    } })
                            }
                        }
                    }
                    Card {
                        Box(Modifier.padding(horizontal = 16.dp)) {
                            TagInput(typed, { typed = it }, cats.filter { c -> c.kind == "expense" && tags.none { it.first.equals(c.name, true) } }.map { it.name }, hint = "Add a tag", onDone = ::addTag)
                        }
                    }
                    if (tags.any { lastMonth(it.first) > 0 }) TextAction("Fill from last month") {
                        tags = tags.map { (n, a) -> n to lastMonth(n).let { if (it > 0) Money.plain(it, cur) else a } }
                    }
                }
                else -> Card {
                    if (salary > 0) Line("Salary", null, Money.format(salary, cur))
                    Line("Bills and EMIs", null, "\u2212 " + Money.format(fixedSum, cur))
                    Line("Everyday spending", null, "\u2212 " + Money.format(everyday, cur))
                    if (dps > 0) Line("DPS", null, "\u2212 " + Money.format(dps, cur))
                    if (salary > 0) {
                        HorizontalDivider(color = t.line)
                        val free = salary - fixedSum - everyday - dps
                        Line(if (free >= 0) "Still free" else "More than you earn", null, Money.format(kotlin.math.abs(free), cur), if (free >= 0) t.tx else t.warn)
                    }
                }
            }
        }
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp).navigationBarsPadding().imePadding()) {
            if (step < 2) Row(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                Text(if (step == 0) "Set aside for bills" else "Everyday total", color = t.mut, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                Text(Money.format(if (step == 0) fixedSum else everyday, cur), color = t.tx, style = MaterialTheme.typography.titleMedium)
            }
            when (step) {
                0 -> PrimaryButton("Looks right", { step = 1 })
                1 -> PrimaryButton("Next", { addTag(typed); step = 2 }, enabled = everyday > 0)
                else -> PrimaryButton("Save", { vm.saveBudget(parsed); onDone() }, enabled = everyday > 0)
            }
            if (step > 0) Box(Modifier.align(Alignment.CenterHorizontally)) { TextAction("Back") { step-- } }
        }
    }
}

@Composable
private fun Card(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(PT.c.surf), content = content)
}

@Composable
private fun Line(label: String, detail: String?, amount: String, ink: Color = PT.c.tx) {
    val t = PT.c
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(label, color = t.tx, style = MaterialTheme.typography.titleMedium, maxLines = 1)
            if (detail != null) Text(detail, color = t.mut, style = MaterialTheme.typography.bodySmall)
        }
        Text(amount, color = ink, style = MaterialTheme.typography.titleMedium, maxLines = 1)
    }
}
