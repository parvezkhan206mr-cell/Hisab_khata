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
        ledgerEntries: List<com.example.model.LedgerEntryDoc>,
        strings: AppStrings,
        currency: AppCurrency
    ): String {
        val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
        val sb = StringBuilder()
        sb.append('\uFEFF')
        sb.append("SECTION,Date,Type,Person,Category,Payment Method,Given,Received,Amount (")
            .append(currency.code).append("),Running Balance,Note\r\n")

        var totalIncome = 0.0
        var totalExpense = 0.0
        var cashflowBalance = 0.0
        transactions.sortedBy { it.dateMillis }.forEach { tx ->
            val income = tx.parsedType().name == "INCOME"
            if (income) totalIncome += tx.amount else totalExpense += tx.amount
            cashflowBalance += if (income) tx.amount else -tx.amount
            sb.append("TRANSACTION,")
                .append(csvCell(dateFormat.format(Date(tx.dateMillis)))).append(',')
                .append(csvCell(if (income) strings.incomeShort else strings.expenseShort)).append(',')
                .append(',')
                .append(csvCell(strings.categoryLabel(tx.parsedCategory()))).append(',')
                .append(csvCell(strings.paymentLabel(tx.parsedPaymentMethod()))).append(',')
                .append(if (income) String.format(Locale.US, "%.2f", tx.amount) else "0.00").append(',')
                .append(if (income) "0.00" else String.format(Locale.US, "%.2f", tx.amount)).append(',')
                .append(String.format(Locale.US, "%.2f", tx.amount)).append(',')
                .append(String.format(Locale.US, "%.2f", cashflowBalance)).append(',')
                .append(csvCell(tx.note.replace('\n', ' ').replace('\r', ' ').trim(), guardFormula = true))
                .append("\r\n")
        }

        sb.append("\r\nSUMMARY,,,,,,,,,\r\n")
        sb.append("TOTAL INCOME,,,,,,,," ).append(String.format(Locale.US, "%.2f", totalIncome)).append(",,\r\n")
        sb.append("TOTAL EXPENSE,,,,,,,," ).append(String.format(Locale.US, "%.2f", totalExpense)).append(",,\r\n")
        sb.append("NET CASHFLOW,,,,,,,," ).append(String.format(Locale.US, "%.2f", totalIncome - totalExpense)).append(",,\r\n")

        var totalGiven = 0.0
        var totalTaken = 0.0
        val contactBalances = mutableMapOf<String, Double>()
        sb.append("\r\nLEDGER DETAILS,,,,,,,,,\r\n")
        ledgerEntries.sortedBy { it.dateMillis }.forEach { entry ->
            val given = entry.parsedDirection() == LedgerDirection.GIVEN
            if (given) totalGiven += entry.amount else totalTaken += entry.amount
            val key = entry.contactName.trim().lowercase()
            val signed = if (given) entry.amount else -entry.amount
            val balance = (contactBalances[key] ?: 0.0) + signed
            contactBalances[key] = balance
            sb.append("LEDGER,")
                .append(csvCell(dateFormat.format(Date(entry.dateMillis)))).append(',')
                .append(csvCell(if (entry.settlement) "SETTLEMENT" else if (given) "GIVEN / RECEIVABLE" else "TAKEN / PAYABLE")).append(',')
                .append(csvCell(entry.contactName, guardFormula = true)).append(',')
                .append(',')
                .append(',')
                .append(if (given) String.format(Locale.US, "%.2f", entry.amount) else "0.00").append(',')
                .append(if (given) "0.00" else String.format(Locale.US, "%.2f", entry.amount)).append(',')
                .append(String.format(Locale.US, "%.2f", entry.amount)).append(',')
                .append(String.format(Locale.US, "%.2f", balance)).append(',')
                .append(csvCell(entry.note.replace('\n', ' ').replace('\r', ' ').trim(), guardFormula = true))
                .append("\r\n")
        }
        val receivable = contactBalances.values.filter { it > 0.005 }.sum()
        val payable = contactBalances.values.filter { it < -0.005 }.sumOf { abs(it) }
        sb.append("\r\nLEDGER TOTALS,,,,,,,,,\r\n")
        sb.append("TOTAL GIVEN,,,,,,").append(String.format(Locale.US, "%.2f", totalGiven)).append(",,\r\n")
        sb.append("TOTAL TAKEN,,,,,,,").append(String.format(Locale.US, "%.2f", totalTaken)).append(",,\r\n")
        sb.append("TOTAL RECEIVABLE,,,,,,,").append(String.format(Locale.US, "%.2f", receivable)).append(",,\r\n")
        sb.append("TOTAL PAYABLE,,,,,,,").append(String.format(Locale.US, "%.2f", payable)).append(",,\r\n")
        sb.append("NET DUE (RECEIVABLE - PAYABLE),,,,,,,").append(String.format(Locale.US, "%.2f", receivable - payable)).append(",,\r\n")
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
