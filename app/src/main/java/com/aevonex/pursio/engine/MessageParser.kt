package com.aevonex.pursio.engine

/**
 * Pure parser for payment alerts (SMS and notifications). No Android dependencies.
 * It is deliberately conservative: when it is not sure, it returns a low confidence
 * and the app asks the user instead of guessing.
 */
data class Parsed(
    val amountMinor: Long,
    val currency: String?,
    val credit: Boolean,
    val merchant: String,
    /** 0..1. At or above [MessageParser.CONFIDENT] the app may add it without asking. */
    val confidence: Double,
)

object MessageParser {
    const val CONFIDENT = 0.75

    private val noise = Regex("""(?i)\b(otp|one[- ]time (password|code)|verification code|verify|login code|passcode|do not share|never share|promo(tion)?|% off|discount code|win |lottery|click here|http[s]?://\S*offer)\b""")
    private val debitWords = Regex("""(?i)\b(spent|spend|debited|debit(?! card)|paid|payment of|payment(?! received)|purchase|purchased|withdrawn|withdrawal|sent|charged|pos|cash out|transfer(red)? to)\b""")
    private val creditWords = Regex("""(?i)\b(credited|credit(?! card)|received|deposited|deposit|refund(ed)?|cash in|salary|transfer(red)? from)\b""")

    private val symbolMap = mapOf("$" to "USD", "£" to "GBP", "€" to "EUR", "₹" to "INR", "৳" to "BDT", "¥" to "JPY", "₦" to "NGN", "₱" to "PHP", "₨" to "PKR")
    private val codeMap = mapOf("tk" to "BDT", "rs" to "INR", "inr" to "INR", "usd" to "USD", "eur" to "EUR", "gbp" to "GBP", "bdt" to "BDT",
        "pkr" to "PKR", "lkr" to "LKR", "npr" to "NPR", "aed" to "AED", "sar" to "SAR", "myr" to "MYR", "sgd" to "SGD", "php" to "PHP",
        "ngn" to "NGN", "kes" to "KES", "zar" to "ZAR", "cad" to "CAD", "aud" to "AUD", "jpy" to "JPY", "idr" to "IDR", "thb" to "THB")

    private const val NUM = """([0-9]{1,3}(?:,[0-9]{2,3})*(?:\.[0-9]{1,2})?|[0-9]+(?:\.[0-9]{1,2})?)(?![0-9]|[.,][0-9])"""
    private val amountBefore = Regex("""(?i)(\$|£|€|₹|৳|¥|₦|₱|₨|\b(?:tk|rs|inr|usd|eur|gbp|bdt|pkr|lkr|npr|aed|sar|myr|sgd|php|ngn|kes|zar|cad|aud|jpy|idr|thb))\.?\s?$NUM""")
    private val amountAfter = Regex("""(?i)$NUM\s?(\b(?:tk|taka|rs|inr|usd|eur|gbp|bdt|pkr|lkr|npr|aed|sar|myr|sgd|php|ngn|kes|zar|cad|aud|jpy|idr|thb)\b)""")
    private val merchantAfter = Regex("""(?i)\b(?:at|to|from|@|merchant|towards)\s+([A-Za-z0-9][A-Za-z0-9 &'._\-]{1,40}?)(?=\s+(?:on|using|via|ref|txn|trx|avail|bal|balance|card|a/c|acct|account|with|for|dated|at)\b|[.,;:\n]|$)""")

    private val stop = setOf("your", "you", "the", "a", "an", "my", "our", "this", "account", "a/c", "acct", "card", "wallet", "bank", "upi", "date", "ref")

    fun parse(text: String): Parsed? {
        val t = text.trim()
        if (t.length < 8 || noise.containsMatchIn(t)) return null
        // First money figure that is not a balance.
        val amt = findAmount(t) ?: return null
        val debit = debitWords.containsMatchIn(t); val credit = creditWords.containsMatchIn(t)
        // No payment wording at all (a chat asking to borrow $5, a shop ad): not ours to keep.
        if (!debit && !credit) return null
        val isCredit = credit && (!debit || creditWords.find(t)!!.range.first < debitWords.find(t)!!.range.first)
        val merchant = merchantAfter.findAll(t).map { it.groupValues[1].trim().trimEnd('.', ' ') }
            .firstOrNull { m -> m.length >= 2 && m.split(' ').first().lowercase() !in stop } ?: ""
        var c = 0.55
        if (amt.second != null) c += 0.1
        if (debit != credit) c += 0.15
        if (merchant.length >= 2) c += 0.15
        return Parsed(amt.first, amt.second, isCredit, merchant, c.coerceAtMost(0.95))
    }

    private fun findAmount(t: String): Pair<Long, String?>? {
        val hits = ArrayList<Triple<Int, Long, String?>>()
        for (m in amountBefore.findAll(t)) toMinor(m.groupValues[2], m.groupValues[1])?.let { hits += Triple(m.range.first, it.first, it.second) }
        for (m in amountAfter.findAll(t)) toMinor(m.groupValues[1], m.groupValues[2])?.let { hits += Triple(m.range.first, it.first, it.second) }
        // Drop amounts that follow "balance"/"bal" within the preceding 14 characters.
        val usable = hits.filter { h -> !Regex("""(?i)(avail(able)?\.?\s*)?(bal(ance)?|limit)\s*[:\-]?\s*\S{0,6}$""").containsMatchIn(t.substring(maxOf(0, h.first - 16), h.first)) }
        val h = (usable.ifEmpty { return null }).minByOrNull { it.first }!!
        return h.second to h.third
    }

    private fun toMinor(num: String, cur: String): Pair<Long, String?>? {
        val code = symbolMap[cur] ?: codeMap[cur.lowercase().trim('.')] ?: if (cur.lowercase() == "taka") "BDT" else null
        val d = if (code == "JPY" || code == "IDR") 0 else 2
        val clean = num.replace(",", "")
        val parts = clean.split('.')
        val whole = parts[0].toLongOrNull() ?: return null
        val frac = if (d == 0) 0L else (parts.getOrNull(1) ?: "").padEnd(2, '0').take(2).toLongOrNull() ?: 0L
        val minor = whole * (if (d == 0) 1 else 100) + frac
        return if (minor <= 0) null else minor to code
    }

    /** Guess a category id from the merchant text. Learned merchants take priority in the repository. */
    fun guessCategory(merchant: String): String? {
        val m = merchant.lowercase()
        return when {
            Regex("""cafe|coffee|restaurant|pizza|burger|kfc|food|canteen|bakery|diner|eats|kitchen""").containsMatchIn(m) -> "c-food"
            Regex("""market|grocer|super ?shop|mart|store|fresh""").containsMatchIn(m) -> "c-groc"
            Regex("""metro|uber|pathao|bus|rail|taxi|fuel|petrol|train|ride|cab""").containsMatchIn(m) -> "c-trans"
            Regex("""pharmacy|clinic|hospital|medic|drug""").containsMatchIn(m) -> "c-health"
            Regex("""cinema|movie|netflix|spotify|game|steam""").containsMatchIn(m) -> "c-fun"
            Regex("""book|school|college|tuition|course|univers""").containsMatchIn(m) -> "c-edu"
            Regex("""electric|water|gas|internet|broadband|recharge|bill|rent""").containsMatchIn(m) -> "c-bills"
            else -> null
        }
    }
}
