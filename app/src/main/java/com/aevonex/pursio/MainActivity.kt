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
import com.aevonex.pursio.engine.GoalStamps
import com.aevonex.pursio.ui.components.AiButton
import com.aevonex.pursio.ui.components.AppTopBar
import com.aevonex.pursio.ui.components.AddOpt
import com.aevonex.pursio.ui.components.AddSheet
import com.aevonex.pursio.ui.components.ScreenScaffold
import com.aevonex.pursio.ui.screens.*
import com.aevonex.pursio.ui.theme.PT
import com.aevonex.pursio.ui.theme.PursioTheme
import androidx.biometric.BiometricManager

class MainActivity : FragmentActivity() {
    /** The goal a tapped reminder asked for, until the app is unlocked and can show it. */
    private val wantedGoal = mutableStateOf<String?>(null)
    /** "expense" or "income", asked for by a home-screen shortcut or the widget. */
    private val wantedEntry = mutableStateOf<String?>(null)
    private fun shortcutKind(intent: android.content.Intent) = when (intent.action) { ACTION_EXPENSE -> "expense"; ACTION_INCOME -> "income"; else -> null }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        intent.getStringExtra(EXTRA_GOAL)?.let { wantedGoal.value = it }
        shortcutKind(intent)?.let { wantedEntry.value = it }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) { wantedGoal.value = intent.getStringExtra(EXTRA_GOAL); wantedEntry.value = shortcutKind(intent) }
        enableEdgeToEdge()
        setContent {
            val vm: MainVm = viewModel()
            val st by vm.settings.collectAsState()
            PursioTheme(st.themeFamily, st.themeMode) {
                Box(Modifier.fillMaxSize().background(PT.c.bg)) {
                    com.aevonex.pursio.ui.components.ReceiptCapture(vm)
                    com.aevonex.pursio.ui.components.FileJobs(vm)
                    if (!st.onboarded) OnboardingScreen(vm) else Locked(vm) {
                        AppRoot(vm)
                        com.aevonex.pursio.ui.components.RestoreDialog(vm)
                        LaunchedEffect(wantedEntry.value) {
                            wantedEntry.value?.let { vm.newKind = it; vm.editSheet.value = null; vm.moneySheet.value = ""; wantedEntry.value = null }
                        }
                        LaunchedEffect(wantedGoal.value) {
                            wantedGoal.value?.let { vm.editSheet.value = "goal/$it"; wantedGoal.value = null; com.aevonex.pursio.capture.Reminders.clearNudge(applicationContext) }
                        }
                    }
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
                if (e == Lifecycle.Event.ON_START) {
                    if (st.lockEnabled && leftAt > 0 && System.currentTimeMillis() - leftAt >= st.lockAfterSec * 1000L) locked = true
                    // One absence is judged once: re-adding this observer replays ON_START.
                    leftAt = 0L
                }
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

const val EXTRA_GOAL = "goal"
const val ACTION_EXPENSE = "com.aevonex.pursio.ADD_EXPENSE"
const val ACTION_INCOME = "com.aevonex.pursio.ADD_INCOME"

/**
 * Switching between the four tabs. They are siblings, so nothing slides sideways: the outgoing
 * screen shrinks a hair as it leaves and the incoming one settles up to full size, which reads as
 * a change of place without the lurch a horizontal slide gives between peers.
 */
private fun tabEnter() = fadeIn(tween(190)) + scaleIn(tween(240, easing = FastOutSlowInEasing), initialScale = .97f)

private fun tabExit() = fadeOut(tween(120)) + scaleOut(tween(200, easing = FastOutSlowInEasing), targetScale = 1.02f)

/** Routes that open over the current screen instead of replacing it. */
private val sheetKinds = setOf("goal", "bill", "repeat", "debt", "plan", "cat", "splitadd")

private fun greeting() = java.time.LocalTime.now().hour.let { if (it < 12) "Good morning" else if (it < 17) "Good afternoon" else "Good evening" }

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
    val st by vm.settings.collectAsState()
    // Adding and editing money is a sheet over the current screen, not a screen of its own.
    fun go(r: String) {
        when {
            r == "add" -> vm.moneySheet.value = ""
            r == "account/new" -> { vm.openAddAccount = true; nav.navigate("accounts") { launchSingleTop = true } }
            // Money set aside for a goal is changed on the goal, so its saved total stays right.
            r.startsWith("tx/") -> r.removePrefix("tx/").let { id ->
                val goal = GoalStamps.goalId(id)?.takeIf { g -> vm.goals.value.any { it.id == g } }
                // A split's rows are changed on the split, so what people owe stays right.
                val owner = vm.ownerRoute(id)
                if (owner != null) go(owner)
                else if (goal != null) vm.editSheet.value = "goal/$goal" else vm.moneySheet.value = id
            }
            r == "budget" || r.substringBefore('/') in sheetKinds -> vm.editSheet.value = r
            else -> nav.navigate(r) { launchSingleTop = true }
        }
    }
    fun back() { nav.popBackStack() }
    val rev by vm.reviews.collectAsState()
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
                OrbitScreen(vm, header = { val me by vm.settings.collectAsState(); AppTopBar(greeting(), true, rev.size, { go("review") }, { go("settings") }, me.profileName, me.avatarVersion, { go("settings/profile") }) }) { r ->
                    go(r)
                }
            }
            composable("overview") { ScreenScaffold("Today", { back() }) { Box(Modifier.weight(1f)) { HomeScreen(vm, onReview = { go("review") }, onTxns = { go("txns") }, onSettings = { go("settings") }, onNotifications = { go("review") }, onBudget = { go("budget") }, onEdit = { go("tx/$it") }, onAccounts = { go("networth") }, onBills = { go("bills") }) } } }
            composable("budgets") { BudgetScreen(vm, { back() }, onBudget = { go("budget") }, onAi = { go("ai") }, onCategories = { go("categories") }, onCategory = { go("cat/$it") }, onRepeating = { go("repeating") }, onBills = { go("bills") }) }
            composable("bills") { BillsScreen(vm, { back() }, onBill = { go("bill/${it ?: "new"}") }, onPlan = { go("plan/${it ?: "new"}") }) }
            composable("repeating") { RepeatScreen(vm, { back() }) { id, kind -> go("repeat/${id ?: "new"}/$kind") } }
            composable("debts") { DebtsScreen(vm, { back() }) { go("debt/$it") } }
            composable("savings") { SavingsScreen(vm, { back() }, onGoal = { go("goal/${it ?: "new"}") }, onPlanItem = { go("plan/${it ?: "new"}") }) }
            composable("menu") { MoreScreen(vm, { back() }) { go(it) } }
            composable("txns") { TxnsScreen(vm, { back() }) { go("tx/$it") } }
            composable("due") { DueScreen(vm, { back() }) { go(it) } }
            composable("plans") { PlansScreen(vm, { back() }) { go("plan/${it ?: "new"}") } }
            composable("networth") { NetWorthScreen(vm) { back() } }
            composable("categories") { CategoriesScreen(vm, { back() }) { go("cat/$it") } }
            composable("accounts") { AccountsScreen(vm, { back() }) { go("account/$it") } }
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
            MoneySheet(vm, id, { vm.lastSaved.value = it }) { vm.moneySheet.value = null }
        }
        AnimatedVisibility(route == "home", Modifier.fillMaxSize(), enter = fadeIn(tween(160)), exit = fadeOut(tween(100))) {
            AiButton({ go("ai") }, st.let { vm.prefs.aiButtonSide }, vm.prefs.aiButtonY, { side, y -> vm.prefs.aiButtonSide = side; vm.prefs.aiButtonY = y }, Modifier.fillMaxSize())
        }
        val undo by vm.undo.collectAsState()
        androidx.compose.runtime.LaunchedEffect(undo) { if (undo != null) { kotlinx.coroutines.delay(6000); vm.undo.value = null } }
        undo?.let { u -> com.aevonex.pursio.ui.components.UndoBar(u.message, { vm.runUndo() }, Modifier.align(androidx.compose.ui.Alignment.TopCenter)) }
        val cheer by vm.cheer.collectAsState()
        cheer?.let { CheerScreen(vm, it) }
    }
}
