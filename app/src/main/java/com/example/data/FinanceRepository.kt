package com.example.data

import android.content.Context
import com.example.R
import com.example.model.AccountScope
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
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.snapshots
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
            ?: throw IllegalStateException("Sign in before accessing Firestore.")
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
                .snapshots(MetadataChanges.INCLUDE)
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
                .snapshots(MetadataChanges.INCLUDE)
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
                .snapshots(MetadataChanges.INCLUDE)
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

    suspend fun ensureUserProfile(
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
                    "seededSampleData" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                usersDoc(uid).set(profilePayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    private suspend fun updateOrCreateUserProfile(
        uid: String,
        language: AppLanguage? = null,
        currency: AppCurrency? = null,
        seededSampleData: Boolean = false
    ) {
        val docRef = usersDoc(uid)
        val snapshot = docRef.get().await()
        if (snapshot.exists()) {
            val updates = mutableMapOf<String, Any>(
                "seededSampleData" to seededSampleData,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (language != null) updates["language"] = language.name
            if (currency != null) updates["currency"] = currency.code
            docRef.update(updates).await()
        } else {
            val safeName = (auth.currentUser?.displayName ?: auth.currentUser?.email ?: "")
                .trim()
                .take(100)
            val payload = mapOf(
                "userId" to uid,
                "displayName" to safeName,
                "language" to (language ?: AppLanguage.EN).name,
                "currency" to (currency ?: AppCurrency.BDT).code,
                "seededSampleData" to seededSampleData,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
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
            updateOrCreateUserProfile(
                uid = uid,
                language = language,
                currency = currency
            )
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
        dateMillis: Long,
        scope: AccountScope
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
                "scope" to scope.name,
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
        dateMillis: Long,
        scope: AccountScope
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
                "scope" to scope.name,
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

    suspend fun clearBook(userId: String, scope: AccountScope): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            deleteRecords(recordReferences(uid, scope))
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
        scope: AccountScope,
        payload: BackupPayload,
        replaceExisting: Boolean
    ): Result<RestoreSummary> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            require(payload.forScope(scope) == payload) { "Choose a non-empty backup for this book." }
            // Snapshot the old IDs first. Never clear a book before its replacement has been written.
            val oldRecords = if (replaceExisting) recordReferences(uid, scope) else emptyList()

            val txMaps = payload.transactions.map { item ->
                transactionsCol(uid).document() to mapOf(
                    "userId" to uid,
                    "type" to item.type.name,
                    "amount" to item.amount,
                    "category" to item.category.name,
                    "paymentMethod" to item.paymentMethod.name,
                    "note" to item.note.trim().take(300),
                    "dateMillis" to item.dateMillis.coerceAtLeast(0L),
                    "scope" to item.scope.name,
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
                    "scope" to entry.scope.name,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            }

            val writes = txMaps + ledgerMaps
            if (writes.size + oldRecords.size <= 450) {
                val batch = db.batch()
                writes.forEach { (ref, data) -> batch.set(ref, data) }
                oldRecords.forEach { batch.delete(it) }
                batch.commit().await()
            } else {
                writes.chunked(450).forEach { chunk ->
                    val batch = db.batch()
                    chunk.forEach { (ref, data) -> batch.set(ref, data) }
                    batch.commit().await()
                }
                deleteRecords(oldRecords)
            }
            // Language and currency belong to the sign-in profile, not a restored book.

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
            deleteRecords(recordReferences(uid, scope = null))
            usersDoc(uid).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // Only authenticated account deletion passes null. Fetch both snapshots before deleting
    // anything because older Personal documents may have no scope field to query.
    private suspend fun recordReferences(uid: String, scope: AccountScope?): List<DocumentReference> {
        val tx = transactionsCol(uid).get(Source.SERVER).await()
        val ledger = ledgerCol(uid).get(Source.SERVER).await()
        return (tx.documents + ledger.documents)
            .filter { scope == null || matchesBook(it.get("scope"), scope) }
            .map { it.reference }
    }

    private suspend fun deleteRecords(refs: List<DocumentReference>) {
        refs.chunked(450).forEach { chunk ->
            val batch = db.batch()
            chunk.forEach { batch.delete(it) }
            batch.commit().await()
        }
    }
}

internal fun matchesBook(raw: Any?, scope: AccountScope): Boolean =
    raw == scope.name || (raw == null && scope == AccountScope.PERSONAL)
