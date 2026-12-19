package com.example.data

import android.content.Context
import com.example.R
import com.example.model.AppCurrency
import com.example.model.AppLanguage
import com.example.model.LedgerDirection
import com.example.model.LedgerEntryDoc
import com.example.model.PaymentMethod
import com.example.model.TransactionCategory
import com.example.model.TransactionDoc
import com.example.model.TransactionType
import com.example.model.UserProfileDoc
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.snapshots
import java.util.Calendar
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class FinanceRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun usersDoc(uid: String) = db.collection("users").document(uid)
    private fun transactionsCol(uid: String) = usersDoc(uid).collection("transactions")
    private fun ledgerCol(uid: String) = usersDoc(uid).collection("ledgerEntries")

    fun observeUserProfile(userId: String): Flow<UserProfileDoc?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user changed; refusing cross-user read." }
        val path = "users/$uid"
        emitAll(
            usersDoc(uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObject(
                        UserProfileDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    handleFlowError(error, OperationType.GET, path, uid)
                    throw error
                }
        )
    }

    fun observeTransactions(userId: String): Flow<List<TransactionDoc>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user changed; refusing cross-user read." }
        val path = "users/$uid/transactions"
        emitAll(
            transactionsCol(uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        TransactionDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.dateMillis }
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeLedgerEntries(userId: String): Flow<List<LedgerEntryDoc>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user changed; refusing cross-user read." }
        val path = "users/$uid/ledgerEntries"
        emitAll(
            ledgerCol(uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        LedgerEntryDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.dateMillis }
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    private fun handleFlowError(
        error: Throwable,
        operationType: OperationType,
        path: String,
        uid: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
    }

    suspend fun ensureProfileAndSeedIfFirstLaunch(
        userId: String,
        displayName: String
    ): Result<Unit> {
        val docPath = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            val existing = usersDoc(uid).get().await()
            if (!existing.exists()) {
                val safeName = displayName.trim().take(100)
                val profilePayload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "language" to AppLanguage.EN.name,
                    "currency" to AppCurrency.BDT.code,
                    "seededSampleData" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                usersDoc(uid).set(profilePayload).await()
                seedSampleRecords(uid)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updatePreferences(
        userId: String,
        language: AppLanguage? = null,
        currency: AppCurrency? = null
    ): Result<Unit> {
        val docPath = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            val updates = mutableMapOf<String, Any>(
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (language != null) updates["language"] = language.name
            if (currency != null) updates["currency"] = currency.code
            usersDoc(uid).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addTransaction(
        userId: String,
        type: TransactionType,
        amount: Double,
        category: TransactionCategory,
        paymentMethod: PaymentMethod,
        note: String,
        dateMillis: Long
    ): Result<Unit> {
        var docPath = "users/$userId/transactions"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            require(amount > 0.0 && amount <= 1_000_000_000.0) { "Amount must be positive" }
            require(dateMillis >= 0L) { "Invalid date" }
            val safeNote = note.trim().take(300)
            val docRef = transactionsCol(uid).document()
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "type" to type.name,
                "amount" to amount,
                "category" to category.name,
                "paymentMethod" to paymentMethod.name,
                "note" to safeNote,
                "dateMillis" to dateMillis,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateTransaction(
        userId: String,
        transactionId: String,
        type: TransactionType,
        amount: Double,
        category: TransactionCategory,
        paymentMethod: PaymentMethod,
        note: String,
        dateMillis: Long
    ): Result<Unit> {
        val docPath = "users/$userId/transactions/$transactionId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            require(transactionId.isNotBlank()) { "Transaction ID required" }
            require(amount > 0.0 && amount <= 1_000_000_000.0) { "Amount must be positive" }
            require(dateMillis >= 0L) { "Invalid date" }
            val safeNote = note.trim().take(300)
            transactionsCol(uid).document(transactionId).update(
                mapOf(
                    "type" to type.name,
                    "amount" to amount,
                    "category" to category.name,
                    "paymentMethod" to paymentMethod.name,
                    "note" to safeNote,
                    "dateMillis" to dateMillis,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteTransaction(userId: String, transactionId: String): Result<Unit> {
        val docPath = "users/$userId/transactions/$transactionId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            require(transactionId.isNotBlank()) { "Transaction ID required" }
            transactionsCol(uid).document(transactionId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addLedgerEntry(
        userId: String,
        contactName: String,
        contactPhone: String,
        direction: LedgerDirection,
        settlement: Boolean,
        amount: Double,
        note: String,
        dateMillis: Long
    ): Result<Unit> {
        var docPath = "users/$userId/ledgerEntries"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            val safeName = contactName.trim().take(80)
            require(safeName.isNotEmpty()) { "Contact name required" }
            require(amount > 0.0 && amount <= 1_000_000_000.0) { "Amount must be positive" }
            require(dateMillis >= 0L) { "Invalid date" }
            val safePhone = contactPhone.trim().take(30)
            val safeNote = note.trim().take(300)
            val docRef = ledgerCol(uid).document()
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "contactName" to safeName,
                "contactPhone" to safePhone,
                "direction" to direction.name,
                "settlement" to settlement,
                "amount" to amount,
                "note" to safeNote,
                "dateMillis" to dateMillis,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateLedgerEntry(
        userId: String,
        entryId: String,
        contactName: String,
        contactPhone: String,
        direction: LedgerDirection,
        settlement: Boolean,
        amount: Double,
        note: String,
        dateMillis: Long
    ): Result<Unit> {
        val docPath = "users/$userId/ledgerEntries/$entryId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            require(entryId.isNotBlank()) { "Entry ID required" }
            val safeName = contactName.trim().take(80)
            require(safeName.isNotEmpty()) { "Contact name required" }
            require(amount > 0.0 && amount <= 1_000_000_000.0) { "Amount must be positive" }
            require(dateMillis >= 0L) { "Invalid date" }
            ledgerCol(uid).document(entryId).update(
                mapOf(
                    "contactName" to safeName,
                    "contactPhone" to contactPhone.trim().take(30),
                    "direction" to direction.name,
                    "settlement" to settlement,
                    "amount" to amount,
                    "note" to note.trim().take(300),
                    "dateMillis" to dateMillis,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteLedgerEntry(userId: String, entryId: String): Result<Unit> {
        val docPath = "users/$userId/ledgerEntries/$entryId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            require(entryId.isNotBlank()) { "Entry ID required" }
            ledgerCol(uid).document(entryId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteContactLedger(userId: String, entryIds: List<String>): Result<Unit> {
        val path = "users/$userId/ledgerEntries"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            entryIds.filter { it.isNotBlank() }.chunked(450).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { id -> batch.delete(ledgerCol(uid).document(id)) }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun clearAllData(userId: String): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            deleteAllUserCollections(uid)
            usersDoc(uid).update(
                mapOf(
                    "seededSampleData" to false,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun syncNow(userId: String): Result<Long> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            usersDoc(uid).get(Source.SERVER).await()
            transactionsCol(uid).get(Source.SERVER).await()
            ledgerCol(uid).get(Source.SERVER).await()
            Result.success(System.currentTimeMillis())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun restoreBackup(
        userId: String,
        payload: BackupPayload,
        replaceExisting: Boolean
    ): Result<RestoreSummary> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            if (replaceExisting) {
                deleteAllUserCollections(uid)
            }

            val txMaps = payload.transactions.map { item ->
                transactionsCol(uid).document() to mapOf(
                    "userId" to uid,
                    "type" to item.type.name,
                    "amount" to item.amount,
                    "category" to item.category.name,
                    "paymentMethod" to item.paymentMethod.name,
                    "note" to item.note.trim().take(300),
                    "dateMillis" to item.dateMillis.coerceAtLeast(0L),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            }

            val ledgerMaps = payload.ledgerEntries.map { entry ->
                ledgerCol(uid).document() to mapOf(
                    "userId" to uid,
                    "contactName" to entry.contactName.trim().take(80),
                    "contactPhone" to entry.contactPhone.trim().take(30),
                    "direction" to entry.direction.name,
                    "settlement" to entry.settlement,
                    "amount" to entry.amount,
                    "note" to entry.note.trim().take(300),
                    "dateMillis" to entry.dateMillis.coerceAtLeast(0L),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            }

            (txMaps + ledgerMaps).chunked(450).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { (ref, data) -> batch.set(ref, data) }
                batch.commit().await()
            }

            usersDoc(uid).update(
                mapOf(
                    "language" to payload.language.name,
                    "currency" to payload.currency.code,
                    "seededSampleData" to false,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            Result.success(
                RestoreSummary(
                    transactionsRestored = txMaps.size,
                    ledgerEntriesRestored = ledgerMaps.size
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAccountDataAndProfile(userId: String): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            deleteAllUserCollections(uid)
            usersDoc(uid).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun resetToSampleData(userId: String): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            deleteAllUserCollections(uid)
            seedSampleRecords(uid)
            usersDoc(uid).update(
                mapOf(
                    "seededSampleData" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    private suspend fun deleteAllUserCollections(uid: String) {
        val txSnap = transactionsCol(uid).get().await()
        val leSnap = ledgerCol(uid).get().await()
        val refs = txSnap.documents.map { it.reference } + leSnap.documents.map { it.reference }
        refs.chunked(450).forEach { chunk ->
            val batch = db.batch()
            chunk.forEach { batch.delete(it) }
            batch.commit().await()
        }
    }

    private suspend fun seedSampleRecords(uid: String) {
        val nowCal = Calendar.getInstance()
        fun daysAgo(days: Int, hour: Int = 11): Long {
            val cal = (nowCal.clone() as Calendar).apply {
                add(Calendar.DAY_OF_YEAR, -days)
                set(Calendar.HOUR_OF_DAY, hour)
                set(Calendar.MINUTE, 15)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            return cal.timeInMillis
        }

        val sampleTransactions = listOf(
            SampleTx(TransactionType.INCOME, 48000.0, TransactionCategory.SALARY_FREELANCE, PaymentMethod.BANK, "Monthly Salary", daysAgo(12, 10)),
            SampleTx(TransactionType.EXPENSE, 16500.0, TransactionCategory.RENT_BILLS, PaymentMethod.BANK, "House Rent & Utility Bill", daysAgo(10, 14)),
            SampleTx(TransactionType.EXPENSE, 3450.0, TransactionCategory.FOOD, PaymentMethod.MFS, "Monthly Groceries at Swapno", daysAgo(8, 18)),
            SampleTx(TransactionType.INCOME, 14500.0, TransactionCategory.SALARY_FREELANCE, PaymentMethod.MFS, "UI Design Freelance Milestone", daysAgo(6, 16)),
            SampleTx(TransactionType.EXPENSE, 1820.0, TransactionCategory.FOOD, PaymentMethod.CASH, "Fresh Vegetables, Fish & Fruits", daysAgo(4, 9)),
            SampleTx(TransactionType.EXPENSE, 1200.0, TransactionCategory.RENT_BILLS, PaymentMethod.MFS, "Broadband & Mobile Recharge", daysAgo(3, 12)),
            SampleTx(TransactionType.EXPENSE, 5000.0, TransactionCategory.SAVINGS, PaymentMethod.BANK, "Monthly DPS Transfer", daysAgo(3, 15)),
            SampleTx(TransactionType.EXPENSE, 780.0, TransactionCategory.HEALTH, PaymentMethod.CASH, "Pharmacy & Vitamins", daysAgo(2, 19)),
            SampleTx(TransactionType.EXPENSE, 960.0, TransactionCategory.FOOD, PaymentMethod.MFS, "Coffee & Dinner with Friends", daysAgo(1, 20)),
            SampleTx(TransactionType.EXPENSE, 420.0, TransactionCategory.TRANSPORT, PaymentMethod.CASH, "CNG & Rickshaw Commute", daysAgo(0, 10)),
            // Last month comparison entries
            SampleTx(TransactionType.INCOME, 45000.0, TransactionCategory.SALARY_FREELANCE, PaymentMethod.BANK, "Previous Month Salary", daysAgo(35, 10)),
            SampleTx(TransactionType.EXPENSE, 16200.0, TransactionCategory.RENT_BILLS, PaymentMethod.BANK, "Previous Month Rent", daysAgo(34, 14)),
            SampleTx(TransactionType.EXPENSE, 4200.0, TransactionCategory.SHOPPING, PaymentMethod.MFS, "Winter Jacket & Essentials", daysAgo(32, 17))
        )

        val sampleLedger = listOf(
            SampleLedger("Rahim Bhai", "01711-234567", LedgerDirection.GIVEN, false, 2500.0, "Hospital emergency help", daysAgo(9, 13)),
            SampleLedger("Rahim Bhai", "01711-234567", LedgerDirection.TAKEN, true, 1000.0, "Partial return via bKash", daysAgo(2, 18)),
            SampleLedger("Nusrat Apa", "01819-876543", LedgerDirection.TAKEN, false, 1800.0, "Shared family gift contribution", daysAgo(5, 15)),
            SampleLedger("Tariq Uncle", "01912-345678", LedgerDirection.GIVEN, false, 3000.0, "Hardware & bill advance", daysAgo(3, 11)),
            SampleLedger("Tanvir", "01670-112233", LedgerDirection.GIVEN, false, 1200.0, "Group dinner split", daysAgo(7, 21)),
            SampleLedger("Tanvir", "01670-112233", LedgerDirection.TAKEN, true, 1200.0, "Settled in cash", daysAgo(1, 14))
        )

        val batch = db.batch()
        sampleTransactions.forEach { item ->
            val ref = transactionsCol(uid).document()
            batch.set(
                ref,
                mapOf(
                    "userId" to uid,
                    "type" to item.type.name,
                    "amount" to item.amount,
                    "category" to item.category.name,
                    "paymentMethod" to item.paymentMethod.name,
                    "note" to item.note,
                    "dateMillis" to item.dateMillis,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        }
        sampleLedger.forEach { entry ->
            val ref = ledgerCol(uid).document()
            batch.set(
                ref,
                mapOf(
                    "userId" to uid,
                    "contactName" to entry.contactName,
                    "contactPhone" to entry.contactPhone,
                    "direction" to entry.direction.name,
                    "settlement" to entry.settlement,
                    "amount" to entry.amount,
                    "note" to entry.note,
                    "dateMillis" to entry.dateMillis,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        }
        batch.commit().await()
    }

    private data class SampleTx(
        val type: TransactionType,
        val amount: Double,
        val category: TransactionCategory,
        val paymentMethod: PaymentMethod,
        val note: String,
        val dateMillis: Long
    )

    private data class SampleLedger(
        val contactName: String,
        val contactPhone: String,
        val direction: LedgerDirection,
        val settlement: Boolean,
        val amount: Double,
        val note: String,
        val dateMillis: Long
    )
}
