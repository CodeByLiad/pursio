package com.aevonex.pursio.data

import android.content.Context
import android.content.SharedPreferences
import java.security.MessageDigest
import java.security.SecureRandom
import android.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/** Non-secret settings plus the app-lock PIN hash. The API key is kept encrypted, see [Secrets]. */
class Prefs(ctx: Context) {
    private val p: SharedPreferences = ctx.getSharedPreferences("pursio_prefs", Context.MODE_PRIVATE)

    /** The account used for the last transaction, so the next one starts there. */
    var lastAccountId: String? get() = p.getString("lastAcct", null); set(v) = p.edit().putString("lastAcct", v).apply()
    var onboarded: Boolean get() = p.getBoolean("onboarded", false); set(v) = p.edit().putBoolean("onboarded", v).apply()
    var currency: String get() = p.getString("currency", "USD") ?: "USD"; set(v) = p.edit().putString("currency", v).apply()
    var themeFamily: String get() = p.getString("themeFamily", "royalblue") ?: "royalblue"; set(v) = p.edit().putString("themeFamily", v).apply()
    /** system | light | dark */
    var themeMode: String get() = p.getString("themeMode", "system") ?: "system"; set(v) = p.edit().putString("themeMode", v).apply()
    var autoAdjust: Boolean get() = p.getBoolean("autoAdjust", true); set(v) = p.edit().putBoolean("autoAdjust", v).apply()
    var aiMode: String get() = p.getString("aiMode", "none") ?: "none"; set(v) = p.edit().putString("aiMode", v).apply()
    var aiBaseUrl: String get() = p.getString("aiBaseUrl", "https://api.openai.com/v1") ?: ""; set(v) = p.edit().putString("aiBaseUrl", v).apply()
    var aiModel: String get() = p.getString("aiModel", "gpt-4o-mini") ?: ""; set(v) = p.edit().putString("aiModel", v).apply()
    var lockEnabled: Boolean get() = p.getBoolean("lockEnabled", false); set(v) = p.edit().putBoolean("lockEnabled", v).apply()
    var biometric: Boolean get() = p.getBoolean("biometric", true); set(v) = p.edit().putBoolean("biometric", v).apply()
    var lockAfterSec: Int get() = p.getInt("lockAfterSec", 30); set(v) = p.edit().putInt("lockAfterSec", v).apply()
    var captureNotif: Boolean get() = p.getBoolean("capNotif", false); set(v) = p.edit().putBoolean("capNotif", v).apply()
    fun lastCapture(source: String): String = p.getString("lastCap$source", "") ?: ""
    fun setLastCapture(source: String, v: String) = p.edit().putString("lastCap$source", v).apply()
    var captureSms: Boolean get() = p.getBoolean("capSms", false); set(v) = p.edit().putBoolean("capSms", v).apply()
    /** Add confident matches straight to the list (with Undo) instead of asking first. */
    var autoAdd: Boolean get() = p.getBoolean("autoAdd", true); set(v) = p.edit().putBoolean("autoAdd", v).apply()
    var billReminders: Boolean get() = p.getBoolean("billRem", false); set(v) = p.edit().putBoolean("billRem", v).apply()
    var reminderDays: Int get() = p.getInt("remDays", 2); set(v) = p.edit().putInt("remDays", v.coerceIn(0, 30)).apply()
    /** Minutes after midnight when the bill reminder is sent. */
    var reminderMinute: Int get() = p.getInt("remMin", 9 * 60); set(v) = p.edit().putInt("remMin", v.coerceIn(0, 1439)).apply()
    var goalNudge: Boolean get() = p.getBoolean("goalNudge", false); set(v) = p.edit().putBoolean("goalNudge", v).apply()
    var goalNudgeMinute: Int get() = p.getInt("goalNudgeMin", 20 * 60 + 30); set(v) = p.edit().putInt("goalNudgeMin", v.coerceIn(0, 1439)).apply()
    /** Changes whenever the profile picture is set or removed; 0 means none. */
    var avatarVersion: Long get() = p.getLong("avatarV", 0L); set(v) = p.edit().putLong("avatarV", v).apply()
    /** The day of the month the budget starts over: 1, or salary day. */
    var budgetDay: Int get() = p.getInt("budgetDay", 1); set(v) = p.edit().putInt("budgetDay", v).apply()
    /** What the daily limit was worked out from, and since which day: see ensureSnapshot. */
    var limitBasis: String get() = p.getString("limitBasis", "") ?: ""; set(v) = p.edit().putString("limitBasis", v).apply()
    var limitBasisFrom: Int get() = p.getInt("limitBasisFrom", 0); set(v) = p.edit().putInt("limitBasisFrom", v).apply()
    /** Exchange rates the user typed in: JSON map of currency code to how many units of the home currency one unit is worth. */
    var rates: String get() = p.getString("rates", "{}") ?: "{}"; set(v) = p.edit().putString("rates", v).apply()
    var profileName: String get() = p.getString("profileName", "") ?: ""; set(v) = p.edit().putString("profileName", v.trim().take(30)).apply()
    var localModel: String get() = p.getString("localModel", "") ?: ""; set(v) = p.edit().putString("localModel", v).apply()
    var aiProvider: String get() = p.getString("aiProvider", "openai") ?: "openai"; set(v) = p.edit().putString("aiProvider", v).apply()
    var lastChatId: String get() = p.getString("lastChat", "") ?: ""; set(v) = p.edit().putString("lastChat", v).apply()
    var aiButtonSide: String get() = p.getString("aiSide", "left") ?: "left"; set(v) = p.edit().putString("aiSide", v).apply()
    var aiButtonY: Float get() = p.getFloat("aiY", 1f); set(v) = p.edit().putFloat("aiY", v).apply()

    fun setPin(pin: String) {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        p.edit().putString("pinSalt", Base64.encodeToString(salt, Base64.NO_WRAP))
            .putString("pinHash", hash(pin, salt)).putBoolean("lockEnabled", true).apply()
    }
    fun checkPin(pin: String): Boolean {
        if (lockoutLeftMs() > 0) return false
        val salt = Base64.decode(p.getString("pinSalt", "") ?: return false, Base64.NO_WRAP)
        val want = p.getString("pinHash", null) ?: return false
        return MessageDigest.isEqual(hash(pin, salt).toByteArray(), want.toByteArray())
    }
    /** Wrong PINs: after 5 in a row the lock screen waits 30 s, doubling each time up to 15 minutes. */
    fun lockoutLeftMs(): Long = (p.getLong("lockUntil", 0) - System.currentTimeMillis()).coerceAtLeast(0)
    fun recordWrongPin() {
        val n = p.getInt("pinFails", 0) + 1
        val wait = if (n >= 5) (30_000L shl (n - 5).coerceAtMost(5)).coerceAtMost(900_000L) else 0L
        p.edit().putInt("pinFails", n).putLong("lockUntil", System.currentTimeMillis() + wait).apply()
    }
    fun clearPinFails() { p.edit().putInt("pinFails", 0).putLong("lockUntil", 0).apply() }
    fun clearPin() { p.edit().remove("pinSalt").remove("pinHash").putBoolean("lockEnabled", false).apply() }
    fun hasPin(): Boolean = p.getString("pinHash", null) != null

    private fun hash(pin: String, salt: ByteArray): String {
        val spec = PBEKeySpec(pin.toCharArray(), salt, 120_000, 256)
        return Base64.encodeToString(SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded, Base64.NO_WRAP)
    }
}

/** API keys are encrypted with the same Keystore-wrapped scheme as the database key and never logged. */
class Secrets(private val ctx: Context) {
    private val p = ctx.getSharedPreferences("pursio_secrets", Context.MODE_PRIVATE)
    fun putApiKey(v: String) {
        if (v.isBlank()) { p.edit().remove("api").apply(); return }
        p.edit().putString("api", SecretBox.seal(v.toByteArray())).apply()
    }
    fun apiKey(): String? = p.getString("api", null)?.let { String(SecretBox.open(it)) }
    fun hasApiKey(): Boolean = p.contains("api")
}
