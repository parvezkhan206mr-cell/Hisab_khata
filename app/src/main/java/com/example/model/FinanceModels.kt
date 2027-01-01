package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class AppLanguage {
    EN,
    BN;

    companion object {
        fun fromRaw(raw: String?): AppLanguage =
            entries.firstOrNull { it.name == raw } ?: EN
    }
}

enum class AccountScope(
    val labelEn: String,
    val labelBn: String
) {
    PERSONAL("Personal", "ব্যক্তিগত"),
    BUSINESS("Business", "ব্যবসা");

    companion object {
        fun fromRaw(raw: String?): AccountScope =
            entries.firstOrNull { it.name == raw } ?: PERSONAL
    }
}

enum class AppCurrency(
    val code: String,
    val symbol: String,
    val labelEn: String,
    val labelBn: String
) {
    BDT("BDT", "৳", "BDT (৳ Taka)", "টাকা (৳ BDT)"),
    USD("USD", "$", "USD ($ Dollar)", "ডলার ($ USD)"),
    INR("INR", "₹", "INR (₹ Rupee)", "রুপি (₹ INR)"),
    EUR("EUR", "€", "EUR (€ Euro)", "ইউরো (€ EUR)"),
    GBP("GBP", "£", "GBP (£ Pound)", "পাউন্ড (£ GBP)");

    companion object {
        fun fromRaw(raw: String?): AppCurrency =
            entries.firstOrNull { it.code == raw } ?: BDT
    }
}

enum class TransactionType {
    INCOME,
    EXPENSE;

    companion object {
        fun fromRaw(raw: String?): TransactionType =
            entries.firstOrNull { it.name == raw } ?: EXPENSE
    }
}

enum class TransactionCategory(
    val labelEn: String,
    val labelBn: String,
    val isIncomeDefault: Boolean
) {
    FOOD("Food & Groceries", "খাবার ও বাজার", false),
    TRANSPORT("Transport", "যাতায়াত", false),
    RENT_BILLS("Rent & Bills", "ভাড়া ও বিল", false),
    SHOPPING("Shopping", "কেনাকাটা", false),
    HEALTH("Health", "স্বাস্থ্য ও চিকিৎসা", false),
    SALARY_FREELANCE("Salary & Freelance", "বেতন ও ফ্রিল্যান্স", true),
    SALES("Business Sales", "বিক্রয় আয়", true),
    INVENTORY("Stock purchases", "পণ্য কেনা", false),
    BUSINESS_EXPENSE("Business Expense", "ব্যবসায়িক খরচ", false),
    SAVINGS("Savings", "সঞ্চয়", true),
    OTHER("Other", "অন্যান্য", false);

    companion object {
        fun fromRaw(raw: String?): TransactionCategory =
            entries.firstOrNull { it.name == raw } ?: OTHER

        fun forType(type: TransactionType, scope: AccountScope): List<TransactionCategory> =
            when (type) {
                TransactionType.INCOME -> if (scope == AccountScope.BUSINESS) {
                    listOf(SALES, SAVINGS, OTHER)
                } else {
                    listOf(SALARY_FREELANCE, SAVINGS, OTHER)
                }
                TransactionType.EXPENSE -> if (scope == AccountScope.BUSINESS) {
                    listOf(BUSINESS_EXPENSE, INVENTORY, RENT_BILLS, TRANSPORT, SAVINGS, OTHER)
                } else {
                    listOf(FOOD, TRANSPORT, RENT_BILLS, SHOPPING, HEALTH, SAVINGS, OTHER)
                }
            }
    }
}

/** Only paid entries are included. Outstanding balances stay in the contact ledger. */
data class BusinessTotals(
    val sales: Double,
    val purchases: Double,
    val otherIncome: Double,
    val otherExpenses: Double
) {
    companion object {
        fun from(transactions: List<TransactionDoc>): BusinessTotals {
            val sales = MoneyMath.Accumulator()
            val purchases = MoneyMath.Accumulator()
            val otherIncome = MoneyMath.Accumulator()
            val otherExpenses = MoneyMath.Accumulator()
            for (tx in transactions) {
                if (tx.parsedScope() != AccountScope.BUSINESS) continue
                val income = tx.parsedType() == TransactionType.INCOME
                when {
                    income && tx.parsedCategory() == TransactionCategory.SALES -> sales.add(tx.amount)
                    income -> otherIncome.add(tx.amount)
                    tx.parsedCategory() == TransactionCategory.INVENTORY -> purchases.add(tx.amount)
                    else -> otherExpenses.add(tx.amount)
                }
            }
            return BusinessTotals(sales.value(), purchases.value(), otherIncome.value(), otherExpenses.value())
        }
    }
}

enum class PaymentMethod(
    val labelEn: String,
    val labelBn: String
) {
    CASH("Cash", "নগদ"),
    BANK("Bank", "ব্যাংক"),
    BKASH("bKash", "বিকাশ"),
    NAGAD("Nagad", "নগদ (Nagad)"),
    ROCKET("Rocket", "রকেট"),
    MFS("Mobile Wallet", "মোবাইল ওয়ালেট"),
    OTHER_ACCOUNT("Other Account", "অন্য অ্যাকাউন্ট");

    companion object {
        fun fromRaw(raw: String?): PaymentMethod =
            entries.firstOrNull { it.name == raw } ?: CASH
    }
}

enum class LedgerDirection {
    GIVEN,
    TAKEN;

    companion object {
        fun fromRaw(raw: String?): LedgerDirection =
            entries.firstOrNull { it.name == raw } ?: GIVEN
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfileDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val language: String = "EN",
    val currency: String = "BDT",
    val seededSampleData: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TransactionDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val type: String = "EXPENSE",
    val amount: Double = 0.0,
    val category: String = "OTHER",
    val paymentMethod: String = "CASH",
    val note: String = "",
    val dateMillis: Long = 0L,
    val scope: String = "PERSONAL",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun parsedType(): TransactionType = TransactionType.fromRaw(type)
    fun parsedCategory(): TransactionCategory = TransactionCategory.fromRaw(category)
    fun parsedPaymentMethod(): PaymentMethod = PaymentMethod.fromRaw(paymentMethod)
    fun parsedScope(): AccountScope = AccountScope.fromRaw(scope)
}

@Keep
@IgnoreExtraProperties
data class LedgerEntryDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val contactName: String = "",
    val contactPhone: String = "",
    val direction: String = "GIVEN",
    val settlement: Boolean = false,
    val amount: Double = 0.0,
    val note: String = "",
    val dateMillis: Long = 0L,
    val scope: String = "PERSONAL",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun parsedDirection(): LedgerDirection = LedgerDirection.fromRaw(direction)
    fun parsedScope(): AccountScope = AccountScope.fromRaw(scope)
}

data class ContactLedgerSummary(
    val scope: AccountScope,
    val key: String,
    val contactName: String,
    val contactPhone: String,
    val totalGiven: Double,
    val totalTaken: Double,
    val netBalance: Double, // Positive = Receivable (পাওনা), Negative = Payable (দেনা)
    val lastDateMillis: Long,
    val entries: List<LedgerEntryDoc>
)

data class CategoryBreakdown(
    val category: TransactionCategory,
    val amount: Double,
    val percentage: Float
)

data class MonthlyTrendPoint(
    val year: Int,
    val monthZeroBased: Int,
    val shortLabel: String,
    val income: Double,
    val expense: Double,
    val isSelected: Boolean
)

data class WalletBalanceSummary(
    val method: PaymentMethod,
    val income: Double,
    val expense: Double,
    val netBalance: Double
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
