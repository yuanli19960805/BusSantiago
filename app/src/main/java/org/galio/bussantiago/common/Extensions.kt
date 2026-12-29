package org.galio.bussantiago.common

import android.content.Context
import android.content.res.Configuration
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.AutoCompleteTextView
import androidx.core.text.HtmlCompat
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.MapStyleOptions
import org.galio.bussantiago.R

fun ViewGroup.inflate(itemHolder: Int): View =
  LayoutInflater.from(context).inflate(itemHolder, this, false)

fun String.fromHtml() = HtmlCompat.fromHtml(this, HtmlCompat.FROM_HTML_MODE_LEGACY)

internal fun GoogleMap.setMapStyleForTheme(context: Context) {
  val nightMode = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
  val style = if (nightMode == Configuration.UI_MODE_NIGHT_YES) {
    MapStyleOptions.loadRawResourceStyle(context, R.raw.map_night)
  } else {
    null
  }
  setMapStyle(style)
}

fun GoogleMap.moveToLatLng(latLng: LatLng, zoom: Float) {
  moveCamera(CameraUpdateFactory.newLatLngZoom(latLng, zoom))
}

fun GoogleMap.animateToLatLng(latLng: LatLng, zoom: Float, onFinish: (() -> Unit)? = null) {
  animateCamera(
    CameraUpdateFactory.newCameraPosition(CameraPosition.fromLatLngZoom(latLng, zoom)),
    object : GoogleMap.CancelableCallback {
      override fun onFinish() { onFinish?.invoke() }
      override fun onCancel() { onFinish?.invoke() }
    }
  )
}

fun AutoCompleteTextView.clearText() {
  setText("")
}

fun GoogleMap.disableMapButtons() {
  uiSettings.isMyLocationButtonEnabled = false
  uiSettings.isMapToolbarEnabled = false
  uiSettings.isCompassEnabled = false
  uiSettings.isIndoorLevelPickerEnabled = false
}
