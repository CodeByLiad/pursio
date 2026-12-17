@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.aevonex.pursio.ui.screens

import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.clickable
import com.aevonex.pursio.MainVm
import com.aevonex.pursio.ai.AiClient
import com.aevonex.pursio.ai.ChatMsg
import com.aevonex.pursio.core.Money
import com.aevonex.pursio.ui.components.*
import com.aevonex.pursio.ui.theme.AiViolet
import com.aevonex.pursio.ui.theme.PT
import com.aevonex.pursio.ui.theme.SmallShape
import kotlinx.coroutines.launch

/** Plain summary sent to the AI: aggregates only, never raw transactions. */
fun planSummary(vm: MainVm): String {
    val h = vm.homeShown.value; val p = h.plan ?: return "No monthly budget set yet."
    val c = h.currency
    return buildString {
        appendLine("Can spend today: ${Money.format(h.canSpendMinor, c)}")
        appendLine("Daily limit: ${Money.format(h.shownLimitMinor, c)}")
        appendLine("Monthly budget: ${Money.format(p.budgetMinor, c)}; spent so far: ${Money.format(p.spentMinor, c)}; left: ${Money.format(p.leftMinor, c)}")
        appendLine("Day ${p.day} of ${p.daysInMonth}; ${p.daysToGo} days to go; ideal daily spend ${Money.format(p.idealDailyMinor, c)}")
        appendLine(if (p.overPace) "Over the ideal pace by ${Money.format(p.paceDeltaMinor, c)}" else "Under the ideal pace by ${Money.format(-p.paceDeltaMinor, c)}")
        vm.goals.value.forEach { appendLine("Goal ${it.name}: ${Money.format(it.savedMinor, c)} of ${Money.format(it.targetMinor, c)}") }
    }
}

// ---------------------------------------------------------------- Onboarding (every step has Skip)
@Composable
fun OnboardingScreen(vm: MainVm) {
    val t = PT.c
    var step by remember { mutableIntStateOf(0) }
    var cur by rememberSaveable { mutableStateOf(java.util.Currency.getInstance(java.util.Locale.getDefault()).currencyCode.takeIf { runCatching { java.util.Currency.getInstance(it) }.isSuccess } ?: "USD") }
    var budget by rememberSaveable { mutableStateOf("") }
    var acct by rememberSaveable { mutableStateOf("Cash") }
    var opening by rememberSaveable { mutableStateOf("") }
    val last = 3
    fun finish(demo: Boolean) {
        val b = Money.parse(budget, cur) ?: 0L
        vm.finishOnboarding(cur, acct.ifBlank { "Cash" }, Money.parse(opening.ifBlank { "0" }, cur) ?: 0L, b, demo)
    }
    Column(Modifier.fillMaxSize().background(t.bg).statusBarsPadding().navigationBarsPadding().imePadding().padding(24.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) { repeat(last + 1) { i -> Box(Modifier.height(4.dp).width(if (i == step) 24.dp else 12.dp).clip(RoundedCornerShape(2.dp)).background(if (i <= step) t.pri else t.line)) } }
            TextAction("Skip") { if (step < last) step++ else finish(false) }
        }
        Spacer(Modifier.height(32.dp))
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            when (step) {
                0 -> {
                    Text("Pursio", color = t.priText, style = MaterialTheme.typography.titleMedium)
                    Text("One number a day: what you can spend.", color = t.tx, style = MaterialTheme.typography.headlineMedium)
                    Text("Set a monthly budget and Pursio spreads it over the days left, then adjusts as you spend. Everything stays on this phone, encrypted. No account, no ads.", color = t.mut, style = MaterialTheme.typography.bodyLarge)
                }
                1 -> {
                    Text("Your currency", color = t.tx, style = MaterialTheme.typography.headlineMedium)
                    Text("Use any currency. You can add accounts in others later.", color = t.mut, style = MaterialTheme.typography.bodyLarge)
                    Field(cur, { cur = it.uppercase().take(3) }, "Currency code", isError = cur.length == 3 && runCatching { java.util.Currency.getInstance(cur) }.isFailure, supporting = "For example USD, EUR, BDT, INR, GBP")
                    Field(acct, { acct = it }, "First account name")
                    Field(opening, { opening = it }, "Money in it now (optional)", keyboard = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                }
                2 -> {
                    Text("Your monthly budget", color = t.tx, style = MaterialTheme.typography.headlineMedium)
                    Text("How much can you spend this month, after rent and savings? A rough number is fine. You can change it any time.", color = t.mut, style = MaterialTheme.typography.bodyLarge)
                    Field(budget, { budget = it }, "Monthly budget ($cur)", keyboard = KeyboardOptions(keyboardType = KeyboardType.Decimal), isError = budget.isNotEmpty() && Money.parse(budget, cur) == null)
                }
                else -> {
                    Text("Ready", color = t.tx, style = MaterialTheme.typography.headlineMedium)
                    Text("Auto-capture from notifications and messages, AI planning and sync are optional and off by default. You can turn them on in Settings and More.", color = t.mut, style = MaterialTheme.typography.bodyLarge)
                    GhostButton("Explore with sample data first", { finish(true) }, Modifier.fillMaxWidth())
                }
            }
        }
        val valid = when (step) { 1 -> cur.length == 3 && runCatching { java.util.Currency.getInstance(cur) }.isSuccess; 2 -> budget.isEmpty() || Money.parse(budget, cur) != null; else -> true }
        PrimaryButton(if (step < last) "Continue" else "Start", { if (step < last) step++ else finish(false) }, enabled = valid)
    }
}
