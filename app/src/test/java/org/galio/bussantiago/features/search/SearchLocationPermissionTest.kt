package org.galio.bussantiago.features.search

import android.Manifest.permission.ACCESS_COARSE_LOCATION
import android.Manifest.permission.ACCESS_FINE_LOCATION
import android.app.Application
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class SearchLocationPermissionTest {

  @Test
  fun `nearby lookup requires permission and accepts an approximate location`() {
    val app = RuntimeEnvironment.getApplication()
    shadowOf(app).denyPermissions(ACCESS_FINE_LOCATION, ACCESS_COARSE_LOCATION)
    assertFalse(app.hasSearchLocationPermission())

    shadowOf(app).grantPermissions(ACCESS_COARSE_LOCATION)
    assertTrue(app.hasSearchLocationPermission())

    shadowOf(app).denyPermissions(ACCESS_COARSE_LOCATION)
    shadowOf(app).grantPermissions(ACCESS_FINE_LOCATION)
    assertTrue(app.hasSearchLocationPermission())
  }
}
