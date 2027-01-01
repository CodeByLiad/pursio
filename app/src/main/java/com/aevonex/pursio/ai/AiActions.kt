package com.aevonex.pursio.ai

import com.aevonex.pursio.core.Dates
import com.aevonex.pursio.core.Money
import com.aevonex.pursio.data.TxnE
import org.json.JSONArray
import org.json.JSONObject
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

/**
 * Changes the AI may propose. The model only says what the user wants as a list of items; the app reads it,
 * checks it, does every calculation itself and changes nothing until the user taps Apply.
 * Everything here is free of Android so it can be tested; applying the items is in AiApply.kt.
 */
object AiActions {
    private const val OPEN = "<pursio-actions>"
    private const val CLOSE = "</pursio-actions>"
    private const val MAX_ACTIONS = 40

    /** Shown when part of a reply's list was lost. */
    const val INCOMPLETE = "\u26a0 The reply was cut off, so some changes may be missing. Ask for the rest."

    /** What the model is told it can do. [AiData.forModel] is sent with it. */
    fun help(currency: String) = """

You run this app for the user. Anything they want added, changed, paid, saved or removed, you express as items in one block:
$OPEN[ {...}, {...} ]$CLOSE
The app shows each item with an Apply button, does all the arithmetic and shows the totals itself.

Items. Amounts are plain numbers in the app currency ($currency unless you change it), no symbols or commas. "day" is 1 to 28, dates are YYYY-MM-DD. Leave out any field the user did not give; never invent one.
Setup
{"type":"currency","code":"BDT"}
{"type":"account","name":"bKash","kind":"cash|bank|card|wallet","balance":N}   creates it, or corrects the balance of an existing one
{"type":"tag","name":"Lunch","kind":"expense|income"}
Money that happened
{"type":"entry","kind":"expense|income","amount":N,"tag":"Food","name":"shop or person","note":"","date":"","account":""}
{"type":"transfer","from":"Bank","to":"Cash","amount":N,"date":""}
Receipt photos
{"type":"receipt","shop":"","date":"","total":N,"account":"","lines":[{"name":"rice","amount":N,"tag":"Groceries"}]}
For a picture of a receipt send one "receipt" item: every printed line with its own price and the tag it belongs to (use the existing tags where they fit), and "total" as the amount actually paid. Do not add anything up and do not add a currency item because of a receipt. If the picture cannot be read, say so and send no block.
Every month
{"type":"repeat","kind":"income|expense","name":"Salary","amount":N,"day":D,"tag":"","account":""}
{"type":"bill","name":"Internet","amount":N,"day":D,"once":false}   once=true for a single future payment, with "month":"YYYY-MM"
{"type":"emi","name":"Phone","amount":N,"months":M,"remaining":R,"day":D,"paid_this_month":false}   any loan or instalment. amount = each month. Give "months" (payments still to make) or "remaining" (money still owed)
{"type":"dps","name":"City DPS","amount":N,"months":M,"rate":percent}
{"type":"fdr","name":"FDR","amount":N,"months":M,"rate":percent}
Budget
{"type":"tag_budget","tag":"Food","amount":N,"per":"month|week|day","days":["sun","mon","tue","wed","thu"]}   give the amount exactly as the user said it with "per"; the app multiplies. "days" only with per=day, for costs on certain weekdays. amount 0 removes the limit
{"type":"budget"}   the monthly spending budget; the app adds up the tag budgets. Add "amount" only if the user states a total
Saving and owing
{"type":"goal","name":"Laptop","target":N,"months":M}
{"type":"goal_save","name":"Laptop","amount":N,"account":""}
{"type":"goal_withdraw","name":"Laptop","amount":N,"account":""}
{"type":"debt","direction":"lent|borrowed","person":"Sam","amount":N,"due":""}   only money between the user and a person or lender that has no monthly instalment
{"type":"debt_payment","person":"Sam","amount":N}
{"type":"pay","name":"Internet"}   this month's bill or EMI was paid
{"type":"skip","name":"Internet"}   skip this month's bill
Shared costs
{"type":"group","name":"Trip","members":["Rahim","Karim"]}
{"type":"split","group":"Trip","title":"Dinner","amount":N,"paid_by":"Me","between":["Me","Rahim"],"account":""}
{"type":"settle","group":"Trip","from":"Rahim","to":"Me","amount":N}
Changes
{"type":"delete","what":"entry|bill|emi|repeat|goal|debt|tag|account|group","name":"","amount":N,"date":""}   for an entry give what you know: name, amount, date
{"type":"rename","what":"bill|emi|repeat|goal|tag|account","name":"old","to":"new"}
{"type":"setting","key":"theme","value":"light|dark|system"}   other keys: "name" (the user's name), "reminder_days"

How to work:
- Read the whole message. Every fact in it must end up in an item: each income, cost, loan, instalment, goal and preference. Messages are often typed by voice: fix obvious mistakes, "30k" is 30000, 1 lakh is 100000, 1 crore is 10000000.
- One thing, one item. A loan or purchase on instalments is only "emi": not also a bill or a debt. Money "left to pay" on an instalment is its "remaining".
- A cost per day or on office days is a tag_budget with "per":"day" and "days". Never turn it into a monthly figure yourself.
- Income that arrives every month is "repeat" with kind income.
- When you propose tag budgets, also add {"type":"budget"}.
- Never do sums or state totals or what is left over: the app shows them under your list. Just say what you are proposing, in one or two short sentences.
- NEVER say you have done, added or saved anything. Nothing happens until the user taps Apply.
- If the user names a currency different from the app currency, add the currency item. Do not ask and do not convert.
- To change something listed in the current set-up, send the same item with the same name. To change a suggestion that is not applied yet, send the whole corrected block again.
- Ask one short question only when an amount or a name you need is truly missing; still send the items you can.
- The app lock, PIN, API key, backups, notification permissions and erasing data can only be changed by the user in Settings.
- No block when there is nothing to change."""

    // ---- reading replies

    private fun blockStart(text: String) = text.indexOf(OPEN)

    /** The message text without the item list. */
    fun visible(text: String): String {
        val a = blockStart(text); if (a < 0) return text
        val b = text.indexOf(CLOSE, a)
        val tail = if (b >= 0) text.substring(b + CLOSE.length) else if (text.endsWith(AiClient.TRUNCATED)) AiClient.TRUNCATED else ""
        return (text.substring(0, a).trimEnd().removeSuffix("```json").removeSuffix("```").trimEnd() + "\n\n" + tail.trim().removePrefix("```").trim()).trim()
    }

    /**
     * Every complete {...} in the list. One bad or half-written item does not lose the others,
     * and a missing closing tag, code fence or trailing comma does not matter.
     */
    fun parse(text: String): List<JSONObject> {
        val a = blockStart(text); if (a < 0) return emptyList()
        val b = text.indexOf(CLOSE, a).let { if (it < 0) text.length else it }
        return objects(text.substring(a + OPEN.length, b)).take(MAX_ACTIONS)
    }

    private fun objects(s: String): List<JSONObject> {
        val out = ArrayList<JSONObject>()
        var depth = 0; var start = -1; var inString = false; var escaped = false
        s.forEachIndexed { i, c ->
            when {
                escaped -> escaped = false
                inString -> if (c == '\\') escaped = true else if (c == '"') inString = false
                c == '"' -> inString = depth > 0
                c == '{' -> { if (depth++ == 0) start = i }
                c == '}' && depth > 0 -> if (--depth == 0) runCatching { JSONObject(s.substring(start, i + 1)) }.getOrNull()?.let { if (it.has("type")) out.add(it) }
            }
        }
        return out
    }

    /** Whether the reply tried to suggest changes at all, so a list nobody could read is never silent. */
    fun hadBlock(text: String) = text.contains(OPEN)

    /** True when the list was started and never closed, or the service ran out of room. */
    fun incomplete(text: String): Boolean = hadBlock(text) && (text.indexOf(CLOSE, blockStart(text)) < 0 || text.contains(AiClient.TRUNCATED))

    private fun block(items: List<JSONObject>) = OPEN + JSONArray(items).toString() + CLOSE

    /**
     * The reply as it is stored: the words, then a clean list. Tag budgets without a monthly budget
     * get one added, so the home screen is never left asking for it.
     */
    fun normalize(reply: String, currency: String = "USD"): String {
        if (!hadBlock(reply)) return reply
        val read = parse(reply)
        if (read.isEmpty()) return reply
        val (items, remarks) = receipts(read, currencyAfter(read, currency))
        val all = if (items.any { type(it) == "tag_budget" } && items.none { type(it) == "budget" }) items + JSONObject().put("type", "budget") else items
        val words = (listOf(visible(reply).replace(AiClient.TRUNCATED.trim(), "").trim()) + remarks).filter { it.isNotEmpty() }.joinToString("\n")
        return words + "\n" + block(all) + if (incomplete(reply)) "\n" + INCOMPLETE else ""
    }

    /**
     * Turns each receipt into one expense per tag. The app adds the lines up: a small gap to the printed total
     * (tax, discount) goes to the biggest tag, and a large one means the lines were misread, so the total is kept
     * as a single expense. The second value says what was done, for the user.
     */
    fun receipts(items: List<JSONObject>, currency: String): Pair<List<JSONObject>, List<String>> {
        val remarks = ArrayList<String>()
        val out = items.flatMap { r ->
            if (type(r) != "receipt" || problem(r, currency) != null) return@flatMap listOf(r)
            val lines = r.optJSONArray("lines")?.let { l -> (0 until l.length()).mapNotNull { l.optJSONObject(it) } }.orEmpty()
                .mapNotNull { line -> amount(line, "amount", currency)?.let { Triple(text(line, "tag").ifEmpty { "Other" }, it, text(line, "name")) } }
            val groups = lines.groupBy { it.first.lowercase() }.values
                .map { g -> g.first().first to g.sumOf { it.second } }.sortedByDescending { it.second }
            val sum = groups.sumOf { it.second }
            val total = amount(r, "total", currency) ?: sum
            val gap = total - sum
            fun entry(tag: String, minor: Long, note: String) = JSONObject().put("type", "entry").put("kind", "expense").put("amount", Money.plain(minor, currency))
                .put("tag", tag).put("name", text(r, "shop")).put("note", note).put("date", text(r, "date")).put("account", text(r, "account"))
            fun names(tag: String) = lines.filter { it.first.equals(tag, true) }.map { it.third }.filter { it.isNotEmpty() }.joinToString(", ")
            when {
                groups.isEmpty() -> listOf(entry("Other", total, ""))
                kotlin.math.abs(gap) > total / 4 || groups.first().second + gap <= 0 -> {
                    remarks += "The lines did not add up to the total of ${Money.format(total, currency)}, so it is one expense."
                    listOf(entry(groups.first().first, total, ""))
                }
                else -> {
                    if (gap != 0L) remarks += "The lines add up to ${Money.format(sum, currency)} and the total is ${Money.format(total, currency)}. The difference went into ${groups.first().first}."
                    groups.mapIndexed { i, (tag, minor) -> entry(tag, if (i == 0) minor + gap else minor, names(tag)) }
                }
            }
        }
        return out to remarks
    }

    /** What the model said before, with its list, so it can correct or add to it. */
    fun forHistory(text: String): String {
        val items = parse(text)
        return if (items.isEmpty()) visible(text) else visible(text) + "\n" + block(items)
    }

    /** Returns the message text with item [index] marked as applied. */
    /** [label] keeps the row's wording when applying it removes what the wording was read from. */
    fun markDone(text: String, index: Int, label: String? = null): String {
        val items = parse(text); if (index !in items.indices) return text
        items[index].put("done", true)
        if (label != null) items[index].put("label", label)
        val a = blockStart(text); val b = text.indexOf(CLOSE, a)
        return text.substring(0, a) + block(items) + if (b < 0) "" else text.substring(b + CLOSE.length)
    }

    fun isDone(a: JSONObject) = a.optBoolean("done", false)
    fun type(a: JSONObject) = a.optString("type").trim().lowercase()
    /** Removing things is never part of "Apply all". */
    fun isDelete(a: JSONObject) = type(a) == "delete"

    /** The order "Apply all" works in: currency and accounts first, the budget total after its tags, removals last. */
    fun rank(a: JSONObject) = when (type(a)) {
        "currency" -> 0; "account", "tag", "group" -> 1; "goal", "debt", "repeat", "bill", "emi", "dps", "fdr" -> 2
        "tag_budget" -> 3; "budget" -> 4; "rename" -> 6; "delete" -> 7; else -> 5
    }

    // ---- values

    fun minor(v: Double, currency: String): Long? {
        if (v.isNaN() || v <= 0 || v > 1_000_000_000.0) return null
        return BigDecimal.valueOf(v).movePointRight(Money.digits(currency)).setScale(0, RoundingMode.HALF_UP).toLong().takeIf { it > 0 }
    }

    /** An amount given as a number or as text such as "5,404.67". */
    fun amount(a: JSONObject, key: String, currency: String): Long? =
        a.optString(key).replace(",", "").trim().toDoubleOrNull()?.let { minor(it, currency) }

    fun text(a: JSONObject, key: String) = a.optString(key).trim().let { if (it.equals("null", true)) "" else it.take(40) }
    fun day(a: JSONObject): Int? = a.optInt("day", 0).takeIf { it in 1..31 }?.coerceAtMost(28)
    fun date(a: JSONObject, key: String = "date"): LocalDate? = runCatching { LocalDate.parse(text(a, key)) }.getOrNull()
    fun currencyCode(a: JSONObject): String? = text(a, "code").uppercase().takeIf { c -> c.length == 3 && runCatching { java.util.Currency.getInstance(c) }.isSuccess }

    /** The currency the list will be in once applied. */
    fun currencyAfter(items: List<JSONObject>, current: String) = items.firstOrNull { type(it) == "currency" }?.let(::currencyCode) ?: current

    private val weekdays = DayOfWeek.entries.associateBy { it.name.take(3) }
    fun days(a: JSONObject): Set<DayOfWeek> = a.optJSONArray("days")?.let { arr -> (0 until arr.length()).mapNotNull { weekdays[arr.optString(it).trim().take(3).uppercase()] }.toSet() }.orEmpty()

    /** How many times in [month] a cost "per day" on [days] happens; every day when none are named. */
    fun timesIn(month: YearMonth, days: Set<DayOfWeek>, startDay: Int = 1): Int {
        // The budget month may start on salary day rather than the 1st.
        val start = month.atDay(startDay.coerceIn(1, 28))
        val length = java.time.temporal.ChronoUnit.DAYS.between(start, start.plusMonths(1)).toInt()
        return if (days.isEmpty()) length else (0 until length).count { start.plusDays(it.toLong()).dayOfWeek in days }
    }

    /** A tag budget turned into this month's figure: per day and per week are multiplied out by the app. */
    fun monthly(a: JSONObject, currency: String, month: YearMonth, startDay: Int = 1): Long? {
        val each = amount(a, "amount", currency) ?: return null
        return when (text(a, "per").lowercase()) {
            "day" -> each * timesIn(month, days(a), startDay)
            "week" -> BigDecimal.valueOf(each).multiply(BigDecimal.valueOf(timesIn(month, emptySet(), startDay).toLong())).divide(BigDecimal.valueOf(7), 0, RoundingMode.HALF_UP).toLong()
            else -> each
        }
    }

    /** Payments still to make on an instalment, from "months" or from the money still owed. */
    fun months(a: JSONObject, currency: String): Int? {
        a.optInt("months", 0).takeIf { it in 1..600 }?.let { return it }
        val each = amount(a, "amount", currency) ?: return null
        val left = amount(a, "remaining", currency) ?: return null
        return ((left + each - 1) / each).toInt().takeIf { it in 1..600 }
    }

    /** The entry a "delete" talks about: the newest one that matches everything that was said. */
    fun findEntry(a: JSONObject, d: AiData): TxnE? {
        val name = text(a, "name"); val amt = amount(a, "amount", d.currency); val on = date(a)
        if (name.isEmpty() && amt == null) return null
        // Debt and split money is changed where it belongs, or the record and the account would disagree.
        return d.txns.filter { t ->
            !com.aevonex.pursio.engine.DebtRows.isDebtTxn(t.id) && !t.id.startsWith("sp-") && !t.id.startsWith("st-") &&
            (amt == null || t.amountMinor == amt) && (on == null || Dates.toDate(t.occurredAt) == on) &&
                (name.isEmpty() || t.merchant.contains(name, true) || t.note.contains(name, true) || d.categories.firstOrNull { it.id == t.categoryId }?.name.equals(name, true))
        }.maxByOrNull { it.occurredAt }
    }

    // ---- checking

    /** Why an item cannot be used, or null. Only what the item itself lacks: names are looked up when applying. */
    fun problem(a: JSONObject, currency: String): String? {
        fun need(key: String) = if (text(a, key).isEmpty()) "\"$key\" is missing" else null
        fun money(key: String = "amount") = if (amount(a, key, currency) == null) "\"$key\" must be a number above zero" else null
        return when (type(a)) {
            "currency" -> if (currencyCode(a) == null) "\"code\" must be a 3 letter currency code" else null
            "account", "tag", "pay", "skip" -> need("name")
            "entry", "budget" -> if (type(a) == "budget" && !a.has("amount")) null else money()
            "transfer" -> need("from") ?: need("to") ?: money()
            "repeat", "bill" -> need("name") ?: money()
            "emi" -> need("name") ?: money() ?: if (months(a, currency) == null) "give \"months\" or \"remaining\"" else null
            "dps", "fdr" -> need("name") ?: money() ?: if (a.optInt("months", 0) !in 1..600) "\"months\" is missing" else null
            "tag_budget" -> need("tag") ?: if (a.optString("amount").trim().toDoubleOrNull() == 0.0) null else money()
            "goal" -> need("name") ?: money("target")
            "goal_save", "goal_withdraw" -> need("name") ?: money()
            "debt", "debt_payment" -> need("person") ?: money()
            "group" -> need("name")
            "split" -> need("group") ?: money()
            "settle" -> need("group") ?: need("from") ?: need("to") ?: money()
            "delete" -> need("what")
            "rename" -> need("what") ?: need("name") ?: need("to")
            "setting" -> need("key") ?: need("value")
            "receipt" -> if ((a.optJSONArray("lines")?.length() ?: 0) == 0) money("total") else null
            else -> "unknown type \"${type(a)}\""
        }
    }

    /** The problems in a reply, worded so they can be sent back to the model. Empty when all is well. */
    fun problems(reply: String, currency: String): List<String> {
        if (!hadBlock(reply)) return emptyList()
        val items = parse(reply)
        if (items.isEmpty()) return listOf("the list could not be read as JSON")
        val cur = currencyAfter(items, currency)
        return items.mapNotNull { a -> problem(a, cur)?.let { "$a : $it" } }
    }

    // ---- describing

    /** One row on the suggestion card. [cur] is the currency the whole list will be in. */
    fun title(a: JSONObject, d: AiData, cur: String): String {
        problem(a, cur)?.let { return "Cannot use this: $it" }
        fun money(minor: Long?) = minor?.let { Money.format(it, cur) } ?: "?"
        val amt = money(amount(a, "amount", cur))
        val name = text(a, "name")
        val on = day(a)?.let { " on the ${Dates.ordinal(it)}" }
        val from = text(a, "account").let { if (it.isEmpty()) "" else " ($it)" }
        val date = date(a)?.let { ", $it" } ?: ""
        return when (type(a)) {
            "currency" -> "Currency: ${currencyCode(a)}. Numbers stay the same, nothing is converted"
            "account" -> "Account: $name" + (a.optString("balance").toDoubleOrNull()?.let { ", balance ${if (it == 0.0) money(0) else (if (it < 0) "\u2212" else "") + money(minor(kotlin.math.abs(it), cur))}" } ?: "")
            "tag" -> "New tag: $name"
            "entry" -> (if (text(a, "kind") == "income") "Income " else "Expense ") + amt + listOf(text(a, "tag"), name).filter { it.isNotEmpty() }.joinToString(", ").let { if (it.isEmpty()) "" else ": $it" } + date + from
            "transfer" -> "Move $amt from ${text(a, "from")} to ${text(a, "to")}$date"
            "repeat" -> (if (text(a, "kind") == "income") "Monthly income: " else "Monthly expense: ") + "$name, $amt" + (on ?: " on the 1st (no day given)")
            "bill" -> "Bill: $name, $amt" + (on ?: " on the 1st (no day given)") + if (a.optBoolean("once")) ", once" else ""
            "emi" -> {
                val n = months(a, cur)!!
                val each = amount(a, "amount", cur)!!
                val left = amount(a, "remaining", cur)
                "EMI: $name, $amt \u00d7 $n months" + (on ?: "") +
                    if (left != null && left < each * n) ". You said ${money(left)} is left, so the last payment is ${money(left - each * (n - 1))}; the app counts it as $amt" else ""
            }
            "dps" -> "DPS: $name, $amt a month for ${a.optInt("months")} months"
            "fdr" -> "FDR: $name, $amt for ${a.optInt("months")} months"
            "tag_budget" -> {
                val month = YearMonth.from(com.aevonex.pursio.engine.Period.of(d.today, d.budgetDay).start)
                val total = monthly(a, cur, month, d.budgetDay)
                val tag = text(a, "tag")
                if (total == null) "Remove the $tag limit" else when (text(a, "per").lowercase()) {
                    "day" -> "$tag ${money(total)} this month ($amt \u00d7 ${timesIn(month, days(a), d.budgetDay)} days)"
                    "week" -> "$tag ${money(total)} this month ($amt a week)"
                    else -> "$tag limit ${money(total)} a month"
                }
            }
            "budget" -> if (a.has("amount")) "Monthly budget $amt" else "Monthly budget: the total of your tag limits"
            "goal" -> "Goal: $name, ${money(amount(a, "target", cur))}" + (a.optInt("months", 0).takeIf { it > 0 }?.let { " in $it months" } ?: "")
            "goal_save" -> "Save $amt for $name$from"
            "goal_withdraw" -> "Take $amt back from $name$from"
            "debt" -> if (text(a, "direction") == "lent") "${text(a, "person")} owes you $amt" else "You owe ${text(a, "person")} $amt"
            "debt_payment" -> "Payment of $amt with ${text(a, "person")}"
            "pay" -> "Mark $name paid this month"
            "skip" -> "Skip $name this month"
            "group" -> "Split group: $name" + (a.optJSONArray("members")?.let { m -> " with " + (0 until m.length()).joinToString(", ") { m.optString(it) } } ?: "")
            "split" -> "Split $amt in ${text(a, "group")}" + text(a, "title").let { if (it.isEmpty()) "" else ": $it" }
            "settle" -> "${text(a, "from")} paid ${text(a, "to")} $amt in ${text(a, "group")}"
            "delete" -> if (text(a, "what") == "entry") findEntry(a, d)?.let { "Delete entry: ${money(it.amountMinor)} ${it.merchant.ifBlank { d.categories.firstOrNull { c -> c.id == it.categoryId }?.name ?: "" }}, ${Dates.toDate(it.occurredAt)}" } ?: "Delete an entry (no match found)"
                else "Delete ${text(a, "what")}: $name"
            "rename" -> "Rename ${text(a, "what")} $name to ${text(a, "to")}"
            "setting" -> "Set ${text(a, "key").replace('_', ' ')} to ${text(a, "value")}"
            else -> "Unknown suggestion"
        }
    }

    /** A month worked out by the app from what is set up now plus what the list adds. Null without an income. */
    data class Summary(val income: Long, val fixed: Long, val everyday: Long, val savings: Long) {
        val left: Long get() = income - fixed - everyday - savings
    }

    fun summary(items: List<JSONObject>, d: AiData): Summary? {
        if (items.none { type(it) in setOf("repeat", "bill", "emi", "dps", "tag_budget", "budget") }) return null
        val cur = currencyAfter(items, d.currency)
        val month = YearMonth.from(d.today)
        val income = LinkedHashMap<String, Long>(); val fixed = LinkedHashMap<String, Long>()
        val tags = LinkedHashMap<String, Long>(); val savings = LinkedHashMap<String, Long>()
        fun k(s: String) = s.trim().lowercase()
        d.repeats.forEach { (if (it.kind == "income") income else fixed)[k(it.merchant)] = it.amountMinor }
        d.bills.filter { it.onceMonth == 0 || it.onceMonth == Dates.ymKey(d.today) }.forEach { fixed[k(it.name)] = it.amountMinor }
        d.plans.filter { it.paid < it.months }.forEach { if (it.kind == "emi") fixed[k(it.name)] = it.amountMinor else if (it.kind == "dps") savings[k(it.name)] = it.amountMinor }
        d.budgets.forEach { b -> d.categories.firstOrNull { it.id == b.categoryId }?.let { tags[k(it.name)] = b.limitMinor } }
        var total: Long? = null
        items.forEach { a ->
            if (problem(a, cur) != null) return@forEach
            val name = k(text(a, "name"))
            val amt = amount(a, "amount", cur)
            when (type(a)) {
                "repeat" -> (if (text(a, "kind") == "income") income else fixed)[name] = amt!!
                "bill", "emi" -> fixed[name] = amt!!
                "dps" -> savings[name] = amt!!
                "tag_budget" -> monthly(a, cur, YearMonth.from(com.aevonex.pursio.engine.Period.of(d.today, d.budgetDay).start), d.budgetDay).let { if (it == null) tags.remove(k(text(a, "tag"))) else tags[k(text(a, "tag"))] = it }
                "budget" -> total = amt
                "delete" -> { fixed.remove(name); income.remove(name) }
            }
        }
        if (income.isEmpty()) return null
        return Summary(income.values.sum(), fixed.values.sum(), total ?: tags.values.sum(), savings.values.sum())
    }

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
}
