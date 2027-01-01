package com.example

import android.content.Context
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import com.example.data.InAppUpdateController
import com.example.data.UpdateFeedbackEvent
import com.example.data.UpdatePackage
import com.example.i18n.stringsFor
import com.example.model.AppLanguage
import com.example.ui.screens.AppUpdatesCard
import com.example.ui.theme.HisabKhataTheme
import java.io.IOException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w320dp-h640dp")
class UpdateCardTest {
    @get:Rule val compose = createComposeRule()
    private val app = ApplicationProvider.getApplicationContext<Context>()

    private fun show(controller: InAppUpdateController, language: AppLanguage, start: () -> Unit) {
        compose.setContent {
            val state by controller.state.collectAsState()
            HisabKhataTheme(business = false) {
                AppUpdatesCard(stringsFor(language), state, { controller.checkForUpdates(true) }, start)
            }
        }
    }

    @Test fun tapShowsProgressThenAnInlineErrorAndRetryKeepsTheResult() {
        val gate = CountDownLatch(1)
        val checks = AtomicInteger()
        val controller = InAppUpdateController(app) {
            if (checks.incrementAndGet() == 1) {
                gate.await(10, TimeUnit.SECONDS)
                throw IOException("offline")
            }
            null
        }
        show(controller, AppLanguage.EN) { error("No APK offered") }
        val button = compose.onNodeWithTag("check_updates_button")
        val result = compose.onNodeWithTag("update_status")
        button.assertTextContains("Check for Updates").performTouchInput { click() }
        try {
            compose.waitUntil(5000) { controller.state.value.isChecking }
            button.assertIsNotEnabled().assertTextContains("Checking...")
        } finally {
            gate.countDown()
        }
        compose.waitUntil(5000) { controller.state.value.lastFeedback == UpdateFeedbackEvent.CHECK_FAILED }
        controller.acknowledgeFeedback(requireNotNull(controller.state.value.feedbackToken))
        result.assertIsDisplayed().assertTextContains(stringsFor(AppLanguage.EN).updateCheckFailed)
        button.assertTextContains("Retry").performClick()
        compose.waitUntil(5000) { controller.state.value.lastFeedback == UpdateFeedbackEvent.UP_TO_DATE }
        controller.acknowledgeFeedback(requireNotNull(controller.state.value.feedbackToken))
        result.assertIsDisplayed().assertTextContains("You're using the latest version")
        button.assertTextContains("Check for Updates")
        assertEquals(2, checks.get())
    }

    @Test fun banglaCardShowsTheOfferedVersionAndWaitsForAnExplicitTap() {
        var starts = 0
        val controller = InAppUpdateController(app) { UpdatePackage("1.3.0", "https://example.invalid/unused") }
        show(controller, AppLanguage.BN) { starts++ }
        val button = compose.onNodeWithTag("check_updates_button")
        button.assertTextContains("আপডেট যাচাই করুন").performClick()
        compose.waitUntil(5000) { controller.state.value.availableVersion == "1.3.0" }
        controller.acknowledgeFeedback(requireNotNull(controller.state.value.feedbackToken))
        compose.onNodeWithTag("update_status").assertIsDisplayed().assertTextContains("নতুন সংস্করণ পাওয়া গেছে · 1.3.0")
        assertEquals(0, starts)
        button.assertTextContains("এখনই আপডেট").performClick()
        assertEquals(1, starts)
    }

    @Test fun failedRefreshDoesNotLeaveAStaleDownloadAction() {
        val requests = AtomicInteger()
        val controller = InAppUpdateController(app) {
            if (requests.incrementAndGet() > 1) throw IOException("offline")
            UpdatePackage("1.3.0", "https://example.invalid/unused")
        }
        controller.checkForUpdates(false)
        compose.waitUntil(5000) { controller.state.value.availableVersion != null }
        val old = requireNotNull(controller.state.value.feedbackToken)
        controller.checkForUpdates(true)
        compose.waitUntil(5000) { controller.state.value.lastFeedback == UpdateFeedbackEvent.CHECK_FAILED }
        controller.acknowledgeFeedback(old)
        assertNull(controller.state.value.availableVersion)
        assertEquals(UpdateFeedbackEvent.CHECK_FAILED, controller.state.value.lastFeedback)
    }
}
