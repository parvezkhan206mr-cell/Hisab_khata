package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.i18n.AppStrings
import com.example.i18n.formatMoneyMaybeMasked
import com.example.model.LedgerDirection
import com.example.model.TransactionCategory
import com.example.model.TransactionType
import com.example.ui.FinanceDashboardUiModel
import com.example.ui.theme.LocalLedgerColors

@Composable
internal fun BusinessPanel(
    model: FinanceDashboardUiModel,
    strings: AppStrings,
    masked: Boolean,
    onTransaction: (TransactionType, TransactionCategory?) -> Unit,
    onDue: (LedgerDirection) -> Unit,
    onReport: () -> Unit,
    onLedger: () -> Unit
) {
    val totals = model.businessTotals ?: return
    fun amount(value: Double) = formatMoneyMaybeMasked(value, model.currency, masked, language = model.language)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BookAmount(strings.quickSale, amount(totals.sales), "sale", Modifier.weight(1f)) {
                onTransaction(TransactionType.INCOME, TransactionCategory.SALES)
            }
            BookAmount(strings.stockPurchases, amount(totals.purchases), "purchase", Modifier.weight(1f)) {
                onTransaction(TransactionType.EXPENSE, TransactionCategory.INVENTORY)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BookAmount(strings.otherIncome, amount(totals.otherIncome), "income", Modifier.weight(1f)) {
                onTransaction(TransactionType.INCOME, TransactionCategory.OTHER)
            }
            BookAmount(strings.otherSpending, amount(totals.otherExpenses), "expense", Modifier.weight(1f)) {
                onTransaction(TransactionType.EXPENSE, TransactionCategory.BUSINESS_EXPENSE)
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onLedger, modifier = Modifier.tapMotion().weight(1f).testTag("dashboard_ledger_strip")) {
                Text(strings.businessLedgerSummary, style = MaterialTheme.typography.titleSmall)
            }
            TextButton(onClick = onReport, modifier = Modifier.tapMotion().testTag("quick_action_statement")) {
                Icon(Icons.Outlined.ReceiptLong, contentDescription = null, modifier = Modifier.size(18.dp))
                Text(strings.quickReport, modifier = Modifier.padding(start = 6.dp))
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BookAmount(strings.customerDue, amount(model.totalReceivable), "receivable", Modifier.weight(1f)) {
                onDue(LedgerDirection.GIVEN)
            }
            BookAmount(strings.supplierDue, amount(model.totalPayable), "payable", Modifier.weight(1f)) {
                onDue(LedgerDirection.TAKEN)
            }
        }
    }
}

@Composable
private fun BookAmount(
    label: String,
    amount: String,
    tag: String,
    modifier: Modifier,
    onAdd: () -> Unit
) {
    Surface(
        onClick = onAdd,
        modifier = modifier.tapMotion().testTag("business_$tag"),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, LocalLedgerColors.current.cardBorder)
    ) {
        Column(
            modifier = Modifier.heightIn(min = 80.dp).padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = label, modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Icon(
                    imageVector = Icons.Outlined.Add, contentDescription = null,
                    modifier = Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary
                )
            }
            Text(
                text = amount, style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
