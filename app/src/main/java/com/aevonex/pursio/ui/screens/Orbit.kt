@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.aevonex.pursio.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aevonex.pursio.MainVm
import com.aevonex.pursio.core.Dates
import com.aevonex.pursio.core.Money
import com.aevonex.pursio.data.dueIn
import com.aevonex.pursio.ui.components.*
import com.aevonex.pursio.ui.theme.PT
import com.aevonex.pursio.ui.theme.SmallShape
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.sin

/** Where the planets sit, in the order things are due. */
private val angles = doubleArrayOf(-60.0, 40.0, 150.0, -145.0, 95.0, -112.0)

private fun shortDate(d: java.time.LocalDate) = d.format(java.time.format.DateTimeFormatter.ofPattern("d MMM"))

/** Home: what is left today in the middle, everything still to pay circling it, the four pockets below. */
@Composable
fun OrbitScreen(vm: MainVm, header: @Composable () -> Unit, open: (String) -> Unit) {
    val t = PT.c
    val h by vm.homeShown.collectAsState()
    val cur = h.currency
    val due = rememberDueItems(vm)
    val today = Dates.today()
    val soon = due.any { it.days(today) <= 3 }
    val repeatDue = rememberRepeatDue(vm)
    var pocket by remember { mutableStateOf<Pocket?>(null) }
    var picked by remember { mutableStateOf<DueItem?>(null) }
    val saved by vm.lastSaved.collectAsState()

    LaunchedEffect(saved) { if (saved != null) { delay(5000); vm.lastSaved.value = null } }

    Box(Modifier.fillMaxSize().background(t.bg)) {
        Column(Modifier.fillMaxSize()) {
            header()
            repeatDue?.let { Box(Modifier.padding(horizontal = 16.dp)) { RepeatDueCard(vm, it) } }
            // Not drawn until the numbers are in, so nothing jumps.
            if (h.loaded) Orbit(due, cur, h.plan?.let { h.canSpendMinor }, Modifier.weight(1f).fillMaxWidth(),
                onMiddle = { open("add") }, onPlanet = { picked = it }, onMore = { open("due") })
            else Spacer(Modifier.weight(1f))
            if (h.loaded && h.plan == null) Box(Modifier.padding(horizontal = 16.dp)) { PrimaryButton("Budget", { open("budget") }) }
            Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Pocket.entries.forEach { k ->
                    val dot = (k == Pocket.More && h.reviewCount > 0) || (k == Pocket.Due && soon)
                    PocketButton(k.name, dot, Modifier.weight(1f)) { pocket = k }
                }
            }
        }

        saved?.let { s ->
            UndoBar("${Money.format(s.amountMinor, cur)} saved", { vm.deleteTxn(s.id); vm.lastSaved.value = null }, Modifier.align(Alignment.TopCenter))
        }
    }

    pocket?.let { k -> PocketSheet(vm, k, { pocket = null }) { pocket = null; open(it) } }
    picked?.let { d -> PaySheet(vm, d, { picked = null }) { picked = null; open(it) } }
}

@Composable
private fun Orbit(due: List<DueItem>, cur: String, leftMinor: Long?, modifier: Modifier, onMiddle: () -> Unit, onPlanet: (DueItem) -> Unit, onMore: () -> Unit) {
    val t = PT.c
    val today = Dates.today()
    BoxWithConstraints(modifier) {
        // Laid out on a 328 x 480 grid and scaled to whatever room there is.
        val s = minOf(maxWidth.value / 328f, maxHeight.value / 440f).coerceAtMost(1.25f)
        val cx = maxWidth / 2
        val cy = maxHeight / 2
        val ring = t.mut.copy(alpha = .3f)
        Canvas(Modifier.fillMaxSize()) {
            listOf(100, 132, 164).forEach { r ->
                drawCircle(ring, (r * s).dp.toPx(), center, style = Stroke(1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 5.dp.toPx()))))
            }
        }
        fun at(x: Dp, y: Dp, size: Dp) = Modifier.offset(x - size / 2, y - size / 2).size(size)

        val sun = (152 * s).dp
        val left = leftMinor?.let { Money.format(it, cur) }
        Column(
            at(cx, cy, sun).clip(CircleShape).background(t.pri).clickable(role = Role.Button, onClick = onMiddle)
                .semantics(mergeDescendants = true) { contentDescription = if (left == null) "Add expense or income" else "Left today $left. Add expense or income" }
                .padding(horizontal = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
        ) {
            if (left == null) {
                Icon(Icons.Rounded.Add, null, tint = t.onPri, modifier = Modifier.size(40.dp))
                Text("Add", color = t.onPri, style = MaterialTheme.typography.titleMedium)
            } else {
                Text("left today", color = t.onPri.copy(alpha = .9f), style = MaterialTheme.typography.bodyMedium)
                FitText(left, t.onPri, 40f * s, FontWeight.ExtraBold)
            }
        }

        val shown = if (due.size > angles.size) due.take(angles.size - 1) else due
        val biggest = due.maxOfOrNull { it.amountMinor }?.coerceAtLeast(1L) ?: 1L
        fun place(i: Int, ringR: Int, size: Dp): Modifier {
            val a = Math.toRadians(angles[i])
            val x = (cx + (ringR * cos(a) * .92f * s).dp).coerceIn(size / 2, maxWidth - size / 2)
            val y = (cy + (ringR * sin(a) * 1.28f * s).dp).coerceIn(size / 2, maxHeight - size / 2)
            return at(x, y, size)
        }
        shown.forEachIndexed { i, d ->
            val days = d.days(today)
            val size = ((if (d.amountMinor * 10 >= biggest * 6) 80 else if (d.amountMinor * 5 >= biggest) 68 else 62) * s).dp.coerceAtLeast(56.dp)
            val late = days < 0
            Planet(place(i, if (days <= 4) 112 else if (days <= 11) 140 else 164, size), d.name, shortDate(d.date), if (late) t.warn else t.tx,
                "${d.title()} ${Money.format(d.amountMinor, cur)}, due ${shortDate(d.date)}") { onPlanet(d) }
        }
        if (due.size > shown.size) {
            val size = (62 * s).dp.coerceAtLeast(56.dp)
            Planet(place(shown.size, 164, size), "+${due.size - shown.size}", "more", t.mut, "${due.size - shown.size} more due", onMore)
        }
    }
}

@Composable
private fun Planet(modifier: Modifier, name: String, under: String, edge: androidx.compose.ui.graphics.Color, description: String, onClick: () -> Unit) {
    val t = PT.c
    Column(
        modifier.clip(CircleShape).background(t.surf).border(2.5.dp, edge, CircleShape).clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = description }.padding(horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        Text(name, color = t.tx, fontSize = 12.sp, lineHeight = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
        Text(under, color = t.tx, fontSize = 11.sp, lineHeight = 13.sp, maxLines = 1)
    }
}

/** A tapped planet: what it is, how much, and one button to pay it. */
@Composable
private fun PaySheet(vm: MainVm, d: DueItem, onDismiss: () -> Unit, open: (String) -> Unit) {
    val t = PT.c
    val cur = vm.settings.value.currency
    val bills by vm.bills.collectAsState(); val plans by vm.instalments.collectAsState()
    val id = d.key.drop(1)
    ModalBottomSheet(onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = t.bg) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp).padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(d.title(), color = t.tx, style = MaterialTheme.typography.titleLarge)
            Text(Money.format(d.amountMinor, cur), color = t.priText, style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.ExtraBold)
            Text("Due ${shortDate(d.date)}", color = t.mut, style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(8.dp))
            PrimaryButton(if (d.kind == "Debt") "Add payment" else "Pay", {
                val bill = bills.firstOrNull { d.key.startsWith("b") && it.id == id }
                val plan = plans.firstOrNull { d.key.startsWith("p") && it.id == id }
                if (bill != null) { vm.payBill(bill); onDismiss() } else if (plan != null) { vm.payInstalment(plan); onDismiss() } else open(d.route)
            })
            if (d.kind != "Debt") TextAction("Edit") { open(d.route) }
        }
    }
}

private enum class Pocket { Money, Due, Plan, More }

/** One row of a pocket: where it goes, and where its + goes if it has one. */
private data class PocketRow(val label: String, val detail: String, val icon: ImageVector, val route: String, val amount: String? = null, val add: String? = null)

@Composable
private fun PocketSheet(vm: MainVm, pocket: Pocket, onDismiss: () -> Unit, open: (String) -> Unit) {
    val t = PT.c
    val cur = vm.settings.value.currency
    val due = rememberDueItems(vm)
    val bills by vm.bills.collectAsState(); val plans by vm.instalments.collectAsState()
    val balances by vm.balances.collectAsState(); val accounts by vm.accounts.collectAsState()
    val goals by vm.goals.collectAsState(); val cats by vm.categories.collectAsState()
    val h by vm.homeShown.collectAsState()
    fun money(m: Long) = Money.format(m, cur)
    fun dueOf(kind: String) = due.filter { it.kind == kind }.sumOf { it.amountMinor }.takeIf { it > 0 }?.let(::money)
    val month = Dates.ymKey(Dates.today())
    val i = Icons.Rounded
    val rows = when (pocket) {
        Pocket.Money -> {
            val mine = accounts.filter { !it.archived && it.currency == cur }
            listOf(
                PocketRow("Entries", "Search and edit", i.ReceiptLong, "txns"),
                PocketRow("Accounts", "${accounts.count { !it.archived }} in use", i.AccountBalanceWallet, "accounts", money(mine.sumOf { balances[it.id] ?: 0L }), add = "account/new"),
                PocketRow("Today", "Chart and recent", i.Today, "overview"),
                PocketRow("Net worth", "Everything together", i.AccountBalance, "networth"),
                PocketRow("Reports", "Where it went", i.BarChart, "reports"),
            )
        }
        Pocket.Due -> listOf(
            PocketRow("All", "${due.size} to pay", i.Checklist, "due"),
            PocketRow("Bills", "${bills.count { it.dueIn(month) }} to pay", i.Receipt, "bills", dueOf("Bill"), "bill/new"),
            PocketRow("EMI", "${plans.count { it.kind == "emi" && it.paid < it.months }} running", i.EventRepeat, "plans", dueOf("EMI"), "plan/new/emi"),
            PocketRow("Debts", "You owe and are owed", i.Handshake, "debts", dueOf("Debt"), "debt/new"),
            PocketRow("Deposits", "DPS and FDR", i.Savings, "plans", dueOf("DPS"), "plan/new/dps"),
            PocketRow("Recurring", "Salary and monthly costs", i.Repeat, "repeating", add = "repeat/new/expense"),
            PocketRow("Split", "Shared costs", i.Group, "split"),
        )
        Pocket.Plan -> listOf(
            PocketRow("Budget", h.plan?.let { "${money(it.spentMinor)} of ${money(it.budgetMinor)} used" } ?: "Not set", i.PieChart, if (h.plan == null) "budget" else "budgets"),
            PocketRow("Goals", goals.firstOrNull { it.targetMinor > 0 && it.savedMinor < it.targetMinor }?.let { "${it.name}, ${it.savedMinor * 100 / it.targetMinor}% saved" } ?: "Save for something", i.Flag, "savings", add = "goal/new"),
            PocketRow("Tags", cats.filter { it.kind == "expense" }.take(2).joinToString { it.name }, i.Sell, "categories", add = "cat/new"),
        )
        Pocket.More -> listOf(
            PocketRow("Review", if (h.reviewCount == 0) "Nothing waiting" else "${h.reviewCount} to review", i.MarkEmailUnread, "review"),
            PocketRow("Ask AI", "Chat and setup", i.AutoAwesome, "ai"),
            PocketRow("Settings", "Theme, lock and backup", i.Settings, "settings"),
            PocketRow("All features", "The whole list", i.GridView, "menu"),
        )
    }
    val sub = when (pocket) { Pocket.Due -> "${money(due.sumOf { it.amountMinor })} this month"; Pocket.Plan -> budgetPeriodName(vm.settings.value.budgetDay); else -> "" }
    ModalBottomSheet(onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = t.bg) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 4.dp)) {
                Text(pocket.name, color = t.tx, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                Text(sub, color = t.mut, style = MaterialTheme.typography.bodyMedium)
                IconButton(onDismiss) { Icon(Icons.Rounded.Close, "Close", tint = t.tx) }
            }
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(t.surf)) {
                rows.forEachIndexed { n, r ->
                    if (n > 0) HorizontalDivider(color = t.line)
                    Row(Modifier.fillMaxWidth().clickable(role = Role.Button) { open(r.route) }.heightIn(min = 64.dp).padding(start = 12.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(t.pri.copy(alpha = .12f)), contentAlignment = Alignment.Center) { Icon(r.icon, null, tint = t.priText, modifier = Modifier.size(20.dp)) }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(r.label, color = t.tx, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                            Text(r.detail, color = t.mut, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        r.amount?.let { Text(it, color = t.tx, style = MaterialTheme.typography.titleMedium, maxLines = 1) }
                        if (r.add != null) IconButton({ open(r.add) }, Modifier.size(48.dp)) { Icon(Icons.Rounded.Add, "Add to ${r.label}", tint = t.priText) }
                        else Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) { Icon(Icons.Rounded.ChevronRight, null, tint = t.mut) }
                    }
                }
            }
        }
    }
}

@Composable
private fun PocketButton(name: String, dot: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val t = PT.c
    val shape = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp, bottomStart = 30.dp, bottomEnd = 30.dp)
    Box(
        modifier.height(72.dp).clip(shape).background(t.small).border(1.dp, t.onSmall.copy(alpha = .35f), shape).clickable(role = Role.Button, onClick = onClick)
            .drawBehind {
                val inset = 6.dp.toPx()
                drawRoundRect(t.onSmall.copy(alpha = .5f), Offset(inset, inset), Size(size.width - 2 * inset, size.height - 2 * inset),
                    CornerRadius(14.dp.toPx()), style = Stroke(1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx()))))
            }
            .semantics { if (dot) contentDescription = "$name, something needs you" },
        contentAlignment = Alignment.Center,
    ) {
        Text(name, color = t.onSmall, style = MaterialTheme.typography.titleMedium)
        if (dot) Box(Modifier.align(Alignment.TopEnd).padding(8.dp).size(9.dp).clip(CircleShape).background(t.onSmall))
    }
}

/** "January", or "25 Dec to 24 Jan" when the budget month starts on salary day. */
private fun budgetPeriodName(startDay: Int): String {
    val p = com.aevonex.pursio.engine.Period.of(Dates.today(), startDay)
    if (startDay == 1) return p.start.month.getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.getDefault())
    val f = java.time.format.DateTimeFormatter.ofPattern("d MMM")
    return "${p.start.format(f)} to ${p.end.minusDays(1).format(f)}"
}
