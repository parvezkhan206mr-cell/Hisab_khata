package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.BackupCodec
import com.example.data.BackupPayload
import com.example.data.FinanceRepository
import com.example.model.AccountScope
import com.example.model.AppCurrency
import com.example.model.AppLanguage
import com.example.model.BusinessTotals
import com.example.model.CategoryBreakdown
import com.example.model.ContactLedgerSummary
import com.example.model.LedgerDirection
import com.example.model.LedgerEntryDoc
import com.example.model.MoneyMath
import com.example.model.MonthlyTrendPoint
import com.example.model.PaymentMethod
import com.example.model.TransactionCategory
import com.example.model.TransactionDoc
import com.example.model.TransactionType
import com.example.model.UiState
import com.example.model.UserProfileDoc
import com.example.model.WalletBalanceSummary
import com.example.model.settlementEntryId
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class DateRangePreset {
    THIS_MONTH,
    LAST_MONTH,
    LAST_7_DAYS,
    ALL_TIME,
    CUSTOM
}

enum class DashboardPeriodMode {
    MONTHLY,
    YEARLY,
    ALL_TIME
}

enum class LedgerFilterOption {
    ALL,
    RECEIVABLE,
    PAYABLE,
    SETTLED
}

data class FilterPreferences(
    val dashboardMonthOffset: Int = 0,
    val dashboardYearOffset: Int = 0,
    val dashboardPeriodMode: DashboardPeriodMode = DashboardPeriodMode.MONTHLY,
    val activeScope: AccountScope = AccountScope.PERSONAL,
    val searchQuery: String = "",
    val typeFilter: TransactionType? = null,
    val categoryFilter: TransactionCategory? = null,
    val paymentFilter: PaymentMethod? = null,
    val dateRangePreset: DateRangePreset = DateRangePreset.THIS_MONTH,
    val customStartMillis: Long? = null,
    val customEndMillis: Long? = null,
    val ledgerSearchQuery: String = "",
    val ledgerFilter: LedgerFilterOption = LedgerFilterOption.ALL,
    val optimisticLanguage: AppLanguage? = null,
    val optimisticCurrency: AppCurrency? = null
)

data class FinanceDashboardUiModel(
    val language: AppLanguage,
    val currency: AppCurrency,
    val activeScope: AccountScope,
    val selectedYear: Int,
    val selectedMonthZeroBased: Int,
    val dashboardPeriodMode: DashboardPeriodMode,
    val isDashboardAllTime: Boolean,
    val businessTotals: BusinessTotals?,
    val dashboardIncome: Double,
    val dashboardExpense: Double,
    val dashboardNetBalance: Double,
    val periodNetCashFlow: Double,
    val todayIncome: Double,
    val todayExpense: Double,
    val todayCount: Int,
    val savingsGoalSaved: Double,
    val categoryBreakdown: List<CategoryBreakdown>,
    val recentTransactions: List<TransactionDoc>,
    val filteredTransactions: List<TransactionDoc>,
    val filteredIncome: Double,
    val filteredExpense: Double,
    val scopedTransactions: List<TransactionDoc>,
    val scopedLedgerEntries: List<LedgerEntryDoc>,
    val filters: FilterPreferences,
    val contacts: List<ContactLedgerSummary>,
    val filteredContacts: List<ContactLedgerSummary>,
    val totalReceivable: Double,
    val totalPayable: Double,
    val netDueBalance: Double,
    val monthlyTrends: List<MonthlyTrendPoint>,
    val selectedMonthExpense: Double,
    val previousMonthExpense: Double,
    val expenseChangePercent: Double?,
    val savingsRatePercent: Int?,
    val dailyAverageExpense: Double,
    val daysRemainingInMonth: Int,
    val walletBalances: List<WalletBalanceSummary>
)

enum class StatusFeedback {
    ENTRY_SAVED,
    ENTRY_DELETED,
    SETTLEMENT_SAVED,
    CASH_SETTLEMENT_SAVED,
    DATA_CLEARED,
    SYNC_SUCCESS,
    BACKUP_EXPORTED,
    BACKUP_RESTORED
}

/** Keep searches and period choices private to each book for this signed-in session. */
internal class BookFilters(initial: AccountScope) {
    val active = MutableStateFlow(FilterPreferences(activeScope = initial))
    private val saved = mutableMapOf<AccountScope, FilterPreferences>()

    fun switchTo(scope: AccountScope) {
        val previous = active.value
        if (previous.activeScope == scope) return
        saved[previous.activeScope] = previous
        val next = saved[scope] ?: FilterPreferences(activeScope = scope)
        active.value = next.copy(
            optimisticLanguage = previous.optimisticLanguage,
            optimisticCurrency = previous.optimisticCurrency
        )
    }
}

class FinanceViewModel(
    private val repository: FinanceRepository,
    private val currentUserId: String,
    private val displayName: String,
    initialScope: AccountScope = AccountScope.PERSONAL
) : ViewModel() {

    private val books = BookFilters(initialScope)
    private val filterPrefs = books.active
    // A keystroke must reach the text field before the dashboard totals finish rebuilding.
    internal val filterInputs = filterPrefs.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _lastSyncedMillis = MutableStateFlow<Long?>(null)
    val lastSyncedMillis: StateFlow<Long?> = _lastSyncedMillis.asStateFlow()

    private val _feedback = MutableStateFlow<StatusFeedback?>(null)
    val feedback: StateFlow<StatusFeedback?> = _feedback.asStateFlow()

    private val _errorBanner = MutableStateFlow<String?>(null)
    val errorBanner: StateFlow<String?> = _errorBanner.asStateFlow()

    private val retryTrigger = MutableStateFlow(0)
    private val bypassLoadingGate = MutableStateFlow(false)

    @OptIn(ExperimentalCoroutinesApi::class)
    private val profileFlow: StateFlow<UiState<UserProfileDoc?>> =
        retryTrigger.flatMapLatest {
            repository.observeUserProfile(currentUserId)
                .toUiState("profile")
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    @OptIn(ExperimentalCoroutinesApi::class)
    private val transactionsFlow: StateFlow<UiState<List<TransactionDoc>>> =
        retryTrigger.flatMapLatest {
            repository.observeTransactions(currentUserId)
                .toUiState("transactions")
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    @OptIn(ExperimentalCoroutinesApi::class)
    private val ledgerFlow: StateFlow<UiState<List<LedgerEntryDoc>>> =
        retryTrigger.flatMapLatest {
            repository.observeLedgerEntries(currentUserId)
                .toUiState("ledgerEntries")
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val uiState: StateFlow<UiState<FinanceDashboardUiModel>> = combine(
        profileFlow,
        transactionsFlow,
        ledgerFlow,
        filterPrefs,
        bypassLoadingGate
    ) { profileState, txState, ledgerState, prefs, bypass ->
        val firstError = listOf(profileState, txState, ledgerState)
            .filterIsInstance<UiState.Error>()
            .firstOrNull()
        if (firstError != null && !bypass) {
            return@combine firstError
        }
        if ((txState is UiState.Loading || ledgerState is UiState.Loading) && !bypass) {
            return@combine UiState.Loading
        }

        val profile = (profileState as? UiState.Success)?.data
        val allTransactions = (txState as? UiState.Success)?.data.orEmpty()
        val allLedgerEntries = (ledgerState as? UiState.Success)?.data.orEmpty()

        UiState.Success(DashboardCalculator.build(profile, allTransactions, allLedgerEntries, prefs))
    }.flowOn(Dispatchers.Default).conflate().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = UiState.Loading
    )

    init {
        viewModelScope.launch {
            repository.ensureUserProfile(currentUserId, displayName)
                .onFailure { err ->
                    _errorBanner.value = err.localizedMessage ?: "Failed to initialize profile"
                }
        }
    }

    private fun <T> Flow<T>.toUiState(label: String): Flow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .flowOn(Dispatchers.Default)
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing $label: ${firestoreError?.code?.name ?: "UNKNOWN"}")
                emit(UiState.Error("Failed to load $label. Please retry."))
            }

    fun setAccountScope(scope: AccountScope) = books.switchTo(scope)

    private fun activeBook(): FinanceDashboardUiModel? =
        (uiState.value as? UiState.Success)?.data?.takeIf { it.activeScope == filterPrefs.value.activeScope }

    fun toggleLanguage(current: AppLanguage) {
        val next = if (current == AppLanguage.EN) AppLanguage.BN else AppLanguage.EN
        filterPrefs.update { it.copy(optimisticLanguage = next) }
        viewModelScope.launch {
            repository.updatePreferences(currentUserId, language = next)
                .onSuccess {
                    filterPrefs.update { it.copy(optimisticLanguage = null) }
                }
                .onFailure { err ->
                    filterPrefs.update { it.copy(optimisticLanguage = null) }
                    _errorBanner.value = err.localizedMessage
                }
        }
    }

    fun setCurrency(currency: AppCurrency) {
        filterPrefs.update { it.copy(optimisticCurrency = currency) }
        viewModelScope.launch {
            repository.updatePreferences(currentUserId, currency = currency)
                .onSuccess {
                    filterPrefs.update { it.copy(optimisticCurrency = null) }
                }
                .onFailure { err ->
                    filterPrefs.update { it.copy(optimisticCurrency = null) }
                    _errorBanner.value = err.localizedMessage
                }
        }
    }

    fun shiftDashboardPeriod(delta: Int) {
        filterPrefs.update { state ->
            when (state.dashboardPeriodMode) {
                DashboardPeriodMode.YEARLY -> state.copy(
                    dashboardYearOffset = (state.dashboardYearOffset + delta).coerceAtMost(0)
                )
                DashboardPeriodMode.MONTHLY -> state.copy(
                    dashboardMonthOffset = (state.dashboardMonthOffset + delta).coerceAtMost(0)
                )
                DashboardPeriodMode.ALL_TIME -> state.copy(
                    dashboardPeriodMode = DashboardPeriodMode.MONTHLY,
                    dashboardMonthOffset = (state.dashboardMonthOffset + delta).coerceAtMost(0)
                )
            }
        }
    }

    fun setDashboardPeriodMode(mode: DashboardPeriodMode) {
        filterPrefs.update { it.copy(dashboardPeriodMode = mode) }
    }

    fun updateSearchQuery(query: String) {
        filterPrefs.update { it.copy(searchQuery = query) }
    }

    fun updateTypeFilter(type: TransactionType?) {
        filterPrefs.update { it.copy(typeFilter = type) }
    }

    fun updateCategoryFilter(category: TransactionCategory?) {
        filterPrefs.update { it.copy(categoryFilter = category) }
    }

    fun updatePaymentFilter(method: PaymentMethod?) {
        filterPrefs.update { it.copy(paymentFilter = method) }
    }

    fun updateDateRangePreset(preset: DateRangePreset) {
        filterPrefs.update { it.copy(dateRangePreset = preset) }
    }

    fun setCustomDateRange(startMillis: Long, endMillis: Long) {
        val orderedStart = minOf(startMillis, endMillis)
        val orderedEnd = maxOf(startMillis, endMillis)
        filterPrefs.update {
            it.copy(
                dateRangePreset = DateRangePreset.CUSTOM,
                customStartMillis = orderedStart,
                customEndMillis = orderedEnd
            )
        }
    }

    fun clearTransactionFilters() {
        filterPrefs.update {
            it.copy(
                searchQuery = "",
                typeFilter = null,
                categoryFilter = null,
                paymentFilter = null,
                dateRangePreset = DateRangePreset.THIS_MONTH,
                customStartMillis = null,
                customEndMillis = null
            )
        }
    }

    fun updateLedgerSearch(query: String) {
        filterPrefs.update { it.copy(ledgerSearchQuery = query) }
    }

    fun updateLedgerFilter(option: LedgerFilterOption) {
        filterPrefs.update { it.copy(ledgerFilter = option) }
    }

    fun saveTransaction(
        existingId: String?,
        type: TransactionType,
        amount: Double,
        category: TransactionCategory,
        paymentMethod: PaymentMethod,
        note: String,
        dateMillis: Long,
        scope: AccountScope,
        onComplete: () -> Unit
    ) {
        val book = activeBook() ?: return
        if (book.activeScope != scope || _isBusy.value) return
        if (!existingId.isNullOrBlank() && book.scopedTransactions.none {
                it.id == existingId && it.settlementEntryId() == null
            }) return
        viewModelScope.launch {
            _isBusy.value = true
            val result = if (existingId.isNullOrBlank()) {
                repository.addTransaction(currentUserId, type, amount, category, paymentMethod, note, dateMillis, scope)
            } else {
                repository.updateTransaction(currentUserId, existingId, type, amount, category, paymentMethod, note, dateMillis)
            }
            _isBusy.value = false
            result
                .onSuccess {
                    _feedback.value = StatusFeedback.ENTRY_SAVED
                    onComplete()
                }
                .onFailure { err ->
                    _errorBanner.value = err.localizedMessage ?: "Could not save transaction"
                }
        }
    }

    fun deleteTransaction(transactionId: String, onComplete: () -> Unit = {}) {
        if (activeBook()?.scopedTransactions?.any { it.id == transactionId && it.settlementEntryId() == null } != true) return
        viewModelScope.launch {
            _isBusy.value = true
            repository.deleteTransaction(currentUserId, transactionId)
                .onSuccess {
                    _feedback.value = StatusFeedback.ENTRY_DELETED
                    onComplete()
                }
                .onFailure { err ->
                    _errorBanner.value = err.localizedMessage ?: "Could not delete transaction"
                }
            _isBusy.value = false
        }
    }

    fun saveLedgerEntry(
        existingId: String?,
        contactName: String,
        contactPhone: String,
        direction: LedgerDirection,
        settlement: Boolean,
        amount: Double,
        note: String,
        dateMillis: Long,
        scope: AccountScope,
        onComplete: () -> Unit
    ) {
        val book = activeBook() ?: return
        if (book.activeScope != scope || _isBusy.value) return
        val previous = if (existingId == null) null else {
            book.scopedLedgerEntries.firstOrNull { it.id == existingId } ?: return
        }
        val linked = previous != null && book.scopedTransactions.any { it.settlementEntryId() == previous.id }
        val entry = LedgerEntryDoc(
            id = existingId.orEmpty(), userId = currentUserId, contactName = contactName,
            contactPhone = contactPhone, direction = direction.name, settlement = settlement,
            amount = amount, note = note, dateMillis = dateMillis, scope = scope.name
        )
        _isBusy.value = true
        viewModelScope.launch {
            val result = repository.saveLedgerEntry(currentUserId, entry, previous, linked)
            _isBusy.value = false
            result
                .onSuccess {
                    _feedback.value = when {
                        !settlement -> StatusFeedback.ENTRY_SAVED
                        linked || previous?.settlement != true ->
                            StatusFeedback.CASH_SETTLEMENT_SAVED
                        else -> StatusFeedback.SETTLEMENT_SAVED
                    }
                    onComplete()
                }
                .onFailure { err ->
                    _errorBanner.value = err.localizedMessage ?: "Could not save ledger entry"
                }
        }
    }

    fun settleContact(contact: ContactLedgerSummary, amount: Double, note: String, onComplete: () -> Unit = {}) {
        if (activeBook()?.contacts?.contains(contact) != true) return
        if (!MoneyMath.isPositive(amount) || amount > MoneyMath.absValue(contact.netBalance) || _isBusy.value) return
        val direction = if (MoneyMath.isPositive(contact.netBalance)) LedgerDirection.TAKEN else LedgerDirection.GIVEN
        saveLedgerEntry(
            existingId = null,
            contactName = contact.contactName,
            contactPhone = contact.contactPhone,
            direction = direction,
            settlement = true,
            amount = amount,
            note = note,
            dateMillis = System.currentTimeMillis(),
            scope = contact.scope,
            onComplete = onComplete
        )
    }

    fun deleteLedgerEntry(entryId: String, onComplete: () -> Unit = {}) {
        val entry = activeBook()?.scopedLedgerEntries?.firstOrNull { it.id == entryId } ?: return
        viewModelScope.launch {
            _isBusy.value = true
            repository.deleteLedgerEntries(currentUserId, listOf(entry))
                .onSuccess {
                    _feedback.value = StatusFeedback.ENTRY_DELETED
                    onComplete()
                }
                .onFailure { err ->
                    _errorBanner.value = err.localizedMessage ?: "Could not delete entry"
                }
            _isBusy.value = false
        }
    }

    fun deleteContact(contact: ContactLedgerSummary, onComplete: () -> Unit = {}) {
        if (activeBook()?.contacts?.contains(contact) != true) return
        viewModelScope.launch {
            _isBusy.value = true
            repository.deleteLedgerEntries(currentUserId, contact.entries)
                .onSuccess {
                    _feedback.value = StatusFeedback.ENTRY_DELETED
                    onComplete()
                }
                .onFailure { err ->
                    _errorBanner.value = err.localizedMessage ?: "Could not delete contact ledger"
                }
            _isBusy.value = false
        }
    }

    fun clearBook(scope: AccountScope, onComplete: () -> Unit = {}) {
        if (activeBook()?.activeScope != scope || _isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            repository.clearBook(currentUserId, scope)
                .onSuccess {
                    _feedback.value = StatusFeedback.DATA_CLEARED
                    onComplete()
                }
                .onFailure { err ->
                    _errorBanner.value = err.localizedMessage ?: "Failed to clear data"
                }
            _isBusy.value = false
        }
    }

    fun retryInitialization() {
        bypassLoadingGate.value = false
        retryTrigger.update { it + 1 }
        viewModelScope.launch {
            _errorBanner.value = null
            repository.ensureUserProfile(currentUserId, displayName)
                .onFailure { err ->
                    _errorBanner.value = err.localizedMessage ?: "Retry failed"
                }
        }
    }

    fun continueToAppWhileSyncing() {
        bypassLoadingGate.value = true
    }

    fun syncNow() {
        viewModelScope.launch {
            _isSyncing.value = true
            repository.syncNow(currentUserId)
                .onSuccess { timestamp ->
                    _lastSyncedMillis.value = timestamp
                    _feedback.value = StatusFeedback.SYNC_SUCCESS
                }
                .onFailure { err ->
                    _errorBanner.value = err.localizedMessage ?: "Cloud sync failed"
                }
            _isSyncing.value = false
        }
    }

    fun buildBackupJson(model: FinanceDashboardUiModel): String {
        return BackupCodec.encode(
            scope = model.activeScope,
            language = model.language,
            currency = model.currency,
            transactions = model.scopedTransactions,
            ledgerEntries = model.scopedLedgerEntries
        )
    }

    fun notifyBackupExported() {
        _feedback.value = StatusFeedback.BACKUP_EXPORTED
    }

    fun notifyBackupError(message: String) {
        _errorBanner.value = message
    }

    fun restoreBackup(
        scope: AccountScope,
        payload: BackupPayload,
        replaceExisting: Boolean,
        onComplete: () -> Unit = {}
    ) {
        if (activeBook()?.activeScope != scope || _isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            repository.restoreBackup(currentUserId, scope, payload, replaceExisting)
                .onSuccess {
                    _lastSyncedMillis.value = System.currentTimeMillis()
                    _feedback.value = StatusFeedback.BACKUP_RESTORED
                    onComplete()
                }
                .onFailure { err ->
                    _errorBanner.value = err.localizedMessage ?: "Failed to restore backup"
                }
            _isBusy.value = false
        }
    }

    fun clearFeedback() {
        _feedback.value = null
    }

    fun clearErrorBanner() {
        _errorBanner.value = null
    }

    private companion object {
        const val TAG = "FinanceVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
