package com.aevonex.pursio.data

import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.security.SecureRandom
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Password-protected backup file: "PURSIOBK1" + salt(16) + iv(12) + AES-256-GCM(gzip(json)).
 * The key comes from the password with PBKDF2-SHA256, so nobody without the password can read it, including us.
 */
object BackupCrypto {
    private const val MAGIC = "PURSIOBK1"
    private const val ITER = 210_000
    private fun key(pw: CharArray, salt: ByteArray): SecretKeySpec {
        val k = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(PBEKeySpec(pw, salt, ITER, 256)).encoded
        return SecretKeySpec(k, "AES")
    }

    fun seal(plain: ByteArray, pw: CharArray): ByteArray {
        val rnd = SecureRandom(); val salt = ByteArray(16).also(rnd::nextBytes); val iv = ByteArray(12).also(rnd::nextBytes)
        val zipped = ByteArrayOutputStream().also { o -> GZIPOutputStream(o).use { it.write(plain) } }.toByteArray()
        val c = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, key(pw, salt), GCMParameterSpec(128, iv)) }
        return MAGIC.toByteArray() + salt + iv + c.doFinal(zipped)
    }

    /** Null when the password is wrong or the file is not a Pursio backup or was changed. */
    fun open(blob: ByteArray, pw: CharArray): ByteArray? {
        val m = MAGIC.toByteArray()
        if (blob.size < m.size + 16 + 12 + 16 || !blob.copyOfRange(0, m.size).contentEquals(m)) return null
        return try {
            val salt = blob.copyOfRange(m.size, m.size + 16); val iv = blob.copyOfRange(m.size + 16, m.size + 28)
            val c = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.DECRYPT_MODE, key(pw, salt), GCMParameterSpec(128, iv)) }
            GZIPInputStream(ByteArrayInputStream(c.doFinal(blob, m.size + 28, blob.size - m.size - 28))).use { it.readBytes() }
        } catch (e: Exception) { null }
    }
}

/** Entities to and from JSON by reflection; all entity fields are plain strings, numbers and booleans. */
object BackupJson {
    val classes: List<Class<*>> = listOf(AccountE::class.java, CategoryE::class.java, TxnE::class.java, BudgetE::class.java, GoalE::class.java,
        BillE::class.java, DebtE::class.java, RecurringE::class.java, GroupE::class.java, MemberE::class.java,
        SplitExpenseE::class.java, SplitShareE::class.java, SettlementE::class.java, DebtPaymentE::class.java, ChatE::class.java, ChatMsgE::class.java, InstalmentE::class.java, BillEventE::class.java)

    private fun fieldsOf(c: Class<*>) = c.declaredFields.filter { !java.lang.reflect.Modifier.isStatic(it.modifiers) }.onEach { it.isAccessible = true }

    fun toJson(rows: List<Any>, c: Class<*>): JSONArray {
        val fs = fieldsOf(c); val arr = JSONArray()
        rows.forEach { r -> arr.put(JSONObject().also { o -> fs.forEach { f -> o.put(f.name, f.get(r) ?: JSONObject.NULL) } }) }
        return arr
    }

    /** Explicit constructors: reflection cannot rely on field order, which differs between runtimes. */
    fun fromJson(arr: JSONArray, c: Class<*>): List<Any> = (0 until arr.length()).map { i ->
        val o = arr.getJSONObject(i)
        fun s(k: String) = o.getString(k)
        fun sn(k: String): String? = if (o.isNull(k)) null else o.getString(k)
        fun l(k: String) = o.getLong(k)
        fun ln(k: String): Long? = if (o.isNull(k)) null else o.getLong(k)
        fun n(k: String) = o.getInt(k)
        fun b(k: String) = o.getBoolean(k)
        when (c) {
            AccountE::class.java -> AccountE(s("id"), s("name"), s("type"), s("currency"), l("openingMinor"), b("archived"))
            CategoryE::class.java -> CategoryE(s("id"), s("name"), s("kind"), n("hue"), s("icon"))
            TxnE::class.java -> TxnE(s("id"), s("accountId"), s("kind"), l("amountMinor"), sn("categoryId"), s("merchant"), s("note"), l("occurredAt"), s("source"))
            BudgetE::class.java -> BudgetE(s("id"), sn("categoryId"), l("limitMinor"))
            GoalE::class.java -> GoalE(s("id"), s("name"), l("targetMinor"), l("savedMinor"), ln("deadline"))
            BillE::class.java -> BillE(s("id"), s("name"), l("amountMinor"), n("dueDay"), sn("categoryId"), n("lastPaidMonth"), if (o.has("onceMonth")) n("onceMonth") else 0, if (o.has("accountId") && !o.isNull("accountId")) s("accountId") else null)
            BillEventE::class.java -> BillEventE(s("id"), s("billId"), n("monthKey"), s("status"), l("amountMinor"), l("at"))
            DebtE::class.java -> DebtE(s("id"), s("person"), s("direction"), l("amountMinor"), ln("dueDate"), b("settled"))
            RecurringE::class.java -> RecurringE(s("id"), s("accountId"), s("kind"), l("amountMinor"), sn("categoryId"), s("merchant"), n("dayOfMonth"), n("lastRunKey"),
                if (o.has("askFirst")) b("askFirst") else s("kind") == "income", if (o.has("endsOn")) l("endsOn") else 0L, if (o.has("snoozeDay")) l("snoozeDay") else 0L)
            GroupE::class.java -> GroupE(s("id"), s("name"))
            MemberE::class.java -> MemberE(s("id"), s("groupId"), s("name"), b("isMe"))
            SplitExpenseE::class.java -> SplitExpenseE(s("id"), s("groupId"), s("title"), l("totalMinor"), s("paidBy"), l("occurredAt"), sn("categoryId"))
            SplitShareE::class.java -> SplitShareE(s("id"), s("expenseId"), s("memberId"), l("shareMinor"))
            SettlementE::class.java -> SettlementE(s("id"), s("groupId"), s("fromId"), s("toId"), l("amountMinor"), l("occurredAt"))
            DebtPaymentE::class.java -> DebtPaymentE(s("id"), s("debtId"), l("amountMinor"), l("occurredAt"))
            InstalmentE::class.java -> InstalmentE(s("id"), s("kind"), s("name"), l("amountMinor"), n("months"), n("paid"), n("dayOfMonth"), n("rateBp"), l("startAt"), if (o.has("lastPaidMonth")) n("lastPaidMonth") else 0, if (o.has("accountId") && !o.isNull("accountId")) s("accountId") else null)
            ChatE::class.java -> ChatE(s("id"), s("title"), l("createdAt"), l("updatedAt"))
            ChatMsgE::class.java -> ChatMsgE(s("id"), s("chatId"), b("fromUser"), s("text"), l("at"))
            else -> error("unknown " + c)
        }
    }
}
