@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.jinatra.pursio.ui.screens

import android.content.Intent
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
    var key by remember { mutableStateOf("") }
    val urlOk = url.trim().startsWith("https://") && url.trim().length > 12
    ScreenScaffold("Set up AI", onBack) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(top = 4.dp, bottom = 16.dp).imePadding(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text("Pursio AI needs a model to think with. Nothing is sent anywhere until you choose, and the app's rules always check what it suggests.", color = t.mut, style = MaterialTheme.typography.bodyLarge)
            FormCard("Use your own API key") {
                Dropdown("Provider", AiProviders.all.map { it.id to it.label }, provider, { id ->
                    provider = id; val np = AiProviders.byId(id); url = np.baseUrl; model = np.model
                })
                if (p.keyUrl.isNotBlank()) Row(Modifier.fillMaxWidth().clip(SmallShape).background(AiViolet.copy(alpha = .12f)).padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Key, null, tint = AiViolet); Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Get your ${p.label} key: sign in there, create a key, copy it and paste it below.", color = t.tx, style = MaterialTheme.typography.bodyMedium)
                        TextAction("Open ${p.keyUrl.removePrefix("https://").substringBefore('/')}") { runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(p.keyUrl))) } }
                    }
                } else Text("Enter the address and model of any service that follows the OpenAI chat format, including one you host yourself.", color = t.mut, style = MaterialTheme.typography.bodyMedium)
                Field(key, { key = it }, "API key", visual = true, supporting = "Stored encrypted on this phone. Pursio sends a short summary of your plan figures, never your transactions.", leading = Icons.Rounded.Key)
                Field(model, { model = it }, "Model name", supporting = "Providers retire models now and then. If you get a 404, change this.")
                Field(url, { url = it }, "Service address", isError = url.isNotBlank() && !urlOk, supporting = if (url.isNotBlank() && !urlOk) "Must start with https:// so your key is not sent in the open" else null)
                PrimaryButton("Save and open chat", {
                    vm.secrets.putApiKey(key.trim()); vm.edit { aiMode = "api"; aiProvider = provider; aiBaseUrl = url.trim(); aiModel = model.trim() }
                }, enabled = urlOk && model.isNotBlank() && (key.isNotBlank() || st.hasApiKey))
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
    var input by rememberSaveable { mutableStateOf("") }; var busy by rememberSaveable { mutableStateOf(false) }
    var searching by rememberSaveable { mutableStateOf(false) }; var q by rememberSaveable { mutableStateOf("") }
    val scope = rememberCoroutineScope(); val list = rememberLazyListState()
    val shown = if (searching && q.isNotBlank()) msgs.filter { it.text.contains(q.trim(), true) } else msgs
    LaunchedEffect(msgs.size, busy) { if (!searching && msgs.isNotEmpty()) list.animateScrollToItem(msgs.size - 1 + if (busy) 1 else 0) }
    fun send(text: String) {
        val msg = text.trim()
        if (msg.isBlank() || busy) return
        input = ""; busy = true
        scope.launch {
            var c: ChatE = chat ?: vm.repo.newChat(msg.take(40).let { if (msg.length > 40) "$it\u2026" else it }).also { vm.openChat(it.id) }
            vm.repo.addChatMsg(c, true, msg)
            val summary = planSummary(vm)
            val history = msgs.map { ChatMsg(it.fromUser, it.text) } + ChatMsg(true, msg)
            val reply = when (st.aiMode) {
                "api" -> { val pr = AiProviders.byId(st.aiProvider); AiClient.ask(pr.protocol, st.aiBaseUrl, vm.secrets.apiKey().orEmpty(), st.aiModel, summary, history).fold({ it }, { "I could not reach the AI. ${it.message}" }) }
                "local" -> localReply(vm, summary, history)
                else -> AiClient.rulesAnswer(msg, summary)
            }
            vm.repo.addChatMsg(c, false, reply); busy = false
        }
    }
    val modeLabel = when (st.aiMode) { "api" -> AiProviders.byId(st.aiProvider).label; "local" -> "On this phone"; else -> "Rules only" }
    ScreenScaffold(chat?.title ?: "New chat", onBack, actions = {
        IconButton({ searching = !searching; if (!searching) q = "" }, Modifier.size(44.dp), enabled = msgs.isNotEmpty()) { Icon(Icons.Rounded.Search, "Search this chat", tint = if (msgs.isNotEmpty()) t.tx else t.line) }
        IconButton(onHistory, Modifier.size(44.dp)) { Icon(Icons.Rounded.History, "Chat history", tint = t.tx) }
        IconButton({ vm.startBlankChat(); input = ""; searching = false; q = "" }, Modifier.size(44.dp)) { Icon(Icons.Rounded.AddComment, "New chat", tint = t.tx) }
    }) {
        Row(Modifier.padding(horizontal = 20.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(modeLabel, color = t.mut, style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f))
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
                Box(Modifier.fillMaxWidth(), contentAlignment = if (m.fromUser) Alignment.CenterEnd else Alignment.CenterStart) {
                    Text(m.text, color = if (m.fromUser) Color.White else t.tx, style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.widthIn(max = 320.dp).clip(RoundedCornerShape(18.dp)).background(if (m.fromUser) AiViolet else t.surf).padding(horizontal = 14.dp, vertical = 10.dp))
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

// ---------------------------------------------------------------- History with search across every chat
@Composable
fun AiHistoryScreen(vm: MainVm, onBack: () -> Unit, onOpened: () -> Unit) {
    val t = PT.c
    val chats by vm.chats.collectAsState(); val msgs by vm.chatMsgs.collectAsState()
    var q by rememberSaveable { mutableStateOf("") }
    var del by remember { mutableStateOf<ChatE?>(null) }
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
                                Text((hit ?: mine.lastOrNull())?.text.orEmpty().replace('\n', ' '), color = t.mut, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
                                Text(Dates.toDate(c.updatedAt).format(DateTimeFormatter.ofPattern("d MMM yyyy")) + " \u00B7 ${mine.size} messages", color = t.mut, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 6.dp))
                            }
                            IconButton({ del = c }, Modifier.size(40.dp)) { Icon(Icons.Rounded.DeleteOutline, "Delete chat", tint = t.mut) }
                        }
                    }
                }
            }
        }
    }
    del?.let { c -> AlertDialog(onDismissRequest = { del = null }, title = { Text("Delete this chat?") }, text = { Text("\u201C${c.title}\u201D and its messages are removed from this phone.") },
        confirmButton = { TextButton({ vm.deleteChat(c.id); del = null }) { Text("Delete", color = t.warn) } }, dismissButton = { TextButton({ del = null }) { Text("Cancel") } }) }
}
