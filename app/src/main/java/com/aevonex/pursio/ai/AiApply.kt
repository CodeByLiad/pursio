package com.aevonex.pursio.ai

import com.aevonex.pursio.MainVm
import com.aevonex.pursio.core.Dates
import com.aevonex.pursio.data.*
import com.aevonex.pursio.engine.BudgetEngine
import org.json.JSONObject
import java.time.LocalDate
import java.time.YearMonth

/** What is set up right now, read from the database so that one applied item is seen by the next. */
suspend fun MainVm.aiData(): AiData {
    val dao = repo.dao
    val accounts = dao.accountsNow()
    val txns = dao.allTxnE()
    val balances = accounts.associate { a ->
        a.id to a.openingMinor + txns.filter { it.accountId == a.id }.sumOf {
            when (it.kind) { "income", "transfer_in" -> it.amountMinor; "expense", "transfer_out" -> -it.amountMinor; else -> 0L }
        }
    }
    return AiData(
        prefs.currency, Dates.today(), accounts, balances, dao.allCategoryE(), dao.allBudgetE(), dao.allGoalE(), dao.allBillE(),
        dao.allInstalmentE(), dao.allRecurringE(), dao.allDebtE(),
        dao.allDebtPaymentE().groupBy { it.debtId }.mapValues { e -> e.value.sumOf { it.amountMinor } },
        dao.allGroupE(), dao.allMemberE(), txns,
        budgetDay = prefs.budgetDay,
    )
}

/** Applies one proposed change after checking it. Returns null on success or a short reason it was refused. */
suspend fun MainVm.applyAiAction(a: JSONObject): String? {
    val d = aiData()
    val cur = d.currency
    AiActions.problem(a, cur)?.let { return "This suggestion is not complete: $it." }

    val name = AiActions.text(a, "name")
    fun money(key: String = "amount") = AiActions.amount(a, key, cur)!!
    val date = AiActions.date(a) ?: d.today
    val at = if (date == d.today) System.currentTimeMillis() else Dates.startOfDay(date) + 12 * 3_600_000L
    val month = YearMonth.from(d.today)
    val key = Dates.ymKey(d.today)

    suspend fun tag(n: String, kind: String): CategoryE? {
        if (n.isBlank()) return null
        return repo.dao.allCategoryE().firstOrNull { it.kind == kind && it.name.equals(n, true) }
            ?: CategoryE(name = n.take(20), kind = kind, hue = Math.floorMod(n.lowercase().hashCode(), 360), icon = AiActions.guessIcon(n)).also { repo.saveCategory(it) }
    }
    /** The account that was named; otherwise the one used last; a Cash account is made if there is none. */
    suspend fun account(n: String): AccountE? {
        if (n.isNotBlank()) return d.accounts.named(n) { it.name }
        return d.accounts.firstOrNull { it.id == prefs.lastAccountId } ?: d.accounts.firstOrNull()
            ?: AccountE(name = "Cash", type = "cash", currency = cur).also { repo.saveAccount(it) }
    }
    fun noAccount(n: String) = "There is no account called $n."

    when (AiActions.type(a)) {
        "currency" -> {
            val code = AiActions.currencyCode(a)!!
            if (code != cur) {
                d.accounts.filter { it.currency == cur }.forEach { repo.saveAccount(it.copy(currency = code)) }
                edit { currency = code; rates = "{}" }
            }
        }
        "account" -> {
            val old = d.accounts.firstOrNull { it.name.equals(name, true) }
            val balance = a.optString("balance").replace(",", "").toDoubleOrNull()?.let { v -> (AiActions.minor(kotlin.math.abs(v), old?.currency ?: cur) ?: 0L) * if (v < 0) -1 else 1 }
            val kind = AiActions.text(a, "kind").takeIf { it in listOf("cash", "bank", "card", "wallet") }
            if (old == null) repo.saveAccount(AccountE(name = name, type = kind ?: "bank", currency = cur, openingMinor = balance ?: 0L))
            else repo.saveAccount(old.copy(type = kind ?: old.type, openingMinor = if (balance == null) old.openingMinor else old.openingMinor + balance - (d.balances[old.id] ?: old.openingMinor)))
        }
        "tag" -> tag(name, if (AiActions.text(a, "kind") == "income") "income" else "expense")
        "entry" -> {
            val kind = if (AiActions.text(a, "kind") == "income") "income" else "expense"
            val acct = account(AiActions.text(a, "account")) ?: return noAccount(AiActions.text(a, "account"))
            repo.addTxn(TxnE(accountId = acct.id, kind = kind, amountMinor = money(), categoryId = tag(AiActions.text(a, "tag"), kind)?.id,
                merchant = name, note = AiActions.text(a, "note"), occurredAt = at))
        }
        "transfer" -> {
            val from = d.accounts.named(AiActions.text(a, "from")) { it.name } ?: return noAccount(AiActions.text(a, "from"))
            val to = d.accounts.named(AiActions.text(a, "to")) { it.name } ?: return noAccount(AiActions.text(a, "to"))
            if (from.id == to.id || from.currency != to.currency) return "A transfer needs two different accounts in the same currency."
            repo.transfer(from.id, to.id, money(), AiActions.text(a, "note"), at)
        }
        "repeat" -> {
            val kind = if (AiActions.text(a, "kind") == "income") "income" else "expense"
            val acct = account(AiActions.text(a, "account")) ?: return noAccount(AiActions.text(a, "account"))
            val old = d.repeats.firstOrNull { it.merchant.equals(name, true) && it.kind == kind }
            val day = AiActions.day(a) ?: old?.dayOfMonth ?: 1
            val cat = tag(AiActions.text(a, "tag"), kind)?.id
            repo.saveRecurring(old?.copy(amountMinor = money(), dayOfMonth = day, categoryId = cat ?: old.categoryId)
                // A day already gone this month is not added after the fact.
                ?: RecurringE(accountId = acct.id, kind = kind, amountMinor = money(), categoryId = cat, merchant = name, dayOfMonth = day,
                    lastRunKey = if (day < d.today.dayOfMonth) key else 0, askFirst = kind == "income"))
        }
        "bill" -> {
            val old = d.bills.firstOrNull { it.name.equals(name, true) }
            val once = if (!a.optBoolean("once")) 0 else runCatching { YearMonth.parse(AiActions.text(a, "month")) }.getOrNull()?.let { it.year * 100 + it.monthValue } ?: key
            val day = AiActions.day(a) ?: old?.dueDay ?: 1
            repo.saveBill(old?.copy(amountMinor = money(), dueDay = day) ?: BillE(name = name, amountMinor = money(), dueDay = day, onceMonth = once))
        }
        "emi", "dps", "fdr" -> {
            val kind = AiActions.type(a)
            val old = d.plans.firstOrNull { it.kind == kind && it.name.equals(name, true) }
            val left = if (kind == "emi") AiActions.months(a, cur)!! else a.optInt("months")
            val rate = (a.optDouble("rate", 0.0).takeIf { !it.isNaN() && it in 0.0..100.0 } ?: 0.0)
            val paidNow = a.optBoolean("paid_this_month")
            val day = AiActions.day(a) ?: old?.dayOfMonth ?: 1
            // "months" is what is still to pay, so what was paid before stays counted.
            repo.saveInstalment(old?.copy(amountMinor = money(), months = old.paid + left, dayOfMonth = day)
                ?: InstalmentE(kind = kind, name = name, amountMinor = money(), months = left, dayOfMonth = day,
                    rateBp = if (kind == "emi") 0 else (rate * 100).toInt(), lastPaidMonth = if (paidNow) key else 0))
        }
        "tag_budget" -> {
            val cat = tag(AiActions.text(a, "tag"), "expense")!!
            repo.setCategoryBudget(cat.id, AiActions.monthly(a, cur, YearMonth.from(com.aevonex.pursio.engine.Period.of(d.today, d.budgetDay).start), d.budgetDay) ?: 0L, repo.dao.allBudgetE())
        }
        "budget" -> {
            val budgets = repo.dao.allBudgetE()
            val total = AiActions.amount(a, "amount", cur) ?: budgets.filter { it.categoryId != null }.sumOf { it.limitMinor }
            if (total <= 0) return "Add the tag limits first, then the budget."
            repo.setOverallBudget(total, budgets)
        }
        "goal" -> {
            val months = a.optInt("months", 0).takeIf { it in 1..600 }
            val deadline = months?.let { Dates.startOfDay(d.today.plusMonths(it.toLong())) }
            val old = d.goals.firstOrNull { it.name.equals(name, true) }
            repo.saveGoal(old?.copy(targetMinor = money("target"), deadline = deadline ?: old.deadline) ?: GoalE(name = name, targetMinor = money("target"), deadline = deadline))
        }
        "goal_save", "goal_withdraw" -> {
            val goal = d.goals.named(name) { it.name } ?: return "There is no goal called $name."
            val acct = account(AiActions.text(a, "account")) ?: return noAccount(AiActions.text(a, "account"))
            if (AiActions.type(a) == "goal_withdraw") repo.takeBack(goal.id, money(), acct.id)
            else if (repo.contribute(goal.id, money(), acct.id)) cheer.value = goal.copy(savedMinor = goal.savedMinor + money())
        }
        "debt" -> {
            val who = AiActions.text(a, "person")
            val due = AiActions.date(a, "due")?.let { Dates.startOfDay(it) }
            repo.saveDebt(DebtE(person = who, direction = if (AiActions.text(a, "direction") == "lent") "lent" else "borrowed", amountMinor = money(), dueDate = due))
        }
        "debt_payment" -> {
            val who = AiActions.text(a, "person")
            val debt = d.debts.filter { !it.settled }.named(who) { it.person } ?: return "There is no open debt with $who."
            val paid = d.debtPaid[debt.id] ?: 0L
            // A loan that moved money is paid back through the same account.
            val through = repo.dao.txnsWithId(com.aevonex.pursio.engine.DebtRows.principalId(debt.id)).firstOrNull()?.accountId
            repo.payDebt(debt, money().coerceAtMost(debt.amountMinor - paid), paid, accountId = through)
        }
        "pay", "skip" -> {
            val skip = AiActions.type(a) == "skip"
            val bill = d.bills.named(name) { it.name }
            if (bill != null) {
                if (!bill.dueIn(key)) return "${bill.name} is already dealt with this month."
                if (skip) repo.skipBill(bill) else repo.payBill(bill, (d.accounts.firstOrNull { it.id == bill.accountId } ?: account(""))!!.id)
            } else {
                val plan = d.plans.named(name) { it.name } ?: return "There is no bill or EMI called $name."
                if (skip) return "Only bills can be skipped."
                if (plan.paid >= plan.months || plan.lastPaidMonth == key) return "${plan.name} is already paid this month."
                repo.saveInstalment(plan.copy(paid = plan.paid + 1, lastPaidMonth = key))
                if (plan.kind == "emi") {
                    val acct = d.accounts.firstOrNull { it.id == plan.accountId } ?: account("")!!
                    repo.addTxn(TxnE(id = "fix:" + newId(), accountId = acct.id, kind = "expense", amountMinor = plan.amountMinor, categoryId = null,
                        merchant = plan.name, note = "Instalment ${plan.paid + 1} of ${plan.months}", occurredAt = System.currentTimeMillis()))
                }
            }
        }
        "group" -> {
            val others = a.optJSONArray("members")?.let { m -> (0 until m.length()).map { m.optString(it).trim() } }.orEmpty().filter { !it.equals("me", true) }
            val old = d.groups.firstOrNull { it.name.equals(name, true) }
            if (old == null) repo.addGroup(name, others)
            else others.filter { o -> d.members.none { it.groupId == old.id && it.name.equals(o, true) } }.forEach { repo.addMember(old.id, it) }
        }
        "split", "settle" -> {
            val g = d.groups.named(AiActions.text(a, "group")) { it.name } ?: return "There is no group called ${AiActions.text(a, "group")}."
            val members = d.members.filter { it.groupId == g.id }
            val me = members.firstOrNull { it.isMe }
            fun member(n: String) = if (n.isBlank() || n.equals("me", true) || n.equals("i", true)) me else members.named(n) { it.name }
            val acct = account(AiActions.text(a, "account")) ?: return noAccount(AiActions.text(a, "account"))
            if (AiActions.type(a) == "settle") {
                val from = member(AiActions.text(a, "from")) ?: return "${AiActions.text(a, "from")} is not in ${g.name}."
                val to = member(AiActions.text(a, "to")) ?: return "${AiActions.text(a, "to")} is not in ${g.name}."
                repo.settle(g.id, from.id, to.id, money(), acct.id, me?.id, at)
            } else {
                val payer = member(AiActions.text(a, "paid_by")) ?: return "${AiActions.text(a, "paid_by")} is not in ${g.name}."
                val named = a.optJSONArray("between")?.let { m -> (0 until m.length()).map { m.optString(it) } }.orEmpty()
                val between = if (named.isEmpty()) members else named.map { member(it) ?: return "$it is not in ${g.name}." }.distinct()
                val shares = between.map { it.id }.zip(BudgetEngine.allocate(money(), between.map { 1 })).toMap()
                repo.addSplitExpense(g.id, AiActions.text(a, "title").ifEmpty { "Shared cost" }, money(), payer.id, shares,
                    tag(AiActions.text(a, "tag"), "expense")?.id, acct.id, at, me?.id)
            }
        }
        "delete" -> {
            val what = AiActions.text(a, "what").lowercase()
            val missing = "There is no $what called $name."
            when (what) {
                "entry" -> repo.deleteTxn((AiActions.findEntry(a, d) ?: return "No entry matches that.").id)
                "bill" -> repo.deleteBill((d.bills.named(name) { it.name } ?: return missing).id)
                "emi", "dps", "fdr" -> repo.deleteInstalment((d.plans.named(name) { it.name } ?: return missing).id)
                "repeat" -> repo.deleteRecurring((d.repeats.named(name) { it.merchant } ?: return missing).id)
                "goal" -> repo.deleteGoal((d.goals.named(name) { it.name } ?: return missing).id)
                "debt" -> repo.deleteDebt((d.debts.named(name.ifEmpty { AiActions.text(a, "person") }) { it.person } ?: return missing).id)
                "tag" -> repo.deleteCategory((d.categories.named(name) { it.name } ?: return missing).id)
                "account" -> {
                    if (d.accounts.size < 2) return "The last account cannot be removed."
                    repo.archiveAccount((d.accounts.named(name) { it.name } ?: return missing).id)
                }
                "group" -> repo.deleteGroup((d.groups.named(name) { it.name } ?: return missing).id)
                else -> return "I do not know how to delete that."
            }
        }
        "rename" -> {
            val what = AiActions.text(a, "what").lowercase()
            val to = AiActions.text(a, "to")
            val missing = "There is no $what called $name."
            when (what) {
                "bill" -> repo.saveBill((d.bills.named(name) { it.name } ?: return missing).copy(name = to))
                "emi", "dps", "fdr" -> repo.saveInstalment((d.plans.named(name) { it.name } ?: return missing).copy(name = to))
                "repeat" -> repo.saveRecurring((d.repeats.named(name) { it.merchant } ?: return missing).copy(merchant = to))
                "goal" -> repo.saveGoal((d.goals.named(name) { it.name } ?: return missing).copy(name = to))
                "tag" -> repo.saveCategory((d.categories.named(name) { it.name } ?: return missing).copy(name = to.take(20)))
                "account" -> repo.saveAccount((d.accounts.named(name) { it.name } ?: return missing).copy(name = to))
                else -> return "I do not know how to rename that."
            }
        }
        "setting" -> {
            val value = AiActions.text(a, "value")
            when (AiActions.text(a, "key").lowercase()) {
                "theme" -> { val v = value.lowercase().takeIf { it in listOf("light", "dark", "system") } ?: return "The theme is light, dark or system."; edit { themeMode = v } }
                "name" -> edit { profileName = value }
                "reminder_days" -> { val v = value.toIntOrNull() ?: return "That is not a number of days."; edit { reminderDays = v } }
                else -> return "Change that in Settings."
            }
        }
    }
    return null
}
