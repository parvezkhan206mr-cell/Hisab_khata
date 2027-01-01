package com.example.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import kotlinx.coroutines.CancellationException
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.example.ui.components.tapMotion
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.components.AppLoading
import com.example.data.StatementData
import com.example.data.StatementPeriod
import com.example.data.StatementPngGenerator
import com.example.i18n.AppStrings
import com.example.i18n.endOfDayMillis
import com.example.i18n.formatCompactDate
import com.example.i18n.formatMonthYear
import com.example.i18n.formatShortDate
import com.example.i18n.monthBoundsMillis
import com.example.i18n.startOfDayMillis
import com.example.model.AccountScope
import com.example.model.AppCurrency
import com.example.model.AppLanguage
import com.example.model.MoneyMath
import com.example.model.TransactionCategory
import com.example.model.TransactionDoc
import com.example.model.TransactionType
import com.example.ui.theme.LocalLedgerColors
import java.util.Calendar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatementSheet(
    transactions: List<TransactionDoc>,
    totalReceivable: Double,
    totalPayable: Double,
    accountName: String,
    accountEmail: String,
    scope: AccountScope,
    strings: AppStrings,
    language: AppLanguage,
    currency: AppCurrency,
    saving: Boolean,
    onSavePng: (Bitmap, String) -> Unit,
    onSharePng: (Bitmap, String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var period by remember { mutableStateOf(StatementPeriod.MONTHLY) }
    var customStart by remember {
        mutableStateOf(
            Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -29) }.timeInMillis
        )
    }
    var customEnd by remember { mutableStateOf(System.currentTimeMillis()) }
    var showDatePicker by remember { mutableStateOf(false) }

    val (rangeStart, rangeEnd, rangeLabel, titleLabel) = remember(period, customStart, customEnd, language) {
        val now = Calendar.getInstance()
        when (period) {
            StatementPeriod.DAILY -> {
                val start = startOfDayMillis(now.timeInMillis)
                val end = endOfDayMillis(now.timeInMillis)
                StatementWindow(
                    start,
                    end,
                    formatShortDate(now.timeInMillis, strings, language),
                    strings.statementDailyTitle
                )
            }
            StatementPeriod.WEEKLY -> {
                val weekStartCal = (now.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -6) }
                val start = startOfDayMillis(weekStartCal.timeInMillis)
                val end = endOfDayMillis(now.timeInMillis)
                val label = "${formatCompactDate(start, language)} – ${formatCompactDate(end, language)}"
                StatementWindow(start, end, label, strings.statementWeeklyTitle)
            }
            StatementPeriod.MONTHLY -> {
                val year = now.get(Calendar.YEAR)
                val month = now.get(Calendar.MONTH)
                val (start, end) = monthBoundsMillis(year, month)
                StatementWindow(start, end, formatMonthYear(year, month, language), strings.statementMonthlyTitle)
            }
            StatementPeriod.CUSTOM -> {
                val s = startOfDayMillis(minOf(customStart, customEnd))
                val e = endOfDayMillis(maxOf(customStart, customEnd))
                val label = "${formatCompactDate(s, language)} – ${formatCompactDate(e, language)}"
                StatementWindow(s, e, label, strings.statementCustomTitle)
            }
        }
    }

    // A changed range/book must never expose the previous preview to Save or Share.
    val request = remember(transactions, accountName, accountEmail, rangeStart, rangeEnd,
        totalReceivable, totalPayable, scope, rangeLabel, titleLabel, language, currency) { Any() }
    var previewBitmap by remember(request) { mutableStateOf<Bitmap?>(null) }
    var rendering by remember(request) { mutableStateOf(true) }

    LaunchedEffect(request) {
        try {
            previewBitmap = withContext(Dispatchers.Default) {
                val openingAcc = MoneyMath.Accumulator()
                val openingExpAcc = MoneyMath.Accumulator()
                val incomeAcc = MoneyMath.Accumulator()
                val expenseAcc = MoneyMath.Accumulator()
                val catAcc = mutableMapOf<TransactionCategory, MoneyMath.Accumulator>()
                val scoped = mutableListOf<TransactionDoc>()

                for (tx in transactions) {
                    if (tx.parsedScope() != scope) continue
                    val isIncome = tx.parsedType() == TransactionType.INCOME
                    when {
                        tx.dateMillis < rangeStart -> {
                            if (isIncome) openingAcc.add(tx.amount) else openingExpAcc.add(tx.amount)
                        }
                        tx.dateMillis in rangeStart..rangeEnd -> {
                            scoped.add(tx)
                            if (isIncome) {
                                incomeAcc.add(tx.amount)
                            } else {
                                expenseAcc.add(tx.amount)
                                catAcc.getOrPut(tx.parsedCategory()) { MoneyMath.Accumulator() }.add(tx.amount)
                            }
                        }
                    }
                }
                val opening = MoneyMath.subtract(openingAcc.value(), openingExpAcc.value())
                val inc = incomeAcc.value()
                val exp = expenseAcc.value()
                val closing = MoneyMath.subtract(MoneyMath.add(opening, inc), exp)
                val categories = catAcc.entries
                    .map { it.key to it.value.value() }
                    .sortedByDescending { it.second }

                val statementData = StatementData(
                    title = titleLabel,
                    dateRangeLabel = rangeLabel,
                    accountName = accountName,
                    accountEmail = accountEmail,
                    scope = scope,
                    openingBalance = opening,
                    totalIncome = inc,
                    totalExpense = exp,
                    closingBalance = closing,
                    totalReceivable = totalReceivable,
                    totalPayable = totalPayable,
                    categoryBreakdown = categories,
                    transactions = scoped.sortedByDescending { it.dateMillis }
                )
                StatementPngGenerator.renderStatement(context, statementData, strings, language, currency)
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            previewBitmap = null
        } finally {
            rendering = false
        }
    }

    val filePrefix = "HisabKhata_${period.name.lowercase()}_${scope.name.lowercase()}"

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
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
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = strings.statementSheetTitle,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${strings.bookName(scope)} · PNG",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                IconButton(modifier = Modifier.tapMotion(), onClick = onDismiss) {
                    Icon(Icons.Outlined.Close, contentDescription = strings.cancel)
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = period == StatementPeriod.DAILY,
                    onClick = { period = StatementPeriod.DAILY },
                    label = { Text(strings.statementDaily) },
                    modifier = Modifier.tapMotion().testTag("statement_period_daily")
                )
                FilterChip(
                    selected = period == StatementPeriod.WEEKLY,
                    onClick = { period = StatementPeriod.WEEKLY },
                    label = { Text(strings.statementWeekly) },
                    modifier = Modifier.tapMotion().testTag("statement_period_weekly")
                )
                FilterChip(
                    selected = period == StatementPeriod.MONTHLY,
                    onClick = { period = StatementPeriod.MONTHLY },
                    label = { Text(strings.statementMonthly) },
                    modifier = Modifier.tapMotion().testTag("statement_period_monthly")
                )
                FilterChip(
                    selected = period == StatementPeriod.CUSTOM,
                    onClick = {
                        period = StatementPeriod.CUSTOM
                        showDatePicker = true
                    },
                    leadingIcon = {
                        Icon(
                            Icons.Outlined.DateRange,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = { Text(strings.customRange) },
                    modifier = Modifier.tapMotion().testTag("statement_period_custom")
                )
            }

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 240.dp, max = 380.dp),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, LocalLedgerColors.current.cardBorder),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
            ) {
                if (!rendering && previewBitmap == null) {
                    Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                        Text(strings.pngExportError)
                    }
                } else if (rendering || saving) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(260.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            AppLoading(72.dp)
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = strings.statementGenerating,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    val bmp = previewBitmap!!
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(8.dp)
                    ) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = strings.statementSheetTitle,
                            contentScale = ContentScale.FillWidth,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.surface)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = { previewBitmap?.let { onSavePng(it, filePrefix) } },
                    enabled = previewBitmap != null && !rendering && !saving,
                    modifier = Modifier.tapMotion(previewBitmap != null && !rendering && !saving)
                        .weight(1f)
                        .testTag("save_statement_png_button")
                ) {
                    Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.savePng)
                }
                Button(
                    onClick = { previewBitmap?.let { onSharePng(it, filePrefix) } },
                    enabled = previewBitmap != null && !rendering && !saving,
                    modifier = Modifier.tapMotion(previewBitmap != null && !rendering && !saving)
                        .weight(1f)
                        .testTag("share_statement_png_button")
                ) {
                    Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.sharePng)
                }
            }
        }
    }

    if (showDatePicker) {
        val pickerState = rememberDateRangePickerState(
            initialSelectedStartDateMillis = customStart,
            initialSelectedEndDateMillis = customEnd
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    modifier = Modifier.tapMotion(),
                    onClick = {
                        val s = pickerState.selectedStartDateMillis
                        val e = pickerState.selectedEndDateMillis
                        if (s != null && e != null) {
                            customStart = s
                            customEnd = e
                        }
                        showDatePicker = false
                    }
                ) { Text(strings.apply) }
            },
            dismissButton = {
                TextButton(modifier = Modifier.tapMotion(), onClick = { showDatePicker = false }) { Text(strings.cancel) }
            }
        ) {
            DateRangePicker(state = pickerState, modifier = Modifier.height(420.dp))
        }
    }
}

private data class StatementWindow(
    val startMillis: Long,
    val endMillis: Long,
    val rangeLabel: String,
    val titleLabel: String
)
