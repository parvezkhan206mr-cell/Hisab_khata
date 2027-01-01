package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.PremiumPreferences
import com.example.model.AccountScope
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class StartupPreferencesTest {
    private val context: Context get() = ApplicationProvider.getApplicationContext()
    private val prefs get() = context.getSharedPreferences("hisabkhata_premium_prefs", Context.MODE_PRIVATE)

    @Test
    fun upgradeReadsLegacyFloatsAndPreservesPinLock() {
        prefs.edit().putFloat("monthly_budget", 325.25f)
            .putFloat("savings_goal_target", 4700f)
            .putBoolean("pin_lock_enabled", true).commit()
        val state = PremiumPreferences(context).state.value
        assertEquals(325.25, state.planFor(AccountScope.PERSONAL).monthlyBudget, 0.0)
        assertEquals(4700.0, state.planFor(AccountScope.PERSONAL).savingsGoalTarget, 0.0)
        assertTrue(state.pinLockEnabled)
    }

    @Test
    fun currentAmountsAndInvalidValuesLoadSafely() {
        prefs.edit().putString("monthly_budget", "1234.56")
            .putString("savings_goal_target", "NaN").commit()
        val state = PremiumPreferences(context).state.value
        assertEquals(1234.56, state.planFor(AccountScope.PERSONAL).monthlyBudget, 0.0)
        assertEquals(0.0, state.planFor(AccountScope.PERSONAL).savingsGoalTarget, 0.0)
    }
}
