package com.aevonex.pursio.ai

import com.aevonex.pursio.MainVm
import com.aevonex.pursio.core.Dates
import com.aevonex.pursio.core.Money
import com.aevonex.pursio.data.*
import org.json.JSONArray
import org.json.JSONObject
import java.math.BigDecimal
import java.math.RoundingMode

/**
 * Changes the AI may propose. The model only writes a block of JSON; nothing happens until the user taps Apply,
 * and every value is checked here before it touches the database (AI proposes, rules enforce).
 */
object AiActions {
    private const val OPEN = "<pursio-actions>"
    private const val CLOSE = "</pursio-actions>"
    private const val MAX_ACTIONS = 15

    fun help(currency: String, categories: List<String>) = """

You can also set things up for the user. When they describe income, bills, subscriptions, goals, debts or spending limits, or ask you to plan or set up their month, first reply in one or two short sentences, then add exactly one block:
$OPEN[ ...items... ]$CLOSE
Items (amounts are plain numbers in $currency with no symbol; day is 1 to 28):
{"type":"budget","amount":N}  monthly spending budget
{"type":"category_limit","category":"Food","amount":N}  monthly limit for one category
{"type":"goal","name":"Laptop","target":N,"months":N}  months is optional
{"type":"bill","name":"Rent","amount":N,"day":D}  bill due every month
{"type":"repeat","kind":"income" or "expense","name":"Salary","amount":N,"day":D}  repeating income or expense
{"type":"debt","direction":"lent" or "borrowed","person":"Sam","amount":N}
Existing categories: ${categories.joinToString(", ")}. Reuse these names for category_limit when one fits.
Rules: the user must tap Apply, so never say it is already done. Only add the block when there is something to add. If the user gives amounts in a currency other than $currency, say so and ask before adding the block."""

    /** The message text without the action block. */
    fun visible(text: String): String {
        val a = text.indexOf(OPEN); if (a < 0) return text
        val b = text.indexOf(CLOSE, a)
        return (text.substring(0, a) + if (b >= 0) text.substring(b + CLOSE.length) else "").trim()
    }

    fun parse(text: String): List<JSONObject> {
        val a = text.indexOf(OPEN); if (a < 0) return emptyList()
        val b = text.indexOf(CLOSE, a).takeIf { it > a } ?: return emptyList()
        return runCatching {
            val arr = JSONArray(text.substring(a + OPEN.length, b).trim())
            (0 until minOf(arr.length(), MAX_ACTIONS)).mapNotNull { arr.optJSONObject(it) }
        }.getOrDefault(emptyList())
    }

    /** Returns the message text with item [index] marked as applied. */
    fun markDone(text: String, index: Int): String {
        val items = parse(text); if (index !in items.indices) return text
        items[index].put("done", true)
        val a = text.indexOf(OPEN); val b = text.indexOf(CLOSE, a)
        return text.substring(0, a + OPEN.length) + JSONArray(items).toString() + text.substring(b)
    }

    fun isDone(a: JSONObject) = a.optBoolean("done", false)

    fun minor(v: Double, currency: String): Long? {
        if (v.isNaN() || v <= 0 || v > 1_000_000_000.0) return null
        return BigDecimal(v).movePointRight(Money.digits(currency)).setScale(0, RoundingMode.HALF_UP).toLong().takeIf { it > 0 }
    }

    private fun name(a: JSONObject, key: String) = a.optString(key).trim().take(40)

    fun title(a: JSONObject, cur: String): String {
        val amt = minor(a.optDouble("amount", a.optDouble("target", 0.0)), cur)?.let { Money.format(it, cur) } ?: "?"
        return when (a.optString("type")) {
            "budget" -> "Monthly budget $amt"
            "category_limit" -> "${name(a, "category")} limit $amt a month"
            "goal" -> "Goal: ${name(a, "name")}, $amt" + (a.optInt("months", 0).takeIf { it > 0 }?.let { " in $it months" } ?: "")
            "bill" -> "Bill: ${name(a, "name")}, $amt on the ${a.optInt("day")}th"
            "repeat" -> (if (a.optString("kind") == "income") "Monthly income: " else "Monthly expense: ") + "${name(a, "name")}, $amt on the ${a.optInt("day")}th"
            "debt" -> (if (a.optString("direction") == "lent") "${name(a, "person")} owes you $amt" else "You owe ${name(a, "person")} $amt")
            else -> "Unknown suggestion"
        }
    }
}

/** Applies one proposed change after validating it. Returns null on success or a short reason it was refused. */
suspend fun MainVm.applyAiAction(a: JSONObject): String? {
    val cur = settings.value.currency
    val type = a.optString("type")
    fun amt(key: String = "amount") = AiActions.minor(a.optDouble(key, 0.0), cur)
    val nm = a.optString("name").trim().take(40)
    val day = a.optInt("day", 0)
    return when (type) {
        "budget" -> { val m = amt() ?: return "The amount is not valid."; repo.setOverallBudget(m, budgets.value); null }
        "category_limit" -> {
            val m = amt() ?: return "The amount is not valid."
            val want = a.optString("category").trim().take(40).ifBlank { return "No category given." }
            val cat = categories.value.firstOrNull { it.kind == "expense" && it.name.equals(want, true) }
                ?: CategoryE(name = want, kind = "expense", hue = 210, icon = "other").also { repo.saveCategory(it) }
            repo.setCategoryBudget(cat.id, m, budgets.value); null
        }
        "goal" -> {
            if (nm.isBlank()) return "The goal has no name."
            val m = amt("target") ?: return "The amount is not valid."
            val months = a.optInt("months", 0).takeIf { it in 1..240 }
            repo.saveGoal(GoalE(name = nm, targetMinor = m, deadline = months?.let { Dates.startOfDay(Dates.today().plusMonths(it.toLong())) })); null
        }
        "bill" -> {
            if (nm.isBlank()) return "The bill has no name."
            val m = amt() ?: return "The amount is not valid."
            if (day !in 1..28) return "The due day must be 1 to 28."
            repo.saveBill(BillE(name = nm, amountMinor = m, dueDay = day)); null
        }
        "repeat" -> {
            if (nm.isBlank()) return "It has no name."
            val m = amt() ?: return "The amount is not valid."
            if (day !in 1..28) return "The day must be 1 to 28."
            val kind = if (a.optString("kind") == "income") "income" else "expense"
            val acct = accounts.value.firstOrNull() ?: return "Add an account first."
            repo.saveRecurring(RecurringE(accountId = acct.id, kind = kind, amountMinor = m, categoryId = null, merchant = nm, dayOfMonth = day)); null
        }
        "debt" -> {
            val who = a.optString("person").trim().take(40).ifBlank { return "No person given." }
            val m = amt() ?: return "The amount is not valid."
            repo.saveDebt(DebtE(person = who, direction = if (a.optString("direction") == "lent") "lent" else "borrowed", amountMinor = m)); null
        }
        else -> "I do not know how to apply that."
    }
}
