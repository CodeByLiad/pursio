package com.aevonex.pursio.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.aevonex.pursio.MainVm
import com.aevonex.pursio.core.Dates
import com.aevonex.pursio.core.Money
import com.aevonex.pursio.data.TxnE
import com.aevonex.pursio.ui.components.*
import com.aevonex.pursio.ui.theme.PT
import com.aevonex.pursio.ui.theme.neg

private fun sourceLabel(s: String) = when (s) { "sms" -> "SMS"; "notification" -> "Notification"; "email" -> "Email"; else -> s }
private val generic = Regex("payment|successful|transaction|received|debited|credited|alert", RegexOption.IGNORE_CASE)
private fun suggested(g: List<TxnE>) = (g.firstOrNull { !it.merchant.equals("Unknown", true) && !generic.containsMatchIn(it.merchant) } ?: g.firstOrNull { !it.merchant.equals("Unknown", true) } ?: g.first()).id

/** One screen to go through every payment Pursio saw more than once, group by group, before anything is removed. */
@Composable
fun DuplicatesScreen(vm: MainVm, onBack: () -> Unit) {
    val t = PT.c
    val cur = vm.settings.collectAsState().value.currency
    var groups by remember { mutableStateOf<List<List<TxnE>>?>(null) }
    var removed by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { vm.findDuplicates { groups = it } }
    ScreenScaffold("Duplicate captures", onBack) {
        val gs = groups
        when {
            gs == null -> Text("Looking\u2026", color = t.mut, modifier = Modifier.padding(20.dp))
            gs.isEmpty() -> EmptyState(if (removed > 0) "All tidy" else "No duplicates", if (removed > 0) "Removed $removed repeated ${if (removed == 1) "copy" else "copies"}." else "Nothing was captured twice.", null) {}
            else -> LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                item {
                    Text("${gs.size} ${if (gs.size == 1) "payment" else "payments"} seen more than once. A bank message can reach you as an SMS, again in Truecaller or Messages, and as an email alert. Same direction and amount within 4 hours is listed here. Choose the entry to keep in each group; the others are removed. Skip a group if they really are separate payments.",
                        color = t.mut, style = MaterialTheme.typography.bodyMedium)
                }
                items(gs, key = { g -> g.joinToString { it.id } }) { g ->
                    var keep by remember(g) { mutableStateOf(suggested(g)) }
                    var rename by remember(g) { mutableStateOf<String?>(null) }
                    val income = g.first().kind == "income"
                    PCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(Money.format(g.first().amountMinor, cur, signed = income), color = if (income) t.ok else t.neg, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
                            Text("${g.size} copies", color = t.mut, style = MaterialTheme.typography.labelLarge)
                        }
                        Text("Tap the one to keep", color = t.mut, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 2.dp, bottom = 8.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            g.forEach { e ->
                                val on = e.id == keep
                                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(if (on) t.pri.copy(alpha = .14f) else t.bg).clickable { keep = e.id }.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(e.merchant.ifBlank { "No name" }, color = t.tx, style = MaterialTheme.typography.titleMedium)
                                        Spacer(Modifier.height(4.dp))
                                        Text(Dates.label(e.occurredAt) + " \u00B7 " + sourceLabel(e.source), color = t.mut, style = MaterialTheme.typography.bodySmall)
                                    }
                                    Icon(if (on) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked, if (on) "Keeping this one" else "Remove this one", tint = if (on) t.priText else t.line)
                                }
                            }
                        }
                        val kept = g.first { it.id == keep }
                        val betterName = g.firstOrNull { !it.merchant.equals("Unknown", true) && !generic.containsMatchIn(it.merchant) }?.merchant?.takeIf { it != kept.merchant }
                        if (betterName != null) Text("The kept entry is called \u201C${kept.merchant}\u201D. Another copy knew it as \u201C$betterName\u201D.", color = t.mut, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 10.dp))
                        Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            GhostButton("Not duplicates", { groups = groups?.filter { it !== g } }, Modifier.weight(1f))
                            PrimaryButton(if (betterName != null) "Keep, use better name" else "Keep this one", {
                                vm.mergeGroup(g, keep, betterName) { removed += it; groups = groups?.filter { x -> x !== g } }
                            }, Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}
