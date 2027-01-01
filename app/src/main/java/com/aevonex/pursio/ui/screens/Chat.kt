@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.aevonex.pursio.ui.screens

import android.content.Intent
import com.aevonex.pursio.ai.AiActions
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.aevonex.pursio.MainVm
import com.aevonex.pursio.ai.AiClient
import com.aevonex.pursio.ai.AiData
import com.aevonex.pursio.core.Money
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardCapitalization
import com.aevonex.pursio.ai.AiProviders
import com.aevonex.pursio.ai.ChatMsg
import com.aevonex.pursio.core.Dates
import com.aevonex.pursio.data.ChatE
import com.aevonex.pursio.ui.components.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.rememberDrawerState
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.ui.platform.LocalDensity
import com.aevonex.pursio.ui.theme.AiViolet
import com.aevonex.pursio.ui.theme.PT
import com.aevonex.pursio.ui.theme.neg
import com.aevonex.pursio.ui.theme.SmallShape
import kotlinx.coroutines.launch
import java.time.format.DateTimeFormatter

@Composable
fun AiScreen(vm: MainVm, onBack: () -> Unit, onHistory: () -> Unit) {
    val st by vm.settings.collectAsState()
    if (st.aiMode == "api" || st.aiMode == "rules" || st.aiMode == "local") AiChat(vm, onBack, onHistory) else AiSetup(vm, onBack)
}

// ---------------------------------------------------------------- Setup
@Composable
fun AiSetup(vm: MainVm, onBack: () -> Unit) {
    val t = PT.c
    val st by vm.settings.collectAsState()
    val ctx = LocalContext.current
    var provider by rememberSaveable { mutableStateOf(st.aiProvider) }
    val p = AiProviders.byId(provider)
    var url by rememberSaveable { mutableStateOf(if (st.aiProvider == provider && st.aiBaseUrl.isNotBlank()) st.aiBaseUrl else p.baseUrl) }
    var model by rememberSaveable { mutableStateOf(if (st.aiProvider == provider && st.aiModel.isNotBlank()) st.aiModel else p.model) }
    var pickModelSetup by remember { mutableStateOf(false) }
    var key by remember { mutableStateOf("") }
    val urlOk = url.trim().startsWith("https://") && url.trim().length > 12
    ScreenScaffold("Set up AI", onBack) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(top = 4.dp, bottom = 24.dp).imePadding(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text("AI needs a model to think with. Nothing is sent anywhere until you choose, and the app's rules always check what it suggests.", color = t.mut, style = MaterialTheme.typography.bodyLarge)
            FormCard("1. Choose a service") {
                Dropdown("Provider", AiProviders.all.map { it.id to it.label }, provider, { id ->
                    provider = id; val np = AiProviders.byId(id); url = np.baseUrl; model = np.model
                })
                if (p.keyUrl.isNotBlank()) Row(Modifier.fillMaxWidth().clip(SmallShape).background(AiViolet.copy(alpha = .12f)).padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Key, null, tint = AiViolet); Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Sign in at ${p.label}, create a key and copy it.", color = t.tx, style = MaterialTheme.typography.bodyMedium)
                        TextAction("Open ${p.keyUrl.removePrefix("https://").substringBefore('/')}") { runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(p.keyUrl))) } }
                    }
                } else Text("Enter the address and model of any service that follows the OpenAI chat format, including one you host yourself.", color = t.mut, style = MaterialTheme.typography.bodyMedium)
            }
            FormCard("2. Paste your key") {
                Field(key, { key = it }, "API key", visual = true, supporting = if (st.hasApiKey) "A key is already stored. Leave this blank to keep it." else "Stored encrypted on this phone. Pursio sends a summary of your plan (account, tag, bill, goal and debt names with amounts), never your transactions.", leading = Icons.Rounded.Key)
            }
            var advanced by rememberSaveable { mutableStateOf(false) }
            FormCard("3. Pick a model") {
                Field(model, { model = it }, "Model name", supporting = "Providers retire models now and then. If you get a 404, change this.")
                if (key.isNotBlank() || st.hasApiKey) TonalButton("Pick from the provider's list", Icons.Rounded.ArrowDropDown, { pickModelSetup = true }, Modifier.fillMaxWidth())
                TextAction(if (advanced) "Hide service address" else "Change service address") { advanced = !advanced }
                if (advanced) Field(url, { url = it }, "Service address", isError = url.isNotBlank() && !urlOk, supporting = if (url.isNotBlank() && !urlOk) "Must start with https:// so your key is not sent in the open" else null)
            }
            PrimaryButton("Save and open chat", {
                if (key.isNotBlank()) vm.secrets.putApiKey(key.trim()); vm.edit { aiMode = "api"; aiProvider = provider; aiBaseUrl = url.trim(); aiModel = model.trim() }
            }, enabled = urlOk && model.isNotBlank() && (key.isNotBlank() || st.hasApiKey))
            if (pickModelSetup) ModelPickerSheet(p.protocol, url.trim(), key.trim().ifBlank { vm.secrets.apiKey().orEmpty() }, model, { model = it; pickModelSetup = false }, { pickModelSetup = false })
            var testing by remember { mutableStateOf(false) }; var testMsg by remember { mutableStateOf<String?>(null) }
            val testScope = rememberCoroutineScope()
            if (urlOk && model.isNotBlank() && (key.isNotBlank() || st.hasApiKey)) FormCard("Check it works") {
                TonalButton(if (testing) "Testing\u2026" else "Test connection", Icons.Rounded.Key, {
                    testing = true; testMsg = null
                    testScope.launch { testMsg = AiClient.test(p.protocol, url.trim(), key.trim().ifBlank { vm.secrets.apiKey().orEmpty() }, model.trim()); testing = false }
                }, Modifier.fillMaxWidth(), enabled = !testing)
                testMsg?.let { Text(it, color = if (it.startsWith("Works")) t.ok else t.warn, style = MaterialTheme.typography.bodyMedium) }
            }
            LocalAiCard(vm)
            FormCard("No key, no download") {
                Text("Built-in rules answer simple questions about your plan, such as how much you can spend today. They run on the phone with no network.", color = t.mut, style = MaterialTheme.typography.bodyMedium)
                GhostButton("Use built-in rules only", { vm.edit { aiMode = "rules" } }, Modifier.fillMaxWidth())
            }
        }
    }
}

// ---------------------------------------------------------------- Chat
/** The month added up by the app, not by the model. */
@Composable
private fun MonthSummary(s: AiActions.Summary, cur: String) {
    val t = PT.c
    Column(Modifier.fillMaxWidth().padding(top = 8.dp).clip(SmallShape).background(t.surf).padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        @Composable
        fun line(label: String, minor: Long, strong: Boolean = false) = Row {
            val style = if (strong) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium
            Text(label, color = if (strong) t.tx else t.mut, style = style, modifier = Modifier.weight(1f))
            Text(Money.format(minor, cur), color = if (minor < 0) t.neg else t.tx, style = style)
        }
        line("Income", s.income)
        line("Bills and EMIs", s.fixed)
        line("Tag budgets", s.everyday)
        if (s.savings > 0) line("DPS", s.savings)
        line("Left each month", s.left, strong = true)
    }
}

/** What the app holds right now, for describing suggestions. */
@Composable
private fun rememberAiData(vm: MainVm): AiData {
    val st by vm.settings.collectAsState(); val day by vm.dayTick.collectAsState()
    val accounts by vm.accounts.collectAsState(); val cats by vm.categories.collectAsState(); val budgets by vm.budgets.collectAsState()
    val goals by vm.goals.collectAsState(); val bills by vm.bills.collectAsState(); val plans by vm.instalments.collectAsState()
    val repeats by vm.recurring.collectAsState(); val txns by vm.allTxns.collectAsState()
    return AiData(st.currency, day, accounts = accounts, categories = cats, budgets = budgets, goals = goals, bills = bills, plans = plans, repeats = repeats, txns = txns, budgetDay = st.budgetDay)
}

private val suggestions = listOf("How much can I spend today?", "Why is my limit lower today?", "How much should I save each month for my goal?", "Where am I overspending?")

@Composable
fun AiChat(vm: MainVm, onBack: () -> Unit, onHistory: () -> Unit) {
    val t = PT.c
    val st by vm.settings.collectAsState()
    val chats by vm.chats.collectAsState(); val allMsgs by vm.chatMsgs.collectAsState(); val currentId by vm.currentChat.collectAsState()
    val chat = chats.firstOrNull { it.id == currentId }
    val msgs = allMsgs.filter { it.chatId == chat?.id }
    var input by rememberSaveable { mutableStateOf("") }
    val busy by vm.chatBusy.collectAsState(); val actionErr by vm.actionError.collectAsState()
    var searching by rememberSaveable { mutableStateOf(false) }; var q by rememberSaveable { mutableStateOf("") }
    var renaming by remember { mutableStateOf(false) }; var pickModel by remember { mutableStateOf(false) }
    val list = rememberLazyListState()
    val data = rememberAiData(vm)
    val shown = if (searching && q.isNotBlank()) msgs.filter { AiActions.visible(it.text).contains(q.trim(), true) } else msgs
    LaunchedEffect(msgs.size, busy) { if (!searching && msgs.isNotEmpty()) list.animateScrollToItem(msgs.size - 1 + if (busy) 1 else 0) }
    // The keyboard takes half the screen, and the list kept the scroll offset it had before,
    // so opening it buried the newest messages below the fold with no sign they were there.
    // Following the inset keeps the end of the conversation against the composer the whole way
    // through the animation, which is what the keyboard covering your last reply should do.
    // Suggestions the user waved away, as "messageId:index". Hiding is enough: nothing was ever added.
    var discarded by rememberSaveable { mutableStateOf(emptySet<String>()) }
    val imeBottom = WindowInsets.ime.getBottom(LocalDensity.current)
    LaunchedEffect(imeBottom) {
        if (!searching && msgs.isNotEmpty()) list.scrollToItem(msgs.size - 1 + if (busy) 1 else 0)
    }
    fun send(text: String) { if (text.isNotBlank() && !busy) { input = ""; vm.sendChat(text) } }
    if (pickModel) ModelPickerSheet(AiProviders.byId(st.aiProvider).protocol, st.aiBaseUrl, vm.secrets.apiKey().orEmpty(), st.aiModel, { vm.edit { aiModel = it }; pickModel = false }, { pickModel = false })
    if (renaming && chat != null) RenameChatDialog(chat, { vm.renameChat(chat, it); renaming = false }, { renaming = false })
    actionErr?.let { e -> AlertDialog(onDismissRequest = { vm.actionError.value = null }, title = { Text("Could not apply that") }, text = { Text(e) }, confirmButton = { TextButton({ vm.actionError.value = null }) { Text("OK") } }) }
    val modeLabel = when (st.aiMode) { "api" -> AiProviders.byId(st.aiProvider).label; "local" -> "On this phone"; else -> "Rules only" }
    // The chat list lives in a drawer that slides over this screen, the way every assistant app
    // does it, rather than behind a clock icon that navigates away and loses your place.
    val drawer = rememberDrawerState(DrawerValue.Closed)
    val drawerScope = rememberCoroutineScope()
    fun closeDrawer() = drawerScope.launch { drawer.close() }

    ModalNavigationDrawer(
        drawerState = drawer,
        drawerContent = {
            ModalDrawerSheet(drawerContainerColor = t.bg) {
                ChatDrawer(
                    vm,
                    onOpen = { closeDrawer() },
                    onNew = { vm.startBlankChat(); input = ""; searching = false; q = ""; closeDrawer() },
                    onChangeAi = { closeDrawer(); vm.edit { aiMode = "none" } },
                    onFullHistory = { closeDrawer(); onHistory() },
                )
            }
        },
    ) {
    Column(Modifier.fillMaxSize().background(t.bg).statusBarsPadding()) {
        // One row, not two. The model picker IS the title, as it is in Gemini and ChatGPT: the
        // old second band spent a whole strip of a phone screen on a label, a chip and two text
        // buttons, above a conversation that then had less room than the header did.
        Row(Modifier.fillMaxWidth().height(HeaderHeight).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onBack, Modifier.size(44.dp)) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = t.tx) }
            IconButton({ drawerScope.launch { drawer.open() } }, Modifier.size(44.dp)) {
                Icon(Icons.Rounded.Menu, "Chats", tint = t.tx)
            }
            Box(Modifier.weight(1f)) {
                if (st.aiMode == "api") Row(
                    Modifier.clip(RoundedCornerShape(50)).background(AiViolet.copy(alpha = .14f))
                        .clickable { pickModel = true }.padding(start = 12.dp, end = 4.dp).heightIn(min = 38.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(st.aiModel.take(22), color = t.tx, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                    Icon(Icons.Rounded.ArrowDropDown, "Change model", tint = AiViolet)
                } else Text(modeLabel, color = t.tx, style = MaterialTheme.typography.titleMedium, maxLines = 1)
            }
            IconButton({ searching = !searching; if (!searching) q = "" }, Modifier.size(44.dp), enabled = msgs.isNotEmpty()) { Icon(Icons.Rounded.Search, "Search this chat", tint = if (msgs.isNotEmpty()) t.tx else t.line) }
            IconButton({ vm.startBlankChat(); input = ""; searching = false; q = "" }, Modifier.size(44.dp)) { Icon(Icons.Rounded.AddComment, "New chat", tint = t.tx) }
        }
        if (searching) Box(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) { Field(q, { q = it }, "Search this chat", leading = Icons.Rounded.Search, supporting = if (q.isNotBlank()) "${shown.size} match${if (shown.size == 1) "" else "es"}" else null) }
        LazyColumn(Modifier.weight(1f).padding(horizontal = 16.dp), state = list, verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(vertical = 8.dp)) {
            if (msgs.isEmpty()) item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Ask about your plan, or pick one:", color = t.mut, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 8.dp))
                    suggestions.forEach { s -> Box(Modifier.clip(RoundedCornerShape(16.dp)).background(t.surf).clickable { send(s) }.padding(horizontal = 16.dp, vertical = 16.dp)) { Text(s, color = t.tx, style = MaterialTheme.typography.bodyLarge) } }
                }
            }
            items(shown, key = { it.id }) { m ->
                val allActs = if (m.fromUser) emptyList() else AiActions.parse(m.text)
                val shownIdx = allActs.indices.filter { "${m.id}:$it" !in discarded }
                val acts = shownIdx.map { allActs[it] }
                val vis = AiActions.visible(m.text)
                Column(Modifier.fillMaxWidth(), horizontalAlignment = if (m.fromUser) Alignment.End else Alignment.Start, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    // Your own words wear the theme you chose, not the AI violet. The violet is
                    // this feature's accent and still marks what belongs to the assistant — the
                    // model chip, the suggestion card — but a bubble of your own text is yours,
                    // and in the red or matcha themes a violet one simply looked like a bug.
                    if (vis.isNotBlank()) Text(vis, color = if (m.fromUser) t.onPri else t.tx, style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.widthIn(max = 320.dp).clip(RoundedCornerShape(18.dp)).background(if (m.fromUser) t.pri else t.surf).padding(horizontal = 16.dp, vertical = 8.dp))
                    if (allActs.isNotEmpty() && vis.contains(AiActions.INCOMPLETE).not() && AiActions.incomplete(m.text)) Text(AiActions.INCOMPLETE, color = t.warn, style = MaterialTheme.typography.bodySmall)
                    // A reply that tried to suggest changes but whose block could not be read.
                    // Saying so is the whole point: silence here is what made the assistant look
                    // like it was lying, because it had said "here are the items" and the app had
                    // quietly dropped them.
                    if (allActs.isEmpty() && !m.fromUser && AiActions.hadBlock(m.text)) Row(
                        Modifier.widthIn(max = 340.dp).clip(RoundedCornerShape(18.dp))
                            .background(t.warn.copy(alpha = .12f)).padding(16.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Icon(Icons.Rounded.Warning, null, tint = t.warn, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "The changes in this reply could not be read, so nothing was suggested. Ask again, or ask for one thing at a time.",
                            color = t.tx, style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    if (acts.isNotEmpty()) Column(
                        Modifier.widthIn(max = 340.dp).clip(RoundedCornerShape(18.dp))
                            .background(AiViolet.copy(alpha = .10f)).padding(horizontal = 12.dp, vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            "Suggested changes. Nothing is added until you tap Apply.",
                            color = t.mut, style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                        )
                        Spacer(Modifier.height(4.dp))
                        val cur = AiActions.currencyAfter(acts, st.currency)
                        shownIdx.forEach { i ->
                            val a = allActs[i]
                            // Every row is the same height whichever state it is in, and the
                            // controls share one end slot of a fixed width so they line up in a
                            // column. Before this, a TextButton carried its own 48dp minimum
                            // while a bare "Added" carried none, so the list jumped between tall
                            // and short rows depending on what had already been applied.
                            if (i > 0) HorizontalDivider(color = t.line.copy(alpha = .5f))
                            Row(
                                Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(start = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    a.optString("label").ifEmpty { AiActions.title(a, data, cur) }, color = t.tx,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f).padding(vertical = 8.dp),
                                )
                                Spacer(Modifier.width(8.dp))
                                Box(Modifier.widthIn(min = 88.dp), contentAlignment = Alignment.CenterEnd) {
                                    if (AiActions.isDone(a)) Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Rounded.Check, null, tint = t.ok, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text("Done", color = t.ok, style = MaterialTheme.typography.labelLarge)
                                    } else Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton({ discarded = discarded + "${m.id}:$i" }, Modifier.size(40.dp)) {
                                        Icon(Icons.Rounded.Close, "Discard this suggestion", tint = t.mut, modifier = Modifier.size(18.dp))
                                    }
                                    if (AiActions.problem(a, cur) == null) FilledTonalButton(
                                        { vm.applyChatAction(m, i) },
                                        shape = SmallShape,
                                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                                        colors = ButtonDefaults.filledTonalButtonColors(
                                            containerColor = if (AiActions.isDelete(a)) t.neg else t.pri, contentColor = t.onPri,
                                        ),
                                    ) { Text(if (AiActions.isDelete(a)) "Delete" else "Apply", style = MaterialTheme.typography.labelLarge) }
                                    }
                                }
                            }
                        }
                        val pending = shownIdx.filter { !AiActions.isDone(allActs[it]) && !AiActions.isDelete(allActs[it]) && AiActions.problem(allActs[it], cur) == null }
                        if (pending.size > 1) {
                            Spacer(Modifier.height(8.dp))
                            // Outlined, not filled: this is a shortcut past the row buttons, and
                            // as a solid block it was the loudest thing on a screen of quiet rows.
                            OutlinedButton(
                                { vm.applyChatActions(m, pending) },
                                Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                shape = SmallShape,
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = t.priText),
                                border = BorderStroke(1.dp, t.pri),
                            ) { Text("Apply all ${pending.size}", style = MaterialTheme.typography.labelLarge) }
                        }
                        AiActions.summary(acts, data)?.let { MonthSummary(it, cur) }
                    }
                }
            }
            if (busy) item { Text("Thinking\u2026", color = t.mut, modifier = Modifier.padding(8.dp)) }
        }
        // Bottom-aligned, so the send button sits with the last line as the box grows rather than
        // drifting to the middle of a four-line message.
        Row(Modifier.padding(12.dp).navigationBarsPadding().imePadding(), verticalAlignment = Alignment.Bottom) {
            // Wraps and grows to four lines, then scrolls within itself. Without singleLine = false
            // a long question ran off the side of the screen on one endless line.
            // A receipt can only be read by an online model.
            if (st.aiMode == "api") Box {
                var menu by remember { mutableStateOf(false) }
                IconButton({ menu = true }, Modifier.size(52.dp), enabled = !busy) { Icon(Icons.Rounded.AddAPhoto, "Add a receipt photo", tint = if (busy) t.line else t.tx) }
                DropdownMenu(menu, { menu = false }) {
                    fun pick(from: String) { menu = false; vm.askForReceipt(from, input); input = "" }
                    DropdownMenuItem({ Text("Take a photo") }, { pick("camera") }, leadingIcon = { Icon(Icons.Rounded.PhotoCamera, null) })
                    DropdownMenuItem({ Text("Choose a picture") }, { pick("gallery") }, leadingIcon = { Icon(Icons.Rounded.Image, null) })
                    Text("The picture is sent to ${AiProviders.byId(st.aiProvider).label}.", color = t.mut, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp))
                }
            }
            Box(Modifier.weight(1f)) { Field(input, { input = it }, "Ask about your money", singleLine = false, maxLines = 4, keyboard = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences)) }
            Spacer(Modifier.width(8.dp))
            IconButton({ send(input) }, Modifier.size(52.dp).clip(CircleShape).background(if (input.isNotBlank() && !busy) t.pri else t.line), enabled = input.isNotBlank() && !busy) { Icon(Icons.AutoMirrored.Rounded.Send, "Send", tint = if (input.isNotBlank() && !busy) t.onPri else t.mut) }
        }
    }
    }
}

/**
 * The chat list, as a drawer over the conversation.
 *
 * It replaces a top-bar clock icon that navigated to a separate screen: opening your own history
 * should not cost you the chat you were reading. The full history screen is still here, behind
 * "See all chats", because it has search across every chat, rename and delete.
 */
@Composable
private fun ChatDrawer(
    vm: MainVm,
    onOpen: () -> Unit,
    onNew: () -> Unit,
    onChangeAi: () -> Unit,
    onFullHistory: () -> Unit,
) {
    val t = PT.c
    val chats by vm.chats.collectAsState()
    val msgs by vm.chatMsgs.collectAsState()
    val currentId by vm.currentChat.collectAsState()
    Column(Modifier.fillMaxSize().padding(horizontal = 12.dp)) {
        Row(Modifier.fillMaxWidth().padding(start = 8.dp, top = 8.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Chats", color = t.tx, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            IconButton(onNew, Modifier.size(44.dp)) { Icon(Icons.Rounded.AddComment, "New chat", tint = t.tx) }
        }
        if (chats.isEmpty()) EmptyState("No chats yet", "Ask a question and it will be saved here, on this phone only.")
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp), contentPadding = PaddingValues(vertical = 4.dp)) {
            items(chats, key = { it.id }) { c ->
                val mine = msgs.filter { it.chatId == c.id }
                val here = c.id == currentId
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                        .background(if (here) t.pri.copy(alpha = .12f) else androidx.compose.ui.graphics.Color.Transparent)
                        .clickable { vm.openChat(c.id); onOpen() }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                ) {
                    Text(c.title, color = if (here) t.priText else t.tx, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                    mine.lastOrNull()?.let { last ->
                        Text(
                            AiActions.visible(last.text).replace('\n', ' '), color = t.mut,
                            style = MaterialTheme.typography.bodySmall, maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                }
            }
        }
        HorizontalDivider(color = t.line)
        Column(Modifier.navigationBarsPadding().padding(vertical = 4.dp)) {
            DrawerAction(Icons.Rounded.History, "See all chats", onFullHistory)
            DrawerAction(Icons.Rounded.Key, "Change AI", onChangeAi)
        }
    }
}

@Composable
private fun DrawerAction(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    val t = PT.c
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = t.mut, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(16.dp))
        Text(label, color = t.tx, style = MaterialTheme.typography.bodyLarge)
    }
}

/** A bottom sheet of the models this key can use, smallest first. Tapping one checks it with a tiny request before it is saved. */
@Composable
fun ModelPickerSheet(protocol: String, baseUrl: String, apiKey: String, current: String, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    val t = PT.c
    var models by remember { mutableStateOf<List<String>?>(null) }; var listErr by remember { mutableStateOf<String?>(null) }
    var checking by remember { mutableStateOf<String?>(null) }; var failure by remember { mutableStateOf<String?>(null) }
    var custom by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    LaunchedEffect(baseUrl, apiKey) { AiClient.listModels(protocol, baseUrl, apiKey).fold({ models = it }, { listErr = it.message ?: "Could not load the list." }) }
    fun choose(m: String) {
        if (m.isBlank() || checking != null) return
        checking = m; failure = null
        scope.launch {
            AiClient.ask(protocol, baseUrl, apiKey, m, "No figures.", listOf(ChatMsg(true, "Reply with the single word: ok"))).fold(
                { checking = null; onPick(m) },
                { checking = null; failure = "$m did not work. ${it.message}" })
        }
    }
    fun tag(m: String) = when (AiClient.rank(m)) { 0 -> "Small and fast"; 1 -> "Balanced"; else -> "Largest" }
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss, properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
      Box(Modifier.fillMaxSize().clickable(interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null) { onDismiss() }.background(Color.Black.copy(alpha = .4f)), contentAlignment = Alignment.BottomCenter) {
       Surface(Modifier.fillMaxWidth().heightIn(max = 640.dp).clickable(interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null) {}, color = t.bg, shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp).padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) { Text("Choose a model", color = t.tx, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f).padding(top = 16.dp)); TextAction("Close") { onDismiss() } }
            Text("Pursio tries the model once before keeping it. If one is busy or retired, pick another.", color = t.mut, style = MaterialTheme.typography.bodyMedium)
            failure?.let { Text(it, color = t.warn, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.fillMaxWidth().clip(SmallShape).background(t.warn.copy(alpha = .12f)).padding(12.dp)) }
            when {
                listErr != null -> Text("$listErr You can still type a name below.", color = t.warn, style = MaterialTheme.typography.bodyMedium)
                models == null -> Row(verticalAlignment = Alignment.CenterVertically) { CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = AiViolet); Spacer(Modifier.width(8.dp)); Text("Loading your provider's list\u2026", color = t.mut) }
            }
            LazyColumn(Modifier.heightIn(max = 380.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(models.orEmpty(), key = { it }) { m ->
                    val on = m == current
                    Row(Modifier.fillMaxWidth().clip(SmallShape).background(if (on) AiViolet.copy(alpha = .14f) else t.surf).clickable(enabled = checking == null) { choose(m) }.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(m, color = t.tx, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                            Spacer(Modifier.height(4.dp))
                            Text(tag(m), color = t.mut, style = MaterialTheme.typography.bodySmall)
                        }
                        when {
                            checking == m -> CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = AiViolet)
                            on -> Icon(Icons.Rounded.CheckCircle, "In use", tint = AiViolet)
                            else -> Icon(Icons.Rounded.RadioButtonUnchecked, null, tint = t.line)
                        }
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { Field(custom, { custom = it.trim() }, "Or type a model name") }
                Spacer(Modifier.width(8.dp))
                Button({ choose(custom) }, Modifier.heightIn(min = 52.dp), enabled = custom.isNotBlank() && checking == null, shape = SmallShape, colors = ButtonDefaults.buttonColors(containerColor = AiViolet)) { Text("Use") }
            }
        }
       }
      }
    }
}

@Composable
fun RenameChatDialog(c: ChatE, onSave: (String) -> Unit, onDismiss: () -> Unit) {
    var v by remember { mutableStateOf(c.title) }
    AlertDialog(onDismissRequest = onDismiss, title = { Text("Rename chat") },
        text = { Field(v, { v = it.take(60) }, "Chat name") },
        confirmButton = { TextButton({ onSave(v.trim()) }, enabled = v.isNotBlank()) { Text("Save") } },
        dismissButton = { TextButton(onDismiss) { Text("Cancel") } })
}

// ---------------------------------------------------------------- History with search across every chat
@Composable
fun AiHistoryScreen(vm: MainVm, onBack: () -> Unit, onOpened: () -> Unit) {
    val t = PT.c
    val chats by vm.chats.collectAsState(); val msgs by vm.chatMsgs.collectAsState()
    var q by rememberSaveable { mutableStateOf("") }
    var del by remember { mutableStateOf<ChatE?>(null) }; var ren by remember { mutableStateOf<ChatE?>(null) }
    val needle = q.trim()
    val rows = chats.filter { c -> needle.isBlank() || c.title.contains(needle, true) || msgs.any { it.chatId == c.id && it.text.contains(needle, true) } }
    ScreenScaffold("Chat history", onBack, actions = { IconButton({ vm.startBlankChat(); onOpened() }, Modifier.size(44.dp)) { Icon(Icons.Rounded.AddComment, "New chat", tint = t.tx) } }) {
        Column(Modifier.padding(horizontal = 16.dp)) {
            Field(q, { q = it }, "Search every chat", leading = Icons.Rounded.Search)
            Spacer(Modifier.height(8.dp))
            if (rows.isEmpty()) EmptyState(if (chats.isEmpty()) "No chats yet" else "Nothing matches", if (chats.isEmpty()) "Start one and it will be saved here, on this phone only." else "Try another word.", if (chats.isEmpty()) "New chat" else null) { vm.startBlankChat(); onOpened() }
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
                items(rows, key = { it.id }) { c ->
                    val mine = msgs.filter { it.chatId == c.id }
                    val hit = if (needle.isBlank()) null else mine.firstOrNull { it.text.contains(needle, true) }
                    PCard(onClick = { vm.openChat(c.id); onOpened() }) {
                        Row(verticalAlignment = Alignment.Top) {
                            Column(Modifier.weight(1f)) {
                                Text(c.title, color = t.tx, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                                Spacer(Modifier.height(4.dp))
                                Text((hit ?: mine.lastOrNull())?.text.orEmpty().replace('\n', ' '), color = t.mut, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
                                Spacer(Modifier.height(4.dp))
                                Text(Dates.toDate(c.updatedAt).format(DateTimeFormatter.ofPattern("d MMM yyyy")) + " \u00B7 ${mine.size} messages", color = t.mut, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 8.dp))
                            }
                            IconButton({ ren = c }, Modifier.size(40.dp)) { Icon(Icons.Rounded.Edit, "Rename chat", tint = t.mut) }
                            IconButton({ del = c }, Modifier.size(40.dp)) { Icon(Icons.Rounded.DeleteOutline, "Delete chat", tint = t.mut) }
                        }
                    }
                }
            }
        }
    }
    ren?.let { c -> RenameChatDialog(c, { vm.renameChat(c, it); ren = null }, { ren = null }) }
    del?.let { c -> AlertDialog(onDismissRequest = { del = null }, title = { Text("Delete this chat?") }, text = { Text("\u201C${c.title}\u201D and its messages are removed from this phone.") },
        confirmButton = { TextButton({ vm.deleteChat(c.id); del = null }) { Text("Delete", color = t.warn) } }, dismissButton = { TextButton({ del = null }) { Text("Cancel") } }) }
}
