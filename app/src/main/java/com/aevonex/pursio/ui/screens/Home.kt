@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.aevonex.pursio.ui.screens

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
import com.aevonex.pursio.ui.components.*
import com.aevonex.pursio.ui.theme.CardShape
import com.aevonex.pursio.ui.theme.PT
import com.aevonex.pursio.ui.theme.neg
import com.aevonex.pursio.ui.theme.SmallShape
import java.time.YearMonth

@Composable
fun HomeScreen(vm: MainVm, onReview: () -> Unit, onTxns: () -> Unit, onSettings: () -> Unit, onNotifications: () -> Unit, onBudget: () -> Unit, onEdit: (String) -> Unit, onAccounts: () -> Unit = {}) {
    val t = PT.c
    val h by vm.homeShown.collectAsState()
    val cats by vm.categories.collectAsState()
    val cur = h.currency
    var table by rememberSaveable { mutableStateOf(false) }
    val p = h.plan
    val accts by vm.accounts.collectAsState(); val bal by vm.balances.collectAsState()
    LazyColumn(Modifier.fillMaxSize().background(t.bg), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 130.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        if (p == null) {
            item {
                PCard {
                    Text("Set a monthly budget", color = t.tx, style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(4.dp))
                    Text("Pursio turns it into one number: what you can spend today.", color = t.mut, style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(12.dp))
                    PrimaryButton("Set budget", onBudget)
                }
            }
        } else {
            item { Headline(h, vm) }
            if (h.previousLimitMinor != null && p.overPace && h.shownLimitMinor < h.previousLimitMinor!!) item {
                val over = p.paceDeltaMinor
                LowerNote(
                    from = Money.format(h.previousLimitMinor!!, cur),
                    body = "Spending is ${Money.format(over, cur)} over the ideal pace, so each of the next ${p.daysToGo} days is ${Money.format(h.previousLimitMinor!! - h.shownLimitMinor, cur)} lower.",
                )
            }
            item {
                Column {
                    DayBars(h.daily, p.daysInMonth, p.idealDailyMinor, cur)
                    TextAction(if (table) "Hide table" else "View as table") { table = !table }
                    if (table) DayTable(h.daily, cur)
                }
            }
        }
        item { TotalMoney(vm, accts, bal, onAccounts) }
        if (h.reviewCount > 0) item {
            Row(Modifier.fillMaxWidth().clip(SmallShape).background(t.snackBg).clickable(role = Role.Button, onClick = onReview).heightIn(min = 52.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Warning, null, tint = t.snackTx, modifier = Modifier.size(20.dp)); Spacer(Modifier.width(10.dp))
                Text(if (h.reviewCount == 1) "1 message needs review" else "${h.reviewCount} messages need review", color = t.snackTx, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                Text("Review", color = t.acc, style = MaterialTheme.typography.labelLarge)
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Recent", color = t.mut, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                TextAction("View all", onTxns)
            }
        }
        if (h.recent.isEmpty()) item { EmptyState("No transactions yet", "Tap + to add your first one.") }
        items(h.recent, key = { it.id }) { TxnRow(it, vm, cats) { onEdit(it.id) } }
    }
}

@Composable private fun RoundIcon(icon: androidx.compose.ui.graphics.vector.ImageVector, desc: String, onClick: () -> Unit) {
    val t = PT.c
    Box(Modifier.size(48.dp).clip(SmallShape).background(t.surf).clickable(role = Role.Button, onClick = onClick).semantics { contentDescription = desc }, contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = t.tx, modifier = Modifier.size(22.dp))
    }
}

/** All the money you hold, across accounts, in the home currency. Foreign accounts count only once a rate is set. */
@Composable
private fun TotalMoney(vm: MainVm, accts: List<AccountE>, bal: Map<String, Long>, onClick: () -> Unit) {
    val t = PT.c
    val home = vm.settings.value.currency
    val rates = com.aevonex.pursio.engine.Rates.parse(vm.prefs.rates)
    val live = accts.filter { !it.archived }
    fun conv(a: AccountE) = com.aevonex.pursio.engine.Rates.convert(bal[a.id] ?: 0L, a.currency, home, Money.digits(a.currency), Money.digits(home), rates)
    val total = live.sumOf { conv(it) ?: 0L }
    val missing = live.count { conv(it) == null }
    Row(Modifier.fillMaxWidth().clip(SmallShape).background(t.surf).clickable(role = Role.Button, onClick = onClick).heightIn(min = 64.dp).padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("Total money", color = t.mut, style = MaterialTheme.typography.labelLarge)
            Text(if (live.isEmpty()) "No accounts yet" else "${live.size} ${if (live.size == 1) "account" else "accounts"}" + if (missing > 0) " \u00B7 $missing without a rate" else "", color = t.mut, style = MaterialTheme.typography.bodySmall)
        }
        Text(Money.format(total, home), color = if (total < 0) t.neg else t.tx, style = MaterialTheme.typography.titleLarge, maxLines = 1)
        Icon(Icons.Rounded.ChevronRight, null, tint = t.mut)
    }
}

@Composable
private fun Headline(h: HomeState, vm: MainVm) {
    val t = PT.c; val p = h.plan!!; val cur = h.currency
    val under = -p.paceDeltaMinor
    Column {
        Text("You can spend today", color = t.mut, style = MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.height(4.dp))
        Text(Money.format(h.canSpendMinor, cur), color = t.tx, style = MaterialTheme.typography.displayLarge, maxLines = 1, softWrap = false,
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = "You can spend ${Money.format(h.canSpendMinor, cur)} today" })
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(if (p.overPace) Icons.Rounded.Warning else Icons.Rounded.Check, null, tint = if (p.overPace) t.warn else t.ok, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(if (p.overPace) "${Money.format(p.paceDeltaMinor, cur)} over the ideal pace" else "${Money.format(under, cur)} under the ideal pace",
                color = if (p.overPace) t.warn else t.ok, style = MaterialTheme.typography.bodyMedium, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
        }
        Text((if (p.leftMinor >= 0) "${Money.format(p.leftMinor, cur)} left" else "${Money.format(-p.leftMinor, cur)} over budget") + " \u00B7 ${p.daysToGo} days to go", color = t.mut, style = MaterialTheme.typography.bodySmall)
    }
}
// HomeState lives in MainVm.kt
typealias HomeState = com.aevonex.pursio.HomeState

@Composable
private fun LowerNote(from: String, body: String) {
    val t = PT.c
    Column(Modifier.fillMaxWidth().clip(SmallShape).background(t.surf).padding(14.dp)) {
        Text("Limit lowered from $from", color = t.tx, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(4.dp))
        Text(body, color = t.mut, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun DayTable(daily: List<Long>, cur: String) {
    val t = PT.c
    Column(Modifier.fillMaxWidth().padding(top = 4.dp)) {
        daily.forEachIndexed { i, v ->
            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                Text("Day ${i + 1}", color = t.mut, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                Text(Money.format(v, cur), color = t.tx, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
fun TxnRow(tx: TxnE, vm: MainVm, cats: List<com.aevonex.pursio.data.CategoryE>, onClick: (() -> Unit)? = null) {
    val t = PT.c
    val cat = cats.firstOrNull { it.id == tx.categoryId }
    val cur = vm.settings.value.currency
    val income = tx.kind == "income" || tx.kind == "transfer_in"
    val day = Dates.label(tx.occurredAt)
    val inRow = if (tx.kind == "transfer_out") vm.allTxns.value.firstOrNull { it.id == tx.id + "-in" } else null
    val isTransfer = inRow != null
    val accts = vm.accounts.value
    val route = if (isTransfer) "${accts.firstOrNull { it.id == tx.accountId }?.name ?: "?"} \u2192 ${accts.firstOrNull { it.id == inRow!!.accountId }?.name ?: "?"}" else null
    Row(Modifier.fillMaxWidth().clip(SmallShape).background(t.surf).then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
        .heightIn(min = 72.dp).padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        CatBubble(cat)
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(tx.merchant.ifBlank { if (tx.kind.startsWith("transfer")) "Transfer" else cat?.name ?: "Transaction" }, color = t.tx, style = MaterialTheme.typography.titleMedium, maxLines = 1)
            Spacer(Modifier.height(4.dp))
            Text("${route ?: cat?.name ?: "Uncategorised"} \u00B7 $day", color = t.mut, style = MaterialTheme.typography.bodySmall)
        }
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(if (isTransfer) Money.format(tx.amountMinor, cur) else Money.format(if (income) tx.amountMinor else -tx.amountMinor, cur, signed = income), color = if (isTransfer) t.tx else if (income) t.ok else t.neg, style = MaterialTheme.typography.titleMedium)
            val src = when (tx.source) { "notification" -> "Notif" to Icons.Rounded.Notifications; "sms" -> "SMS" to Icons.Rounded.Sms; "ai" -> "AI" to Icons.Rounded.AutoAwesome
                "email" -> "Email" to Icons.Rounded.Mail; "recurring" -> "Repeat" to Icons.Rounded.Repeat; "split" -> "Split" to Icons.Rounded.Group; "import" -> "Import" to Icons.Rounded.FileDownload; else -> if (isTransfer) "Transfer" to Icons.Rounded.SwapHoriz else "Manual" to null }
            Tag(src.first, src.second)
        }
    }
}
