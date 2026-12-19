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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Handshake
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.RemoveCircleOutline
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
import com.example.model.AppCurrency
import com.example.model.MonthlyTrendPoint
import com.example.model.WalletBalanceSummary
import com.example.ui.theme.LocalLedgerColors
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun QuickActionsRow(
    strings: AppStrings,
    onQuickIncome: () -> Unit,
    onQuickExpense: () -> Unit,
    onQuickDue: () -> Unit,
    onExportCsv: () -> Unit,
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
            icon = Icons.Outlined.FileDownload,
            tint = MaterialTheme.colorScheme.primary,
            container = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
            testTag = "quick_action_csv",
            onClick = onExportCsv,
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
            .clickable(onClick = onClick)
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
    modifier: Modifier = Modifier
) {
    val extended = LocalLedgerColors.current
    val hasBudget = budgetLimit > 0.0
    val rawRatio = if (hasBudget) (spent / budgetLimit).toFloat().coerceAtLeast(0f) else 0f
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
                    modifier = Modifier.testTag("edit_budget_button")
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
                        text = "${formatMoneyMaybeMasked(spent, currency, masked)} / ${formatMoneyMaybeMasked(budgetLimit, currency, masked)}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    val delta = budgetLimit - spent
                    Text(
                        text = if (delta >= 0) {
                            "${formatMoneyMaybeMasked(delta, currency, masked)} ${strings.budgetRemaining}"
                        } else {
                            "${strings.budgetOverBy} ${formatMoneyMaybeMasked(abs(delta), currency, masked)}"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (delta >= 0) extended.income else extended.expense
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

                if (daysRemaining > 0 && budgetLimit > spent) {
                    val safeDaily = (budgetLimit - spent) / daysRemaining.toDouble()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${strings.budgetSafeDaily}: ${formatMoneyMaybeMasked(safeDaily, currency, masked)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "$daysRemaining ${strings.daysLeftSuffix}",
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
    modifier: Modifier = Modifier
) {
    val extended = LocalLedgerColors.current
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
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            wallets.forEach { wallet ->
                val isPositive = wallet.netBalance >= 0
                Surface(
                    modifier = Modifier.weight(1f),
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, extended.cardBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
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
                            text = formatMoneyMaybeMasked(wallet.netBalance, currency, masked),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isPositive) MaterialTheme.colorScheme.onSurface else extended.expense,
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
fun SmartInsightsRow(
    dailyAverageExpense: Double,
    expenseChangePercent: Double?,
    currency: AppCurrency,
    strings: AppStrings,
    masked: Boolean,
    modifier: Modifier = Modifier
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
                        text = formatMoneyMaybeMasked(dailyAverageExpense, currency, masked),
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
                            "$sign${change.roundToInt()}%"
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
