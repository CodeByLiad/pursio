package com.aevonex.pursio.data

import android.content.Context
import androidx.room.Room
import androidx.room.withTransaction
import com.aevonex.pursio.core.Dates
import com.aevonex.pursio.engine.DebtRows
import com.aevonex.pursio.core.Money
import com.aevonex.pursio.engine.Csv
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
    /** Archived ones too: their past entries still have to be read in the right currency. */
    val everyAccount get() = dao.everyAccount()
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
    suspend fun deleteTxn(txnId: String) = db.withTransaction {
        // Either half of a transfer stands for the whole of it, so no account is left holding one side.
        val id = txnId.removeSuffix("-in")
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
        val open = dao.accountsNow().map { it.id }.toSet()
        for (r in dao.recurringNow()) {
            if (r.askFirst) continue // these wait for the user's answer on Home
            if (r.accountId !in open) continue // nothing is added to an archived account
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
            .put("budgetDay", prefs.budgetDay).put("rates", prefs.rates)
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
        prefs.budgetDay = root.optInt("budgetDay", 1)
        prefs.rates = root.optString("rates", "{}")
        prefs.onboarded = true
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
    /** [accountId] is set when the money really came out of or went into an account just now. */
    suspend fun saveDebt(d: DebtE, accountId: String? = null) = db.withTransaction {
        dao.put(d)
        // Keep the money rows in step with a changed name, direction or amount.
        dao.txnsWithId(DebtRows.prefix(d.id)).forEach {
            val payment = it.id != DebtRows.principalId(d.id)
            dao.put(it.copy(kind = DebtRows.kind(d, payment), merchant = DebtRows.label(d, payment), amountMinor = if (payment) it.amountMinor else d.amountMinor))
        }
        if (accountId != null) moveForDebt(d, DebtRows.principalId(d.id), false, accountId, d.amountMinor, System.currentTimeMillis())
    }
    private suspend fun moveForDebt(d: DebtE, id: String, payment: Boolean, accountId: String, amountMinor: Long, at: Long) =
        dao.put(TxnE(id = id, accountId = accountId, kind = DebtRows.kind(d, payment), amountMinor = amountMinor,
            categoryId = null, merchant = DebtRows.label(d, payment), occurredAt = at))
    /** Deleting a debt takes its money rows with it, so balances go back to what they were. */
    suspend fun deleteDebt(id: String) = db.withTransaction {
        dao.txnsWithId(DebtRows.prefix(id)).forEach { dao.deleteTxn(it.id) }
        dao.deletePaymentsOf(id); dao.deleteDebt(id)
    }
    val debtPayments get() = dao.debtPayments()
    val chats get() = dao.chats()
    val chatMsgs get() = dao.chatMsgs()
    /** Adds a payment; the debt is marked settled when nothing is left, and reopened if a payment is removed. */
    suspend fun payDebt(d: DebtE, amountMinor: Long, paidSoFar: Long, at: Long = System.currentTimeMillis(), accountId: String? = null) = db.withTransaction {
        val payment = DebtPaymentE(debtId = d.id, amountMinor = amountMinor, occurredAt = at)
        dao.put(payment)
        if (accountId != null) moveForDebt(d, DebtRows.paymentId(d.id, payment.id), true, accountId, amountMinor, at)
        if (paidSoFar + amountMinor >= d.amountMinor) dao.put(d.copy(settled = true))
    }
    suspend fun removeDebtPayment(d: DebtE, paymentId: String) = db.withTransaction {
        dao.deleteTxn(DebtRows.paymentId(d.id, paymentId))
        dao.deleteDebtPayment(paymentId); if (d.settled) dao.put(d.copy(settled = false))
    }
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

    suspend fun payBill(b: BillE, accountId: String, now: LocalDate = Dates.today()): String {
        val txnId = "fix:" + newId()
        dao.put(TxnE(id = txnId, accountId = accountId, kind = "expense", amountMinor = b.amountMinor, categoryId = b.categoryId,
            merchant = b.name, note = "Bill", occurredAt = System.currentTimeMillis(), source = "manual"))
        dao.put(b.copy(lastPaidMonth = Dates.ymKey(now)))
        dao.put(BillEventE(billId = b.id, monthKey = Dates.ymKey(now), status = "paid", amountMinor = b.amountMinor, at = System.currentTimeMillis()))
        return txnId
    }

    /** Leaves this month's bill unpaid on purpose: it stops showing as due, and the history says skipped. */
    suspend fun skipBill(b: BillE, now: LocalDate = Dates.today()) {
        val key = Dates.ymKey(now)
        dao.put(b.copy(lastPaidMonth = key))
        dao.put(BillEventE(billId = b.id, monthKey = key, status = "skipped", amountMinor = b.amountMinor, at = System.currentTimeMillis()))
    }

    val billEvents get() = dao.billEvents()

    /** Takes back a "paid" or "skipped": the bill as it was, without the expense or the history line. */
    suspend fun unpayBill(before: BillE, txnId: String?, now: LocalDate = Dates.today()) = db.withTransaction {
        txnId?.let { dao.deleteTxn(it) }
        dao.deleteBillEvent(before.id, Dates.ymKey(now))
        dao.put(before)
    }
    suspend fun unpayInstalment(before: InstalmentE, txnId: String?) = db.withTransaction {
        txnId?.let { dao.deleteTxn(it) }
        dao.put(before)
    }

    /** False when the payment is in another currency and there is no rate to bring it into [account]. */
    suspend fun acceptReview(r: ReviewItemE, account: AccountE, currency: String, categoryId: String?): Boolean {
        // A negative review amount is money coming in.
        val income = r.amountMinor < 0
        val amount = com.aevonex.pursio.engine.exchange(kotlin.math.abs(r.amountMinor), currency, account.currency, prefs.currency,
            com.aevonex.pursio.engine.Rates.parse(prefs.rates)) ?: return false
        dao.put(TxnE(accountId = account.id, kind = if (income) "income" else "expense", amountMinor = amount,
            categoryId = categoryId ?: if (income) "c-oinc" else null, merchant = r.merchant, occurredAt = r.receivedAt, source = r.source))
        dao.deleteReview(r.id)
        return true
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
        val twins = dao.txnsSince(window).filter { it.kind == kind && it.amountMinor == p.amountMinor && kotlin.math.abs(it.occurredAt - now) <= DUP_WINDOW }
        // A captured one settles it; only when all are typed is there a doubt.
        val twin = twins.firstOrNull { it.source != "manual" } ?: twins.firstOrNull()
        // Something you typed yourself may be this payment or another one like it: it is neither added nor dropped, you decide in Review.
        if (twin != null && twin.source != "manual") {
            if (twin.merchant.equals("Unknown", true) && merchant != "Unknown") dao.put(twin.copy(merchant = merchant))
            return Captured.DUPLICATE
        }
        if (dao.reviewsSince(window).any { it.amountMinor == signed }) return Captured.DUPLICATE
        val account = dao.accountsNow().let { l -> l.firstOrNull { it.currency == (p.currency ?: prefs.currency) } ?: l.firstOrNull() }
        val sameCurrency = p.currency == null || p.currency == prefs.currency
        if (twin == null && prefs.autoAdd && account != null && sameCurrency && p.confidence >= com.aevonex.pursio.engine.MessageParser.CONFIDENT) {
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
     * Stores today's limit. When auto-adjust is on, the limit
     * is kept within 20% of the previous day's limit (rules enforce, AI only proposes).
     * Returns the previous day's limit for the "Limit lowered from" note, or null.
     */
    suspend fun ensureSnapshot(plan: Plan): Pair<Long, Long?> {
        val key = Dates.ymKey(Dates.today()) * 100 + Dates.today().dayOfMonth
        // A new budget, start day or currency starts afresh: yesterday's limit belongs to the old one.
        val basis = "${plan.budgetMinor}:${prefs.budgetDay}:${prefs.currency}"
        if (prefs.limitBasis != basis) { prefs.limitBasis = basis; prefs.limitBasisFrom = key }
        val prev = dao.snapshotBefore(key)
        val raw = plan.dailyLimitMinor
        val shown = if (prefs.autoAdjust && prev != null && prev.dateKey >= prefs.limitBasisFrom && com.aevonex.pursio.engine.Period.of(LocalDate.of(prev.dateKey / 10000, prev.dateKey / 100 % 100, prev.dateKey % 100), prefs.budgetDay) == com.aevonex.pursio.engine.Period.of(Dates.today(), prefs.budgetDay)) BudgetEngine.flexibleLimit(prev.limitMinor, plan) else raw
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

    suspend fun completeOnboarding(currency: String, accountName: String, openingMinor: Long, monthlyBudgetMinor: Long) {
        prefs.currency = currency
        seedDefaults()
        if (dao.accountCount() == 0) dao.put(AccountE("a-main", accountName.ifBlank { "Cash" }, "cash", currency, openingMinor))
        if (monthlyBudgetMinor > 0) dao.put(BudgetE("b-all", null, monthlyBudgetMinor))
        prefs.onboarded = true
    }

    suspend fun wipeAll() {
        dao.wipeRecurring(); dao.wipeGroups(); dao.wipeMembers(); dao.wipeSplitExpenses(); dao.wipeSplitShares(); dao.wipeSettlements()
        dao.wipeTxns(); dao.wipeAccounts(); dao.wipeCategories(); dao.wipeBudgets(); dao.wipeGoals()
        dao.wipeBillEvents(); dao.wipeBills(); dao.wipeDebts(); dao.wipeInstalments(); dao.wipeDebtPayments(); dao.wipeChatMsgs(); dao.wipeChats(); dao.wipeReviews(); dao.wipeSnapshots()
        prefs.budgetDay = 1; prefs.rates = "{}"; prefs.limitBasis = ""
        prefs.onboarded = false
    }

    // ---- CSV
    private val CSV_SOURCES = setOf("manual", "recurring", "split", "sms", "notification", "email", "ai", "import")
    suspend fun exportCsv(txns: List<TxnE>, cats: Map<String, CategoryE>, accts: Map<String, AccountE>): String {
        val sb = StringBuilder(Csv.HEADER + "\n")
        for (t in txns) {
            val a = accts[t.accountId]
            sb.append(Dates.toDate(t.occurredAt)).append(',').append(t.kind).append(',')
                .append(Money.plain(t.amountMinor, a?.currency ?: prefs.currency)).append(',').append(a?.currency ?: "").append(',').append(Csv.quote(a?.name ?: "")).append(',')
                .append(Csv.quote(cats[t.categoryId]?.name ?: "")).append(',').append(Csv.quote(t.merchant)).append(',').append(Csv.quote(t.note)).append(',')
                .append(t.source).append(',').append(Csv.quote(t.id)).append('\n')
        }
        return sb.toString()
    }

    /**
     * Imports rows in the same shape as [exportCsv]. Each row goes to the account it names, which is made if
     * it does not exist yet; a row without one goes to [fallbackAccountId]. Returns how many were added.
     *
     * A row with an id keeps it, which keeps a transfer's two halves, goal and debt money and bill payments
     * what they were; an id already here is skipped. Rows without one (older files, or typed by hand) are
     * matched against what is here, and a transfer is only taken when both of its halves are in the file.
     */
    suspend fun importCsv(text: String, fallbackAccountId: String, cats: List<CategoryE>): Int = db.withTransaction {
        val byName = cats.associateBy { it.name.lowercase() }
        val accounts = dao.allAccountE().toMutableList()
        val records = Csv.records(text)
        val header = records.firstOrNull().orEmpty()
        val here = dao.allTxnE()
        val ids = here.map { it.id }.toMutableSet()
        fun key(t: TxnE) = listOf(t.accountId, Dates.toDate(t.occurredAt).toString(), t.kind, t.amountMinor.toString(), t.merchant.lowercase())
        val unmatched = here.groupingBy { key(it) }.eachCount().toMutableMap()
        /** True when an entry already here accounts for this row; each one accounts for only one. */
        fun alreadyHere(t: TxnE): Boolean {
            val left = unmatched[key(t)] ?: return false
            if (left == 0) return false
            unmatched[key(t)] = left - 1
            return true
        }
        val keyed = ArrayList<TxnE>(); val plain = ArrayList<TxnE>()
        for (line in records.drop(1)) {
            if (line.isBlank()) continue
            val f = Csv.cells(line)
            if (f.size < 7) continue
            val date = runCatching { LocalDate.parse(f[0].trim()) }.getOrNull() ?: continue
            val kind = f[1].trim().ifBlank { "expense" }.takeIf { it in listOf("expense", "income", "transfer_in", "transfer_out") } ?: continue
            val currency = f[3].trim().uppercase().ifBlank { prefs.currency }
            val amt = Csv.amount(f[2], currency, header) ?: continue
            val name = Csv.unquoteFormula(f[4]).trim().take(40)
            val account = if (name.isEmpty()) accounts.firstOrNull { it.id == fallbackAccountId } ?: continue
                else accounts.filter { it.name.equals(name, true) && it.currency == currency }.minByOrNull { it.archived }
                    ?: AccountE(name = name, type = "bank", currency = currency).also { dao.put(it); accounts.add(it) }
            val id = f.getOrElse(9) { "" }.trim().take(120)
            val source = f.getOrElse(8) { "" }.trim().takeIf { id.isNotEmpty() && it in CSV_SOURCES } ?: "import"
            val row = TxnE(accountId = account.id, kind = kind, amountMinor = amt,
                categoryId = byName[Csv.unquoteFormula(f[5]).lowercase()]?.id, merchant = Csv.unquoteFormula(f[6]).take(200),
                note = Csv.unquoteFormula(f.getOrElse(7) { "" }).take(500), occurredAt = Dates.startOfDay(date) + 43_200_000L, source = source)
            if (id.isEmpty()) plain.add(row) else keyed.add(row.copy(id = id))
        }
        // A debt payment that was removed here stays removed: its money without the record would not add up.
        val owed = dao.allDebtE().map { it.id }.toSet()
        val payments = dao.allDebtPaymentE().map { DebtRows.paymentId(it.debtId, it.id) }.toSet()
        var n = 0
        for (row in keyed) {
            val debt = DebtRows.debtId(row.id)
            if (debt != null && debt in owed && row.id != DebtRows.principalId(debt) && row.id !in payments) continue
            if (ids.add(row.id)) { restoreTxn(row); n++ }
        }
        for (row in plain.filter { !it.kind.startsWith("transfer") }) if (!alreadyHere(row)) { dao.put(row); n++ }
        val arriving = plain.filter { it.kind == "transfer_in" }.toMutableList()
        for (out in plain.filter { it.kind == "transfer_out" }) {
            val match = arriving.firstOrNull { it.amountMinor == out.amountMinor && it.occurredAt == out.occurredAt && it.accountId != out.accountId } ?: continue
            arriving.remove(match)
            if (alreadyHere(out)) { alreadyHere(match); continue }
            dao.put(out); dao.put(match.copy(id = out.id + "-in")); n += 2
        }
        n
    }
}
