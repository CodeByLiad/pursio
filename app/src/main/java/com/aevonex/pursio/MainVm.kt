package com.aevonex.pursio

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.aevonex.pursio.ai.applyAiAction
import com.aevonex.pursio.ai.aiData
import com.aevonex.pursio.core.Dates
import com.aevonex.pursio.core.Money
import com.aevonex.pursio.data.*
import com.aevonex.pursio.engine.Period
import com.aevonex.pursio.engine.BudgetEngine
import com.aevonex.pursio.engine.Plan
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.time.YearMonth
import com.aevonex.pursio.engine.GoalStamps
import com.aevonex.pursio.engine.isFixedCost

data class Settings(
    val onboarded: Boolean, val currency: String, val themeFamily: String, val themeMode: String,
    val autoAdjust: Boolean,
    val aiMode: String, val aiBaseUrl: String, val aiModel: String, val hasApiKey: Boolean,
    val lockEnabled: Boolean, val biometric: Boolean, val lockAfterSec: Int,
    val captureNotif: Boolean = false, val captureSms: Boolean = false, val autoAdd: Boolean = true, val billReminders: Boolean = false,
    val profileName: String = "", val aiProvider: String = "openai", val reminderDays: Int = 2, val reminderMinute: Int = 540, val avatarVersion: Long = 0L,
    val goalNudge: Boolean = false, val goalNudgeMinute: Int = 1230,
    val rates: String = "{}",
    val budgetDay: Int = 1,
)

data class HomeState(
    val plan: Plan?, val shownLimitMinor: Long, val canSpendMinor: Long, val previousLimitMinor: Long?,
    val daily: List<Long>, val recent: List<TxnE>, val reviewCount: Int, val currency: String, val loaded: Boolean = false,
)

@OptIn(ExperimentalCoroutinesApi::class)
class MainVm(app: Application) : AndroidViewModel(app) {
    private val pa = app as PursioApp
    val repo get() = pa.repo
    val prefs get() = pa.prefs
    val secrets get() = pa.secrets

    private val _settings = MutableStateFlow(read())
    val settings: StateFlow<Settings> = _settings
    private fun read() = Settings(
        prefs.onboarded, prefs.currency, prefs.themeFamily, prefs.themeMode, prefs.autoAdjust,
        prefs.aiMode, prefs.aiBaseUrl, prefs.aiModel, secrets.hasApiKey(), prefs.lockEnabled, prefs.biometric, prefs.lockAfterSec, prefs.captureNotif, prefs.captureSms, prefs.autoAdd, prefs.billReminders,
        prefs.profileName, prefs.aiProvider, prefs.reminderDays, prefs.reminderMinute, prefs.avatarVersion,
        prefs.goalNudge, prefs.goalNudgeMinute, prefs.rates, prefs.budgetDay,
    )
    fun refreshSettings() { _settings.value = read() }
    fun edit(block: Prefs.() -> Unit) { prefs.block(); refreshSettings() }

    private fun <T> Flow<T>.keep(init: T) = stateIn(viewModelScope, SharingStarted.Eagerly, init)

    val groups = repo.groups.keep(emptyList())
    val members = repo.members.keep(emptyList())
    val splitExpenses = repo.splitExpenses.keep(emptyList())
    val splitShares = repo.splitShares.keep(emptyList())
    val settlements = repo.settlements.keep(emptyList())
    fun addGroup(name: String, others: List<String>, done: (String) -> Unit = {}) = viewModelScope.launch { done(repo.addGroup(name, others)) }
    fun addMember(g: String, n: String) = viewModelScope.launch { repo.addMember(g, n) }
    fun addSplitExpense(g: String, title: String, total: Long, paidBy: String, shares: Map<String, Long>, cat: String?, acct: String?, at: Long, me: String?) =
        viewModelScope.launch { repo.addSplitExpense(g, title, total, paidBy, shares, cat, acct, at, me) }
    fun deleteSplitExpense(id: String) = viewModelScope.launch { repo.deleteSplitExpense(id) }
    fun settle(g: String, from: String, to: String, amount: Long, acct: String?, me: String?) =
        viewModelScope.launch { repo.settle(g, from, to, amount, acct, me, System.currentTimeMillis()) }
    fun deleteSettlement(id: String) = viewModelScope.launch { repo.deleteSettlement(id) }
    fun deleteGroup(id: String) = viewModelScope.launch { repo.deleteGroup(id) }
    val recurring = repo.recurring.keep(emptyList())
    fun deleteRecurring(id: String) = viewModelScope.launch { repo.deleteRecurring(id) }
    fun addRecurring(r: com.aevonex.pursio.data.RecurringE) = viewModelScope.launch { repo.saveRecurring(r) }
    fun confirmRepeat(r: com.aevonex.pursio.data.RecurringE, due: java.time.LocalDate, amountMinor: Long, accountId: String, on: java.time.LocalDate) = viewModelScope.launch { repo.confirmRecurring(r, due, amountMinor, accountId, on) }
    fun skipRepeat(r: com.aevonex.pursio.data.RecurringE, due: java.time.LocalDate) = viewModelScope.launch { repo.skipRecurring(r, due) }
    fun snoozeRepeat(r: com.aevonex.pursio.data.RecurringE) = viewModelScope.launch { repo.snoozeRecurring(r, com.aevonex.pursio.core.Dates.today()) }
    val accounts = repo.accounts.keep(emptyList())
    val everyAccount = repo.everyAccount.keep(emptyList())
    val categories = repo.categories.keep(emptyList())
    val allTxns = repo.allTxns.keep(emptyList())
    val budgets = repo.budgets.keep(emptyList())
    val goals = repo.goals.keep(emptyList())
    val instalments = repo.instalments.keep(emptyList())
    val bills = repo.bills.keep(emptyList())
    val debts = repo.debts.keep(emptyList())
    val reviews = repo.reviews.keep(emptyList())
    val debtPayments = repo.debtPayments.keep(emptyList())
    val chats = repo.chats.keep(emptyList())
    val chatMsgs = repo.chatMsgs.keep(emptyList())
    /** Which tab of the Bills hub is open: 0 bills, 1 repeating, 2 debts. The + button follows it. */
    /** Which part of the Plan tab is showing: 0 Budget, 1 Bills, 2 Savings. */
    /** The add or edit sheet: null when closed, "" for a new entry, else the transaction being edited. */
    val moneySheet = MutableStateFlow<String?>(null)
    /** The add or edit screen shown as a sheet, as its route ("bill/new", "goal/<id>"); null when closed. */
    val editSheet = MutableStateFlow<String?>(null)
    /** The tab a new entry opens on. */
    var newKind = "expense"
    /** The entry just added, so Home can offer to undo it. */
    val lastSaved = MutableStateFlow<TxnE?>(null)
    /** Set by the + on the Accounts row, so the screen opens with its form showing. */
    var openAddAccount = false
    fun payDebt(d: DebtE, minor: Long, accountId: String? = null) = viewModelScope.launch { repo.payDebt(d, minor, debtPayments.value.filter { it.debtId == d.id }.sumOf { it.amountMinor }, accountId = accountId) }
    fun removeDebtPayment(d: DebtE, id: String) = viewModelScope.launch { repo.removeDebtPayment(d, id) }
    fun saveCategory(c: CategoryE) = viewModelScope.launch { repo.saveCategory(c) }
    /** The id of the tag typed as [name], making it if nobody has it yet. Null when nothing was typed. */
    fun tagId(name: String, kind: String): String? {
        val n = name.trim().take(20)
        if (n.isEmpty()) return null
        categories.value.firstOrNull { it.kind == kind && it.name.equals(n, true) }?.let { return it.id }
        val c = CategoryE(name = n, kind = kind, hue = Math.floorMod(n.lowercase().hashCode(), 360), icon = com.aevonex.pursio.ai.AiActions.guessIcon(n))
        saveCategory(c)
        return c.id
    }
    fun deleteCategory(id: String) = viewModelScope.launch { repo.deleteCategory(id) }
    fun archiveAccount(a: AccountE) = viewModelScope.launch {
        repo.archiveAccount(a.id)
        offerUndo("${a.name} archived") { repo.saveAccount(a.copy(archived = false)) }
    }
    val currentChat = MutableStateFlow(prefs.lastChatId)
    fun openChat(id: String) { prefs.lastChatId = id; currentChat.value = id }
    fun startBlankChat() = openChat("")
    fun addChatMsg(c: ChatE, fromUser: Boolean, text: String) = viewModelScope.launch { repo.addChatMsg(c, fromUser, text) }
    val chatBusy = MutableStateFlow(false)
    /** Sends one chat message. Runs in the view model, so leaving the screen or turning the phone never loses the reply. */
    fun sendChat(text: String) = send(text.trim(), null)
    /** "camera" or "gallery" while the chat is asking for a receipt picture; [photoNote] is what was typed with it. */
    val photoWanted = MutableStateFlow<String?>(null)
    private var photoNote = ""
    fun askForReceipt(from: String, note: String) { photoNote = note.trim(); photoWanted.value = from }
    fun sendReceipt(uri: android.net.Uri) {
        viewModelScope.launch {
            val ctx = getApplication<android.app.Application>()
            val image = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                com.aevonex.pursio.ui.components.ReceiptImage.encode(ctx, uri).also { com.aevonex.pursio.ui.components.ReceiptImage.file(ctx).delete() }
            }
            if (image == null) actionError.value = "That picture could not be read." else send(photoNote, image)
            photoNote = ""
        }
    }
    private fun send(msg: String, image: String?) {
        if ((msg.isBlank() && image == null) || chatBusy.value) return
        chatBusy.value = true
        viewModelScope.launch {
            var chat: ChatE? = null
            try {
                chat = chats.first().firstOrNull { it.id == currentChat.value }
                    ?: repo.newChat(msg.ifBlank { "Receipt" }.take(40).let { if (msg.length > 40) "$it\u2026" else it }).also { openChat(it.id) }
                val st = settings.value
                val past = chatMsgs.first().filter { it.chatId == chat.id }
                    .map { com.aevonex.pursio.ai.ChatMsg(it.fromUser, com.aevonex.pursio.ai.AiActions.forHistory(it.text)) }
                repo.addChatMsg(chat, true, if (image == null) msg else "\uD83D\uDCF7 Receipt photo" + if (msg.isBlank()) "" else "\n$msg")
                val summary = com.aevonex.pursio.ui.screens.planSummary(this@MainVm) + "\nCurrency: " + st.currency
                val history = past + com.aevonex.pursio.ai.ChatMsg(true, msg.ifBlank { "Add the expenses on this receipt." }, image)
                val reply = kotlinx.coroutines.withTimeout(180_000) {
                    when (st.aiMode) {
                        "api" -> askService(st, history, summary)
                        "local" -> when {
                            summary.startsWith("No monthly budget") -> "You have not set a monthly budget yet, so I have no figures to work from. Open Plan, set a budget, and ask again."
                            Regex("spend|limit|today|left|pace", RegexOption.IGNORE_CASE).containsMatchIn(msg) && msg.length < 60 -> com.aevonex.pursio.ai.AiClient.rulesAnswer(msg, summary)
                            else -> com.aevonex.pursio.ui.screens.localReply(this@MainVm, summary, history)
                        }
                        else -> com.aevonex.pursio.ai.AiClient.rulesAnswer(msg, summary)
                    }
                }
                repo.addChatMsg(chat, false, reply)
            } catch (e: Throwable) {
                val why = if (e is kotlinx.coroutines.TimeoutCancellationException) "It took too long (over 3 minutes). Check your connection and try again." else (e.message ?: e.javaClass.simpleName)
                chat?.let { runCatching { repo.addChatMsg(it, false, "I could not reach the AI. $why") } }
            } finally { chatBusy.value = false }
        }
    }
    /**
     * One question to the chosen AI service. A list the app cannot use is sent back once to be corrected,
     * so the user is not the one who has to notice and ask again.
     */
    private suspend fun askService(st: Settings, history: List<com.aevonex.pursio.ai.ChatMsg>, summary: String): String {
        val ai = com.aevonex.pursio.ai.AiActions
        val pr = com.aevonex.pursio.ai.AiProviders.byId(st.aiProvider)
        val figures = aiData().forModel() + "\n" + summary
        suspend fun ask(turns: List<com.aevonex.pursio.ai.ChatMsg>) =
            com.aevonex.pursio.ai.AiClient.ask(pr.protocol, st.aiBaseUrl, secrets.apiKey().orEmpty(), st.aiModel, figures, turns, ai.help(st.currency))
        var reply = ask(history).getOrElse {
            val hint = if (history.last().image != null && it.message.orEmpty().contains("400")) " This model may not read pictures; pick another in Change AI." else ""
            return "I could not reach the AI. ${it.message}$hint"
        }
        val wrong = ai.problems(reply, st.currency)
        if (wrong.isNotEmpty() || ai.incomplete(reply)) {
            val fix = "(From the app, not the user) Your list could not be used as it was: ${wrong.take(8).joinToString("; ").ifEmpty { "it was cut off" }}. Reply again with one short sentence and the whole corrected block."
            val second = ask(history + com.aevonex.pursio.ai.ChatMsg(false, reply) + com.aevonex.pursio.ai.ChatMsg(true, fix)).getOrNull()
            if (second != null && ai.parse(second).size >= ai.parse(reply).size && ai.problems(second, st.currency).size <= wrong.size) reply = second
        }
        return ai.normalize(reply, st.currency)
    }
    fun applyChatAction(m: ChatMsgE, index: Int) = applyChatActions(m, listOf(index))

    /**
     * Applies suggestions one after another, carrying the message text forward so each "done" mark
     * is kept. Launching one coroutine per row (what "Apply all" used to do) made every row rewrite
     * the message from the same old copy: only the last mark survived, the other rows kept saying
     * Apply, and tapping one again would have added a second copy of a bill or a goal.
     */
    fun applyChatActions(m: ChatMsgE, indices: List<Int>) = viewModelScope.launch {
        val ai = com.aevonex.pursio.ai.AiActions
        var text = m.text
        val list = ai.parse(text)
        for (i in indices.filter { it in list.indices }.sortedBy { ai.rank(list[it]) }) {
            val a = ai.parse(text).getOrNull(i) ?: continue
            if (ai.isDone(a)) continue
            val label = if (ai.isDelete(a)) ai.title(a, aiData(), prefs.currency) else null
            val err = applyAiAction(a)
            if (err == null) text = ai.markDone(text, i, label) else actionError.value = err
        }
        if (text != m.text) repo.updateChatMsg(m.copy(text = text))
    }
    val actionError = MutableStateFlow<String?>(null)
    fun renameChat(c: ChatE, title: String) = viewModelScope.launch { repo.renameChat(c, title) }
    fun deleteChat(id: String) = viewModelScope.launch { repo.deleteChat(id); if (currentChat.value == id) openChat("") }
/** Emits when the date changes, so "today" figures refresh after midnight and when the app returns. */
    val dayTick = MutableStateFlow(java.time.LocalDate.now())
    fun refreshDay() { dayTick.value = java.time.LocalDate.now() }
        val month = MutableStateFlow(YearMonth.now())
    val monthTxns = month.flatMapLatest { repo.monthTxns(it) }.keep(emptyList())
    /** The month that is happening now, for Plan. Reports can page `month` elsewhere without touching this. */
    /** Entries in the running budget month, which may not start on the 1st. */
    val thisMonthTxns = combine(allTxns, dayTick, settings) { l, _, st -> val p = Period.of(Dates.today(), st.budgetDay); l.filter { Dates.toDate(it.occurredAt) in p } }.keep(emptyList())

    /** Balance per account: opening plus income and transfers in, minus expenses and transfers out. */
    val balances = combine(accounts, allTxns) { a, t ->
        a.associate { acc ->
            acc.id to acc.openingMinor + t.filter { it.accountId == acc.id }.sumOf {
                when (it.kind) { "income", "transfer_in" -> it.amountMinor; "expense", "transfer_out" -> -it.amountMinor; else -> 0L }
            }
        }
    }.keep(emptyMap())

    // Read straight from the database, not the StateFlows above: those start out empty, which drew a full
    // pouch with no due slips for a moment at launch and then shrank it.
    private val dueRead = combine(repo.bills, repo.instalments, repo.debts, repo.recurring) { _, _, _, _ -> }
    val home: StateFlow<HomeState> = combine(combine(repo.allTxns, repo.everyAccount, dueRead) { l, a, _ -> l to a }, repo.budgets, settings, reviews, dayTick) { (txns, accts), bs, st, rv, _ ->
        val today = Dates.today(); val period = Period.of(today, st.budgetDay)
        val inMonth = com.aevonex.pursio.engine.inHome(txns, accts, st.currency, com.aevonex.pursio.engine.Rates.parse(st.rates)).filter { it.kind == "expense" && !isFixedCost(it) && Dates.toDate(it.occurredAt).let { d -> d in period } }
        val spent = inMonth.sumOf { it.amountMinor }
        val spentToday = inMonth.filter { Dates.toDate(it.occurredAt) == today }.sumOf { it.amountMinor }
        val budget = bs.firstOrNull { it.categoryId == null }?.limitMinor
        val plan = budget?.let { BudgetEngine.plan(it, spent, spentToday, period.dayOf(today), period.days) }
        val daily = (1..period.dayOf(today)).map { d -> inMonth.filter { period.dayOf(Dates.toDate(it.occurredAt)) == d }.sumOf { it.amountMinor } }
        HomeState(plan, plan?.dailyLimitMinor ?: 0, plan?.canSpendTodayMinor ?: 0, null, daily,
            txns.filter { it.kind != "transfer_in" || GoalStamps.isGoalTxn(it.id) || com.aevonex.pursio.engine.DebtRows.isDebtTxn(it.id) }.take(5), rv.size, st.currency, loaded = true)
    }.keep(HomeState(null, 0, 0, null, emptyList(), emptyList(), 0, "USD"))

    /** Applies the 20% rule and stores the snapshot, producing what the headline shows. */
    val homeShown: StateFlow<HomeState> = home.map { h ->
        val p = h.plan ?: return@map h
        val (shown, prev) = repo.ensureSnapshot(p)
        val spentToday = p.spentTodayMinor
        h.copy(shownLimitMinor = shown, canSpendMinor = (shown - spentToday).coerceAtLeast(0), previousLimitMinor = prev)
    }.keep(home.value)

    fun catName(id: String?) = categories.value.firstOrNull { it.id == id }?.name ?: "No tag"

    // ---- actions
    fun addExpense(accountId: String, minor: Long, merchant: String, categoryId: String?, note: String, kind: String = "expense", at: Long = System.currentTimeMillis()) =
        viewModelScope.launch { repo.addTxn(TxnE(accountId = accountId, kind = kind, amountMinor = minor, categoryId = categoryId, merchant = merchant, note = note, occurredAt = at)) }
    /** Both halves of a transfer change together, so the two account balances stay equal and opposite. */
    fun editTransfer(out: TxnE, minor: Long, note: String, at: Long) = viewModelScope.launch {
        repo.addTxn(out.copy(amountMinor = minor, note = note, occurredAt = at))
        allTxns.value.firstOrNull { it.id == out.id + "-in" }?.let { repo.addTxn(it.copy(amountMinor = minor, note = note, occurredAt = at)) }
    }
    fun saveTxn(t: TxnE) = viewModelScope.launch { repo.addTxn(t) }
    fun transfer(from: String, to: String, minor: Long, note: String, at: Long) = viewModelScope.launch { repo.transfer(from, to, minor, note, at) }
    fun findDuplicates(done: (List<List<TxnE>>) -> Unit) { viewModelScope.launch { done(repo.duplicateGroups()) } }
    fun mergeGroup(g: List<TxnE>, keepId: String, name: String?, done: (Int) -> Unit) { viewModelScope.launch { done(repo.mergeGroup(g, keepId, name)) } }
    fun mergeGroups(g: List<List<TxnE>>, done: (Int) -> Unit) { viewModelScope.launch { done(repo.mergeGroups(g)) } }
    fun deleteTxn(id: String) = viewModelScope.launch { repo.deleteTxn(id) }
    fun undoDelete(t: TxnE) = viewModelScope.launch { repo.restoreTxn(t) }
    fun setBudget(minor: Long) = viewModelScope.launch { repo.setOverallBudget(minor, budgets.value) }
    fun setCategoryBudget(cat: String, minor: Long) = viewModelScope.launch { repo.setCategoryBudget(cat, minor, budgets.value) }
    /** Saves the three-step budget: the month is the sum of its tags, and each tag gets that limit. */
    fun saveBudget(tags: List<Pair<String, Long>>) = viewModelScope.launch {
        val old = budgets.value
        val limits = tags.filter { it.second > 0 }.mapNotNull { (name, minor) -> tagId(name, "expense")?.let { it to minor } }.toMap()
        repo.setOverallBudget(limits.values.sum(), old)
        limits.forEach { (id, minor) -> repo.setCategoryBudget(id, minor, old) }
        old.mapNotNull { it.categoryId }.filter { it !in limits }.forEach { repo.setCategoryBudget(it, 0, old) }
    }
    fun saveGoal(g: GoalE) = viewModelScope.launch { repo.saveGoal(g) }
    fun saveInstalment(i: com.aevonex.pursio.data.InstalmentE) = viewModelScope.launch { repo.saveInstalment(i) }
    fun deleteInstalment(id: String) = viewModelScope.launch { repo.deleteInstalment(id) }
    /** Counts one more instalment as paid. An EMI also becomes an expense today, so the budget sees it; DPS and FDR are savings and are not spending. */
    fun payInstalment(i: com.aevonex.pursio.data.InstalmentE) = viewModelScope.launch {
        if (i.paid >= i.months) return@launch
        val txnId = "fix:" + newId()
        repo.saveInstalment(i.copy(paid = i.paid + 1, lastPaidMonth = Dates.ymKey(Dates.today())))
        if (i.kind == "emi") payFrom(i.accountId)?.let { repo.addTxn(TxnE(id = txnId, accountId = it.id, kind = "expense", amountMinor = i.amountMinor, categoryId = null, merchant = i.name, note = "Instalment ${i.paid + 1} of ${i.months}", occurredAt = System.currentTimeMillis(), source = "manual")) }
        offerUndo("${i.name} marked paid") { repo.unpayInstalment(i, txnId) }
    }
    fun deleteGoal(id: String) = viewModelScope.launch { repo.deleteGoal(id) }
    /** The goal that has just been reached, while its celebration is on screen. */
    val cheer = MutableStateFlow<GoalE?>(null)
    fun contribute(g: GoalE, minor: Long, accountId: String) = viewModelScope.launch {
        if (repo.contribute(g.id, minor, accountId)) {
            editSheet.value = null
            cheer.value = g.copy(savedMinor = g.savedMinor + minor)
        }
    }
    fun takeBack(g: GoalE, minor: Long, accountId: String) = viewModelScope.launch { repo.takeBack(g.id, minor, accountId) }
    fun finishGoal(id: String) = viewModelScope.launch { repo.finishGoal(id) }
    fun saveBill(b: BillE) = viewModelScope.launch { repo.saveBill(b) }
    fun deleteBill(id: String) = viewModelScope.launch { repo.deleteBill(id) }
    val billEvents = repo.billEvents.keep(emptyList())
    /** The last thing that can still be taken back, shown as a bar for a few seconds. */
    data class Undo(val message: String, val run: suspend () -> Unit)
    val undo = MutableStateFlow<Undo?>(null)
    fun offerUndo(message: String, run: suspend () -> Unit) { undo.value = Undo(message, run) }
    fun runUndo() { val u = undo.value ?: return; undo.value = null; viewModelScope.launch { u.run() } }
    fun skipBill(b: BillE) = viewModelScope.launch { repo.skipBill(b); offerUndo("${b.name} skipped this month") { repo.unpayBill(b, null) } }
    /** The account a bill or EMI is paid from: the one chosen when it was set up, or the first open account. */
    private fun payFrom(chosen: String?) = accounts.value.firstOrNull { it.id == chosen && !it.archived } ?: accounts.value.firstOrNull { !it.archived }
    fun payBill(b: BillE) = viewModelScope.launch {
        val from = payFrom(b.accountId) ?: return@launch
        val txnId = repo.payBill(b, from.id)
        offerUndo("${b.name} marked paid") { repo.unpayBill(b, txnId) }
    }
    fun saveDebt(d: DebtE, accountId: String? = null) = viewModelScope.launch { repo.saveDebt(d, accountId) }
    fun deleteDebt(id: String) = viewModelScope.launch { repo.deleteDebt(id) }
    fun saveAccount(a: AccountE) = viewModelScope.launch { repo.saveAccount(a) }
    /** The currency a message was written in, which may not be the app's. */
    fun reviewCurrency(r: ReviewItemE) = com.aevonex.pursio.engine.MessageParser.parse(r.rawText)?.currency ?: prefs.currency
    fun acceptReview(r: ReviewItemE, cat: String?) = viewModelScope.launch {
        val cur = reviewCurrency(r)
        val account = accounts.value.firstOrNull { it.currency == cur } ?: accounts.value.firstOrNull() ?: return@launch
        if (!repo.acceptReview(r, account, cur, cat)) actionError.value = "This payment is in $cur. Add a $cur account or a $cur rate in Net worth first."
    }

    /** The screen that owns this money row, when it belongs to a debt or a shared cost that still exists. */
    fun ownerRoute(txnId: String): String? {
        val debt = com.aevonex.pursio.engine.DebtRows.debtId(txnId)
        return when {
            debt != null -> "debt/$debt".takeIf { debts.value.any { it.id == debt } }
            txnId.startsWith("sp-") -> "split".takeIf { splitExpenses.value.any { txnId == "sp-" + it.id || txnId == "sp-" + it.id + "-o" } }
            txnId.startsWith("st-") -> "split".takeIf { settlements.value.any { txnId == "st-" + it.id } }
            else -> null
        }
    }

    /** [txns] with amounts in the home currency, for adding up. */
    fun totals(txns: List<TxnE>) = com.aevonex.pursio.engine.inHome(txns, everyAccount.value, prefs.currency, com.aevonex.pursio.engine.Rates.parse(prefs.rates))

    /** Which file picker [com.aevonex.pursio.ui.components.FileJobs] should open next. */
    val fileWanted = MutableStateFlow<String?>(null)
    val fileMsg = MutableStateFlow<String?>(null)
    val restoreBlob = MutableStateFlow<ByteArray?>(null)
    private var backupPassword: CharArray? = null
    fun askBackup(password: CharArray) { backupPassword = password; fileWanted.value = "backup" }
    private fun fileJob(failed: String, job: suspend (android.content.ContentResolver) -> Unit) = viewModelScope.launch {
        try { job(getApplication<Application>().contentResolver) } catch (e: Exception) { fileMsg.value = failed }
    }
    fun writeCsv(uri: android.net.Uri) = fileJob("Could not write that file.") { cr ->
        cr.openOutputStream(uri)!!.use { it.write(csv().toByteArray()) }; fileMsg.value = "Exported"
    }
    fun readCsv(uri: android.net.Uri) = fileJob("Could not read that file.") { cr ->
        val text = cr.openInputStream(uri)!!.bufferedReader().use { it.readText() }
        val n = importCsv(text)
        fileMsg.value = if (n == 0) "Nothing new to import" else if (n == 1) "Imported 1 entry" else "Imported $n entries"
    }
    fun writeBackup(uri: android.net.Uri?) {
        val password = backupPassword; backupPassword = null
        if (uri == null || password == null) return
        fileJob("Could not write the backup.") { cr ->
            val bytes = backup(password); cr.openOutputStream(uri)!!.use { it.write(bytes) }; fileMsg.value = "Backup saved"
        }
    }
    fun pickedRestore(uri: android.net.Uri) = fileJob("Could not read that file.") { cr -> restoreBlob.value = cr.openInputStream(uri)!!.use { it.readBytes() } }
    fun dismissReview(id: String) = viewModelScope.launch { repo.dismissReview(id) }
    fun finishOnboarding(cur: String, acct: String, opening: Long, budget: Long) =
        viewModelScope.launch { repo.completeOnboarding(cur, acct, opening, budget); refreshSettings() }
    fun wipe() = viewModelScope.launch { repo.wipeAll(); secrets.putApiKey(""); prefs.aiMode = "none"; com.aevonex.pursio.ui.components.AvatarStore.remove(getApplication()); prefs.avatarVersion = 0L; refreshSettings() }
    suspend fun backup(pw: CharArray): ByteArray = repo.exportBackup(pw)
    suspend fun restore(blob: ByteArray, pw: CharArray): Boolean = repo.importBackup(blob, pw).also { if (it) refreshSettings() }
    suspend fun csv(): String = repo.exportCsv(allTxns.value, categories.value.associateBy { it.id }, everyAccount.value.associateBy { it.id })
    suspend fun importCsv(text: String): Int = accounts.value.firstOrNull()?.let { repo.importCsv(text, it.id, categories.value) } ?: 0

    init { viewModelScope.launch { repo.seedDefaults(); repo.purgeOldReviews(); repo.runRecurring() } }

    fun fmt(minor: Long, signed: Boolean = false) = Money.format(minor, settings.value.currency, signed)
}
