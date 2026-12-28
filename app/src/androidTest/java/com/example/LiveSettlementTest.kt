package com.example

import android.util.Log
import androidx.lifecycle.viewModelScope
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.data.FinanceRepository
import com.example.model.AccountScope
import com.example.model.AccountScope.BUSINESS
import com.example.model.AccountScope.PERSONAL
import com.example.model.LedgerEntryDoc
import com.example.model.PaymentMethod
import com.example.model.UiState
import com.example.ui.FinanceDashboardUiModel
import com.example.ui.FinanceViewModel
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.QuerySnapshot
import java.util.UUID
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.tasks.await
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Explicit opt-in only. Runs against the configured server with a fresh, disposable identity. */
@RunWith(AndroidJUnit4::class)
class LiveSettlementTest {
    private var stage = "setup"
    private fun report(message: String) { Log.i("SettlementQA", message) }

    private fun code(error: Throwable): String = when (error) {
        is FirebaseAuthException -> error.errorCode
        is FirebaseFirestoreException -> error.code.name
        else -> error.javaClass.simpleName
    }

    @Test fun businessCashRoundTrip() {
        val target = InstrumentationRegistry.getArguments().getString("settlementTarget")
        assumeTrue(target == "emulator" || target == "disposable")
        runBlocking {
            try {
                runScenario(target == "emulator")
            } catch (e: Throwable) {
                val line = e.stackTrace.firstOrNull { it.fileName == "LiveSettlementTest.kt" }?.lineNumber
                report("FAIL $stage ${code(e)} line=$line")
                throw AssertionError("Live check failed at $stage")
            }
        }
    }

    private suspend fun runScenario(emulator: Boolean) {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        check(BuildConfig.DEBUG)
        val project = checkNotNull(FirebaseApp.getInstance().options.projectId)
        if (emulator) {
            check(project == "demo-hisabkhata")
        } else {
            check(!project.startsWith("demo-"))
            FirebaseAppCheck.getInstance().installAppCheckProviderFactory(PlayIntegrityAppCheckProviderFactory.getInstance())
        }
        val auth = FirebaseAuth.getInstance()
        check(auth.currentUser == null)
        val db = FirebaseFirestore.getInstance(context.getString(R.string.firestore_database_id))
        if (emulator) {
            auth.useEmulator("10.0.2.2", 9099)
            db.useEmulator("10.0.2.2", 8085)
            report("PASS isolated Firebase emulators selected")
        } else {
            check(db.firestoreSettings.host == "firestore.googleapis.com")
            report("PASS live Firebase selected")
        }
        val repo = FinanceRepository(context)
        stage = "registration"
        val result = if (emulator) {
            auth.signInAnonymously().await()
        } else {
            auth.createUserWithEmailAndPassword(
                "hisab-qa-${UUID.randomUUID()}@example.com", "Q7!a${UUID.randomUUID()}"
            ).await()
        }
        val user = checkNotNull(result.user)
        check(result.additionalUserInfo?.isNewUser == true)
        val uid = user.uid
        val profile = db.collection("users").document(uid)
        val ledger = profile.collection("ledgerEntries")
        val cash = profile.collection("transactions")
        var ownsData = false
        var vm: FinanceViewModel? = null
        try {
            report("PASS new test identity")
            withTimeout(120_000) {
                stage = "empty-account"
                check(!profile.get(Source.SERVER).await().exists())
                check(ledger.get(Source.SERVER).await().isEmpty && cash.get(Source.SERVER).await().isEmpty)
                ownsData = true
                if (emulator) {
                    stage = "rules"
                    val rejection = runCatching { cash.document("invalid").set(mapOf("amount" to -1)).await() }.exceptionOrNull()
                    check((rejection as? FirebaseFirestoreException)?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED)
                    report("PASS invalid test write denied")
                }
                stage = "profile"
                repo.ensureUserProfile(uid, "Settlement QA").getOrThrow()
                val model = FinanceViewModel(repo, uid, "Settlement QA", BUSINESS)
                vm = model
                suspend fun state(test: (FinanceDashboardUiModel) -> Boolean): FinanceDashboardUiModel {
                    val value = withTimeout(20_000) {
                        model.uiState.first { it is UiState.Error || it is UiState.Success && test(it.data) }
                    }
                    return (value as UiState.Success).data
                }
                // An active snapshot listener may still be waiting for its server watch to
                // acknowledge the commit even after the write task itself completes.
                suspend fun confirmed(collection: CollectionReference, name: String): QuerySnapshot {
                    for (attempt in 1..40) {
                        val snapshot = collection.get(Source.SERVER).await()
                        check(!snapshot.metadata.isFromCache)
                        if (!snapshot.metadata.hasPendingWrites()) return snapshot
                        if (attempt == 1) report("WAIT $stage $name pending writes")
                        delay(200)
                    }
                    error("Unconfirmed write")
                }
                suspend fun verify(
                    count: Int, due: Double, owed: Double, balance: Double, book: AccountScope = BUSINESS
                ): List<LedgerEntryDoc> {
                    db.waitForPendingWrites().await()
                    val rows = confirmed(ledger, "ledger").documents.filter { it.getString("scope") == book.name }
                    val tx = confirmed(cash, "cash").documents.filter { it.getString("scope") == book.name }
                    check(rows.size == 2 + count && tx.size == count)
                    check((rows + tx).all {
                        it.getString("userId") == uid &&
                            it.getTimestamp("createdAt") != null
                    })
                    val payments = rows.filter { it.getBoolean("settlement") == true }
                    check(payments.size == count)
                    for (payment in payments) {
                        val entry = tx.single { it.id == "settled_" + payment.id }
                        val income = payment.getString("contactName") == "QA customer"
                        check(payment.getString("direction") == (if (income) "TAKEN" else "GIVEN"))
                        check(entry.getString("type") == (if (income) "INCOME" else "EXPENSE"))
                        check(entry.getString("paymentMethod") == "CASH" && entry.getString("category") == "OTHER")
                        check(entry.getDouble("amount") == payment.getDouble("amount"))
                        check(entry.getLong("dateMillis") == payment.getLong("dateMillis"))
                        check(entry.getTimestamp("createdAt") == payment.getTimestamp("createdAt"))
                        check(entry.getTimestamp("updatedAt") == payment.getTimestamp("updatedAt"))
                    }
                    // Read both halves independently of local cache in a server transaction.
                    val totals = db.runTransaction { transaction ->
                        payments.map { doc ->
                            val payment = transaction.get(doc.reference)
                            val entry = transaction.get(cash.document("settled_" + doc.id))
                            check(entry.exists() && payment.exists())
                            check(entry.getString("scope") == book.name && payment.getString("scope") == book.name)
                            val amount = checkNotNull(payment.getDouble("amount"))
                            check(amount == doc.getDouble("amount") && entry.getDouble("amount") == amount)
                            check(entry.getString("paymentMethod") == "CASH")
                            if (entry.getString("type") == "INCOME") amount else -amount
                        }
                    }.await()
                    check(totals.sum() == balance)
                    val ui = state {
                        it.activeScope == book && it.scopedLedgerEntries.size == rows.size &&
                            it.dashboardNetBalance == balance && it.scopedTransactions.size == count &&
                            it.totalReceivable == due && it.totalPayable == owed &&
                            it.walletBalances.single { w -> w.method == PaymentMethod.CASH }.netBalance == balance
                    }
                    check(ui.scopedTransactions.map { it.id }.toSet() == tx.map { it.id }.toSet())
                    report("PASS $book $stage serverCashRows=$count receivable=$due payable=$owed cash=$balance net=${ui.dashboardNetBalance}")
                    return rows.map { checkNotNull(it.toObject(LedgerEntryDoc::class.java)) }
                }
                suspend fun settle(name: String, amount: Double) {
                    val contact = state { it.contacts.any { c -> c.contactName == name } }
                        .contacts.single { it.contactName == name }
                    val saved = CompletableDeferred<Unit>()
                    withContext(Dispatchers.Main) { model.settleContact(contact, amount, "QA") { saved.complete(Unit) } }
                    withTimeout(20_000) {
                        while (!saved.isCompleted) {
                            check(model.errorBanner.value == null)
                            delay(100)
                        }
                    }
                }
                stage = "business-dues"
                val customer = LedgerEntryDoc(userId = uid, contactName = "QA customer", amount = 500.0,
                    direction = "GIVEN", dateMillis = System.currentTimeMillis(), scope = BUSINESS.name)
                val supplier = customer.copy(contactName = "QA supplier", amount = 150.0, direction = "TAKEN")
                for (item in listOf(customer, supplier)) repo.saveLedgerEntry(uid, item, null, false).getOrThrow()
                verify(0, 500.0, 150.0, 0.0)
                stage = "partial-collection"
                settle(customer.contactName, 200.0)
                val partial = verify(1, 300.0, 150.0, 200.0).single { it.settlement }
                stage = "full-supplier-payment"
                settle(supplier.contactName, 150.0)
                verify(2, 300.0, 0.0, 50.0)
                stage = "edit-collection"
                val edited = partial.copy(amount = 250.5)
                repo.saveLedgerEntry(uid, edited, partial, true).getOrThrow()
                verify(2, 249.5, 0.0, 100.5)
                stage = "delete-collection"
                repo.deleteLedgerEntries(uid, listOf(edited)).getOrThrow()
                verify(1, 500.0, 0.0, -150.0)
                check(!ledger.document(edited.id).get(Source.SERVER).await().exists())
                check(!cash.document("settled_" + edited.id).get(Source.SERVER).await().exists())
                stage = "personal-isolation"
                model.setAccountScope(PERSONAL)
                state { it.activeScope == PERSONAL && it.scopedTransactions.isEmpty() && it.scopedLedgerEntries.isEmpty() }
                report("PASS personal book empty")
                stage = "personal-dues"
                for (item in listOf(customer, supplier)) {
                    repo.saveLedgerEntry(uid, item.copy(scope = PERSONAL.name), null, false).getOrThrow()
                }
                verify(0, 500.0, 150.0, 0.0, PERSONAL)
                stage = "partial-collection"
                settle(customer.contactName, 100.25)
                val personalReceipt = verify(1, 399.75, 150.0, 100.25, PERSONAL).single { it.settlement }
                stage = "full-payment"
                settle(supplier.contactName, 150.0)
                verify(2, 399.75, 0.0, -49.75, PERSONAL)
                stage = "cross-book-check"
                model.setAccountScope(BUSINESS)
                verify(1, 500.0, 0.0, -150.0)
                model.setAccountScope(PERSONAL)
                verify(2, 399.75, 0.0, -49.75, PERSONAL)
                stage = "edit-collection"
                val updated = personalReceipt.copy(amount = 150.0)
                repo.saveLedgerEntry(uid, updated, personalReceipt, true).getOrThrow()
                verify(2, 350.0, 0.0, 0.0, PERSONAL)
                stage = "delete-collection"
                repo.deleteLedgerEntries(uid, listOf(updated)).getOrThrow()
                verify(1, 500.0, 0.0, -150.0, PERSONAL)
            }
        } finally {
            vm?.viewModelScope?.cancel()
            try {
                if (ownsData) {
                    withTimeout(45_000) {
                        repo.deleteAccountDataAndProfile(uid).getOrThrow()
                        check(!profile.get(Source.SERVER).await().exists())
                        check(ledger.get(Source.SERVER).await().isEmpty && cash.get(Source.SERVER).await().isEmpty)
                    }
                    report("PASS server cleanup verified")
                }
            } catch (e: Throwable) {
                report("FAIL server cleanup ${code(e)}")
                throw e
            } finally {
                try {
                    check(auth.currentUser?.uid == uid)
                    user.delete().await()
                    check(auth.currentUser == null)
                    report("PASS test identity deleted")
                } catch (e: Throwable) {
                    report("FAIL identity cleanup ${code(e)}")
                    throw e
                }
            }
        }
    }
}
