package com.aevonex.pursio.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.aevonex.pursio.MainVm
import com.aevonex.pursio.core.Dates
import com.aevonex.pursio.core.Money
import com.aevonex.pursio.data.RecurringE
import com.aevonex.pursio.ui.components.*
import com.aevonex.pursio.ui.theme.PT
import java.time.LocalDate

/** The next "ask me first" item whose pay day has come and has not been answered, with its due date. */
@Composable
internal fun rememberRepeatDue(vm: MainVm): Pair<RecurringE, LocalDate>? {
    val list by vm.recurring.collectAsState()
    val today = Dates.today()
    val open by vm.accounts.collectAsState()
    return list.filter { r -> open.any { it.id == r.accountId } }.mapNotNull { r -> vm.repo.dueDate(r, today)?.let { r to it } }.minByOrNull { it.second }
}

/** "Salary is due today. Did it arrive?" Nothing is added to the balance until the user says yes. */
@Composable
internal fun RepeatDueCard(vm: MainVm, item: Pair<RecurringE, LocalDate>) {
    val t = PT.c
    val (r, due) = item
    val cur = vm.settings.value.currency
    val accts by vm.accounts.collectAsState(); val bal by vm.balances.collectAsState()
    val acctName = accts.firstOrNull { it.id == r.accountId }?.name ?: ""
    val income = r.kind == "income"
    var open by rememberSaveable(r.id, due.toString()) { mutableStateOf(false) }
    val today = Dates.today()
    val when_ = if (due == today) "is due today" else "was due on ${Dates.ordinal(due.dayOfMonth)} ${due.month.getDisplayName(java.time.format.TextStyle.SHORT, java.util.Locale.getDefault())}"
    PCard(gap = 8.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("${r.merchant} $when_", color = t.tx, style = MaterialTheme.typography.titleMedium)
                if (acctName.isNotBlank()) Text((if (income) "Into " else "From ") + acctName, color = t.mut, style = MaterialTheme.typography.bodySmall)
            }
            Text(Money.format(r.amountMinor, cur), color = if (income) t.ok else t.tx, style = MaterialTheme.typography.titleMedium)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            PrimaryButton(if (income) "Yes" else "Yes", { open = true }, Modifier.weight(1f))
            GhostButton("Not yet", { vm.snoozeRepeat(r) })
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Nothing is added until you say yes.", color = t.mut, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
            Box(Modifier.heightIn(min = 48.dp).clickable(role = Role.Button) { vm.skipRepeat(r, due) }.padding(start = 12.dp), contentAlignment = Alignment.Center) {
                Text("Skip", color = t.priText, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
    if (open) {
        var amt by rememberSaveable { mutableStateOf(Money.plain(r.amountMinor, cur)) }
        var acct by rememberSaveable { mutableStateOf(r.accountId.takeIf { id -> accts.any { it.id == id } } ?: accts.firstOrNull()?.id) }
        var onToday by rememberSaveable { mutableStateOf(true) }
        val av = Money.parse(amt, cur)
        AlertDialog(onDismissRequest = { open = false },
            title = { Text(if (income) "${r.merchant} received" else "${r.merchant} paid") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Change anything that was different this month. Next month still asks for ${Money.format(r.amountMinor, cur)}.", color = t.mut, style = MaterialTheme.typography.bodySmall)
                    Field(amt, { amt = it }, "Amount", keyboard = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal), isError = amt.isNotEmpty() && (av == null || av <= 0))
                    if (due != today) SegPills(listOf("today" to "Today", "due" to "On ${Dates.ordinal(due.dayOfMonth)}"), if (onToday) "today" else "due") { onToday = it == "today" }
                    if (accts.size > 1) AccountChips(accts, bal, acct, { acct = it })
                }
            },
            confirmButton = { TextButton({ vm.confirmRepeat(r, due, av!!, acct ?: r.accountId, if (onToday) today else due); open = false }, enabled = av != null && av > 0 && acct != null) { Text("Add") } },
            dismissButton = { TextButton({ open = false }) { Text("Cancel") } })
    }
}
