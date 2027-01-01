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
import androidx.compose.runtime.remember
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.sp
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.example.ui.components.tapMotion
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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import com.example.i18n.AppStrings
import com.example.i18n.formatMoneyMaybeMasked
import com.example.i18n.formatMonthYear
import com.example.i18n.formatYearLabel
import com.example.i18n.localizeDigits
import com.example.model.AccountScope
import com.example.model.AppLanguage
import com.example.model.LedgerDirection
import com.example.model.TransactionCategory
import com.example.model.TransactionDoc
import com.example.model.TransactionType
import com.example.ui.components.BusinessPanel
import com.example.ui.DashboardPeriodMode
import com.example.ui.FinanceDashboardUiModel
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MonthlyBudgetCard
import com.example.ui.components.MonthlyCashflowBarChart
import com.example.ui.components.QuickActionsRow
import com.example.ui.components.SavingsGoalCard
import com.example.ui.components.SmartInsightsRow
import com.example.ui.components.SpendingDonutChart
import com.example.ui.components.TodaySummaryStrip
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
    savingsGoalName: String,
    savingsGoalTarget: Double,
    privacyMasked: Boolean,
    onTogglePrivacy: () -> Unit,
    onShiftPeriod: (Int) -> Unit,
    onSetPeriodMode: (DashboardPeriodMode) -> Unit,
    onQuickTransaction: (TransactionType, TransactionCategory?) -> Unit,
    onQuickDue: (LedgerDirection) -> Unit,
    onOpenStatement: () -> Unit,
    onEditBudget: () -> Unit,
    onEditSavingsGoal: () -> Unit,
    onEditTransaction: (TransactionDoc) -> Unit,
    onSeeAllTransactions: () -> Unit,
    onOpenLedgerTab: () -> Unit,
    modifier: Modifier = Modifier
) {
    val business = model.activeScope == AccountScope.BUSINESS
    val actions: @Composable () -> Unit = {
        if (business) {
            BusinessPanel(
                model, strings, privacyMasked, onQuickTransaction,
                onQuickDue, onOpenStatement, onOpenLedgerTab
            )
        } else {
            QuickActionsRow(
                strings = strings,
                onQuickIncome = { onQuickTransaction(TransactionType.INCOME, null) },
                onQuickExpense = { onQuickTransaction(TransactionType.EXPENSE, null) },
                onQuickDue = { onQuickDue(LedgerDirection.GIVEN) },
                onOpenStatement = onOpenStatement
            )
        }
    }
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
                    onShiftPeriod = onShiftPeriod,
                    onSetPeriodMode = onSetPeriodMode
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
                            actions()
                            TodaySummaryStrip(
                                todayIncome = model.todayIncome,
                                todayExpense = model.todayExpense,
                                todayCount = model.todayCount,
                                currency = model.currency,
                                strings = strings,
                                masked = privacyMasked,
                                language = model.language
                            )
                            MonthlyBudgetCard(
                                spent = model.selectedMonthExpense,
                                budgetLimit = monthlyBudget,
                                daysRemaining = model.daysRemainingInMonth,
                                currency = model.currency,
                                strings = strings,
                                masked = privacyMasked,
                                onEditBudget = onEditBudget,
                                language = model.language
                            )
                            SavingsGoalCard(
                                goalName = savingsGoalName,
                                goalTarget = savingsGoalTarget,
                                savedAmount = model.savingsGoalSaved,
                                currency = model.currency,
                                strings = strings,
                                masked = privacyMasked,
                                language = model.language,
                                onEditGoal = onEditSavingsGoal
                            )
                            if (!business) LedgerOverviewStrip(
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
                                masked = privacyMasked,
                                language = model.language
                            )
                            SmartInsightsRow(
                                dailyAverageExpense = model.dailyAverageExpense,
                                expenseChangePercent = model.expenseChangePercent,
                                currency = model.currency,
                                strings = strings,
                                masked = privacyMasked,
                                language = model.language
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
                    actions()
                }
                item {
                    TodaySummaryStrip(
                        todayIncome = model.todayIncome,
                        todayExpense = model.todayExpense,
                        todayCount = model.todayCount,
                        currency = model.currency,
                        strings = strings,
                        masked = privacyMasked,
                        language = model.language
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
                        onEditBudget = onEditBudget,
                        language = model.language
                    )
                }
                item {
                    SavingsGoalCard(
                        goalName = savingsGoalName,
                        goalTarget = savingsGoalTarget,
                        savedAmount = model.savingsGoalSaved,
                        currency = model.currency,
                        strings = strings,
                        masked = privacyMasked,
                        language = model.language,
                        onEditGoal = onEditSavingsGoal
                    )
                }
                item {
                    WalletBalancesStrip(
                        wallets = model.walletBalances,
                        currency = model.currency,
                        strings = strings,
                        masked = privacyMasked,
                        language = model.language
                    )
                }
                item {
                    SmartInsightsRow(
                        dailyAverageExpense = model.dailyAverageExpense,
                        expenseChangePercent = model.expenseChangePercent,
                        currency = model.currency,
                        strings = strings,
                        masked = privacyMasked,
                        language = model.language
                    )
                }
                item {
                    MonthlyCashflowBarChart(
                        trends = model.monthlyTrends,
                        strings = strings
                    )
                }
                if (!business) item {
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
                        modifier = Modifier.tapMotion().testTag("see_all_transactions_button")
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
    onShiftPeriod: (Int) -> Unit,
    onSetPeriodMode: (DashboardPeriodMode) -> Unit
) {
    val extended = LocalLedgerColors.current
    val nextEnabled = when (model.dashboardPeriodMode) {
        DashboardPeriodMode.ALL_TIME -> false
        DashboardPeriodMode.YEARLY -> model.filters.dashboardYearOffset < 0
        DashboardPeriodMode.MONTHLY -> model.filters.dashboardMonthOffset < 0
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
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
                        onClick = { onShiftPeriod(-1) },
                        modifier = Modifier.tapMotion().testTag("prev_period_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ChevronLeft,
                            contentDescription = "Previous period"
                        )
                    }
                    Text(
                        text = when (model.dashboardPeriodMode) {
                            DashboardPeriodMode.ALL_TIME -> strings.allTime
                            DashboardPeriodMode.YEARLY -> formatYearLabel(model.selectedYear, model.language)
                            DashboardPeriodMode.MONTHLY -> formatMonthYear(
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
                        onClick = { onShiftPeriod(1) },
                        enabled = nextEnabled,
                        modifier = Modifier.tapMotion(nextEnabled).testTag("next_period_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ChevronRight,
                            contentDescription = "Next period"
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
        ) {
            FilterChip(
                selected = model.dashboardPeriodMode == DashboardPeriodMode.MONTHLY,
                onClick = { onSetPeriodMode(DashboardPeriodMode.MONTHLY) },
                label = { Text(strings.monthly) },
                modifier = Modifier.tapMotion().testTag("period_monthly_chip")
            )
            FilterChip(
                selected = model.dashboardPeriodMode == DashboardPeriodMode.YEARLY,
                onClick = { onSetPeriodMode(DashboardPeriodMode.YEARLY) },
                label = { Text(strings.yearly) },
                modifier = Modifier.tapMotion().testTag("period_yearly_chip")
            )
            FilterChip(
                selected = model.dashboardPeriodMode == DashboardPeriodMode.ALL_TIME,
                onClick = { onSetPeriodMode(DashboardPeriodMode.ALL_TIME) },
                label = { Text(strings.allTime) },
                modifier = Modifier.tapMotion().testTag("period_all_time_chip")
            )
        }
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
    val business = model.activeScope == AccountScope.BUSINESS
    val savingsRate = model.savingsRatePercent.takeUnless { business || masked }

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
                                    "${strings.savingsRateLabel} ${localizeDigits("$savingsRate%", model.language)}"
                                } else {
                                    "${strings.deficitLabel} ${localizeDigits("$savingsRate%", model.language)}"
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
                    modifier = Modifier.tapMotion().testTag("privacy_mask_toggle")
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
            FittedAmount(
                modifier = Modifier.fillMaxWidth().testTag("dashboard_net_balance"),
                text = formatMoneyMaybeMasked(model.dashboardNetBalance, model.currency, masked, language = model.language),
                style = MaterialTheme.typography.displaySmall,
                color = Color.White
            )

            if (!model.isDashboardAllTime) {
                Spacer(Modifier.height(6.dp))
                val flow = formatMoneyMaybeMasked(model.periodNetCashFlow, model.currency, masked,
                    showSign = true, isPositive = model.periodNetCashFlow >= 0, language = model.language)
                Text(
                    text = "${strings.netCashFlow}  $flow",
                    modifier = Modifier.testTag("period_net_cash_flow"),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.9f)
                )
            }
            Spacer(Modifier.height(18.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SummarySplitTile(
                    label = strings.totalIncome,
                    amount = formatMoneyMaybeMasked(model.dashboardIncome, model.currency, masked, language = model.language),
                    icon = Icons.Outlined.ArrowDownward,
                    accentColor = Color(0xFF6EE7B7),
                    modifier = Modifier.weight(1f)
                )
                SummarySplitTile(
                    label = strings.totalExpense,
                    amount = formatMoneyMaybeMasked(model.dashboardExpense, model.currency, masked, language = model.language),
                    icon = Icons.Outlined.ArrowUpward,
                    accentColor = Color(0xFFFDA4AF),
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

/** Fit the actual shaped digits, including Bangla and the currency sign. At the
 * legibility floor the amount can wrap, but a balance is never ellipsized. */
@Composable
internal fun FittedAmount(text: String, style: TextStyle, color: Color, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer()
    BoxWithConstraints(modifier) {
        val width = constraints.maxWidth
        val density = LocalDensity.current
        val fitted = remember(text, style, width, density, measurer) {
            val measured = measurer.measure(text, style, softWrap = false).size.width
            if (measured <= width) style else {
                val factor = (width * 0.96f / measured).coerceAtMost(1f)
                val size = (style.fontSize.value * factor).coerceAtLeast(12f)
                style.copy(fontSize = size.sp, lineHeight = (size * 1.3f).sp)
            }
        }
        Text(text, modifier = Modifier.fillMaxWidth(), style = fitted, color = color)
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
                FittedAmount(
                    text = amount,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = Color.White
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
            .tapMotion().clickable(onClick = onClick)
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
                            text = "${strings.receivableLabel}: ${formatMoneyMaybeMasked(model.totalReceivable, model.currency, masked, language = model.language)}",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = extended.income
                        )
                        Text(
                            text = "${strings.payableLabel}: ${formatMoneyMaybeMasked(model.totalPayable, model.currency, masked, language = model.language)}",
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
                        masked = masked,
                        language = model.language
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
                                    text = "${formatMoneyMaybeMasked(item.amount, model.currency, masked, language = model.language)} (${localizeDigits("${(item.percentage * 100).roundToInt()}%", model.language)})",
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
