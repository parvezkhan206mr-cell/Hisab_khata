package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.BackupCodec
import com.example.data.BookPlan
import com.example.data.PremiumPreferences
import com.example.data.StatementExporter
import com.example.data.matchesBook
import com.example.i18n.stringsFor
import com.example.model.AccountScope.BUSINESS
import com.example.model.AccountScope.PERSONAL
import com.example.model.AppCurrency
import com.example.model.AppLanguage
import com.example.model.BusinessTotals
import com.example.model.LedgerEntryDoc
import com.example.model.TransactionCategory
import com.example.model.TransactionDoc
import com.example.model.TransactionType
import com.example.ui.BookFilters
import com.example.ui.DashboardCalculator
import com.example.ui.DateRangePreset
import com.example.ui.FilterPreferences
import com.example.ui.LedgerFilterOption
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BookIsolationTest {
    private val now = System.currentTimeMillis()
    private val transactions = listOf(
        TransactionDoc(id = "p", type = "INCOME", amount = 300.0, dateMillis = now, note = "private pay"),
        TransactionDoc(id = "s", type = "INCOME", category = "SALES", amount = 110.50, dateMillis = now, scope = "BUSINESS"),
        TransactionDoc(id = "i", category = "INVENTORY", amount = 55.25, dateMillis = now, scope = "BUSINESS"),
        TransactionDoc(id = "e", category = "RENT_BILLS", amount = 10.0, dateMillis = now, scope = "BUSINESS"),
        TransactionDoc(id = "o", type = "INCOME", amount = 1.25, dateMillis = now, scope = "BUSINESS"),
        TransactionDoc(id = "old", type = "INCOME", category = "SALES", amount = 10.0, dateMillis = 1, scope = "BUSINESS")
    )
    private val ledger = listOf(
        LedgerEntryDoc(id = "p", contactName = "Mina", amount = 71.0, note = "private loan"),
        LedgerEntryDoc(id = "b", contactName = "Mina", amount = 60.0, scope = "BUSINESS"),
        LedgerEntryDoc(id = "r", contactName = "Mina", direction = "TAKEN", settlement = true, amount = 15.0, scope = "BUSINESS"),
        LedgerEntryDoc(id = "d", contactName = "Supplier", direction = "TAKEN", amount = 18.0, scope = "BUSINESS")
    )

    @Test fun businessSummaryAndSameNameContactsStaySeparate() {
        val business = DashboardCalculator.build(null, transactions, ledger, FilterPreferences(activeScope = BUSINESS))
        assertEquals(BusinessTotals(110.50, 55.25, 1.25, 10.0), business.businessTotals)
        assertEquals(46.50, business.periodNetCashFlow, 0.0)
        assertEquals(56.50, business.dashboardNetBalance, 0.0)
        assertEquals(56.50, business.walletBalances.first().netBalance, 0.0)
        assertEquals(4, business.filteredTransactions.size)
        assertEquals(5, business.scopedTransactions.size)
        assertEquals(45.0, business.totalReceivable, 0.0)
        assertEquals(18.0, business.totalPayable, 0.0)
        val mina = business.contacts.first { it.contactName == "Mina" }
        val text = StatementExporter.buildContactShareText(mina, stringsFor(AppLanguage.BN), AppLanguage.BN, AppCurrency.BDT)
        assertTrue(text.contains("ব্যবসার খাতা"))
        assertFalse(text.contains("private loan"))
        val personal = DashboardCalculator.build(null, transactions, ledger, FilterPreferences())
        assertNull(personal.businessTotals)
        assertEquals(300.0, personal.dashboardNetBalance, 0.0)
        assertEquals(71.0, personal.contacts.single().netBalance, 0.0)
        assertEquals("p", personal.scopedTransactions.single().id)
        assertEquals(1, personal.scopedLedgerEntries.size)
    }

    @Test fun independentSearchesPeriodsAndCategoryDefaults() {
        val books = BookFilters(PERSONAL)
        val personal = FilterPreferences(searchQuery = "private pay", ledgerSearchQuery = "Mina",
            ledgerFilter = LedgerFilterOption.PAYABLE, dashboardMonthOffset = -2, dateRangePreset = DateRangePreset.LAST_MONTH)
        books.active.value = personal
        books.switchTo(BUSINESS)
        assertEquals(FilterPreferences(activeScope = BUSINESS), books.active.value)
        books.active.value = books.active.value.copy(categoryFilter = TransactionCategory.SALES)
        books.switchTo(PERSONAL)
        assertEquals(personal, books.active.value)
        books.switchTo(BUSINESS)
        assertEquals(TransactionCategory.SALES, books.active.value.categoryFilter)
        assertFalse(TransactionCategory.SALES in TransactionCategory.forType(TransactionType.INCOME, PERSONAL))
        assertFalse(TransactionCategory.SALARY_FREELANCE in TransactionCategory.forType(TransactionType.INCOME, BUSINESS))
    }

    @Test fun backupDoesNotExportOtherBookOrAcceptItForReplacement() {
        val raw = BackupCodec.encode(BUSINESS, AppLanguage.BN, AppCurrency.BDT, transactions, ledger)
        assertFalse(raw.contains("private"))
        val restored = BackupCodec.decode(raw).getOrThrow()
        assertEquals(5, restored.transactions.size)
        assertEquals(3, restored.ledgerEntries.size)
        assertNull(restored.forScope(PERSONAL))
        assertEquals(restored, restored.forScope(BUSINESS))
        val corrupted = JSONObject(raw).put("scope", PERSONAL.name)
        assertTrue(BackupCodec.decode(corrupted.toString()).isFailure)
    }

    @Test fun oldMixedFilesAndBulkDeleteMatchOnlySelectedBook() {
        val mixed = BackupCodec.decode("""{"schemaVersion":1,
            "transactions":[{"amount":50},{"amount":100,"scope":"BUSINESS"}],
            "ledgerEntries":[{"amount":2,"contactName":"A"},{"amount":3,"contactName":"B","scope":"BUSINESS"}]}""").getOrThrow()
        assertEquals(50.0, mixed.forScope(PERSONAL)!!.transactions.single().amount, 0.0)
        assertEquals("A", mixed.forScope(PERSONAL)!!.ledgerEntries.single().contactName)
        assertEquals(100.0, mixed.forScope(BUSINESS)!!.transactions.single().amount, 0.0)
        assertEquals("B", mixed.forScope(BUSINESS)!!.ledgerEntries.single().contactName)
        val tags = listOf(null, "PERSONAL", "BUSINESS", "unknown")
        assertEquals(listOf(null, "PERSONAL"), tags.filter { matchesBook(it, PERSONAL) })
        assertEquals(listOf("BUSINESS"), tags.filter { matchesBook(it, BUSINESS) })
    }

    @Test fun legacyBudgetStaysPersonalAndBothPlansSurviveRestart() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.getSharedPreferences("hisabkhata_premium_prefs", Context.MODE_PRIVATE)
            .edit().putFloat("monthly_budget", 600f).putString("savings_goal_name", "Bike").commit()
        val prefs = PremiumPreferences(context)
        assertEquals(BookPlan(), prefs.state.value.planFor(BUSINESS))
        prefs.setMonthlyBudget(BUSINESS, 3000.75)
        prefs.setSavingsGoal(BUSINESS, "Store", 18000.0)
        prefs.setBusinessName("Mina Market")
        prefs.setAccountScope(BUSINESS)
        val saved = PremiumPreferences(context).state.value
        assertEquals(BUSINESS, saved.accountScope)
        assertEquals("Mina Market", saved.businessName)
        assertEquals(BookPlan(600.0, "Bike", 0.0), saved.planFor(PERSONAL))
        assertEquals(BookPlan(3000.75, "Store", 18000.0), saved.planFor(BUSINESS))
        prefs.clearAccountPreferences()
        val cleared = PremiumPreferences(context).state.value
        assertEquals("", cleared.businessName)
        assertEquals(BookPlan(), cleared.planFor(BUSINESS))
        assertEquals(BookPlan(), cleared.planFor(PERSONAL))
    }
}
