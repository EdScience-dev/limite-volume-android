package com.scienceed.limitevolume

import android.content.Context
import android.content.SharedPreferences
import java.security.MessageDigest
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Configurações persistentes, PIN (hash + sal) e histórico de eventos. */
object Prefs {
    private const val FILE = "limite_volume"
    private const val K_ENABLED = "enabled"
    private const val K_HEAD = "limit_headphone_pct"
    private const val K_SPK = "limit_speaker_pct"
    private const val K_PIN_HASH = "pin_hash"
    private const val K_PIN_SALT = "pin_salt"
    private const val K_LOG = "event_log"
    private const val MAX_LOG = 80

    const val DEFAULT_HEADPHONE_PCT = 50
    const val DEFAULT_SPEAKER_PCT = 70

    private fun sp(c: Context): SharedPreferences =
        c.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun isEnabled(c: Context): Boolean = sp(c).getBoolean(K_ENABLED, true)
    fun setEnabled(c: Context, v: Boolean) = sp(c).edit().putBoolean(K_ENABLED, v).apply()

    fun headphonePct(c: Context): Int = sp(c).getInt(K_HEAD, DEFAULT_HEADPHONE_PCT)
    fun setHeadphonePct(c: Context, v: Int) = sp(c).edit().putInt(K_HEAD, v.coerceIn(0, 100)).apply()

    fun speakerPct(c: Context): Int = sp(c).getInt(K_SPK, DEFAULT_SPEAKER_PCT)
    fun setSpeakerPct(c: Context, v: Int) = sp(c).edit().putInt(K_SPK, v.coerceIn(0, 100)).apply()

    // ---------- PIN ----------
    fun hasPin(c: Context): Boolean = sp(c).getString(K_PIN_HASH, null) != null

    fun setPin(c: Context, pin: String) {
        val saltBytes = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val salt = saltBytes.toHex()
        sp(c).edit()
            .putString(K_PIN_SALT, salt)
            .putString(K_PIN_HASH, sha256(salt + pin))
            .apply()
    }

    fun checkPin(c: Context, pin: String): Boolean {
        val salt = sp(c).getString(K_PIN_SALT, null) ?: return false
        val hash = sp(c).getString(K_PIN_HASH, null) ?: return false
        return MessageDigest.isEqual(hash.toByteArray(), sha256(salt + pin).toByteArray())
    }

    private fun sha256(s: String): String =
        MessageDigest.getInstance("SHA-256").digest(s.toByteArray(Charsets.UTF_8)).toHex()

    private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }

    // ---------- Histórico ----------
    @Synchronized
    fun log(c: Context, msg: String) {
        val ts = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.forLanguageTag("pt-BR")).format(Date())
        val old = sp(c).getString(K_LOG, "") ?: ""
        val lines = (listOf("$ts  $msg") + old.split("\n").filter { it.isNotBlank() }).take(MAX_LOG)
        sp(c).edit().putString(K_LOG, lines.joinToString("\n")).apply()
    }

    fun logText(c: Context): String =
        (sp(c).getString(K_LOG, "") ?: "").ifBlank { "(sem eventos)" }
}
