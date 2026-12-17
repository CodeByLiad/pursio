@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.aevonex.pursio.ui.screens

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
fun AccountsScreen(vm: MainVm, onBack: () -> Unit) {
    val t = PT.c
    val accts by vm.accounts.collectAsState(); val bal by vm.balances.collectAsState()
    var add by rememberSaveable { mutableStateOf(false) }
    var editId by rememberSaveable { mutableStateOf<String?>(null) }
    ScreenScaffold("Accounts", onBack) {
        Column(Modifier.padding(horizontal = 20.dp).verticalScroll(rememberScrollState()).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            accts.groupBy { it.currency }.forEach { (cur, list) ->
                PCard { Text("Total in $cur", color = t.mut, style = MaterialTheme.typography.labelLarge); Text(Money.format(list.sumOf { bal[it.id] ?: 0L }, cur), color = t.tx, style = MaterialTheme.typography.headlineMedium) }
            }
            PrimaryButton("Add an account", { add = true })
            accts.forEach { a ->
                PCard(onClick = { editId = a.id }) { Row(verticalAlignment = Alignment.CenterVertically) {
                    IconBadge(when (a.type) { "cash" -> Icons.Rounded.Payments; "card" -> Icons.Rounded.CreditCard; "wallet" -> Icons.Rounded.AccountBalanceWallet; else -> Icons.Rounded.AccountBalance }, t.priText); Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) { Text(a.name, color = t.tx, style = MaterialTheme.typography.titleMedium); Text(a.type.replaceFirstChar { it.uppercase() } + " \u00B7 " + a.currency, color = t.mut, style = MaterialTheme.typography.bodySmall) }
                    Text(Money.format(bal[a.id] ?: 0, a.currency), color = t.tx, style = MaterialTheme.typography.titleMedium)
                } }
            }
        }
    }
    val editing = accts.firstOrNull { it.id == editId }
    if (add || editing != null) AccountDialog(vm.settings.value.currency, editing, canArchive = accts.size > 1, { add = false; editId = null }, { vm.archiveAccount(it.id); editId = null }) { vm.saveAccount(it); add = false; editId = null }
}

@Composable
private fun AccountDialog(defCur: String, existing: AccountE?, canArchive: Boolean, onDismiss: () -> Unit, onArchive: (AccountE) -> Unit, onSave: (AccountE) -> Unit) {
    var name by rememberSaveable { mutableStateOf(existing?.name ?: "") }; var cur by rememberSaveable { mutableStateOf(existing?.currency ?: defCur) }
    var open by rememberSaveable { mutableStateOf(existing?.let { Money.plain(it.openingMinor, it.currency) } ?: "") }
    var type by rememberSaveable { mutableStateOf(existing?.type ?: "bank") }
    val ov = if (open.isBlank()) 0L else Money.parse(open, cur)
    AlertDialog(onDismissRequest = onDismiss, title = { Text(if (existing == null) "New account" else "Edit account") }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Field(name, { name = it }, "Name")
            @OptIn(ExperimentalLayoutApi::class)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf("cash", "bank", "card", "wallet").forEach { Chip(type == it, { type = it }, { Text(it.replaceFirstChar { c -> c.uppercase() }) }) } }
            if (existing == null) Field(cur, { cur = it.uppercase().take(3) }, "Currency code") else Text("Currency: $cur (cannot change once money has moved)", color = PT.c.mut, style = MaterialTheme.typography.bodySmall)
            Field(open, { open = it }, "Opening balance", keyboard = KeyboardOptions(keyboardType = KeyboardType.Decimal), isError = ov == null)
            if (existing != null && canArchive) TextAction("Archive this account") { onArchive(existing) }
        }
    }, confirmButton = { TextButton({ onSave((existing ?: AccountE(name = "", type = type, currency = cur)).copy(name = name.trim(), type = type, currency = cur, openingMinor = ov ?: 0)) }, enabled = name.isNotBlank() && cur.length == 3 && ov != null) { Text("Save") } },
        dismissButton = { TextButton(onDismiss) { Text("Cancel") } })
}

// ---------------------------------------------------------------- Review queue
@Composable
fun ReviewScreen(vm: MainVm, onBack: () -> Unit) {
    val t = PT.c
    val rev by vm.reviews.collectAsState(); val cats by vm.categories.collectAsState()
    val cur = vm.settings.value.currency
    ScreenScaffold("Needs review", onBack) {
        LazyColumn(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(16.dp), contentPadding = PaddingValues(top = 4.dp, bottom = 32.dp)) {
            item { if (rev.isNotEmpty()) Text("Pursio was not sure about these. Pick a category and add them, or ignore.", color = t.mut, style = MaterialTheme.typography.bodyMedium) }
            if (rev.isEmpty()) item { EmptyState("All clear", "Messages Pursio could not read with confidence show up here.") }
            items(rev, key = { it.id }) { r ->
                var cat by rememberSaveable { mutableStateOf<String?>(null) }
                val inc = r.amountMinor < 0
                Column(Modifier.fillMaxWidth().clip(com.aevonex.pursio.ui.theme.CardShape).background(t.surf).padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Row(verticalAlignment = Alignment.Top) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(r.merchant.ifBlank { "Unknown" }, color = t.tx, style = MaterialTheme.typography.titleLarge)
                            Spacer(Modifier.height(4.dp))
                            Text("From ${if (r.source == "sms") "an SMS" else "a notification"} \u00B7 ${Dates.label(r.receivedAt)}", color = t.mut, style = MaterialTheme.typography.bodySmall)
                        }
                        Text((if (inc) "+" else "\u2212") + Money.format(kotlin.math.abs(r.amountMinor), cur), color = if (inc) t.ok else t.neg, style = MaterialTheme.typography.titleLarge)
                    }
                    Text("\u201C${r.rawText}\u201D", color = t.mut, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.fillMaxWidth().clip(SmallShape).background(t.bg).padding(12.dp))
                    Spacer(Modifier.height(4.dp))
                    Text("Category", color = t.mut, style = MaterialTheme.typography.labelLarge)
                    @OptIn(ExperimentalLayoutApi::class)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
fun ReportsScreen(vm: MainVm, onBack: () -> Unit) {
    val t = PT.c
    val cur = vm.settings.value.currency
    val ym by vm.month.collectAsState(); val txns by vm.monthTxns.collectAsState(); val cats by vm.categories.collectAsState()
    val exp = txns.filter { it.kind == "expense" }; val inc = txns.filter { it.kind == "income" }
    val by = exp.groupBy { it.categoryId }.mapValues { e -> e.value.sumOf { it.amountMinor } }.entries.sortedByDescending { it.value }
    val top = by.firstOrNull()?.value ?: 1L
    ScreenScaffold("Reports", onBack) {
        Column(Modifier.padding(horizontal = 20.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton({ vm.month.value = ym.minusMonths(1) }, Modifier.size(48.dp)) { Icon(Icons.Rounded.ChevronLeft, "Previous month", tint = t.tx) }
                Text("${ym.month.name.lowercase().replaceFirstChar { it.uppercase() }} ${ym.year}", color = t.tx, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                IconButton({ vm.month.value = ym.plusMonths(1) }, Modifier.size(48.dp), enabled = ym < YearMonth.now()) { Icon(Icons.Rounded.ChevronRight, "Next month", tint = if (ym < YearMonth.now()) t.tx else t.line) }
            }
            PCard { Row {
                Column(Modifier.weight(1f)) { Text("Spent", color = t.mut, style = MaterialTheme.typography.labelLarge); Text(Money.format(exp.sumOf { it.amountMinor }, cur), color = t.neg, style = MaterialTheme.typography.titleLarge) }
                Column(Modifier.weight(1f)) { Text("Income", color = t.mut, style = MaterialTheme.typography.labelLarge); Text(Money.format(inc.sumOf { it.amountMinor }, cur), color = t.ok, style = MaterialTheme.typography.titleLarge) }
            } }
            SectionLabel("By category")
            if (by.isEmpty()) EmptyState("No spending this month", "Nothing to chart yet.")
            by.forEach { (cid, v) ->
                val c = cats.firstOrNull { it.id == cid }
                PCard { Row(verticalAlignment = Alignment.CenterVertically) { CatBubble(c, 36); Spacer(Modifier.width(10.dp)); Text(c?.name ?: "Uncategorised", color = t.tx, modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium); Text(Money.format(v, cur), color = t.tx, style = MaterialTheme.typography.titleMedium) }
                    Spacer(Modifier.height(6.dp)); Meter(v, top) }
            }
        }
    }
}

