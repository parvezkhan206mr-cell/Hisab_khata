package com.example.i18n

import com.example.model.AppCurrency
import com.example.model.AppLanguage
import com.example.model.MoneyMath
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val banglaDigits = charArrayOf('০', '১', '২', '৩', '৪', '৫', '৬', '৭', '৮', '৯')

fun localizeDigits(input: String, language: AppLanguage): String {
    if (language != AppLanguage.BN) return input
    val sb = StringBuilder(input.length)
    for (ch in input) {
        if (ch in '0'..'9') {
            sb.append(banglaDigits[ch - '0'])
        } else {
            sb.append(ch)
        }
    }
    return sb.toString()
}

// DecimalFormat is mutable. Keep one pair per worker, never share between threads.
private val moneyFormats = object : ThreadLocal<Pair<DecimalFormat, DecimalFormat>>() {
    override fun initialValue(): Pair<DecimalFormat, DecimalFormat> {
        val symbols = DecimalFormatSymbols(Locale.US)
        return DecimalFormat("#,##0", symbols) to DecimalFormat("#,##0.00", symbols)
    }
}

fun formatMoney(
    amount: Double,
    currency: AppCurrency,
    showSign: Boolean = false,
    isPositive: Boolean = true,
    language: AppLanguage = AppLanguage.EN
): String {
    val decimal = MoneyMath.fromDouble(amount).abs()
    val isWhole = decimal.stripTrailingZeros().scale() <= 0
    val formats = checkNotNull(moneyFormats.get())
    val formatter = if (isWhole) formats.first else formats.second
    val formatted = localizeDigits(formatter.format(decimal), language)
    val prefix = when {
        showSign -> if (isPositive) "+" else "-"
        MoneyMath.isNegative(amount) -> "-"
        else -> ""
    }
    return "$prefix${currency.symbol}$formatted"
}

fun formatShortDate(millis: Long, strings: AppStrings, language: AppLanguage): String {
    val target = Calendar.getInstance().apply { timeInMillis = millis }
    val today = Calendar.getInstance()
    val yesterday = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }

    if (isSameDay(target, today)) return strings.today
    if (isSameDay(target, yesterday)) return strings.yesterday

    val locale = if (language == AppLanguage.BN) Locale.forLanguageTag("bn-BD") else Locale.ENGLISH
    val sdf = SimpleDateFormat("d MMM yyyy", locale)
    return localizeDigits(sdf.format(Date(millis)), language)
}

fun formatDateTime(millis: Long, language: AppLanguage): String {
    val locale = if (language == AppLanguage.BN) Locale.forLanguageTag("bn-BD") else Locale.ENGLISH
    return localizeDigits(SimpleDateFormat("d MMM yyyy, h:mm a", locale).format(Date(millis)), language)
}

fun formatCompactDate(millis: Long, language: AppLanguage): String {
    val locale = if (language == AppLanguage.BN) Locale.forLanguageTag("bn-BD") else Locale.ENGLISH
    return localizeDigits(SimpleDateFormat("d MMM", locale).format(Date(millis)), language)
}

fun formatMonthYear(year: Int, monthZeroBased: Int, language: AppLanguage): String {
    val cal = Calendar.getInstance().apply {
        set(Calendar.YEAR, year)
        set(Calendar.MONTH, monthZeroBased)
        set(Calendar.DAY_OF_MONTH, 1)
    }
    val locale = if (language == AppLanguage.BN) Locale.forLanguageTag("bn-BD") else Locale.ENGLISH
    return localizeDigits(SimpleDateFormat("MMMM yyyy", locale).format(cal.time), language)
}

fun formatYearLabel(year: Int, language: AppLanguage): String =
    localizeDigits(year.toString(), language)

fun isSameDay(a: Calendar, b: Calendar): Boolean {
    return a.get(Calendar.YEAR) == b.get(Calendar.YEAR) &&
        a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)
}

fun monthBoundsMillis(year: Int, monthZeroBased: Int): Pair<Long, Long> {
    val start = Calendar.getInstance().apply {
        set(Calendar.YEAR, year)
        set(Calendar.MONTH, monthZeroBased)
        set(Calendar.DAY_OF_MONTH, 1)
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    val end = (start.clone() as Calendar).apply {
        add(Calendar.MONTH, 1)
        add(Calendar.MILLISECOND, -1)
    }
    return start.timeInMillis to end.timeInMillis
}

fun yearBoundsMillis(year: Int): Pair<Long, Long> {
    val start = Calendar.getInstance().apply {
        set(Calendar.YEAR, year)
        set(Calendar.MONTH, Calendar.JANUARY)
        set(Calendar.DAY_OF_MONTH, 1)
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    val end = (start.clone() as Calendar).apply {
        add(Calendar.YEAR, 1)
        add(Calendar.MILLISECOND, -1)
    }
    return start.timeInMillis to end.timeInMillis
}

fun startOfDayMillis(millis: Long): Long {
    val cal = Calendar.getInstance().apply {
        timeInMillis = millis
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    return cal.timeInMillis
}

fun endOfDayMillis(millis: Long): Long {
    val cal = Calendar.getInstance().apply {
        timeInMillis = millis
        set(Calendar.HOUR_OF_DAY, 23)
        set(Calendar.MINUTE, 59)
        set(Calendar.SECOND, 59)
        set(Calendar.MILLISECOND, 999)
    }
    return cal.timeInMillis
}

fun normalizeDigits(input: String): String {
    val sb = StringBuilder(input.length)
    for (ch in input) {
        val bnIndex = banglaDigits.indexOf(ch)
        if (bnIndex >= 0) {
            sb.append(('0'.code + bnIndex).toChar())
        } else {
            sb.append(ch)
        }
    }
    return sb.toString()
}

fun sanitizeAmountInput(raw: String): String {
    val normalized = normalizeDigits(raw)
    val sb = StringBuilder(normalized.length)
    var hasDot = false
    var decimals = 0
    for (ch in normalized) {
        when {
            ch in '0'..'9' -> {
                if (!hasDot || decimals < 2) {
                    sb.append(ch)
                    if (hasDot) decimals++
                }
            }
            ch == '.' && !hasDot -> {
                sb.append(ch)
                hasDot = true
            }
        }
    }
    return sb.toString()
}

fun parseAmountInput(raw: String): Double? {
    val cleaned = sanitizeAmountInput(raw)
    val value = cleaned.toDoubleOrNull() ?: return null
    return if (value.isFinite() && value > 0.0 && value <= 1_000_000_000.0) {
        MoneyMath.toDouble(MoneyMath.fromDouble(value))
    } else null
}

fun formatSyncTime(millis: Long, language: AppLanguage): String {
    val locale = if (language == AppLanguage.BN) Locale.forLanguageTag("bn-BD") else Locale.ENGLISH
    return localizeDigits(SimpleDateFormat("d MMM, h:mm a", locale).format(Date(millis)), language)
}

fun formatShortMonth(year: Int, monthZeroBased: Int, language: AppLanguage): String {
    val cal = Calendar.getInstance().apply {
        set(Calendar.YEAR, year)
        set(Calendar.MONTH, monthZeroBased)
        set(Calendar.DAY_OF_MONTH, 1)
    }
    val locale = if (language == AppLanguage.BN) Locale.forLanguageTag("bn-BD") else Locale.ENGLISH
    return SimpleDateFormat("MMM", locale).format(cal.time)
}

fun formatMoneyMaybeMasked(
    amount: Double,
    currency: AppCurrency,
    masked: Boolean,
    showSign: Boolean = false,
    isPositive: Boolean = true,
    language: AppLanguage = AppLanguage.EN
): String {
    return if (masked) "${currency.symbol}•••••" else formatMoney(amount, currency, showSign, isPositive, language)
}
