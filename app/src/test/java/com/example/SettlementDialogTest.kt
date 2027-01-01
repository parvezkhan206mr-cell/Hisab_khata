package com.example

import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import com.example.i18n.stringsFor
import com.example.model.AccountScope
import com.example.model.AppCurrency
import com.example.model.AppLanguage
import com.example.model.LedgerEntryDoc
import com.example.ui.DashboardCalculator
import com.example.ui.FilterPreferences
import com.example.ui.screens.SettlementForm
import com.example.ui.theme.HisabKhataTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h800dp")
class SettlementDialogTest {
    @get:Rule val compose = createComposeRule()

    @Test fun banglaPreviewAndPartialSettlement() {
        val due = LedgerEntryDoc(id = "credit", contactName = "A", amount = 100.0, scope = "BUSINESS")
        val model = DashboardCalculator.build(null, emptyList(), listOf(due), FilterPreferences(activeScope = AccountScope.BUSINESS))
        var saved: Double? = null
        compose.setContent {
            HisabKhataTheme(business = true) {
                SettlementForm(
                    contact = model.contacts.single(), isBusy = false, strings = stringsFor(AppLanguage.BN),
                    currency = AppCurrency.BDT, language = AppLanguage.BN, currentBalance = 500.0, onDismiss = {},
                    onConfirmSettle = { amount, _ -> saved = amount }
                )
            }
        }
        compose.onNodeWithTag("settlement_cash_preview").assertTextContains("নগদ বাড়বে · ৳১০০")
        compose.onNodeWithTag("settlement_net_preview").assertTextContains("৳৫০০ → ৳৬০০")
        compose.onNodeWithTag("settlement_amount").performTextReplacement("101")
        compose.onNodeWithTag("settlement_net_preview").assertDoesNotExist()
        compose.onNodeWithTag("confirm_settlement").performClick()
        compose.runOnIdle { assertNull(saved) }
        compose.onNodeWithTag("settlement_amount").performTextReplacement("২৫")
        compose.onNodeWithTag("settlement_cash_preview").assertTextContains("নগদ বাড়বে · ৳২৫")
        compose.onNodeWithTag("settlement_net_preview").assertTextContains("৳৫০০ → ৳৫২৫")
        compose.onNodeWithTag("confirm_settlement").performClick()
        compose.runOnIdle { assertEquals(25.0, saved!!, 0.0) }
    }

    @Test fun businessPaymentShowsTheCashDecrease() {
        val due = LedgerEntryDoc(id = "bill", contactName = "B", direction = "TAKEN", amount = 55.5, scope = "BUSINESS")
        val model = DashboardCalculator.build(null, emptyList(), listOf(due), FilterPreferences(activeScope = AccountScope.BUSINESS))
        compose.setContent {
            HisabKhataTheme(business = true) {
                SettlementForm(
                    contact = model.contacts.single(), isBusy = false, strings = stringsFor(AppLanguage.EN),
                    currency = AppCurrency.BDT, language = AppLanguage.EN, onDismiss = {},
                    onConfirmSettle = { _, _ -> }
                )
            }
        }
        compose.onNodeWithTag("settlement_cash_preview").assertTextContains("Cash will decrease · ৳55.50")
        compose.onNodeWithTag("settlement_net_preview").assertDoesNotExist()
    }

    @Test fun personalPaymentShowsNegativeNetBalance() {
        val due = LedgerEntryDoc(id = "loan", contactName = "A", direction = "TAKEN", amount = 55.5)
        val model = DashboardCalculator.build(null, emptyList(), listOf(due), FilterPreferences())
        compose.setContent {
            HisabKhataTheme(business = false) {
                SettlementForm(
                    contact = model.contacts.single(), isBusy = false, strings = stringsFor(AppLanguage.EN),
                    currency = AppCurrency.BDT, language = AppLanguage.EN, currentBalance = 50.0,
                    onDismiss = {}, onConfirmSettle = { _, _ -> }
                )
            }
        }
        compose.onNodeWithTag("settlement_net_delta").assertTextContains("Net Balance  -৳55.50")
        compose.onNodeWithTag("settlement_net_preview").assertTextContains("৳50 → -৳5.50")
    }
}
