package com.example.data

import com.example.i18n.AppStrings
import com.example.i18n.formatMoney
import com.example.i18n.formatShortDate
import com.example.model.AppCurrency
import com.example.model.AppLanguage
import com.example.model.ContactLedgerSummary
import com.example.model.LedgerDirection
import com.example.model.TransactionDoc
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

object StatementExporter {

    /**
     * Generates a UTF-8 CSV (with BOM so Microsoft Excel renders Bangla cleanly)
     * and neutralizes potential spreadsheet formula injection on text fields.
     */
    fun buildTransactionsCsv(
        transactions: List<TransactionDoc>,
        strings: AppStrings,
        currency: AppCurrency
    ): String {
        val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
        val sb = StringBuilder()
        sb.append('\uFEFF')
        sb.append("Date,Type,Category,Payment Method,Amount (")
        sb.append(currency.code)
        sb.append("),Note\r\n")

        transactions.forEach { tx ->
            val dateStr = dateFormat.format(Date(tx.dateMillis))
            val typeStr = tx.parsedType().name
            val categoryStr = strings.categoryLabel(tx.parsedCategory())
            val paymentStr = strings.paymentLabel(tx.parsedPaymentMethod())
            val amountStr = String.format(Locale.US, "%.2f", tx.amount)
            val noteStr = tx.note.replace('\n', ' ').replace('\r', ' ').trim()

            sb.append(csvCell(dateStr)).append(',')
            sb.append(csvCell(typeStr)).append(',')
            sb.append(csvCell(categoryStr)).append(',')
            sb.append(csvCell(paymentStr)).append(',')
            sb.append(amountStr).append(',')
            sb.append(csvCell(noteStr, guardFormula = true))
            sb.append("\r\n")
        }
        return sb.toString()
    }

    private fun csvCell(raw: String, guardFormula: Boolean = false): String {
        val safe = if (guardFormula && raw.isNotEmpty() && raw[0] in charArrayOf('=', '+', '-', '@', '\t', '\r')) {
            "'$raw"
        } else {
            raw
        }
        val escaped = safe.replace("\"", "\"\"")
        return if (escaped.contains(',') || escaped.contains('"') || escaped.contains('\n') || escaped.contains('\r')) {
            "\"$escaped\""
        } else {
            escaped
        }
    }

    /**
     * Formats a polite, ready-to-share bilingual ledger statement or payment reminder
     * for WhatsApp, SMS, Messenger, or Email.
     */
    fun buildContactShareText(
        contact: ContactLedgerSummary,
        strings: AppStrings,
        language: AppLanguage,
        currency: AppCurrency
    ): String {
        val isSettled = abs(contact.netBalance) <= 0.005
        val isReceivable = contact.netBalance > 0.005
        val netText = formatMoney(abs(contact.netBalance), currency)
        val givenText = formatMoney(contact.totalGiven, currency)
        val takenText = formatMoney(contact.totalTaken, currency)

        val sb = StringBuilder()
        if (language == AppLanguage.BN) {
            sb.append("হিসাবখাতা স্টেটমেন্ট — ${contact.contactName}\n")
            sb.append("━━━━━━━━━━━━━━━━━━\n")
            sb.append("মোট দেওয়া (পাওনা): $givenText\n")
            sb.append("মোট নেওয়া (দেনা): $takenText\n")
            when {
                isSettled -> sb.append("স্থিতি: পরিশোধিত (৳০ বাকি নেই)\n")
                isReceivable -> sb.append("নিট বাকি (আপনার প্রদেয়): $netText\n")
                else -> sb.append("নিট বাকি (আপনি পাবেন): $netText\n")
            }
            if (contact.entries.isNotEmpty()) {
                sb.append("\nসাম্প্রতিক লেনদেন:\n")
                contact.entries.take(5).forEach { entry ->
                    val sign = if (entry.parsedDirection() == LedgerDirection.GIVEN) "দিয়েছি" else "নিয়েছি"
                    val note = if (entry.note.isNotBlank()) " — ${entry.note}" else ""
                    sb.append("• ${formatShortDate(entry.dateMillis, strings, language)}: $sign ${formatMoney(entry.amount, currency)}$note\n")
                }
            }
            sb.append("\n— হিসাবখাতা অ্যাপ থেকে পাঠানো")
        } else {
            sb.append("HisabKhata Statement — ${contact.contactName}\n")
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
                    sb.append("• ${formatShortDate(entry.dateMillis, strings, language)}: $label ${formatMoney(entry.amount, currency)}$note\n")
                }
            }
            sb.append("\n— Sent via HisabKhata")
        }
        return sb.toString()
    }
}
