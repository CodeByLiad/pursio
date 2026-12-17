@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.aevonex.pursio.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.aevonex.pursio.MainVm
import com.aevonex.pursio.ai.*
import com.aevonex.pursio.ui.components.*
import com.aevonex.pursio.ui.theme.AiViolet
import com.aevonex.pursio.ui.theme.PT

private fun mb(b: Long) = if (b >= 1_000_000_000L) "%.1f GB".format(b / 1e9) else "${b / 1_000_000} MB"

@Composable
fun LocalAiCard(vm: MainVm) {
    if (!com.aevonex.pursio.ai.LocalLlm.available) return
    val t = PT.c
    val ctx = LocalContext.current
    val st by vm.settings.collectAsState()
    val dl by LocalModels.state.collectAsState()
    var confirm by remember { mutableStateOf<LocalModelInfo?>(null) }
    var refresh by remember { mutableIntStateOf(0) }
    FormCard("Run a model on this phone") {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(Icons.Rounded.PhoneAndroid, AiViolet); Spacer(Modifier.width(12.dp))
            Text("Works offline once downloaded. Your questions never leave the phone. Small models are less accurate than online ones, so check the figures.", color = t.mut, style = MaterialTheme.typography.bodyMedium)
        }
        LocalModels.all.forEach { m ->
            val s = dl[m.id]; val ready = remember(refresh, s) { LocalModels.isReady(ctx, m) }
            val active = st.aiMode == "local" && vm.prefs.localModel == m.id
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(t.bg).padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(m.label, color = t.tx, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text(m.note, color = t.mut, style = MaterialTheme.typography.bodySmall)
                when {
                    s is DlState.Running -> {
                        Meter(s.done, s.total, good = true)
                        Text("${mb(s.done)} of ${mb(s.total)}", color = t.mut, style = MaterialTheme.typography.bodySmall)
                        TextAction("Cancel download") { LocalModels.cancel(m.id) }
                    }
                    s is DlState.Verifying -> Text("Checking the file\u2026", color = t.mut, style = MaterialTheme.typography.bodyMedium)
                    ready -> {
                        PrimaryButton(if (active) "In use" else "Use this model", { vm.prefs.localModel = m.id; vm.edit { aiMode = "local" } }, enabled = !active)
                        TextAction("Delete from this phone") { LocalModels.delete(ctx, m); if (active) vm.edit { aiMode = "none" }; refresh++ }
                    }
                    else -> {
                        if (s is DlState.Failed) Text(s.message, color = t.warn, style = MaterialTheme.typography.bodySmall)
                        if (!LocalModels.hasSpace(ctx, m)) Text("Not enough free space on this phone.", color = t.warn, style = MaterialTheme.typography.bodySmall)
                        TonalButton(if (s is DlState.Failed) "Try again" else "Download ${mb(m.bytes)}", Icons.Rounded.CloudDownload, { confirm = m }, enabled = LocalModels.hasSpace(ctx, m))
                    }
                }
            }
        }
    }
    confirm?.let { m ->
        AlertDialog(onDismissRequest = { confirm = null }, title = { Text("Download ${m.label}?") },
            text = { Text("This is a one-time download of ${mb(m.bytes)} from huggingface.co, the public home of the model (Apache-2.0 licence). Use Wi-Fi if you can. Pursio checks the file before using it and sends nothing about you.") },
            confirmButton = { TextButton({ LocalModels.download(ctx, m); confirm = null }) { Text("Download") } },
            dismissButton = { TextButton({ confirm = null }) { Text("Cancel") } })
    }
}

suspend fun localReply(vm: MainVm, summary: String, history: List<ChatMsg>): String {
    val app = vm.getApplication<android.app.Application>()
    val m = LocalModels.byId(vm.prefs.localModel)?.takeIf { LocalModels.isReady(app, it) } ?: return "No model is downloaded. Open Change AI and download one."
    return LocalLlm.reply(app, LocalModels.file(app, m).absolutePath, summary, history).fold({ it },
        { "The on-phone model could not run on this device (${it.javaClass.simpleName}). Try the smaller model, or use your own key." })
}
