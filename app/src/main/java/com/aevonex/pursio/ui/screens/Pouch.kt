@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.aevonex.pursio.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aevonex.pursio.MainVm
import com.aevonex.pursio.core.Money
import com.aevonex.pursio.data.TxnE
import com.aevonex.pursio.engine.Coins
import com.aevonex.pursio.ui.components.*
import com.aevonex.pursio.ui.theme.PT
import com.aevonex.pursio.ui.theme.SmallShape
import kotlinx.coroutines.delay

/** How much one step of pulling on the pouch takes out, in whole units of the currency. */
private const val PULL_STEP = 10L

/**
 * Home: a pouch holding what is left to spend today. Tap it to type an amount, or pull coins
 * out of it. The four pockets lead to every other screen.
 */
@Composable
fun PouchScreen(vm: MainVm, header: @Composable () -> Unit, open: (String) -> Unit) {
    val t = PT.c
    val h by vm.homeShown.collectAsState()
    val cur = h.currency
    val due = rememberDue(vm)
    val repeatDue = rememberRepeatDue(vm)
    var entry by rememberSaveable { mutableStateOf(false) }
    var amount by rememberSaveable { mutableStateOf("") }
    var pocket by remember { mutableStateOf<Pocket?>(null) }
    var saved by remember { mutableStateOf<TxnE?>(null) }
    var pulled by remember { mutableStateOf(0L) }
    val unit = remember(cur) { var u = 1L; repeat(Money.digits(cur)) { u *= 10 }; u }

    LaunchedEffect(entry) { vm.entryOpen.value = entry }
    DisposableEffect(Unit) { onDispose { vm.entryOpen.value = false } }
    LaunchedEffect(saved) { if (saved != null) { delay(5000); saved = null } }

    val p = h.plan
    val full = if (p == null || h.shownLimitMinor <= 0) 1f else (h.canSpendMinor.toFloat() / h.shownLimitMinor).coerceIn(0f, 1f)

    Box(Modifier.fillMaxSize().background(t.bg)) {
        Column(Modifier.fillMaxSize().then(if (entry) Modifier.clearAndSetSemantics {} else Modifier)) {
            header()
            repeatDue?.let { Box(Modifier.padding(horizontal = 20.dp)) { RepeatDueCard(vm, it) } }
            Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 20.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                val left = if (p == null) null else Money.format(h.canSpendMinor - pulled * unit, cur)
                Column(
                    Modifier.weight(1f).clip(SmallShape).clickable(role = Role.Button, onClickLabel = "Open today and the chart") { open("overview") }.padding(horizontal = 8.dp, vertical = 4.dp)
                        .semantics(mergeDescendants = true) { contentDescription = if (left == null) "No budget yet. Open overview" else "Left today $left" },
                ) {
                    Text(if (p == null) "No budget yet" else "Left today", color = t.mut, style = MaterialTheme.typography.labelLarge)
                    FitText(left ?: "Overview", t.tx, if (left == null) 32f else 52f, FontWeight.ExtraBold, Modifier.fillMaxWidth())
                    Text(if (p == null) "Today and history" else "Spent ${Money.format(p.spentMinor, cur)} this month \u203A", color = t.mut, style = MaterialTheme.typography.bodySmall)
                }
                Spacer(Modifier.width(12.dp))
                Box(
                    Modifier.size(56.dp).clip(CircleShape).background(t.acc).clickable(role = Role.Button) { open("add") }
                        .semantics { contentDescription = "Full entry: income, transfer, date and note" },
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Rounded.Add, null, tint = t.accOn, modifier = Modifier.size(28.dp)) }
            }
            if (p == null) Box(Modifier.padding(horizontal = 20.dp)) { PrimaryButton("Set budget", { open("budget") }) }

            Box(Modifier.weight(1f).fillMaxWidth()) {
                val haptic = LocalHapticFeedback.current
                Pouch(
                    full,
                    Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 4.dp)
                        .pointerInput(Unit) { detectTapGestures { amount = ""; entry = true } }
                        .pointerInput(cur) {
                            var up = 0f
                            detectVerticalDragGestures(
                                onDragStart = { up = 0f },
                                onDragEnd = { if (pulled > 0) { amount = pulled.toString(); entry = true }; pulled = 0 },
                                onDragCancel = { pulled = 0 },
                            ) { change, dy ->
                                change.consume()
                                up -= dy
                                val n = (up / 28.dp.toPx()).toLong().coerceAtLeast(0) * PULL_STEP
                                if (n != pulled) { pulled = n; haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
                            }
                        }
                        .semantics { contentDescription = "Your pouch. Add an expense"; role = Role.Button; onClick { amount = ""; entry = true; true } },
                )
                if (pulled > 0) CoinPile(pulled * unit, cur, Modifier.align(Alignment.TopCenter).padding(horizontal = 20.dp))
                else if (due.sum > 0) Column(
                    Modifier.align(Alignment.TopEnd).padding(end = 16.dp, top = 12.dp).rotate(6f).widthIn(max = 150.dp).clip(SmallShape).background(t.surf)
                        .clickable(role = Role.Button) { open("tab:bills") }.heightIn(min = 48.dp).padding(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    Text(Money.format(due.sum, cur), color = t.tx, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                    Text(due.sub, color = if (due.soon) t.warn else t.mut, style = MaterialTheme.typography.bodySmall, maxLines = 2)
                }
            }
            Text("Tap the pouch to type, or pull coins up", color = t.mut, style = MaterialTheme.typography.bodySmall, modifier = Modifier.align(Alignment.CenterHorizontally))
            Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 12.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Pocket.entries.forEach { k ->
                    val dot = (k == Pocket.More && h.reviewCount > 0) || (k == Pocket.Due && due.soon)
                    PocketButton(k.name, dot, Modifier.weight(1f)) { pocket = k }
                }
            }
        }

        saved?.let { s ->
            Row(
                Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(12.dp).fillMaxWidth().clip(SmallShape).background(t.snackBg).heightIn(min = 52.dp).padding(start = 16.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("${Money.format(s.amountMinor, cur)} saved", color = t.snackTx, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                TextAction("Undo") { vm.deleteTxn(s.id); saved = null }
            }
        }

        if (entry) PouchEntry(vm, amount, { amount = it }, onClose = { entry = false }, onFull = { vm.pendingAmount = amount; entry = false; open("add") }) { entry = false; saved = it }
    }

    pocket?.let { k -> AddSheet(k.items(h.reviewCount), { pocket = null }, title = k.title) { pocket = null; open(it) } }
}

/** The typing screen: the amount, shown as notes and coins above the field as it is typed. */
@Composable
private fun PouchEntry(vm: MainVm, amount: String, onAmount: (String) -> Unit, onClose: () -> Unit, onFull: () -> Unit, onSaved: (TxnE) -> Unit) {
    val t = PT.c
    val h by vm.homeShown.collectAsState()
    val cur = h.currency
    val cats by vm.categories.collectAsState(); val accts by vm.accounts.collectAsState(); val bal by vm.balances.collectAsState()
    var cat by rememberSaveable { mutableStateOf<String?>(null) }
    var acct by rememberSaveable { mutableStateOf<String?>(null) }
    val from = acct ?: vm.prefs.lastAccountId?.takeIf { id -> accts.any { it.id == id } } ?: accts.firstOrNull()?.id
    val parsed = Money.parse(amount, cur)
    val valid = parsed != null && parsed > 0 && from != null
    BackHandler(onBack = onClose)
    Column(Modifier.fillMaxSize().background(t.bg).pointerInput(Unit) { detectTapGestures {} }.statusBarsPadding().navigationBarsPadding().imePadding()) {
        Row(Modifier.fillMaxWidth().padding(start = 8.dp, end = 20.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClose, Modifier.size(48.dp)) { Icon(Icons.Rounded.Close, "Close", tint = t.tx) }
            Spacer(Modifier.weight(1f))
            if (h.plan != null) {
                val after = h.canSpendMinor - (parsed ?: 0)
                Text(if (after >= 0) "Leaves ${Money.format(after, cur)} today" else "${Money.format(-after, cur)} over today", color = if (after >= 0) t.mut else t.warn, style = MaterialTheme.typography.labelLarge, maxLines = 1)
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()), contentAlignment = Alignment.TopCenter) {
            CoinPile(parsed ?: 0, cur, Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
        }
        Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AmountHero(amount, onAmount, cur, "Money out", t.tx,
                error = if (amount.isNotEmpty() && parsed == null) "Use a positive number with up to ${Money.digits(cur)} decimals" else null, autoFocus = true)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                cats.filter { it.kind == "expense" }.forEach { c ->
                    FilterChip(cat == c.id, { cat = if (cat == c.id) null else c.id }, { Text(c.name) }, Modifier.heightIn(min = 48.dp))
                }
            }
            if (accts.size > 1) AccountChips(accts, bal, from, { acct = it })
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextAction("Details", onFull)
                Spacer(Modifier.width(8.dp))
                PrimaryButton("Save expense", {
                    val tx = TxnE(accountId = from!!, kind = "expense", amountMinor = parsed!!, categoryId = cat, merchant = "", occurredAt = System.currentTimeMillis())
                    vm.prefs.lastAccountId = from
                    vm.saveTxn(tx)
                    onSaved(tx)
                }, Modifier.weight(1f), enabled = valid)
            }
            Spacer(Modifier.height(4.dp))
        }
    }
}

/** Notes and coins at one fixed size. A large amount adds to the count on a stack, never to its size. */
@Composable
private fun CoinPile(minor: Long, cur: String, modifier: Modifier = Modifier) {
    val t = PT.c
    val split = Coins.split(minor, Money.digits(cur))
    FlowRow(
        modifier.semantics(mergeDescendants = true) { contentDescription = Money.format(minor, cur) },
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        split.stacks.forEach { (value, count) -> Money1(value.toString(), count, value) }
        if (split.restMinor > 0) Money1(Money.plain(split.restMinor, cur), 1, 0)
    }
}

/** One stack: up to three edges showing behind, and how many there are. */
@Composable
private fun Money1(face: String, count: Long, value: Long) {
    val t = PT.c
    val note = value >= 50
    val color = when (value) { 1000L -> Color(0xFFE9B7A0); 500L -> Color(0xFFA8E0CF); 100L -> Color(0xFF9DC3F5); 50L -> Color(0xFFF4A9C0); else -> Color(0xFFFFD23F) }
    val shape = if (note) RoundedCornerShape(8.dp) else CircleShape
    Column(Modifier.width(64.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(64.dp, 56.dp), contentAlignment = Alignment.BottomCenter) {
            val layers = count.coerceAtMost(3).toInt()
            for (i in layers - 1 downTo 0) {
                Box(
                    Modifier.padding(bottom = (i * 5).dp).size(if (note) 60.dp else 44.dp, if (note) 40.dp else 44.dp).clip(shape)
                        .background(if (i == 0) color else Color(color.red * .72f, color.green * .72f, color.blue * .72f)),
                    contentAlignment = Alignment.Center,
                ) { if (i == 0) Text(face, color = Color(0xFF241A00), fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, maxLines = 1) }
            }
        }
        Text(if (count > 1) "\u00D7" + "%,d".format(count) else " ", color = t.tx, style = MaterialTheme.typography.labelLarge, maxLines = 1)
    }
}

/** The pouch itself. It thins as [full] falls from 1 to 0, and its face follows. */
@Composable
private fun Pouch(full: Float, modifier: Modifier = Modifier) {
    val t = PT.c
    val f by animateFloatAsState(full, spring(dampingRatio = .45f, stiffness = Spring.StiffnessLow), label = "pouch")
    Canvas(modifier) {
        // Drawn on a 280 x 312 grid whose bottom centre is (140, 310).
        val s = minOf(size.width / 280f, size.height / 312f)
        withTransform({
            translate(size.width / 2f - 140f * s, size.height - 312f * s)
            scale(s, s, Offset.Zero)
            scale(.62f + .38f * f.coerceIn(0f, 1.15f), .58f + .42f * f.coerceIn(0f, 1.15f), Offset(140f, 310f))
        }) {
            val body = Path().apply {
                moveTo(95f, 62f); cubicTo(40f, 92f, 0f, 166f, 6f, 232f); cubicTo(11f, 290f, 60f, 310f, 140f, 310f)
                cubicTo(220f, 310f, 269f, 290f, 274f, 232f); cubicTo(280f, 166f, 240f, 92f, 185f, 62f); close()
            }
            val neck = Path().apply {
                moveTo(95f, 62f); lineTo(71f, 12f); quadraticTo(95f, 28f, 115f, 10f); quadraticTo(143f, 32f, 171f, 10f)
                quadraticTo(191f, 28f, 215f, 12f); lineTo(185f, 62f); close()
            }
            drawPath(body, t.pri); drawPath(neck, t.pri)
            drawRoundRect(t.onPri, Offset(80f, 50f), Size(120f, 26f), CornerRadius(13f))
            drawCircle(t.onPri, 12f, Offset(102f, 164f)); drawCircle(t.onPri, 12f, Offset(178f, 164f))
            val mouth = Path().apply {
                when {
                    f > .6f -> { moveTo(109f, 206f); quadraticTo(140f, 238f, 171f, 206f) }
                    f > .25f -> { moveTo(113f, 214f); lineTo(167f, 214f) }
                    else -> { moveTo(109f, 224f); quadraticTo(140f, 192f, 171f, 224f) }
                }
            }
            drawPath(mouth, t.onPri, style = Stroke(9f, cap = StrokeCap.Round))
        }
    }
}

private enum class Pocket(val title: String) {
    Money("Your money"), Due("Bills, EMI and debts"), Plan("Your plan"), More("Everything else");

    fun items(reviews: Int): List<AddOpt> {
        val ic = Icons.Rounded
        return when (this) {
            Money -> listOf(
                AddOpt("overview", "Today and chart", "Spending by day and recent entries", ic.Today),
                AddOpt("txns", "Transactions", "Search, filter and edit", ic.ReceiptLong),
                AddOpt("tab:accounts", "Accounts", "Cash, bank and cards", ic.AccountBalanceWallet),
                AddOpt("networth", "Net worth", "All accounts together", ic.AccountBalance),
                AddOpt("reports", "Reports", "Where your money went", ic.BarChart),
            )
            Due -> listOf(
                AddOpt("tab:bills", "Bills", "Add, edit and mark paid", ic.Receipt),
                AddOpt("plans", "EMI, DPS and FDR", "Add or edit instalment plans", ic.EventRepeat),
                AddOpt("tab:repeat", "Salary and repeating", "Money that comes or goes every month", ic.Repeat),
                AddOpt("tab:debts", "Debts and loans", "What you owe and are owed", ic.Handshake),
                AddOpt("split", "Split expenses", "Groups and settling up", ic.Group),
            )
            Plan -> listOf(
                AddOpt("tab:budget", "Budget", "Monthly and category limits", ic.PieChart),
                AddOpt("tab:savings", "Savings goals", "Save for something", ic.Savings),
                AddOpt("categories", "Categories", "Add and customise", ic.Category),
            )
            More -> listOf(
                AddOpt("review", "Needs review", if (reviews == 0) "Nothing waiting" else "$reviews waiting", ic.MarkEmailUnread),
                AddOpt("ai", "Pursio AI", "Chat, history and setup", ic.AutoAwesome),
                AddOpt("settings", "Settings", "Theme, currency, lock and backup", ic.Settings),
                AddOpt("tab:more", "Full menu", "The list you had before", ic.GridView),
            )
        }
    }
}

@Composable
private fun PocketButton(name: String, dot: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val t = PT.c
    val shape = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp, bottomStart = 30.dp, bottomEnd = 30.dp)
    Box(
        modifier.height(72.dp).clip(shape).background(t.surf).clickable(role = Role.Button, onClick = onClick)
            .drawBehind {
                val inset = 6.dp.toPx()
                drawRoundRect(t.mut.copy(alpha = .5f), Offset(inset, inset), Size(size.width - 2 * inset, size.height - 2 * inset),
                    CornerRadius(14.dp.toPx()), style = Stroke(1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx()))))
            }
            .semantics { if (dot) contentDescription = "$name, something needs you" },
        contentAlignment = Alignment.Center,
    ) {
        Text(name, color = t.tx, style = MaterialTheme.typography.titleMedium)
        if (dot) Box(Modifier.align(Alignment.TopEnd).padding(10.dp).size(9.dp).clip(CircleShape).background(t.acc))
    }
}
