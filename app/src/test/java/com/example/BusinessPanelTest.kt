package com.example

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.example.i18n.stringsFor
import com.example.model.AccountScope
import com.example.model.AppLanguage
import com.example.model.LedgerDirection
import com.example.model.TransactionCategory
import com.example.model.TransactionType
import com.example.ui.DashboardCalculator
import com.example.ui.FilterPreferences
import com.example.ui.components.BookSwitcher
import com.example.ui.components.BusinessPanel
import com.example.ui.theme.HisabKhataTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h800dp")
class BusinessPanelTest {
    @get:Rule val compose = createComposeRule()

    @Test fun banglaBookSwitchAndBusinessShortcuts() {
        val strings = stringsFor(AppLanguage.BN)
        var selection: Pair<TransactionType, TransactionCategory?>? = null
        var direction: LedgerDirection? = null
        compose.setContent {
            var book by remember { mutableStateOf(AccountScope.PERSONAL) }
            val model = DashboardCalculator.build(null, emptyList(), emptyList(), FilterPreferences(activeScope = book))
            HisabKhataTheme(business = book == AccountScope.BUSINESS) {
                Column {
                    BookSwitcher(book, strings, true, { book = it })
                    BusinessPanel(model, strings, false, { type, category -> selection = type to category },
                        { direction = it }, {}, {})
                }
            }
        }
        compose.onNodeWithTag("book_personal").assertIsSelected()
        compose.onNodeWithTag("business_sale").assertDoesNotExist()
        compose.onNodeWithTag("book_business").performClick()
        compose.onNodeWithTag("book_business").assertIsSelected()
        compose.onNodeWithTag("business_sale").performClick()
        compose.runOnIdle { assertEquals(TransactionType.INCOME to TransactionCategory.SALES, selection) }
        compose.onNodeWithTag("business_purchase").performClick()
        compose.runOnIdle { assertEquals(TransactionType.EXPENSE to TransactionCategory.INVENTORY, selection) }
        compose.onNodeWithTag("business_receivable").performClick()
        compose.runOnIdle { assertEquals(LedgerDirection.GIVEN, direction) }
        compose.onNodeWithTag("business_payable").performClick()
        compose.runOnIdle { assertEquals(LedgerDirection.TAKEN, direction) }
        compose.onNodeWithTag("book_personal").performClick()
        compose.onNodeWithTag("business_sale").assertDoesNotExist()
    }
}
