package com.aevonex.pursio.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface PursioDao {
    @Query("SELECT * FROM AccountE WHERE archived = 0 ORDER BY name") fun accounts(): Flow<List<AccountE>>
    @Query("SELECT * FROM AccountE") fun everyAccount(): Flow<List<AccountE>>
    @Query("SELECT * FROM CategoryE ORDER BY name") fun categories(): Flow<List<CategoryE>>
    @Query("SELECT * FROM TxnE ORDER BY occurredAt DESC") fun allTxns(): Flow<List<TxnE>>
    @Query("SELECT * FROM TxnE WHERE occurredAt >= :from AND occurredAt < :to ORDER BY occurredAt DESC")
    fun txnsBetween(from: Long, to: Long): Flow<List<TxnE>>
    @Query("SELECT * FROM BudgetE") fun budgets(): Flow<List<BudgetE>>
    @Query("SELECT * FROM GoalE ORDER BY name") fun goals(): Flow<List<GoalE>>
    @Query("SELECT * FROM BillE ORDER BY dueDay") fun bills(): Flow<List<BillE>>
    @Query("SELECT * FROM DebtE ORDER BY settled, person") fun debts(): Flow<List<DebtE>>
    @Query("SELECT * FROM InstalmentE ORDER BY name") fun instalments(): Flow<List<InstalmentE>>
    @Query("SELECT * FROM InstalmentE") suspend fun allInstalmentE(): List<InstalmentE>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun put(i: InstalmentE)
    @Query("DELETE FROM InstalmentE WHERE id = :id") suspend fun deleteInstalment(id: String)
    @Query("DELETE FROM InstalmentE") suspend fun wipeInstalments()
    @Query("SELECT * FROM ReviewItemE ORDER BY receivedAt DESC") fun reviews(): Flow<List<ReviewItemE>>
    @Query("SELECT * FROM LimitSnapshotE ORDER BY dateKey DESC LIMIT 1") fun lastSnapshot(): Flow<LimitSnapshotE?>
    @Query("SELECT * FROM LimitSnapshotE WHERE dateKey < :key ORDER BY dateKey DESC LIMIT 1") suspend fun snapshotBefore(key: Int): LimitSnapshotE?
    @Query("SELECT * FROM TxnE WHERE occurredAt >= :from") suspend fun txnsSince(from: Long): List<TxnE>
    @Query("SELECT * FROM ReviewItemE WHERE receivedAt >= :from") suspend fun reviewsSince(from: Long): List<ReviewItemE>
    @Query("SELECT categoryId FROM TxnE WHERE merchant = :m COLLATE NOCASE AND categoryId IS NOT NULL ORDER BY occurredAt DESC LIMIT 1") suspend fun lastCategoryFor(m: String): String?
    @Query("SELECT * FROM AccountE WHERE archived = 0 ORDER BY name") suspend fun accountsNow(): List<AccountE>
    @Query("SELECT * FROM AccountE") suspend fun allAccountE(): List<AccountE>
    @Query("SELECT * FROM CategoryE") suspend fun allCategoryE(): List<CategoryE>
    @Query("SELECT * FROM TxnE") suspend fun allTxnE(): List<TxnE>
    @Query("SELECT * FROM BudgetE") suspend fun allBudgetE(): List<BudgetE>
    @Query("SELECT * FROM GoalE") suspend fun allGoalE(): List<GoalE>
    @Query("SELECT * FROM BillE") suspend fun allBillE(): List<BillE>
    @Query("SELECT * FROM DebtE") suspend fun allDebtE(): List<DebtE>
    @Query("SELECT * FROM RecurringE") suspend fun allRecurringE(): List<RecurringE>
    @Query("SELECT * FROM GroupE") suspend fun allGroupE(): List<GroupE>
    @Query("SELECT * FROM MemberE") suspend fun allMemberE(): List<MemberE>
    @Query("SELECT * FROM SplitExpenseE") suspend fun allSplitExpenseE(): List<SplitExpenseE>
    @Query("SELECT * FROM SplitShareE") suspend fun allSplitShareE(): List<SplitShareE>
    @Query("SELECT * FROM SettlementE") suspend fun allSettlementE(): List<SettlementE>
    @Query("SELECT COUNT(*) FROM AccountE") suspend fun accountCount(): Int
    @Query("SELECT COUNT(*) FROM CategoryE") suspend fun categoryCount(): Int

    @Query("SELECT * FROM RecurringE ORDER BY dayOfMonth") fun recurring(): Flow<List<RecurringE>>
    @Query("SELECT * FROM RecurringE") suspend fun recurringNow(): List<RecurringE>
    @Query("DELETE FROM RecurringE WHERE id = :id") suspend fun deleteRecurring(id: String)
    @Query("DELETE FROM RecurringE") suspend fun wipeRecurring()
    @Query("SELECT * FROM BillE") suspend fun billsNow(): List<BillE>
    @Query("SELECT COUNT(*) FROM TxnE WHERE id = :id") suspend fun txnExists(id: String): Int
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun put(r: RecurringE)
    @Query("SELECT * FROM GroupE ORDER BY name") fun groups(): Flow<List<GroupE>>
    @Query("SELECT * FROM MemberE") fun members(): Flow<List<MemberE>>
    @Query("SELECT * FROM SplitExpenseE ORDER BY occurredAt DESC") fun splitExpenses(): Flow<List<SplitExpenseE>>
    @Query("SELECT * FROM SplitShareE") fun splitShares(): Flow<List<SplitShareE>>
    @Query("SELECT * FROM SettlementE ORDER BY occurredAt DESC") fun settlements(): Flow<List<SettlementE>>
    @Query("SELECT * FROM SplitExpenseE WHERE groupId = :g") suspend fun expensesOf(g: String): List<SplitExpenseE>
    @Query("SELECT * FROM SettlementE WHERE groupId = :g") suspend fun settlementsOf(g: String): List<SettlementE>
    @Query("DELETE FROM SplitShareE WHERE expenseId = :e") suspend fun deleteSharesOf(e: String)
    @Query("DELETE FROM SplitExpenseE WHERE id = :e") suspend fun deleteSplitExpense(e: String)
    @Query("DELETE FROM SettlementE WHERE id = :s") suspend fun deleteSettlement(s: String)
    @Query("DELETE FROM MemberE WHERE groupId = :g") suspend fun deleteMembersOf(g: String)
    @Query("DELETE FROM SettlementE WHERE groupId = :g") suspend fun deleteSettlementsOf(g: String)
    @Query("DELETE FROM GroupE WHERE id = :g") suspend fun deleteGroup(g: String)
    @Query("DELETE FROM GroupE") suspend fun wipeGroups()
    @Query("DELETE FROM MemberE") suspend fun wipeMembers()
    @Query("DELETE FROM SplitExpenseE") suspend fun wipeSplitExpenses()
    @Query("DELETE FROM SplitShareE") suspend fun wipeSplitShares()
    @Query("DELETE FROM SettlementE") suspend fun wipeSettlements()
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun put(g: GroupE)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun put(m: MemberE)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun put(e: SplitExpenseE)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun put(s: SplitShareE)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun put(s: SettlementE)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun put(a: AccountE)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun put(c: CategoryE)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun put(t: TxnE)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun put(b: BudgetE)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun put(g: GoalE)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun put(b: BillE)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun put(d: DebtE)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun put(r: ReviewItemE)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun put(s: LimitSnapshotE)

    @Query("DELETE FROM TxnE WHERE id = :id") suspend fun deleteTxn(id: String)
    @Query("SELECT * FROM TxnE WHERE id LIKE :prefix || '%'") suspend fun txnsWithId(prefix: String): List<TxnE>
    @Query("SELECT * FROM GoalE WHERE id = :id") suspend fun goal(id: String): GoalE?
    @Query("DELETE FROM GoalE WHERE id = :id") suspend fun deleteGoal(id: String)
    @Query("DELETE FROM BillE WHERE id = :id") suspend fun deleteBill(id: String)
    @Query("SELECT * FROM BillEventE ORDER BY monthKey DESC, at DESC") fun billEvents(): Flow<List<BillEventE>>
    @Query("SELECT * FROM BillEventE") suspend fun allBillEventE(): List<BillEventE>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun put(e: BillEventE)
    @Query("DELETE FROM BillEventE WHERE billId = :billId AND monthKey = :monthKey") suspend fun deleteBillEvent(billId: String, monthKey: Int)
    @Query("DELETE FROM BillEventE WHERE billId = :billId") suspend fun deleteBillEventsOf(billId: String)
    @Query("DELETE FROM BillEventE") suspend fun wipeBillEvents()
    @Query("DELETE FROM DebtE WHERE id = :id") suspend fun deleteDebt(id: String)
    @Query("DELETE FROM ReviewItemE WHERE id = :id") suspend fun deleteReview(id: String)
    @Query("DELETE FROM ReviewItemE WHERE receivedAt < :before") suspend fun purgeReviews(before: Long)
    @Query("DELETE FROM BudgetE WHERE categoryId = :cat") suspend fun deleteBudgetFor(cat: String)

    @Query("SELECT * FROM DebtPaymentE ORDER BY occurredAt DESC") fun debtPayments(): Flow<List<DebtPaymentE>>
    @Query("SELECT * FROM DebtPaymentE") suspend fun allDebtPaymentE(): List<DebtPaymentE>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun put(p: DebtPaymentE)
    @Query("DELETE FROM DebtPaymentE WHERE id = :id") suspend fun deleteDebtPayment(id: String)
    @Query("DELETE FROM DebtPaymentE WHERE debtId = :id") suspend fun deletePaymentsOf(id: String)
    @Query("DELETE FROM DebtPaymentE") suspend fun wipeDebtPayments()

    @Query("SELECT * FROM ChatE ORDER BY updatedAt DESC") fun chats(): Flow<List<ChatE>>
    @Query("SELECT * FROM ChatMsgE ORDER BY at") fun chatMsgs(): Flow<List<ChatMsgE>>
    @Query("SELECT * FROM ChatE") suspend fun allChatE(): List<ChatE>
    @Query("SELECT * FROM ChatMsgE") suspend fun allChatMsgE(): List<ChatMsgE>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun put(c: ChatE)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun put(m: ChatMsgE)
    @Query("DELETE FROM ChatMsgE WHERE chatId = :id") suspend fun deleteMsgsOf(id: String)
    @Query("DELETE FROM ChatE WHERE id = :id") suspend fun deleteChat(id: String)
    @Query("DELETE FROM ChatE") suspend fun wipeChats()
    @Query("DELETE FROM ChatMsgE") suspend fun wipeChatMsgs()

    @Query("DELETE FROM CategoryE WHERE id = :id") suspend fun deleteCategory(id: String)
    @Query("UPDATE TxnE SET categoryId = NULL WHERE categoryId = :id") suspend fun clearCategoryOnTxns(id: String)
    @Query("UPDATE BillE SET categoryId = NULL WHERE categoryId = :id") suspend fun clearCategoryOnBills(id: String)
    @Query("UPDATE RecurringE SET categoryId = NULL WHERE categoryId = :id") suspend fun clearCategoryOnRecurring(id: String)
    @Query("UPDATE AccountE SET archived = 1 WHERE id = :id") suspend fun archiveAccount(id: String)

    @Query("DELETE FROM TxnE") suspend fun wipeTxns()
    @Query("DELETE FROM AccountE") suspend fun wipeAccounts()
    @Query("DELETE FROM CategoryE") suspend fun wipeCategories()
    @Query("DELETE FROM BudgetE") suspend fun wipeBudgets()
    @Query("DELETE FROM GoalE") suspend fun wipeGoals()
    @Query("DELETE FROM BillE") suspend fun wipeBills()
    @Query("DELETE FROM DebtE") suspend fun wipeDebts()
    @Query("DELETE FROM ReviewItemE") suspend fun wipeReviews()
    @Query("DELETE FROM LimitSnapshotE") suspend fun wipeSnapshots()
}

@Database(
    entities = [AccountE::class, CategoryE::class, TxnE::class, BudgetE::class, GoalE::class,
        BillE::class, LimitSnapshotE::class, ReviewItemE::class, DebtE::class, RecurringE::class,
        GroupE::class, MemberE::class, SplitExpenseE::class, SplitShareE::class, SettlementE::class,
        DebtPaymentE::class, ChatE::class, ChatMsgE::class, InstalmentE::class, BillEventE::class],
    version = 9, exportSchema = true,
)
abstract class PursioDb : RoomDatabase() { abstract fun dao(): PursioDao }
