package com.example

import android.content.Context
import android.view.View
import android.widget.Button
import android.widget.ImageButton
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ApplicationProvider
import com.example.data.LauncherPrefs
import com.example.data.SeriesChannelsCatalog
import com.example.tv.DefaultLauncherHelper
import com.example.util.TvImageLoader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read app name from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("Vector TV Launcher", appName)
  }

  @Test
  fun `default card order places youtube tv series and tgdizifilm first`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val prefs = LauncherPrefs(context)
    val order = prefs.cardOrderIds
    assertEquals("youtube", order[0])
    assertEquals("television", order[1])
    assertEquals("tv_series", order[2])
    assertEquals("tgdizifilm", order[3])
    assertEquals("all_apps", order.last())
  }

  @Test
  fun `series channels catalog includes all six turkish broadcasters`() {
    val channels = SeriesChannelsCatalog.channels
    assertEquals(6, channels.size)
    val ids = channels.map { it.id }
    assertTrue(ids.containsAll(listOf("kanald", "startv", "showtv", "atv", "trt1", "nowtv")))
    channels.forEach { ch ->
      assertTrue(ch.url.startsWith("https://"))
      assertTrue(ch.logoRes != 0)
    }
    assertEquals(R.drawable.logo_ch_kanald, SeriesChannelsCatalog.findLogoForUrl("https://www.kanald.com.tr/diziler"))
  }

  @Test
  fun `launcher prefs stores v2 defaults auto boot and channel mappings`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val prefs = LauncherPrefs(context)
    assertFalse(prefs.dismissLauncherWizard)
    assertTrue(prefs.autoLaunchOnBoot)
    prefs.autoLaunchOnBoot = false
    assertFalse(prefs.autoLaunchOnBoot)
    assertTrue(prefs.youtubeChannelIds.contains("@trthaber"))
    prefs.saveResolvedChannelId("@trthaber", "UCtest123")
    assertEquals("UCtest123", prefs.getResolvedChannelId("@TRTHABER"))
    prefs.lastWorkingTvTarget = "pkg/cls"
    assertEquals("pkg/cls", prefs.lastWorkingTvTarget)
    prefs.preferredYouTubePackage = "com.google.android.youtube.tv"
    assertEquals("com.google.android.youtube.tv", prefs.preferredYouTubePackage)
  }

  @Test
  fun `default launcher helper checks role and home safely`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val isDefault = DefaultLauncherHelper.isDefaultHomeLauncher(context)
    // In Robolectric, only this app declares CATEGORY_HOME so resolveActivity picks context.packageName
    assertTrue(isDefault)
    // Should not throw on SDK 36
    DefaultLauncherHelper.buildRequestHomeRoleIntent(context)
  }

  @Test
  fun `main activity launches and binds hero spotlight default home badge and trim memory`() {
    val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
    val activity = controller.get()
    val rvMain = activity.findViewById<RecyclerView>(R.id.rvMainCards)
    val hero = activity.findViewById<View>(R.id.heroSpotlight)
    val defaultBadge = activity.findViewById<Button>(R.id.btnDefaultHomeBadge)
    val clock = activity.findViewById<View>(R.id.tvClock)
    val gear = activity.findViewById<View>(R.id.btnSettings)
    val search = activity.findViewById<ImageButton>(R.id.btnSearch)
    assertNotNull(rvMain)
    assertNotNull(hero)
    assertNotNull(defaultBadge)
    assertNotNull(clock)
    assertNotNull(gear)
    assertNotNull(search)
    assertTrue((rvMain.adapter?.itemCount ?: 0) >= 5)

    // Verify trimMemory and ComponentCallbacks2 hook execute cleanly without exceptions
    TvImageLoader.trimMemory()
    activity.onTrimMemory(android.content.ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN)
  }
}
