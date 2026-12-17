@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.jinatra.pursio.ui.screens

import android.content.Intent
import com.jinatra.pursio.ai.AiActions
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
import com.jinatra.pursio.MainVm
import com.jinatra.pursio.ai.AiClient
import com.jinatra.pursio.ai.AiProviders
import com.jinatra.pursio.ai.ChatMsg
import com.jinatra.pursio.core.Dates
import com.jinatra.pursio.data.ChatE
import com.jinatra.pursio.ui.components.*
import com.jinatra.pursio.ui.theme.AiViolet
import com.jinatra.pursio.ui.theme.PT
import com.jinatra.pursio.ui.theme.SmallShape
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
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(top = 4.dp, bottom = 24.dp).imePadding(), verticalArrangement = Arrangement.spacedBy(20.dp)) {
            Text("Pursio AI needs a model to think with. Nothing is sent anywhere until you choose, and the app's rules always check what it suggests.", color = t.mut, style = MaterialTheme.typography.bodyLarge)
            FormCard("1. Choose a service") {
                Dropdown("Provider", AiProviders.all.map { it.id to it.label }, provider, { id ->
                    provider = id; val np = AiProviders.byId(id); url = np.baseUrl; model = np.model
                })
                if (p.keyUrl.isNotBlank()) Row(Modifier.fillMaxWidth().clip(SmallShape).background(AiViolet.copy(alpha = .12f)).padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Key, null, tint = AiViolet); Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Sign in at ${p.label}, create a key and copy it.", color = t.tx, style = MaterialTheme.typography.bodyMedium)
                        TextAction("Open ${p.keyUrl.removePrefix("https://").substringBefore('/')}") { runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(p.keyUrl))) } }
                    }
                } else Text("Enter the address and model of any service that follows the OpenAI chat format, including one you host yourself.", color = t.mut, style = MaterialTheme.typography.bodyMedium)
            }
            FormCard("2. Paste your key") {
                Field(key, { key = it }, "API key", visual = true, supporting = if (st.hasApiKey) "A key is already stored. Leave this blank to keep it." else "Stored encrypted on this phone. Pursio sends a short summary of your plan figures, never your transactions.", leading = Icons.Rounded.Key)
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
    val shown = if (searching && q.isNotBlank()) msgs.filter { AiActions.visible(it.text).contains(q.trim(), true) } else msgs
    LaunchedEffect(msgs.size, busy) { if (!searching && msgs.isNotEmpty()) list.animateScrollToItem(msgs.size - 1 + if (busy) 1 else 0) }
    fun send(text: String) { if (text.isNotBlank() && !busy) { input = ""; vm.sendChat(text) } }
    if (pickModel) ModelPickerSheet(AiProviders.byId(st.aiProvider).protocol, st.aiBaseUrl, vm.secrets.apiKey().orEmpty(), st.aiModel, { vm.edit { aiModel = it }; pickModel = false }, { pickModel = false })
    if (renaming && chat != null) RenameChatDialog(chat, { vm.renameChat(chat, it); renaming = false }, { renaming = false })
    actionErr?.let { e -> AlertDialog(onDismissRequest = { vm.actionError.value = null }, title = { Text("Could not add that") }, text = { Text(e) }, confirmButton = { TextButton({ vm.actionError.value = null }) { Text("OK") } }) }
    val modeLabel = when (st.aiMode) { "api" -> AiProviders.byId(st.aiProvider).label; "local" -> "On this phone"; else -> "Rules only" }
    ScreenScaffold(chat?.title ?: "New chat", onBack, actions = {
        IconButton({ searching = !searching; if (!searching) q = "" }, Modifier.size(44.dp), enabled = msgs.isNotEmpty()) { Icon(Icons.Rounded.Search, "Search this chat", tint = if (msgs.isNotEmpty()) t.tx else t.line) }
        IconButton(onHistory, Modifier.size(44.dp)) { Icon(Icons.Rounded.History, "Chat history", tint = t.tx) }
        IconButton({ vm.startBlankChat(); input = ""; searching = false; q = "" }, Modifier.size(44.dp)) { Icon(Icons.Rounded.AddComment, "New chat", tint = t.tx) }
    }) {
        Row(Modifier.padding(horizontal = 20.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(modeLabel, color = t.mut, style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f))
            if (st.aiMode == "api") {
                Row(Modifier.clip(RoundedCornerShape(50)).background(AiViolet.copy(alpha = .14f)).clickable { pickModel = true }.padding(start = 12.dp, end = 6.dp).heightIn(min = 36.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(st.aiModel.take(24), color = t.tx, style = MaterialTheme.typography.labelLarge, maxLines = 1)
                    Icon(Icons.Rounded.ArrowDropDown, "Change model", tint = AiViolet)
                }
                Spacer(Modifier.width(8.dp))
            }
            if (chat != null) { TextAction("Rename") { renaming = true }; Spacer(Modifier.width(8.dp)) }
            TextAction("Change AI") { vm.edit { aiMode = "none" } }
        }
        if (searching) Box(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) { Field(q, { q = it }, "Search this chat", leading = Icons.Rounded.Search, supporting = if (q.isNotBlank()) "${shown.size} match${if (shown.size == 1) "" else "es"}" else null) }
        LazyColumn(Modifier.weight(1f).padding(horizontal = 16.dp), state = list, verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(vertical = 8.dp)) {
            if (msgs.isEmpty()) item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Ask about your plan, or pick one:", color = t.mut, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 8.dp))
                    suggestions.forEach { s -> Box(Modifier.clip(RoundedCornerShape(16.dp)).background(t.surf).clickable { send(s) }.padding(horizontal = 16.dp, vertical = 14.dp)) { Text(s, color = t.tx, style = MaterialTheme.typography.bodyLarge) } }
                }
            }
            items(shown, key = { it.id }) { m ->
                val acts = if (m.fromUser) emptyList() else AiActions.parse(m.text)
                val vis = AiActions.visible(m.text)
                Column(Modifier.fillMaxWidth(), horizontalAlignment = if (m.fromUser) Alignment.End else Alignment.Start, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (vis.isNotBlank()) Text(vis, color = if (m.fromUser) Color.White else t.tx, style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.widthIn(max = 320.dp).clip(RoundedCornerShape(18.dp)).background(if (m.fromUser) AiViolet else t.surf).padding(horizontal = 14.dp, vertical = 10.dp))
                    if (acts.isNotEmpty()) Column(Modifier.widthIn(max = 340.dp).clip(RoundedCornerShape(18.dp)).background(AiViolet.copy(alpha = .10f)).padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Suggested changes. Nothing is added until you tap Apply.", color = t.mut, style = MaterialTheme.typography.bodySmall)
                        acts.forEachIndexed { i, a ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(AiActions.title(a, st.currency), color = t.tx, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                Spacer(Modifier.width(8.dp))
                                if (AiActions.isDone(a)) Text("Added", color = t.ok, style = MaterialTheme.typography.labelLarge)
                                else TextButton({ vm.applyChatAction(m, i) }) { Text("Apply") }
                            }
                        }
                        val pending = acts.indices.filter { !AiActions.isDone(acts[it]) }
                        if (pending.size > 1) PrimaryButton("Apply all ${pending.size}", { pending.forEach { vm.applyChatAction(m, it) } })
                    }
                }
            }
            if (busy) item { Text("Thinking\u2026", color = t.mut, modifier = Modifier.padding(8.dp)) }
        }
        Row(Modifier.padding(12.dp).navigationBarsPadding().imePadding(), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { Field(input, { input = it }, "Ask about your money") }
            Spacer(Modifier.width(8.dp))
            IconButton({ send(input) }, Modifier.size(52.dp).clip(CircleShape).background(if (input.isNotBlank() && !busy) AiViolet else t.line), enabled = input.isNotBlank() && !busy) { Icon(Icons.AutoMirrored.Rounded.Send, "Send", tint = Color.White) }
        }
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
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) { Text("Choose a model", color = t.tx, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f).padding(top = 16.dp)); TextAction("Close") { onDismiss() } }
            Text("Pursio tries the model once before keeping it. If one is busy or retired, pick another.", color = t.mut, style = MaterialTheme.typography.bodyMedium)
            failure?.let { Text(it, color = t.warn, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.fillMaxWidth().clip(SmallShape).background(t.warn.copy(alpha = .12f)).padding(12.dp)) }
            when {
                listErr != null -> Text("$listErr You can still type a name below.", color = t.warn, style = MaterialTheme.typography.bodyMedium)
                models == null -> Row(verticalAlignment = Alignment.CenterVertically) { CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = AiViolet); Spacer(Modifier.width(10.dp)); Text("Loading your provider's list\u2026", color = t.mut) }
            }
            LazyColumn(Modifier.heightIn(max = 380.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(models.orEmpty(), key = { it }) { m ->
                    val on = m == current
                    Row(Modifier.fillMaxWidth().clip(SmallShape).background(if (on) AiViolet.copy(alpha = .14f) else t.surf).clickable(enabled = checking == null) { choose(m) }.padding(horizontal = 14.dp, vertical = 12.dp),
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
        Column(Modifier.padding(horizontal = 20.dp)) {
            Field(q, { q = it }, "Search every chat", leading = Icons.Rounded.Search)
            Spacer(Modifier.height(10.dp))
            if (rows.isEmpty()) EmptyState(if (chats.isEmpty()) "No chats yet" else "Nothing matches", if (chats.isEmpty()) "Start one and it will be saved here, on this phone only." else "Try another word.", if (chats.isEmpty()) "New chat" else null) { vm.startBlankChat(); onOpened() }
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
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
                                Text(Dates.toDate(c.updatedAt).format(DateTimeFormatter.ofPattern("d MMM yyyy")) + " \u00B7 ${mine.size} messages", color = t.mut, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 6.dp))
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
