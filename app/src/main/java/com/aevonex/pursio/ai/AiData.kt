package com.aevonex.pursio.ai

import com.aevonex.pursio.core.Money
import com.aevonex.pursio.data.*
import java.time.LocalDate

/**
 * Everything the assistant's suggestions are checked and described against. [txns] stays on the phone:
 * it is only used to find the entry a suggestion talks about, and [forModel] never includes it.
 */
data class AiData(
    val currency: String,
    val today: LocalDate,
    val accounts: List<AccountE> = emptyList(),
    val balances: Map<String, Long> = emptyMap(),
    val categories: List<CategoryE> = emptyList(),
    val budgets: List<BudgetE> = emptyList(),
    val goals: List<GoalE> = emptyList(),
    val bills: List<BillE> = emptyList(),
    val plans: List<InstalmentE> = emptyList(),
    val repeats: List<RecurringE> = emptyList(),
    val debts: List<DebtE> = emptyList(),
    val debtPaid: Map<String, Long> = emptyMap(),
    val groups: List<GroupE> = emptyList(),
    val members: List<MemberE> = emptyList(),
    val txns: List<TxnE> = emptyList(),
    /** The day of the month the budget starts over. */
    val budgetDay: Int = 1,
) {
    /** The set-up of the app in plain lines, for the model. Names and amounts of what was set up; never transactions. */
    fun forModel(): String = buildString {
        fun n(minor: Long) = Money.plain(minor, currency).let { if (minor < 0) "-$it" else it }
        fun tag(id: String?) = categories.firstOrNull { it.id == id }?.name
        appendLine("Today: $today (${today.dayOfWeek.name.lowercase().replaceFirstChar { it.uppercase() }})")
        appendLine("App currency: $currency")
        section("Accounts", accounts.map { "${it.name} (${it.type}, ${it.currency}) balance ${n(balances[it.id] ?: it.openingMinor)}" })
        section("Expense tags", listOf(categories.filter { it.kind == "expense" }.joinToString(", ") { it.name }).filter { it.isNotEmpty() })
        section("Income tags", listOf(categories.filter { it.kind == "income" }.joinToString(", ") { it.name }).filter { it.isNotEmpty() })
        section("Monthly budget", budgets.filter { it.categoryId == null }.map { n(it.limitMinor) })
        section("Tag budgets", budgets.mapNotNull { b -> tag(b.categoryId)?.let { "$it ${n(b.limitMinor)}" } })
        section("Repeating income and expenses", repeats.map { "${it.merchant}: ${it.kind} ${n(it.amountMinor)} on day ${it.dayOfMonth}" })
        section("Bills", bills.map { "${it.name} ${n(it.amountMinor)} on day ${it.dueDay}" + if (it.onceMonth != 0) " (once)" else "" })
        section("EMI, DPS, FDR", plans.map { "${it.kind.uppercase()} ${it.name} ${n(it.amountMinor)}, ${it.paid} of ${it.months} months paid" })
        section("Goals", goals.map { "${it.name}: ${n(it.savedMinor)} saved of ${n(it.targetMinor)}" })
        section("Debts", debts.filter { !it.settled }.map { (if (it.direction == "lent") "${it.person} owes the user " else "The user owes ${it.person} ") + n(it.amountMinor - (debtPaid[it.id] ?: 0L)) })
        section("Split groups", groups.map { g -> "${g.name}: " + members.filter { it.groupId == g.id }.joinToString(", ") { it.name } })
    }

    private fun StringBuilder.section(title: String, lines: List<String>) {
        if (lines.isEmpty()) { appendLine("$title: none"); return }
        appendLine("$title:")
        lines.take(40).forEach { appendLine("- $it") }
    }
}

/** The named item: an exact match ignoring case, otherwise the only one whose name contains (or is contained in) [name]. */
fun <T> List<T>.named(name: String, of: (T) -> String): T? {
    val n = name.trim()
    if (n.isEmpty()) return null
    return firstOrNull { of(it).equals(n, true) }
        ?: filter { of(it).isNotBlank() && (of(it).contains(n, true) || n.contains(of(it), true)) }.singleOrNull()
}
