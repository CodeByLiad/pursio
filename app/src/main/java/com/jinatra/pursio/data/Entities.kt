package com.jinatra.pursio.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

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
)
