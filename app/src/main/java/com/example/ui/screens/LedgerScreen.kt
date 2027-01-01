package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.CheckCircleOutline
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Handshake
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.example.ui.components.tapMotion
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.rememberCoroutineScope
import com.example.data.StatementExporter
import com.example.data.StatementPngGenerator
import com.example.i18n.AppStrings
import com.example.i18n.formatMoney
import com.example.i18n.formatMoneyMaybeMasked
import com.example.model.settlementEntryId
import com.example.i18n.formatShortDate
import com.example.model.AccountScope
import com.example.model.AppCurrency
import com.example.model.AppLanguage
import com.example.model.ContactLedgerSummary
import com.example.model.LedgerDirection
import com.example.model.LedgerEntryDoc
import com.example.model.MoneyMath
import com.example.ui.FinanceDashboardUiModel
import com.example.ui.LedgerFilterOption
import com.example.ui.components.EmptyStateCard
import com.example.ui.theme.LocalLedgerColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun LedgerScreen(
    privacyMasked: Boolean,
    businessName: String,
    model: FinanceDashboardUiModel,
    strings: AppStrings,
    onSearchChange: (String) -> Unit,
    onFilterChange: (LedgerFilterOption) -> Unit,
    onAddLedgerForContact: (String, String, LedgerDirection) -> Unit,
    onEditLedgerEntry: (LedgerEntryDoc) -> Unit,
    onSettleContactClick: (ContactLedgerSummary) -> Unit,
    onDeleteContact: (ContactLedgerSummary) -> Unit,
    modifier: Modifier = Modifier,
    searchQuery: String = model.filters.ledgerSearchQuery
) {
    val extended = LocalLedgerColors.current
    var selectedContactKey by remember { mutableStateOf<String?>(null) }
    val activeContact = remember(model.contacts, selectedContactKey) {
        selectedContactKey?.let { key -> model.contacts.firstOrNull { it.key == key } }
    }

    if (activeContact != null) {
        BackHandler { selectedContactKey = null }
        ContactLedgerDetailSheet(
            businessName = businessName,
            contact = activeContact,
            linkedPayments = remember(model.scopedTransactions) {
                model.scopedTransactions.mapNotNull { it.settlementEntryId() }.toSet()
            },
            strings = strings,
            language = model.language,
            currency = model.currency,
            onDismiss = { selectedContactKey = null },
            onAddEntry = { direction ->
                val name = activeContact.contactName
                val phone = activeContact.contactPhone
                selectedContactKey = null
                onAddLedgerForContact(name, phone, direction)
            },
            onSettleClick = {
                selectedContactKey = null
                onSettleContactClick(activeContact)
            },
            onEditEntry = { entry ->
                selectedContactKey = null
                onEditLedgerEntry(entry)
            },
            onDeleteContact = {
                onDeleteContact(activeContact)
                selectedContactKey = null
            }
        )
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
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = strings.netBalance,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = formatMoneyMaybeMasked(model.dashboardNetBalance, model.currency, privacyMasked,
                            language = model.language),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.testTag("ledger_net_balance")
                    )
                }
                // Receivable vs Payable summary card
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, extended.cardBorder)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        LedgerStatTile(
                            label = strings.receivableLabel,
                            amount = formatMoney(model.totalReceivable, model.currency, language = model.language),
                            subtitle = if (model.activeScope == AccountScope.BUSINESS) strings.customerDue else strings.ledgerGivenDesc,
                            tint = extended.income,
                            container = extended.incomeContainer.copy(alpha = 0.55f),
                            modifier = Modifier.weight(1f)
                        )
                        LedgerStatTile(
                            label = strings.payableLabel,
                            amount = formatMoney(model.totalPayable, model.currency, language = model.language),
                            subtitle = if (model.activeScope == AccountScope.BUSINESS) strings.supplierDue else strings.ledgerTakenDesc,
                            tint = extended.expense,
                            container = extended.expenseContainer.copy(alpha = 0.55f),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchChange,
                    placeholder = { Text(strings.searchContactsPlaceholder) },
                    leadingIcon = {
                        Icon(Icons.Outlined.Search, contentDescription = strings.searchContactsPlaceholder)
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
                        .fillMaxWidth()
                        .testTag("ledger_search_input")
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        modifier = Modifier.tapMotion(),
                        selected = model.filters.ledgerFilter == LedgerFilterOption.ALL,
                        onClick = { onFilterChange(LedgerFilterOption.ALL) },
                        label = { Text(strings.all) }
                    )
                    FilterChip(
                        modifier = Modifier.tapMotion(),
                        selected = model.filters.ledgerFilter == LedgerFilterOption.RECEIVABLE,
                        onClick = { onFilterChange(LedgerFilterOption.RECEIVABLE) },
                        label = { Text(strings.ledgerReceivableFilter) }
                    )
                    FilterChip(
                        modifier = Modifier.tapMotion(),
                        selected = model.filters.ledgerFilter == LedgerFilterOption.PAYABLE,
                        onClick = { onFilterChange(LedgerFilterOption.PAYABLE) },
                        label = { Text(strings.ledgerPayableFilter) }
                    )
                    FilterChip(
                        modifier = Modifier.tapMotion(),
                        selected = model.filters.ledgerFilter == LedgerFilterOption.SETTLED,
                        onClick = { onFilterChange(LedgerFilterOption.SETTLED) },
                        label = { Text(strings.ledgerSettledFilter) }
                    )
                }
            }
        }

        if (model.filteredContacts.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Outlined.Handshake,
                    title = strings.noContactsYet,
                    subtitle = if (model.activeScope == AccountScope.BUSINESS) strings.businessLedgerHint else strings.noContactsHint
                )
            }
        } else {
            items(
                count = model.filteredContacts.size,
                key = { idx -> model.filteredContacts[idx].key }
            ) { idx ->
                val contact = model.filteredContacts[idx]
                ContactLedgerCard(
                    contact = contact,
                    strings = strings,
                    language = model.language,
                    currency = model.currency,
                    onClick = { selectedContactKey = contact.key },
                    onSettleClick = { onSettleContactClick(contact) }
                )
            }
        }

        item {
            Spacer(Modifier.height(84.dp))
        }
    }
}

@Composable
private fun LedgerStatTile(
    label: String,
    amount: String,
    subtitle: String,
    tint: androidx.compose.ui.graphics.Color,
    container: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = container
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = tint
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = amount,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = tint,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = tint.copy(alpha = 0.85f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ContactLedgerCard(
    contact: ContactLedgerSummary,
    strings: AppStrings,
    language: AppLanguage,
    currency: AppCurrency,
    onClick: () -> Unit,
    onSettleClick: () -> Unit
) {
    val extended = LocalLedgerColors.current
    val isSettled = MoneyMath.isZero(contact.netBalance)
    val isReceivable = MoneyMath.isPositive(contact.netBalance)
    val statusColor = when {
        isSettled -> MaterialTheme.colorScheme.onSurfaceVariant
        isReceivable -> extended.income
        else -> extended.expense
    }
    val statusLabel = when {
        isSettled -> strings.settled
        isReceivable -> strings.youWillGet
        else -> strings.youOwe
    }

    val initial = contact.contactName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?"

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .tapMotion().clickable(onClick = onClick)
            .testTag("contact_card_${contact.key}"),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, extended.cardBorder)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(statusColor.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = initial,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = statusColor
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = contact.contactName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (contact.contactPhone.isNotBlank()) {
                            Text(
                                text = contact.contactPhone,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "•",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = formatShortDate(contact.lastDateMillis, strings, language),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = statusColor
                    )
                    Text(
                        text = if (isSettled) formatMoney(0.0, currency, language = language) else formatMoney(MoneyMath.absValue(contact.netBalance), currency, language = language),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = statusColor
                    )
                }
            }

            if (!isSettled) {
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    FilledTonalButton(
                        onClick = onSettleClick,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        modifier = Modifier.tapMotion().testTag("settle_contact_${contact.key}")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CheckCircleOutline,
                            contentDescription = strings.settleUp,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(strings.settleUp, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ContactLedgerDetailSheet(
    linkedPayments: Set<String>,
    businessName: String,
    contact: ContactLedgerSummary,
    strings: AppStrings,
    language: AppLanguage,
    currency: AppCurrency,
    onDismiss: () -> Unit,
    onAddEntry: (LedgerDirection) -> Unit,
    onSettleClick: () -> Unit,
    onEditEntry: (LedgerEntryDoc) -> Unit,
    onDeleteContact: () -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val extended = LocalLedgerColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val isSettled = MoneyMath.isZero(contact.netBalance)
    val isReceivable = MoneyMath.isPositive(contact.netBalance)
    val netColor = when {
        isSettled -> MaterialTheme.colorScheme.onSurfaceVariant
        isReceivable -> extended.income
        else -> extended.expense
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text(strings.deleteContactTitle) },
            text = {
                val warn = contact.entries.any { it.id in linkedPayments }
                Text(strings.deleteContactMessage + if (warn) " " + strings.cashDelete else "")
            },
            confirmButton = {
                TextButton(
                    modifier = Modifier.tapMotion(),
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteContact()
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = extended.expense)
                ) {
                    Text(strings.delete)
                }
            },
            dismissButton = {
                TextButton(modifier = Modifier.tapMotion(), onClick = { showDeleteConfirm = false }) {
                    Text(strings.cancel)
                }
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
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(strings.bookName(contact.scope), style = MaterialTheme.typography.labelMedium)
                    Text(
                        text = contact.contactName,
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (contact.contactPhone.isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Phone,
                                contentDescription = strings.contactPhoneLabel,
                                modifier = Modifier.size(14.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = contact.contactPhone,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = {
                            coroutineScope.launch {
                                runCatching {
                                    withContext(Dispatchers.Default) {
                                        val bmp = StatementPngGenerator.renderContactStatement(
                                            context = context,
                                            contact = contact,
                                            accountName = if (contact.scope == AccountScope.BUSINESS) {
                                                businessName.ifBlank { strings.businessBook }
                                            } else strings.appTitle,
                                            strings = strings,
                                            language = language,
                                            currency = currency
                                        )
                                        StatementPngGenerator.saveToCacheAndGetUri(
                                            context = context,
                                            bitmap = bmp,
                                            fileNamePrefix = "HisabKhata_${contact.scope.name.lowercase()}_Ledger_${contact.contactName}"
                                        )
                                    }
                                }.onSuccess { uri ->
                                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "image/png"
                                        putExtra(Intent.EXTRA_STREAM, uri)
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    context.startActivity(
                                        Intent.createChooser(sendIntent, strings.shareChooserTitle)
                                    )
                                }
                            }
                        },
                        modifier = Modifier.tapMotion().testTag("share_contact_png_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Image,
                            contentDescription = strings.sharePng,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(
                        onClick = {
                            val shareBody = StatementExporter.buildContactShareText(
                                contact = contact,
                                strings = strings,
                                language = language,
                                currency = currency
                            )
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, shareBody)
                            }
                            context.startActivity(
                                Intent.createChooser(sendIntent, strings.shareChooserTitle)
                            )
                        },
                        modifier = Modifier.tapMotion().testTag("share_contact_statement_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Share,
                            contentDescription = strings.shareReminder,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(
                        onClick = { showDeleteConfirm = true },
                        modifier = Modifier.tapMotion().testTag("delete_contact_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = strings.delete,
                            tint = extended.expense
                        )
                    }
                }
            }

            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = strings.totalGiven,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = formatMoney(contact.totalGiven, currency, language = language),
                            style = MaterialTheme.typography.titleSmall,
                            color = extended.income
                        )
                    }
                    Column {
                        Text(
                            text = strings.totalTaken,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = formatMoney(contact.totalTaken, currency, language = language),
                            style = MaterialTheme.typography.titleSmall,
                            color = extended.expense
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = when {
                                isSettled -> strings.settled
                                isReceivable -> strings.youWillGet
                                else -> strings.youOwe
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = netColor
                        )
                        Text(
                            text = formatMoney(MoneyMath.absValue(contact.netBalance), currency, language = language),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = netColor
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { onAddEntry(LedgerDirection.GIVEN) },
                    modifier = Modifier.tapMotion().weight(1f)
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(strings.receivableLabel, maxLines = 1)
                }
                OutlinedButton(
                    onClick = { onAddEntry(LedgerDirection.TAKEN) },
                    modifier = Modifier.tapMotion().weight(1f)
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(strings.payableLabel, maxLines = 1)
                }
                if (!isSettled) {
                    Button(
                        onClick = onSettleClick,
                        modifier = Modifier.tapMotion().weight(1f)
                    ) {
                        Text(strings.settleUp, maxLines = 1)
                    }
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(280.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(
                    count = contact.entries.size,
                    key = { idx -> contact.entries[idx].id }
                ) { idx ->
                    val entry = contact.entries[idx]
                    val isGiven = entry.parsedDirection() == LedgerDirection.GIVEN
                    val linked = entry.id in linkedPayments
                    val positive = if (linked) !isGiven else isGiven
                    val entryColor = if (positive) extended.income else extended.expense

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.small)
                            .tapMotion().clickable { onEditEntry(entry) },
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, extended.cardBorder)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(entryColor.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (isGiven) Icons.Outlined.ArrowUpward else Icons.Outlined.ArrowDownward,
                                    contentDescription = null,
                                    tint = entryColor,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = when {
                                            linked ->
                                                if (isGiven) strings.cashOut else strings.cashIn
                                            isGiven -> strings.ledgerGivenLabel
                                            else -> strings.ledgerTakenLabel
                                        },
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    if (entry.settlement) {
                                        Surface(
                                            shape = RoundedCornerShape(50),
                                            color = MaterialTheme.colorScheme.primaryContainer
                                        ) {
                                            Text(
                                                text = strings.settlementBadge,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                                if (entry.note.isNotBlank()) {
                                    Text(
                                        text = entry.note,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = formatMoney(entry.amount, currency, showSign = linked,
                                        isPositive = positive, language = language),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = entryColor
                                )
                                Text(
                                    text = formatShortDate(entry.dateMillis, strings, language),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
