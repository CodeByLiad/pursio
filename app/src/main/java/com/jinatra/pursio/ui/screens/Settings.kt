@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.jinatra.pursio.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background as bg2
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import com.jinatra.pursio.MainVm
import com.jinatra.pursio.core.Dates
import com.jinatra.pursio.ui.components.*
import com.jinatra.pursio.ui.theme.PT
import com.jinatra.pursio.ui.theme.Themes
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(vm: MainVm, onBack: () -> Unit, onPin: () -> Unit, onAi: () -> Unit) {
    val t = PT.c
    val st by vm.settings.collectAsState()
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var confirmWipe by remember { mutableStateOf(false) }
    var msg by remember { mutableStateOf<String?>(null) }
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) scope.launch { ctx.contentResolver.openOutputStream(uri)?.use { it.write(vm.csv().toByteArray()) }; msg = "Exported" }
    }
    val import = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            val text = ctx.contentResolver.openInputStream(uri)?.bufferedReader()?.readText().orEmpty()
            msg = "Imported ${vm.importCsv(text)} rows"
        }
    }
    var backupAsk by remember { mutableStateOf(false) }
    var backupPw by remember { mutableStateOf<CharArray?>(null) }
    var restoreBlob by remember { mutableStateOf<ByteArray?>(null) }
    val backupSave = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        val pw = backupPw; backupPw = null
        if (uri != null && pw != null) scope.launch {
            val bytes = vm.backup(pw); ctx.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }; msg = "Backup saved"
        }
    }
    val restorePick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) restoreBlob = ctx.contentResolver.openInputStream(uri)?.use { it.readBytes() }
    }
    ScreenScaffold("Settings", onBack) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            PCard {
                Text("Theme", color = t.tx, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Themes.families.forEach { f ->
                        val tk = Themes.tokens(f, false); val on = st.themeFamily == f
                        Column(Modifier.weight(1f).clip(androidx.compose.foundation.shape.RoundedCornerShape(14.dp)).clickable { vm.edit { themeFamily = f } }
                            .background(if (on) t.pri.copy(alpha = .18f) else t.bg).padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) { Dot(tk.pri, 16); Dot(tk.acc, 16) }
                            Spacer(Modifier.height(6.dp))
                            Text(Themes.label(f), color = t.tx, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("system" to "System", "light" to "Light", "dark" to "Dark").forEach { (k, l) -> Chip(st.themeMode == k, { vm.edit { themeMode = k } }, { Text(l) }, Modifier.heightIn(min = 48.dp)) }
                }
            }
            PCard {
                Text("Budget", color = t.tx, style = MaterialTheme.typography.titleMedium)
                ToggleRow("Auto-adjust my daily limit", "Within 20% a day, after you approve your first plan", st.autoAdjust) { v -> vm.edit { autoAdjust = v } }
            }
            PCard {
                Text("Privacy and lock", color = t.tx, style = MaterialTheme.typography.titleMedium)
                ToggleRow("App lock", if (st.lockEnabled) "PIN is set" else "Ask for a PIN when the app opens", st.lockEnabled) { v -> if (v) onPin() else vm.edit { clearPin() } }
                if (st.lockEnabled) {
                    ToggleRow("Use fingerprint or face", null, st.biometric) { v -> vm.edit { biometric = v } }
                    Text("Lock after", color = t.mut, style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(0 to "At once", 30 to "30 s", 300 to "5 min").forEach { (s, l) -> Chip(st.lockAfterSec == s, { vm.edit { lockAfterSec = s } }, { Text(l) }, Modifier.heightIn(min = 48.dp)) }
                    }
                }
            }
            CapturePanel(vm, st)
            RemindersPanel(vm, st)
            PCard {
                Text("AI", color = t.tx, style = MaterialTheme.typography.titleMedium)
                NavRow(Icons.Rounded.AutoAwesome, "Pursio AI", when (st.aiMode) { "api" -> "Using your key: ${st.aiModel}"; "local" -> "Local model"; else -> "Not set up" }, onAi)
            }
            PCard {
                Text("Your data", color = t.tx, style = MaterialTheme.typography.titleMedium)
                NavRow(Icons.Rounded.Lock, "Encrypted backup", "A password-protected file you keep safe") { backupAsk = true }
                NavRow(Icons.Rounded.Restore, "Restore from backup", "Replaces what is on this phone") { restorePick.launch(arrayOf("*/*")) }
                NavRow(Icons.Rounded.FileUpload, "Export CSV", "All transactions") { export.launch("pursio-export.csv") }
                NavRow(Icons.Rounded.FileDownload, "Import CSV", "A file in the same format") { import.launch(arrayOf("text/*", "application/csv")) }
                if (st.demoData) NavRow(Icons.Rounded.DeleteSweep, "Remove sample data", "Keeps your settings") { vm.removeDemo() } else NavRow(Icons.Rounded.Science, "Load sample data", "A month of example spending") { vm.loadDemo() }
                NavRow(Icons.Rounded.DeleteForever, "Erase everything", "Cannot be undone") { confirmWipe = true }
                msg?.let { Text(it, color = t.ok, style = MaterialTheme.typography.bodyMedium) }
            }
            Text("Pursio 0.1.0 \u00B7 by Jinatra \u00B7 GPLv3", color = t.mut, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(4.dp))
        }
    }
    if (backupAsk) {
        var p1 by remember { mutableStateOf("") }; var p2 by remember { mutableStateOf("") }
        AlertDialog(onDismissRequest = { backupAsk = false }, title = { Text("Choose a backup password") }, text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("You will need it to restore. Pursio cannot recover it for you.", style = MaterialTheme.typography.bodyMedium)
                Field(p1, { p1 = it }, "Password (8+ characters)", visual = true)
                Field(p2, { p2 = it }, "Repeat password", visual = true, isError = p2.isNotEmpty() && p1 != p2)
            }
        }, confirmButton = {
            TextButton({ backupPw = p1.toCharArray(); backupAsk = false; backupSave.launch("pursio-backup-${Dates.today()}.pursio") }, enabled = p1.length >= 8 && p1 == p2) { Text("Save file") }
        }, dismissButton = { TextButton({ backupAsk = false }) { Text("Cancel") } })
    }
    restoreBlob?.let { blob ->
        var pw by remember { mutableStateOf("") }; var wrong by remember { mutableStateOf(false) }
        AlertDialog(onDismissRequest = { restoreBlob = null }, title = { Text("Restore backup?") }, text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Everything on this phone is replaced by the backup. This cannot be undone.", style = MaterialTheme.typography.bodyMedium)
                Field(pw, { pw = it; wrong = false }, "Backup password", visual = true, isError = wrong, supporting = if (wrong) "Wrong password, or not a Pursio backup" else null)
            }
        }, confirmButton = {
            TextButton({ scope.launch { if (vm.restore(blob, pw.toCharArray())) { restoreBlob = null; msg = "Restored" } else wrong = true } }, enabled = pw.isNotEmpty()) { Text("Restore", color = t.warn) }
        }, dismissButton = { TextButton({ restoreBlob = null }) { Text("Cancel") } })
    }
    if (confirmWipe) AlertDialog(onDismissRequest = { confirmWipe = false }, title = { Text("Erase everything?") },
        text = { Text("All accounts, transactions, budgets and goals on this phone will be deleted. This cannot be undone.") },
        confirmButton = { TextButton({ vm.wipe(); confirmWipe = false }) { Text("Erase", color = t.warn) } },
        dismissButton = { TextButton({ confirmWipe = false }) { Text("Cancel") } })
}

@Composable
fun PrivacyScreen(onBack: () -> Unit) {
    val t = PT.c
    ScreenScaffold("Privacy", onBack) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            listOf(
                "Your data stays on this phone" to "Everything is stored in an encrypted database. Pursio has no server and no account.",
                "No trackers" to "No analytics, ads, Firebase or Google Play Services.",
                "Network is off unless you turn something on" to "The only features that go online are AI with your own key, model downloads and sync you set up. Each one is opt-in.",
                "What AI sees" to "When you ask the AI, Pursio sends a short summary of your plan figures, never your transactions or message text.",
                "Auto-capture" to "Off until you turn it on. Payment alerts are read on this phone only. Alerts Pursio cannot read with confidence are kept for 7 days in Needs review, then deleted.",
                "You can leave" to "Export everything as CSV, or erase it all, any time from Settings.",
            ).forEach { (h, b) -> PCard { Text(h, color = t.tx, style = MaterialTheme.typography.titleMedium); Text(b, color = t.mut, style = MaterialTheme.typography.bodyMedium) } }
        }
    }
}

@Composable
fun SupportScreen(onBack: () -> Unit) {
    val t = PT.c
    ScreenScaffold("Support Pursio", onBack) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            PCard {
                Text("Free, with no ads", color = t.tx, style = MaterialTheme.typography.titleMedium)
                Text("Pursio is open source (GPLv3) and funded by donations. If it helps you, a donation keeps it going. Donation links will be added before the first public release.", color = t.mut, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

/** PIN creation for app lock. */
@Composable
fun PinSetupScreen(vm: MainVm, onDone: () -> Unit) {
    val t = PT.c
    var a by remember { mutableStateOf("") }; var b by remember { mutableStateOf("") }
    val ok = a.length >= 4 && a == b
    ScreenScaffold("Set a PIN", onDone) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text("Use 4 to 8 digits. If you forget it, your data cannot be recovered. Keep an export somewhere safe.", color = t.mut, style = MaterialTheme.typography.bodyMedium)
            Field(a, { a = it.filter(Char::isDigit).take(8) }, "PIN", keyboard = KeyboardOptions(keyboardType = KeyboardType.NumberPassword))
            Field(b, { b = it.filter(Char::isDigit).take(8) }, "Repeat PIN", keyboard = KeyboardOptions(keyboardType = KeyboardType.NumberPassword), isError = b.isNotEmpty() && a != b, supporting = if (b.isNotEmpty() && a != b) "PINs do not match" else null)
            PrimaryButton("Turn on lock", { vm.edit { setPin(a) }; onDone() }, enabled = ok)
        }
    }
}

/** Lock screen shown on open and after the auto-lock delay. */
@Composable
fun LockScreen(vm: MainVm, onUnlock: () -> Unit, onBiometric: (() -> Unit)?) {
    val t = PT.c
    var pin by remember { mutableStateOf("") }; var bad by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().background(t.bg).statusBarsPadding().navigationBarsPadding().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Icon(Icons.Rounded.Lock, null, tint = t.priText, modifier = Modifier.size(36.dp))
        Spacer(Modifier.height(12.dp))
        Text("Pursio is locked", color = t.tx, style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(20.dp))
        Field(pin, { pin = it.filter(Char::isDigit).take(8); bad = false }, "PIN", keyboard = KeyboardOptions(keyboardType = KeyboardType.NumberPassword), isError = bad, supporting = if (bad) "Wrong PIN" else null)
        Spacer(Modifier.height(12.dp))
        PrimaryButton("Unlock", { if (vm.prefs.checkPin(pin)) onUnlock() else { bad = true; pin = "" } }, enabled = pin.length >= 4)
        if (onBiometric != null) TextAction("Use fingerprint or face", onBiometric)
    }
}

@Composable
private fun CapturePanel(vm: MainVm, st: com.jinatra.pursio.Settings) {
    val t = PT.c
    val ctx = LocalContext.current
    val owner = androidx.compose.ui.platform.LocalLifecycleOwner.current
    fun listenerOn() = androidx.core.app.NotificationManagerCompat.getEnabledListenerPackages(ctx).contains(ctx.packageName)
    var listener by remember { mutableStateOf(listenerOn()) }
    var smsGranted by remember { mutableStateOf(androidx.core.content.ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.RECEIVE_SMS) == android.content.pm.PackageManager.PERMISSION_GRANTED) }
    DisposableEffect(owner) {
        val ob = androidx.lifecycle.LifecycleEventObserver { _, e -> if (e == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
            listener = listenerOn()
            smsGranted = androidx.core.content.ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.RECEIVE_SMS) == android.content.pm.PackageManager.PERMISSION_GRANTED } }
        owner.lifecycle.addObserver(ob); onDispose { owner.lifecycle.removeObserver(ob) }
    }
    val smsAsk = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> smsGranted = ok; vm.edit { captureSms = ok } }
    PCard {
        Text("Auto-capture", color = t.tx, style = MaterialTheme.typography.titleMedium)
        Text("Add spending from payment alerts. Everything is read on this phone and nothing is sent anywhere.", color = t.mut, style = MaterialTheme.typography.bodyMedium)
        ToggleRow("Payment notifications", if (listener) "Allowed in Android settings" else "Needs access in Android settings", st.captureNotif && listener) { v ->
            if (v && !listener) ctx.startActivity(android.content.Intent(android.provider.Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            vm.edit { captureNotif = v }
        }
        ToggleRow("Text messages (SMS)", if (smsGranted) "Permission granted" else "Asks for the SMS permission", st.captureSms && smsGranted) { v ->
            if (v && !smsGranted) smsAsk.launch(android.Manifest.permission.RECEIVE_SMS) else vm.edit { captureSms = v }
        }
        ToggleRow("Add confident matches for me", "Others wait in Needs review. Every captured item can be undone.", st.autoAdd) { v -> vm.edit { autoAdd = v } }
    }
}

@Composable
private fun RemindersPanel(vm: MainVm, st: com.jinatra.pursio.Settings) {
    val t = PT.c
    val ctx = LocalContext.current
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> vm.edit { billReminders = ok } }
    PCard {
        Text("Reminders", color = t.tx, style = MaterialTheme.typography.titleMedium)
        ToggleRow("Bill reminders", "A notice up to 2 days before a bill is due", st.billReminders) { v ->
            if (v && !com.jinatra.pursio.capture.Reminders.canNotify(ctx)) ask.launch(android.Manifest.permission.POST_NOTIFICATIONS) else vm.edit { billReminders = v }
        }
    }
}
