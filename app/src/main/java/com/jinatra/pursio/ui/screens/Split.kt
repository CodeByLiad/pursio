@file:OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)

package com.jinatra.pursio.ui.screens

import androidx.compose.runtime.saveable.rememberSaveable
import android.content.Intent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.jinatra.pursio.MainVm
import com.jinatra.pursio.core.Dates
import com.jinatra.pursio.core.Money
import com.jinatra.pursio.data.*
import com.jinatra.pursio.engine.SplitEngine
import com.jinatra.pursio.ui.components.*
import com.jinatra.pursio.ui.theme.PT
import com.jinatra.pursio.ui.theme.neg

/** What a group looks like right now, from one place so every screen agrees. */
private class GroupView(val group: GroupE, val members: List<MemberE>, val expenses: List<SplitExpenseE>,
                        val shares: List<SplitShareE>, val settlements: List<SettlementE>) {
    val me: MemberE? = members.firstOrNull { it.isMe }
    val balances: Map<String, Long> = SplitEngine.balances(members.map { it.id },
        expenses.map { SplitEngine.Paid(it.paidBy, it.totalMinor) }, shares.map { SplitEngine.Owed(it.memberId, it.shareMinor) },
        settlements.map { SplitEngine.Settled(it.fromId, it.toId, it.amountMinor) })
    val myNet: Long get() = me?.let { balances[it.id] } ?: 0L
    fun name(id: String) = members.firstOrNull { it.id == id }?.name ?: "?"
}

@Composable
private fun rememberGroupView(vm: MainVm, id: String): GroupView? {
    val groups by vm.groups.collectAsState(); val members by vm.members.collectAsState()
    val ex by vm.splitExpenses.collectAsState(); val sh by vm.splitShares.collectAsState(); val st by vm.settlements.collectAsState()
    val g = groups.firstOrNull { it.id == id } ?: return null
    val e = ex.filter { it.groupId == id }; val ids = e.map { it.id }.toSet()
    return GroupView(g, members.filter { it.groupId == id }, e, sh.filter { it.expenseId in ids }, st.filter { it.groupId == id })
}

private fun netText(net: Long, cur: String) = when {
    net > 0 -> "You are owed ${Money.format(net, cur)}"
    net < 0 -> "You owe ${Money.format(-net, cur)}"
    else -> "All settled up"
}

// ---------------------------------------------------------------- Groups list
@Composable
fun SplitGroupsScreen(vm: MainVm, onBack: () -> Unit, onOpen: (String) -> Unit) {
    val t = PT.c
    val groups by vm.groups.collectAsState(); val cur = vm.settings.value.currency
    var adding by rememberSaveable { mutableStateOf(false) }
    ScreenScaffold("Split expenses", onBack) {
        Column(Modifier.padding(horizontal = 20.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Share a bill with friends or flatmates. They do not need the app. Only your own share counts as your spending.", color = t.mut, style = MaterialTheme.typography.bodyMedium)
            if (groups.isEmpty()) EmptyState("No groups yet", "Make one for your flat, a trip or a dinner.", "New group") { adding = true }
            groups.forEach { g ->
                val v = rememberGroupView(vm, g.id)
                PCard(onClick = { onOpen(g.id) }) {
                    Text(g.name, color = t.tx, style = MaterialTheme.typography.titleMedium)
                    Text((v?.members?.size ?: 0).let { if (it == 1) "1 person" else "$it people" }, color = t.mut, style = MaterialTheme.typography.bodySmall)
                    val net = v?.myNet ?: 0L
                    Text(netText(net, cur), color = if (net > 0) t.ok else if (net < 0) t.warn else t.mut, style = MaterialTheme.typography.bodyMedium)
                }
            }
            if (groups.isNotEmpty()) GhostButton("New group", { adding = true }, Modifier.fillMaxWidth())
        }
    }
    if (adding) {
        var name by rememberSaveable { mutableStateOf("") }; var others by rememberSaveable { mutableStateOf("") }
        AlertDialog(onDismissRequest = { adding = false }, title = { Text("New group") }, text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Field(name, { name = it }, "Group name")
                Field(others, { others = it }, "Others, separated by commas", supporting = "You are added automatically")
            }
        }, confirmButton = {
            TextButton({ vm.addGroup(name, others.split(',')) { adding = false; onOpen(it) } }, enabled = name.isNotBlank() && others.isNotBlank()) { Text("Create") }
        }, dismissButton = { TextButton({ adding = false }) { Text("Cancel") } })
    }
}

// ---------------------------------------------------------------- One group
@Composable
fun GroupScreen(vm: MainVm, id: String, onBack: () -> Unit, onAdd: (String) -> Unit) {
    val t = PT.c
    val v = rememberGroupView(vm, id); val cur = vm.settings.value.currency
    val accts by vm.accounts.collectAsState()
    val ctx = LocalContext.current
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    var addMember by rememberSaveable { mutableStateOf(false) }
    if (v == null) { ScreenScaffold("Group", onBack) { EmptyState("Group not found", "It may have been deleted.") }; return }
    val moves = SplitEngine.simplify(v.balances)
    fun summary(): String = buildString {
        append("${v.group.name}\n")
        if (moves.isEmpty()) append("Everyone is settled up.") else moves.forEach { append("${v.name(it.from)} pays ${v.name(it.to)} ${Money.format(it.amountMinor, cur)}\n") }
        append("\nSent from Pursio")
    }.trim()
    ScreenScaffold(v.group.name, onBack) {
        Column(Modifier.padding(horizontal = 20.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            PCard {
                Text(netText(v.myNet, cur), color = if (v.myNet > 0) t.ok else if (v.myNet < 0) t.warn else t.tx, style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(6.dp))
                v.members.filter { !it.isMe }.forEach { m ->
                    val b = v.balances[m.id] ?: 0L
                    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                        Text(m.name, color = t.tx, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                        Text(when { b > 0 -> "is owed ${Money.format(b, cur)}"; b < 0 -> "owes ${Money.format(-b, cur)}"; else -> "settled" }, color = if (b > 0) t.ok else if (b < 0) t.neg else t.mut, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            PrimaryButton("Add expense", { onAdd(id) }, Modifier.fillMaxWidth())
            if (moves.isNotEmpty()) {
                SectionLabel("Settle up")
                moves.forEach { m ->
                    PCard {
                        Text("${v.name(m.from)} pays ${v.name(m.to)} ${Money.format(m.amountMinor, cur)}", color = t.tx, style = MaterialTheme.typography.titleMedium)
                        Row { Spacer(Modifier.weight(1f)); TextAction("Mark as paid") { vm.settle(id, m.from, m.to, m.amountMinor, accts.firstOrNull()?.id, v.me?.id) } }
                    }
                }
            }
            SectionLabel("Expenses")
            if (v.expenses.isEmpty()) Text("Nothing added yet.", color = t.mut, style = MaterialTheme.typography.bodyMedium)
            v.expenses.forEach { e ->
                val mine = v.shares.firstOrNull { it.expenseId == e.id && it.memberId == v.me?.id }?.shareMinor ?: 0L
                PCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(e.title, color = t.tx, style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(4.dp))
                            Text("${v.name(e.paidBy)} paid \u00B7 ${Dates.toDate(e.occurredAt)} \u00B7 your share ${Money.format(mine, cur)}", color = t.mut, style = MaterialTheme.typography.bodySmall)
                        }
                        Text(Money.format(e.totalMinor, cur), color = t.tx, style = MaterialTheme.typography.titleMedium)
                    }
                    Row { Spacer(Modifier.weight(1f)); TextAction("Delete") { vm.deleteSplitExpense(e.id) } }
                }
            }
            if (v.settlements.isNotEmpty()) {
                SectionLabel("Payments")
                v.settlements.forEach { s ->
                    PCard { Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("${v.name(s.fromId)} paid ${v.name(s.toId)} ${Money.format(s.amountMinor, cur)}", color = t.tx, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                        TextAction("Undo") { vm.deleteSettlement(s.id) }
                    } }
                }
            }
            GhostButton("Share summary", {
                ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, summary()), "Share summary"))
            }, Modifier.fillMaxWidth())
            Row { TextAction("Add a person") { addMember = true }; Spacer(Modifier.weight(1f)); TextAction("Delete group") { confirmDelete = true } }
            Spacer(Modifier.height(24.dp))
        }
    }
    if (addMember) {
        var n by rememberSaveable { mutableStateOf("") }
        AlertDialog(onDismissRequest = { addMember = false }, title = { Text("Add a person") }, text = { Field(n, { n = it }, "Name") },
            confirmButton = { TextButton({ vm.addMember(id, n); addMember = false }, enabled = n.isNotBlank()) { Text("Add") } },
            dismissButton = { TextButton({ addMember = false }) { Text("Cancel") } })
    }
    if (confirmDelete) AlertDialog(onDismissRequest = { confirmDelete = false }, title = { Text("Delete this group?") },
        text = { Text("Its expenses and payments are removed, and so is your share of them from your spending.") },
        confirmButton = { TextButton({ vm.deleteGroup(id); confirmDelete = false; onBack() }) { Text("Delete", color = t.warn) } },
        dismissButton = { TextButton({ confirmDelete = false }) { Text("Cancel") } })
}

// ---------------------------------------------------------------- Add a shared expense
@Composable
fun SplitAddScreen(vm: MainVm, groupId: String, onDone: () -> Unit) {
    val t = PT.c
    val v = rememberGroupView(vm, groupId); val cur = vm.settings.value.currency
    val cats by vm.categories.collectAsState(); val accts by vm.accounts.collectAsState()
    if (v == null) { ScreenScaffold("Add expense", onDone) { EmptyState("Group not found", "") }; return }
    var title by rememberSaveable { mutableStateOf("") }; var amount by rememberSaveable { mutableStateOf("") }
    var paidBy by rememberSaveable { mutableStateOf(v.me?.id ?: v.members.first().id) }
    var picked by rememberSaveable { mutableStateOf(v.members.map { it.id }.toSet()) }
    var method by rememberSaveable { mutableStateOf("equal") }
    val entries = rememberSaveable(saver = androidx.compose.runtime.saveable.listSaver<androidx.compose.runtime.snapshots.SnapshotStateMap<String, String>, String>(
        save = { m -> m.map { "${it.key}\u0000${it.value}" } },
        restore = { l -> mutableStateMapOf<String, String>().also { m -> l.forEach { s -> val i = s.indexOf('\u0000'); m[s.substring(0, i)] = s.substring(i + 1) } } })) { mutableStateMapOf<String, String>() }
    var cat by rememberSaveable { mutableStateOf<String?>(null) }; var acct by rememberSaveable { mutableStateOf<String?>(null) }
    val total = Money.parse(amount, cur)
    val ids = v.members.map { it.id }.filter { it in picked }

    val shares: Map<String, Long>? = if (total == null || total <= 0 || ids.isEmpty()) null else when (method) {
        "equal" -> SplitEngine.equal(total, ids)
        "exact" -> ids.associateWith { Money.parse(entries[it] ?: "", cur) ?: 0L }.takeIf { SplitEngine.exactIsValid(total, it) }
        "percent" -> ids.associateWith { ((entries[it]?.replace(',', '.')?.takeIf { s -> s.matches(Regex("[0-9]*\\.?[0-9]*")) }?.toBigDecimalOrNull() ?: java.math.BigDecimal.ZERO) * java.math.BigDecimal(100)).toInt() }
            .takeIf { w -> w.values.sum() == 10_000 }?.let { SplitEngine.byWeights(total, it) }
        else -> ids.associateWith { entries[it]?.toIntOrNull() ?: 0 }.takeIf { w -> w.values.all { it > 0 } }?.let { SplitEngine.byWeights(total, it) }
    }
    val hint = when (method) {
        "exact" -> if (total != null) "Left to assign: " + Money.format(total - ids.sumOf { Money.parse(entries[it] ?: "", cur) ?: 0L }, cur) else null
        "percent" -> "Total: " + ids.fold(java.math.BigDecimal.ZERO) { a, m -> a + (entries[m]?.replace(',', '.')?.toBigDecimalOrNull() ?: java.math.BigDecimal.ZERO) }.stripTrailingZeros().toPlainString() + "% of 100%"
        else -> null
    }
    ScreenScaffold("Add expense", onDone) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(top = 8.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            PCard {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Field(title, { title = it }, "What was it for")
                    Field(amount, { amount = it }, "Total ($cur)", keyboard = KeyboardOptions(keyboardType = KeyboardType.Decimal), isError = amount.isNotEmpty() && total == null)
                    Dropdown("Paid by", v.members.map { it.id to it.name }, paidBy, { paidBy = it })
                }
            }
            PCard {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Split between", color = t.mut, style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        v.members.forEach { m -> Chip(m.id in picked, { picked = if (m.id in picked) picked - m.id else picked + m.id }, { Text(m.name) }, Modifier.heightIn(min = 48.dp)) }
                    }
                    Dropdown("How to split", listOf("equal" to "Equally", "exact" to "Exact amounts", "percent" to "Percent", "shares" to "Shares"), method, { method = it })
                    if (method != "equal") ids.forEach { m ->
                        Field(entries[m] ?: "", { entries[m] = it }, v.name(m) + when (method) { "exact" -> " ($cur)"; "percent" -> " (%)"; else -> " (shares)" },
                            keyboard = KeyboardOptions(keyboardType = if (method == "shares") KeyboardType.Number else KeyboardType.Decimal))
                    }
                    hint?.let { Text(it, color = if (shares != null) t.ok else t.mut, style = MaterialTheme.typography.bodyMedium) }
                }
            }
            if (v.me != null && v.me.id in picked) PCard {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Your share goes to", color = t.mut, style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        cats.filter { it.kind == "expense" }.forEach { c -> Chip(cat == c.id, { cat = c.id }, { Text(c.name) }, Modifier.heightIn(min = 48.dp)) }
                    }
                    if (accts.size > 1) Dropdown("Account", accts.map { it.id to it.name }, acct ?: accts.first().id, { acct = it })
                    if (shares != null) Text("Your share: " + Money.format(shares[v.me.id] ?: 0, cur) + ". That is what counts as your spending.", color = t.mut, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        Box(Modifier.padding(20.dp).navigationBarsPadding().imePadding()) {
            PrimaryButton("Save", {
                vm.addSplitExpense(groupId, title.trim().ifBlank { "Shared expense" }, total!!, paidBy, shares!!, cat, acct ?: accts.firstOrNull()?.id, System.currentTimeMillis(), v.me?.id)
                onDone()
            }, enabled = shares != null)
        }
    }
}
