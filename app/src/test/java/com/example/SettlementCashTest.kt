package com.example

import com.example.data.BackupCodec
import com.example.model.AccountScope.BUSINESS
import com.example.model.AccountScope.PERSONAL
import com.example.model.AppCurrency
import com.example.model.AppLanguage
import com.example.model.CashChange
import com.example.model.LedgerEntryDoc
import com.example.model.PaymentMethod
import com.example.model.TransactionDoc
import com.example.model.TransactionType
import com.example.model.cashChange
import com.example.model.cashTransaction
import com.example.model.settlementEntryId
import com.example.ui.DashboardCalculator
import com.example.ui.FilterPreferences
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SettlementCashTest {
    private val due = LedgerEntryDoc(
        id = "due", scope = BUSINESS.name, userId = "owner", contactName = "মিনা",
        dateMillis = System.currentTimeMillis(), amount = 850.75, direction = "GIVEN"
    )
    private val payment = due.copy(id = "pay", amount = 350.25, direction = "TAKEN", settlement = true, note = "কিস্তি")

    @Test fun partialCollectionReducesDueAndAddsCashWithoutAnotherSale() {
        val row = payment.cashTransaction()
        assertEquals(TransactionType.INCOME, row.parsedType())
        assertEquals(PaymentMethod.CASH, row.parsedPaymentMethod())
        assertEquals("মিনা · কিস্তি", row.note)
        assertEquals(payment.dateMillis, row.dateMillis)
        assertEquals(payment.id, row.settlementEntryId())
        val model = DashboardCalculator.build(null, listOf(row), listOf(due, payment), FilterPreferences(activeScope = BUSINESS))
        assertEquals(500.50, model.totalReceivable, 0.0)
        assertEquals(350.25, model.walletBalances.first { it.method == PaymentMethod.CASH }.netBalance, 0.0)
        assertEquals(350.25, model.todayIncome, 0.0)
        assertEquals(0.0, model.businessTotals!!.sales, 0.0)
        assertEquals(row, model.filteredTransactions.single())
        val personal = DashboardCalculator.build(null, listOf(row), listOf(due, payment), FilterPreferences())
        assertTrue(personal.scopedTransactions.isEmpty())
        assertTrue(personal.contacts.isEmpty())
    }

    @Test fun fullSupplierPaymentReducesCashWithoutAnotherStockPurchase() {
        val payable = due.copy(direction = "TAKEN")
        val paid = payment.copy(direction = "GIVEN", amount = due.amount)
        val row = paid.cashTransaction()
        val model = DashboardCalculator.build(null, listOf(row), listOf(payable, paid), FilterPreferences(activeScope = BUSINESS))
        assertEquals(TransactionType.EXPENSE, row.parsedType())
        assertEquals(0.0, model.totalPayable, 0.0)
        assertEquals(-850.75, model.walletBalances.first { it.method == PaymentMethod.CASH }.netBalance, 0.0)
        assertEquals(0.0, model.businessTotals!!.purchases, 0.0)
        assertEquals(850.75, model.filteredExpense, 0.0)
    }

    @Test fun noCashForOrdinaryDuesOrUnlinkedHistoricalSettlements() {
        assertEquals(CashChange.NONE, cashChange(false, false, false))
        assertEquals(CashChange.NONE, cashChange(true, true, false))
        assertThrows(IllegalArgumentException::class.java) { due.cashTransaction() }
        assertThrows(IllegalArgumentException::class.java) { payment.copy(scope = "UNKNOWN").cashTransaction() }
        assertNull(TransactionDoc(id = "unrelated").settlementEntryId())
    }

    @Test fun netBalanceUsesEveryWalletAndDateAndNeverCountsTheSameSettlementTwice() {
        for (scope in listOf(PERSONAL, BUSINESS)) {
            val opening = TransactionDoc(id = "old", scope = scope.name, paymentMethod = "BANK",
                type = "INCOME", dateMillis = 1L, amount = 1000.0)
            val collect = payment.copy(scope = scope.name, id = "collected", amount = 200.25)
            val pay = collect.copy(id = "paid", direction = "GIVEN", amount = 150.50)
            val other = if (scope == BUSINESS) PERSONAL else BUSINESS
            val otherBook = collect.copy(scope = other.name, id = "other")
            fun balance(vararg items: LedgerEntryDoc) = DashboardCalculator.build(null,
                listOf(opening, otherBook.cashTransaction()) + items.map { it.cashTransaction() },
                listOf(due.copy(scope = scope.name), otherBook) + items,
                FilterPreferences(activeScope = scope, searchQuery = "unmatched"))
            assertEquals(1000.0, balance().dashboardNetBalance, 0.0)
            assertEquals(1200.25, balance(collect).dashboardNetBalance, 0.0)
            val both = balance(collect, pay)
            assertEquals(1049.75, both.dashboardNetBalance, 0.0)
            assertEquals(49.75, both.periodNetCashFlow, 0.0)
            assertTrue(both.filteredTransactions.isEmpty())
            assertEquals(1099.50, balance(collect.copy(amount = 250.0), pay).dashboardNetBalance, 0.0)
            assertEquals(849.50, balance(pay).dashboardNetBalance, 0.0)
            assertEquals(0.0, balance(pay.copy(amount = 1000.0)).dashboardNetBalance, 0.0)
            assertEquals(-0.01, balance(pay.copy(amount = 1000.01)).dashboardNetBalance, 0.0)
        }
    }

    @Test fun personalPaymentsKeepTheirOwnCashAndRestoreOnlyOnce() {
        val received = payment.copy(scope = PERSONAL.name)
        val cash = received.cashTransaction()
        assertEquals(PERSONAL, cash.parsedScope())
        assertEquals(received.id, cash.settlementEntryId())
        val raw = BackupCodec.encode(PERSONAL, AppLanguage.BN, AppCurrency.BDT,
            listOf(cash, payment.copy(id = "b").cashTransaction()), listOf(received, payment.copy(id = "b")))
        val backup = BackupCodec.decode(raw).getOrThrow()
        assertEquals(3, backup.schemaVersion)
        assertEquals(1, backup.transactionCount)
        assertTrue(backup.transactions.isEmpty())
        assertNull(backup.forScope(BUSINESS))
        val restored = backup.ledgerEntries.single()
        assertTrue(restored.linkedCash)
        assertEquals(cash.copy(id = "settled_new"), restored.toDocument("owner", "new").cashTransaction())
    }

    @Test fun changingAmountOrDirectionReusesOneCashIdAndUnmarkingRemovesIt() {
        assertEquals(CashChange.CREATE, cashChange(false, true, false))
        assertEquals(CashChange.UPDATE, cashChange(true, true, true))
        assertEquals(CashChange.REMOVE, cashChange(true, false, true))
        val updated = payment.copy(amount = 5.5, direction = "GIVEN", dateMillis = 10L).cashTransaction()
        assertEquals(payment.cashTransaction().id, updated.id)
        assertEquals(5.5, updated.amount, 0.0)
        assertEquals(TransactionType.EXPENSE, updated.parsedType())
        assertEquals(10L, updated.dateMillis)
        assertNotEquals(updated.id, payment.copy(id = "second").cashTransaction().id)
    }

    @Test fun backupRestoresOnceWithFreshIdsAndPreservesLegacyManualRows() {
        val manual = payment.cashTransaction().copy(id = "manual")
        val oldPayment = payment.copy(id = "legacy")
        val json = BackupCodec.encode(BUSINESS, AppLanguage.BN, AppCurrency.BDT,
            listOf(manual, payment.cashTransaction()), listOf(payment, oldPayment))
        val backup = BackupCodec.decode(json).getOrThrow()
        assertEquals(2, backup.transactionCount)
        assertEquals(1, backup.transactions.size)
        assertFalse(backup.ledgerEntries.last().linkedCash)
        val restored = backup.ledgerEntries.single { it.linkedCash }.toDocument("owner", "fresh")
        val restoredCash = restored.cashTransaction()
        assertEquals("fresh", restoredCash.settlementEntryId())
        assertEquals(payment.cashTransaction().copy(id = restoredCash.id), restoredCash)
        assertTrue(BackupCodec.decode(json.replace("BUSINESS", "PERSONAL")).isFailure)
        val old = BackupCodec.encode(BUSINESS, AppLanguage.BN, AppCurrency.BDT, listOf(manual), listOf(oldPayment))
        assertEquals(1, BackupCodec.decode(old).getOrThrow().transactionCount)
    }
}
