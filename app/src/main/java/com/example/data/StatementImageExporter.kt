package com.example.data

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import com.example.model.AppCurrency
import com.example.model.AppLanguage
import com.example.model.LedgerDirection
import com.example.model.LedgerEntryDoc
import com.example.model.TransactionDoc
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max

object StatementImageExporter {
    fun buildPng(transactions: List<TransactionDoc>, ledgerEntries: List<LedgerEntryDoc>, currency: AppCurrency, language: AppLanguage): ByteArray {
        val bn = language == AppLanguage.BN
        val dateFormat = SimpleDateFormat("dd MMM yyyy", Locale.US)
        val tx = transactions.sortedBy { it.dateMillis }
        val ledger = ledgerEntries.sortedBy { it.dateMillis }
        val income = tx.filter { it.parsedType().name == "INCOME" }.sumOf { it.amount }
        val expense = tx.filter { it.parsedType().name != "INCOME" }.sumOf { it.amount }
        val given = ledger.filter { it.parsedDirection() == LedgerDirection.GIVEN }.sumOf { it.amount }
        val taken = ledger.filter { it.parsedDirection() != LedgerDirection.GIVEN }.sumOf { it.amount }
        val balances = ledger.groupBy { it.contactName.trim().lowercase() }.values.map { entries ->
            entries.sumOf { if (it.parsedDirection() == LedgerDirection.GIVEN) it.amount else -it.amount }
        }
        val receivable = balances.filter { it > 0.005 }.sum()
        val payable = balances.filter { it < -0.005 }.sumOf { kotlin.math.abs(it) }
        val width = 1200
        val height = max(900, 450 + (tx.size + ledger.size + 8) * 54)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(android.graphics.Color.rgb(247, 249, 252))
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        fun draw(value: String, x: Float, y: Float, size: Float, color: Int, bold: Boolean = false) {
            paint.color = color; paint.textSize = size
            paint.typeface = if (bold) android.graphics.Typeface.DEFAULT_BOLD else android.graphics.Typeface.DEFAULT
            canvas.drawText(value, x, y, paint)
        }
        fun money(value: Double) = String.format(Locale.US, "%,.2f %s", value, currency.symbol)
        val navy = android.graphics.Color.rgb(25, 45, 78)
        val muted = android.graphics.Color.rgb(95, 108, 125)
        val green = android.graphics.Color.rgb(24, 139, 91)
        val red = android.graphics.Color.rgb(202, 73, 73)
        paint.color = navy
        canvas.drawRoundRect(RectF(36f, 30f, 1164f, 145f), 24f, 24f, paint)
        draw(if (bn) "হিসাবখাতা — সম্পূর্ণ স্টেটমেন্ট" else "HisabKhata — Full Statement", 70f, 92f, 42f, android.graphics.Color.WHITE, true)
        draw(if (bn) "মোট হিসাব ও লেনদেনের সারাংশ" else "Complete account and transaction summary", 72f, 126f, 22f, android.graphics.Color.LTGRAY)
        draw(if (bn) "মোট আয়" else "TOTAL INCOME", 70f, 205f, 22f, muted, true)
        draw(money(income), 70f, 250f, 34f, green, true)
        draw(if (bn) "মোট ব্যয়" else "TOTAL EXPENSE", 430f, 205f, 22f, muted, true)
        draw(money(expense), 430f, 250f, 34f, red, true)
        draw(if (bn) "নিট ব্যালেন্স" else "NET CASHFLOW", 800f, 205f, 22f, muted, true)
        draw(money(income - expense), 800f, 250f, 34f, navy, true)
        draw(if (bn) "লেনদেনের বিস্তারিত" else "TRANSACTION DETAILS", 55f, 315f, 26f, navy, true)
        var y = 365f
        fun row(date: String, type: String, person: String, amount: Double, note: String, positive: Boolean) {
            paint.color = if ((y / 54f).toInt() % 2 == 0) android.graphics.Color.WHITE else android.graphics.Color.rgb(239, 243, 248)
            canvas.drawRoundRect(RectF(45f, y - 35f, 1155f, y + 18f), 10f, 10f, paint)
            draw(date.take(18), 65f, y, 19f, muted)
            draw(type.take(22), 260f, y, 19f, navy, true)
            draw(person.take(22), 485f, y, 19f, muted)
            draw(money(amount), 770f, y, 19f, if (positive) green else red, true)
            draw(note.replace('\n', ' ').take(28), 970f, y, 17f, muted)
            y += 54f
        }
        tx.forEach { item ->
            val positive = item.parsedType().name == "INCOME"
            row(dateFormat.format(Date(item.dateMillis)), if (bn) { if (positive) "আয়" else "ব্যয়" } else if (positive) "Income" else "Expense", item.parsedCategory().name, item.amount, item.note, positive)
        }
        if (tx.isEmpty()) { draw(if (bn) "কোনো লেনদেন নেই" else "No transactions", 65f, y, 20f, muted); y += 54f }
        y += 25f
        draw(if (bn) "দেনা-পাওনার বিস্তারিত" else "LEDGER DETAILS", 55f, y, 26f, navy, true)
        y += 55f
        ledger.forEach { item ->
            val positive = item.parsedDirection() == LedgerDirection.GIVEN
            val type = if (item.settlement) { if (bn) "সমন্বয়" else "Settlement" } else if (bn) { if (positive) "দিয়েছি / পাওনা" else "নিয়েছি / দেনা" } else if (positive) "Given / Receivable" else "Taken / Payable"
            row(dateFormat.format(Date(item.dateMillis)), type, item.contactName, item.amount, item.note, positive)
        }
        y += 25f
        draw(if (bn) "সর্বমোট হিসাব" else "ACCOUNT TOTALS", 55f, y, 26f, navy, true); y += 55f
        draw((if (bn) "মোট দেওয়া" else "Total given") + ": " + money(given), 65f, y, 21f, green, true); y += 42f
        draw((if (bn) "মোট নেওয়া" else "Total taken") + ": " + money(taken), 65f, y, 21f, red, true); y += 42f
        draw((if (bn) "পাওনা বাকি" else "Receivable") + ": " + money(receivable), 65f, y, 21f, green, true); y += 42f
        draw((if (bn) "দেনা বাকি" else "Payable") + ": " + money(payable), 65f, y, 21f, red, true); y += 42f
        draw((if (bn) "নিট পাওনা/দেনা" else "Net due") + ": " + money(receivable - payable), 65f, y, 23f, navy, true)
        val output = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)
        bitmap.recycle()
        return output.toByteArray()
    }
}
