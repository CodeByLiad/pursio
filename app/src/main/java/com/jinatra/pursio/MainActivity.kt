package com.jinatra.pursio

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.jinatra.pursio.ui.components.AiButton
import com.jinatra.pursio.ui.components.BentoNav
import com.jinatra.pursio.ui.components.Tab
import com.jinatra.pursio.ui.screens.*
import com.jinatra.pursio.ui.theme.PT
import com.jinatra.pursio.ui.theme.PursioTheme
import androidx.biometric.BiometricManager

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val vm: MainVm = viewModel()
            val st by vm.settings.collectAsState()
            PursioTheme(st.themeFamily, st.themeMode) {
                Box(Modifier.fillMaxSize().background(PT.c.bg)) {
                    if (!st.onboarded) OnboardingScreen(vm) else Locked(vm) { AppRoot(vm) }
                }
            }
        }
    }

    /** Shows the lock screen when the app opens and after the chosen time in the background. */
    @Composable
    private fun Locked(vm: MainVm, content: @Composable () -> Unit) {
        val st by vm.settings.collectAsState()
        var locked by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(st.lockEnabled) }
        var leftAt by remember { mutableLongStateOf(0L) }
        val owner = LocalLifecycleOwner.current
        DisposableEffect(owner, st.lockEnabled, st.lockAfterSec) {
            val obs = LifecycleEventObserver { _, e ->
                if (e == Lifecycle.Event.ON_START) vm.refreshDay()
                if (e == Lifecycle.Event.ON_STOP) leftAt = System.currentTimeMillis()
                if (e == Lifecycle.Event.ON_START && st.lockEnabled && leftAt > 0 && System.currentTimeMillis() - leftAt >= st.lockAfterSec * 1000L) locked = true
            }
            owner.lifecycle.addObserver(obs); onDispose { owner.lifecycle.removeObserver(obs) }
        }
        // While the lock is on, hide the app from screenshots and the recent-apps preview.
        LaunchedEffect(st.lockEnabled) {
            if (st.lockEnabled) window.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE) else window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
        }
        if (st.lockEnabled && locked) {
            val canBio = st.biometric && BiometricManager.from(this).canAuthenticate(authenticators()) == BiometricManager.BIOMETRIC_SUCCESS
            val bio = { prompt { locked = false } }
            LockScreen(vm, { locked = false }, if (canBio) bio else null)
            LaunchedEffect(Unit) { if (canBio) bio() }
        } else content()
    }

    private fun prompt(onOk: () -> Unit) {
        val p = BiometricPrompt(this, ContextCompat.getMainExecutor(this), object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = onOk()
        })
        val b = BiometricPrompt.PromptInfo.Builder().setTitle("Unlock Pursio").setAllowedAuthenticators(authenticators())
        // With the phone's own screen lock allowed, Android supplies the cancel button itself.
        if (android.os.Build.VERSION.SDK_INT < 30) b.setNegativeButtonText("Use Pursio PIN")
        p.authenticate(b.build())
    }

    /** Fingerprint or face (including phones that class face unlock as weak), plus the phone's screen lock PIN, pattern or password on Android 11 and later. */
    private fun authenticators() = if (android.os.Build.VERSION.SDK_INT >= 30)
        BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL
    else BiometricManager.Authenticators.BIOMETRIC_WEAK
}

@Composable
private fun AppRoot(vm: MainVm) {
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route ?: "home"
    val tabs = mapOf("home" to Tab.Home, "plan" to Tab.Plan, "bills" to Tab.Bills, "more" to Tab.More)
    val tab = tabs[route]
    val st by vm.settings.collectAsState()
    fun go(r: String) = nav.navigate(r) { launchSingleTop = true }
    fun goTab(r: String) = nav.navigate(r) { popUpTo("home") { saveState = true }; launchSingleTop = true; restoreState = true }
    fun back() { nav.popBackStack() }
    Box(Modifier.fillMaxSize()) {
        NavHost(nav, startDestination = "home") {
            composable("home") { HomeScreen(vm, onReview = { go("review") }, onTxns = { go("txns") }, onSettings = { go("settings") }, onNotifications = { go("review") }, onBudget = { go("budget") }, onEdit = { go("tx/$it") }) }
            composable("plan") { PlanScreen(vm, onGoal = { go("goal/${it ?: "new"}") }, onBudget = { go("budget") }, onAi = { go("ai") }) }
            composable("bills") { BillsScreen(vm) { go("bill/${it ?: "new"}") } }
            composable("more") { MoreScreen(vm) { go(it) } }
            composable("add") { AddTxnScreen(vm, null) { back() } }
            composable("tx/{id}") { AddTxnScreen(vm, it.arguments?.getString("id")) { back() } }
            composable("txns") { TxnsScreen(vm, { back() }) { go("tx/$it") } }
            composable("budget") { BudgetEditScreen(vm) { back() } }
            composable("goal/{id}") { GoalEditScreen(vm, it.arguments?.getString("id")?.takeIf { s -> s != "new" }) { back() } }
            composable("bill/{id}") { BillEditScreen(vm, it.arguments?.getString("id")?.takeIf { s -> s != "new" }) { back() } }
            composable("accounts") { AccountsScreen(vm) { back() } }
            composable("review") { ReviewScreen(vm) { back() } }
            composable("split") { SplitGroupsScreen(vm, { back() }) { go("group/$it") } }
            composable("group/{id}") { GroupScreen(vm, it.arguments?.getString("id") ?: "", { back() }) { g -> go("splitadd/$g") } }
            composable("splitadd/{id}") { SplitAddScreen(vm, it.arguments?.getString("id") ?: "") { back() } }
            composable("repeating") { RepeatingScreen(vm) { back() } }
            composable("debts") { DebtsScreen(vm) { back() } }
            composable("reports") { ReportsScreen(vm) { back() } }
            composable("settings") { SettingsScreen(vm, { back() }, { go("pin") }, { go("ai") }, { go("privacy") }) }
            composable("pin") { PinSetupScreen(vm) { back() } }
            composable("ai") { AiScreen(vm) { back() } }
            composable("privacy") { PrivacyScreen { back() } }
            composable("support") { SupportScreen { back() } }
        }
        if (tab != null) {
            BentoNav(tab, { goTab(it.name.lowercase()) }, { go("add") }, Modifier.align(androidx.compose.ui.Alignment.BottomCenter))
            AiButton({ go("ai") }, st.let { vm.prefs.aiButtonSide }, vm.prefs.aiButtonY, { side, y -> vm.prefs.aiButtonSide = side; vm.prefs.aiButtonY = y }, Modifier.fillMaxSize())
        }
    }
}
