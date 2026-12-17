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
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.jinatra.pursio.ui.components.AiButton
import com.jinatra.pursio.ui.components.AppTopBar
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
    val rev by vm.reviews.collectAsState()
    val seg by vm.billsSeg.collectAsState()
    val title = when (tab) { Tab.Home -> "Pursio"; Tab.Plan -> "Plan"; Tab.Bills -> "Bills"; Tab.More -> "More"; null -> "" }
    val (addTarget, addLabel) = when (tab) {
        Tab.Plan -> "goal/new" to "New goal"
        Tab.Bills -> when (seg) { 0 -> "bill/new" to "New bill"; 1 -> "repeat/new" to "New repeating item"; else -> "debt/new" to "New debt or loan" }
        else -> "add" to "Add transaction"
    }
    val isTab = { r: String? -> r == "home" || r == "plan" || r == "bills" || r == "more" }
    // The tab bar lives inside each tab screen so it moves with it; the fixed bar never leaves the screen while scrolling.
    @Composable fun TabFrame(which: Tab, content: @Composable () -> Unit) {
        val ttl = when (which) { Tab.Home -> "Pursio"; Tab.Plan -> "Plan"; Tab.Bills -> "Bills"; Tab.More -> "More" }
        Column(Modifier.fillMaxSize()) {
            val me by vm.settings.collectAsState()
            AppTopBar(ttl, which == Tab.Home, rev.size, { go("review") }, { go("settings") }, me.profileName, me.avatarVersion, { go("settings/profile") })
            Box(Modifier.weight(1f)) { content() }
        }
    }
    var lastTab by remember { mutableStateOf(Tab.Home) }
    if (tab != null) lastTab = tab
    val ease = androidx.compose.animation.core.FastOutSlowInEasing
    Box(Modifier.fillMaxSize()) {
        NavHost(nav, startDestination = "home",
            enterTransition = { fadeIn(tween(140)) + slideInHorizontally(tween(280, easing = ease)) { it / 10 } },
            exitTransition = { fadeOut(tween(110)) },
            popEnterTransition = { fadeIn(tween(160)) },
            popExitTransition = { fadeOut(tween(120)) + slideOutHorizontally(tween(240, easing = ease)) { it / 10 } }) {
            composable("home", enterTransition = { fadeIn(tween(140)) }, exitTransition = { fadeOut(tween(100)) }, popEnterTransition = { fadeIn(tween(140)) }, popExitTransition = { fadeOut(tween(100)) }) { TabFrame(Tab.Home) { HomeScreen(vm, onReview = { go("review") }, onTxns = { go("txns") }, onSettings = { go("settings") }, onNotifications = { go("review") }, onBudget = { go("budget") }, onEdit = { go("tx/$it") }) } }
            composable("plan", enterTransition = { fadeIn(tween(140)) }, exitTransition = { fadeOut(tween(100)) }, popEnterTransition = { fadeIn(tween(140)) }, popExitTransition = { fadeOut(tween(100)) }) { TabFrame(Tab.Plan) { PlanScreen(vm, onGoal = { go("goal/${it ?: "new"}") }, onBudget = { go("budget") }, onAi = { go("ai") }, onCategories = { go("categories") }, onIncome = { go("repeat/new") }) } }
            composable("bills", enterTransition = { fadeIn(tween(140)) }, exitTransition = { fadeOut(tween(100)) }, popEnterTransition = { fadeIn(tween(140)) }, popExitTransition = { fadeOut(tween(100)) }) { TabFrame(Tab.Bills) { BillsScreen(vm, onBill = { go("bill/${it ?: "new"}") }, onRepeat = { go("repeat/${it ?: "new"}") }, onDebt = { go("debt/$it") }) } }
            composable("more", enterTransition = { fadeIn(tween(140)) }, exitTransition = { fadeOut(tween(100)) }, popEnterTransition = { fadeIn(tween(140)) }, popExitTransition = { fadeOut(tween(100)) }) { TabFrame(Tab.More) { MoreScreen(vm) { go(it) } } }
            composable("add") { AddTxnScreen(vm, null, { go("cat/new") }) { back() } }
            composable("tx/{id}") { AddTxnScreen(vm, it.arguments?.getString("id"), { go("cat/new") }) { back() } }
            composable("txns") { TxnsScreen(vm, { back() }) { go("tx/$it") } }
            composable("budget") { BudgetEditScreen(vm) { back() } }
            composable("goal/{id}") { GoalEditScreen(vm, it.arguments?.getString("id")?.takeIf { s -> s != "new" }) { back() } }
            composable("bill/{id}") { BillEditScreen(vm, it.arguments?.getString("id")?.takeIf { s -> s != "new" }, { go("cat/new") }) { back() } }
            composable("repeat/{id}") { RepeatEditScreen(vm, it.arguments?.getString("id")?.takeIf { s -> s != "new" }, { go("cat/new") }) { back() } }
            composable("debt/{id}") { DebtScreen(vm, it.arguments?.getString("id") ?: "new") { back() } }
            composable("plans") { PlansScreen(vm, { back() }) { go("plan/${it ?: "new"}") } }
            composable("plan/{id}") { PlanEditScreen(vm, it.arguments?.getString("id")?.takeIf { s -> s != "new" }) { back() } }
            composable("networth") { NetWorthScreen(vm) { back() } }
            composable("categories") { CategoriesScreen(vm, { back() }) { go("cat/$it") } }
            composable("cat/{id}") { CategoryEditScreen(vm, it.arguments?.getString("id") ?: "new") { back() } }
            composable("accounts") { AccountsScreen(vm) { back() } }
            composable("review") { ReviewScreen(vm) { back() } }
            composable("split") { SplitGroupsScreen(vm, { back() }) { go("group/$it") } }
            composable("group/{id}") { GroupScreen(vm, it.arguments?.getString("id") ?: "", { back() }) { g -> go("splitadd/$g") } }
            composable("splitadd/{id}") { SplitAddScreen(vm, it.arguments?.getString("id") ?: "") { back() } }
            composable("reports") { ReportsScreen(vm) { back() } }
            composable("settings") { SettingsScreen(vm, null, { go("settings/$it") }, { back() }, { go("pin") }, { go("ai") }, { go("privacy") }, { go("support") }, { go("duplicates") }) }
            composable("settings/{s}") { e -> SettingsScreen(vm, e.arguments?.getString("s"), { go("settings/$it") }, { back() }, { go("pin") }, { go("ai") }, { go("privacy") }, { go("support") }, { go("duplicates") }) }
            composable("duplicates") { DuplicatesScreen(vm) { back() } }
            composable("pin") { PinSetupScreen(vm) { back() } }
            composable("ai") { AiScreen(vm, { back() }) { go("aichats") } }
            composable("aichats") { AiHistoryScreen(vm, { back() }) { back() } }
            composable("privacy") { PrivacyScreen { back() } }
            composable("support") { SupportScreen { back() } }
        }
        AnimatedVisibility(tab != null, Modifier.fillMaxSize(), enter = fadeIn(tween(160)), exit = fadeOut(tween(100))) {
            Box(Modifier.fillMaxSize()) {
                BentoNav(tab ?: lastTab, { goTab(it.name.lowercase()) }, { go(addTarget) }, addLabel, Modifier.align(androidx.compose.ui.Alignment.BottomCenter))
                AiButton({ go("ai") }, st.let { vm.prefs.aiButtonSide }, vm.prefs.aiButtonY, { side, y -> vm.prefs.aiButtonSide = side; vm.prefs.aiButtonY = y }, Modifier.fillMaxSize())
            }
        }
    }
}
