@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.aevonex.pursio.ui.screens

import kotlin.math.roundToInt
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.clickable
import androidx.compose.runtime.saveable.rememberSaveable
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.ui.draw.clip
import com.aevonex.pursio.ui.theme.SmallShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.aevonex.pursio.MainVm
import com.aevonex.pursio.core.Dates
import com.aevonex.pursio.core.Money
import com.aevonex.pursio.data.*
import com.aevonex.pursio.ui.components.*
import com.aevonex.pursio.ui.theme.PT
import com.aevonex.pursio.ui.theme.neg
import kotlinx.coroutines.launch
import java.io.File
import java.time.YearMonth

// ---------------------------------------------------------------- Accounts
@Composable
fun AccountsScreen(vm: MainVm, onBack: () -> Unit, onOpen: (String) -> Unit) {
    val addFirst = remember { vm.openAddAccount.also { vm.openAddAccount = false } }
    val t = PT.c
    val accts by vm.accounts.collectAsState(); val bal by vm.balances.collectAsState()
    var add by rememberSaveable { mutableStateOf(addFirst) }
    val money = rememberTotalMoney(vm, accts, bal)
    ScreenScaffold("Accounts", onBack) {
    LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(16.dp, 4.dp, 16.dp, 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            HeroTile("Balance", Money.format(money.total, money.home), money.sub)
        }
        item { SectionLabel("Your accounts") }
        if (accts.isEmpty()) item { EmptyState("No accounts yet", "Add cash, a bank account, a card or a wallet.") }
        items(accts, key = { it.id }) { a ->
            PCard(onClick = { onOpen(a.id) }) { Row(verticalAlignment = Alignment.CenterVertically) {
                LetterCoin(a.name)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) { Text(a.name, color = t.tx, style = MaterialTheme.typography.titleMedium, maxLines = 1); Text(a.type.replaceFirstChar { it.uppercase() } + " \u00B7 " + a.currency, color = t.mut, style = MaterialTheme.typography.bodySmall) }
                Text(Money.format(bal[a.id] ?: 0, a.currency), color = if ((bal[a.id] ?: 0L) < 0) t.neg else t.tx, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                Icon(Icons.Rounded.ChevronRight, null, tint = t.mut)
            } }
        }
        if (accts.isNotEmpty()) item { Text("Tap an account to see its entries.", color = t.mut, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = 4.dp)) }
    }
    BottomAction("Add an account") { add = true }
    }
    if (add) AccountDialog(vm.settings.value.currency, null, canArchive = false, onDismiss = { add = false }, onArchive = {}) { vm.saveAccount(it); add = false }
}

/** One account: what is in it, what came in and went out this month, and every transaction that used it. */
@Composable
fun AccountDetailScreen(vm: MainVm, id: String, onBack: () -> Unit, onTxn: (String) -> Unit) {
    val t = PT.c
    val accts by vm.accounts.collectAsState(); val bal by vm.balances.collectAsState()
    val all by vm.allTxns.collectAsState(); val cats by vm.categories.collectAsState()
    var edit by rememberSaveable { mutableStateOf(false) }
    val a = accts.firstOrNull { it.id == id }
    if (a == null) { LaunchedEffect(Unit) { onBack() }; return }
    val mine = all.filter { it.accountId == id }.sortedByDescending { it.occurredAt }
    val ym = YearMonth.now()
    val month = mine.filter { YearMonth.from(Dates.toDate(it.occurredAt)) == ym }
    val moneyIn = month.filter { it.kind == "income" || it.kind == "transfer_in" }
    val moneyOut = month.filter { it.kind == "expense" || it.kind == "transfer_out" }
    ScreenScaffold(a.name, onBack) {
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(16.dp, 4.dp, 16.dp, 32.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Row(verticalAlignment = Alignment.Top) {
                    Column(Modifier.weight(1f)) {
                        Text(a.type.replaceFirstChar { it.uppercase() } + " \u00B7 " + a.currency, color = t.mut, style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(8.dp))
                        FitText(Money.format(bal[a.id] ?: 0L, a.currency), if ((bal[a.id] ?: 0L) < 0) t.neg else t.tx, 40f, androidx.compose.ui.text.font.FontWeight.ExtraBold, Modifier.fillMaxWidth())
                    }
                    TextAction("Edit") { edit = true }
                }
            }
            item {
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Tile("In this month", Money.format(moneyIn.sumOf { it.amountMinor }, a.currency), "${moneyIn.size} ${if (moneyIn.size == 1) "entry" else "entries"}", {}, Modifier.weight(1f).fillMaxHeight())
                    Tile("Out this month", Money.format(moneyOut.sumOf { it.amountMinor }, a.currency), "${moneyOut.size} ${if (moneyOut.size == 1) "entry" else "entries"}", {}, Modifier.weight(1f).fillMaxHeight())
                }
            }
            item { SectionLabel("Entries") }
            if (mine.isEmpty()) item { EmptyState("Nothing here yet", "Entries you add to ${a.name} show up here.") }
            items(mine, key = { it.id }) { TxnRow(it, vm, cats, onClick = { onTxn(it.id) }) }
        }
    }
    if (edit) AccountDialog(vm.settings.value.currency, a, canArchive = accts.size > 1, currentMinor = bal[a.id], onDismiss = { edit = false }, { vm.archiveAccount(it); edit = false; onBack() }) { vm.saveAccount(it); edit = false }
}

@Composable
fun AccountDialog(defCur: String, existing: AccountE?, canArchive: Boolean, currentMinor: Long? = null, onDismiss: () -> Unit, onArchive: (AccountE) -> Unit, onSave: (AccountE) -> Unit) { AccountDialogBody(defCur, existing, canArchive, currentMinor, onDismiss, onArchive, onSave) }

@Composable
private fun AccountDialogBody(defCur: String, existing: AccountE?, canArchive: Boolean, currentMinor: Long?, onDismiss: () -> Unit, onArchive: (AccountE) -> Unit, onSave: (AccountE) -> Unit) {
    var name by rememberSaveable { mutableStateOf(existing?.name ?: "") }; var cur by rememberSaveable { mutableStateOf(existing?.currency ?: defCur) }
    // When correcting an existing account the person thinks in "what is in it now", not in opening balances.
    val byCurrent = existing != null && currentMinor != null
    var open by rememberSaveable { mutableStateOf(existing?.let { (if (byCurrent && currentMinor!! < 0) "-" else "") + Money.plain(if (byCurrent) currentMinor!! else it.openingMinor, it.currency) } ?: "") }
    var type by rememberSaveable { mutableStateOf(existing?.type ?: "bank") }
    // A balance can be below zero (an overdrawn account), so a leading minus is allowed when correcting one.
    val negative = byCurrent && open.trim().startsWith("-")
    val ov = if (open.isBlank()) 0L else Money.parse(if (negative) open.trim().removePrefix("-") else open, cur)?.let { if (negative) -it else it }
    var confirmArchive by rememberSaveable { mutableStateOf(false) }
    if (confirmArchive && existing != null) ConfirmDialog("Archive ${existing.name}?", "Its balance leaves your totals and its monthly entries stop.", "Archive", { confirmArchive = false }) { onArchive(existing) }
    FormSheet(if (existing == null) "New account" else "Edit account", if (existing == null) "Add account" else "Save account",
        enabled = name.isNotBlank() && cur.length == 3 && ov != null, onDismiss = onDismiss,
        onSave = { onSave((existing ?: AccountE(name = "", type = type, currency = cur)).copy(name = name.trim(), type = type, currency = cur, openingMinor = if (byCurrent && ov != null) ov - (currentMinor!! - existing!!.openingMinor) else (ov ?: 0))) }) {
            Field(name, { name = it }, "Name", hint = "bKash, City Bank")
            @OptIn(ExperimentalLayoutApi::class)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf("cash", "bank", "card", "wallet").forEach { Chip(type == it, { type = it }, { Text(it.replaceFirstChar { c -> c.uppercase() }) }) } }
            if (existing == null) Field(cur, { cur = it.uppercase().take(3) }, "Currency code") else Text("Currency: $cur (cannot change once money has moved)", color = PT.c.mut, style = MaterialTheme.typography.bodySmall)
            Field(open, { open = it }, if (byCurrent) "Balance now" else "Starting balance", supporting = if (byCurrent) "Wrong amount? Type what is really in this account. Pursio adjusts the starting balance so the total matches. Your entries stay as they are." else null, keyboard = KeyboardOptions(keyboardType = if (byCurrent) KeyboardType.Text else KeyboardType.Decimal), isError = ov == null)
            if (existing != null && canArchive) TextAction("Archive") { confirmArchive = true }
    }
}

// ---------------------------------------------------------------- Review queue
@Composable
fun ReviewScreen(vm: MainVm, onBack: () -> Unit) {
    val t = PT.c
    val rev by vm.reviews.collectAsState(); val cats by vm.categories.collectAsState()
    val cur = vm.settings.value.currency
    ScreenScaffold("Review", onBack) {
        LazyColumn(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp), contentPadding = PaddingValues(top = 4.dp, bottom = 32.dp)) {
            item { if (rev.isNotEmpty()) Text("Pursio was not sure about these. Pick a tag and add them, or ignore.", color = t.mut, style = MaterialTheme.typography.bodyMedium) }
            if (rev.isEmpty()) item { EmptyState("All clear", "Messages Pursio could not read with confidence show up here.") }
            items(rev, key = { it.id }) { r ->
                var cat by rememberSaveable { mutableStateOf<String?>(null) }
                val inc = r.amountMinor < 0
                Column(Modifier.fillMaxWidth().clip(com.aevonex.pursio.ui.theme.CardShape).background(t.surf).padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Row(verticalAlignment = Alignment.Top) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(r.merchant.ifBlank { "Unknown" }, color = t.tx, style = MaterialTheme.typography.titleLarge)
                            Spacer(Modifier.height(4.dp))
                            Text("From ${if (r.source == "sms") "an SMS" else "a notification"} \u00B7 ${Dates.label(r.receivedAt)}", color = t.mut, style = MaterialTheme.typography.bodySmall)
                        }
                        Text((if (inc) "+" else "\u2212") + Money.format(kotlin.math.abs(r.amountMinor), vm.reviewCurrency(r)), color = if (inc) t.ok else t.neg, style = MaterialTheme.typography.titleLarge)
                    }
                    Text("\u201C${r.rawText}\u201D", color = t.mut, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.fillMaxWidth().clip(SmallShape).background(t.bg).padding(12.dp))
                    Spacer(Modifier.height(4.dp))
                    Text("Tag", color = t.mut, style = MaterialTheme.typography.labelLarge)
                    @OptIn(ExperimentalLayoutApi::class)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        cats.filter { it.kind == if (inc) "income" else "expense" }.forEach { c -> Chip(cat == c.id, { cat = if (cat == c.id) null else c.id }, { Text(c.name) }, Modifier.heightIn(min = 44.dp)) }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        GhostButton("Ignore", { vm.dismissReview(r.id) }, Modifier.weight(1f))
                        PrimaryButton(if (inc) "Add income" else "Add expense", { vm.acceptReview(r, cat) }, Modifier.weight(1.4f))
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- Reports
@Composable
fun ReportsScreen(vm: MainVm, onBack: () -> Unit, onEdit: (String) -> Unit) {
    val t = PT.c
    val cur = vm.settings.value.currency
    val ym by vm.month.collectAsState(); val txns by vm.monthTxns.collectAsState(); val cats by vm.categories.collectAsState()
    val converted = vm.totals(txns)
    val exp = converted.filter { it.kind == "expense" }; val inc = converted.filter { it.kind == "income" }
    val by = exp.groupBy { it.categoryId }.mapValues { e -> e.value.sumOf { it.amountMinor } }.entries.sortedByDescending { it.value }
    val total = by.sumOf { it.value }.coerceAtLeast(1L)
    val all by vm.allTxns.collectAsState()
    var open by rememberSaveable { mutableStateOf<String?>(null) }
    ScreenScaffold("Reports", onBack) {
        Column(Modifier.padding(horizontal = 16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton({ vm.month.value = ym.minusMonths(1) }, Modifier.size(48.dp)) { Icon(Icons.Rounded.ChevronLeft, "Previous month", tint = t.tx) }
                Text("${ym.month.name.lowercase().replaceFirstChar { it.uppercase() }} ${ym.year}", color = t.tx, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                IconButton({ vm.month.value = ym.plusMonths(1) }, Modifier.size(48.dp), enabled = ym < YearMonth.now()) { Icon(Icons.Rounded.ChevronRight, "Next month", tint = if (ym < YearMonth.now()) t.tx else t.line) }
            }
            HeroTile("Spent", Money.format(exp.sumOf { it.amountMinor }, cur), "Income ${Money.format(inc.sumOf { it.amountMinor }, cur)}")
            com.aevonex.pursio.engine.Compare.change(vm.totals(all), ym, Dates.today())?.let { d ->
                val name = ym.minusMonths(1).month.getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.getDefault())
                val than = if (ym == java.time.YearMonth.now()) "this time in $name" else name
                Text(if (d == 0L) "The same as $than" else "${Money.format(kotlin.math.abs(d), cur)} ${if (d < 0) "less" else "more"} than $than",
                    color = if (d > 0) t.warn else t.ok, style = MaterialTheme.typography.bodyMedium)
            }
            MonthBars(vm.totals(all), ym, cur) { vm.month.value = it; open = null }
            SectionLabel("By tag")
            if (by.isEmpty()) EmptyState("No spending this month", "Nothing to chart yet.")
            by.forEach { (cid, v) ->
                val c = cats.firstOrNull { it.id == cid }
                val key = cid ?: "none"
                val isOpen = open == key
                PCard(onClick = { open = if (isOpen) null else key }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CatBubble(c, 36); Spacer(Modifier.width(8.dp))
                        Column(Modifier.weight(1f)) {
                            Text(c?.name ?: "No tag", color = t.tx, style = MaterialTheme.typography.titleMedium)
                            Text("${(v * 100.0 / total).roundToInt().let { if (it == 0) "<1" else "$it" }}% of spending", color = t.mut, style = MaterialTheme.typography.bodySmall)
                        }
                        Text(Money.format(v, cur), color = t.tx, style = MaterialTheme.typography.titleMedium)
                        Icon(if (isOpen) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, if (isOpen) "Hide payments" else "Show payments", tint = t.mut)
                    }
                    Spacer(Modifier.height(8.dp)); Meter(v, total)
                }
                if (isOpen) txns.filter { it.kind == "expense" && it.categoryId == cid }.sortedByDescending { it.occurredAt }.forEach { tx -> TxnRow(tx, vm, cats, onClick = { onEdit(tx.id) }) }
            }
        }
    }
}

/** Spending for six months, ending this month (or at the chosen one if it is older). Tap a bar to open that month. */
@Composable
private fun MonthBars(all: List<TxnE>, selected: YearMonth, currency: String, onPick: (YearMonth) -> Unit) {
    val t = PT.c
    val end = if (selected < YearMonth.now().minusMonths(5)) selected else YearMonth.now()
    val months = (5L downTo 0L).map { end.minusMonths(it) }
    val sums = months.map { m -> all.filter { it.kind == "expense" && it.occurredAt >= Dates.startOfMonth(m) && it.occurredAt < Dates.endOfMonth(m) }.sumOf { it.amountMinor } }
    val peak = (sums.maxOrNull() ?: 0L).coerceAtLeast(1L)
    PCard {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
            months.forEachIndexed { i, m ->
                val on = m == selected
                val short = m.month.getDisplayName(java.time.format.TextStyle.SHORT, java.util.Locale.getDefault())
                Column(Modifier.weight(1f).clickable(role = Role.Tab) { onPick(m) }.semantics { contentDescription = "$short ${m.year}, spent ${Money.format(sums[i], currency)}" + if (on) ", selected" else "" }, horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.height(72.dp).fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
                        Box(Modifier.width(22.dp).height((72f * sums[i] / peak).coerceAtLeast(4f).dp).clip(RoundedCornerShape(6.dp)).background(if (on) t.pri else t.line))
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(short, color = if (on) t.tx else t.mut, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}
