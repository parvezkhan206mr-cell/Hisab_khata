package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("Khata 2X", appName)
    assertEquals("Khata 2X - Personal & Shop", context.getString(R.string.app_title))
  }

  @Test
  fun `Recents uses the short name even when the launcher filter has its own label`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val pm = context.packageManager
    val main = requireNotNull(pm.getLaunchIntentForPackage(context.packageName)?.component)
    val activity = pm.getActivityInfo(main, 0)
    assertEquals("Khata 2X", activity.loadLabel(pm).toString())
  }
}
