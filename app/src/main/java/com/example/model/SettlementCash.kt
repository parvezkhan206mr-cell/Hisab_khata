package com.example.model

// Firestore auto-IDs are alphanumeric. Reserve a separate transaction ID namespace so
// the link survives sync without adding fields to either collection's security rules.
private const val CASH_PREFIX = "settled_"

internal fun settlementCashId(entryId: String) = CASH_PREFIX + entryId

internal fun TransactionDoc.settlementEntryId(): String? =
    if (parsedScope() == AccountScope.BUSINESS && id.startsWith(CASH_PREFIX)) {
        id.removePrefix(CASH_PREFIX).takeIf { it.isNotBlank() }
    } else null

internal enum class CashChange { NONE, CREATE, UPDATE, REMOVE }

internal fun cashChange(
    scope: AccountScope,
    wasSettlement: Boolean,
    isSettlement: Boolean,
    linked: Boolean
): CashChange = when {
    scope != AccountScope.BUSINESS -> CashChange.NONE
    linked -> if (isSettlement) CashChange.UPDATE else CashChange.REMOVE
    // A historical payment may already have a manually entered cash transaction.
    wasSettlement || !isSettlement -> CashChange.NONE
    else -> CashChange.CREATE
}

internal fun LedgerEntryDoc.cashTransaction(): TransactionDoc {
    require(parsedScope() == AccountScope.BUSINESS && settlement && id.isNotBlank())
    val type = when (parsedDirection()) {
        LedgerDirection.TAKEN -> TransactionType.INCOME
        LedgerDirection.GIVEN -> TransactionType.EXPENSE
    }
    return TransactionDoc(
        id = settlementCashId(id),
        userId = userId,
        type = type.name,
        amount = amount,
        // Settling an outstanding balance is not another sale or inventory purchase.
        category = TransactionCategory.OTHER.name,
        paymentMethod = PaymentMethod.CASH.name,
        note = listOf(contactName.trim(), note.trim()).filter { it.isNotBlank() }
            .joinToString(" · ").take(300),
        dateMillis = dateMillis,
        scope = AccountScope.BUSINESS.name
    )
}
