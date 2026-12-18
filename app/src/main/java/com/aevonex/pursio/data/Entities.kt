package com.aevonex.pursio.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

/**
 * A fixed schedule: an EMI or loan instalment ("emi"), a monthly deposit scheme ("dps") or a one-off term deposit ("fdr").
 * [amountMinor] is the monthly instalment for emi and dps, and the deposited sum for fdr. [rateBp] is the yearly rate in basis points.
 */
@Entity data class InstalmentE(
    @PrimaryKey val id: String = newId(),
    val kind: String, val name: String, val amountMinor: Long, val months: Int, val paid: Int = 0,
    val dayOfMonth: Int = 1, val rateBp: Int = 0, val startAt: Long = System.currentTimeMillis(),
    /** yyyymm of the month whose instalment was last marked paid, 0 if none. */
    val lastPaidMonth: Int = 0,
    /** The account each instalment is paid from; the first account when empty. */
    val accountId: String? = null,
)

fun newId(): String = UUID.randomUUID().toString()

@Entity data class AccountE(
    @PrimaryKey val id: String = newId(),
    val name: String, val type: String, val currency: String,
    val openingMinor: Long = 0, val archived: Boolean = false,
)

@Entity data class CategoryE(
    @PrimaryKey val id: String = newId(),
    val name: String, val kind: String, val hue: Int, val icon: String,
)

/** kind: expense | income | transfer. source: manual | notification | sms | email | ai | import. */
@Entity(indices = [Index("occurredAt"), Index("accountId")])
data class TxnE(
    @PrimaryKey val id: String = newId(),
    val accountId: String, val kind: String, val amountMinor: Long,
    val categoryId: String?, val merchant: String, val note: String = "",
    val occurredAt: Long, val source: String = "manual",
)

/** categoryId null = the overall monthly budget. */
@Entity data class BudgetE(
    @PrimaryKey val id: String = newId(),
    val categoryId: String?, val limitMinor: Long,
)

@Entity data class GoalE(
    @PrimaryKey val id: String = newId(),
    val name: String, val targetMinor: Long, val savedMinor: Long = 0, val deadline: Long? = null,
)

/** lastPaidMonth is yyyymm, 0 if never paid. */
@Entity data class BillE(
    @PrimaryKey val id: String = newId(),
    val name: String, val amountMinor: Long, val dueDay: Int,
    val categoryId: String? = null, val lastPaidMonth: Int = 0,
    /** yyyymm of the one month this bill belongs to, or 0 when it repeats every month. */
    val onceMonth: Int = 0,
    /** The account the money comes out of when this bill is paid; the first account when empty. */
    val accountId: String? = null,
)

/** True when this bill still needs paying or skipping in month [key]. A one-off bill stays due (overdue) until it is dealt with, and is not due before its month. */
fun BillE.dueIn(key: Int): Boolean = if (onceMonth == 0) lastPaidMonth != key else lastPaidMonth == 0 && onceMonth <= key

/** True when this bill was paid or skipped in month [key]. */
fun BillE.doneIn(key: Int): Boolean = lastPaidMonth == key

/** One month of one bill: paid, or deliberately skipped. monthKey is yyyymm. */
@Entity(indices = [androidx.room.Index("billId")]) data class BillEventE(
    @PrimaryKey val id: String = newId(),
    val billId: String, val monthKey: Int, val status: String, val amountMinor: Long, val at: Long,
)

@Entity data class LimitSnapshotE(
    @PrimaryKey val id: String = newId(),
    val dateKey: Int, val limitMinor: Long, val reason: String,
)

/** Text captured from a notification or message that needs a decision. rawText is purged after a short time. */
@Entity data class ReviewItemE(
    @PrimaryKey val id: String = newId(),
    val rawText: String, val receivedAt: Long, val amountMinor: Long, val merchant: String, val source: String,
)

@Entity data class DebtE(
    @PrimaryKey val id: String = newId(),
    val person: String, val direction: String, val amountMinor: Long,
    val dueDate: Long? = null, val settled: Boolean = false,
)

/** A transaction that repeats every month on [dayOfMonth] (capped to the month's length). lastRunKey is a yyyymm key. */
@Entity data class RecurringE(
    @PrimaryKey val id: String = newId(),
    val accountId: String, val kind: String, val amountMinor: Long, val categoryId: String?,
    val merchant: String, val dayOfMonth: Int, val lastRunKey: Int = 0,
    /** When true, nothing is added on its own: Home asks "Did it arrive?" on the due day. */
    @androidx.room.ColumnInfo(defaultValue = "0") val askFirst: Boolean = false,
    /** Last day (epoch day) it may be due; 0 means it never ends. */
    @androidx.room.ColumnInfo(defaultValue = "0") val endsOn: Long = 0,
    /** Epoch day on which "Not yet" was tapped; the card stays hidden that day and returns the next. */
    @androidx.room.ColumnInfo(defaultValue = "0") val snoozeDay: Long = 0,
)

// ---- Shared expenses. Everything lives on this phone; members do not need the app.
@Entity data class GroupE(@PrimaryKey val id: String = newId(), val name: String)
@Entity data class MemberE(@PrimaryKey val id: String = newId(), val groupId: String, val name: String, val isMe: Boolean = false)
@Entity data class SplitExpenseE(
    @PrimaryKey val id: String = newId(), val groupId: String, val title: String, val totalMinor: Long,
    val paidBy: String, val occurredAt: Long, val categoryId: String? = null,
)
@Entity data class SplitShareE(@PrimaryKey val id: String = newId(), val expenseId: String, val memberId: String, val shareMinor: Long)
@Entity data class SettlementE(
    @PrimaryKey val id: String = newId(), val groupId: String, val fromId: String, val toId: String,
    val amountMinor: Long, val occurredAt: Long,
)

/** A payment towards a debt or loan. Outstanding = debt amount minus the sum of its payments. */
@Entity(indices = [Index("debtId")])
data class DebtPaymentE(@PrimaryKey val id: String = newId(), val debtId: String, val amountMinor: Long, val occurredAt: Long)

/** AI chats are kept on this phone only, so past conversations can be read, searched and continued. */
@Entity data class ChatE(@PrimaryKey val id: String = newId(), val title: String, val createdAt: Long, val updatedAt: Long)
@Entity(indices = [Index("chatId")])
data class ChatMsgE(@PrimaryKey val id: String = newId(), val chatId: String, val fromUser: Boolean, val text: String, val at: Long)
