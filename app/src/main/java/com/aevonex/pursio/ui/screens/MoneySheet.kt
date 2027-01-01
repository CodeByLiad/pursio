@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.aevonex.pursio.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aevonex.pursio.MainVm
import com.aevonex.pursio.core.Dates
import com.aevonex.pursio.core.Money
import com.aevonex.pursio.data.RecurringE
import com.aevonex.pursio.data.TxnE
import com.aevonex.pursio.data.newId
import com.aevonex.pursio.ui.components.*
import com.aevonex.pursio.ui.theme.PT

/**
 * The one place money is added or changed: a sheet over whatever screen you are on.
 * [editId] empty means a new entry.
 */
@Composable
fun MoneySheet(vm: MainVm, editId: String, onSaved: (TxnE) -> Unit, onDismiss: () -> Unit) {
    val t = PT.c
    val cats by vm.categories.collectAsState(); val accts by vm.accounts.collectAsState()
    val h by vm.homeShown.collectAsState()
    val cur = vm.settings.value.currency
    val existing = remember(editId) { vm.allTxns.value.firstOrNull { it.id == editId } }
    val isTransfer = existing?.kind == "transfer_out"
    var kind by rememberSaveable { mutableStateOf(when (existing?.kind) { "income" -> "income"; "transfer_out" -> "transfer"; else -> "expense" }) }
    var amount by rememberSaveable { mutableStateOf(existing?.let { Money.plain(it.amountMinor, cur) } ?: "") }
    var merchant by rememberSaveable { mutableStateOf(existing?.merchant ?: "") }
    var note by rememberSaveable { mutableStateOf(existing?.note ?: "") }
    var tag by rememberSaveable { mutableStateOf(vm.categories.value.firstOrNull { it.id == existing?.categoryId }?.name ?: "") }
    var acct by rememberSaveable { mutableStateOf(existing?.accountId) }
    var toAcct by rememberSaveable { mutableStateOf<String?>(null) }
    var at by rememberSaveable { mutableStateOf(existing?.occurredAt ?: System.currentTimeMillis()) }
    var confirmDel by rememberSaveable { mutableStateOf(false) }
    var repeat by rememberSaveable { mutableStateOf(false) }
    val parsed = Money.parse(amount, cur)
    // A new entry starts on the account you used last.
    val from = acct ?: (if (existing == null) vm.prefs.lastAccountId?.takeIf { id -> accts.any { it.id == id } } else null) ?: accts.firstOrNull()?.id
    // A transfer moves the same amount, so it only works between accounts in the same currency.
    val fromCur = accts.firstOrNull { it.id == from }?.currency
    val toOptions = accts.filter { it.id != from && it.currency == fromCur }
    val to = toAcct?.takeIf { id -> toOptions.any { it.id == id } } ?: toOptions.firstOrNull()?.id
    val canTransfer = accts.any { a -> accts.any { b -> b.id != a.id && b.currency == a.currency } }
    val valid = parsed != null && parsed > 0 && accts.isNotEmpty() && (kind != "transfer" || (from != null && to != null && from != to))
    val tagKind = if (kind == "income") "income" else "expense"
    val day = Dates.toDate(at)
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val focus = remember { FocusRequester() }
    // A new entry starts with the keyboard up; the short wait lets the sheet finish sliding in.
    if (existing == null) LaunchedEffect(Unit) { kotlinx.coroutines.delay(300); runCatching { focus.requestFocus() } }

    fun save() {
        val tagId = if (kind == "transfer") null else vm.tagId(tag, tagKind)
        when {
            kind == "transfer" && existing == null -> vm.transfer(from!!, to!!, parsed!!, note.trim(), at)
            existing != null && isTransfer -> vm.editTransfer(existing, parsed!!, note.trim(), at)
            existing != null -> vm.saveTxn(existing.copy(kind = kind, accountId = from ?: existing.accountId, amountMinor = parsed!!, merchant = merchant.trim(), categoryId = tagId, note = note.trim(), occurredAt = at))
            else -> {
                val account = from ?: accts.first().id
                vm.prefs.lastAccountId = account
                // A monthly cost is set aside from the budget, so its first payment must not count against today.
                val id = if (repeat && kind == "expense") "fix:" + newId() else newId()
                val tx = TxnE(id = id, accountId = account, kind = kind, amountMinor = parsed!!, categoryId = tagId, merchant = merchant.trim(), note = note.trim(), occurredAt = at)
                vm.saveTxn(tx)
                if (repeat) vm.addRecurring(RecurringE(accountId = account, kind = kind, amountMinor = parsed, categoryId = tagId,
                    merchant = merchant.trim(), dayOfMonth = day.dayOfMonth, lastRunKey = Dates.ymKey(day), askFirst = kind == "income"))
                onSaved(tx)
            }
        }
        onDismiss()
    }

    ModalBottomSheet(onDismiss, Modifier.statusBarsPadding(), sheetState = state, containerColor = t.bg) {
        Column(Modifier.fillMaxWidth().imePadding()) {
            Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                val tabs = buildList { add("expense" to "Expense"); add("income" to "Income"); if (existing == null && canTransfer) add("transfer" to "Transfer") }
                if (isTransfer) Text("Transfer", color = t.tx, style = MaterialTheme.typography.titleLarge)
                else tabs.forEach { (id, label) ->
                    val on = id == kind
                    Box(Modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(24.dp)).clickable(role = Role.Tab) { if (kind != id) { kind = id; tag = "" } }
                        .semantics { selected = on }, contentAlignment = Alignment.Center) {
                        Text(label, color = if (on) t.bg else t.mut, style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.clip(RoundedCornerShape(20.dp)).background(if (on) t.tx else Color.Transparent).padding(horizontal = 16.dp, vertical = 8.dp))
                    }
                }
                Spacer(Modifier.weight(1f))
                IconButton(onDismiss) { Icon(Icons.Rounded.Close, "Close", tint = t.tx) }
            }
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                val ink = if (parsed != null && parsed > 0) t.priText else t.mut
                Row(Modifier.padding(vertical = 8.dp), verticalAlignment = Alignment.Bottom) {
                    Text(cur, color = ink, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(end = 8.dp, bottom = 10.dp))
                    BasicTextField(amount, { v -> amount = v.filter { c -> c.isDigit() || c == '.' || c == ',' }.take(14) }, singleLine = true,
                        textStyle = TextStyle(color = ink, fontFamily = MaterialTheme.typography.bodyLarge.fontFamily, fontSize = 56.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-1).sp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), cursorBrush = SolidColor(t.pri),
                        modifier = Modifier.width(IntrinsicSize.Min).widthIn(min = 36.dp).focusRequester(focus).semantics { contentDescription = "Amount in $cur" },
                        decorationBox = { inner -> Box { if (amount.isEmpty()) Text("0", color = t.mut.copy(alpha = .6f), fontSize = 56.sp, fontWeight = FontWeight.ExtraBold); inner() } })
                }
                if (amount.isNotEmpty() && parsed == null) Text("Use up to ${Money.digits(cur)} decimals", color = t.warn, style = MaterialTheme.typography.bodySmall)
                if (existing == null && kind == "expense" && !repeat && h.plan != null && parsed != null && parsed > 0) {
                    val after = h.canSpendMinor - parsed
                    Text(if (after >= 0) "Leaves ${Money.format(after, cur)} today" else "${Money.format(-after, cur)} over today",
                        color = if (after >= 0) t.mut else t.warn, style = MaterialTheme.typography.labelLarge)
                }
                Spacer(Modifier.height(8.dp))
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(t.surf)) {
                    val choices = accts.map { it.id to it.name }
                    if (kind == "transfer" && !isTransfer) {
                        EntryRow(Icons.Rounded.AccountBalanceWallet) { AccountPick("From", accts.filter { a -> accts.any { b -> b.id != a.id && b.currency == a.currency } }.map { it.id to it.name }, from) { acct = it; toAcct = null } }
                        HorizontalDivider(color = t.line)
                        EntryRow(Icons.Rounded.South) { AccountPick("To", toOptions.map { it.id to it.name }, to) { toAcct = it } }
                        HorizontalDivider(color = t.line)
                    }
                    if (kind != "transfer") {
                        EntryRow(Icons.Rounded.Sell) { TagInput(tag, { tag = it }, cats.filter { it.kind == tagKind }.map { it.name }) }
                        HorizontalDivider(color = t.line)
                        EntryRow(Icons.Rounded.Storefront) { PlainInput(merchant, { merchant = it }, if (kind == "income") "From" else "Paid to", KeyboardCapitalization.Words) }
                        HorizontalDivider(color = t.line)
                        if (accts.size > 1) {
                            EntryRow(Icons.Rounded.AccountBalanceWallet) { AccountPick("Account", choices, from) { acct = it } }
                            HorizontalDivider(color = t.line)
                        }
                    }
                    DateRow(day) { d -> at = Dates.fromPickerMillis(d.atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli()) }
                    HorizontalDivider(color = t.line)
                    EntryRow(Icons.Rounded.EditNote) { PlainInput(note, { note = it }, "Note") }
                    if (existing == null && kind != "transfer") {
                        HorizontalDivider(color = t.line)
                        EntryRow(Icons.Rounded.Repeat) {
                            Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("Monthly", color = t.tx, style = MaterialTheme.typography.bodyLarge)
                                    if (repeat) Text("On the ${Dates.ordinal(day.dayOfMonth)}" + if (kind == "income") ", asks you first" else "", color = t.mut, style = MaterialTheme.typography.bodySmall)
                                }
                                Switch(repeat, { repeat = it }, Modifier.semantics { contentDescription = "Monthly" })
                            }
                        }
                    }
                }
                if (existing != null && existing.source != "manual") Text("Added from ${existing.source}. Change anything that is wrong.", color = t.mut, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 8.dp))
                if (existing != null) TextAction("Delete") { confirmDel = true }
            }
            // Save stays put under the fields, so it is reachable with the keyboard up.
            Box(Modifier.padding(horizontal = 16.dp, vertical = 12.dp).navigationBarsPadding()) {
                PrimaryButton(if (valid) "Save ${Money.format(parsed!!, cur)}" else "Save", ::save, enabled = valid)
            }
        }
    }
    if (confirmDel && existing != null) AlertDialog(onDismissRequest = { confirmDel = false }, title = { Text("Delete this entry?") },
        text = { Text(if (isTransfer) "Both sides of the transfer are removed." else "It is removed from your balances and reports.") },
        confirmButton = { TextButton({ vm.deleteTxn(existing.id); confirmDel = false; onDismiss() }) { Text("Delete") } },
        dismissButton = { TextButton({ confirmDel = false }) { Text("Cancel") } })
}

@Composable
private fun EntryRow(icon: ImageVector, content: @Composable () -> Unit) {
    val t = PT.c
    Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(start = 12.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(t.pri.copy(alpha = .12f)), contentAlignment = Alignment.Center) { Icon(icon, null, tint = t.priText, modifier = Modifier.size(20.dp)) }
        Spacer(Modifier.width(12.dp))
        Box(Modifier.weight(1f)) { content() }
    }
}

@Composable
private fun PlainInput(value: String, onChange: (String) -> Unit, hint: String, caps: KeyboardCapitalization = KeyboardCapitalization.Sentences) {
    val t = PT.c
    BasicTextField(value, onChange, Modifier.fillMaxWidth().semantics { contentDescription = hint }, singleLine = true,
        keyboardOptions = KeyboardOptions(capitalization = caps),
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = t.tx), cursorBrush = SolidColor(t.pri),
        decorationBox = { inner -> Box(Modifier.heightIn(min = 56.dp), contentAlignment = Alignment.CenterStart) { if (value.isEmpty()) Text(hint, color = t.mut, style = MaterialTheme.typography.bodyLarge); inner() } })
}

/** Two accounts sit side by side; more than that open a list. */
@Composable
private fun AccountPick(label: String, options: List<Pair<String, String>>, chosen: String?, onPick: (String) -> Unit) {
    val t = PT.c
    var open by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = t.tx, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        if (options.size <= 2) Row(Modifier.clip(RoundedCornerShape(12.dp)).background(t.bg).padding(horizontal = 3.dp)) {
            options.forEach { (id, name) ->
                val on = id == chosen
                Box(Modifier.heightIn(min = 48.dp).clickable(role = Role.RadioButton) { onPick(id) }.semantics { selected = on }, contentAlignment = Alignment.Center) {
                    Text(name, color = if (on) t.tx else t.mut, style = MaterialTheme.typography.labelLarge, maxLines = 1,
                        modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(if (on) t.surf else Color.Transparent).padding(horizontal = 14.dp, vertical = 8.dp))
                }
            }
        } else Box {
            TextAction(options.firstOrNull { it.first == chosen }?.second ?: "Choose") { open = true }
            DropdownMenu(open, { open = false }) { options.forEach { (id, name) -> DropdownMenuItem({ Text(name) }, { onPick(id); open = false }) } }
        }
    }
}

@Composable
private fun DateRow(day: java.time.LocalDate, onPick: (java.time.LocalDate) -> Unit) {
    val t = PT.c
    var open by rememberSaveable { mutableStateOf(false) }
    val today = Dates.today()
    val text = when (day) { today -> "Today"; today.minusDays(1) -> "Yesterday"; else -> day.format(java.time.format.DateTimeFormatter.ofPattern(if (day.year == today.year) "d MMM" else "d MMM yyyy")) }
    Box(Modifier.clickable(role = Role.Button, onClickLabel = "Choose a date") { open = true }) {
        EntryRow(Icons.Rounded.CalendarMonth) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Date", color = t.tx, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                Text(text, color = t.tx, style = MaterialTheme.typography.titleMedium)
            }
        }
    }
    if (open) {
        val ds = rememberDatePickerState(initialSelectedDateMillis = day.atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli())
        DatePickerDialog({ open = false },
            confirmButton = { TextButton({ ds.selectedDateMillis?.let { onPick(java.time.Instant.ofEpochMilli(it).atZone(java.time.ZoneOffset.UTC).toLocalDate()) }; open = false }) { Text("OK") } },
            dismissButton = { TextButton({ open = false }) { Text("Cancel") } }) { DatePicker(ds) }
    }
}
