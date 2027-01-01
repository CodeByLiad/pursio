@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.aevonex.pursio.ui.screens

import com.aevonex.pursio.engine.GoalStamps
import androidx.compose.material.icons.rounded.Savings

import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aevonex.pursio.MainVm
import com.aevonex.pursio.core.Dates
import com.aevonex.pursio.core.Money
import com.aevonex.pursio.data.TxnE
import com.aevonex.pursio.data.AccountE
import com.aevonex.pursio.data.dueIn
import androidx.compose.ui.layout.layout
import com.aevonex.pursio.ui.components.*
import com.aevonex.pursio.ui.theme.CardShape
import com.aevonex.pursio.ui.theme.PT
import com.aevonex.pursio.ui.theme.neg
import com.aevonex.pursio.ui.theme.SmallShape
import java.time.YearMonth

@Composable
fun HomeScreen(
    vm: MainVm, onReview: () -> Unit, onTxns: () -> Unit, onSettings: () -> Unit, onNotifications: () -> Unit, onBudget: () -> Unit, onEdit: (String) -> Unit,
    onAccounts: () -> Unit = {}, onBills: () -> Unit = {}, header: @Composable () -> Unit = {},
) {
    val t = PT.c
    val h by vm.homeShown.collectAsState()
    val cats by vm.categories.collectAsState()
    val cur = h.currency
    var table by rememberSaveable { mutableStateOf(false) }
    val p = h.plan
    val accts by vm.accounts.collectAsState(); val bal by vm.balances.collectAsState()
    val money = rememberTotalMoney(vm, accts, bal)
    val due = rememberDue(vm)
    val repeatDue = rememberRepeatDue(vm)
    LazyColumn(Modifier.fillMaxSize().background(t.bg), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 0.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // The greeting scrolls away with the page, so nothing is ever cut off under a fixed bar.
        item { Box(Modifier.layout { m, c -> val pl = m.measure(c.copy(maxWidth = c.maxWidth + 42.dp.roundToPx())); layout(c.maxWidth, pl.height) { pl.place(-22.dp.roundToPx(), 0) } }) { header() } }
        repeatDue?.let { rd -> item(key = "repeatDue") { RepeatDueCard(vm, rd) } }
        if (p == null) {
            item {
                PCard {
                    Text("Set a budget", color = t.tx, style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(4.dp))
                    Text("Pursio turns it into one number: what you can spend today.", color = t.mut, style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(12.dp))
                    PrimaryButton("Set budget", onBudget)
                }
            }
            item { Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Tile("Balance", Money.format(money.total, money.home), money.sub, onAccounts, Modifier.weight(1f).fillMaxHeight())
                Tile("Due", Money.format(due.sum, cur), due.sub, onBills, Modifier.weight(1f).fillMaxHeight(), warn = due.soon)
            } }
        } else {
            item { Hero(h) { table = !table } }
            if (h.previousLimitMinor != null && p.overPace && h.shownLimitMinor < h.previousLimitMinor!!) item {
                val over = p.paceDeltaMinor
                LowerNote(
                    from = Money.format(h.previousLimitMinor!!, cur),
                    body = "Spending is ${Money.format(over, cur)} over the ideal pace, so each of the next ${p.daysToGo} days is ${Money.format(h.previousLimitMinor!! - h.shownLimitMinor, cur)} lower.",
                )
            }
            item { SummaryCard(
                Triple("Balance", Money.format(money.total, money.home), money.sub) to onAccounts,
                Triple("Due", Money.format(due.sum, cur), due.sub) to onBills,
                Triple("Left", Money.format(p.leftMinor.coerceAtLeast(0), cur), if (p.leftMinor >= 0) "${p.daysToGo} days to go" else "Over by ${Money.format(-p.leftMinor, cur)}") to onBudget,
                warnSecond = due.soon, warnThird = p.leftMinor < 0) }
            if (table) item { PCard { Text("Spending by day", color = t.mut, style = MaterialTheme.typography.labelLarge); DayTable(h.daily, cur, com.aevonex.pursio.engine.Period.of(Dates.today(), vm.settings.value.budgetDay).start); TextAction("Hide table") { table = false } } }
        }
        if (h.reviewCount > 0) item {
            Row(Modifier.fillMaxWidth().clip(SmallShape).background(t.snackBg).clickable(role = Role.Button, onClick = onReview).heightIn(min = 52.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Warning, null, tint = t.snackTx, modifier = Modifier.size(20.dp)); Spacer(Modifier.width(8.dp))
                Text(if (h.reviewCount == 1) "1 message needs review" else "${h.reviewCount} to review", color = t.snackTx, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                Text("Review", color = if (com.aevonex.pursio.ui.theme.contrast(t.acc, t.snackBg) >= 3f) t.acc else t.snackTx, style = MaterialTheme.typography.labelLarge)
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Recent", color = t.mut, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                TextAction("View all", onClick = onTxns)
            }
        }
        if (h.recent.isEmpty()) item { EmptyState("No entries", "Tap the middle of Home to add one.") }
        items(h.recent, key = { it.id }) { TxnRow(it, vm, cats, onClick = { onEdit(it.id) }) }
    }
}

/** A number that keeps shrinking until it really fits on one line, so no digit is ever cut off. */
@Composable
internal fun FitText(text: String, color: androidx.compose.ui.graphics.Color, baseSp: Float, weight: FontWeight, modifier: Modifier = Modifier, minSp: Float = 12f) {
    var sp by remember(text, baseSp) { mutableStateOf(baseSp) }
    Text(text, color = color, maxLines = 1, softWrap = false, modifier = modifier, fontSize = sp.sp, fontWeight = weight, lineHeight = (sp * 1.1f).sp,
        letterSpacing = (-0.02f * sp).sp, onTextLayout = { if (it.hasVisualOverflow && sp > minSp) sp *= 0.92f })
}

/** The one number on a solid theme-coloured tile, with the month's spending drawn inside it. */
@Composable
private fun Hero(h: HomeState, onChart: () -> Unit) {
    val t = PT.c; val p = h.plan!!; val cur = h.currency
    val under = -p.paceDeltaMinor
    var how by rememberSaveable { mutableStateOf(false) }
    if (how) HowToday(h) { how = false }
    Column(Modifier.fillMaxWidth().clip(CardShape).background(t.pri).padding(horizontal = 16.dp, vertical = 16.dp)) {
        Column(Modifier.clickable(role = Role.Button, onClickLabel = "Show how this is worked out") { how = true }.semantics(mergeDescendants = true) { contentDescription = "Left today ${Money.format(h.canSpendMinor, cur)}" }) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Left today", color = t.onPri.copy(alpha = .85f), style = MaterialTheme.typography.bodyMedium)
                Icon(Icons.Rounded.Info, null, tint = t.onPri.copy(alpha = .85f), modifier = Modifier.size(16.dp))
            }
            Spacer(Modifier.height(8.dp))
            FitText(Money.format(h.canSpendMinor, cur), t.onPri, 52f, FontWeight.ExtraBold, Modifier.fillMaxWidth())
        }
        Spacer(Modifier.height(8.dp))
        // Two days of bars say nothing yet, so the chart waits for a third.
        if (p.day >= 3) {
            HeroChart(h.daily, p.daysInMonth, p.idealDailyMinor, cur, Modifier.clickable(role = Role.Button, onClickLabel = "Show or hide the daily table", onClick = onChart))
            Spacer(Modifier.height(8.dp))
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Spent ${Money.format(p.spentMinor, cur)}", color = t.onPri.copy(alpha = .9f), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f), maxLines = 1)
            Spacer(Modifier.width(8.dp))
            Text(if (p.overPace) "${Money.format(p.paceDeltaMinor, cur)} over" else "${Money.format(under, cur)} saved", color = t.onPri, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, maxLines = 1,
                modifier = Modifier.clip(androidx.compose.foundation.shape.CircleShape).background(t.onPri.copy(alpha = .2f)).padding(horizontal = 8.dp, vertical = 4.dp))
        }
    }
}

/** The sum behind "Left today", line by line. */
@Composable
private fun HowToday(h: HomeState, onDismiss: () -> Unit) {
    val t = PT.c; val p = h.plan!!; val cur = h.currency
    val before = p.spentMinor - p.spentTodayMinor
    val lines = listOfNotNull(
        "Budget this month" to Money.format(p.budgetMinor, cur),
        "Spent before today" to Money.format(before, cur),
        "Days left, today included" to p.daysToGo.toString(),
        "An even share of what is left" to Money.format(p.dailyLimitMinor, cur),
        if (h.shownLimitMinor != p.dailyLimitMinor) "Today's limit" to Money.format(h.shownLimitMinor, cur) else null,
        "Spent today" to Money.format(p.spentTodayMinor, cur),
        "Left today" to Money.format(h.canSpendMinor, cur),
    )
    androidx.compose.material3.AlertDialog(onDismissRequest = onDismiss, title = { Text("Left today") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                lines.forEach { (label, value) -> Row { Text(label, color = t.mut, modifier = Modifier.weight(1f)); Spacer(Modifier.width(12.dp)); Text(value, color = t.tx, fontWeight = FontWeight.Bold) } }
                if (h.shownLimitMinor != p.dailyLimitMinor) Text("Flexible daily limit is on, so the limit moves at most 20% from yesterday's.", color = t.mut, style = MaterialTheme.typography.bodySmall)
                Text("Bills, EMIs and monthly entries are left out: they are already set aside.", color = t.mut, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = { androidx.compose.material3.TextButton(onDismiss) { Text("Close") } })
}

/** Three figures in one quiet card; each opens the screen it belongs to. */
@Composable
private fun SummaryCard(a: Pair<Triple<String, String, String>, () -> Unit>, b: Pair<Triple<String, String, String>, () -> Unit>, c: Pair<Triple<String, String, String>, () -> Unit>, warnSecond: Boolean, warnThird: Boolean) {
    val t = PT.c
    Row(Modifier.fillMaxWidth().clip(CardShape).background(t.surf).height(IntrinsicSize.Min)) {
        listOf(a to false, b to warnSecond, c to warnThird).forEachIndexed { i, (item, warn) ->
            val (label, value, sub) = item.first
            if (i > 0) Box(Modifier.fillMaxHeight().padding(vertical = 16.dp).width(1.dp).background(t.line))
            Column(Modifier.weight(1f).clickable(role = Role.Button, onClick = item.second).padding(horizontal = 16.dp, vertical = 16.dp)) {
                Text(label, color = t.mut, style = MaterialTheme.typography.labelLarge, maxLines = 1)
                Spacer(Modifier.height(8.dp))
                FitText(value, t.tx, 18f, FontWeight.ExtraBold, Modifier.fillMaxWidth(), minSp = 11f)
                Spacer(Modifier.height(2.dp))
                Text(sub, color = if (warn) t.warn else t.mut, style = MaterialTheme.typography.bodySmall, maxLines = 1)
            }
        }
    }
}

@Composable
internal fun Tile(label: String, value: String, sub: String, onClick: () -> Unit, modifier: Modifier = Modifier, warn: Boolean = false) {
    val t = PT.c
    Column(modifier.heightIn(min = 104.dp).clip(CardShape).background(t.surf).clickable(role = Role.Button, onClick = onClick).padding(16.dp), verticalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = t.mut, style = MaterialTheme.typography.labelLarge, maxLines = 1)
        Column {
            FitText(value, t.tx, 22f, FontWeight.ExtraBold, Modifier.fillMaxWidth(), minSp = 13f)
            Spacer(Modifier.height(4.dp))
            Text(sub, color = if (warn) t.warn else t.mut, style = MaterialTheme.typography.bodySmall, maxLines = 1)
        }
    }
}

internal class MoneySummary(val total: Long, val home: String, val sub: String)

/** All the money you hold, across accounts, in the home currency. Foreign accounts count only once a rate is set. */
@Composable
internal fun rememberTotalMoney(vm: MainVm, accts: List<AccountE>, bal: Map<String, Long>): MoneySummary {
    val home = vm.settings.value.currency
    val rates = com.aevonex.pursio.engine.Rates.parse(vm.prefs.rates)
    val live = accts.filter { !it.archived }
    fun conv(a: AccountE) = com.aevonex.pursio.engine.Rates.convert(bal[a.id] ?: 0L, a.currency, home, Money.digits(a.currency), Money.digits(home), rates)
    val missing = live.count { conv(it) == null }
    val sub = if (live.isEmpty()) "No accounts yet" else "${live.size} ${if (live.size == 1) "account" else "accounts"}" + if (missing > 0) " \u00B7 $missing without a rate" else ""
    return MoneySummary(live.sumOf { conv(it) ?: 0L }, home, sub)
}

internal class DueSummary(val sum: Long, val sub: String, val soon: Boolean)

/** What is still to pay this month (bills and EMI instalments) and what comes next. */
@Composable
internal fun rememberDue(vm: MainVm): DueSummary {
    val bills by vm.bills.collectAsState(); val plans by vm.instalments.collectAsState()
    val today = Dates.today(); val key = Dates.ymKey(today); val ym = YearMonth.from(today)
    val items = bills.filter { it.dueIn(key) }.map { b ->
        val m = if (b.onceMonth != 0) YearMonth.of(b.onceMonth / 100, b.onceMonth % 100) else ym
        Triple(b.name, b.amountMinor, m.atDay(b.dueDay.coerceIn(1, if (b.onceMonth != 0) m.lengthOfMonth() else 28)))
    } + plans.filter { it.kind == "emi" && it.paid < it.months && it.lastPaidMonth != key }.map { Triple(it.name, it.amountMinor, ym.atDay(it.dayOfMonth.coerceIn(1, 28))) }
    if (bills.isEmpty() && plans.none { it.kind == "emi" }) return DueSummary(0L, "No bills yet", false)
    if (items.isEmpty()) return DueSummary(0L, "All paid", false)
    val next = items.minBy { it.third }
    val d = java.time.temporal.ChronoUnit.DAYS.between(today, next.third).toInt()
    val whenText = when { d < 0 -> "late"; d == 0 -> "today"; d == 1 -> "tomorrow"; else -> "in $d days" }
    return DueSummary(items.sumOf { it.second }, "${next.first} $whenText", d <= 3)
}

// HomeState lives in MainVm.kt
typealias HomeState = com.aevonex.pursio.HomeState

@Composable
private fun LowerNote(from: String, body: String) {
    val t = PT.c
    Column(Modifier.fillMaxWidth().clip(SmallShape).background(t.surf).padding(16.dp)) {
        Text("Limit lowered from $from", color = t.tx, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(4.dp))
        Text(body, color = t.mut, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun DayTable(daily: List<Long>, cur: String, start: java.time.LocalDate) {
    val t = PT.c
    Column(Modifier.fillMaxWidth().padding(top = 4.dp)) {
        daily.forEachIndexed { i, v ->
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                Text(start.plusDays(i.toLong()).format(java.time.format.DateTimeFormatter.ofPattern("d MMM")), color = t.mut, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                Text(Money.format(v, cur), color = t.tx, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
fun TxnRow(tx: TxnE, vm: MainVm, cats: List<com.aevonex.pursio.data.CategoryE>, onClick: (() -> Unit)? = null, showDay: Boolean = true) {
    val t = PT.c
    val cat = cats.firstOrNull { it.id == tx.categoryId }
    val cur = vm.everyAccount.value.firstOrNull { it.id == tx.accountId }?.currency ?: vm.settings.value.currency
    val income = tx.kind == "income" || tx.kind == "transfer_in"
    // Under a day heading only the time is needed.
    val day = Dates.label(tx.occurredAt).let { if (showDay) it else it.substringAfter(", ", "") }
    val inRow = if (tx.kind == "transfer_out") vm.allTxns.value.firstOrNull { it.id == tx.id + "-in" } else null
    val isTransfer = inRow != null
    val isGoal = GoalStamps.isGoalTxn(tx.id)
    val isDebt = com.aevonex.pursio.engine.DebtRows.isDebtTxn(tx.id)
    val accts = vm.accounts.value
    val route = if (isTransfer) "${accts.firstOrNull { it.id == tx.accountId }?.name ?: "?"} \u2192 ${accts.firstOrNull { it.id == inRow!!.accountId }?.name ?: "?"}" else null
    Row(Modifier.fillMaxWidth().clip(SmallShape).background(t.surf).then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
        .heightIn(min = 72.dp).padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        CatBubble(cat)
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(tx.merchant.ifBlank { if (tx.kind.startsWith("transfer")) "Transfer" else cat?.name ?: "Entry" }, color = t.tx, style = MaterialTheme.typography.titleMedium, maxLines = 1)
            Spacer(Modifier.height(4.dp))
            Text(listOf(route ?: if (isGoal) "Goal" else if (isDebt) "Debt" else cat?.name ?: "No tag", day).filter { it.isNotBlank() }.joinToString(" \u00B7 "), color = t.mut, style = MaterialTheme.typography.bodySmall)
        }
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(if (isTransfer) Money.format(tx.amountMinor, cur) else Money.format(if (income) tx.amountMinor else -tx.amountMinor, cur, signed = income), color = if (isTransfer || isGoal || isDebt) t.tx else if (income) t.ok else t.neg, style = MaterialTheme.typography.titleMedium)
            val src = when (tx.source) { "notification" -> "Notif" to Icons.Rounded.Notifications; "sms" -> "SMS" to Icons.Rounded.Sms; "ai" -> "AI" to Icons.Rounded.AutoAwesome
                "email" -> "Email" to Icons.Rounded.Mail; "recurring" -> "Repeat" to Icons.Rounded.Repeat; "split" -> "Split" to Icons.Rounded.Group; "import" -> "Import" to Icons.Rounded.FileDownload; else -> if (isDebt) "Debt" to Icons.Rounded.SwapHoriz else if (isGoal) "Goal" to Icons.Rounded.Savings else if (isTransfer) "Transfer" to Icons.Rounded.SwapHoriz else "Manual" to null }
            Tag(src.first, src.second)
        }
    }
}
