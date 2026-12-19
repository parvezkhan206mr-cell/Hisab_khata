package com.example.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class AppThemeMode {
    SYSTEM,
    LIGHT,
    DARK;

    companion object {
        fun fromRaw(raw: String?): AppThemeMode =
            entries.firstOrNull { it.name == raw } ?: SYSTEM
    }
}

data class PremiumPrefsState(
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val monthlyBudget: Double = 0.0,
    val privacyMasked: Boolean = false,
    val referredByCode: String = ""
)

class PremiumPreferences(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _state = MutableStateFlow(
        PremiumPrefsState(
            themeMode = AppThemeMode.fromRaw(prefs.getString(KEY_THEME_MODE, AppThemeMode.SYSTEM.name)),
            monthlyBudget = prefs.getFloat(KEY_MONTHLY_BUDGET, DEFAULT_MONTHLY_BUDGET.toFloat())
                .toDouble()
                .takeIf { it.isFinite() && it >= 0.0 } ?: DEFAULT_MONTHLY_BUDGET,
            privacyMasked = prefs.getBoolean(KEY_PRIVACY_MASKED, false),
            referredByCode = prefs.getString(KEY_REFERRED_BY, "").orEmpty()
        )
    )
    val state: StateFlow<PremiumPrefsState> = _state.asStateFlow()

    fun setThemeMode(mode: AppThemeMode) {
        prefs.edit().putString(KEY_THEME_MODE, mode.name).apply()
        _state.update { it.copy(themeMode = mode) }
    }

    fun setMonthlyBudget(budget: Double) {
        val safe = if (budget.isFinite() && budget >= 0.0) budget.coerceAtMost(1_000_000_000.0) else 0.0
        prefs.edit().putFloat(KEY_MONTHLY_BUDGET, safe.toFloat()).apply()
        _state.update { it.copy(monthlyBudget = safe) }
    }

    fun togglePrivacyMasked() {
        val next = !_state.value.privacyMasked
        prefs.edit().putBoolean(KEY_PRIVACY_MASKED, next).apply()
        _state.update { it.copy(privacyMasked = next) }
    }

    fun setReferredByCode(rawCode: String) {
        val clean = rawCode.trim().uppercase().take(20)
        prefs.edit().putString(KEY_REFERRED_BY, clean).apply()
        _state.update { it.copy(referredByCode = clean) }
    }

    companion object {
        private const val PREFS_NAME = "hisabkhata_premium_prefs"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_MONTHLY_BUDGET = "monthly_budget"
        private const val KEY_PRIVACY_MASKED = "privacy_masked"
        private const val KEY_REFERRED_BY = "referred_by_code"
        private const val DEFAULT_MONTHLY_BUDGET = 0.0
        private const val REFERRAL_ALPHABET = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ"

        /**
         * Derives a stable, human-friendly referral code (e.g. HK-8K4M2P)
         * deterministically from the signed-in user's UID.
         */
        fun buildReferralCode(userId: String): String {
            var hash = 1125899906842597L
            for (ch in userId) {
                hash = hash * 31L + ch.code.toLong()
            }
            var value = if (hash < 0) -hash else hash
            val sb = StringBuilder("HK-")
            repeat(6) {
                val idx = (value % REFERRAL_ALPHABET.length).toInt()
                sb.append(REFERRAL_ALPHABET[idx])
                value /= REFERRAL_ALPHABET.length
            }
            return sb.toString()
        }
    }
}
