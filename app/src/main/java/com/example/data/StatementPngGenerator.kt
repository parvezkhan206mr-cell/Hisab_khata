package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import com.example.R
import com.example.i18n.AppStrings
import com.example.i18n.formatCompactDate
import com.example.i18n.formatDateTime
import com.example.i18n.formatMoney
import com.example.i18n.formatShortDate
import com.example.i18n.localizeDigits
import com.example.model.AccountScope
import com.example.model.AppCurrency
import com.example.model.AppLanguage
import com.example.model.BusinessTotals
import com.example.model.ContactLedgerSummary
import com.example.model.LedgerDirection
import com.example.model.MoneyMath
import com.example.model.TransactionCategory
import com.example.model.TransactionDoc
import com.example.model.TransactionType
import com.example.model.settlementEntryId
import java.io.File
import java.io.FileOutputStream

enum class StatementPeriod {
    DAILY,
    WEEKLY,
    MONTHLY,
    CUSTOM
}

data class StatementData(
    val title: String,
    val dateRangeLabel: String,
    val accountName: String,
    val accountEmail: String,
    val scope: AccountScope,
    val openingBalance: Double,
    val totalIncome: Double,
    val totalExpense: Double,
    val closingBalance: Double,
    val totalReceivable: Double,
    val totalPayable: Double,
    val categoryBreakdown: List<Pair<TransactionCategory, Double>>,
    val transactions: List<TransactionDoc>,
    val generatedAtMillis: Long = System.currentTimeMillis()
)

/**
 * Generates high-resolution, branded PNG financial statements with Bengali Unicode
 * shaping via StaticLayout. PNG is the sole supported statement export format.
 */
object StatementPngGenerator {
    private const val WIDTH = 1080
    private const val PADDING = 48f
    private const val CONTENT_WIDTH = WIDTH - PADDING * 2
    private const val MAX_RENDERED_ROWS = 60

    private const val COLOR_BRAND_DARK = 0xFF063D2C.toInt()
    private const val COLOR_BRAND_PRIMARY = 0xFF0C563F.toInt()
    private const val COLOR_BRAND_ACCENT = 0xFF059669.toInt()
    private const val COLOR_BG = 0xFFF4F6F8.toInt()
    private const val COLOR_CARD = 0xFFFFFFFF.toInt()
    private const val COLOR_BORDER = 0xFFE2E8F0.toInt()
    private const val COLOR_INK = 0xFF0F172A.toInt()
    private const val COLOR_MUTED = 0xFF64748B.toInt()
    private const val COLOR_INCOME = 0xFF059669.toInt()
    private const val COLOR_INCOME_BG = 0xFFECFDF5.toInt()
    private const val COLOR_EXPENSE = 0xFFE11D48.toInt()
    private const val COLOR_EXPENSE_BG = 0xFFFFF1F2.toInt()
    private const val COLOR_AMBER = 0xFFB45309.toInt()
    private const val COLOR_AMBER_BG = 0xFFFFFBEB.toInt()
    private const val COLOR_ROW_ALT = 0xFFF8FAFC.toInt()

    private val CATEGORY_PALETTE = mapOf(
        TransactionCategory.FOOD to 0xFFEA580C.toInt(),
        TransactionCategory.TRANSPORT to 0xFF0284C7.toInt(),
        TransactionCategory.RENT_BILLS to 0xFF7C3AED.toInt(),
        TransactionCategory.SHOPPING to 0xFFDB2777.toInt(),
        TransactionCategory.HEALTH to 0xFF0D9488.toInt(),
        TransactionCategory.SALARY_FREELANCE to 0xFF059669.toInt(),
        TransactionCategory.SALES to 0xFF10B981.toInt(),
        TransactionCategory.INVENTORY to 0xFFD97706.toInt(),
        TransactionCategory.BUSINESS_EXPENSE to 0xFF6366F1.toInt(),
        TransactionCategory.SAVINGS to 0xFF2563EB.toInt(),
        TransactionCategory.OTHER to 0xFF64748B.toInt()
    )

    // Render directly at a phone-friendly size, without allocating a full-height
    // source bitmap plus a scaled copy for long statements.
    private fun statementBitmap(height: Int): Bitmap {
        val outputHeight = minOf(height, 4096)
        return Bitmap.createBitmap(WIDTH * outputHeight / height, outputHeight, Bitmap.Config.ARGB_8888)
    }

    fun renderStatement(
        context: Context,
        data: StatementData,
        strings: AppStrings,
        language: AppLanguage,
        currency: AppCurrency
    ): Bitmap {
        val visibleRows = data.transactions.take(MAX_RENDERED_ROWS)
        val overflowCount = (data.transactions.size - visibleRows.size).coerceAtLeast(0)
        val topCategories = data.categoryBreakdown.take(6)

        val headerHeight = 250
        val summaryHeight = if (data.scope == AccountScope.BUSINESS) 468 else 310
        val categorySectionHeight = if (topCategories.isEmpty()) 0 else 86 + topCategories.size * 58
        val tableHeaderHeight = 104
        val rowHeight = 76
        val emptyRowHeight = if (visibleRows.isEmpty()) 96 else 0
        val overflowHeight = if (overflowCount > 0) 48 else 0
        val footerHeight = 112

        val totalHeight = (
            headerHeight + 28 +
                summaryHeight + 24 +
                (if (categorySectionHeight > 0) categorySectionHeight + 24 else 0) +
                tableHeaderHeight + visibleRows.size * rowHeight + emptyRowHeight + overflowHeight +
                28 + footerHeight
            ).coerceIn(920, 6200)

        val bitmap = statementBitmap(totalHeight)
        val canvas = Canvas(bitmap).apply {
            scale(bitmap.width.toFloat() / WIDTH, bitmap.height.toFloat() / totalHeight)
        }
        canvas.drawColor(COLOR_BG)

        drawHeader(
            context = context,
            canvas = canvas,
            height = headerHeight.toFloat(),
            title = data.title,
            subtitle = data.dateRangeLabel,
            accountLine = buildAccountLine(data, language),
            scopeBadge = if (language == AppLanguage.BN) data.scope.labelBn else data.scope.labelEn,
            generatedText = formatDateTime(data.generatedAtMillis, language)
        )

        var y = headerHeight + 28f

        // 2x3 summary grid (Opening, Income, Expense, Closing, Receivable, Payable)
        y = drawSummaryGrid(canvas, y, data, strings, language, currency)
        if (data.scope == AccountScope.BUSINESS) {
            val totals = BusinessTotals.from(data.transactions)
            val width = (CONTENT_WIDTH - 32f) / 3f
            val rows = listOf(
                strings.quickSale to totals.sales,
                strings.stockPurchases to totals.purchases,
                strings.otherSpending to totals.otherExpenses
            )
            rows.forEachIndexed { index, (label, amount) ->
                drawStatCard(
                    canvas, PADDING + index * (width + 16f), y + 16f, width, 142f, label,
                    formatMoney(amount, currency, language = language),
                    if (index == 0) COLOR_INCOME else COLOR_EXPENSE, COLOR_CARD
                )
            }
            y += 158f
        }
        y += 24f

        // Expense category breakdown
        if (topCategories.isNotEmpty()) {
            y = drawCategoryBreakdown(canvas, y, topCategories, data.totalExpense, strings, language, currency)
            y += 24f
        }

        // Transactions table
        y = drawTransactionsTable(canvas, y, visibleRows, overflowCount, strings, language, currency)

        // Footer
        drawFooter(
            canvas = canvas,
            topY = (totalHeight - footerHeight).toFloat(),
            strings = strings,
            language = language,
            generatedAtMillis = data.generatedAtMillis
        )
        return bitmap
    }

    fun renderContactStatement(
        context: Context,
        contact: ContactLedgerSummary,
        accountName: String,
        strings: AppStrings,
        language: AppLanguage,
        currency: AppCurrency
    ): Bitmap {
        val visibleEntries = contact.entries.take(MAX_RENDERED_ROWS)
        val overflowCount = (contact.entries.size - visibleEntries.size).coerceAtLeast(0)
        val headerHeight = 250
        val summaryHeight = 166
        val tableHeaderHeight = 104
        val rowHeight = 76
        val emptyRowHeight = if (visibleEntries.isEmpty()) 96 else 0
        val overflowHeight = if (overflowCount > 0) 48 else 0
        val footerHeight = 112

        val totalHeight = (
            headerHeight + 28 +
                summaryHeight + 24 +
                tableHeaderHeight + visibleEntries.size * rowHeight + emptyRowHeight + overflowHeight +
                28 + footerHeight
            ).coerceIn(820, 6200)

        val bitmap = statementBitmap(totalHeight)
        val canvas = Canvas(bitmap).apply {
            scale(bitmap.width.toFloat() / WIDTH, bitmap.height.toFloat() / totalHeight)
        }
        canvas.drawColor(COLOR_BG)

        val title = if (language == AppLanguage.BN) {
            "বাকি খাতা স্টেটমেন্ট"
        } else {
            "Ledger Statement"
        }
        val subtitle = buildString {
            append(contact.contactName)
            if (contact.contactPhone.isNotBlank()) append(" • ${contact.contactPhone}")
        }
        val now = System.currentTimeMillis()
        drawHeader(
            context = context,
            canvas = canvas,
            height = headerHeight.toFloat(),
            title = title,
            subtitle = subtitle,
            accountLine = accountName.ifBlank { strings.appTitle },
            scopeBadge = strings.bookName(contact.scope),
            generatedText = formatDateTime(now, language)
        )

        var y = headerHeight + 28f
        val gap = 16f
        val cardWidth = (CONTENT_WIDTH - gap * 2) / 3f
        val cardHeight = 142f
        drawStatCard(
            canvas, PADDING, y, cardWidth, cardHeight,
            strings.totalGiven,
            formatMoney(contact.totalGiven, currency, language = language),
            COLOR_INCOME, COLOR_INCOME_BG
        )
        drawStatCard(
            canvas, PADDING + cardWidth + gap, y, cardWidth, cardHeight,
            strings.totalTaken,
            formatMoney(contact.totalTaken, currency, language = language),
            COLOR_EXPENSE, COLOR_EXPENSE_BG
        )
        val isSettled = MoneyMath.isZero(contact.netBalance)
        val isReceivable = MoneyMath.isPositive(contact.netBalance)
        val netLabel = when {
            isSettled -> strings.settled
            isReceivable -> strings.youWillGet
            else -> strings.youOwe
        }
        val netAccent = when {
            isSettled -> COLOR_MUTED
            isReceivable -> COLOR_INCOME
            else -> COLOR_EXPENSE
        }
        val netBg = when {
            isSettled -> COLOR_ROW_ALT
            isReceivable -> COLOR_INCOME_BG
            else -> COLOR_EXPENSE_BG
        }
        drawStatCard(
            canvas, PADDING + (cardWidth + gap) * 2, y, cardWidth, cardHeight,
            netLabel,
            formatMoney(MoneyMath.absValue(contact.netBalance), currency, language = language),
            netAccent, netBg
        )
        y += summaryHeight + 24f

        val cardTop = y
        val tableHeight = (tableHeaderHeight + visibleEntries.size * rowHeight + emptyRowHeight + overflowHeight).toFloat()
        drawRoundedCard(canvas, PADDING, cardTop, CONTENT_WIDTH, tableHeight)

        val sectionPaint = textPaint(28f, COLOR_INK, bold = true)
        val sectionTitle = if (language == AppLanguage.BN) "লেনদেনের বিবরণ" else "Ledger Entries"
        drawStaticText(canvas, sectionTitle, PADDING + 28f, cardTop + 22f, CONTENT_WIDTH - 56f, sectionPaint)

        val colsY = cardTop + 66f
        val colPaint = textPaint(20f, COLOR_MUTED, bold = true)
        canvas.drawText(strings.dateLabel, PADDING + 28f, colsY + 22f, colPaint)
        canvas.drawText(strings.typeLabel, PADDING + 240f, colsY + 22f, colPaint)
        canvas.drawText(strings.noteLabel.substringBefore(" ("), PADDING + 430f, colsY + 22f, colPaint)
        drawRightAlignedText(canvas, strings.amountLabel, WIDTH - PADDING - 28f, colsY + 22f, colPaint)

        var rowY = cardTop + tableHeaderHeight
        val divider = Paint().apply { color = COLOR_BORDER; strokeWidth = 1f }
        canvas.drawLine(PADDING + 24f, rowY, WIDTH - PADDING - 24f, rowY, divider)

        if (visibleEntries.isEmpty()) {
            val emptyPaint = textPaint(24f, COLOR_MUTED, bold = false)
            drawStaticText(canvas, strings.noContactsYet, PADDING + 28f, rowY + 32f, CONTENT_WIDTH - 56f, emptyPaint, Layout.Alignment.ALIGN_CENTER)
        } else {
            visibleEntries.forEachIndexed { idx, entry ->
                if (idx % 2 == 1) {
                    val alt = Paint().apply { color = COLOR_ROW_ALT }
                    canvas.drawRect(PADDING + 2f, rowY, WIDTH - PADDING - 2f, rowY + rowHeight, alt)
                }
                val isGiven = entry.parsedDirection() == LedgerDirection.GIVEN
                val typeLabel = buildString {
                    append(if (isGiven) strings.receivableLabel else strings.payableLabel)
                    if (entry.settlement) append(" • ${strings.settlementBadge}")
                }
                val dateText = formatShortDate(entry.dateMillis, strings, language)
                val noteText = entry.note.ifBlank { "—" }
                val amountText = formatMoney(
                    entry.amount, currency,
                    showSign = true, isPositive = isGiven, language = language
                )

                drawSingleLine(canvas, dateText, PADDING + 28f, rowY + 25f, 198f, textPaint(21f, COLOR_MUTED))
                drawSingleLine(canvas, typeLabel, PADDING + 240f, rowY + 25f, 180f, textPaint(21f, if (isGiven) COLOR_INCOME else COLOR_EXPENSE, bold = true))
                drawSingleLine(canvas, noteText, PADDING + 430f, rowY + 25f, 330f, textPaint(21f, COLOR_INK))
                drawRightAlignedText(canvas, amountText, WIDTH - PADDING - 28f, rowY + 46f, textPaint(23f, if (isGiven) COLOR_INCOME else COLOR_EXPENSE, bold = true))

                rowY += rowHeight
                canvas.drawLine(PADDING + 24f, rowY, WIDTH - PADDING - 24f, rowY, divider)
            }
        }
        if (overflowCount > 0) {
            val note = if (language == AppLanguage.BN) {
                "+ আরও ${localizeDigits(overflowCount.toString(), language)} টি এন্ট্রি দেখানো হয়নি"
            } else {
                "+ $overflowCount more entries not shown"
            }
            drawStaticText(canvas, note, PADDING + 28f, rowY + 12f, CONTENT_WIDTH - 56f, textPaint(20f, COLOR_MUTED), Layout.Alignment.ALIGN_CENTER)
        }

        drawFooter(canvas, (totalHeight - footerHeight).toFloat(), strings, language, now)
        return bitmap
    }

    fun saveToCacheAndGetUri(context: Context, bitmap: Bitmap, fileNamePrefix: String): Uri {
        val dir = File(context.cacheDir, "statements").apply { mkdirs() }
        // Clean stale cached images older than 12 hours to stay lightweight
        val cutoff = System.currentTimeMillis() - 12 * 60 * 60 * 1000L
        dir.listFiles()?.forEach { file ->
            if (file.lastModified() < cutoff) file.delete()
        }
        val safePrefix = fileNamePrefix.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(40)
        val outFile = File(dir, "${safePrefix}_${System.currentTimeMillis()}.png")
        FileOutputStream(outFile).use { stream ->
            StatementDownload.encode(bitmap, stream)
        }
        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            outFile
        )
    }

    private fun buildAccountLine(data: StatementData, language: AppLanguage): String {
        val parts = buildList {
            if (data.accountName.isNotBlank()) add(data.accountName)
            if (data.accountEmail.isNotBlank()) add(data.accountEmail)
        }
        return if (parts.isNotEmpty()) parts.joinToString(" • ")
        else if (language == AppLanguage.BN) "ব্যক্তিগত হিসাব বিবরণী" else "Financial Account Statement"
    }

    private fun drawHeader(
        context: Context,
        canvas: Canvas,
        height: Float,
        title: String,
        subtitle: String,
        accountLine: String,
        scopeBadge: String,
        generatedText: String
    ) {
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, WIDTH.toFloat(), height,
                intArrayOf(COLOR_BRAND_DARK, COLOR_BRAND_PRIMARY, COLOR_BRAND_ACCENT),
                floatArrayOf(0f, 0.62f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, WIDTH.toFloat(), height, bgPaint)

        // Subtle decorative circles
        val deco = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(26, 255, 255, 255) }
        canvas.drawCircle(WIDTH - 90f, 30f, 130f, deco)
        canvas.drawCircle(WIDTH - 190f, height + 20f, 105f, deco)

        // App Logo inside crisp rounded white container
        val logoBg = RectF(PADDING, 38f, PADDING + 82f, 120f)
        canvas.drawRoundRect(logoBg, 22f, 22f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
        runCatching {
            BitmapFactory.decodeResource(context.resources, R.drawable.ic_hisabkhata_logo,
                BitmapFactory.Options().apply { inScaled = false; inSampleSize = 4 })
        }.getOrNull()?.let { rawLogo ->
            val pad = 8f
            val dest = RectF(logoBg.left + pad, logoBg.top + pad, logoBg.right - pad, logoBg.bottom - pad)
            canvas.drawBitmap(rawLogo, Rect(0, 0, rawLogo.width, rawLogo.height), dest, Paint(Paint.FILTER_BITMAP_FLAG))
            rawLogo.recycle()
        }

        // Brand title next to logo
        drawStaticText(canvas, "Khata 2X", PADDING + 102f, 40f, 520f, textPaint(34f, Color.WHITE, bold = true))
        drawStaticText(canvas, "Personal & Shop", PADDING + 102f, 82f, 520f, textPaint(22f, Color.argb(220, 255, 255, 255)))

        // Scope pill top-right
        val badgePaint = textPaint(20f, COLOR_BRAND_DARK, bold = true)
        val badgeWidth = badgePaint.measureText(scopeBadge) + 38f
        val badgeRect = RectF(WIDTH - PADDING - badgeWidth, 44f, WIDTH - PADDING, 90f)
        canvas.drawRoundRect(badgeRect, 23f, 23f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(235, 255, 255, 255) })
        canvas.drawText(scopeBadge, badgeRect.left + 19f, badgeRect.centerY() + 7f, badgePaint)

        // Statement title & date range
        drawStaticText(canvas, title, PADDING, 140f, CONTENT_WIDTH, textPaint(34f, Color.WHITE, bold = true))
        drawStaticText(canvas, subtitle, PADDING, 184f, CONTENT_WIDTH * 0.62f, textPaint(22f, Color.argb(235, 255, 255, 255)))
        drawRightAlignedText(canvas, generatedText, WIDTH - PADDING, 206f, textPaint(19f, Color.argb(200, 255, 255, 255)))
        drawStaticText(canvas, accountLine, PADDING, 214f, CONTENT_WIDTH * 0.68f, textPaint(19f, Color.argb(205, 255, 255, 255)))
    }

    private fun drawSummaryGrid(
        canvas: Canvas,
        startY: Float,
        data: StatementData,
        strings: AppStrings,
        language: AppLanguage,
        currency: AppCurrency
    ): Float {
        val gap = 16f
        val cardWidth = (CONTENT_WIDTH - gap * 2) / 3f
        val cardHeight = 142f

        val openingLabel = if (language == AppLanguage.BN) "প্রারম্ভিক ব্যালেন্স" else "Opening Balance"
        val closingLabel = if (language == AppLanguage.BN) "সমাপনী ব্যালেন্স" else "Closing Balance"

        drawStatCard(
            canvas, PADDING, startY, cardWidth, cardHeight,
            openingLabel,
            formatMoney(data.openingBalance, currency, language = language),
            COLOR_INK, COLOR_CARD
        )
        drawStatCard(
            canvas, PADDING + cardWidth + gap, startY, cardWidth, cardHeight,
            strings.totalIncome,
            formatMoney(data.totalIncome, currency, language = language),
            COLOR_INCOME, COLOR_INCOME_BG
        )
        drawStatCard(
            canvas, PADDING + (cardWidth + gap) * 2, startY, cardWidth, cardHeight,
            strings.totalExpense,
            formatMoney(data.totalExpense, currency, language = language),
            COLOR_EXPENSE, COLOR_EXPENSE_BG
        )

        val row2Y = startY + cardHeight + gap
        drawStatCard(
            canvas, PADDING, row2Y, cardWidth, cardHeight,
            closingLabel,
            formatMoney(data.closingBalance, currency, language = language),
            COLOR_BRAND_PRIMARY, COLOR_CARD
        )
        drawStatCard(
            canvas, PADDING + cardWidth + gap, row2Y, cardWidth, cardHeight,
            strings.receivableLabel,
            formatMoney(data.totalReceivable, currency, language = language),
            COLOR_INCOME, COLOR_AMBER_BG
        )
        drawStatCard(
            canvas, PADDING + (cardWidth + gap) * 2, row2Y, cardWidth, cardHeight,
            strings.payableLabel,
            formatMoney(data.totalPayable, currency, language = language),
            COLOR_EXPENSE, COLOR_EXPENSE_BG
        )

        return row2Y + cardHeight
    }

    private fun drawStatCard(
        canvas: Canvas,
        x: Float,
        y: Float,
        w: Float,
        h: Float,
        label: String,
        value: String,
        accentColor: Int,
        bgColor: Int
    ) {
        val rect = RectF(x, y, x + w, y + h)
        canvas.drawRoundRect(rect, 22f, 22f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bgColor })
        canvas.drawRoundRect(
            rect, 22f, 22f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_BORDER
                style = Paint.Style.STROKE
                strokeWidth = 2f
            }
        )
        // Top accent bar
        canvas.drawRoundRect(
            RectF(x + 22f, y + 18f, x + 70f, y + 25f),
            4f, 4f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentColor }
        )
        drawSingleLine(canvas, label, x + 22f, y + 40f, w - 44f, textPaint(21f, COLOR_MUTED, bold = true))
        drawSingleLine(canvas, value, x + 22f, y + 78f, w - 44f, textPaint(30f, accentColor, bold = true))
    }

    private fun drawCategoryBreakdown(
        canvas: Canvas,
        startY: Float,
        categories: List<Pair<TransactionCategory, Double>>,
        totalExpense: Double,
        strings: AppStrings,
        language: AppLanguage,
        currency: AppCurrency
    ): Float {
        val cardHeight = 86f + categories.size * 58f
        drawRoundedCard(canvas, PADDING, startY, CONTENT_WIDTH, cardHeight)
        drawStaticText(canvas, strings.spendingByCategory, PADDING + 28f, startY + 22f, CONTENT_WIDTH - 56f, textPaint(28f, COLOR_INK, bold = true))

        var y = startY + 74f
        val barWidth = CONTENT_WIDTH - 56f
        categories.forEach { (category, amount) ->
            val ratio = MoneyMath.ratio(amount, totalExpense)
            val pct = localizeDigits("${(ratio * 100f).toInt()}%", language)
            val catColor = CATEGORY_PALETTE[category] ?: COLOR_MUTED
            val label = "${strings.categoryLabel(category)} ($pct)"
            val amtText = formatMoney(amount, currency, language = language)

            drawSingleLine(canvas, label, PADDING + 28f, y, barWidth * 0.65f, textPaint(22f, COLOR_INK, bold = true))
            drawRightAlignedText(canvas, amtText, WIDTH - PADDING - 28f, y + 21f, textPaint(22f, catColor, bold = true))

            val trackRect = RectF(PADDING + 28f, y + 32f, PADDING + 28f + barWidth, y + 44f)
            canvas.drawRoundRect(trackRect, 6f, 6f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_BG })
            val fillWidth = (barWidth * ratio).coerceAtLeast(10f)
            val fillRect = RectF(PADDING + 28f, y + 32f, PADDING + 28f + fillWidth, y + 44f)
            canvas.drawRoundRect(fillRect, 6f, 6f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = catColor })

            y += 58f
        }
        return startY + cardHeight
    }

    private fun drawTransactionsTable(
        canvas: Canvas,
        startY: Float,
        rows: List<TransactionDoc>,
        overflowCount: Int,
        strings: AppStrings,
        language: AppLanguage,
        currency: AppCurrency
    ): Float {
        val headerHeight = 104f
        val rowHeight = 76f
        val emptyRowHeight = if (rows.isEmpty()) 96f else 0f
        val overflowHeight = if (overflowCount > 0) 48f else 0f
        val totalH = headerHeight + rows.size * rowHeight + emptyRowHeight + overflowHeight

        drawRoundedCard(canvas, PADDING, startY, CONTENT_WIDTH, totalH)

        val countBadge = localizeDigits("(${rows.size + overflowCount})", language)
        val tableTitle = if (language == AppLanguage.BN) "লেনদেনের তালিকা $countBadge" else "Transaction History $countBadge"
        drawStaticText(canvas, tableTitle, PADDING + 28f, startY + 22f, CONTENT_WIDTH - 56f, textPaint(28f, COLOR_INK, bold = true))

        val colsY = startY + 66f
        val colPaint = textPaint(20f, COLOR_MUTED, bold = true)
        canvas.drawText(strings.dateLabel, PADDING + 28f, colsY + 22f, colPaint)
        canvas.drawText(strings.categoryLabel, PADDING + 178f, colsY + 22f, colPaint)
        canvas.drawText(strings.paymentMethodLabel, PADDING + 458f, colsY + 22f, colPaint)
        canvas.drawText(strings.noteLabel.substringBefore(" ("), PADDING + 618f, colsY + 22f, colPaint)
        drawRightAlignedText(canvas, strings.amountLabel, WIDTH - PADDING - 28f, colsY + 22f, colPaint)

        var y = startY + headerHeight
        val divider = Paint().apply { color = COLOR_BORDER; strokeWidth = 1f }
        canvas.drawLine(PADDING + 24f, y, WIDTH - PADDING - 24f, y, divider)

        if (rows.isEmpty()) {
            drawStaticText(
                canvas,
                strings.noTransactionsYet,
                PADDING + 28f,
                y + 32f,
                CONTENT_WIDTH - 56f,
                textPaint(24f, COLOR_MUTED),
                Layout.Alignment.ALIGN_CENTER
            )
            y += emptyRowHeight
        } else {
            rows.forEachIndexed { idx, tx ->
                if (idx % 2 == 1) {
                    canvas.drawRect(PADDING + 2f, y, WIDTH - PADDING - 2f, y + rowHeight, Paint().apply { color = COLOR_ROW_ALT })
                }
                val isIncome = tx.parsedType() == TransactionType.INCOME
                val amtColor = if (isIncome) COLOR_INCOME else COLOR_EXPENSE
                val amtText = formatMoney(tx.amount, currency, showSign = true, isPositive = isIncome, language = language)
                val dateText = formatCompactDate(tx.dateMillis, language)
                val catText = if (tx.settlementEntryId() != null) {
                    if (tx.parsedType() == TransactionType.INCOME) strings.cashIn else strings.cashOut
                } else strings.categoryLabel(tx.parsedCategory())
                val methodText = strings.paymentLabel(tx.parsedPaymentMethod())
                val noteText = tx.note.ifBlank { "—" }

                drawSingleLine(canvas, dateText, PADDING + 28f, y + 25f, 140f, textPaint(21f, COLOR_MUTED))
                drawSingleLine(canvas, catText, PADDING + 178f, y + 25f, 268f, textPaint(21f, COLOR_INK, bold = true))
                drawSingleLine(canvas, methodText, PADDING + 458f, y + 25f, 148f, textPaint(20f, COLOR_MUTED))
                drawSingleLine(canvas, noteText, PADDING + 618f, y + 25f, 178f, textPaint(20f, COLOR_MUTED))
                drawRightAlignedText(canvas, amtText, WIDTH - PADDING - 28f, y + 46f, textPaint(23f, amtColor, bold = true))

                y += rowHeight
                canvas.drawLine(PADDING + 24f, y, WIDTH - PADDING - 24f, y, divider)
            }
        }

        if (overflowCount > 0) {
            val overflowMsg = if (language == AppLanguage.BN) {
                "+ আরও ${localizeDigits(overflowCount.toString(), language)} টি লেনদেন PDF/PNG সীমার কারণে সংক্ষিপ্ত করা হয়েছে"
            } else {
                "+ $overflowCount additional transactions omitted for image readability"
            }
            drawStaticText(canvas, overflowMsg, PADDING + 28f, y + 12f, CONTENT_WIDTH - 56f, textPaint(19f, COLOR_MUTED), Layout.Alignment.ALIGN_CENTER)
            y += overflowHeight
        }
        return y
    }

    private fun drawFooter(
        canvas: Canvas,
        topY: Float,
        strings: AppStrings,
        language: AppLanguage,
        generatedAtMillis: Long
    ) {
        val divider = Paint().apply { color = COLOR_BORDER; strokeWidth = 2f }
        canvas.drawLine(PADDING, topY + 12f, WIDTH - PADDING, topY + 12f, divider)
        val leftMsg = if (language == AppLanguage.BN) {
            "Khata 2X — নিরাপদ ডিজিটাল আর্থিক বিবরণী (PNG)"
        } else {
            "Khata 2X — Verified Financial Statement (PNG)"
        }
        val rightMsg = "${formatDateTime(generatedAtMillis, language)}"
        drawSingleLine(canvas, leftMsg, PADDING, topY + 38f, 620f, textPaint(20f, COLOR_BRAND_PRIMARY, bold = true))
        drawRightAlignedText(canvas, rightMsg, WIDTH - PADDING, topY + 58f, textPaint(19f, COLOR_MUTED))
        drawSingleLine(
            canvas,
            if (language == AppLanguage.BN) "ডেসিমাল-সেফ নির্ভুল হিসাব • ${strings.appSubtitle}" else "Decimal-safe totals • ${strings.appSubtitle}",
            PADDING,
            topY + 68f,
            640f,
            textPaint(18f, COLOR_MUTED)
        )
    }

    private fun drawRoundedCard(canvas: Canvas, x: Float, y: Float, w: Float, h: Float) {
        val rect = RectF(x, y, x + w, y + h)
        canvas.drawRoundRect(rect, 24f, 24f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_CARD })
        canvas.drawRoundRect(
            rect, 24f, 24f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_BORDER
                style = Paint.Style.STROKE
                strokeWidth = 2f
            }
        )
    }

    private fun textPaint(sizePx: Float, color: Int, bold: Boolean = false): TextPaint =
        TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = sizePx
            this.color = color
            typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        }

    private fun drawStaticText(
        canvas: Canvas,
        text: String,
        x: Float,
        y: Float,
        width: Float,
        paint: TextPaint,
        alignment: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL
    ) {
        val safeWidth = width.toInt().coerceAtLeast(1)
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, safeWidth)
            .setAlignment(alignment)
            .setIncludePad(false)
            .build()
        canvas.save()
        canvas.translate(x, y)
        layout.draw(canvas)
        canvas.restore()
    }

    private fun drawSingleLine(
        canvas: Canvas,
        text: String,
        x: Float,
        y: Float,
        maxWidth: Float,
        paint: TextPaint
    ) {
        val ellipsized = android.text.TextUtils.ellipsize(text, paint, maxWidth, android.text.TextUtils.TruncateAt.END).toString()
        drawStaticText(canvas, ellipsized, x, y, maxWidth, paint)
    }

    private fun drawRightAlignedText(
        canvas: Canvas,
        text: String,
        rightX: Float,
        baselineY: Float,
        paint: TextPaint
    ) {
        val w = paint.measureText(text)
        canvas.drawText(text, rightX - w, baselineY, paint)
    }
}
