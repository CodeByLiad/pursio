@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.aevonex.pursio.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.aevonex.pursio.MainVm
import com.aevonex.pursio.core.Dates
import com.aevonex.pursio.core.Money
import com.aevonex.pursio.data.RecurringE
import com.aevonex.pursio.data.TxnE
import com.aevonex.pursio.ui.components.*
import com.aevonex.pursio.ui.theme.PT

/**
 * The one place money is added or changed: a sheet over whatever screen you are on.
 * [editId] empty means a new entry, starting with [startAmount] and [startKind].
 */
@Composable
fun MoneySheet(vm: MainVm, editId: String, startAmount: String, startKind: String, onSaved: (TxnE) -> Unit, onDismiss: () -> Unit) {
    val t = PT.c
    val cats by vm.categories.collectAsState(); val accts by vm.accounts.collectAsState(); val bal by vm.balances.collectAsState()
    val h by vm.homeShown.collectAsState()
    val cur = vm.settings.value.currency
    val existing = remember(editId) { vm.allTxns.value.firstOrNull { it.id == editId } }
    val isTransfer = existing?.kind == "transfer_out"
    var kind by rememberSaveable { mutableStateOf(when (existing?.kind) { null -> startKind; "income" -> "income"; "transfer_out" -> "transfer"; else -> "expense" }) }
    var amount by rememberSaveable { mutableStateOf(existing?.let { Money.plain(it.amountMinor, cur) } ?: startAmount) }
    var merchant by rememberSaveable { mutableStateOf(existing?.merchant ?: "") }
    var note by rememberSaveable { mutableStateOf(existing?.note ?: "") }
    var cat by rememberSaveable { mutableStateOf(existing?.categoryId) }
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
    val catKind = if (kind == "income") "income" else "expense"
    val day = Dates.toDate(at)
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    fun save() {
        when {
            kind == "transfer" && existing == null -> vm.transfer(from!!, to!!, parsed!!, note.trim(), at)
            existing != null && isTransfer -> vm.editTransfer(existing, parsed!!, note.trim(), at)
            existing != null -> vm.saveTxn(existing.copy(kind = kind, accountId = from ?: existing.accountId, amountMinor = parsed!!, merchant = merchant.trim(), categoryId = cat, note = note.trim(), occurredAt = at))
            else -> {
                val account = from ?: accts.first().id
                vm.prefs.lastAccountId = account
                val tx = TxnE(accountId = account, kind = kind, amountMinor = parsed!!, categoryId = cat, merchant = merchant.trim(), note = note.trim(), occurredAt = at)
                vm.saveTxn(tx)
                if (repeat) vm.addRecurring(RecurringE(accountId = account, kind = kind, amountMinor = parsed, categoryId = cat,
                    merchant = merchant.trim(), dayOfMonth = day.dayOfMonth, lastRunKey = Dates.ymKey(day), askFirst = kind == "income"))
                onSaved(tx)
            }
        }
        onDismiss()
    }

    ModalBottomSheet(onDismiss, Modifier.statusBarsPadding(), sheetState = state, containerColor = t.bg) {
        Column(Modifier.fillMaxWidth().imePadding()) {
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!isTransfer) SegPills(buildList { add("expense" to "Money out"); add("income" to "Money in"); if (existing == null && canTransfer) add("transfer" to "Move") }, kind) { if (kind != it) { kind = it; cat = null } }
                AmountHero(amount, { amount = it }, cur, when (kind) { "income" -> "Money in"; "transfer" -> "Amount to move"; else -> "Money out" }, t.tx,
                    error = if (amount.isNotEmpty() && parsed == null) "Use a positive number with up to ${Money.digits(cur)} decimals" else null,
                    autoFocus = existing == null && amount.isEmpty())
                if (parsed != null && parsed > 0) {
                    CoinPile(parsed, cur, Modifier.fillMaxWidth())
                    if (existing == null && kind == "expense" && h.plan != null) {
                        val after = h.canSpendMinor - parsed
                        Text(if (after >= 0) "Leaves ${Money.format(after, cur)} today" else "${Money.format(-after, cur)} over today",
                            color = if (after >= 0) t.mut else t.warn, style = MaterialTheme.typography.labelLarge, modifier = Modifier.align(Alignment.CenterHorizontally))
                    }
                }
                if (kind == "transfer" && !isTransfer) {
                    Dropdown("From account", accts.filter { a -> accts.any { b -> b.id != a.id && b.currency == a.currency } }.map { it.id to it.name }, from, { acct = it; toAcct = null })
                    Dropdown("To account", toOptions.map { it.id to it.name }, to, { toAcct = it })
                }
                if (kind != "transfer") {
                    CategoryPicker(cats.filter { it.kind == catKind }, cat, { cat = it }) { vm.newCategory(it, catKind) }
                    Field(merchant, { merchant = it }, if (kind == "income") "From" else "Where", leading = if (kind == "income") Icons.Rounded.Person else Icons.Rounded.Storefront,
                        hint = if (kind == "income") "who paid (optional)" else "shop or person")
                    if (accts.size > 1) {
                        Text(if (kind == "income") "Paid into" else "Paid from", color = t.mut, style = MaterialTheme.typography.labelLarge)
                        AccountChips(accts, bal, from, { acct = it })
                    }
                }
                DateField("Date", day, { d -> at = Dates.fromPickerMillis(d.atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli()) })
                Field(note, { note = it }, "Note", leading = Icons.Rounded.EditNote, hint = "anything to remember")
                if (existing == null && kind != "transfer") ToggleRow("Repeat every month", if (kind == "income") "On the ${Dates.ordinal(day.dayOfMonth)}, asks you first" else "On the ${Dates.ordinal(day.dayOfMonth)}, added for you", repeat) { repeat = it }
                if (existing != null && existing.source != "manual") Text("Added from ${existing.source}. Change anything that is wrong.", color = t.mut, style = MaterialTheme.typography.bodySmall)
                if (existing != null) TextAction("Delete transaction") { confirmDel = true }
            }
            // Save stays put under the fields, so it is reachable with the keyboard up.
            Box(Modifier.padding(horizontal = 16.dp, vertical = 12.dp).navigationBarsPadding()) {
                PrimaryButton(if (existing != null) "Save changes" else when (kind) { "income" -> "Save income"; "transfer" -> "Move money"; else -> "Save expense" }, ::save, enabled = valid)
            }
        }
    }
    if (confirmDel && existing != null) AlertDialog(onDismissRequest = { confirmDel = false }, title = { Text("Delete this transaction?") },
        text = { Text(if (isTransfer) "Both sides of the transfer are removed." else "It is removed from your balances and reports.") },
        confirmButton = { TextButton({ vm.deleteTxn(existing.id); confirmDel = false; onDismiss() }) { Text("Delete") } },
        dismissButton = { TextButton({ confirmDel = false }) { Text("Cancel") } })
}
