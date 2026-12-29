package org.galio.bussantiago.features.search

import android.content.Context
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.Marker
import com.google.android.gms.maps.model.MarkerOptions
import org.galio.bussantiago.R
import org.galio.bussantiago.core.model.Place

internal class PlaceMarkers {
  private val markers = mutableListOf<Marker>()

  fun show(context: Context, map: GoogleMap, places: List<Place>) {
    clear()
    if (places.isEmpty()) return
    val drawable = ContextCompat.getDrawable(context, R.drawable.ic_place) ?: return
    val icon = BitmapDescriptorFactory.fromBitmap(drawable.toBitmap())
    places.forEach { place ->
      val position = LatLng(place.coordinates.latitude, place.coordinates.longitude)
      val options = MarkerOptions().position(position).icon(icon).title(place.name)
        .anchor(0.5f, 0.5f).zIndex(1f)
      map.addMarker(options)?.let { marker ->
        marker.tag = place
        markers.add(marker)
      }
    }
  }

  fun clear() {
    markers.forEach { it.remove() }
    markers.clear()
  }
}
