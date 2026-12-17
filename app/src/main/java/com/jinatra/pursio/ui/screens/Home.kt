@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.jinatra.pursio.ui.screens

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
import com.jinatra.pursio.MainVm
import com.jinatra.pursio.core.Dates
import com.jinatra.pursio.core.Money
import com.jinatra.pursio.data.TxnE
import com.jinatra.pursio.ui.components.*
import com.jinatra.pursio.ui.theme.CardShape
import com.jinatra.pursio.ui.theme.PT
import com.jinatra.pursio.ui.theme.neg
import com.jinatra.pursio.ui.theme.SmallShape
import java.time.YearMonth

@Composable
fun HomeScreen(vm: MainVm, onReview: () -> Unit, onTxns: () -> Unit, onSettings: () -> Unit, onNotifications: () -> Unit, onBudget: () -> Unit, onEdit: (String) -> Unit) {
    val t = PT.c
    val h by vm.homeShown.collectAsState()
    val cats by vm.categories.collectAsState()
    val cur = h.currency
    var table by rememberSaveable { mutableStateOf(false) }
    val p = h.plan
    val st by vm.settings.collectAsState()
    LazyColumn(Modifier.fillMaxSize().background(t.bg), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 130.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            val hour = java.time.LocalTime.now().hour
            val hello = when (hour) { in 5..11 -> "Good morning"; in 12..16 -> "Good afternoon"; in 17..21 -> "Good evening"; else -> "Hello" }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Avatar(st.profileName, st.avatarVersion, 48.dp)
                Spacer(Modifier.width(16.dp))
                Column {
                    Text(hello, color = t.mut, style = MaterialTheme.typography.bodyMedium)
                    Text(st.profileName.ifBlank { "User" }, color = t.tx, style = MaterialTheme.typography.titleLarge, maxLines = 1)
                }
            }
        }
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

@Composable
private fun Headline(h: HomeState, vm: MainVm) {
    val t = PT.c; val p = h.plan!!; val cur = h.currency
    val under = -p.paceDeltaMinor
    Column {
        Text("You can spend today", color = t.mut, style = MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.height(4.dp))
        Text(Money.format(h.canSpendMinor, cur), color = t.tx, style = MaterialTheme.typography.displayLarge,
            modifier = Modifier.semantics { contentDescription = "You can spend ${Money.format(h.canSpendMinor, cur)} today" })
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(if (p.overPace) Icons.Rounded.Warning else Icons.Rounded.Check, null, tint = if (p.overPace) t.warn else t.ok, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(if (p.overPace) "${Money.format(p.paceDeltaMinor, cur)} over the ideal pace" else "${Money.format(under, cur)} under the ideal pace",
                color = if (p.overPace) t.warn else t.ok, style = MaterialTheme.typography.titleMedium)
        }
        Text((if (p.leftMinor >= 0) "${Money.format(p.leftMinor, cur)} left" else "${Money.format(-p.leftMinor, cur)} over budget") + " \u00B7 ${p.daysToGo} days to go", color = t.mut, style = MaterialTheme.typography.bodyMedium)
    }
}
// HomeState lives in MainVm.kt
typealias HomeState = com.jinatra.pursio.HomeState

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
fun TxnRow(tx: TxnE, vm: MainVm, cats: List<com.jinatra.pursio.data.CategoryE>, onClick: (() -> Unit)? = null) {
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
