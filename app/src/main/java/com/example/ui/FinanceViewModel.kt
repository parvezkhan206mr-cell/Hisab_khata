package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.BackupCodec
import com.example.data.BackupPayload
import com.example.data.FinanceRepository
import com.example.i18n.endOfDayMillis
import com.example.i18n.monthBoundsMillis
import com.example.i18n.startOfDayMillis
import com.example.model.AppCurrency
import com.example.model.AppLanguage
import com.example.model.CategoryBreakdown
import com.example.model.ContactLedgerSummary
import com.example.model.LedgerDirection
import com.example.model.LedgerEntryDoc
import com.example.model.PaymentMethod
import com.example.model.TransactionCategory
import com.example.model.TransactionDoc
import com.example.model.TransactionType
import com.example.model.UiState
import com.example.model.UserProfileDoc
import com.google.firebase.firestore.FirebaseFirestoreException
import java.util.Calendar
import kotlin.math.abs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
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

enum class LedgerFilterOption {
    ALL,
    RECEIVABLE,
    PAYABLE,
    SETTLED
}

data class FilterPreferences(
    val dashboardMonthOffset: Int = 0,
    val dashboardAllTime: Boolean = false,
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
    val selectedYear: Int,
    val selectedMonthZeroBased: Int,
    val isDashboardAllTime: Boolean,
    val dashboardIncome: Double,
    val dashboardExpense: Double,
    val dashboardNetBalance: Double,
    val categoryBreakdown: List<CategoryBreakdown>,
    val recentTransactions: List<TransactionDoc>,
    val filteredTransactions: List<TransactionDoc>,
    val filteredIncome: Double,
    val filteredExpense: Double,
    val allTransactionsCount: Int,
    val allLedgerEntriesCount: Int,
    val allTransactions: List<TransactionDoc>,
    val allLedgerEntries: List<LedgerEntryDoc>,
    val filters: FilterPreferences,
    val contacts: List<ContactLedgerSummary>,
    val filteredContacts: List<ContactLedgerSummary>,
    val totalReceivable: Double,
    val totalPayable: Double,
    val netDueBalance: Double
)

enum class StatusFeedback {
    ENTRY_SAVED,
    ENTRY_DELETED,
    SETTLEMENT_SAVED,
    DATA_RESET,
    DATA_CLEARED,
    SYNC_SUCCESS,
    BACKUP_EXPORTED,
    BACKUP_RESTORED
}

class FinanceViewModel(
    private val repository: FinanceRepository,
    private val currentUserId: String,
    private val displayName: String
) : ViewModel() {

    private val filterPrefs = MutableStateFlow(FilterPreferences())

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

    private val profileFlow: StateFlow<UiState<UserProfileDoc?>> =
        repository.observeUserProfile(currentUserId)
            .toUiState("profile")
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    private val transactionsFlow: StateFlow<UiState<List<TransactionDoc>>> =
        repository.observeTransactions(currentUserId)
            .toUiState("transactions")
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    private val ledgerFlow: StateFlow<UiState<List<LedgerEntryDoc>>> =
        repository.observeLedgerEntries(currentUserId)
            .toUiState("ledgerEntries")
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val uiState: StateFlow<UiState<FinanceDashboardUiModel>> = combine(
        profileFlow,
        transactionsFlow,
        ledgerFlow,
        filterPrefs
    ) { profileState, txState, ledgerState, prefs ->
        val firstError = listOf(profileState, txState, ledgerState)
            .filterIsInstance<UiState.Error>()
            .firstOrNull()
        if (firstError != null) {
            return@combine firstError
        }
        if (txState is UiState.Loading || ledgerState is UiState.Loading) {
            return@combine UiState.Loading
        }

        val profile = (profileState as? UiState.Success)?.data
        val transactions = (txState as UiState.Success).data
        val ledgerEntries = (ledgerState as UiState.Success).data

        val language = prefs.optimisticLanguage ?: AppLanguage.fromRaw(profile?.language)
        val currency = prefs.optimisticCurrency ?: AppCurrency.fromRaw(profile?.currency)

        val cal = Calendar.getInstance().apply {
            add(Calendar.MONTH, prefs.dashboardMonthOffset)
        }
        val selYear = cal.get(Calendar.YEAR)
        val selMonth = cal.get(Calendar.MONTH)
        val (monthStart, monthEnd) = monthBoundsMillis(selYear, selMonth)

        val dashboardTransactions = if (prefs.dashboardAllTime) {
            transactions
        } else {
            transactions.filter { it.dateMillis in monthStart..monthEnd }
        }

        val dashboardIncome = dashboardTransactions
            .filter { it.parsedType() == TransactionType.INCOME }
            .sumOf { it.amount }
        val dashboardExpense = dashboardTransactions
            .filter { it.parsedType() == TransactionType.EXPENSE }
            .sumOf { it.amount }
        val dashboardNetBalance = dashboardIncome - dashboardExpense

        val expenseByCategory = dashboardTransactions
            .filter { it.parsedType() == TransactionType.EXPENSE }
            .groupBy { it.parsedCategory() }
            .mapValues { (_, list) -> list.sumOf { it.amount } }
            .entries
            .sortedByDescending { it.value }

        val categoryBreakdown = if (dashboardExpense > 0.0) {
            expenseByCategory.map { (category, amount) ->
                CategoryBreakdown(
                    category = category,
                    amount = amount,
                    percentage = (amount / dashboardExpense).toFloat().coerceIn(0f, 1f)
                )
            }
        } else {
            emptyList()
        }

        val recentTransactions = dashboardTransactions.take(5)

        val filteredTransactions = applyTransactionFilters(transactions, prefs)
        val filteredIncome = filteredTransactions
            .filter { it.parsedType() == TransactionType.INCOME }
            .sumOf { it.amount }
        val filteredExpense = filteredTransactions
            .filter { it.parsedType() == TransactionType.EXPENSE }
            .sumOf { it.amount }

        val allContacts = buildContactSummaries(ledgerEntries)
        val totalReceivable = allContacts.filter { it.netBalance > 0.005 }.sumOf { it.netBalance }
        val totalPayable = allContacts.filter { it.netBalance < -0.005 }.sumOf { abs(it.netBalance) }
        val netDueBalance = totalReceivable - totalPayable

        val filteredContacts = allContacts.filter { contact ->
            val matchesQuery = prefs.ledgerSearchQuery.isBlank() ||
                contact.contactName.contains(prefs.ledgerSearchQuery.trim(), ignoreCase = true) ||
                contact.contactPhone.contains(prefs.ledgerSearchQuery.trim(), ignoreCase = true)
            val matchesFilter = when (prefs.ledgerFilter) {
                LedgerFilterOption.ALL -> true
                LedgerFilterOption.RECEIVABLE -> contact.netBalance > 0.005
                LedgerFilterOption.PAYABLE -> contact.netBalance < -0.005
                LedgerFilterOption.SETTLED -> abs(contact.netBalance) <= 0.005
            }
            matchesQuery && matchesFilter
        }

        UiState.Success(
            FinanceDashboardUiModel(
                language = language,
                currency = currency,
                selectedYear = selYear,
                selectedMonthZeroBased = selMonth,
                isDashboardAllTime = prefs.dashboardAllTime,
                dashboardIncome = dashboardIncome,
                dashboardExpense = dashboardExpense,
                dashboardNetBalance = dashboardNetBalance,
                categoryBreakdown = categoryBreakdown,
                recentTransactions = recentTransactions,
                filteredTransactions = filteredTransactions,
                filteredIncome = filteredIncome,
                filteredExpense = filteredExpense,
                allTransactionsCount = transactions.size,
                allLedgerEntriesCount = ledgerEntries.size,
                allTransactions = transactions,
                allLedgerEntries = ledgerEntries,
                filters = prefs,
                contacts = allContacts,
                filteredContacts = filteredContacts,
                totalReceivable = totalReceivable,
                totalPayable = totalPayable,
                netDueBalance = netDueBalance
            )
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = UiState.Loading
    )

    init {
        viewModelScope.launch {
            repository.ensureProfileAndSeedIfFirstLaunch(currentUserId, displayName)
                .onFailure { err ->
                    _errorBanner.value = err.localizedMessage ?: "Failed to initialize profile"
                }
        }
    }

    private fun <T> Flow<T>.toUiState(label: String): Flow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing $label", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: "Failed to load $label"))
            }

    private fun applyTransactionFilters(
        transactions: List<TransactionDoc>,
        prefs: FilterPreferences
    ): List<TransactionDoc> {
        val now = Calendar.getInstance()
        val (rangeStart, rangeEnd) = when (prefs.dateRangePreset) {
            DateRangePreset.THIS_MONTH -> monthBoundsMillis(
                now.get(Calendar.YEAR),
                now.get(Calendar.MONTH)
            )
            DateRangePreset.LAST_MONTH -> {
                val prev = (now.clone() as Calendar).apply { add(Calendar.MONTH, -1) }
                monthBoundsMillis(prev.get(Calendar.YEAR), prev.get(Calendar.MONTH))
            }
            DateRangePreset.LAST_7_DAYS -> {
                val startCal = (now.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -6) }
                startOfDayMillis(startCal.timeInMillis) to endOfDayMillis(now.timeInMillis)
            }
            DateRangePreset.ALL_TIME -> 0L to Long.MAX_VALUE
            DateRangePreset.CUSTOM -> {
                val s = prefs.customStartMillis?.let { startOfDayMillis(it) } ?: 0L
                val e = prefs.customEndMillis?.let { endOfDayMillis(it) } ?: Long.MAX_VALUE
                s to e
            }
        }

        val q = prefs.searchQuery.trim()
        return transactions.filter { tx ->
            val matchesDate = tx.dateMillis in rangeStart..rangeEnd
            val matchesType = prefs.typeFilter == null || tx.parsedType() == prefs.typeFilter
            val matchesCat = prefs.categoryFilter == null || tx.parsedCategory() == prefs.categoryFilter
            val matchesPay = prefs.paymentFilter == null || tx.parsedPaymentMethod() == prefs.paymentFilter
            val matchesSearch = q.isEmpty() ||
                tx.note.contains(q, ignoreCase = true) ||
                tx.parsedCategory().labelEn.contains(q, ignoreCase = true) ||
                tx.parsedCategory().labelBn.contains(q, ignoreCase = true) ||
                tx.parsedPaymentMethod().labelEn.contains(q, ignoreCase = true) ||
                tx.parsedPaymentMethod().labelBn.contains(q, ignoreCase = true)
            matchesDate && matchesType && matchesCat && matchesPay && matchesSearch
        }
    }

    private fun buildContactSummaries(entries: List<LedgerEntryDoc>): List<ContactLedgerSummary> {
        return entries
            .groupBy { it.contactName.trim().lowercase() }
            .mapNotNull { (key, list) ->
                if (key.isEmpty()) return@mapNotNull null
                val sorted = list.sortedByDescending { it.dateMillis }
                val latest = sorted.first()
                val phone = sorted.firstOrNull { it.contactPhone.isNotBlank() }?.contactPhone ?: ""
                val given = sorted.filter { it.parsedDirection() == LedgerDirection.GIVEN }.sumOf { it.amount }
                val taken = sorted.filter { it.parsedDirection() == LedgerDirection.TAKEN }.sumOf { it.amount }
                ContactLedgerSummary(
                    key = key,
                    contactName = latest.contactName,
                    contactPhone = phone,
                    totalGiven = given,
                    totalTaken = taken,
                    netBalance = given - taken,
                    lastDateMillis = latest.dateMillis,
                    entries = sorted
                )
            }
            .sortedWith(
                compareByDescending<ContactLedgerSummary> { abs(it.netBalance) > 0.005 }
                    .thenByDescending { it.lastDateMillis }
            )
    }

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

    fun shiftDashboardMonth(delta: Int) {
        filterPrefs.update {
            it.copy(
                dashboardAllTime = false,
                dashboardMonthOffset = (it.dashboardMonthOffset + delta).coerceAtMost(0)
            )
        }
    }

    fun toggleDashboardAllTime(allTime: Boolean) {
        filterPrefs.update { it.copy(dashboardAllTime = allTime) }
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
        onComplete: () -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = if (existingId.isNullOrBlank()) {
                repository.addTransaction(currentUserId, type, amount, category, paymentMethod, note, dateMillis)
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
        onComplete: () -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = if (existingId.isNullOrBlank()) {
                repository.addLedgerEntry(
                    currentUserId, contactName, contactPhone, direction, settlement, amount, note, dateMillis
                )
            } else {
                repository.updateLedgerEntry(
                    currentUserId, existingId, contactName, contactPhone, direction, settlement, amount, note, dateMillis
                )
            }
            _isBusy.value = false
            result
                .onSuccess {
                    _feedback.value = if (settlement) StatusFeedback.SETTLEMENT_SAVED else StatusFeedback.ENTRY_SAVED
                    onComplete()
                }
                .onFailure { err ->
                    _errorBanner.value = err.localizedMessage ?: "Could not save ledger entry"
                }
        }
    }

    fun settleContact(contact: ContactLedgerSummary, amount: Double, note: String, onComplete: () -> Unit = {}) {
        if (abs(contact.netBalance) <= 0.005 || amount <= 0.0) return
        val direction = if (contact.netBalance > 0) LedgerDirection.TAKEN else LedgerDirection.GIVEN
        saveLedgerEntry(
            existingId = null,
            contactName = contact.contactName,
            contactPhone = contact.contactPhone,
            direction = direction,
            settlement = true,
            amount = amount,
            note = note,
            dateMillis = System.currentTimeMillis(),
            onComplete = onComplete
        )
    }

    fun deleteLedgerEntry(entryId: String, onComplete: () -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.deleteLedgerEntry(currentUserId, entryId)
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
        viewModelScope.launch {
            _isBusy.value = true
            repository.deleteContactLedger(currentUserId, contact.entries.map { it.id })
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

    fun resetToSampleData(onComplete: () -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.resetToSampleData(currentUserId)
                .onSuccess {
                    _feedback.value = StatusFeedback.DATA_RESET
                    onComplete()
                }
                .onFailure { err ->
                    _errorBanner.value = err.localizedMessage ?: "Failed to reset sample data"
                }
            _isBusy.value = false
        }
    }

    fun clearAllData(onComplete: () -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.clearAllData(currentUserId)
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
        viewModelScope.launch {
            _errorBanner.value = null
            repository.ensureProfileAndSeedIfFirstLaunch(currentUserId, displayName)
                .onFailure { err ->
                    _errorBanner.value = err.localizedMessage ?: "Retry failed"
                }
        }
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
            language = model.language,
            currency = model.currency,
            transactions = model.allTransactions,
            ledgerEntries = model.allLedgerEntries
        )
    }

    fun notifyBackupExported() {
        _feedback.value = StatusFeedback.BACKUP_EXPORTED
    }

    fun notifyBackupError(message: String) {
        _errorBanner.value = message
    }

    fun restoreBackup(
        payload: BackupPayload,
        replaceExisting: Boolean,
        onComplete: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.restoreBackup(currentUserId, payload, replaceExisting)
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

    fun deleteAccountData(onComplete: () -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.deleteAccountDataAndProfile(currentUserId)
                .onSuccess {
                    onComplete()
                }
                .onFailure { err ->
                    _errorBanner.value = err.localizedMessage ?: "Failed to delete account data"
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
