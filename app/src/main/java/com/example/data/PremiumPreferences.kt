package com.example.data

import android.content.Context
import android.content.SharedPreferences
import com.example.model.AccountScope
import com.example.model.MoneyMath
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

data class BookPlan(
    val monthlyBudget: Double = 0.0,
    val savingsGoalName: String = "",
    val savingsGoalTarget: Double = 0.0
)

data class PremiumPrefsState(
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val privacyMasked: Boolean = false,
    val referredByCode: String = "",
    val pinLockEnabled: Boolean = false,
    val pinHash: String = "",
    val pinSalt: String = "",
    val notificationsEnabled: Boolean = false,
    val reminderHour: Int = 20,
    val businessName: String = "",
    val plans: Map<AccountScope, BookPlan> = emptyMap(),
    val accountScope: AccountScope = AccountScope.PERSONAL
) {
    fun planFor(scope: AccountScope): BookPlan = plans[scope] ?: BookPlan()
}

class PremiumPreferences(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    // Before the split these three values were shared. Keep the original keys in Personal.
    private fun planKey(scope: AccountScope, key: String): String =
        if (scope == AccountScope.PERSONAL) key else "business_$key"

    private fun readPlan(scope: AccountScope) = BookPlan(
        monthlyBudget = readDouble(planKey(scope, KEY_MONTHLY_BUDGET), DEFAULT_MONTHLY_BUDGET),
        savingsGoalName = prefs.getString(planKey(scope, KEY_SAVINGS_GOAL_NAME), "").orEmpty(),
        savingsGoalTarget = readDouble(planKey(scope, KEY_SAVINGS_GOAL_TARGET), 0.0)
    )

    private val _state = MutableStateFlow(
        PremiumPrefsState(
            themeMode = AppThemeMode.fromRaw(prefs.getString(KEY_THEME_MODE, AppThemeMode.SYSTEM.name)),
            businessName = prefs.getString(KEY_BUSINESS_NAME, "").orEmpty(),
            plans = AccountScope.entries.associateWith(::readPlan),
            privacyMasked = prefs.getBoolean(KEY_PRIVACY_MASKED, false),
            referredByCode = prefs.getString(KEY_REFERRED_BY, "").orEmpty(),
            pinLockEnabled = prefs.getBoolean(KEY_PIN_ENABLED, false),
            pinHash = prefs.getString(KEY_PIN_HASH, "").orEmpty(),
            pinSalt = prefs.getString(KEY_PIN_SALT, "").orEmpty(),
            notificationsEnabled = prefs.getBoolean(KEY_NOTIFICATIONS_ENABLED, false),
            reminderHour = prefs.getInt(KEY_REMINDER_HOUR, DEFAULT_REMINDER_HOUR).coerceIn(6, 23),
            accountScope = AccountScope.fromRaw(prefs.getString(KEY_ACCOUNT_SCOPE, AccountScope.PERSONAL.name))
        )
    )
    val state: StateFlow<PremiumPrefsState> = _state.asStateFlow()

    private fun readDouble(key: String, fallback: Double): Double {
        // Earlier versions saved floats. Calling getString on a float throws
        // ClassCastException before the first Compose screen can be drawn.
        val value = when (val raw = prefs.all[key]) {
            is String -> raw.toDoubleOrNull()
            is Number -> raw.toDouble()
            else -> null
        }
        return value?.takeIf { it.isFinite() && it >= 0.0 } ?: fallback
    }

    fun setThemeMode(mode: AppThemeMode) {
        prefs.edit().putString(KEY_THEME_MODE, mode.name).apply()
        _state.update { it.copy(themeMode = mode) }
    }

    fun setMonthlyBudget(scope: AccountScope, budget: Double) {
        val safe = if (budget.isFinite() && budget >= 0.0) {
            MoneyMath.toDouble(MoneyMath.fromDouble(budget.coerceAtMost(1_000_000_000.0)))
        } else 0.0
        prefs.edit().putString(planKey(scope, KEY_MONTHLY_BUDGET), safe.toString()).apply()
        _state.update { it.copy(plans = it.plans + (scope to readPlan(scope))) }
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

    @Synchronized
    fun enablePin(rawPin: String): Boolean {
        if (!SecurityLockManager.isValidPinFormat(rawPin)) return false
        return try {
            val salt = SecurityLockManager.generateSaltBase64()
            val hash = PinVerifierProtection.protect(SecurityLockManager.hashPin(rawPin, salt))
            if (!prefs.edit().putBoolean(KEY_PIN_ENABLED, true)
                    .putString(KEY_PIN_HASH, hash).putString(KEY_PIN_SALT, salt)
                    .remove(KEY_PIN_FAILURES).remove(KEY_PIN_RETRY_AT).commit()) return false
            _state.update { it.copy(pinLockEnabled = true, pinHash = hash, pinSalt = salt) }
            true
        } catch (_: Exception) { false }
    }

    @Synchronized
    fun disablePin() {
        if (prefs.edit().putBoolean(KEY_PIN_ENABLED, false)
                .remove(KEY_PIN_HASH).remove(KEY_PIN_SALT)
                .remove(KEY_PIN_FAILURES).remove(KEY_PIN_RETRY_AT).commit()) {
            _state.update { it.copy(pinLockEnabled = false, pinHash = "", pinSalt = "") }
        }
    }

    fun pinRetrySeconds(): Long =
        ((prefs.getLong(KEY_PIN_RETRY_AT, 0L) - System.currentTimeMillis()).coerceIn(0L, 3_600_000L) + 999) / 1000

    @Synchronized
    fun verifyPin(candidatePin: String): Boolean {
        val cur = _state.value
        if (!cur.pinLockEnabled) return true
        if (pinRetrySeconds() > 0) return false
        val verified = try {
            SecurityLockManager.verifyPin(candidatePin, PinVerifierProtection.unwrap(cur.pinHash), cur.pinSalt)
        } catch (_: Exception) { false }
        if (verified) {
            // Upgrade existing legacy PIN without asking the user to choose a new one.
            if (!cur.pinHash.startsWith("enc:v1:")) return enablePin(candidatePin)
            return prefs.edit().remove(KEY_PIN_FAILURES).remove(KEY_PIN_RETRY_AT).commit()
        }
        val failures = (prefs.getInt(KEY_PIN_FAILURES, 0).coerceIn(0, 100) + 1).coerceAtMost(100)
        prefs.edit().putInt(KEY_PIN_FAILURES, failures)
            .putLong(KEY_PIN_RETRY_AT, System.currentTimeMillis() + SecurityLockManager.retryDelayMillis(failures))
            .commit()
        return false
    }

    /** Device-level theme remains; remove preferences belonging to the ended account. */
    @Synchronized
    fun clearAccountPreferences() {
        val theme = _state.value.themeMode
        check(prefs.edit().clear().putString(KEY_THEME_MODE, theme.name).commit())
        _state.value = PremiumPrefsState(themeMode = theme)
    }

    fun setNotifications(enabled: Boolean, hour: Int = _state.value.reminderHour) {
        val safeHour = hour.coerceIn(6, 23)
        prefs.edit()
            .putBoolean(KEY_NOTIFICATIONS_ENABLED, enabled)
            .putInt(KEY_REMINDER_HOUR, safeHour)
            .apply()
        _state.update {
            it.copy(
                notificationsEnabled = enabled,
                reminderHour = safeHour
            )
        }
    }

    fun setSavingsGoal(scope: AccountScope, name: String, target: Double) {
        val safeName = name.trim().take(60)
        val safeTarget = if (target.isFinite() && target >= 0.0) {
            MoneyMath.toDouble(MoneyMath.fromDouble(target.coerceAtMost(1_000_000_000.0)))
        } else 0.0
        prefs.edit()
            .putString(planKey(scope, KEY_SAVINGS_GOAL_NAME), safeName)
            .putString(planKey(scope, KEY_SAVINGS_GOAL_TARGET), safeTarget.toString())
            .apply()
        _state.update { it.copy(plans = it.plans + (scope to readPlan(scope))) }
    }

    fun setBusinessName(name: String) {
        val clean = name.trim().take(60)
        prefs.edit().putString(KEY_BUSINESS_NAME, clean).apply()
        _state.update { it.copy(businessName = clean) }
    }

    fun setAccountScope(scope: AccountScope) {
        prefs.edit().putString(KEY_ACCOUNT_SCOPE, scope.name).apply()
        _state.update { it.copy(accountScope = scope) }
    }

    companion object {
        private const val PREFS_NAME = "hisabkhata_premium_prefs"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_MONTHLY_BUDGET = "monthly_budget"
        private const val KEY_PRIVACY_MASKED = "privacy_masked"
        private const val KEY_REFERRED_BY = "referred_by_code"
        private const val KEY_PIN_ENABLED = "pin_lock_enabled"
        private const val KEY_PIN_HASH = "pin_lock_hash"
        private const val KEY_PIN_SALT = "pin_lock_salt"
        private const val KEY_PIN_FAILURES = "pin_lock_failures"
        private const val KEY_PIN_RETRY_AT = "pin_lock_retry_at"
        private const val KEY_NOTIFICATIONS_ENABLED = "notifications_enabled"
        private const val KEY_REMINDER_HOUR = "reminder_hour"
        private const val KEY_SAVINGS_GOAL_NAME = "savings_goal_name"
        private const val KEY_SAVINGS_GOAL_TARGET = "savings_goal_target"
        private const val KEY_BUSINESS_NAME = "business_name"
        private const val KEY_ACCOUNT_SCOPE = "account_scope"
        private const val DEFAULT_MONTHLY_BUDGET = 0.0
        private const val DEFAULT_REMINDER_HOUR = 20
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
