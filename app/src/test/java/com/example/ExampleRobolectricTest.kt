package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.SettingsManager
import org.junit.Assert.*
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
    assertEquals("Notification Saver", appName)
  }

  @Test
  fun `settings manager default values`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val settingsManager = SettingsManager(context)

    assertEquals("forever", settingsManager.getDeleteInterval())
    assertTrue(settingsManager.getBlacklistedPackages().isEmpty())
    assertNull(settingsManager.getCutoffTimestamp())
  }

  @Test
  fun `settings manager blacklist operations`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val settingsManager = SettingsManager(context)

    val pkg = "com.test.app"
    assertFalse(settingsManager.isPackageBlacklisted(pkg))

    settingsManager.addToBlacklist(pkg)
    assertTrue(settingsManager.isPackageBlacklisted(pkg))
    assertTrue(settingsManager.getBlacklistedPackages().contains(pkg))

    settingsManager.removeFromBlacklist(pkg)
    assertFalse(settingsManager.isPackageBlacklisted(pkg))
    assertFalse(settingsManager.getBlacklistedPackages().contains(pkg))
  }

  @Test
  fun `settings manager interval and cutoff calculation`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val settingsManager = SettingsManager(context)

    settingsManager.setDeleteInterval("7_days")
    assertEquals("7_days", settingsManager.getDeleteInterval())

    val cutoff = settingsManager.getCutoffTimestamp()
    assertNotNull(cutoff)

    val now = System.currentTimeMillis()
    val expectedMin = now - (7 * 24 * 60 * 60 * 1000L) - 5000 // 5 seconds margin
    val expectedMax = now - (7 * 24 * 60 * 60 * 1000L) + 5000

    assertTrue(cutoff!! in expectedMin..expectedMax)
  }
}
