package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.example.ui.components.tapMotion
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.i18n.AppStrings
import com.example.i18n.formatCompactDate
import com.example.i18n.formatMoney
import com.example.i18n.localizeDigits
import com.example.model.PaymentMethod
import com.example.model.TransactionCategory
import com.example.model.TransactionDoc
import com.example.model.TransactionType
import com.example.ui.DateRangePreset
import com.example.ui.FinanceDashboardUiModel
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.TransactionRowCard
import com.example.ui.theme.LocalLedgerColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionsScreen(
    model: FinanceDashboardUiModel,
    strings: AppStrings,
    onSearchChange: (String) -> Unit,
    onTypeFilterChange: (TransactionType?) -> Unit,
    onCategoryFilterChange: (TransactionCategory?) -> Unit,
    onPaymentFilterChange: (PaymentMethod?) -> Unit,
    onDatePresetChange: (DateRangePreset) -> Unit,
    onCustomDateRangeSelected: (Long, Long) -> Unit,
    onClearFilters: () -> Unit,
    onEditTransaction: (TransactionDoc) -> Unit,
    modifier: Modifier = Modifier,
    searchQuery: String = model.filters.searchQuery
) {
    val extended = LocalLedgerColors.current
    val filters = model.filters
    var showDateRangeDialog by remember { mutableStateOf(false) }
    var showMoreFilters by remember { mutableStateOf(false) }

    val hasActiveFilter = searchQuery.isNotBlank() ||
        filters.typeFilter != null ||
        filters.categoryFilter != null ||
        filters.paymentFilter != null ||
        filters.dateRangePreset != DateRangePreset.THIS_MONTH

    if (showDateRangeDialog) {
        val pickerState = rememberDateRangePickerState(
            initialSelectedStartDateMillis = filters.customStartMillis,
            initialSelectedEndDateMillis = filters.customEndMillis
        )
        DatePickerDialog(
            onDismissRequest = { showDateRangeDialog = false },
            confirmButton = {
                TextButton(
                    modifier = Modifier.tapMotion(pickerState.selectedStartDateMillis != null),
                    onClick = {
                        val start = pickerState.selectedStartDateMillis
                        val end = pickerState.selectedEndDateMillis ?: start
                        if (start != null && end != null) {
                            onCustomDateRangeSelected(start, end)
                        }
                        showDateRangeDialog = false
                    },
                    enabled = pickerState.selectedStartDateMillis != null
                ) {
                    Text(strings.apply)
                }
            },
            dismissButton = {
                TextButton(modifier = Modifier.tapMotion(), onClick = { showDateRangeDialog = false }) {
                    Text(strings.cancel)
                }
            }
        ) {
            DateRangePicker(
                state = pickerState,
                title = {
                    Text(
                        text = strings.selectCustomDates,
                        modifier = Modifier.padding(start = 24.dp, top = 16.dp)
                    )
                },
                modifier = Modifier.height(460.dp)
            )
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = onSearchChange,
                        placeholder = {
                            Text(
                                text = strings.searchTransactionsPlaceholder,
                                maxLines = 1
                            )
                        },
                        leadingIcon = {
                            Icon(Icons.Outlined.Search, contentDescription = strings.searchTransactionsPlaceholder)
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(modifier = Modifier.tapMotion(), onClick = { onSearchChange("") }) {
                                    Icon(Icons.Outlined.Close, contentDescription = strings.clearFilters)
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surface
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("transactions_search_input")
                    )

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (showMoreFilters || filters.categoryFilter != null || filters.paymentFilter != null) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surface
                        },
                        border = BorderStroke(1.dp, extended.cardBorder),
                        onClick = { showMoreFilters = !showMoreFilters },
                        modifier = Modifier.tapMotion().testTag("toggle_more_filters_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.FilterList,
                            contentDescription = strings.categoryLabel,
                            tint = if (showMoreFilters || filters.categoryFilter != null || filters.paymentFilter != null) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }

                // Type & Date Range quick row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        modifier = Modifier.tapMotion(),
                        selected = filters.typeFilter == null,
                        onClick = { onTypeFilterChange(null) },
                        label = { Text(strings.all) }
                    )
                    FilterChip(
                        modifier = Modifier.tapMotion(),
                        selected = filters.typeFilter == TransactionType.INCOME,
                        onClick = {
                            onTypeFilterChange(
                                if (filters.typeFilter == TransactionType.INCOME) null else TransactionType.INCOME
                            )
                        },
                        label = { Text(strings.incomeShort) }
                    )
                    FilterChip(
                        modifier = Modifier.tapMotion(),
                        selected = filters.typeFilter == TransactionType.EXPENSE,
                        onClick = {
                            onTypeFilterChange(
                                if (filters.typeFilter == TransactionType.EXPENSE) null else TransactionType.EXPENSE
                            )
                        },
                        label = { Text(strings.expenseShort) }
                    )

                    Spacer(Modifier.width(4.dp))

                    DatePresetChip(
                        label = strings.thisMonth,
                        selected = filters.dateRangePreset == DateRangePreset.THIS_MONTH,
                        onClick = { onDatePresetChange(DateRangePreset.THIS_MONTH) }
                    )
                    DatePresetChip(
                        label = strings.lastMonth,
                        selected = filters.dateRangePreset == DateRangePreset.LAST_MONTH,
                        onClick = { onDatePresetChange(DateRangePreset.LAST_MONTH) }
                    )
                    DatePresetChip(
                        label = strings.last7Days,
                        selected = filters.dateRangePreset == DateRangePreset.LAST_7_DAYS,
                        onClick = { onDatePresetChange(DateRangePreset.LAST_7_DAYS) }
                    )
                    DatePresetChip(
                        label = strings.allTime,
                        selected = filters.dateRangePreset == DateRangePreset.ALL_TIME,
                        onClick = { onDatePresetChange(DateRangePreset.ALL_TIME) }
                    )
                    FilterChip(
                        modifier = Modifier.tapMotion(),
                        selected = filters.dateRangePreset == DateRangePreset.CUSTOM,
                        onClick = { showDateRangeDialog = true },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.CalendarMonth,
                                contentDescription = strings.customRange,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = {
                            val label = if (
                                filters.dateRangePreset == DateRangePreset.CUSTOM &&
                                filters.customStartMillis != null &&
                                filters.customEndMillis != null
                            ) {
                                "${formatCompactDate(filters.customStartMillis, model.language)} - ${formatCompactDate(filters.customEndMillis, model.language)}"
                            } else {
                                strings.customRange
                            }
                            Text(label)
                        }
                    )
                }

                if (showMoreFilters) {
                    // Payment method filter row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${strings.paymentMethodLabel}:",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        PaymentMethod.entries.forEach { method ->
                            FilterChip(
                                modifier = Modifier.tapMotion(),
                                selected = filters.paymentFilter == method,
                                onClick = {
                                    onPaymentFilterChange(
                                        if (filters.paymentFilter == method) null else method
                                    )
                                },
                                label = { Text(strings.paymentLabel(method)) }
                            )
                        }
                    }

                    // Category filter row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${strings.categoryLabel}:",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        val categories = remember(model.activeScope, model.scopedTransactions) {
                            buildSet {
                                TransactionType.entries.forEach { addAll(TransactionCategory.forType(it, model.activeScope)) }
                                model.scopedTransactions.forEach { add(it.parsedCategory()) }
                            }
                        }
                        categories.forEach { cat ->
                            FilterChip(
                                modifier = Modifier.tapMotion(),
                                selected = filters.categoryFilter == cat,
                                onClick = {
                                    onCategoryFilterChange(
                                        if (filters.categoryFilter == cat) null else cat
                                    )
                                },
                                label = { Text(strings.categoryLabel(cat)) }
                            )
                        }
                    }
                }

                // Summary strip
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, extended.cardBorder)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${localizeDigits(model.filteredTransactions.size.toString(), model.language)} ${strings.entriesCountSuffix}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "+${formatMoney(model.filteredIncome, model.currency, language = model.language)}",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = extended.income
                            )
                            Text(
                                text = "-${formatMoney(model.filteredExpense, model.currency, language = model.language)}",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = extended.expense
                            )
                            if (hasActiveFilter) {
                                TextButton(
                                    onClick = onClearFilters,
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                    modifier = Modifier.tapMotion().testTag("clear_filters_button")
                                ) {
                                    Text(strings.clearFilters)
                                }
                            }
                        }
                    }
                }
            }
        }

        if (model.filteredTransactions.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Outlined.ReceiptLong,
                    title = strings.noTransactionsYet,
                    subtitle = strings.noTransactionsHint
                )
            }
        } else {
            item {
                Text(
                    text = strings.tapToEditHint,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
            items(
                count = model.filteredTransactions.size,
                key = { idx -> model.filteredTransactions[idx].id }
            ) { idx ->
                val tx = model.filteredTransactions[idx]
                TransactionRowCard(
                    transaction = tx,
                    strings = strings,
                    language = model.language,
                    currency = model.currency,
                    onClick = { onEditTransaction(tx) }
                )
            }
        }

        item {
            Spacer(Modifier.height(84.dp))
        }
    }
}

@Composable
private fun DatePresetChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    FilterChip(
        modifier = Modifier.tapMotion(),
        selected = selected,
        onClick = onClick,
        label = { Text(label) }
    )
}
