package org.galio.bussantiago.features.search

import android.app.Application
import android.graphics.Bitmap
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.model.BitmapDescriptor
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.Marker
import com.google.android.gms.maps.model.MarkerOptions
import org.galio.bussantiago.core.model.Coordinates
import org.galio.bussantiago.core.model.Place
import org.galio.bussantiago.util.mock
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.Mockito.mockStatic
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class PlaceMarkersTest {
  @Test
  fun `hiding places removes only the markers owned by this layer`() {
    val map = mock<GoogleMap>()
    val marker = mock<Marker>()
    val descriptor = mock<BitmapDescriptor>()
    val place = Place(8, "Museo", null, null, Coordinates(0.0, 1.0))
    val layer = PlaceMarkers()
    whenever(map.addMarker(any())).thenReturn(marker)
    val context = RuntimeEnvironment.getApplication()
    mockStatic(BitmapDescriptorFactory::class.java).use { icons ->
      icons.`when`<BitmapDescriptor> { BitmapDescriptorFactory.fromBitmap(any<Bitmap>()) }
        .thenReturn(descriptor)
      layer.show(context, map, listOf(place))
      val options = argumentCaptor<MarkerOptions>()
      verify(map).addMarker(options.capture())
      assertEquals(LatLng(0.0, 1.0), options.firstValue.position)
      assertEquals(descriptor, options.firstValue.icon)
      verify(marker).tag = place
      layer.show(context, map, emptyList())
      layer.clear()
      verify(marker).remove()
      verify(map, never()).clear()
    }
  }
}
