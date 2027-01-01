package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Handshake
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.RemoveCircleOutline
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material.icons.outlined.TrendingDown
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material.icons.outlined.TrackChanges
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.i18n.AppStrings
import com.example.i18n.formatMoney
import com.example.i18n.formatMoneyMaybeMasked
import com.example.i18n.localizeDigits
import com.example.model.AppCurrency
import com.example.model.AppLanguage
import com.example.model.MoneyMath
import com.example.model.MonthlyTrendPoint
import com.example.model.WalletBalanceSummary
import com.example.ui.theme.LocalLedgerColors
import kotlin.math.roundToInt

@Composable
fun QuickActionsRow(
    strings: AppStrings,
    onQuickIncome: () -> Unit,
    onQuickExpense: () -> Unit,
    onQuickDue: () -> Unit,
    onOpenStatement: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extended = LocalLedgerColors.current
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        QuickActionTile(
            label = strings.quickIncome,
            icon = Icons.Outlined.ArrowDownward,
            tint = extended.income,
            container = extended.incomeContainer.copy(alpha = 0.65f),
            testTag = "quick_action_income",
            onClick = onQuickIncome,
            modifier = Modifier.weight(1f)
        )
        QuickActionTile(
            label = strings.quickExpense,
            icon = Icons.Outlined.ArrowUpward,
            tint = extended.expense,
            container = extended.expenseContainer.copy(alpha = 0.65f),
            testTag = "quick_action_expense",
            onClick = onQuickExpense,
            modifier = Modifier.weight(1f)
        )
        QuickActionTile(
            label = strings.quickDue,
            icon = Icons.Outlined.Handshake,
            tint = extended.warning,
            container = extended.warningContainer.copy(alpha = 0.72f),
            testTag = "quick_action_due",
            onClick = onQuickDue,
            modifier = Modifier.weight(1f)
        )
        QuickActionTile(
            label = strings.quickReport,
            icon = Icons.Outlined.Image,
            tint = MaterialTheme.colorScheme.primary,
            container = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
            testTag = "quick_action_statement",
            onClick = onOpenStatement,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun QuickActionTile(
    label: String,
    icon: ImageVector,
    tint: Color,
    container: Color,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extended = LocalLedgerColors.current
    Surface(
        modifier = modifier
            .clip(MaterialTheme.shapes.medium)
            .tapMotion().clickable(onClick = onClick)
            .testTag(testTag),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, extended.cardBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(container),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = tint,
                    modifier = Modifier.size(20.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun MonthlyBudgetCard(
    spent: Double,
    budgetLimit: Double,
    daysRemaining: Int,
    currency: AppCurrency,
    strings: AppStrings,
    masked: Boolean,
    onEditBudget: () -> Unit,
    modifier: Modifier = Modifier,
    language: AppLanguage = AppLanguage.EN
) {
    val extended = LocalLedgerColors.current
    val hasBudget = MoneyMath.isPositive(budgetLimit)
    val rawRatio = if (hasBudget) MoneyMath.ratio(spent, budgetLimit) else 0f
    val clampedProgress = rawRatio.coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = clampedProgress,
        animationSpec = tween(durationMillis = 550, easing = FastOutSlowInEasing),
        label = "budgetProgress"
    )

    val statusColor = when {
        !hasBudget -> MaterialTheme.colorScheme.primary
        rawRatio >= 1f -> extended.expense
        rawRatio >= 0.8f -> extended.warning
        else -> extended.income
    }
    val statusBg = when {
        !hasBudget -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
        rawRatio >= 1f -> extended.expenseContainer.copy(alpha = 0.7f)
        rawRatio >= 0.8f -> extended.warningContainer.copy(alpha = 0.75f)
        else -> extended.incomeContainer.copy(alpha = 0.65f)
    }
    val statusLabel = when {
        rawRatio >= 1f -> strings.budgetStatusExceeded
        rawRatio >= 0.8f -> strings.budgetStatusWarning
        else -> strings.budgetStatusOnTrack
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, extended.cardBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(statusBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.TrackChanges,
                            contentDescription = strings.monthlyBudgetTitle,
                            tint = statusColor,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column {
                        Text(
                            text = strings.monthlyBudgetTitle,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (hasBudget) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = statusBg
                            ) {
                                Text(
                                    text = "$statusLabel • ${(rawRatio * 100).roundToInt()}%",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = statusColor,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }
                TextButton(
                    onClick = onEditBudget,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.tapMotion().testTag("edit_budget_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Edit,
                        contentDescription = if (hasBudget) strings.editBudget else strings.setBudget,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(if (hasBudget) strings.editBudget else strings.setBudget)
                }
            }

            if (!hasBudget) {
                Text(
                    text = strings.budgetNotSetHint,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Text(
                        text = "${formatMoneyMaybeMasked(spent, currency, masked, language = language)} / ${formatMoneyMaybeMasked(budgetLimit, currency, masked, language = language)}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    val delta = MoneyMath.subtract(budgetLimit, spent)
                    Text(
                        text = if (!MoneyMath.isNegative(delta)) {
                            "${formatMoneyMaybeMasked(delta, currency, masked, language = language)} ${strings.budgetRemaining}"
                        } else {
                            "${strings.budgetOverBy} ${formatMoneyMaybeMasked(MoneyMath.absValue(delta), currency, masked, language = language)}"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (!MoneyMath.isNegative(delta)) extended.income else extended.expense
                    )
                }

                LinearProgressIndicator(
                    progress = { animatedProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(50)),
                    color = statusColor,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    strokeCap = StrokeCap.Round
                )

                if (daysRemaining > 0 && MoneyMath.isPositive(deltaSafeRemaining(budgetLimit, spent))) {
                    val safeDaily = MoneyMath.divideSafe(MoneyMath.subtract(budgetLimit, spent), daysRemaining)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${strings.budgetSafeDaily}: ${formatMoneyMaybeMasked(safeDaily, currency, masked, language = language)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "${localizeDigits(daysRemaining.toString(), language)} ${strings.daysLeftSuffix}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun WalletBalancesStrip(
    wallets: List<WalletBalanceSummary>,
    currency: AppCurrency,
    strings: AppStrings,
    masked: Boolean,
    modifier: Modifier = Modifier,
    language: AppLanguage = AppLanguage.EN
) {
    val extended = LocalLedgerColors.current
    val ordered = remember(wallets) {
        wallets.sortedByDescending { !MoneyMath.isZero(it.income) || !MoneyMath.isZero(it.expense) }
    }
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = strings.walletBalancesTitle,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onBackground
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ordered.forEach { wallet ->
                val isNegative = MoneyMath.isNegative(wallet.netBalance)
                Surface(
                    modifier = Modifier.width(126.dp),
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, extended.cardBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = paymentIcon(wallet.method),
                                contentDescription = strings.paymentLabel(wallet.method),
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Text(
                            text = strings.paymentLabel(wallet.method),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = formatMoneyMaybeMasked(wallet.netBalance, currency, masked, language = language),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (!isNegative) MaterialTheme.colorScheme.onSurface else extended.expense,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun TodaySummaryStrip(
    todayIncome: Double,
    todayExpense: Double,
    todayCount: Int,
    currency: AppCurrency,
    strings: AppStrings,
    masked: Boolean,
    language: AppLanguage,
    modifier: Modifier = Modifier
) {
    val extended = LocalLedgerColors.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, extended.cardBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Today,
                        contentDescription = strings.todaySummaryTitle,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Column {
                    Text(
                        text = strings.todaySummaryTitle,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${localizeDigits(todayCount.toString(), language)} ${strings.todayEntriesSuffix}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = formatMoneyMaybeMasked(todayIncome, currency, masked, showSign = !masked, isPositive = true, language = language),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = extended.income
                )
                Text(
                    text = formatMoneyMaybeMasked(todayExpense, currency, masked, showSign = !masked, isPositive = false, language = language),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = extended.expense
                )
            }
        }
    }
}

@Composable
fun SavingsGoalCard(
    goalName: String,
    goalTarget: Double,
    savedAmount: Double,
    currency: AppCurrency,
    strings: AppStrings,
    masked: Boolean,
    language: AppLanguage,
    onEditGoal: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extended = LocalLedgerColors.current
    val hasGoal = MoneyMath.isPositive(goalTarget)
    val ratio = if (hasGoal) MoneyMath.ratio(savedAmount, goalTarget) else 0f
    val animatedProgress by animateFloatAsState(
        targetValue = ratio,
        animationSpec = tween(durationMillis = 550, easing = FastOutSlowInEasing),
        label = "savingsGoalProgress"
    )
    val isReached = hasGoal && ratio >= 1f

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, extended.cardBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Savings,
                            contentDescription = strings.savingsGoalTitle,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column {
                        Text(
                            text = if (goalName.isNotBlank()) goalName else strings.savingsGoalTitle,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (hasGoal) {
                            Text(
                                text = if (isReached) strings.savingsGoalReached
                                else localizeDigits("${(ratio * 100f).roundToInt()}%", language),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isReached) extended.income else MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
                TextButton(
                    onClick = onEditGoal,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.tapMotion().testTag("edit_savings_goal_button")
                ) {
                    Text(if (hasGoal) strings.editSavingsGoal else strings.setSavingsGoal)
                }
            }

            if (!hasGoal) {
                Text(
                    text = strings.savingsGoalHint,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Text(
                        text = "${formatMoneyMaybeMasked(savedAmount, currency, masked, language = language)} / ${formatMoneyMaybeMasked(goalTarget, currency, masked, language = language)}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    val remaining = MoneyMath.subtract(goalTarget, savedAmount)
                    if (MoneyMath.isPositive(remaining)) {
                        Text(
                            text = "${formatMoneyMaybeMasked(remaining, currency, masked, language = language)} ${strings.budgetRemaining}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                LinearProgressIndicator(
                    progress = { animatedProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(9.dp)
                        .clip(RoundedCornerShape(50)),
                    color = if (isReached) extended.income else MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    strokeCap = StrokeCap.Round
                )
            }
        }
    }
}

private fun deltaSafeRemaining(budget: Double, spent: Double): Double =
    MoneyMath.subtract(budget, spent)

@Composable
fun SmartInsightsRow(
    dailyAverageExpense: Double,
    expenseChangePercent: Double?,
    currency: AppCurrency,
    strings: AppStrings,
    masked: Boolean,
    modifier: Modifier = Modifier,
    language: AppLanguage = AppLanguage.EN
) {
    val extended = LocalLedgerColors.current
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Surface(
            modifier = Modifier.weight(1f),
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, extended.cardBorder)
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Insights,
                        contentDescription = strings.dailyAvgSpend,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Column {
                    Text(
                        text = strings.dailyAvgSpend,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = formatMoneyMaybeMasked(dailyAverageExpense, currency, masked, language = language),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1
                    )
                }
            }
        }

        val change = expenseChangePercent
        val isLower = (change ?: 0.0) <= 0.0
        val trendColor = when {
            change == null -> MaterialTheme.colorScheme.onSurfaceVariant
            isLower -> extended.income
            else -> extended.expense
        }
        val trendBg = when {
            change == null -> MaterialTheme.colorScheme.surfaceVariant
            isLower -> extended.incomeContainer.copy(alpha = 0.6f)
            else -> extended.expenseContainer.copy(alpha = 0.6f)
        }
        val trendIcon = when {
            change == null -> Icons.Outlined.RemoveCircleOutline
            isLower -> Icons.Outlined.TrendingDown
            else -> Icons.Outlined.TrendingUp
        }

        Surface(
            modifier = Modifier.weight(1f),
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, extended.cardBorder)
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(trendBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = trendIcon,
                        contentDescription = strings.vsLastMonth,
                        tint = trendColor,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Column {
                    Text(
                        text = strings.vsLastMonth,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (change == null) {
                            strings.firstMonthData
                        } else {
                            val sign = if (change > 0) "+" else ""
                            localizeDigits("$sign${change.roundToInt()}%", language)
                        },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = trendColor,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
fun MonthlyCashflowBarChart(
    trends: List<MonthlyTrendPoint>,
    strings: AppStrings,
    modifier: Modifier = Modifier
) {
    val extended = LocalLedgerColors.current
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
    val selectedBg = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
    val incomeColor = extended.income
    val expenseColor = extended.expense

    var revealed by remember { mutableStateOf(false) }
    LaunchedEffect(trends) {
        revealed = true
    }
    val animFactor by animateFloatAsState(
        targetValue = if (revealed) 1f else 0f,
        animationSpec = tween(durationMillis = 600, easing = FastOutSlowInEasing),
        label = "cashflowBars"
    )

    val maxAmount = remember(trends) {
        trends.maxOfOrNull { maxOf(it.income, it.expense) }?.coerceAtLeast(1.0) ?: 1.0
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, extended.cardBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = strings.cashflowTrendTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = strings.sixMonthOverview,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ChartLegendDot(color = incomeColor, label = strings.incomeShort)
                    ChartLegendDot(color = expenseColor, label = strings.expenseShort)
                }
            }

            if (trends.isEmpty()) {
                Text(
                    text = strings.noSpendingData,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(148.dp)
                ) {
                    val slotWidth = size.width / trends.size.toFloat()
                    val chartBottom = size.height - 6.dp.toPx()
                    val chartTop = 8.dp.toPx()
                    val chartHeight = (chartBottom - chartTop).coerceAtLeast(1f)
                    val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)

                    // Subtle horizontal dashed gridlines
                    listOf(0f, 0.5f, 1f).forEach { fraction ->
                        val y = chartBottom - (chartHeight * fraction)
                        drawLine(
                            color = gridColor,
                            start = Offset(0f, y),
                            end = Offset(size.width, y),
                            strokeWidth = if (fraction == 0f) 1.5.dp.toPx() else 1.dp.toPx(),
                            pathEffect = if (fraction == 0f) null else dashEffect
                        )
                    }

                    val barWidth = (slotWidth * 0.27f).coerceAtMost(14.dp.toPx())
                    val pairGap = 4.dp.toPx()

                    trends.forEachIndexed { index, point ->
                        val slotLeft = index * slotWidth
                        if (point.isSelected) {
                            drawRoundRect(
                                color = selectedBg,
                                topLeft = Offset(slotLeft + 3.dp.toPx(), 0f),
                                size = Size(slotWidth - 6.dp.toPx(), chartBottom),
                                cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx())
                            )
                        }
                        val centerX = slotLeft + slotWidth / 2f

                        val incHeight = ((point.income / maxAmount).toFloat().coerceIn(0f, 1f)) * chartHeight * animFactor
                        if (incHeight > 0f) {
                            drawRoundRect(
                                color = incomeColor,
                                topLeft = Offset(centerX - pairGap / 2f - barWidth, chartBottom - incHeight),
                                size = Size(barWidth, incHeight.coerceAtLeast(4.dp.toPx())),
                                cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx())
                            )
                        }

                        val expHeight = ((point.expense / maxAmount).toFloat().coerceIn(0f, 1f)) * chartHeight * animFactor
                        if (expHeight > 0f) {
                            drawRoundRect(
                                color = expenseColor,
                                topLeft = Offset(centerX + pairGap / 2f, chartBottom - expHeight),
                                size = Size(barWidth, expHeight.coerceAtLeast(4.dp.toPx())),
                                cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx())
                            )
                        }
                    }
                }

                Row(modifier = Modifier.fillMaxWidth()) {
                    trends.forEach { point ->
                        Text(
                            text = point.shortLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (point.isSelected) FontWeight.Bold else FontWeight.Normal,
                            color = if (point.isSelected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChartLegendDot(
    color: Color,
    label: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
