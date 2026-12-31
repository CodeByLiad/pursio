package com.aevonex.pursio.data

import android.content.Context
import androidx.room.Room
import androidx.room.withTransaction
import com.aevonex.pursio.core.Dates
import com.aevonex.pursio.engine.BudgetEngine
import com.aevonex.pursio.engine.GoalStamps
import com.aevonex.pursio.engine.Plan
import kotlinx.coroutines.flow.Flow
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import java.time.LocalDate
import java.time.YearMonth
import kotlin.random.Random

private val MIGRATION_1_2 = object : androidx.room.migration.Migration(1, 2) {
    override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS `RecurringE` (`id` TEXT NOT NULL, `accountId` TEXT NOT NULL, `kind` TEXT NOT NULL, `amountMinor` INTEGER NOT NULL, `categoryId` TEXT, `merchant` TEXT NOT NULL, `dayOfMonth` INTEGER NOT NULL, `lastRunKey` INTEGER NOT NULL, PRIMARY KEY(`id`))")
    }
}

private val MIGRATION_2_3 = object : androidx.room.migration.Migration(2, 3) {
    override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS `GroupE` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, PRIMARY KEY(`id`))")
        db.execSQL("CREATE TABLE IF NOT EXISTS `MemberE` (`id` TEXT NOT NULL, `groupId` TEXT NOT NULL, `name` TEXT NOT NULL, `isMe` INTEGER NOT NULL, PRIMARY KEY(`id`))")
        db.execSQL("CREATE TABLE IF NOT EXISTS `SplitExpenseE` (`id` TEXT NOT NULL, `groupId` TEXT NOT NULL, `title` TEXT NOT NULL, `totalMinor` INTEGER NOT NULL, `paidBy` TEXT NOT NULL, `occurredAt` INTEGER NOT NULL, `categoryId` TEXT, PRIMARY KEY(`id`))")
        db.execSQL("CREATE TABLE IF NOT EXISTS `SplitShareE` (`id` TEXT NOT NULL, `expenseId` TEXT NOT NULL, `memberId` TEXT NOT NULL, `shareMinor` INTEGER NOT NULL, PRIMARY KEY(`id`))")
        db.execSQL("CREATE TABLE IF NOT EXISTS `SettlementE` (`id` TEXT NOT NULL, `groupId` TEXT NOT NULL, `fromId` TEXT NOT NULL, `toId` TEXT NOT NULL, `amountMinor` INTEGER NOT NULL, `occurredAt` INTEGER NOT NULL, PRIMARY KEY(`id`))")
    }
}

private val MIGRATION_3_4 = object : androidx.room.migration.Migration(3, 4) {
    override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS `DebtPaymentE` (`id` TEXT NOT NULL, `debtId` TEXT NOT NULL, `amountMinor` INTEGER NOT NULL, `occurredAt` INTEGER NOT NULL, PRIMARY KEY(`id`))")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_DebtPaymentE_debtId` ON `DebtPaymentE` (`debtId`)")
        db.execSQL("CREATE TABLE IF NOT EXISTS `ChatE` (`id` TEXT NOT NULL, `title` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))")
        db.execSQL("CREATE TABLE IF NOT EXISTS `ChatMsgE` (`id` TEXT NOT NULL, `chatId` TEXT NOT NULL, `fromUser` INTEGER NOT NULL, `text` TEXT NOT NULL, `at` INTEGER NOT NULL, PRIMARY KEY(`id`))")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_ChatMsgE_chatId` ON `ChatMsgE` (`chatId`)")
    }
}

private val MIGRATION_4_5 = object : androidx.room.migration.Migration(4, 5) {
    override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS `InstalmentE` (`id` TEXT NOT NULL, `kind` TEXT NOT NULL, `name` TEXT NOT NULL, `amountMinor` INTEGER NOT NULL, `months` INTEGER NOT NULL, `paid` INTEGER NOT NULL, `dayOfMonth` INTEGER NOT NULL, `rateBp` INTEGER NOT NULL, `startAt` INTEGER NOT NULL, PRIMARY KEY(`id`))")
    }
}

private val MIGRATION_5_6 = object : androidx.room.migration.Migration(5, 6) {
    override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS `BillEventE` (`id` TEXT NOT NULL, `billId` TEXT NOT NULL, `monthKey` INTEGER NOT NULL, `status` TEXT NOT NULL, `amountMinor` INTEGER NOT NULL, `at` INTEGER NOT NULL, PRIMARY KEY(`id`))")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_BillEventE_billId` ON `BillEventE` (`billId`)")
        // Bills paid before this version already wrote a transaction noted "Bill" under the bill's name: rebuild the history from those.
        db.execSQL("INSERT INTO BillEventE (id, billId, monthKey, status, amountMinor, at) SELECT lower(hex(randomblob(8))), b.id, CAST(strftime('%Y%m', t.occurredAt / 1000, 'unixepoch', 'localtime') AS INTEGER), 'paid', t.amountMinor, t.occurredAt FROM TxnE t JOIN BillE b ON b.name = t.merchant WHERE t.note = 'Bill'")
    }
}

private val MIGRATION_8_9 = object : androidx.room.migration.Migration(8, 9) {
    override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `RecurringE` ADD COLUMN `askFirst` INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE `RecurringE` ADD COLUMN `endsOn` INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE `RecurringE` ADD COLUMN `snoozeDay` INTEGER NOT NULL DEFAULT 0")
        db.execSQL("UPDATE `RecurringE` SET `askFirst` = 1 WHERE `kind` = 'income'")
    }
}

private val MIGRATION_7_8 = object : androidx.room.migration.Migration(7, 8) {
    override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `BillE` ADD COLUMN `accountId` TEXT")
        db.execSQL("ALTER TABLE `InstalmentE` ADD COLUMN `accountId` TEXT")
    }
}

private val MIGRATION_6_7 = object : androidx.room.migration.Migration(6, 7) {
    override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `BillE` ADD COLUMN `onceMonth` INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE `InstalmentE` ADD COLUMN `lastPaidMonth` INTEGER NOT NULL DEFAULT 0")
    }
}

/** Alerts for the same payment that arrive within this long of each other are treated as one. */
internal const val DUP_WINDOW = 20 * 60_000L

class Repository(ctx: Context, val prefs: Prefs) {
    val db: PursioDb
    val dao: PursioDao

    init {
        System.loadLibrary("sqlcipher")
        val factory = SupportOpenHelperFactory(Keys.databaseKey(ctx))
        db = Room.databaseBuilder(ctx, PursioDb::class.java, "pursio.db").openHelperFactory(factory).addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9).build()
        dao = db.dao()
    }

    val accounts get() = dao.accounts()
    val categories get() = dao.categories()
    val allTxns get() = dao.allTxns()
    fun monthTxns(ym: YearMonth): Flow<List<TxnE>> = dao.txnsBetween(Dates.startOfMonth(ym), Dates.endOfMonth(ym))
    val budgets get() = dao.budgets()
    val goals get() = dao.goals()
    val bills get() = dao.bills()
    val debts get() = dao.debts()
    val reviews get() = dao.reviews()
    val lastSnapshot get() = dao.lastSnapshot()

    // ---- writes
    suspend fun addTxn(t: TxnE) = dao.put(t)
    suspend fun deleteTxn(id: String) = db.withTransaction {
        // Removing money set aside for a goal also takes it off that goal.
        GoalStamps.goalId(id)?.let { g -> dao.txnsWithId(id).firstOrNull()?.let { adjustGoal(g, -GoalStamps.moved(listOf(it))) } }
        dao.deleteTxn(id); dao.deleteTxn(id + "-in")
    }
    /** Puts back a deleted entry (Undo). */
    suspend fun restoreTxn(t: TxnE) = db.withTransaction {
        dao.put(t)
        GoalStamps.goalId(t.id)?.let { adjustGoal(it, GoalStamps.moved(listOf(t))) }
        Unit
    }
    private suspend fun adjustGoal(id: String, by: Long) { dao.goal(id)?.let { dao.put(it.copy(savedMinor = (it.savedMinor + by).coerceAtLeast(0))) } }
    /** A transfer is two linked rows so each account balance stays right; neither counts as spending. */
    suspend fun transfer(from: String, to: String, minor: Long, note: String, at: Long) {
        val id = newId()
        dao.put(TxnE(id = id, accountId = from, kind = "transfer_out", amountMinor = minor, categoryId = null, merchant = "Transfer", note = note, occurredAt = at))
        dao.put(TxnE(id = id + "-in", accountId = to, kind = "transfer_in", amountMinor = minor, categoryId = null, merchant = "Transfer", note = note, occurredAt = at))
    }
    val recurring get() = dao.recurring()
    suspend fun saveRecurring(r: RecurringE) = dao.put(r)
    suspend fun deleteRecurring(id: String) = dao.deleteRecurring(id)

    /**
     * Creates this month's (and any missed earlier months') repeating transactions that are due.
     * Ids are deterministic, so running twice never doubles anything.
     */
    /** The oldest unanswered pay day of an "ask me first" item, or null when nothing is waiting today. */
    fun dueDate(r: RecurringE, today: LocalDate): LocalDate? {
        if (!r.askFirst || r.snoozeDay >= today.toEpochDay()) return null
        val ym = if (r.lastRunKey == 0) java.time.YearMonth.from(today) else java.time.YearMonth.of(r.lastRunKey / 100, r.lastRunKey % 100).plusMonths(1)
        val due = ym.atDay(minOf(r.dayOfMonth, ym.lengthOfMonth()))
        if (due.isAfter(today)) return null
        if (r.endsOn > 0 && due.toEpochDay() > r.endsOn) return null
        return due
    }

    /** "Yes, it arrived": adds the money (the amount and day may differ this month) and moves on to the next month. */
    suspend fun confirmRecurring(r: RecurringE, due: LocalDate, amountMinor: Long, accountId: String, on: LocalDate) {
        val id = r.id + "-" + Dates.ymKey(due)
        if (dao.txnExists(id) == 0) dao.put(TxnE(id = id, accountId = accountId, kind = r.kind, amountMinor = amountMinor, categoryId = r.categoryId,
            merchant = r.merchant, note = "Repeats monthly", occurredAt = Dates.startOfDay(on) + 12 * 3_600_000L, source = "recurring"))
        dao.put(r.copy(lastRunKey = Dates.ymKey(due), snoozeDay = 0))
    }
    /** "Skip this month": nothing is added, the item stays. */
    suspend fun skipRecurring(r: RecurringE, due: LocalDate) = dao.put(r.copy(lastRunKey = Dates.ymKey(due), snoozeDay = 0))
    /** "Not yet": hides the card for today only. */
    suspend fun snoozeRecurring(r: RecurringE, today: LocalDate) = dao.put(r.copy(snoozeDay = today.toEpochDay()))

    suspend fun runRecurring(today: LocalDate = Dates.today()): Int {
        var made = 0
        for (r in dao.recurringNow()) {
            if (r.askFirst) continue // these wait for the user's answer on Home
            var ym = if (r.lastRunKey == 0) java.time.YearMonth.from(today) else java.time.YearMonth.of(r.lastRunKey / 100, r.lastRunKey % 100).plusMonths(1)
            val now = java.time.YearMonth.from(today)
            var last = r.lastRunKey
            var guard = 0
            while (!ym.isAfter(now) && guard++ < 24) {
                val day = minOf(r.dayOfMonth, ym.lengthOfMonth())
                val due = ym.atDay(day)
                if (due.isAfter(today)) break
                if (r.endsOn > 0 && due.toEpochDay() > r.endsOn) break
                val id = r.id + "-" + ym.year * 100 + ym.monthValue
                if (dao.txnExists(id) == 0) {
                    dao.put(TxnE(id = id, accountId = r.accountId, kind = r.kind, amountMinor = r.amountMinor, categoryId = r.categoryId,
                        merchant = r.merchant, note = "Repeats monthly", occurredAt = Dates.startOfDay(due) + 12 * 3_600_000L, source = "recurring"))
                    made++
                }
                last = ym.year * 100 + ym.monthValue
                ym = ym.plusMonths(1)
            }
            if (last != r.lastRunKey) dao.put(r.copy(lastRunKey = last))
        }
        return made
    }

    /** Bills due within [ahead] days, or overdue, that are not paid this month. */
    suspend fun billsNeedingReminder(today: LocalDate = Dates.today(), ahead: Int = 2): List<BillE> {
        val key = Dates.ymKey(today)
        return dao.billsNow().filter { it.dueIn(key) && (it.onceMonth in 1 until key || it.dueDay - today.dayOfMonth <= ahead.coerceIn(0, 30)) }
    }

    val instalments get() = dao.instalments()
    suspend fun saveInstalment(i: InstalmentE) = dao.put(i)
    suspend fun deleteInstalment(id: String) = dao.deleteInstalment(id)

    val groups get() = dao.groups()
    val members get() = dao.members()
    val splitExpenses get() = dao.splitExpenses()
    val splitShares get() = dao.splitShares()
    val settlements get() = dao.settlements()

    suspend fun addGroup(name: String, others: List<String>): String {
        val g = GroupE(name = name.trim())
        dao.put(g)
        dao.put(MemberE(groupId = g.id, name = "Me", isMe = true))
        others.map { it.trim() }.filter { it.isNotEmpty() }.distinct().forEach { dao.put(MemberE(groupId = g.id, name = it)) }
        return g.id
    }
    suspend fun addMember(groupId: String, name: String) = dao.put(MemberE(groupId = groupId, name = name.trim()))

    /**
     * Only your own share counts as your spending. If you paid, the part you covered for others is moved out
     * as a non-spending "paid for others" entry; it comes back as a transfer when they pay you.
     */
    suspend fun addSplitExpense(groupId: String, title: String, total: Long, paidBy: String, shares: Map<String, Long>,
                                categoryId: String?, accountId: String?, at: Long, meId: String?) {
        val e = SplitExpenseE(groupId = groupId, title = title, totalMinor = total, paidBy = paidBy, occurredAt = at, categoryId = categoryId)
        dao.put(e)
        shares.forEach { (m, amt) -> dao.put(SplitShareE(expenseId = e.id, memberId = m, shareMinor = amt)) }
        if (accountId == null || meId == null) return
        val mine = shares[meId] ?: 0L
        if (mine > 0) dao.put(TxnE(id = "sp-" + e.id, accountId = accountId, kind = "expense", amountMinor = mine, categoryId = categoryId,
            merchant = title, note = "Your share of a split", occurredAt = at, source = "split"))
        if (paidBy == meId && total - mine > 0) dao.put(TxnE(id = "sp-" + e.id + "-o", accountId = accountId, kind = "transfer_out", amountMinor = total - mine,
            categoryId = null, merchant = "Paid for others: $title", occurredAt = at, source = "split"))
    }
    suspend fun deleteSplitExpense(id: String) {
        dao.deleteSharesOf(id); dao.deleteSplitExpense(id); dao.deleteTxn("sp-$id"); dao.deleteTxn("sp-$id-o")
    }
    suspend fun settle(groupId: String, from: String, to: String, amount: Long, accountId: String?, meId: String?, at: Long) {
        val s = SettlementE(groupId = groupId, fromId = from, toId = to, amountMinor = amount, occurredAt = at)
        dao.put(s)
        // Money arriving to you is real cash. Money you pay out was already counted when the expense was added.
        if (to == meId && accountId != null) dao.put(TxnE(id = "st-" + s.id, accountId = accountId, kind = "transfer_in", amountMinor = amount,
            categoryId = null, merchant = "Settle up", occurredAt = at, source = "split"))
    }
    suspend fun deleteSettlement(id: String) { dao.deleteSettlement(id); dao.deleteTxn("st-$id") }
    suspend fun deleteGroup(id: String) {
        dao.expensesOf(id).forEach { deleteSplitExpense(it.id) }
        dao.settlementsOf(id).forEach { deleteSettlement(it.id) }
        dao.deleteMembersOf(id); dao.deleteGroup(id)
    }

    suspend fun exportBackup(password: CharArray): ByteArray {
        val root = org.json.JSONObject().put("app", "pursio").put("schema", 4).put("currency", prefs.currency)
        for (c in BackupJson.classes) {
            val rows: List<Any> = when (c) {
        AccountE::class.java -> dao.allAccountE()
        CategoryE::class.java -> dao.allCategoryE()
        TxnE::class.java -> dao.allTxnE()
        BudgetE::class.java -> dao.allBudgetE()
        GoalE::class.java -> dao.allGoalE()
        BillE::class.java -> dao.allBillE()
        BillEventE::class.java -> dao.allBillEventE()
        DebtE::class.java -> dao.allDebtE()
        InstalmentE::class.java -> dao.allInstalmentE()
        RecurringE::class.java -> dao.allRecurringE()
        GroupE::class.java -> dao.allGroupE()
        MemberE::class.java -> dao.allMemberE()
        SplitExpenseE::class.java -> dao.allSplitExpenseE()
        SplitShareE::class.java -> dao.allSplitShareE()
        SettlementE::class.java -> dao.allSettlementE()
        DebtPaymentE::class.java -> dao.allDebtPaymentE()
        ChatE::class.java -> dao.allChatE()
        ChatMsgE::class.java -> dao.allChatMsgE()
                else -> emptyList()
            }
            root.put(c.simpleName, BackupJson.toJson(rows, c))
        }
        return BackupCrypto.seal(root.toString().toByteArray(), password)
    }

    /** Replaces everything on the phone with the backup. Returns false (and changes nothing) if the password or file is wrong. */
    suspend fun importBackup(blob: ByteArray, password: CharArray): Boolean {
        val plain = BackupCrypto.open(blob, password) ?: run { return false }
        val root = try { org.json.JSONObject(String(plain)) } catch (e: Exception) { return false }
        if (root.optString("app") != "pursio") return false
        val parsed = try { BackupJson.classes.map { c -> BackupJson.fromJson(root.optJSONArray(c.simpleName) ?: org.json.JSONArray(), c) } } catch (e: Exception) { return false }
        db.withTransaction {
        wipeAll()
        parsed.flatten().forEach { r ->
            when (r) {
            is AccountE -> dao.put(r)
            is CategoryE -> dao.put(r)
            is TxnE -> dao.put(r)
            is BudgetE -> dao.put(r)
            is GoalE -> dao.put(r)
            is BillE -> dao.put(r)
            is BillEventE -> dao.put(r)
            is DebtE -> dao.put(r)
            is InstalmentE -> dao.put(r)
            is RecurringE -> dao.put(r)
            is GroupE -> dao.put(r)
            is MemberE -> dao.put(r)
            is SplitExpenseE -> dao.put(r)
            is SplitShareE -> dao.put(r)
            is SettlementE -> dao.put(r)
            is DebtPaymentE -> dao.put(r)
            is ChatE -> dao.put(r)
            is ChatMsgE -> dao.put(r)
            }
        }
        }
        prefs.currency = root.optString("currency", prefs.currency)
        prefs.onboarded = true; prefs.demoData = false
        return true
    }

    suspend fun saveAccount(a: AccountE) = dao.put(a)
    suspend fun saveGoal(g: GoalE) = dao.put(g)
    /** Deleting a goal gives back whatever accounts paid into it. */
    suspend fun deleteGoal(id: String) = db.withTransaction {
        dao.txnsWithId(GoalStamps.prefix(id)).forEach { dao.deleteTxn(it.id) }
        dao.deleteGoal(id)
    }
    /** "I bought it": the goal is closed and the money stays gone from the accounts. */
    suspend fun finishGoal(id: String) = dao.deleteGoal(id)
    suspend fun saveBill(b: BillE) = dao.put(b)
    suspend fun deleteBill(id: String) { dao.deleteBillEventsOf(id); dao.deleteBill(id) }
    suspend fun saveDebt(d: DebtE) = dao.put(d)
    suspend fun deleteDebt(id: String) { dao.deletePaymentsOf(id); dao.deleteDebt(id) }
    val debtPayments get() = dao.debtPayments()
    val chats get() = dao.chats()
    val chatMsgs get() = dao.chatMsgs()
    /** Adds a payment; the debt is marked settled when nothing is left, and reopened if a payment is removed. */
    suspend fun payDebt(d: DebtE, amountMinor: Long, paidSoFar: Long, at: Long = System.currentTimeMillis()) {
        dao.put(DebtPaymentE(debtId = d.id, amountMinor = amountMinor, occurredAt = at))
        if (paidSoFar + amountMinor >= d.amountMinor) dao.put(d.copy(settled = true))
    }
    suspend fun removeDebtPayment(d: DebtE, paymentId: String) { dao.deleteDebtPayment(paymentId); if (d.settled) dao.put(d.copy(settled = false)) }
    suspend fun deleteCategory(id: String) {
        dao.clearCategoryOnTxns(id); dao.clearCategoryOnBills(id); dao.clearCategoryOnRecurring(id); dao.deleteBudgetFor(id); dao.deleteCategory(id)
    }
    suspend fun archiveAccount(id: String) = dao.archiveAccount(id)
    suspend fun newChat(title: String): ChatE { val c = ChatE(title = title, createdAt = System.currentTimeMillis(), updatedAt = System.currentTimeMillis()); dao.put(c); return c }
    suspend fun addChatMsg(chat: ChatE, fromUser: Boolean, text: String) {
        val now = System.currentTimeMillis()
        dao.put(ChatMsgE(chatId = chat.id, fromUser = fromUser, text = text, at = now)); dao.put(chat.copy(updatedAt = now))
    }
    suspend fun renameChat(c: ChatE, title: String) = dao.put(c.copy(title = title))
    suspend fun updateChatMsg(m: ChatMsgE) = dao.put(m)
    suspend fun deleteChat(id: String) { dao.deleteMsgsOf(id); dao.deleteChat(id) }
    suspend fun saveCategory(c: CategoryE) = dao.put(c)

    suspend fun setOverallBudget(limitMinor: Long, existing: List<BudgetE>) {
        val id = existing.firstOrNull { it.categoryId == null }?.id ?: newId()
        dao.put(BudgetE(id, null, limitMinor))
    }
    suspend fun setCategoryBudget(categoryId: String, limitMinor: Long, existing: List<BudgetE>) {
        if (limitMinor <= 0) { dao.deleteBudgetFor(categoryId); return }
        val id = existing.firstOrNull { it.categoryId == categoryId }?.id ?: newId()
        dao.put(BudgetE(id, categoryId, limitMinor))
    }

    /** Sets money aside from an account. Returns true when this is the addition that reaches the target. */
    suspend fun contribute(goalId: String, amountMinor: Long, accountId: String, at: Long = System.currentTimeMillis()): Boolean = db.withTransaction {
        val g = dao.goal(goalId) ?: return@withTransaction false
        dao.put(TxnE(id = GoalStamps.newTxnId(g.id), accountId = accountId, kind = "transfer_out", amountMinor = amountMinor, categoryId = null, merchant = "Saved for ${g.name}", occurredAt = at))
        dao.put(g.copy(savedMinor = g.savedMinor + amountMinor))
        GoalStamps.reaches(g.savedMinor, g.savedMinor + amountMinor, g.targetMinor)
    }
    /**
     * Takes money back out of a goal. Only what accounts really paid in is credited to the account: amounts
     * recorded before goals used accounts never left one, so they only come off the goal.
     */
    suspend fun takeBack(goalId: String, amountMinor: Long, accountId: String, at: Long = System.currentTimeMillis()) = db.withTransaction {
        val g = dao.goal(goalId) ?: return@withTransaction
        val take = amountMinor.coerceAtMost(g.savedMinor)
        val credit = take.coerceAtMost(GoalStamps.moved(dao.txnsWithId(GoalStamps.prefix(g.id))).coerceAtLeast(0))
        if (credit > 0) dao.put(TxnE(id = GoalStamps.newTxnId(g.id), accountId = accountId, kind = "transfer_in", amountMinor = credit, categoryId = null, merchant = "Taken back from ${g.name}", occurredAt = at))
        dao.put(g.copy(savedMinor = g.savedMinor - take))
    }

    suspend fun payBill(b: BillE, accountId: String, now: LocalDate = Dates.today()) {
        dao.put(TxnE(id = "fix:" + newId(), accountId = accountId, kind = "expense", amountMinor = b.amountMinor, categoryId = b.categoryId,
            merchant = b.name, note = "Bill", occurredAt = System.currentTimeMillis(), source = "manual"))
        dao.put(b.copy(lastPaidMonth = Dates.ymKey(now)))
        dao.put(BillEventE(billId = b.id, monthKey = Dates.ymKey(now), status = "paid", amountMinor = b.amountMinor, at = System.currentTimeMillis()))
    }

    /** Leaves this month's bill unpaid on purpose: it stops showing as due, and the history says skipped. */
    suspend fun skipBill(b: BillE, now: LocalDate = Dates.today()) {
        val key = Dates.ymKey(now)
        dao.put(b.copy(lastPaidMonth = key))
        dao.put(BillEventE(billId = b.id, monthKey = key, status = "skipped", amountMinor = b.amountMinor, at = System.currentTimeMillis()))
    }

    val billEvents get() = dao.billEvents()

    suspend fun acceptReview(r: ReviewItemE, accountId: String, categoryId: String?) {
        // A negative review amount is money coming in.
        val income = r.amountMinor < 0
        dao.put(TxnE(accountId = accountId, kind = if (income) "income" else "expense", amountMinor = kotlin.math.abs(r.amountMinor),
            categoryId = categoryId ?: if (income) "c-oinc" else null, merchant = r.merchant, occurredAt = r.receivedAt, source = r.source))
        dao.deleteReview(r.id)
    }
    /** Groups of captured payments that look like one payment seen several times (same direction and amount, close in time). */
    suspend fun duplicateGroups(window: Long = 4 * 3_600_000L): List<List<TxnE>> {
        val auto = dao.allTxnE().filter { it.source in setOf("sms", "notification", "email") && (it.kind == "expense" || it.kind == "income") }.sortedBy { it.occurredAt }
        val out = ArrayList<List<TxnE>>()
        auto.groupBy { it.kind to it.amountMinor }.values.forEach { same ->
            var cluster = ArrayList<TxnE>()
            fun flush() { if (cluster.size > 1) out += cluster; cluster = ArrayList() }
            same.forEach { t -> if (cluster.isNotEmpty() && t.occurredAt - cluster.last().occurredAt > window) flush(); cluster.add(t) }
            flush()
        }
        return out.sortedByDescending { it.last().occurredAt }
    }
    /** Removes every entry of [group] except [keepId]. When [name] is given the kept entry takes that merchant name. */
    suspend fun mergeGroup(group: List<TxnE>, keepId: String, name: String? = null): Int {
        var n = 0
        group.filter { it.id != keepId }.forEach { dao.deleteTxn(it.id); n++ }
        if (name != null) group.firstOrNull { it.id == keepId }?.let { dao.put(it.copy(merchant = name)) }
        return n
    }
    /** Keeps one entry per group (the one with a merchant name, else the earliest) and removes the rest. Returns how many were removed. */
    suspend fun mergeGroups(groups: List<List<TxnE>>): Int {
        var n = 0
        groups.forEach { g ->
            val generic = Regex("payment|successful|transaction|received|debited|credited|alert", RegexOption.IGNORE_CASE)
            val keep = g.firstOrNull { !it.merchant.equals("Unknown", true) && !generic.containsMatchIn(it.merchant) }
                ?: g.firstOrNull { !it.merchant.equals("Unknown", true) } ?: g.first()
            g.filter { it.id != keep.id }.forEach { dao.deleteTxn(it.id); n++ }
        }
        return n
    }
    enum class Captured { ADDED, REVIEW, DUPLICATE, IGNORED }

    /**
     * Turns a payment alert into a transaction or a review item. Nothing is guessed silently:
     * only a confident match in the app's own currency is added directly, and only if the user allows it.
     */
    suspend fun capture(text: String, source: String, now: Long = System.currentTimeMillis()): Captured {
        if (com.aevonex.pursio.capture.Blocklist.blockedText(text)) return Captured.IGNORED
        val p = com.aevonex.pursio.engine.MessageParser.parse(text) ?: return Captured.IGNORED
        if (!prefs.onboarded) return Captured.IGNORED
        val signed = if (p.credit) -p.amountMinor else p.amountMinor
        val window = now - DUP_WINDOW
        val merchant = p.merchant.ifBlank { "Unknown" }
        // One payment often arrives several times: the SMS, the same SMS in Truecaller or Messages, and an email alert.
        // Same direction, same amount, close in time means the same payment, whatever the wording or the merchant.
        val kind = if (p.credit) "income" else "expense"
        val twin = dao.txnsSince(window).firstOrNull { it.kind == kind && it.amountMinor == p.amountMinor && kotlin.math.abs(it.occurredAt - now) <= DUP_WINDOW }
        if (twin != null) {
            if (twin.source != "manual" && twin.merchant.equals("Unknown", true) && merchant != "Unknown") dao.put(twin.copy(merchant = merchant))
            return Captured.DUPLICATE
        }
        if (dao.reviewsSince(window).any { it.amountMinor == signed }) return Captured.DUPLICATE
        val account = dao.accountsNow().let { l -> l.firstOrNull { it.currency == (p.currency ?: prefs.currency) } ?: l.firstOrNull() }
        val sameCurrency = p.currency == null || p.currency == prefs.currency
        if (prefs.autoAdd && account != null && sameCurrency && p.confidence >= com.aevonex.pursio.engine.MessageParser.CONFIDENT) {
            val cat = if (p.credit) "c-oinc" else dao.lastCategoryFor(merchant) ?: com.aevonex.pursio.engine.MessageParser.guessCategory(merchant)
            dao.put(TxnE(accountId = account.id, kind = if (p.credit) "income" else "expense", amountMinor = p.amountMinor,
                categoryId = cat, merchant = merchant, occurredAt = now, source = source))
            return Captured.ADDED
        }
        dao.put(ReviewItemE(rawText = text.take(400), receivedAt = now, amountMinor = signed, merchant = merchant, source = source))
        return Captured.REVIEW
    }
    suspend fun dismissReview(id: String) = dao.deleteReview(id)
    suspend fun purgeOldReviews(days: Int = 7) = dao.purgeReviews(System.currentTimeMillis() - days * 86_400_000L)

    /**
     * Stores today's limit. After the first plan is approved and auto-adjust is on, the limit
     * is kept within 20% of the previous day's limit (rules enforce, AI only proposes).
     * Returns the previous day's limit for the "Limit lowered from" note, or null.
     */
    suspend fun ensureSnapshot(plan: Plan): Pair<Long, Long?> {
        val key = Dates.ymKey(Dates.today()) * 100 + Dates.today().dayOfMonth
        val prev = dao.snapshotBefore(key)
        val raw = plan.dailyLimitMinor
        val shown = if (prefs.autoAdjust && prefs.planApproved && prev != null && prev.dateKey / 100 == key / 100) BudgetEngine.clampChange(prev.limitMinor, raw) else raw
        val reason = if (plan.overPace)
            "Spending is ahead of your pace, so the days left are lower."
        else "You are on or under your pace."
        dao.put(LimitSnapshotE("snap-$key", key, shown, reason))
        return shown to prev?.limitMinor
    }

    // ---- first run
    suspend fun seedDefaults() {
        if (dao.categoryCount() == 0) {
            listOf(
                CategoryE("c-food", "Food", "expense", 20, "food"), CategoryE("c-groc", "Groceries", "expense", 140, "cart"),
                CategoryE("c-trans", "Transport", "expense", 270, "bus"), CategoryE("c-bills", "Bills", "expense", 200, "bill"),
                CategoryE("c-shop", "Shopping", "expense", 320, "bag"), CategoryE("c-health", "Health", "expense", 350, "health"),
                CategoryE("c-fun", "Fun", "expense", 50, "fun"), CategoryE("c-edu", "Education", "expense", 230, "edu"),
                CategoryE("c-other", "Other", "expense", 0, "other"),
                CategoryE("c-salary", "Salary", "income", 150, "cash"), CategoryE("c-allow", "Allowance", "income", 170, "cash"),
                CategoryE("c-oinc", "Other income", "income", 100, "cash"),
            ).forEach { dao.put(it) }
        }
    }

    suspend fun completeOnboarding(currency: String, accountName: String, openingMinor: Long, monthlyBudgetMinor: Long, demo: Boolean) {
        prefs.currency = currency
        seedDefaults()
        if (dao.accountCount() == 0) dao.put(AccountE("a-main", accountName.ifBlank { "Cash" }, "cash", currency, openingMinor))
        if (monthlyBudgetMinor > 0) dao.put(BudgetE("b-all", null, monthlyBudgetMinor))
        if (demo) loadDemo(currency)
        prefs.demoData = demo
        prefs.onboarded = true
    }

    /** Deterministic sample month so the app can be explored. Removed by [wipeAll] or "Remove sample data". */
    suspend fun loadDemo(currency: String) {
        seedDefaults()
        if (dao.accountCount() == 0) dao.put(AccountE("a-main", "Cash", "cash", currency, 50_000))
        dao.put(AccountE("a-bank", "Bank", "bank", currency, 120_000))
        dao.put(BudgetE("b-all", null, 55_500))
        dao.put(BudgetE("b-food", "c-food", 12_000))
        dao.put(BudgetE("b-groc", "c-groc", 15_000))
        dao.put(BudgetE("b-trans", "c-trans", 8_000))
        val today = Dates.today()
        val rnd = Random(42)
        val shops = listOf("Corner Cafe" to "c-food", "Metro" to "c-trans", "Market" to "c-groc", "Campus Canteen" to "c-food",
            "Bookshop" to "c-edu", "Pharmacy" to "c-health", "Cinema" to "c-fun", "Bus pass" to "c-trans")
        for (d in 1..today.dayOfMonth) {
            val date = today.withDayOfMonth(d)
            repeat(if (d % 3 == 0) 2 else 1) {
                val (m, c) = shops[rnd.nextInt(shops.size)]
                val amt = (300 + rnd.nextInt(2400)).toLong()
                dao.put(TxnE(id = "demo-$d-$it", accountId = "a-bank", kind = "expense", amountMinor = amt, categoryId = c,
                    merchant = m, occurredAt = Dates.startOfDay(date) + 43_200_000L + it * 3_600_000L, source = if (it == 0) "notification" else "manual"))
            }
        }
        dao.put(TxnE("demo-salary", "a-bank", "income", 90_000, "c-allow", "Monthly allowance",
            occurredAt = Dates.startOfDay(today.withDayOfMonth(1)) + 28_800_000L, source = "manual"))
        dao.put(GoalE("g-laptop", "Laptop", 80_000, 22_500, Dates.startOfDay(today.plusMonths(6))))
        dao.put(GoalE("g-trip", "Trip home", 30_000, 4_000, Dates.startOfDay(today.plusMonths(4))))
        dao.put(BillE("bill-rent", "Room rent", 25_000, 5, "c-bills", 0))
        dao.put(BillE("bill-net", "Internet", 1_800, 12, "c-bills", 0))
        dao.put(BillE("bill-phone", "Phone plan", 900, 20, "c-bills", 0))
        dao.put(DebtE("debt-1", "Sam", "lent", 2_000, Dates.startOfDay(today.plusDays(10))))
        dao.put(ReviewItemE("rev-1", "Payment of 8.40 at Fresh Bakery", System.currentTimeMillis() - 3_600_000, 840, "Fresh Bakery", "notification"))
        dao.put(ReviewItemE("rev-2", "Card spend 15.00 Metro Rail", System.currentTimeMillis() - 7_200_000, 1500, "Metro Rail", "notification"))
        dao.put(ReviewItemE("rev-3", "Debit 4.25 Corner Cafe", System.currentTimeMillis() - 10_800_000, 425, "Corner Cafe", "sms"))
    }

    suspend fun wipeAll() {
        dao.wipeRecurring(); dao.wipeGroups(); dao.wipeMembers(); dao.wipeSplitExpenses(); dao.wipeSplitShares(); dao.wipeSettlements()
        dao.wipeTxns(); dao.wipeAccounts(); dao.wipeCategories(); dao.wipeBudgets(); dao.wipeGoals()
        dao.wipeBillEvents(); dao.wipeBills(); dao.wipeDebts(); dao.wipeInstalments(); dao.wipeDebtPayments(); dao.wipeChatMsgs(); dao.wipeChats(); dao.wipeReviews(); dao.wipeSnapshots()
        prefs.onboarded = false; prefs.demoData = false; prefs.planApproved = false
    }

    // ---- CSV
    suspend fun exportCsv(txns: List<TxnE>, cats: Map<String, CategoryE>, accts: Map<String, AccountE>): String {
        val sb = StringBuilder("date,kind,amount,currency,account,category,merchant,note,source\n")
        // A cell that starts with = + - @ would run as a formula in a spreadsheet, so it gets a leading apostrophe.
        fun q(s: String) = "\"" + (if (s.isNotEmpty() && s[0] in "=+-@\t\r") "'" + s else s).replace("\"", "\"\"") + "\""
        for (t in txns) {
            val a = accts[t.accountId]
            sb.append(Dates.toDate(t.occurredAt)).append(',').append(t.kind).append(',')
                .append(t.amountMinor).append(',').append(a?.currency ?: "").append(',').append(q(a?.name ?: "")).append(',')
                .append(q(cats[t.categoryId]?.name ?: "")).append(',').append(q(t.merchant)).append(',').append(q(t.note)).append(',')
                .append(t.source).append('\n')
        }
        return sb.toString()
    }

    /** Imports rows in the same shape as [exportCsv]. Returns how many were added. */
    suspend fun importCsv(text: String, accountId: String, cats: List<CategoryE>): Int {
        var n = 0
        val byName = cats.associateBy { it.name.lowercase() }
        val seen = dao.allTxnE().filter { it.accountId == accountId }
            .map { Triple(Dates.toDate(it.occurredAt).toString() + it.kind + it.amountMinor, it.merchant.lowercase(), 0) }.toMutableSet()
        for (line in csvRecords(text).drop(1)) {
            if (line.isBlank()) continue
            val f = splitCsv(line)
            if (f.size < 7) continue
            val date = runCatching { LocalDate.parse(f[0]) }.getOrNull() ?: continue
            val amt = f[2].toLongOrNull()?.takeIf { it > 0 } ?: continue
            val kind = f[1].ifBlank { "expense" }.takeIf { it == "expense" || it == "income" } ?: continue
            fun unq(s: String) = if (s.length > 1 && s[0] == '\'' && s[1] in "=+-@\t\r") s.substring(1) else s
            if (!seen.add(Triple(date.toString() + kind + amt, unq(f[6]).take(200).lowercase(), 0))) continue
            dao.put(TxnE(accountId = accountId, kind = kind, amountMinor = amt,
                categoryId = byName[f[5].lowercase()]?.id, merchant = unq(f[6]).take(200), note = unq(f.getOrElse(7) { "" }).take(500),
                occurredAt = Dates.startOfDay(date) + 43_200_000L, source = "import"))
            n++
        }
        return n
    }

    /** Splits the file into records, keeping line breaks that sit inside quoted cells. */
    private fun csvRecords(text: String): List<String> {
        val out = ArrayList<String>(); val sb = StringBuilder(); var inQ = false
        for (ch in text) {
            when {
                ch == '"' -> { inQ = !inQ; sb.append(ch) }
                (ch == '\n' || ch == '\r') && !inQ -> { if (sb.isNotEmpty()) { out.add(sb.toString()); sb.clear() } }
                else -> sb.append(ch)
            }
        }
        if (sb.isNotEmpty()) out.add(sb.toString())
        return out
    }

    private fun splitCsv(line: String): List<String> {
        val out = ArrayList<String>(); val sb = StringBuilder(); var inQ = false; var i = 0
        while (i < line.length) {
            val ch = line[i]
            when {
                inQ && ch == '"' && i + 1 < line.length && line[i + 1] == '"' -> { sb.append('"'); i++ }
                ch == '"' -> inQ = !inQ
                ch == ',' && !inQ -> { out.add(sb.toString()); sb.clear() }
                else -> sb.append(ch)
            }
            i++
        }
        out.add(sb.toString()); return out
    }
}
