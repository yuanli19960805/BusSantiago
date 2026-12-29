package org.galio.bussantiago.common

import android.app.Application
import android.content.Context
import android.graphics.Color
import android.view.ContextThemeWrapper
import androidx.core.graphics.ColorUtils
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.model.MapStyleOptions
import org.galio.bussantiago.R
import org.json.JSONArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.galio.bussantiago.shared.R as sharedR

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class SystemThemeTest {

  @Test
  @Config(qualifiers = "night")
  fun `night mode uses dark surfaces and applies the bundled map style`() {
    val context = RuntimeEnvironment.getApplication()
    assertTheme(context, dark = true)
    val primary = context.getColor(sharedR.color.colorPrimary)
    assertTrue(ColorUtils.calculateContrast(Color.WHITE, primary) >= 4.5)
    val icon = context.getColor(R.color.favorite_icon)
    val accent = context.getColor(sharedR.color.colorAccent)
    assertTrue(ColorUtils.calculateContrast(icon, accent) >= 3.0)

    val json = context.resources.openRawResource(R.raw.map_night).bufferedReader().use {
      it.readText()
    }
    assertTrue(JSONArray(json).length() > 0)

    val map = mock<GoogleMap>()
    map.setMapStyleForTheme(context)
    verify(map).setMapStyle(any<MapStyleOptions>())
  }

  @Test
  @Config(qualifiers = "notnight")
  fun `day mode uses light surfaces and clears the map style`() {
    val context = RuntimeEnvironment.getApplication()
    assertTheme(context, dark = false)

    val map = mock<GoogleMap>()
    map.setMapStyleForTheme(context)
    verify(map).setMapStyle(null)
  }

  private fun assertTheme(context: Context, dark: Boolean) {
    val attrs = intArrayOf(android.R.attr.colorBackground, android.R.attr.textColorPrimary)
    val styles = listOf(
      R.style.AppTheme,
      R.style.FullScreenDialogStyle,
      R.style.BottomSheetDialogStyle
    )
    for (style in styles) {
      val theme = ContextThemeWrapper(context, style)
      val colors = theme.obtainStyledAttributes(attrs)
      val background = colors.getColor(0, 0)
      val text = colors.getColor(1, 0)
      colors.recycle()

      assertEquals(dark, ColorUtils.calculateLuminance(background) < 0.5)
      assertTrue(ColorUtils.calculateContrast(text, background) >= 4.5)
      val panel = theme.getColor(R.color.panel_background)
      assertTrue(ColorUtils.calculateContrast(text, panel) >= 4.5)
    }
  }
}
