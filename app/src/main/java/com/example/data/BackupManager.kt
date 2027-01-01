package com.example.data

import com.example.model.AccountScope
import com.example.model.AppCurrency
import com.example.model.AppLanguage
import com.example.model.LedgerDirection
import com.example.model.LedgerEntryDoc
import com.example.model.PaymentMethod
import com.example.model.TransactionCategory
import com.example.model.TransactionDoc
import com.example.model.TransactionType
import com.example.model.cashTransaction
import com.example.model.settlementEntryId
import org.json.JSONArray
import org.json.JSONObject

const val BACKUP_SCHEMA_VERSION = 3
private const val MAX_BACKUP_RECORDS = 5000

data class BackupTransactionItem(
    val type: TransactionType,
    val amount: Double,
    val category: TransactionCategory,
    val paymentMethod: PaymentMethod,
    val note: String,
    val dateMillis: Long,
    val scope: AccountScope = AccountScope.PERSONAL
)

data class BackupLedgerItem(
    val contactName: String,
    val contactPhone: String,
    val direction: LedgerDirection,
    val settlement: Boolean,
    val amount: Double,
    val note: String,
    val dateMillis: Long,
    val scope: AccountScope = AccountScope.PERSONAL,
    val linkedCash: Boolean = false
) {
    fun toDocument(userId: String, newId: String) = LedgerEntryDoc(
        id = newId, userId = userId, scope = scope.name, contactName = contactName,
        contactPhone = contactPhone, direction = direction.name, settlement = settlement,
        amount = amount, note = note, dateMillis = dateMillis
    )
}

data class BackupPayload(
    val schemaVersion: Int,
    val exportedAtMillis: Long,
    val language: AppLanguage,
    val currency: AppCurrency,
    val transactions: List<BackupTransactionItem>,
    val ledgerEntries: List<BackupLedgerItem>
) {
    val transactionCount: Int get() = transactions.size + ledgerEntries.count { it.linkedCash }

    // Version 1 files may contain both books. Show and restore only matching rows.
    fun forScope(scope: AccountScope): BackupPayload? = copy(
        transactions = transactions.filter { it.scope == scope },
        ledgerEntries = ledgerEntries.filter { it.scope == scope }
    ).takeIf { it.transactions.isNotEmpty() || it.ledgerEntries.isNotEmpty() }
}

data class RestoreSummary(
    val transactionsRestored: Int,
    val ledgerEntriesRestored: Int
)

object BackupCodec {

    fun encode(
        scope: AccountScope,
        language: AppLanguage,
        currency: AppCurrency,
        transactions: List<TransactionDoc>,
        ledgerEntries: List<LedgerEntryDoc>,
        exportedAtMillis: Long = System.currentTimeMillis()
    ): String {
        // Save a linked pair once. Restore regenerates the cash row with the new ledger ID.
        val linked = mutableMapOf<String, TransactionDoc>()
        val txArray = JSONArray()
        transactions.filter { it.parsedScope() == scope }.forEach { tx ->
            val entryId = tx.settlementEntryId()
            if (entryId != null) {
                require(linked.put(entryId, tx) == null)
                return@forEach
            }
            txArray.put(
                JSONObject().apply {
                    put("type", tx.parsedType().name)
                    put("amount", tx.amount)
                    put("category", tx.parsedCategory().name)
                    put("paymentMethod", tx.parsedPaymentMethod().name)
                    put("note", tx.note.take(300))
                    put("dateMillis", tx.dateMillis.coerceAtLeast(0L))
                    put("scope", tx.parsedScope().name)
                }
            )
        }

        val ledgerArray = JSONArray()
        val hasLinkedCash = linked.isNotEmpty()
        ledgerEntries.filter { it.parsedScope() == scope }.forEach { entry ->
            val cash = linked.remove(entry.id)
            if (cash != null) {
                require(entry.settlement && entry.cashTransaction() == cash.copy(createdAt = null, updatedAt = null)) {
                    "Cash and ledger changes are still syncing. Retry the backup after sync."
                }
            }
            ledgerArray.put(
                JSONObject().apply {
                    put("contactName", entry.contactName.trim().take(80))
                    put("contactPhone", entry.contactPhone.trim().take(30))
                    put("direction", entry.parsedDirection().name)
                    put("settlement", entry.settlement)
                    if (cash != null) put("linkedCash", true)
                    put("amount", entry.amount)
                    put("note", entry.note.take(300))
                    put("dateMillis", entry.dateMillis.coerceAtLeast(0L))
                    put("scope", entry.parsedScope().name)
                }
            )
        }

        require(linked.isEmpty()) { "A linked payment is still syncing. Retry the backup after sync." }
        return JSONObject().apply {
            put("app", "HisabKhata")
            // Personal links were introduced in v3. Keep older compatible formats when possible.
            put("schemaVersion", when {
                !hasLinkedCash -> 1
                scope == AccountScope.BUSINESS -> 2
                else -> BACKUP_SCHEMA_VERSION
            })
            put("scope", scope.name)
            put("exportedAtMillis", exportedAtMillis)
            put("language", language.name)
            put("currency", currency.code)
            put("transactions", txArray)
            put("ledgerEntries", ledgerArray)
        }.toString(2)
    }

    fun decode(rawJson: String): Result<BackupPayload> = runCatching {
        require(rawJson.isNotBlank()) { "Backup file is empty." }
        require(rawJson.length <= 10_000_000) { "Backup file is too large." }

        val root = JSONObject(rawJson)
        val appTag = root.optString("app", "")
        require(appTag.isEmpty() || appTag.equals("HisabKhata", ignoreCase = true)) {
            "Unrecognized backup file format."
        }
        val version = root.optInt("schemaVersion", 1)
        require(version in 1..BACKUP_SCHEMA_VERSION) {
            "Unsupported backup version: $version"
        }

        val exportedAt = root.optLong("exportedAtMillis", System.currentTimeMillis()).coerceAtLeast(0L)
        val language = AppLanguage.fromRaw(root.optString("language", AppLanguage.EN.name))
        val currency = AppCurrency.fromRaw(root.optString("currency", AppCurrency.BDT.code))

        fun readScope(item: JSONObject): AccountScope {
            // Untagged legacy records are personal. Unknown or contradictory tags are invalid.
            val raw = item.optString("scope", AccountScope.PERSONAL.name)
            val scope = AccountScope.valueOf(raw)
            require(!root.has("scope") || root.getString("scope") == scope.name) {
                "Backup contains conflicting account labels."
            }
            return scope
        }

        val txArray = if (root.has("transactions")) root.getJSONArray("transactions") else JSONArray()
        require(txArray.length() <= MAX_BACKUP_RECORDS) { "Too many transactions in backup." }
        val transactions = buildList {
            for (i in 0 until txArray.length()) {
                val obj = txArray.optJSONObject(i) ?: continue
                val amount = obj.optDouble("amount", Double.NaN)
                if (!amount.isFinite() || amount <= 0.0 || amount > 1_000_000_000.0) continue
                val type = TransactionType.fromRaw(obj.optString("type", "EXPENSE"))
                val category = TransactionCategory.fromRaw(obj.optString("category", "OTHER"))
                val method = PaymentMethod.fromRaw(obj.optString("paymentMethod", "CASH"))
                val note = obj.optString("note", "").trim().take(300)
                val dateMillis = obj.optLong("dateMillis", System.currentTimeMillis()).coerceAtLeast(0L)
                val scope = readScope(obj)
                add(
                    BackupTransactionItem(
                        type = type,
                        amount = amount,
                        category = category,
                        paymentMethod = method,
                        note = note,
                        dateMillis = dateMillis,
                        scope = scope
                    )
                )
            }
        }

        val ledgerArray = if (root.has("ledgerEntries")) root.getJSONArray("ledgerEntries") else JSONArray()
        require(ledgerArray.length() <= MAX_BACKUP_RECORDS) { "Too many ledger entries in backup." }
        val ledgerEntries = buildList {
            for (i in 0 until ledgerArray.length()) {
                val obj = ledgerArray.optJSONObject(i) ?: continue
                val name = obj.optString("contactName", "").trim().take(80)
                val amount = obj.optDouble("amount", Double.NaN)
                if (name.isEmpty() || !amount.isFinite() || amount <= 0.0 || amount > 1_000_000_000.0) {
                    continue
                }
                val phone = obj.optString("contactPhone", "").trim().take(30)
                val direction = LedgerDirection.fromRaw(obj.optString("direction", "GIVEN"))
                val settlement = obj.optBoolean("settlement", false)
                val note = obj.optString("note", "").trim().take(300)
                val dateMillis = obj.optLong("dateMillis", System.currentTimeMillis()).coerceAtLeast(0L)
                val scope = readScope(obj)
                val linkedCash = obj.has("linkedCash") && obj.getBoolean("linkedCash")
                val linkVersion = if (scope == AccountScope.BUSINESS) 2 else 3
                require(!linkedCash || (version >= linkVersion && settlement && root.has("scope"))) {
                    "Invalid settlement link."
                }
                add(
                    BackupLedgerItem(
                        linkedCash = linkedCash,
                        contactName = name,
                        contactPhone = phone,
                        direction = direction,
                        settlement = settlement,
                        amount = amount,
                        note = note,
                        dateMillis = dateMillis,
                        scope = scope
                    )
                )
            }
        }

        require(transactions.size == txArray.length() && ledgerEntries.size == ledgerArray.length()) {
            "Some backup entries are invalid. No changes were made."
        }
        require(transactions.isNotEmpty() || ledgerEntries.isNotEmpty()) {
            "Backup file contains no valid entries."
        }

        BackupPayload(
            schemaVersion = version,
            exportedAtMillis = exportedAt,
            language = language,
            currency = currency,
            transactions = transactions,
            ledgerEntries = ledgerEntries
        )
    }
}
