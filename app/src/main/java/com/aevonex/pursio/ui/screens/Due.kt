@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.aevonex.pursio.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aevonex.pursio.MainVm
import com.aevonex.pursio.core.Dates
import com.aevonex.pursio.core.Money
import com.aevonex.pursio.data.dueIn
import com.aevonex.pursio.ui.components.*
import com.aevonex.pursio.ui.theme.PT
import com.aevonex.pursio.ui.theme.SmallShape
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

/** One thing still to pay. [route] opens it. */
internal data class DueItem(val key: String, val name: String, val amountMinor: Long, val date: LocalDate, val kind: String, val route: String) {
    fun days(today: LocalDate) = ChronoUnit.DAYS.between(today, date).toInt()

    fun whenText(today: LocalDate): String {
        val d = days(today)
        return when {
            d < 0 -> "overdue"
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

private val tilts = floatArrayOf(-5f, 2f, 4f, -3f, -1.5f, 6f)
private val nudgeX = intArrayOf(0, -4, 14, -10, 6, 2)
private val nudgeY = intArrayOf(0, 14, 6, 18, 10, 20)

/** The due slips on Home, scattered in two columns. At most [max] are shown; the rest sit behind one "more" slip. */
@Composable
internal fun DueSlips(items: List<DueItem>, cur: String, max: Int, open: (String) -> Unit, modifier: Modifier = Modifier) {
    val t = PT.c
    val today = Dates.today()
    val shown = if (items.size <= max) items else items.take(max - 1)
    val more = items.size - shown.size
    val cells = shown.map { Triple(Money.format(it.amountMinor, cur), "${it.title()} ${it.whenText(today)}", it) } +
        if (more > 0) listOf(Triple("+$more more", "See everything due", null)) else emptyList()
    // Leaves room between the columns for the nudges, so slips never cover each other on a narrow phone.
    val width = ((LocalConfiguration.current.screenWidthDp - 60) / 2).coerceAtMost(164).dp
    Column(modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        cells.chunked(2).forEachIndexed { row, pair ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                pair.forEachIndexed { col, (big, small, item) ->
                    val i = (row * 2 + col) % tilts.size
                    Column(
                        Modifier.offset(nudgeX[i].dp, nudgeY[i].dp).rotate(tilts[i]).width(width)
                            .clip(SmallShape).background(t.surf).clickable(role = Role.Button) { open(item?.route ?: "due") }
                            .semantics(mergeDescendants = true) {}.heightIn(min = 48.dp).padding(horizontal = 12.dp, vertical = 8.dp),
                    ) {
                        Text(big, color = t.tx, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                        Text(small, color = if (item != null && item.days(today) <= 1) t.warn else t.mut, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

/** Every item still to pay, in one list. */
@Composable
fun DueScreen(vm: MainVm, onBack: () -> Unit, open: (String) -> Unit) {
    val t = PT.c
    val items = rememberDueItems(vm)
    val cur = vm.settings.value.currency
    val today = Dates.today()
    val groups = items.groupBy { val d = it.days(today); if (d < 0) "Overdue" else if (d <= 7) "This week" else "Later this month" }
    ScreenScaffold("All due", onBack) {
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(16.dp, 4.dp, 16.dp, 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item { HeroTile("Left to pay", Money.format(items.sumOf { it.amountMinor }, cur), "${items.size} to pay") }
            if (items.isEmpty()) item { EmptyState("Nothing due", "Bills, instalments and dated debts show up here.", "Add a bill") { open("bill/new") } }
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
