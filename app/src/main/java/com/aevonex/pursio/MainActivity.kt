package com.aevonex.pursio

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Receipt
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Add
import com.aevonex.pursio.ui.components.AiButton
import com.aevonex.pursio.ui.components.AppTopBar
import com.aevonex.pursio.ui.components.AddOpt
import com.aevonex.pursio.ui.components.AddSheet
import com.aevonex.pursio.ui.components.BentoNav
import com.aevonex.pursio.ui.components.ScreenScaffold
import com.aevonex.pursio.ui.components.Tab
import com.aevonex.pursio.ui.screens.*
import com.aevonex.pursio.ui.theme.PT
import com.aevonex.pursio.ui.theme.PursioTheme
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


/**
 * Switching between the four tabs. They are siblings, so nothing slides sideways: the outgoing
 * screen shrinks a hair as it leaves and the incoming one settles up to full size, which reads as
 * a change of place without the lurch a horizontal slide gives between peers.
 */
private fun tabEnter() = fadeIn(tween(190)) + scaleIn(tween(240, easing = FastOutSlowInEasing), initialScale = .97f)

private fun tabExit() = fadeOut(tween(120)) + scaleOut(tween(200, easing = FastOutSlowInEasing), targetScale = 1.02f)

/** Routes that open over the current screen instead of replacing it. */
private val sheetKinds = setOf("goal", "bill", "repeat", "debt", "plan", "cat", "splitadd")

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun EditSheet(vm: MainVm, route: String, close: () -> Unit) {
    val parts = route.split('/')
    val id = parts.getOrNull(1)?.takeIf { it != "new" }
    androidx.compose.material3.ModalBottomSheet(close, Modifier.statusBarsPadding(), sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = com.aevonex.pursio.ui.theme.PT.c.bg) {
        CompositionLocalProvider(com.aevonex.pursio.ui.components.LocalInSheet provides true) {
            Box(Modifier.fillMaxHeight(.92f)) {
                key(route) {
                    when (parts[0]) {
                        "budget" -> BudgetEditScreen(vm, close)
                        "goal" -> GoalEditScreen(vm, id, close)
                        "bill" -> BillEditScreen(vm, id, close)
                        "repeat" -> RepeatEditScreen(vm, id, parts.getOrNull(2), close)
                        "debt" -> DebtScreen(vm, parts.getOrNull(1) ?: "new", close)
                        "plan" -> if (parts.getOrNull(1) == "new") PlanEditScreen(vm, null, parts.getOrNull(2), close) else PlanEditScreen(vm, id, onDone = close)
                        "cat" -> CategoryEditScreen(vm, parts.getOrNull(1) ?: "new", close)
                        "splitadd" -> SplitAddScreen(vm, parts.getOrNull(1) ?: "", close)
                    }
                }
            }
        }
    }
}

@Composable
private fun AppRoot(vm: MainVm) {
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route ?: "home"
    val tabs = mapOf("home" to Tab.Home, "plan" to Tab.Plan, "accounts" to Tab.Accounts, "more" to Tab.More)
    val tab = tabs[route]
    val st by vm.settings.collectAsState()
    // Adding and editing money is a sheet over the current screen, not a screen of its own.
    fun go(r: String) {
        when {
            r == "add" -> vm.moneySheet.value = ""
            r.startsWith("tx/") -> vm.moneySheet.value = r.removePrefix("tx/")
            r == "budget" || r.substringBefore('/') in sheetKinds -> vm.editSheet.value = r
            else -> nav.navigate(r) { launchSingleTop = true }
        }
    }
    fun goTab(r: String) = nav.navigate(r) { popUpTo("home") { saveState = true }; launchSingleTop = true; restoreState = true }
    fun back() { nav.popBackStack() }
    val rev by vm.reviews.collectAsState()
    val seg by vm.billsSeg.collectAsState()
    val planSeg by vm.planSeg.collectAsState()
    val title = when (tab) { Tab.Home -> "Pursio"; Tab.Plan -> "Plan"; Tab.Accounts -> "Accounts"; Tab.Bills -> "Bills"; Tab.More -> "More"; null -> "" }
    // What the + button offers on each tab. One option goes straight there; several open a small menu.
    val ic = androidx.compose.material.icons.Icons.Rounded // icons come from the rounded set imported below
    val addOptions = when {
        tab == Tab.Plan && planSeg == 1 && seg == 1 -> listOf(AddOpt("repeat/new", "New repeating item", "", ic.Repeat))
        tab == Tab.Plan && planSeg == 1 && seg == 2 -> listOf(AddOpt("debt/new", "New debt or loan", "", ic.Group))
        tab == Tab.Plan -> listOf(
            AddOpt("bill/new", "Bill", "Rent, internet, or a one-off payment", ic.Receipt),
            AddOpt("plan/new/emi", "EMI or loan", "Track what you still owe", ic.PhoneAndroid),
            AddOpt("cat/new", "Spending category", "Set a monthly limit for food, transport and more", ic.PieChart),
            AddOpt("goal/new", "Savings goal", "Save up for something, like a laptop", ic.Savings),
            AddOpt("plan/new/dps", "DPS or FDR", "Track a bank deposit and what it will grow to", ic.AccountBalance),
        )
        else -> listOf(AddOpt("add", "Add transaction", "", ic.Add))
    }
    val addLabel = if (addOptions.size == 1) addOptions[0].label else "Add"
    var addMenu by remember { mutableStateOf(false) }
    val isTab = { r: String? -> r == "home" || r == "plan" || r == "accounts" || r == "bills" || r == "more" }
    // The tab bar lives inside each tab screen so it moves with it; the fixed bar never leaves the screen while scrolling.
    @Composable fun TabFrame(which: Tab, fixedBar: Boolean = true, content: @Composable () -> Unit) {
        val ttl = when (which) { Tab.Home -> "Pursio"; Tab.Plan -> "Plan"; Tab.Accounts -> "Accounts"; Tab.Bills -> "Bills"; Tab.More -> "More" }
        Column(Modifier.fillMaxSize()) {
            val me by vm.settings.collectAsState()
            if (fixedBar) AppTopBar(ttl, which == Tab.Home, rev.size, { go("review") }, { go("settings") }, me.profileName, me.avatarVersion, { go("settings/profile") })
            Box(Modifier.weight(1f)) { content() }
        }
    }
    var lastTab by remember { mutableStateOf(Tab.Home) }
    if (tab != null) lastTab = tab
    val ease = androidx.compose.animation.core.FastOutSlowInEasing
    Box(Modifier.fillMaxSize()) {
        NavHost(nav, startDestination = "home",
            // Going deeper: the new screen comes in from the right under its own weight and the
            // one behind it slides back a little and dims, so the two feel stacked rather than
            // cross-faded. Short durations on purpose -- the point is that it reads as movement,
            // not that you wait for it.
            enterTransition = { slideInHorizontally(tween(260, easing = ease)) { (it * .32f).toInt() } + fadeIn(tween(150)) },
            exitTransition = { slideOutHorizontally(tween(220, easing = ease)) { -(it * .12f).toInt() } + fadeOut(tween(140)) },
            popEnterTransition = { slideInHorizontally(tween(240, easing = ease)) { -(it * .12f).toInt() } + fadeIn(tween(150)) },
            popExitTransition = { slideOutHorizontally(tween(220, easing = ease)) { (it * .32f).toInt() } + fadeOut(tween(140)) }) {
            composable("home", enterTransition = { tabEnter() }, exitTransition = { tabExit() }, popEnterTransition = { tabEnter() }, popExitTransition = { tabExit() }) {
                PouchScreen(vm, header = { val me by vm.settings.collectAsState(); AppTopBar("Pursio", true, rev.size, { go("review") }, { go("settings") }, me.profileName, me.avatarVersion, { go("settings/profile") }) }) { r ->
                    // "tab:" routes open one of the tabs, on the right part of it.
                    when (r) {
                        "tab:bills" -> { vm.billsSeg.value = 0; vm.planSeg.value = 1; goTab("plan") }
                        "tab:repeat" -> { vm.billsSeg.value = 1; vm.planSeg.value = 1; goTab("plan") }
                        "tab:debts" -> { vm.billsSeg.value = 2; vm.planSeg.value = 1; goTab("plan") }
                        "tab:budget" -> { vm.planSeg.value = 0; goTab("plan") }
                        "tab:savings" -> { vm.planSeg.value = 2; goTab("plan") }
                        "tab:accounts" -> goTab("accounts")
                        "tab:more" -> goTab("more")
                        else -> go(r)
                    }
                }
            }
            composable("overview") { ScreenScaffold("Today", { back() }) { Box(Modifier.weight(1f)) { HomeScreen(vm, onReview = { go("review") }, onTxns = { go("txns") }, onSettings = { go("settings") }, onNotifications = { go("review") }, onBudget = { go("budget") }, onEdit = { go("tx/$it") }, onAccounts = { go("networth") }, onBills = { vm.billsSeg.value = 0; vm.planSeg.value = 1; goTab("plan") }) } } }
            composable("plan", enterTransition = { tabEnter() }, exitTransition = { tabExit() }, popEnterTransition = { tabEnter() }, popExitTransition = { tabExit() }) { TabFrame(Tab.Plan) { PlanScreen(vm, onGoal = { go("goal/${it ?: "new"}") }, onBudget = { go("budget") }, onAi = { go("ai") }, onCategories = { go("categories") }, onCategory = { go("cat/$it") },
                onBill = { go("bill/${it ?: "new"}") }, onPlanItem = { go("plan/${it ?: "new"}") }, onRepeat = { id, kind -> go("repeat/${id ?: "new"}/$kind") }, onDebt = { go("debt/$it") }) } }
            composable("more", enterTransition = { tabEnter() }, exitTransition = { tabExit() }, popEnterTransition = { tabEnter() }, popExitTransition = { tabExit() }) { TabFrame(Tab.More) { MoreScreen(vm) { go(it) } } }
            composable("txns") { TxnsScreen(vm, { back() }) { go("tx/$it") } }
            composable("due") { DueScreen(vm, { back() }) { go(it) } }
            composable("plans") { PlansScreen(vm, { back() }) { go("plan/${it ?: "new"}") } }
            composable("networth") { NetWorthScreen(vm) { back() } }
            composable("categories") { CategoriesScreen(vm, { back() }) { go("cat/$it") } }
            composable("accounts", enterTransition = { tabEnter() }, exitTransition = { tabExit() }, popEnterTransition = { tabEnter() }, popExitTransition = { tabExit() }) { TabFrame(Tab.Accounts) { AccountsScreen(vm) { go("account/$it") } } }
            composable("account/{id}") { AccountDetailScreen(vm, it.arguments?.getString("id") ?: "", { back() }) { go("tx/$it") } }
            composable("review") { ReviewScreen(vm) { back() } }
            composable("split") { SplitGroupsScreen(vm, { back() }) { go("group/$it") } }
            composable("group/{id}") { GroupScreen(vm, it.arguments?.getString("id") ?: "", { back() }) { g -> go("splitadd/$g") } }
            composable("reports") { ReportsScreen(vm, { back() }) { go("tx/$it") } }
            composable("settings") { SettingsScreen(vm, null, { go("settings/$it") }, { back() }, { go("pin") }, { go("ai") }, { go("privacy") }, { go("support") }, { go("duplicates") }) }
            composable("settings/{s}") { e -> SettingsScreen(vm, e.arguments?.getString("s"), { go("settings/$it") }, { back() }, { go("pin") }, { go("ai") }, { go("privacy") }, { go("support") }, { go("duplicates") }) }
            composable("duplicates") { DuplicatesScreen(vm) { back() } }
            composable("pin") { PinSetupScreen(vm) { back() } }
            composable("ai") { AiScreen(vm, { back() }) { go("aichats") } }
            composable("aichats") { AiHistoryScreen(vm, { back() }) { back() } }
            composable("privacy") { PrivacyScreen { back() } }
            composable("support") { SupportScreen { back() } }
        }
        val edit by vm.editSheet.collectAsState()
        edit?.let { r -> EditSheet(vm, r) { vm.editSheet.value = null } }
        val money by vm.moneySheet.collectAsState()
        money?.let { id ->
            MoneySheet(vm, id, remember(id) { vm.pendingAmount.also { vm.pendingAmount = "" } }, "expense", { vm.lastSaved.value = it }) { vm.moneySheet.value = null }
        }
        AnimatedVisibility(tab != null, Modifier.fillMaxSize(), enter = fadeIn(tween(160)), exit = fadeOut(tween(100))) {
            Box(Modifier.fillMaxSize()) {
                if ((tab ?: lastTab) != Tab.Home) BentoNav(tab ?: lastTab, { goTab(it.name.lowercase()) }, { if (addOptions.size == 1) go(addOptions[0].route) else addMenu = true }, addLabel, Modifier.align(androidx.compose.ui.Alignment.BottomCenter))
                if (addMenu && addOptions.size > 1) AddSheet(addOptions, { addMenu = false }) { addMenu = false; go(it) }
                AiButton({ go("ai") }, st.let { vm.prefs.aiButtonSide }, vm.prefs.aiButtonY, { side, y -> vm.prefs.aiButtonSide = side; vm.prefs.aiButtonY = y }, Modifier.fillMaxSize())
            }
        }
    }
}
