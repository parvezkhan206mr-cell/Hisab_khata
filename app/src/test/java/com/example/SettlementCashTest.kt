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

    @Test fun noCashForOrdinaryDuesPersonalPaymentsOrHistoricalSettlements() {
        assertEquals(CashChange.NONE, cashChange(BUSINESS, false, false, false))
        assertEquals(CashChange.NONE, cashChange(PERSONAL, false, true, false))
        assertEquals(CashChange.NONE, cashChange(BUSINESS, true, true, false))
        assertThrows(IllegalArgumentException::class.java) { due.cashTransaction() }
        assertThrows(IllegalArgumentException::class.java) { payment.copy(scope = PERSONAL.name).cashTransaction() }
        assertNull(TransactionDoc(id = "unrelated").settlementEntryId())
    }

    @Test fun changingAmountOrDirectionReusesOneCashIdAndUnmarkingRemovesIt() {
        assertEquals(CashChange.CREATE, cashChange(BUSINESS, false, true, false))
        assertEquals(CashChange.UPDATE, cashChange(BUSINESS, true, true, true))
        assertEquals(CashChange.REMOVE, cashChange(BUSINESS, true, false, true))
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
