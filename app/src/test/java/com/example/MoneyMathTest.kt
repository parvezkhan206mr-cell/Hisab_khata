package com.example

import com.example.data.BackupCodec
import com.example.i18n.formatMoney
import com.example.i18n.localizeDigits
import com.example.model.AccountScope
import com.example.model.AppCurrency
import com.example.model.AppLanguage
import com.example.model.MoneyMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MoneyMathTest {

    @Test
    fun `decimal safe addition eliminates floating point drift`() {
        assertEquals(0.30, MoneyMath.add(0.1, 0.2), 0.0)
        assertEquals(0.10, MoneyMath.subtract(0.3, 0.2), 0.0)

        val acc = MoneyMath.Accumulator()
        repeat(10) { acc.add(0.1) }
        assertEquals(1.00, acc.value(), 0.0)
    }

    @Test
    fun `ratio percentChange and divideSafe handle edge cases`() {
        assertEquals(0.25f, MoneyMath.ratio(25.0, 100.0), 0.0001f)
        assertEquals(0f, MoneyMath.ratio(10.0, 0.0), 0.0f)
        assertEquals(1f, MoneyMath.ratio(200.0, 100.0), 0.0f)

        assertEquals(50.0, MoneyMath.percentChange(150.0, 100.0) ?: -1.0, 0.0)
        assertNull(MoneyMath.percentChange(100.0, 0.0))

        assertEquals(33.33, MoneyMath.divideSafe(100.0, 3), 0.0)
        assertEquals(0.0, MoneyMath.divideSafe(100.0, 0), 0.0)
    }

    @Test
    fun `bengali digit localization and money formatting`() {
        assertEquals("১২,৩৪৫.৬৭", localizeDigits("12,345.67", AppLanguage.BN))
        assertEquals("12,345.67", localizeDigits("12,345.67", AppLanguage.EN))

        val formattedBn = formatMoney(1250.5, AppCurrency.BDT, language = AppLanguage.BN)
        assertTrue(formattedBn.contains("৳"))
        assertTrue(formattedBn.contains("১২৫০") || formattedBn.contains("১,২৫০"))
    }

    @Test
    fun `backup decode defaults legacy transactions without scope to personal`() {
        val legacyJson = """
            {
              "app": "HisabKhata",
              "schemaVersion": 1,
              "exportedAtMillis": 1700000000000,
              "language": "BN",
              "currency": "BDT",
              "transactions": [
                {
                  "type": "EXPENSE",
                  "amount": 250.5,
                  "category": "FOOD",
                  "paymentMethod": "CASH",
                  "note": "Tea",
                  "dateMillis": 1700000000000
                }
              ],
              "ledgerEntries": []
            }
        """.trimIndent()

        val result = BackupCodec.decode(legacyJson)
        assertTrue(result.isSuccess)
        val payload = result.getOrThrow()
        assertEquals(1, payload.transactions.size)
        assertEquals(AccountScope.PERSONAL, payload.transactions.first().scope)
        assertEquals(250.5, payload.transactions.first().amount, 0.0)
    }
}
