package com.example.data

import com.example.i18n.AppStrings
import com.example.i18n.formatMoney
import com.example.i18n.formatShortDate
import com.example.model.AppCurrency
import com.example.model.AppLanguage
import com.example.model.ContactLedgerSummary
import com.example.model.LedgerDirection
import com.example.model.MoneyMath

/**
 * Formats bilingual ledger reminder/share text. Financial statements are exported
 * strictly as branded PNG images via StatementPngGenerator (no CSV export).
 */
object StatementExporter {

    fun buildContactShareText(
        contact: ContactLedgerSummary,
        strings: AppStrings,
        language: AppLanguage,
        currency: AppCurrency
    ): String {
        val isSettled = MoneyMath.isZero(contact.netBalance)
        val isReceivable = MoneyMath.isPositive(contact.netBalance)
        val netText = formatMoney(MoneyMath.absValue(contact.netBalance), currency, language = language)
        val givenText = formatMoney(contact.totalGiven, currency, language = language)
        val takenText = formatMoney(contact.totalTaken, currency, language = language)

        val sb = StringBuilder()
        if (language == AppLanguage.BN) {
            sb.append("${strings.bookName(contact.scope)} — ${contact.contactName}\n")
            sb.append("━━━━━━━━━━━━━━━━━━\n")
            sb.append("মোট দেওয়া (পাওনা): $givenText\n")
            sb.append("মোট নেওয়া (দেনা): $takenText\n")
            when {
                isSettled -> sb.append("স্থিতি: পরিশোধিত (${currency.symbol}০ বাকি নেই)\n")
                isReceivable -> sb.append("নিট বাকি (আপনার প্রদেয়): $netText\n")
                else -> sb.append("নিট বাকি (আপনি পাবেন): $netText\n")
            }
            if (contact.entries.isNotEmpty()) {
                sb.append("\nসাম্প্রতিক লেনদেন:\n")
                contact.entries.take(5).forEach { entry ->
                    val sign = if (entry.parsedDirection() == LedgerDirection.GIVEN) "দিয়েছি" else "নিয়েছি"
                    val note = if (entry.note.isNotBlank()) " — ${entry.note}" else ""
                    sb.append(
                        "• ${formatShortDate(entry.dateMillis, strings, language)}: $sign " +
                            "${formatMoney(entry.amount, currency, language = language)}$note\n"
                    )
                }
            }
            sb.append("\n— হিসাবখাতা অ্যাপ থেকে পাঠানো")
        } else {
            sb.append("${strings.bookName(contact.scope)} — ${contact.contactName}\n")
            sb.append("━━━━━━━━━━━━━━━━━━\n")
            sb.append("Total Given: $givenText\n")
            sb.append("Total Taken: $takenText\n")
            when {
                isSettled -> sb.append("Status: All Settled\n")
                isReceivable -> sb.append("Net Receivable (Due to me): $netText\n")
                else -> sb.append("Net Payable (I owe you): $netText\n")
            }
            if (contact.entries.isNotEmpty()) {
                sb.append("\nRecent Entries:\n")
                contact.entries.take(5).forEach { entry ->
                    val label = if (entry.parsedDirection() == LedgerDirection.GIVEN) "Given" else "Taken"
                    val note = if (entry.note.isNotBlank()) " — ${entry.note}" else ""
                    sb.append(
                        "• ${formatShortDate(entry.dateMillis, strings, language)}: $label " +
                            "${formatMoney(entry.amount, currency, language = language)}$note\n"
                    )
                }
            }
            sb.append("\n— Sent via HisabKhata")
        }
        return sb.toString()
    }
}
