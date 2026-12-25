package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.BackupCodec
import com.example.data.BackupPayload
import com.example.data.FinanceRepository
import com.example.i18n.endOfDayMillis
import com.example.i18n.formatShortMonth
import com.example.i18n.monthBoundsMillis
import com.example.i18n.startOfDayMillis
import com.example.i18n.yearBoundsMillis
import com.example.model.AccountScope
import com.example.model.AppCurrency
import com.example.model.AppLanguage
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
import com.google.firebase.firestore.FirebaseFirestoreException
import java.util.Calendar
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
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
    val dashboardIncome: Double,
    val dashboardExpense: Double,
    val dashboardNetBalance: Double,
    val todayIncome: Double,
    val todayExpense: Double,
    val todayCount: Int,
    val savingsGoalSaved: Double,
    val categoryBreakdown: List<CategoryBreakdown>,
    val recentTransactions: List<TransactionDoc>,
    val filteredTransactions: List<TransactionDoc>,
    val filteredIncome: Double,
    val filteredExpense: Double,
    val allTransactionsCount: Int,
    val allLedgerEntriesCount: Int,
    val allTransactions: List<TransactionDoc>,
    val scopedTransactions: List<TransactionDoc>,
    val allLedgerEntries: List<LedgerEntryDoc>,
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
    DATA_CLEARED,
    SYNC_SUCCESS,
    BACKUP_EXPORTED,
    BACKUP_RESTORED,
    PNG_EXPORTED
}

class FinanceViewModel(
    private val repository: FinanceRepository,
    private val currentUserId: String,
    private val displayName: String,
    initialScope: AccountScope = AccountScope.PERSONAL
) : ViewModel() {

    private val filterPrefs = MutableStateFlow(FilterPreferences(activeScope = initialScope))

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

        val language = prefs.optimisticLanguage ?: AppLanguage.fromRaw(profile?.language)
        val currency = prefs.optimisticCurrency ?: AppCurrency.fromRaw(profile?.currency)

        // Personal/Business separation (legacy entries without scope default to PERSONAL)
        val transactions = allTransactions.filter { it.parsedScope() == prefs.activeScope }
        val ledgerEntries = allLedgerEntries.filter { it.parsedScope() == prefs.activeScope }

        val nowCal = Calendar.getInstance()
        val todayStart = startOfDayMillis(nowCal.timeInMillis)
        val todayEnd = endOfDayMillis(nowCal.timeInMillis)

        val monthCal = Calendar.getInstance().apply {
            add(Calendar.MONTH, prefs.dashboardMonthOffset)
        }
        val selYear = if (prefs.dashboardPeriodMode == DashboardPeriodMode.YEARLY) {
            nowCal.get(Calendar.YEAR) + prefs.dashboardYearOffset
        } else {
            monthCal.get(Calendar.YEAR)
        }
        val selMonth = monthCal.get(Calendar.MONTH)
        val (monthStart, monthEnd) = monthBoundsMillis(monthCal.get(Calendar.YEAR), selMonth)
        val (yearStart, yearEnd) = yearBoundsMillis(selYear)

        // Decimal-safe single-pass aggregation via BigDecimal Accumulators
        val dashboardIncomeAcc = MoneyMath.Accumulator()
        val dashboardExpenseAcc = MoneyMath.Accumulator()
        val todayIncomeAcc = MoneyMath.Accumulator()
        val todayExpenseAcc = MoneyMath.Accumulator()
        var todayCount = 0
        val savingsNetAcc = MoneyMath.Accumulator()
        val savingsExpAcc = MoneyMath.Accumulator()

        val expenseByCategory = mutableMapOf<TransactionCategory, MoneyMath.Accumulator>()
        val monthlyIncomeAcc = mutableMapOf<Int, MoneyMath.Accumulator>()
        val monthlyExpenseAcc = mutableMapOf<Int, MoneyMath.Accumulator>()
        val walletIncomeAcc = PaymentMethod.entries.associateWith { MoneyMath.Accumulator() }
        val walletExpenseAcc = PaymentMethod.entries.associateWith { MoneyMath.Accumulator() }
        val dashboardTransactions = mutableListOf<TransactionDoc>()
        val transactionCalendar = Calendar.getInstance()

        for (transaction in transactions) {
            val type = transaction.parsedType()
            val category = transaction.parsedCategory()
            val paymentMethod = transaction.parsedPaymentMethod()
            val isIncome = type == TransactionType.INCOME
            val amount = transaction.amount

            transactionCalendar.timeInMillis = transaction.dateMillis
            val monthKey = transactionCalendar.get(Calendar.YEAR) * 12 +
                transactionCalendar.get(Calendar.MONTH)

            if (isIncome) {
                monthlyIncomeAcc.getOrPut(monthKey) { MoneyMath.Accumulator() }.add(amount)
                walletIncomeAcc.getValue(paymentMethod).add(amount)
            } else {
                monthlyExpenseAcc.getOrPut(monthKey) { MoneyMath.Accumulator() }.add(amount)
                walletExpenseAcc.getValue(paymentMethod).add(amount)
            }

            if (transaction.dateMillis in todayStart..todayEnd) {
                todayCount++
                if (isIncome) todayIncomeAcc.add(amount) else todayExpenseAcc.add(amount)
            }

            if (category == TransactionCategory.SAVINGS) {
                if (isIncome) savingsNetAcc.add(amount) else savingsExpAcc.add(amount)
            }

            val inPeriod = when (prefs.dashboardPeriodMode) {
                DashboardPeriodMode.ALL_TIME -> true
                DashboardPeriodMode.YEARLY -> transaction.dateMillis in yearStart..yearEnd
                DashboardPeriodMode.MONTHLY -> transaction.dateMillis in monthStart..monthEnd
            }

            if (inPeriod) {
                dashboardTransactions.add(transaction)
                if (isIncome) {
                    dashboardIncomeAcc.add(amount)
                } else {
                    dashboardExpenseAcc.add(amount)
                    expenseByCategory.getOrPut(category) { MoneyMath.Accumulator() }.add(amount)
                }
            }
        }

        val dashboardIncome = dashboardIncomeAcc.value()
        val dashboardExpense = dashboardExpenseAcc.value()
        val dashboardNetBalance = MoneyMath.subtract(dashboardIncome, dashboardExpense)

        val categoryBreakdown = if (MoneyMath.isPositive(dashboardExpense)) {
            expenseByCategory.entries
                .map { (category, acc) -> category to acc.value() }
                .sortedByDescending { it.second }
                .map { (category, amount) ->
                    CategoryBreakdown(
                        category = category,
                        amount = amount,
                        percentage = MoneyMath.ratio(amount, dashboardExpense)
                    )
                }
        } else {
            emptyList()
        }
        val recentTransactions = dashboardTransactions.take(5)

        val filteredTransactions = applyTransactionFilters(transactions, prefs)
        val filteredIncomeAcc = MoneyMath.Accumulator()
        val filteredExpenseAcc = MoneyMath.Accumulator()
        filteredTransactions.forEach { transaction ->
            if (transaction.parsedType() == TransactionType.INCOME) {
                filteredIncomeAcc.add(transaction.amount)
            } else {
                filteredExpenseAcc.add(transaction.amount)
            }
        }

        val allContacts = buildContactSummaries(ledgerEntries)
        val receivableAcc = MoneyMath.Accumulator()
        val payableAcc = MoneyMath.Accumulator()
        allContacts.forEach { c ->
            when {
                MoneyMath.isPositive(c.netBalance) -> receivableAcc.add(c.netBalance)
                MoneyMath.isNegative(c.netBalance) -> payableAcc.add(MoneyMath.absValue(c.netBalance))
            }
        }
        val totalReceivable = receivableAcc.value()
        val totalPayable = payableAcc.value()
        val netDueBalance = MoneyMath.subtract(totalReceivable, totalPayable)

        val ledgerQuery = prefs.ledgerSearchQuery.trim()
        val filteredContacts = allContacts.filter { contact ->
            val matchesQuery = ledgerQuery.isBlank() ||
                contact.contactName.contains(ledgerQuery, ignoreCase = true) ||
                contact.contactPhone.contains(ledgerQuery, ignoreCase = true)
            val matchesFilter = when (prefs.ledgerFilter) {
                LedgerFilterOption.ALL -> true
                LedgerFilterOption.RECEIVABLE -> MoneyMath.isPositive(contact.netBalance)
                LedgerFilterOption.PAYABLE -> MoneyMath.isNegative(contact.netBalance)
                LedgerFilterOption.SETTLED -> MoneyMath.isZero(contact.netBalance)
            }
            matchesQuery && matchesFilter
        }

        val selectedMonthKey = monthCal.get(Calendar.YEAR) * 12 + selMonth
        val selectedMonthExpense = monthlyExpenseAcc[selectedMonthKey]?.value() ?: 0.0
        val prevCal = (monthCal.clone() as Calendar).apply { add(Calendar.MONTH, -1) }
        val previousMonthKey = prevCal.get(Calendar.YEAR) * 12 + prevCal.get(Calendar.MONTH)
        val previousMonthExpense = monthlyExpenseAcc[previousMonthKey]?.value() ?: 0.0

        val expenseChangePercent = MoneyMath.percentChange(selectedMonthExpense, previousMonthExpense)

        val savingsRatePercent = if (MoneyMath.isPositive(dashboardIncome)) {
            ((dashboardNetBalance / dashboardIncome) * 100.0).toInt().coerceIn(-999, 100)
        } else {
            null
        }

        val isCurrentCalendarMonth = monthCal.get(Calendar.YEAR) == nowCal.get(Calendar.YEAR) &&
            selMonth == nowCal.get(Calendar.MONTH)
        val totalDaysInSelectedMonth = monthCal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val elapsedDays = if (isCurrentCalendarMonth) {
            nowCal.get(Calendar.DAY_OF_MONTH).coerceAtLeast(1)
        } else {
            totalDaysInSelectedMonth.coerceAtLeast(1)
        }
        val daysRemainingInMonth = if (isCurrentCalendarMonth) {
            (totalDaysInSelectedMonth - nowCal.get(Calendar.DAY_OF_MONTH)).coerceAtLeast(0)
        } else {
            0
        }
        val dailyAverageExpense = MoneyMath.divideSafe(selectedMonthExpense, elapsedDays)

        val monthlyTrends = (5 downTo 0).map { offset ->
            val pointCal = (monthCal.clone() as Calendar).apply { add(Calendar.MONTH, -offset) }
            val pYear = pointCal.get(Calendar.YEAR)
            val pMonth = pointCal.get(Calendar.MONTH)
            val key = pYear * 12 + pMonth
            MonthlyTrendPoint(
                year = pYear,
                monthZeroBased = pMonth,
                shortLabel = formatShortMonth(pYear, pMonth, language),
                income = monthlyIncomeAcc[key]?.value() ?: 0.0,
                expense = monthlyExpenseAcc[key]?.value() ?: 0.0,
                isSelected = offset == 0
            )
        }

        val walletBalances = PaymentMethod.entries.map { method ->
            val inc = walletIncomeAcc.getValue(method).value()
            val exp = walletExpenseAcc.getValue(method).value()
            WalletBalanceSummary(
                method = method,
                income = inc,
                expense = exp,
                netBalance = MoneyMath.subtract(inc, exp)
            )
        }

        // Savings goal tracks net SAVINGS transactions; falls back to positive total savings deposits
        val savingsGoalSaved = MoneyMath.add(savingsNetAcc.value(), savingsExpAcc.value())

        UiState.Success(
            FinanceDashboardUiModel(
                language = language,
                currency = currency,
                activeScope = prefs.activeScope,
                selectedYear = selYear,
                selectedMonthZeroBased = selMonth,
                dashboardPeriodMode = prefs.dashboardPeriodMode,
                isDashboardAllTime = prefs.dashboardPeriodMode == DashboardPeriodMode.ALL_TIME,
                dashboardIncome = dashboardIncome,
                dashboardExpense = dashboardExpense,
                dashboardNetBalance = dashboardNetBalance,
                todayIncome = todayIncomeAcc.value(),
                todayExpense = todayExpenseAcc.value(),
                todayCount = todayCount,
                savingsGoalSaved = savingsGoalSaved,
                categoryBreakdown = categoryBreakdown,
                recentTransactions = recentTransactions,
                filteredTransactions = filteredTransactions,
                filteredIncome = filteredIncomeAcc.value(),
                filteredExpense = filteredExpenseAcc.value(),
                allTransactionsCount = allTransactions.size,
                allLedgerEntriesCount = allLedgerEntries.size,
                allTransactions = allTransactions,
                scopedTransactions = transactions,
                allLedgerEntries = allLedgerEntries,
                filters = prefs,
                contacts = allContacts,
                filteredContacts = filteredContacts,
                totalReceivable = totalReceivable,
                totalPayable = totalPayable,
                netDueBalance = netDueBalance,
                monthlyTrends = monthlyTrends,
                selectedMonthExpense = selectedMonthExpense,
                previousMonthExpense = previousMonthExpense,
                expenseChangePercent = expenseChangePercent,
                savingsRatePercent = savingsRatePercent,
                dailyAverageExpense = dailyAverageExpense,
                daysRemainingInMonth = daysRemainingInMonth,
                walletBalances = walletBalances
            )
        )
    }.stateIn(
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
                val givenAcc = MoneyMath.Accumulator()
                val takenAcc = MoneyMath.Accumulator()
                sorted.forEach { entry ->
                    if (entry.parsedDirection() == LedgerDirection.GIVEN) {
                        givenAcc.add(entry.amount)
                    } else {
                        takenAcc.add(entry.amount)
                    }
                }
                val given = givenAcc.value()
                val taken = takenAcc.value()
                ContactLedgerSummary(
                    key = key,
                    contactName = latest.contactName,
                    contactPhone = phone,
                    totalGiven = given,
                    totalTaken = taken,
                    netBalance = MoneyMath.subtract(given, taken),
                    lastDateMillis = latest.dateMillis,
                    entries = sorted
                )
            }
            .sortedWith(
                compareByDescending<ContactLedgerSummary> { !MoneyMath.isZero(it.netBalance) }
                    .thenByDescending { it.lastDateMillis }
            )
    }

    fun setAccountScope(scope: AccountScope) {
        filterPrefs.update {
            it.copy(
                activeScope = scope,
                categoryFilter = null
            )
        }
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
        scope: AccountScope = filterPrefs.value.activeScope,
        onComplete: () -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = if (existingId.isNullOrBlank()) {
                repository.addTransaction(currentUserId, type, amount, category, paymentMethod, note, dateMillis, scope)
            } else {
                repository.updateTransaction(currentUserId, existingId, type, amount, category, paymentMethod, note, dateMillis, scope)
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
        scope: AccountScope = filterPrefs.value.activeScope,
        onComplete: () -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = if (existingId.isNullOrBlank()) {
                repository.addLedgerEntry(
                    currentUserId, contactName, contactPhone, direction, settlement, amount, note, dateMillis, scope
                )
            } else {
                repository.updateLedgerEntry(
                    currentUserId, existingId, contactName, contactPhone, direction, settlement, amount, note, dateMillis, scope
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
        if (MoneyMath.isZero(contact.netBalance) || !MoneyMath.isPositive(amount)) return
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
            scope = filterPrefs.value.activeScope,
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
            language = model.language,
            currency = model.currency,
            transactions = model.allTransactions,
            ledgerEntries = model.allLedgerEntries
        )
    }

    fun notifyBackupExported() {
        _feedback.value = StatusFeedback.BACKUP_EXPORTED
    }

    fun notifyPngExported() {
        _feedback.value = StatusFeedback.PNG_EXPORTED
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
