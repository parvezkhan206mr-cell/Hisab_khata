package com.example.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Handshake
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.i18n.AppStrings
import com.example.i18n.formatMoneyMaybeMasked
import com.example.i18n.formatMonthYear
import com.example.model.TransactionDoc
import com.example.ui.FinanceDashboardUiModel
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MonthlyBudgetCard
import com.example.ui.components.MonthlyCashflowBarChart
import com.example.ui.components.QuickActionsRow
import com.example.ui.components.SmartInsightsRow
import com.example.ui.components.SpendingDonutChart
import com.example.ui.components.TransactionRowCard
import com.example.ui.components.WalletBalancesStrip
import com.example.ui.theme.LocalLedgerColors
import com.example.ui.theme.categoryColor
import kotlin.math.roundToInt

@Composable
fun DashboardScreen(
    model: FinanceDashboardUiModel,
    strings: AppStrings,
    monthlyBudget: Double,
    privacyMasked: Boolean,
    onTogglePrivacy: () -> Unit,
    onShiftMonth: (Int) -> Unit,
    onToggleAllTime: (Boolean) -> Unit,
    onQuickIncome: () -> Unit,
    onQuickExpense: () -> Unit,
    onQuickDue: () -> Unit,
    onExportCsv: () -> Unit,
    onEditBudget: () -> Unit,
    onEditTransaction: (TransactionDoc) -> Unit,
    onSeeAllTransactions: () -> Unit,
    onOpenLedgerTab: () -> Unit,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isWide = maxWidth >= 760.dp

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                PeriodSelectorBar(
                    model = model,
                    strings = strings,
                    onShiftMonth = onShiftMonth,
                    onToggleAllTime = onToggleAllTime
                )
            }

            if (isWide) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            BalanceOverviewCard(
                                model = model,
                                strings = strings,
                                masked = privacyMasked,
                                onTogglePrivacy = onTogglePrivacy
                            )
                            QuickActionsRow(
                                strings = strings,
                                onQuickIncome = onQuickIncome,
                                onQuickExpense = onQuickExpense,
                                onQuickDue = onQuickDue,
                                onExportCsv = onExportCsv
                            )
                            MonthlyBudgetCard(
                                spent = model.selectedMonthExpense,
                                budgetLimit = monthlyBudget,
                                daysRemaining = model.daysRemainingInMonth,
                                currency = model.currency,
                                strings = strings,
                                masked = privacyMasked,
                                onEditBudget = onEditBudget
                            )
                            LedgerOverviewStrip(
                                model = model,
                                strings = strings,
                                masked = privacyMasked,
                                onClick = onOpenLedgerTab
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            WalletBalancesStrip(
                                wallets = model.walletBalances,
                                currency = model.currency,
                                strings = strings,
                                masked = privacyMasked
                            )
                            SmartInsightsRow(
                                dailyAverageExpense = model.dailyAverageExpense,
                                expenseChangePercent = model.expenseChangePercent,
                                currency = model.currency,
                                strings = strings,
                                masked = privacyMasked
                            )
                            MonthlyCashflowBarChart(
                                trends = model.monthlyTrends,
                                strings = strings
                            )
                            CategoryBreakdownCard(
                                model = model,
                                strings = strings,
                                masked = privacyMasked
                            )
                        }
                    }
                }
            } else {
                item {
                    BalanceOverviewCard(
                        model = model,
                        strings = strings,
                        masked = privacyMasked,
                        onTogglePrivacy = onTogglePrivacy
                    )
                }
                item {
                    QuickActionsRow(
                        strings = strings,
                        onQuickIncome = onQuickIncome,
                        onQuickExpense = onQuickExpense,
                        onQuickDue = onQuickDue,
                        onExportCsv = onExportCsv
                    )
                }
                item {
                    MonthlyBudgetCard(
                        spent = model.selectedMonthExpense,
                        budgetLimit = monthlyBudget,
                        daysRemaining = model.daysRemainingInMonth,
                        currency = model.currency,
                        strings = strings,
                        masked = privacyMasked,
                        onEditBudget = onEditBudget
                    )
                }
                item {
                    WalletBalancesStrip(
                        wallets = model.walletBalances,
                        currency = model.currency,
                        strings = strings,
                        masked = privacyMasked
                    )
                }
                item {
                    SmartInsightsRow(
                        dailyAverageExpense = model.dailyAverageExpense,
                        expenseChangePercent = model.expenseChangePercent,
                        currency = model.currency,
                        strings = strings,
                        masked = privacyMasked
                    )
                }
                item {
                    MonthlyCashflowBarChart(
                        trends = model.monthlyTrends,
                        strings = strings
                    )
                }
                item {
                    LedgerOverviewStrip(
                        model = model,
                        strings = strings,
                        masked = privacyMasked,
                        onClick = onOpenLedgerTab
                    )
                }
                item {
                    CategoryBreakdownCard(
                        model = model,
                        strings = strings,
                        masked = privacyMasked
                    )
                }
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = strings.recentTransactions,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    TextButton(
                        onClick = onSeeAllTransactions,
                        modifier = Modifier.testTag("see_all_transactions_button")
                    ) {
                        Text(strings.seeAll)
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                            contentDescription = strings.seeAll,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            if (model.recentTransactions.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Outlined.ReceiptLong,
                        title = strings.noTransactionsYet,
                        subtitle = strings.noTransactionsHint
                    )
                }
            } else {
                items(
                    count = model.recentTransactions.size,
                    key = { idx -> model.recentTransactions[idx].id }
                ) { idx ->
                    val tx = model.recentTransactions[idx]
                    TransactionRowCard(
                        transaction = tx,
                        strings = strings,
                        language = model.language,
                        currency = model.currency,
                        masked = privacyMasked,
                        onClick = { onEditTransaction(tx) }
                    )
                }
            }

            item {
                Spacer(Modifier.height(76.dp))
            }
        }
    }
}

@Composable
private fun PeriodSelectorBar(
    model: FinanceDashboardUiModel,
    strings: AppStrings,
    onShiftMonth: (Int) -> Unit,
    onToggleAllTime: (Boolean) -> Unit
) {
    val extended = LocalLedgerColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            shape = RoundedCornerShape(50),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, extended.cardBorder)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 4.dp)
            ) {
                IconButton(
                    onClick = { onShiftMonth(-1) },
                    modifier = Modifier.testTag("prev_month_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ChevronLeft,
                        contentDescription = "Previous month"
                    )
                }
                Text(
                    text = if (model.isDashboardAllTime) {
                        strings.allTime
                    } else {
                        formatMonthYear(
                            model.selectedYear,
                            model.selectedMonthZeroBased,
                            model.language
                        )
                    },
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 6.dp)
                )
                IconButton(
                    onClick = { onShiftMonth(1) },
                    enabled = !model.isDashboardAllTime && model.filters.dashboardMonthOffset < 0,
                    modifier = Modifier.testTag("next_month_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ChevronRight,
                        contentDescription = "Next month"
                    )
                }
            }
        }

        FilterChip(
            selected = model.isDashboardAllTime,
            onClick = { onToggleAllTime(!model.isDashboardAllTime) },
            label = {
                Text(
                    text = if (model.isDashboardAllTime) strings.monthly else strings.allTime,
                    style = MaterialTheme.typography.labelMedium
                )
            },
            modifier = Modifier.testTag("toggle_all_time_chip")
        )
    }
}

@Composable
private fun BalanceOverviewCard(
    model: FinanceDashboardUiModel,
    strings: AppStrings,
    masked: Boolean,
    onTogglePrivacy: () -> Unit
) {
    val extended = LocalLedgerColors.current
    val savingsRate = model.savingsRatePercent

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = Color.Transparent,
        tonalElevation = 4.dp,
        shadowElevation = 6.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        listOf(extended.heroGradientStart, extended.heroGradientEnd)
                    )
                )
                .drawBehind {
                    // Subtle atmospheric fintech accent rings
                    drawCircle(
                        color = Color.White.copy(alpha = 0.08f),
                        radius = size.width * 0.42f,
                        center = Offset(size.width * 0.92f, -size.height * 0.12f)
                    )
                    drawCircle(
                        color = Color(0xFF34D399).copy(alpha = 0.12f),
                        radius = size.width * 0.28f,
                        center = Offset(size.width * 0.05f, size.height * 1.05f)
                    )
                }
                .padding(20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = strings.netBalance,
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White.copy(alpha = 0.85f)
                    )
                    if (savingsRate != null) {
                        val isPositiveRate = savingsRate >= 0
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (isPositiveRate) {
                                Color(0xFF34D399).copy(alpha = 0.24f)
                            } else {
                                Color(0xFFFB7185).copy(alpha = 0.26f)
                            }
                        ) {
                            Text(
                                text = if (isPositiveRate) {
                                    "${strings.savingsRateLabel} $savingsRate%"
                                } else {
                                    "${strings.deficitLabel} $savingsRate%"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
                IconButton(
                    onClick = onTogglePrivacy,
                    modifier = Modifier.testTag("privacy_mask_toggle")
                ) {
                    Icon(
                        imageVector = if (masked) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                        contentDescription = if (masked) strings.showBalance else strings.hideBalance,
                        tint = Color.White.copy(alpha = 0.9f),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Spacer(Modifier.height(2.dp))
            Text(
                text = formatMoneyMaybeMasked(model.dashboardNetBalance, model.currency, masked),
                style = MaterialTheme.typography.displaySmall,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(Modifier.height(18.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SummarySplitTile(
                    label = strings.totalIncome,
                    amount = formatMoneyMaybeMasked(model.dashboardIncome, model.currency, masked),
                    icon = Icons.Outlined.ArrowDownward,
                    accentColor = Color(0xFF6EE7B7),
                    modifier = Modifier.weight(1f)
                )
                SummarySplitTile(
                    label = strings.totalExpense,
                    amount = formatMoneyMaybeMasked(model.dashboardExpense, model.currency, masked),
                    icon = Icons.Outlined.ArrowUpward,
                    accentColor = Color(0xFFFDA4AF),
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun SummarySplitTile(
    label: String,
    amount: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = Color.White.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f))
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = 0.24f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = accentColor,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(Modifier.width(10.dp))
            Column {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.8f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = amount,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun LedgerOverviewStrip(
    model: FinanceDashboardUiModel,
    strings: AppStrings,
    masked: Boolean,
    onClick: () -> Unit
) {
    val extended = LocalLedgerColors.current
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .clickable(onClick = onClick)
            .testTag("dashboard_ledger_strip"),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, extended.cardBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Handshake,
                        contentDescription = strings.personalLedgerSummary,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(
                        text = strings.personalLedgerSummary,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(2.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = "${strings.receivableLabel}: ${formatMoneyMaybeMasked(model.totalReceivable, model.currency, masked)}",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = extended.income
                        )
                        Text(
                            text = "${strings.payableLabel}: ${formatMoneyMaybeMasked(model.totalPayable, model.currency, masked)}",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = extended.expense
                        )
                    }
                }
            }
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                contentDescription = strings.tabLedger,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun CategoryBreakdownCard(
    model: FinanceDashboardUiModel,
    strings: AppStrings,
    masked: Boolean,
    modifier: Modifier = Modifier
) {
    val extended = LocalLedgerColors.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, extended.cardBorder)
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Text(
                text = strings.spendingByCategory,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(14.dp))

            if (model.categoryBreakdown.isEmpty()) {
                Text(
                    text = strings.noSpendingData,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 12.dp)
                )
            } else {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    SpendingDonutChart(
                        breakdown = model.categoryBreakdown,
                        totalExpense = model.dashboardExpense,
                        currency = model.currency,
                        centerLabel = strings.totalExpense,
                        masked = masked
                    )
                }

                Spacer(Modifier.height(16.dp))

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    model.categoryBreakdown.forEach { item ->
                        val catColor = categoryColor(item.category)
                        val animatedBar by animateFloatAsState(
                            targetValue = item.percentage,
                            animationSpec = tween(durationMillis = 550, easing = FastOutSlowInEasing),
                            label = "catBar"
                        )
                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .background(catColor)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = strings.categoryLabel(item.category),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = "${formatMoneyMaybeMasked(item.amount, model.currency, masked)} (${(item.percentage * 100).roundToInt()}%)",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Spacer(Modifier.height(5.dp))
                            LinearProgressIndicator(
                                progress = { animatedBar },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(50)),
                                color = catColor,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                strokeCap = StrokeCap.Round
                            )
                        }
                    }
                }
            }
        }
    }
}
