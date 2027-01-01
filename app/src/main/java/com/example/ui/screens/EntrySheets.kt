package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.example.ui.components.tapMotion
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.ui.components.AppLoading
import com.example.i18n.AppStrings
import com.example.i18n.formatMoney
import com.example.i18n.formatShortDate
import com.example.i18n.parseAmountInput
import com.example.i18n.sanitizeAmountInput
import com.example.model.AccountScope
import com.example.model.AppCurrency
import com.example.model.AppLanguage
import com.example.model.ContactLedgerSummary
import com.example.model.CashChange
import com.example.model.cashChange
import com.example.model.LedgerDirection
import com.example.model.LedgerEntryDoc
import com.example.model.MoneyMath
import com.example.model.PaymentMethod
import com.example.model.TransactionCategory
import com.example.model.TransactionDoc
import com.example.model.TransactionType
import com.example.ui.components.categoryIcon
import com.example.ui.components.paymentIcon
import com.example.ui.theme.LocalLedgerColors
import java.util.Calendar

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddEditTransactionSheet(
    existing: TransactionDoc?,
    strings: AppStrings,
    language: AppLanguage,
    currency: AppCurrency,
    isBusy: Boolean,
    initialType: TransactionType = TransactionType.EXPENSE,
    accountScope: AccountScope,
    initialCategory: TransactionCategory? = null,
    onDismiss: () -> Unit,
    onSave: (
        existingId: String?,
        type: TransactionType,
        amount: Double,
        category: TransactionCategory,
        paymentMethod: PaymentMethod,
        note: String,
        dateMillis: Long
    ) -> Unit,
    onDelete: (String) -> Unit
) {
    val extended = LocalLedgerColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var type by remember(existing, initialType) {
        mutableStateOf(existing?.parsedType() ?: initialType)
    }
    var amountText by remember(existing) {
        mutableStateOf(
            existing?.amount?.let {
                if (it % 1.0 == 0.0) it.toLong().toString() else it.toString()
            } ?: ""
        )
    }
    var category by remember(existing, initialType, accountScope, initialCategory) {
        mutableStateOf(
            existing?.parsedCategory() ?: TransactionCategory.forType(initialType, accountScope).let { allowed ->
                initialCategory?.takeIf { it in allowed } ?: allowed.first()
            }
        )
    }
    var paymentMethod by remember(existing) {
        mutableStateOf(existing?.parsedPaymentMethod() ?: PaymentMethod.CASH)
    }
    var dateMillis by remember(existing) {
        mutableLongStateOf(existing?.dateMillis ?: System.currentTimeMillis())
    }
    var note by remember(existing) {
        mutableStateOf(existing?.note ?: "")
    }
    var amountError by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = dateMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(modifier = Modifier.tapMotion(), onClick = {
                    datePickerState.selectedDateMillis?.let { dateMillis = it }
                    showDatePicker = false
                }) { Text(strings.confirm) }
            },
            dismissButton = {
                TextButton(modifier = Modifier.tapMotion(), onClick = { showDatePicker = false }) { Text(strings.cancel) }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showDeleteConfirm && existing != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text(strings.deleteConfirmTitle) },
            text = { Text(strings.deleteConfirmMessage) },
            confirmButton = {
                TextButton(
                    modifier = Modifier.tapMotion(),
                    onClick = {
                        showDeleteConfirm = false
                        onDelete(existing.id)
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = extended.expense)
                ) { Text(strings.delete) }
            },
            dismissButton = {
                TextButton(modifier = Modifier.tapMotion(), onClick = { showDeleteConfirm = false }) { Text(strings.cancel) }
            }
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.bookName(accountScope),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = if (existing == null) strings.newEntryTitle else strings.editEntryTitle,
                        style = MaterialTheme.typography.headlineSmall
                    )
                }
                if (existing != null) {
                    IconButton(
                        onClick = { showDeleteConfirm = true },
                        modifier = Modifier.tapMotion().testTag("delete_transaction_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = strings.deleteEntry,
                            tint = extended.expense
                        )
                    }
                }
            }

            // Income / Expense Segmented Toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TypeToggleButton(
                    label = strings.expenseShort,
                    selected = type == TransactionType.EXPENSE,
                    activeColor = extended.expense,
                    activeContainer = extended.expenseContainer,
                    onClick = {
                        type = TransactionType.EXPENSE
                        val allowed = TransactionCategory.forType(TransactionType.EXPENSE, accountScope)
                        if (category !in allowed) {
                            category = allowed.first()
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("type_expense_toggle")
                )
                TypeToggleButton(
                    label = strings.incomeShort,
                    selected = type == TransactionType.INCOME,
                    activeColor = extended.income,
                    activeContainer = extended.incomeContainer,
                    onClick = {
                        type = TransactionType.INCOME
                        val allowed = TransactionCategory.forType(TransactionType.INCOME, accountScope)
                        if (category !in allowed) {
                            category = allowed.first()
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("type_income_toggle")
                )
            }

            // Amount field
            OutlinedTextField(
                value = amountText,
                onValueChange = { raw ->
                    amountText = sanitizeAmountInput(raw)
                    amountError = false
                },
                label = { Text(strings.amountLabel) },
                placeholder = { Text(strings.amountPlaceholder) },
                prefix = {
                    Text(
                        text = "${currency.symbol} ",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                },
                textStyle = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                isError = amountError,
                supportingText = if (amountError) {
                    { Text(strings.invalidAmountError) }
                } else null,
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("transaction_amount_input")
            )

            // Quick amount increment chips for fast entry
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf(100, 500, 1000, 5000).forEach { step ->
                    FilterChip(
                        selected = false,
                        onClick = {
                            val current = parseAmountInput(amountText) ?: 0.0
                            val updated = MoneyMath.add(current, step.toDouble()).coerceAtMost(1_000_000_000.0)
                            amountText = if (updated % 1.0 == 0.0) {
                                updated.toLong().toString()
                            } else {
                                updated.toString()
                            }
                            amountError = false
                        },
                        label = { Text("+${currency.symbol}$step") },
                        modifier = Modifier.tapMotion().testTag("quick_amount_$step")
                    )
                }
            }

            // Category chips
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = strings.categoryLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                // A legacy category remains available when editing its original entry.
                val categories = buildSet {
                    addAll(TransactionCategory.forType(type, accountScope))
                    if (existing != null && existing.parsedType() == type) add(existing.parsedCategory())
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    categories.forEach { cat ->
                        FilterChip(
                            modifier = Modifier.tapMotion(),
                            selected = category == cat,
                            onClick = { category = cat },
                            leadingIcon = {
                                Icon(
                                    imageVector = categoryIcon(cat),
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            label = { Text(strings.categoryLabel(cat)) }
                        )
                    }
                }
            }

            // Payment method chips
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = strings.paymentMethodLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PaymentMethod.entries.forEach { method ->
                        FilterChip(
                            modifier = Modifier.tapMotion(),
                            selected = paymentMethod == method,
                            onClick = { paymentMethod = method },
                            leadingIcon = {
                                Icon(
                                    imageVector = paymentIcon(method),
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            label = { Text(strings.paymentLabel(method)) }
                        )
                    }
                }
            }

            // Date quick chips
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "${strings.dateLabel}: ${formatShortDate(dateMillis, strings, language)}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val todayMillis = remember { System.currentTimeMillis() }
                    val yesterdayMillis = remember {
                        Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }.timeInMillis
                    }
                    FilterChip(
                        modifier = Modifier.tapMotion(),
                        selected = formatShortDate(dateMillis, strings, language) == strings.today,
                        onClick = { dateMillis = todayMillis },
                        label = { Text(strings.today) }
                    )
                    FilterChip(
                        modifier = Modifier.tapMotion(),
                        selected = formatShortDate(dateMillis, strings, language) == strings.yesterday,
                        onClick = { dateMillis = yesterdayMillis },
                        label = { Text(strings.yesterday) }
                    )
                    FilterChip(
                        modifier = Modifier.tapMotion(),
                        selected = false,
                        onClick = { showDatePicker = true },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.CalendarToday,
                                contentDescription = strings.pickDate,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text(strings.pickDate) }
                    )
                }
            }

            // Note field
            OutlinedTextField(
                value = note,
                onValueChange = { if (it.length <= 300) note = it },
                label = { Text(strings.noteLabel) },
                placeholder = { Text(if (accountScope == AccountScope.BUSINESS) strings.businessNote else strings.notePlaceholder) },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("transaction_note_input")
            )

            Button(
                onClick = {
                    val parsed = parseAmountInput(amountText)
                    if (parsed == null) {
                        amountError = true
                    } else {
                        onSave(existing?.id, type, parsed, category, paymentMethod, note, dateMillis)
                    }
                },
                enabled = !isBusy,
                modifier = Modifier.tapMotion(!isBusy)
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("save_transaction_button"),
                shape = MaterialTheme.shapes.medium
            ) {
                if (isBusy) AppLoading(28.dp) else Text(
                    text = if (existing == null) strings.saveEntry else strings.updateEntry,
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddEditLedgerEntrySheet(
    currentBalance: Double?,
    existing: LedgerEntryDoc?,
    linkedCash: Boolean,
    prefillName: String,
    prefillPhone: String,
    prefillDirection: LedgerDirection,
    existingContacts: List<ContactLedgerSummary>,
    accountScope: AccountScope,
    strings: AppStrings,
    language: AppLanguage,
    currency: AppCurrency,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        existingId: String?,
        contactName: String,
        contactPhone: String,
        direction: LedgerDirection,
        settlement: Boolean,
        amount: Double,
        note: String,
        dateMillis: Long
    ) -> Unit,
    onDelete: (String) -> Unit
) {
    val extended = LocalLedgerColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var contactName by remember(existing, prefillName) {
        mutableStateOf(existing?.contactName ?: prefillName)
    }
    var contactPhone by remember(existing, prefillPhone) {
        mutableStateOf(existing?.contactPhone ?: prefillPhone)
    }
    var direction by remember(existing, prefillDirection) {
        mutableStateOf(existing?.parsedDirection() ?: prefillDirection)
    }
    var settlement by remember(existing) {
        mutableStateOf(existing?.settlement ?: false)
    }
    val business = accountScope == AccountScope.BUSINESS
    val receivableDirection = if (settlement) LedgerDirection.TAKEN else LedgerDirection.GIVEN
    val payableDirection = if (settlement) LedgerDirection.GIVEN else LedgerDirection.TAKEN
    val change = cashChange(existing?.settlement == true, settlement, linkedCash)
    fun toggleSettlement(checked: Boolean) {
        if (checked != settlement) {
            // Receivables are GIVEN and settle as TAKEN. Payables work in reverse.
            direction = if (direction == LedgerDirection.GIVEN) LedgerDirection.TAKEN else LedgerDirection.GIVEN
        }
        settlement = checked
    }
    var amountText by remember(existing) {
        mutableStateOf(
            existing?.amount?.let {
                if (it % 1.0 == 0.0) it.toLong().toString() else it.toString()
            } ?: ""
        )
    }
    var dateMillis by remember(existing) {
        mutableLongStateOf(existing?.dateMillis ?: System.currentTimeMillis())
    }
    var note by remember(existing) {
        mutableStateOf(existing?.note ?: "")
    }
    var nameError by remember { mutableStateOf(false) }
    var amountError by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = dateMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(modifier = Modifier.tapMotion(), onClick = {
                    datePickerState.selectedDateMillis?.let { dateMillis = it }
                    showDatePicker = false
                }) { Text(strings.confirm) }
            },
            dismissButton = {
                TextButton(modifier = Modifier.tapMotion(), onClick = { showDatePicker = false }) { Text(strings.cancel) }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showDeleteConfirm && existing != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text(strings.deleteConfirmTitle) },
            text = { Text(strings.deleteConfirmMessage + if (linkedCash) " " + strings.cashDelete else "") },
            confirmButton = {
                TextButton(
                    modifier = Modifier.tapMotion(),
                    onClick = {
                        showDeleteConfirm = false
                        onDelete(existing.id)
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = extended.expense)
                ) { Text(strings.delete) }
            },
            dismissButton = {
                TextButton(modifier = Modifier.tapMotion(), onClick = { showDeleteConfirm = false }) { Text(strings.cancel) }
            }
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.bookName(accountScope),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = if (existing == null) strings.newLedgerEntryTitle else strings.editLedgerEntryTitle,
                        style = MaterialTheme.typography.headlineSmall
                    )
                }
                if (existing != null) {
                    IconButton(modifier = Modifier.tapMotion(!isBusy), enabled = !isBusy, onClick = { showDeleteConfirm = true }) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = strings.deleteEntry,
                            tint = extended.expense
                        )
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.small)
                    .testTag("ledger_settlement_toggle")
                    .tapMotion().clickable { toggleSettlement(!settlement) }
            ) {
                Checkbox(modifier = Modifier.tapMotion(), checked = settlement, onCheckedChange = ::toggleSettlement)
                Text(
                    text = strings.markSettlement,
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TypeToggleButton(
                    label = when {
                        settlement -> strings.cashIn
                        !business -> strings.ledgerGivenLabel
                        else -> strings.receivableLabel
                    },
                    selected = direction == receivableDirection,
                    activeColor = extended.income,
                    activeContainer = extended.incomeContainer,
                    onClick = { direction = receivableDirection },
                    modifier = Modifier.weight(1f)
                )
                TypeToggleButton(
                    label = when {
                        settlement -> strings.cashOut
                        !business -> strings.ledgerTakenLabel
                        else -> strings.payableLabel
                    },
                    selected = direction == payableDirection,
                    activeColor = extended.expense,
                    activeContainer = extended.expenseContainer,
                    onClick = { direction = payableDirection },
                    modifier = Modifier.weight(1f)
                )
            }

            if (business || settlement || linkedCash) {
                Text(
                    text = when (change) {
                        CashChange.CREATE -> cashPreview(direction == LedgerDirection.TAKEN, amountText, currency, language, strings)
                        CashChange.UPDATE -> strings.cashUpdated
                        CashChange.REMOVE -> strings.cashUnlink
                        CashChange.NONE -> if (settlement) strings.legacySettlement else strings.businessDuesHint
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (!isBusy && currentBalance != null && change != CashChange.NONE) {
                val previous = if (linkedCash && existing != null) {
                    if (existing.parsedDirection() == LedgerDirection.TAKEN) existing.amount else -existing.amount
                } else 0.0
                val next = if (change == CashChange.REMOVE) 0.0 else parseAmountInput(amountText)?.let {
                    if (direction == LedgerDirection.TAKEN) it else -it
                }
                if (next != null) {
                    BalancePreview(currentBalance, MoneyMath.subtract(next, previous), currency, language, strings)
                }
            }

            if (existing == null && existingContacts.isNotEmpty() && prefillName.isBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    existingContacts.take(6).forEach { c ->
                        FilterChip(
                            modifier = Modifier.tapMotion(),
                            selected = contactName.equals(c.contactName, ignoreCase = true),
                            onClick = {
                                contactName = c.contactName
                                if (c.contactPhone.isNotBlank()) contactPhone = c.contactPhone
                                nameError = false
                            },
                            label = { Text(c.contactName) }
                        )
                    }
                }
            }

            OutlinedTextField(
                value = contactName,
                onValueChange = {
                    if (it.length <= 80) {
                        contactName = it
                        nameError = false
                    }
                },
                label = { Text(strings.contactNameLabel) },
                placeholder = { Text(if (accountScope == AccountScope.BUSINESS) strings.businessContactHint else strings.contactNamePlaceholder) },
                isError = nameError,
                supportingText = if (nameError) {
                    { Text(strings.contactNameRequired) }
                } else null,
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ledger_contact_name_input")
            )

            OutlinedTextField(
                value = contactPhone,
                onValueChange = { if (it.length <= 30) contactPhone = it },
                label = { Text(strings.contactPhoneLabel) },
                placeholder = { Text(strings.contactPhonePlaceholder) },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = amountText,
                onValueChange = { raw ->
                    amountText = sanitizeAmountInput(raw)
                    amountError = false
                },
                label = { Text(strings.amountLabel) },
                placeholder = { Text(strings.amountPlaceholder) },
                prefix = { Text("${currency.symbol} ", fontWeight = FontWeight.Bold) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                isError = amountError,
                supportingText = if (amountError) {
                    { Text(strings.invalidAmountError) }
                } else null,
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ledger_amount_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${strings.dateLabel}: ${formatShortDate(dateMillis, strings, language)}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TextButton(modifier = Modifier.tapMotion(), onClick = { showDatePicker = true }) {
                    Icon(Icons.Outlined.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.pickDate)
                }
            }

            OutlinedTextField(
                value = note,
                onValueChange = { if (it.length <= 300) note = it },
                label = { Text(strings.noteLabel) },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                onClick = {
                    val trimmedName = contactName.trim()
                    val parsed = parseAmountInput(amountText)
                    if (trimmedName.isEmpty()) nameError = true
                    if (parsed == null) amountError = true
                    if (!nameError && !amountError && parsed != null) {
                        onSave(existing?.id, trimmedName, contactPhone.trim(), direction, settlement, parsed, note, dateMillis)
                    }
                },
                enabled = !isBusy,
                modifier = Modifier.tapMotion(!isBusy)
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("save_ledger_button"),
                shape = MaterialTheme.shapes.medium
            ) {
                if (isBusy) AppLoading(28.dp) else Text(
                    text = if (existing == null) strings.saveEntry else strings.updateEntry,
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }
    }
}

@Composable
fun SettleContactDialog(
    currentBalance: Double?,
    contact: ContactLedgerSummary,
    isBusy: Boolean,
    strings: AppStrings,
    currency: AppCurrency,
    onDismiss: () -> Unit,
    onConfirmSettle: (Double, String) -> Unit,
    language: AppLanguage = AppLanguage.EN
) {
    Dialog(onDismissRequest = { if (!isBusy) onDismiss() }) {
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            SettlementForm(contact, isBusy, strings, currency, onDismiss, onConfirmSettle, language, currentBalance)
        }
    }
}

@Composable
internal fun SettlementForm(
    contact: ContactLedgerSummary,
    isBusy: Boolean,
    strings: AppStrings,
    currency: AppCurrency,
    onDismiss: () -> Unit,
    onConfirmSettle: (Double, String) -> Unit,
    language: AppLanguage,
    currentBalance: Double? = null
) {
    val maxDue = MoneyMath.absValue(contact.netBalance)
    var amountText by remember(contact) {
        mutableStateOf(
            if (maxDue % 1.0 == 0.0) maxDue.toLong().toString() else maxDue.toString()
        )
    }
    var note by remember { mutableStateOf(strings.settlementBadge) }
    var amountError by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(22.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "${strings.bookName(contact.scope)} · ${contact.contactName}",
            style = MaterialTheme.typography.titleLarge
        )
        Text(
            text = "${if (MoneyMath.isPositive(contact.netBalance)) strings.youWillGet else strings.youOwe}: ${formatMoney(maxDue, currency, language = language)}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        val received = MoneyMath.isPositive(contact.netBalance)
        val amount = parseAmountInput(amountText)
        if (!isBusy && amount != null && amount <= maxDue) {
            Text(
                text = cashPreview(received, amountText, currency, language, strings),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.testTag("settlement_cash_preview")
            )
            if (currentBalance != null) {
                BalancePreview(currentBalance, if (received) amount else -amount, currency, language, strings)
            }
        }
        OutlinedTextField(
            value = amountText,
            onValueChange = { raw ->
                amountText = sanitizeAmountInput(raw)
                amountError = false
            },
            label = { Text(strings.amountLabel) },
            prefix = { Text("${currency.symbol} ") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            isError = amountError,
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("settlement_amount")
        )
        OutlinedTextField(
            value = note,
            onValueChange = { if (it.length <= 300) note = it },
            label = { Text(strings.noteLabel) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(modifier = Modifier.tapMotion(!isBusy), enabled = !isBusy, onClick = onDismiss) { Text(strings.cancel) }
            Button(
                enabled = !isBusy,
                modifier = Modifier.tapMotion(!isBusy).testTag("confirm_settlement"),
                onClick = {
                    val parsed = parseAmountInput(amountText)
                    if (parsed == null || parsed > maxDue) {
                        amountError = true
                    } else {
                        onConfirmSettle(parsed, note)
                    }
                }
            ) {
                if (isBusy) AppLoading(24.dp) else Text(strings.confirm)
            }
        }
    }
}

@Composable
private fun BalancePreview(
    current: Double, delta: Double, currency: AppCurrency, language: AppLanguage, strings: AppStrings
) {
    val before = formatMoney(current, currency, language = language)
    val after = formatMoney(MoneyMath.add(current, delta), currency, language = language)
    val change = formatMoney(delta, currency, showSign = true, isPositive = delta >= 0, language = language)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            Text(
                text = "${strings.netBalance}  $change",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("settlement_net_delta")
            )
            Text(
                text = "$before → $after",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.testTag("settlement_net_preview")
            )
        }
    }
}

private fun cashPreview(
    received: Boolean, input: String, currency: AppCurrency, language: AppLanguage, strings: AppStrings
): String {
    val label = if (received) strings.cashIncrease else strings.cashDecrease
    val amount = parseAmountInput(input) ?: return label
    return "$label · ${formatMoney(amount, currency, language = language)}"
}

@Composable
private fun TypeToggleButton(
    label: String,
    selected: Boolean,
    activeColor: androidx.compose.ui.graphics.Color,
    activeContainer: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .tapMotion().clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = if (selected) activeContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) activeColor else MaterialTheme.colorScheme.outline
        )
    ) {
        Box(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) activeColor else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}
