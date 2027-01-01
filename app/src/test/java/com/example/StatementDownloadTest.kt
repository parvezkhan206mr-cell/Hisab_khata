package com.example

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.core.app.ActivityOptionsCompat
import androidx.test.core.app.ApplicationProvider
import com.example.data.StatementData
import com.example.data.StatementDownload
import com.example.data.StatementPngGenerator
import com.example.i18n.stringsFor
import com.example.model.AccountScope
import com.example.model.AppCurrency
import com.example.model.AppLanguage
import com.example.model.TransactionCategory
import com.example.model.TransactionDoc
import com.example.ui.components.StatementSave
import com.example.ui.components.rememberStatementSave
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class StatementDownloadTest {
    @get:Rule val compose = createComposeRule()
    private val app: Context get() = ApplicationProvider.getApplicationContext()

    @Test fun longBanglaBusinessStatementIsDecodableAfterPreviewGoesAway() {
        val rows = List(64) { TransactionDoc(amount = 20.0, scope = "BUSINESS", note = "ব্যয়") }
        val data = StatementData("স্টেটমেন্ট", "জানুয়ারি", "ব্যবসা", "", AccountScope.BUSINESS,
            2000.0, 0.0, 1280.0, 720.0, 0.0, 0.0, listOf(TransactionCategory.OTHER to 1280.0), rows)
        val image = StatementPngGenerator.renderStatement(app, data, stringsFor(AppLanguage.BN),
            AppLanguage.BN, AppCurrency.BDT)
        val width = image.width
        val height = image.height
        assertTrue(height <= 4096)
        val ticket = StatementDownload.prepare(app, image)
        image.recycle()
        val output = File(app.cacheDir, "long-test.png")
        try {
            StatementDownload.copyTo(app, ticket, Uri.fromFile(output))
            val decoded = checkNotNull(BitmapFactory.decodeFile(output.path))
            assertEquals(width, decoded.width)
            assertEquals(height, decoded.height)
            decoded.recycle()
        } finally {
            StatementDownload.discard(app, ticket)
            output.delete()
        }
        assertTrue(runCatching { StatementDownload.copyTo(app, ticket, Uri.fromFile(output)) }.isFailure)
        assertFalse(output.exists())
    }

    @Test fun pickerReturnsWhilePinLockedAndOnlyWritesAfterUnlock() {
        val unlocked = mutableStateOf(true)
        val output = File(app.cacheDir, "pin-test.png").apply { delete() }
        var code: Int? = null
        val registry = object : ActivityResultRegistry() {
            override fun <I, O> onLaunch(requestCode: Int, contract: ActivityResultContract<I, O>,
                input: I, options: ActivityOptionsCompat?) {
                assertEquals("image/png", contract.createIntent(app, input).type)
                code = requestCode
            }
        }
        val owner = object : ActivityResultRegistryOwner {
            override val activityResultRegistry = registry
        }
        lateinit var save: StatementSave
        compose.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides owner) {
                save = rememberStatementSave("test-user", unlocked.value)
            }
        }
        val bitmap = Bitmap.createBitmap(80, 120, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(android.graphics.Color.BLUE)
        compose.runOnIdle { save.start(bitmap, "HisabKhata", AppLanguage.BN) }
        compose.waitUntil(15000) { compose.runOnIdle { code != null } }
        compose.runOnIdle { unlocked.value = false }
        compose.runOnIdle {
            bitmap.recycle()
            val result = Intent().setData(Uri.fromFile(output))
            assertTrue(registry.dispatchResult(checkNotNull(code), Activity.RESULT_OK, result))
        }
        compose.runOnIdle {
            assertTrue(save.busy)
            assertFalse(output.exists())
            unlocked.value = true
        }
        // Pump the paused Robolectric main looper as well as the Compose test clock.
        // The effect must see the unlock before the IO dispatcher can finish the write.
        compose.waitUntil(15000) { compose.runOnIdle { !save.busy } }
        val decoded = checkNotNull(BitmapFactory.decodeFile(output.path))
        assertEquals(android.graphics.Color.BLUE, decoded.getPixel(12, 12))
        decoded.recycle()
        output.delete()
    }
}
