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
{"type":"category_limit","category":"Food","amount":N}  monthly limit for one category; a category that does not exist yet is created
{"type":"goal","name":"Laptop","target":N,"months":N}  months is optional
{"type":"bill","name":"Rent","amount":N,"day":D}  bill due every month
{"type":"repeat","kind":"income" or "expense","name":"Salary","amount":N,"day":D}  repeating income or expense
{"type":"debt","direction":"lent" or "borrowed","person":"Sam","amount":N}
Existing categories: ${categories.joinToString(", ")}. Reuse these names for category_limit when one fits; invent a new name only when none of them does.

Rules:
- NEVER say you have done, updated, created, set or saved anything. Nothing happens until the user taps Apply. Say what you are proposing: "Here is a plan to review", not "I have updated your limits".
- When the user describes a whole month (what comes in and what goes out), ALWAYS include a {"type":"budget"} item: their income minus the repeating costs and anything they are putting aside. It is the one figure the home screen is built around, and a plan without it leaves the app still asking them to set a budget.
- Propose without being asked. If the user tells you their salary and their costs, do not just do the arithmetic and stop: reply with the figure AND the block that sets it up. Being told the numbers IS the request.
- When the user changes a figure you suggested before ("make transport 2400 instead"), you must send a COMPLETE new block containing that item with the new amount. A reply on its own changes nothing, and the earlier block cannot be edited. Re-send every item that still applies, not only the changed one.
- Only add the block when there is genuinely nothing to set up, leave it out entirely.
- Keep it to the things the user actually mentioned. Do not invent bills or limits they never described.
- If the user gives amounts in a currency other than $currency, say so and ask before adding the block.
- Keep the lead sentences short. The block is what matters, and a long preamble risks the reply being cut off before the block is finished."""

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

    /** 1st, 2nd, 3rd, 4th... The old code appended "th" to everything and said "the 1th". */
    private fun ordinal(d: Int): String {
        val suffix = if (d % 100 in 11..13) "th" else when (d % 10) {
            1 -> "st"; 2 -> "nd"; 3 -> "rd"; else -> "th"
        }
        return "$d$suffix"
    }

    /**
     * Whether the reply tried to suggest changes at all.
     *
     * [parse] cannot tell "there was nothing to suggest" apart from "the suggestion was truncated
     * or malformed", and both came back as an empty list while [visible] had already stripped the
     * block out of the text. The result was a reply that confidently said it had set something up,
     * with no card under it and nothing anywhere saying the block had been dropped.
     */
    fun hadBlock(text: String) = text.contains(OPEN)


    /** A sensible icon for a category the assistant named in chat; "other" when nothing fits. */
    fun guessIcon(name: String): String {
        val n = name.lowercase()
        val map = listOf(
            "food" to listOf("food", "grocer", "meal", "lunch", "dinner", "eat", "restaurant"),
            "coffee" to listOf("coffee", "tea", "cafe", "snack"),
            "bus" to listOf("transport", "travel", "bus", "train", "metro", "commute", "fare", "ride"),
            "car" to listOf("car", "fuel", "petrol", "parking", "taxi", "uber"),
            "bill" to listOf("bill", "utility", "electric", "water", "emi", "loan", "insurance"),
            "home" to listOf("rent", "home", "house", "mortgage"),
            "fitness" to listOf("gym", "fitness", "sport", "yoga", "workout"),
            "health" to listOf("health", "medic", "doctor", "pharmacy", "hospital", "dental"),
            "phone" to listOf("phone", "mobile", "recharge"),
            "wifi" to listOf("internet", "wifi", "broadband", "data"),
            "fun" to listOf("fun", "entertain", "movie", "cinema", "outing"),
            "music" to listOf("music", "subscription", "stream"),
            "game" to listOf("game", "gaming"),
            "edu" to listOf("edu", "school", "college", "tuition", "course", "class"),
            "book" to listOf("book", "read"),
            "bag" to listOf("shop", "cloth", "apparel", "fashion"),
            "cart" to listOf("cart", "market", "supermarket"),
            "gift" to listOf("gift", "present", "charity", "donat"),
            "pets" to listOf("pet", "dog", "cat"),
            "kids" to listOf("kid", "child", "baby"),
            "savings" to listOf("saving", "emergency", "fund", "invest"),
            "work" to listOf("work", "office", "business"),
        )
        return map.firstOrNull { (_, keys) -> keys.any { it in n } }?.first ?: "other"
    }

    fun title(a: JSONObject, cur: String): String {
        val amt = minor(a.optDouble("amount", a.optDouble("target", 0.0)), cur)?.let { Money.format(it, cur) } ?: "?"
        return when (a.optString("type")) {
            "budget" -> "Monthly budget $amt"
            "category_limit" -> "${name(a, "category")} limit $amt a month"
            "goal" -> "Goal: ${name(a, "name")}, $amt" + (a.optInt("months", 0).takeIf { it > 0 }?.let { " in $it months" } ?: "")
            "bill" -> "Bill: ${name(a, "name")}, $amt on the ${ordinal(a.optInt("day"))}"
            "repeat" -> (if (a.optString("kind") == "income") "Monthly income: " else "Monthly expense: ") + "${name(a, "name")}, $amt on the ${ordinal(a.optInt("day"))}"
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
                ?: CategoryE(
                    name = want, kind = "expense",
                    // Spread new categories around the wheel instead of making every one the same
                    // blue, and guess an icon from the name, so a category the assistant created
                    // looks like one the user made rather than another identical grey circle.
                    hue = kotlin.math.abs(want.lowercase().hashCode() % 360),
                    icon = AiActions.guessIcon(want),
                ).also { repo.saveCategory(it) }
            repo.setCategoryBudget(cat.id, m, budgets.value); null
        }
        "goal" -> {
            if (nm.isBlank()) return "The goal has no name."
            val m = amt("target") ?: return "The amount is not valid."
            val months = a.optInt("months", 0).takeIf { it in 1..240 }
            // Applying the same suggestion twice must not add a second copy: an item with the
            // same name is updated in place, keeping what is already saved in it.
            val dl = months?.let { Dates.startOfDay(Dates.today().plusMonths(it.toLong())) }
            val old = goals.value.firstOrNull { it.name.equals(nm, true) }
            repo.saveGoal(old?.copy(targetMinor = m, deadline = dl ?: old.deadline) ?: GoalE(name = nm, targetMinor = m, deadline = dl)); null
        }
        "bill" -> {
            if (nm.isBlank()) return "The bill has no name."
            val m = amt() ?: return "The amount is not valid."
            if (day !in 1..28) return "The due day must be 1 to 28."
            val old = bills.value.firstOrNull { it.name.equals(nm, true) }
            repo.saveBill(old?.copy(amountMinor = m, dueDay = day) ?: BillE(name = nm, amountMinor = m, dueDay = day)); null
        }
        "repeat" -> {
            if (nm.isBlank()) return "It has no name."
            val m = amt() ?: return "The amount is not valid."
            if (day !in 1..28) return "The day must be 1 to 28."
            val kind = if (a.optString("kind") == "income") "income" else "expense"
            val acct = accounts.value.firstOrNull() ?: return "Add an account first."
            val old = recurring.value.firstOrNull { it.merchant.equals(nm, true) && it.kind == kind }
            repo.saveRecurring(old?.copy(amountMinor = m, dayOfMonth = day) ?: RecurringE(accountId = acct.id, kind = kind, amountMinor = m, categoryId = null, merchant = nm, dayOfMonth = day)); null
        }
        "debt" -> {
            val who = a.optString("person").trim().take(40).ifBlank { return "No person given." }
            val m = amt() ?: return "The amount is not valid."
            repo.saveDebt(DebtE(person = who, direction = if (a.optString("direction") == "lent") "lent" else "borrowed", amountMinor = m)); null
        }
        else -> "I do not know how to apply that."
    }
}
