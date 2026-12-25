package com.example

import com.example.i18n.stringsFor
import com.example.model.AppLanguage
import com.example.model.PaymentMethod
import com.example.model.TransactionCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class StartupStringsTest {
    @Test
    fun bothLoginAndDashboardCatalogsLoad() {
        // Actually initialize both catalogs so invalid constructor descriptors fail CI.
        val en = stringsFor(AppLanguage.EN)
        val bn = stringsFor(AppLanguage.BN)
        assertEquals("HisabKhata", en.appTitle)
        assertEquals("হিসাবখাতা", bn.appTitle)
        assertEquals("Sign in with Google", en.signInWithGoogle)
        assertEquals("গুগল দিয়ে সাইন ইন করুন", bn.signInWithGoogle)
        assertEquals("Dashboard", en.tabDashboard)
        assertEquals("ড্যাশবোর্ড", bn.tabDashboard)
        assertSame(en, stringsFor(AppLanguage.EN))
        assertSame(bn, stringsFor(AppLanguage.BN))
        TransactionCategory.entries.forEach {
            assertEquals(it.labelEn, en.categoryLabel(it))
            assertEquals(it.labelBn, bn.categoryLabel(it))
        }
        PaymentMethod.entries.forEach {
            assertEquals(it.labelEn, en.paymentLabel(it))
            assertEquals(it.labelBn, bn.paymentLabel(it))
        }
    }
}
