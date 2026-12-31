@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.aevonex.pursio.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aevonex.pursio.MainVm
import com.aevonex.pursio.core.Dates
import com.aevonex.pursio.core.Money
import com.aevonex.pursio.data.dueIn
import com.aevonex.pursio.ui.components.*
import com.aevonex.pursio.ui.theme.PT
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

/** One thing still to pay. [route] opens it. */
internal data class DueItem(val key: String, val name: String, val amountMinor: Long, val date: LocalDate, val kind: String, val route: String) {
    fun days(today: LocalDate) = ChronoUnit.DAYS.between(today, date).toInt()

    fun whenText(today: LocalDate): String {
        val d = days(today)
        return when {
            d < 0 -> "late"
            d == 0 -> "today"
            d == 1 -> "tomorrow"
            d <= 7 -> "in $d days"
            else -> "on ${date.dayOfMonth} ${date.month.getDisplayName(java.time.format.TextStyle.SHORT, java.util.Locale.getDefault())}"
        }
    }

    fun title() = if (kind == "Debt") "You owe $name" else name
}

/** Everything still to pay: this month's bills, EMI and DPS instalments, and dated debts. Soonest first. */
@Composable
internal fun rememberDueItems(vm: MainVm): List<DueItem> {
    val bills by vm.bills.collectAsState(); val plans by vm.instalments.collectAsState()
    val debts by vm.debts.collectAsState(); val pays by vm.debtPayments.collectAsState()
    val today = Dates.today(); val key = Dates.ymKey(today); val ym = YearMonth.from(today)
    val fromBills = bills.filter { it.dueIn(key) }.map { b ->
        val m = if (b.onceMonth != 0) YearMonth.of(b.onceMonth / 100, b.onceMonth % 100) else ym
        DueItem("b" + b.id, b.name, b.amountMinor, m.atDay(b.dueDay.coerceIn(1, if (b.onceMonth != 0) m.lengthOfMonth() else 28)), "Bill", "bill/${b.id}")
    }
    val fromPlans = plans.filter { it.kind != "fdr" && it.paid < it.months && it.lastPaidMonth != key }.map { p ->
        DueItem("p" + p.id, p.name, p.amountMinor, ym.atDay(p.dayOfMonth.coerceIn(1, 28)), if (p.kind == "emi") "EMI" else "DPS", "plan/${p.id}")
    }
    val fromDebts = debts.filter { it.direction == "borrowed" && !it.settled }.mapNotNull { d ->
        val date = d.dueDate?.let { Dates.toDate(it) } ?: return@mapNotNull null
        val left = d.amountMinor - pays.filter { it.debtId == d.id }.sumOf { it.amountMinor }
        // Debts due after this month are not this month's business yet.
        if (left <= 0 || YearMonth.from(date) > ym) null else DueItem("d" + d.id, d.person, left, date, "Debt", "debt/${d.id}")
    }
    return (fromBills + fromPlans + fromDebts).sortedBy { it.date }
}

/** Every item still to pay, in one list. */
@Composable
fun DueScreen(vm: MainVm, onBack: () -> Unit, open: (String) -> Unit) {
    val t = PT.c
    val items = rememberDueItems(vm)
    val cur = vm.settings.value.currency
    val today = Dates.today()
    val groups = items.groupBy { val d = it.days(today); if (d < 0) "Late" else if (d <= 7) "This week" else "Later this month" }
    ScreenScaffold("All", onBack) {
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(16.dp, 4.dp, 16.dp, 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item { HeroTile("Unpaid", Money.format(items.sumOf { it.amountMinor }, cur), "${items.size} to pay") }
            if (items.isEmpty()) item { EmptyState("Nothing due", "Bills, instalments and dated debts show up here.", "New bill") { open("bill/new") } }
            groups.forEach { (label, list) ->
                item(key = label) { SectionLabel(label) }
                items(list, key = { it.key }) { d ->
                    PCard(onClick = { open(d.route) }) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            LetterCoin(d.name)
                            Column(Modifier.weight(1f)) {
                                Text(d.title(), color = t.tx, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${d.kind} \u00B7 ${d.whenText(today)}", color = if (d.days(today) <= 1) t.warn else t.mut, style = MaterialTheme.typography.bodySmall)
                            }
                            Text(Money.format(d.amountMinor, cur), color = t.tx, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}
