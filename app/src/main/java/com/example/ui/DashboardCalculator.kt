package com.example.ui

import com.example.i18n.endOfDayMillis
import com.example.i18n.formatShortMonth
import com.example.i18n.monthBoundsMillis
import com.example.i18n.startOfDayMillis
import com.example.i18n.yearBoundsMillis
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
import com.example.model.UserProfileDoc
import com.example.model.WalletBalanceSummary
import java.util.Calendar

internal object DashboardCalculator {
    fun build(
        profile: UserProfileDoc?,
        allTransactions: List<TransactionDoc>,
        allLedgerEntries: List<LedgerEntryDoc>,
        prefs: FilterPreferences
    ): FinanceDashboardUiModel {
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
        val periodNetCashFlow = MoneyMath.subtract(dashboardIncome, dashboardExpense)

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

        val allContacts = buildContactSummaries(ledgerEntries, prefs.activeScope)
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
            ((periodNetCashFlow / dashboardIncome) * 100.0).toInt().coerceIn(-999, 100)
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

        return FinanceDashboardUiModel(
            language = language,
            currency = currency,
            activeScope = prefs.activeScope,
            selectedYear = selYear,
            selectedMonthZeroBased = selMonth,
            dashboardPeriodMode = prefs.dashboardPeriodMode,
            isDashboardAllTime = prefs.dashboardPeriodMode == DashboardPeriodMode.ALL_TIME,
            businessTotals = if (prefs.activeScope == AccountScope.BUSINESS) {
                BusinessTotals.from(dashboardTransactions)
            } else null,
            dashboardIncome = dashboardIncome,
            dashboardExpense = dashboardExpense,
            // Net Balance is the current book across all wallets and all dates. The
            // linked transaction already includes each payment exactly once.
            dashboardNetBalance = MoneyMath.sum(walletBalances.map { it.netBalance }),
            periodNetCashFlow = periodNetCashFlow,
            todayIncome = todayIncomeAcc.value(),
            todayExpense = todayExpenseAcc.value(),
            todayCount = todayCount,
            savingsGoalSaved = savingsGoalSaved,
            categoryBreakdown = categoryBreakdown,
            recentTransactions = recentTransactions,
            filteredTransactions = filteredTransactions,
            filteredIncome = filteredIncomeAcc.value(),
            filteredExpense = filteredExpenseAcc.value(),
            scopedTransactions = transactions,
            scopedLedgerEntries = ledgerEntries,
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

    private fun buildContactSummaries(entries: List<LedgerEntryDoc>, scope: AccountScope): List<ContactLedgerSummary> {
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
                    scope = scope,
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
}
