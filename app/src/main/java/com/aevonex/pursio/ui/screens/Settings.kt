@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.aevonex.pursio.ui.screens

import com.aevonex.pursio.core.Money
import androidx.compose.runtime.saveable.rememberSaveable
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
import androidx.compose.foundation.border
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.sp
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background as bg2
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import com.aevonex.pursio.MainVm
import com.aevonex.pursio.core.Dates
import com.aevonex.pursio.ui.components.*
import com.aevonex.pursio.ui.theme.PT
import com.aevonex.pursio.ui.theme.Themes
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(vm: MainVm, section: String?, onOpen: (String) -> Unit, onBack: () -> Unit, onPin: () -> Unit, onAi: () -> Unit, onPrivacy: () -> Unit, onSupport: () -> Unit, onDuplicates: () -> Unit) {
    val t = PT.c
    val st by vm.settings.collectAsState()
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var confirmWipe by rememberSaveable { mutableStateOf(false) }
    var msg by rememberSaveable { mutableStateOf<String?>(null) }
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) scope.launch { ctx.contentResolver.openOutputStream(uri)?.use { it.write(vm.csv().toByteArray()) }; msg = "Exported" }
    }
    val import = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            val text = ctx.contentResolver.openInputStream(uri)?.bufferedReader()?.readText().orEmpty()
            msg = "Imported ${vm.importCsv(text)} rows"
        }
    }
    var backupAsk by rememberSaveable { mutableStateOf(false) }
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
    val titles = mapOf("profile" to "Profile", "currency" to "Currency", "theme" to "Theme", "capture" to "Payment alerts", "reminders" to "Reminders", "data" to "Backup")
    ScreenScaffold(titles[section] ?: "Settings", onBack) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (section == null) {
                PCard(gap = 4.dp) {
                    NavRow(Icons.Rounded.Person, "Profile", st.profileName.ifBlank { "Your name" }) { onOpen("profile") }
                    NavRow(Icons.Rounded.Paid, "Currency", st.currency + "  " + Money.symbol(st.currency).trim()) { onOpen("currency") }
                    NavRow(Icons.Rounded.Palette, "Theme", Themes.label(st.themeFamily) + ", " + st.themeMode) { onOpen("theme") }
                    NavRow(Icons.Rounded.AutoAwesome, "Ask AI", when (st.aiMode) { "api" -> "Using your ${com.aevonex.pursio.ai.AiProviders.byId(st.aiProvider).label} key"; "local" -> "Model on this phone"; "rules" -> "Built-in rules only"; else -> "Not set up" }, onAi)
                }
                PCard(gap = 4.dp) {
                    ToggleRow("Flexible daily limit", "Within 20% a day, after you approve your first plan", st.autoAdjust) { v -> vm.edit { autoAdjust = v } }
                }
                PCard(gap = 4.dp) {
                    NavRow(Icons.Rounded.Sms, "Payment alerts", if (st.captureNotif || st.captureSms) "Reads payment alerts you allow" else "Off") { onOpen("capture") }
                    NavRow(Icons.Rounded.Notifications, "Reminders", (if (st.goalNudge) "Savings, and bills: " else "Bills: ") + if (st.billReminders) (if (st.reminderDays == 0) "On the day" else "${st.reminderDays} day${if (st.reminderDays == 1) "" else "s"} before") + " at " + java.time.LocalTime.of(st.reminderMinute / 60, st.reminderMinute % 60).format(java.time.format.DateTimeFormatter.ofPattern("h:mm a")) else "Off") { onOpen("reminders") }
                }
                PCard(gap = 4.dp) {
                    ToggleRow("App lock", if (st.lockEnabled) "PIN is set" else "Ask for a PIN when the app opens", st.lockEnabled) { v -> if (v) onPin() else vm.edit { clearPin() } }
                    if (st.lockEnabled) {
                        ToggleRow("Use fingerprint, face or phone screen lock", "Your Pursio PIN always works too", st.biometric) { v -> vm.edit { biometric = v } }
                        Text("Lock after", color = t.mut, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 8.dp, bottom = 8.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(0 to "At once", 30 to "30 s", 300 to "5 min").forEach { (sec, l) -> Chip(st.lockAfterSec == sec, { vm.edit { lockAfterSec = sec } }, { Text(l) }, Modifier.heightIn(min = 48.dp)) }
                        }
                    }
                }
                PCard(gap = 4.dp) {
                    NavRow(Icons.Rounded.PrivacyTip, "Privacy policy", "What Pursio stores, reads and sends", onPrivacy)
                    NavRow(Icons.Rounded.Storage, "Backup", "Backup, restore, export, erase") { onOpen("data") }
                }
                PCard { NavRow(Icons.Rounded.Favorite, "Support", "Free and open source", onSupport) }
                Text("Pursio ${LocalContext.current.let { c -> runCatching { c.packageManager.getPackageInfo(c.packageName, 0).versionName }.getOrNull() ?: "" }} \u00B7 by Aevonex \u00B7 GPLv3", color = t.mut, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(4.dp))
            }
            if (section == "profile") PCard {
                Text("Profile", color = t.tx, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
                    if (uri != null && AvatarStore.save(ctx, uri)) vm.edit { avatarVersion = System.currentTimeMillis() } else if (uri != null) msg = "Could not use that picture"
                }
                Row(Modifier.fillMaxWidth().padding(bottom = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Avatar(st.profileName, st.avatarVersion, 72.dp)
                    Spacer(Modifier.width(16.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        TonalButton(if (st.avatarVersion > 0) "Change picture" else "Add a picture", Icons.Rounded.PhotoCamera, { pick.launch(androidx.activity.result.PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) })
                        if (st.avatarVersion > 0) TextAction("Remove picture") { AvatarStore.remove(ctx); vm.edit { avatarVersion = 0L } }
                    }
                }
                msg?.let { Text(it, color = t.warn, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(bottom = 8.dp)) }
                var nm by rememberSaveable { mutableStateOf(st.profileName) }
                Field(nm, { nm = it.take(30); vm.edit { profileName = nm } }, "Your name", leading = Icons.Rounded.Person, supporting = "Your greeting on Home uses this. The name and picture stay on this phone.")
            }
            if (section == "currency") {
                PCard(gap = 8.dp) {
                    Text("Your main currency", color = t.tx, style = MaterialTheme.typography.titleMedium)
                    Text("Used for new accounts, budgets and totals. Changing it does not convert amounts you already saved. An account keeps the currency it was made with.", color = t.mut, style = MaterialTheme.typography.bodySmall)
                }
                val all = listOf("BDT" to "Bangladeshi taka", "USD" to "US dollar", "EUR" to "Euro", "GBP" to "Pound sterling", "INR" to "Indian rupee", "PKR" to "Pakistani rupee", "NPR" to "Nepalese rupee", "LKR" to "Sri Lankan rupee",
                    "AED" to "UAE dirham", "SAR" to "Saudi riyal", "MYR" to "Malaysian ringgit", "SGD" to "Singapore dollar", "AUD" to "Australian dollar", "CAD" to "Canadian dollar", "JPY" to "Japanese yen", "CNY" to "Chinese yuan",
                    "KRW" to "South Korean won", "TRY" to "Turkish lira", "RUB" to "Russian rouble", "NGN" to "Nigerian naira", "KES" to "Kenyan shilling", "ZAR" to "South African rand", "EGP" to "Egyptian pound", "BRL" to "Brazilian real", "MXN" to "Mexican peso", "IDR" to "Indonesian rupiah", "PHP" to "Philippine peso", "THB" to "Thai baht", "VND" to "Vietnamese dong")
                PCard(gap = 0.dp) {
                    all.forEach { (code, name) ->
                        val on = st.currency == code
                        Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(role = androidx.compose.ui.semantics.Role.RadioButton) { vm.edit { currency = code } }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(Money.symbol(code).trim(), color = t.priText, style = MaterialTheme.typography.titleMedium, modifier = Modifier.width(48.dp))
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) { Text(name, color = t.tx, style = MaterialTheme.typography.bodyLarge); Text(code, color = t.mut, style = MaterialTheme.typography.bodySmall) }
                            if (on) Icon(Icons.Rounded.CheckCircle, "Selected", tint = t.priText)
                        }
                    }
                }
            }
            if (section == "theme") {
                PCard(gap = 12.dp) {
                    Text("Appearance", color = t.tx, style = MaterialTheme.typography.titleMedium)
                    Text("Auto follows your phone: system default.", color = t.mut, style = MaterialTheme.typography.bodySmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        listOf("system" to "Auto", "light" to "Light", "dark" to "Dark").forEach { (k, l) -> Chip(st.themeMode == k, { vm.edit { themeMode = k } }, { Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { Text(l) } }, Modifier.weight(1f).heightIn(min = 48.dp)) }
                    }
                }
                Text("Colour", color = t.mut, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(start = 4.dp, top = 4.dp))
                Themes.families.chunked(2).forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                        pair.forEach { f ->
                            val tk = Themes.tokens(f, t.dark); val on = Themes.known(st.themeFamily) == f
                            val shape = androidx.compose.foundation.shape.RoundedCornerShape(20.dp)
                            Column(Modifier.weight(1f).clip(shape).background(t.surf).border(if (on) 2.dp else 0.dp, if (on) tk.pri else Color.Transparent, shape)
                                .clickable(role = androidx.compose.ui.semantics.Role.RadioButton) { vm.edit { themeFamily = f } }.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Box(Modifier.fillMaxWidth().height(92.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(14.dp)).background(tk.bg).padding(8.dp)) {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Box(Modifier.width(54.dp).height(8.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(4.dp)).background(tk.tx.copy(alpha = .75f)))
                                        Box(Modifier.fillMaxWidth().height(24.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(8.dp)).background(tk.surf))
                                        Box(Modifier.width(40.dp).height(14.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(7.dp)).background(tk.pri))
                                    }
                                    Box(Modifier.align(Alignment.BottomEnd).size(24.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(8.dp)).background(tk.small).border(1.dp, tk.onSmall.copy(alpha = .35f), androidx.compose.foundation.shape.RoundedCornerShape(8.dp)))
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(Themes.label(f), color = t.tx, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                                    if (on) Icon(Icons.Rounded.CheckCircle, "Selected", tint = t.priText, modifier = Modifier.size(22.dp))
                                }
                            }
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
            if (section == "capture") CapturePanel(vm, st, onDuplicates)
            if (section == "reminders") RemindersPanel(vm, st)
            if (section == "data") PCard {
                Text("Backup", color = t.tx, style = MaterialTheme.typography.titleMedium)
                NavRow(Icons.Rounded.Lock, "Encrypted backup", "A password-protected file you keep safe") { backupAsk = true }
                NavRow(Icons.Rounded.Restore, "Restore from backup", "Replaces what is on this phone") { restorePick.launch(arrayOf("*/*")) }
                NavRow(Icons.Rounded.FileUpload, "Export CSV", "All entries") { export.launch("pursio-export.csv") }
                NavRow(Icons.Rounded.FileDownload, "Import CSV", "A file in the same format") { import.launch(arrayOf("text/*", "application/csv")) }
                if (st.demoData) NavRow(Icons.Rounded.DeleteSweep, "Remove sample data", "Keeps your settings") { vm.removeDemo() } else NavRow(Icons.Rounded.Science, "Load sample data", "A month of example spending") { vm.loadDemo() }
                NavRow(Icons.Rounded.DeleteForever, "Erase everything", "Cannot be undone") { confirmWipe = true }
                msg?.let { Text(it, color = t.ok, style = MaterialTheme.typography.bodyMedium) }
            }
        }
    }
    if (backupAsk) {
        var p1 by remember { mutableStateOf("") }; var p2 by remember { mutableStateOf("") }
        AlertDialog(onDismissRequest = { backupAsk = false }, title = { Text("Choose a backup password") }, text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Everything on this phone is replaced by the backup. This cannot be undone.", style = MaterialTheme.typography.bodyMedium)
                Field(pw, { pw = it; wrong = false }, "Backup password", visual = true, isError = wrong, supporting = if (wrong) "Wrong password, or not a Pursio backup" else null)
            }
        }, confirmButton = {
            TextButton({ scope.launch { if (vm.restore(blob, pw.toCharArray())) { restoreBlob = null; msg = "Restored" } else wrong = true } }, enabled = pw.isNotEmpty()) { Text("Restore", color = t.warn) }
        }, dismissButton = { TextButton({ restoreBlob = null }) { Text("Cancel") } })
    }
    if (confirmWipe) AlertDialog(onDismissRequest = { confirmWipe = false }, title = { Text("Erase everything?") },
        text = { Text("All accounts, entries, budgets and goals on this phone will be deleted. This cannot be undone.") },
        confirmButton = { TextButton({ vm.wipe(); confirmWipe = false }) { Text("Erase", color = t.warn) } },
        dismissButton = { TextButton({ confirmWipe = false }) { Text("Cancel") } })
}

@Composable
fun PrivacyScreen(onBack: () -> Unit) {
    val t = PT.c
    ScreenScaffold("Privacy policy", onBack) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text("Pursio by Aevonex \u00B7 Version 0.3 \u00B7 Updated 17 December 2026", color = t.mut, style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.height(4.dp))
            Text("The short version: your money data stays on your phone. Aevonex has no server, no accounts and no analytics for Pursio, so we cannot see your data.", color = t.tx, style = MaterialTheme.typography.bodyLarge)
            listOf(
                "What Pursio stores" to "Your name if you enter one, accounts, transactions, budgets, goals, bills, debts and their payments, repeating items, instalment plans, split groups and your AI chats. They live in a database on this phone, encrypted with a key that is kept in the Android Keystore. Settings such as your theme, currency and any exchange rates you type are stored on the phone too, and so is your profile picture if you add one. Android backup is switched off for Pursio, so this data is not copied to your Google account.",
                "What Pursio can read, only if you allow it" to "Payment notifications: off until you turn it on here and give Notification access in Android. Pursio looks at notifications from all apps to find payments, keeps only what looks like a payment, and ignores the rest.\nText messages: off until you turn it on and allow SMS. One-time codes and promotions are ignored.\nA message Pursio is not sure about is kept for 7 days in Review so you can decide, then deleted. Messages are never uploaded.\nNotifications from Pursio itself, such as bill reminders, are optional.",
                "What leaves your phone" to "With every optional feature off, Pursio makes no network requests.\nDownloading an on-phone AI model: only if you tap Download, Pursio fetches the model file from huggingface.co (a plain file request, nothing about you is sent). After that the model runs on the phone.\nAI with your own key: when you chat, Pursio sends a summary of your plan (the names and amounts of your accounts, tags, bills, EMIs, goals, debts and split groups), the recent chat and your question to the service address you entered, over https. If you add a receipt photo, that picture is sent too. It never sends your transactions or payment messages. Your key is stored encrypted on the phone. The AI provider's own privacy terms apply to what you send them.\nThe Support screen has a button that opens patreon.com/aevonex in your browser, only when you tap it. Pursio itself sends nothing.\nPursio has no ads, tracking, crash reporting, Firebase or Google Play Services.",
                "App lock" to "A PIN you choose, optionally with fingerprint or face. The PIN is stored as a salted hash. After five wrong tries the lock makes you wait. While the lock is on, Pursio hides its content from screenshots and the recent-apps view.",
                "Backups and exports" to "An encrypted backup is a file protected by a password only you know. If you lose the password, nobody can recover it, including Aevonex. A CSV export is plain text: keep it somewhere safe. Pursio only writes these files where you choose.",
                "Sharing" to "Split summaries are shared only when you tap Share, through the app you pick. The people in a split group do not need Pursio and are stored only as names on your phone.",
                "Your control" to "You can export your data, restore from a backup, remove sample data, or erase everything from Settings at any time. Erasing also removes your AI key. Uninstalling Pursio removes the rest.",
                "Children" to "Pursio does not collect personal information from anyone, children included.",
                "Changes and contact" to "If this policy changes, the new version ships inside the app and the date above changes. Pursio is open source under GPLv3, so you can read exactly what it does. A contact address will be added before the first public release.",
            ).forEach { (h, b) -> PCard { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(h, color = t.tx, style = MaterialTheme.typography.titleMedium)
                b.split("\n").forEach { Text(it, color = t.mut, style = MaterialTheme.typography.bodyMedium) }
            } } }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
fun SupportScreen(onBack: () -> Unit) {
    val t = PT.c
    ScreenScaffold("Support", onBack) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            PCard {
                Text("Free, with no ads", color = t.tx, style = MaterialTheme.typography.titleMedium)
                Text("Pursio is open source (GPLv3) and funded by donations. If it helps you, a donation keeps it going. Nothing is ever locked behind a payment.", color = t.mut, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 4.dp))
            }
            val ctx = LocalContext.current
            PCard {
                Text("Support on Patreon", color = t.tx, style = MaterialTheme.typography.titleMedium)
                Text("Aevonex is on Patreon. This opens patreon.com/aevonex in your browser. Pursio itself sends nothing.", color = t.mut, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 4.dp))
                TonalButton("Open Patreon", androidx.compose.material.icons.Icons.Rounded.Favorite, {
                    runCatching { ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("https://www.patreon.com/aevonex"))) }
                }, Modifier.fillMaxWidth().padding(top = 8.dp))
            }
            val addr = "0xbfdbd0ff6d0f756495ad87dfb34882d3b371229c"
            var copied by remember { mutableStateOf(false) }
            PCard {
                Text("Donate with crypto", color = t.tx, style = MaterialTheme.typography.titleMedium)
                Text("BNB Smart Chain (BEP-20) address. It takes BNB, or USDT on BNB Smart Chain. Send only on that network: coins sent on another network are lost.", color = t.mut, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 4.dp))
                Text(addr, color = t.tx, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 8.dp))
                TonalButton(if (copied) "Copied" else "Copy address", androidx.compose.material.icons.Icons.Rounded.ContentCopy, {
                    (ctx.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager)
                        .setPrimaryClip(android.content.ClipData.newPlainText("Pursio donation address", addr)); copied = true
                }, Modifier.fillMaxWidth().padding(top = 8.dp))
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
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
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
    var wait by remember { mutableStateOf(vm.prefs.lockoutLeftMs()) }
    LaunchedEffect(wait > 0) { while (wait > 0) { kotlinx.coroutines.delay(500); wait = vm.prefs.lockoutLeftMs() } }
    Column(Modifier.fillMaxSize().background(t.bg).statusBarsPadding().navigationBarsPadding().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Icon(Icons.Rounded.Lock, null, tint = t.priText, modifier = Modifier.size(36.dp))
        Spacer(Modifier.height(12.dp))
        Text("Pursio is locked", color = t.tx, style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(16.dp))
        Field(pin, { pin = it.filter(Char::isDigit).take(8); bad = false }, "PIN", keyboard = KeyboardOptions(keyboardType = KeyboardType.NumberPassword), isError = bad || wait > 0, supporting = if (wait > 0) "Too many tries. Wait ${(wait + 999) / 1000} s" else if (bad) "Wrong PIN" else null)
        Spacer(Modifier.height(12.dp))
        PrimaryButton("Unlock", { if (vm.prefs.checkPin(pin)) { vm.prefs.clearPinFails(); onUnlock() } else { vm.prefs.recordWrongPin(); wait = vm.prefs.lockoutLeftMs(); bad = true; pin = "" } }, enabled = pin.length >= 4 && wait == 0L)
        if (onBiometric != null) TextAction("Use fingerprint, face or phone lock", onClick = onBiometric)
    }
}

@Composable
private fun CapturePanel(vm: MainVm, st: com.aevonex.pursio.Settings, onDuplicates: () -> Unit) {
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
    var smsDenied by remember { mutableStateOf(false) }
    val smsAsk = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> smsGranted = ok; smsDenied = !ok; vm.edit { captureSms = ok } }
    var last by remember { mutableStateOf(listOf(vm.prefs.lastCapture("SMS"), vm.prefs.lastCapture("Notification"))) }
    DisposableEffect(owner) {
        val ob = androidx.lifecycle.LifecycleEventObserver { _, e -> if (e == androidx.lifecycle.Lifecycle.Event.ON_RESUME) last = listOf(vm.prefs.lastCapture("SMS"), vm.prefs.lastCapture("Notification")) }
        owner.lifecycle.addObserver(ob); onDispose { owner.lifecycle.removeObserver(ob) }
    }
    Text("Add spending from payment alerts. Everything is read on this phone and nothing is sent anywhere. Chat apps such as Telegram, crypto exchanges and crypto wallets are never read.", color = t.mut, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(horizontal = 4.dp))
    PCard(gap = 4.dp) {
        Text("Where to read from", color = t.mut, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(bottom = 4.dp))
        ToggleRow("Payment notifications", if (listener) "Allowed in Android settings" else "Needs access in Android settings", st.captureNotif && listener) { v ->
            if (v && !listener) ctx.startActivity(android.content.Intent(android.provider.Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            vm.edit { captureNotif = v }
        }
        ToggleRow("Text messages (SMS)", if (smsGranted) "Permission granted" else "Asks for the SMS permission", st.captureSms && smsGranted) { v ->
            if (v && !smsGranted) smsAsk.launch(android.Manifest.permission.RECEIVE_SMS) else vm.edit { captureSms = v }
        }
    }
    if (android.os.Build.VERSION.SDK_INT >= 33 && (!listener || !smsGranted) || (!smsGranted && smsDenied)) {
        PCard(gap = 12.dp) {
            Text("If a switch will not turn on", color = t.mut, style = MaterialTheme.typography.labelLarge)
            Text("Android blocks SMS and notification access for apps installed from a downloaded file. You allow it once, like this:", color = t.tx, style = MaterialTheme.typography.bodyMedium)
            listOf(
                "Tap one of the switches above once. Android says the setting is restricted. Tap OK.",
                "Tap Open App info below.",
                "Tap the three dots at the top right, then Allow restricted settings. Confirm with your PIN or fingerprint.",
                "Come back here and turn the switch on.",
            ).forEachIndexed { i, s ->
                Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(Modifier.size(28.dp).clip(CircleShape).background(t.pri.copy(alpha = .14f)), contentAlignment = Alignment.Center) {
                        Text("${i + 1}", color = t.priText, style = MaterialTheme.typography.labelLarge)
                    }
                    Text(s, color = t.tx, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                }
            }
            GhostButton("Open App info", { ctx.startActivity(android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.parse("package:" + ctx.packageName))) }, Modifier.fillMaxWidth())
        }
    }
    PCard(gap = 4.dp) {
        Text("What happens next", color = t.mut, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(bottom = 4.dp))
        ToggleRow("Add confident matches for me", "Others wait in Review. Every captured item can be undone.", st.autoAdd) { v -> vm.edit { autoAdd = v } }
    }
    PCard(gap = 10.dp) {
        Text("Last seen", color = t.mut, style = MaterialTheme.typography.labelLarge)
        Text("SMS: " + last[0].ifBlank { "none seen yet" }, color = t.tx, style = MaterialTheme.typography.bodyMedium)
        Text("Notification: " + last[1].ifBlank { "none seen yet" }, color = t.tx, style = MaterialTheme.typography.bodyMedium)
    }
    PCard(gap = 12.dp) {
        Text("Tidy up", color = t.mut, style = MaterialTheme.typography.labelLarge)
        Text("The same payment can arrive as an SMS, again in Truecaller or Messages, and as an email alert. Review them side by side and keep one.", color = t.mut, style = MaterialTheme.typography.bodySmall)
        GhostButton("Review duplicate captures", onDuplicates, Modifier.fillMaxWidth())
    }
    PCard(gap = 12.dp) {
        Text("Try a bank message", color = t.mut, style = MaterialTheme.typography.labelLarge)
        var sample by rememberSaveable { mutableStateOf("") }
        Field(sample, { sample = it }, "Paste a message", singleLine = false, supporting = "Pursio shows how it reads it. Nothing is saved.")
        if (sample.isNotBlank()) {
            val r = com.aevonex.pursio.engine.MessageParser.parse(sample)
            Text(if (r == null) "Ignored: this does not look like a payment." else (if (r.credit) "Income " else "Expense ") + Money.format(r.amountMinor, r.currency ?: st.currency) + (if (r.merchant.isNotBlank()) " at ${r.merchant}" else "") + if (r.currency != null && r.currency != st.currency) ". Different currency from your app (${st.currency}), so it would go to Review." else if (r.confidence >= com.aevonex.pursio.engine.MessageParser.CONFIDENT) ". Would be added." else ". Would go to Review.",
                color = t.tx, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

/** The optional daily nudge to set money aside. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun SavingsNudge(vm: MainVm, st: com.aevonex.pursio.Settings) {
    val t = PT.c
    val ctx = LocalContext.current
    fun set(on: Boolean) { vm.edit { goalNudge = on }; com.aevonex.pursio.capture.Reminders.scheduleNudge(ctx, replace = true) }
    fun setTime(m: Int) { vm.edit { goalNudgeMinute = m }; com.aevonex.pursio.capture.Reminders.scheduleNudge(ctx, replace = true) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> set(ok) }
    var picking by remember { mutableStateOf(false) }
    PCard {
        ToggleRow("Daily savings reminder", "A nudge for your savings goal, skipped on days you already saved", st.goalNudge) { v ->
            if (v && !com.aevonex.pursio.capture.Reminders.canNotify(ctx)) ask.launch(android.Manifest.permission.POST_NOTIFICATIONS) else set(v)
        }
        if (st.goalNudge) {
            val presets = listOf(9 * 60 to "9:00 AM", 18 * 60 to "6:00 PM", 20 * 60 + 30 to "8:30 PM")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                presets.forEach { (m, l) -> Chip(st.goalNudgeMinute == m, { setTime(m) }, { Text(l) }, Modifier.heightIn(min = 48.dp)) }
                val custom = presets.none { it.first == st.goalNudgeMinute }
                Chip(custom, { picking = true }, { Text(if (custom) java.time.LocalTime.of(st.goalNudgeMinute / 60, st.goalNudgeMinute % 60).format(java.time.format.DateTimeFormatter.ofPattern("h:mm a")) else "Pick a time") }, Modifier.heightIn(min = 48.dp))
            }
            Text("It arrives at about this time.", color = t.mut, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 8.dp))
        }
    }
    if (picking) {
        val state = rememberTimePickerState(st.goalNudgeMinute / 60, st.goalNudgeMinute % 60, false)
        AlertDialog(onDismissRequest = { picking = false }, title = { Text("Reminder time") }, text = { TimePicker(state) },
            confirmButton = { TextButton({ setTime(state.hour * 60 + state.minute); picking = false }) { Text("Set") } },
            dismissButton = { TextButton({ picking = false }) { Text("Cancel") } })
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun RemindersPanel(vm: MainVm, st: com.aevonex.pursio.Settings) {
    val t = PT.c
    val ctx = LocalContext.current
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> vm.edit { billReminders = ok }; if (ok) com.aevonex.pursio.capture.Reminders.checkNow(ctx) }
    fun label(m: Int) = java.time.LocalTime.of(m / 60, m % 60).format(java.time.format.DateTimeFormatter.ofPattern("h:mm a"))
    fun setTime(m: Int) { vm.edit { reminderMinute = m }; com.aevonex.pursio.capture.Reminders.schedule(ctx, m, replace = true) }
    var picking by remember { mutableStateOf(false) }
    var pickingDays by remember { mutableStateOf(false) }
    PCard {
        ToggleRow("Bill reminders", "A notice before a bill is due", st.billReminders) { v ->
            if (v && !com.aevonex.pursio.capture.Reminders.canNotify(ctx)) ask.launch(android.Manifest.permission.POST_NOTIFICATIONS) else { vm.edit { billReminders = v }; if (v) com.aevonex.pursio.capture.Reminders.checkNow(ctx) }
        }
    }
    if (st.billReminders) {
        PCard {
            Text("How early", color = t.tx, style = MaterialTheme.typography.titleMedium)
            Text("Remind me this many days before the due date.", color = t.mut, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(bottom = 8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val dayPresets = listOf(0 to "On the day", 1 to "1 day", 2 to "2 days", 3 to "3 days", 5 to "5 days", 7 to "1 week")
                dayPresets.forEach { (d, l) ->
                    Chip(st.reminderDays == d, { vm.edit { reminderDays = d }; com.aevonex.pursio.capture.Reminders.checkNow(ctx) }, { Text(l) }, Modifier.heightIn(min = 48.dp))
                }
                val customDays = dayPresets.none { it.first == st.reminderDays }
                Chip(customDays, { pickingDays = true }, { Text(if (customDays) "${st.reminderDays} days" else "Custom") }, Modifier.heightIn(min = 48.dp))
            }
        }
        PCard {
            Text("What time", color = t.tx, style = MaterialTheme.typography.titleMedium)
            Text("The notice arrives at about this time each day it applies.", color = t.mut, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(bottom = 8.dp))
            val presets = listOf(8 * 60 to "8:00 AM", 12 * 60 to "12:00 PM", 18 * 60 to "6:00 PM", 21 * 60 to "9:00 PM")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                presets.forEach { (m, l) -> Chip(st.reminderMinute == m, { setTime(m) }, { Text(l) }, Modifier.heightIn(min = 48.dp)) }
                val custom = presets.none { it.first == st.reminderMinute }
                Chip(custom, { picking = true }, { Text(if (custom) label(st.reminderMinute) else "Pick a time") }, Modifier.heightIn(min = 48.dp))
            }
        }
    }
    SavingsNudge(vm, st)
    if (pickingDays) {
        var n by remember { mutableIntStateOf(st.reminderDays.coerceAtLeast(1)) }
        AlertDialog(onDismissRequest = { pickingDays = false }, title = { Text("Days before the due date") }, text = {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                FilledTonalIconButton({ if (n > 0) n-- }, Modifier.size(52.dp)) { Icon(Icons.Rounded.Remove, "One day less") }
                Column(Modifier.width(120.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("$n", color = t.tx, style = MaterialTheme.typography.displayLarge.copy(fontSize = 48.sp, lineHeight = 48.sp))
                    Spacer(Modifier.height(4.dp))
                    Text(if (n == 0) "on the day" else if (n == 1) "day before" else "days before", color = t.mut, style = MaterialTheme.typography.bodyMedium)
                }
                FilledTonalIconButton({ if (n < 30) n++ }, Modifier.size(52.dp)) { Icon(Icons.Rounded.Add, "One day more") }
            }
        }, confirmButton = { TextButton({ vm.edit { reminderDays = n }; com.aevonex.pursio.capture.Reminders.checkNow(ctx); pickingDays = false }) { Text("Set") } },
            dismissButton = { TextButton({ pickingDays = false }) { Text("Cancel") } })
    }
    if (picking) {
        val ts = rememberTimePickerState(st.reminderMinute / 60, st.reminderMinute % 60, false)
        AlertDialog(onDismissRequest = { picking = false }, title = { Text("Reminder time") }, text = { TimePicker(ts) },
            confirmButton = { TextButton({ setTime(ts.hour * 60 + ts.minute); picking = false }) { Text("Set") } },
            dismissButton = { TextButton({ picking = false }) { Text("Cancel") } })
    }
}
