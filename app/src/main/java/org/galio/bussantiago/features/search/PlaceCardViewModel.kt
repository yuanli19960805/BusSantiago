package org.galio.bussantiago.features.search

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import org.galio.bussantiago.common.BaseViewModel
import org.galio.bussantiago.common.Resource
import org.galio.bussantiago.core.GetNearbyStops
import org.galio.bussantiago.core.Places
import org.galio.bussantiago.core.model.BusStopSearch
import org.galio.bussantiago.core.model.Coordinates
import org.galio.bussantiago.core.model.NearbyStop
import org.galio.bussantiago.executor.UseCaseExecutor

private const val MAX_PHOTO_SIDE = 1024

internal class PlaceCardViewModel(
  private val executor: UseCaseExecutor,
  private val places: Places,
  private val getNearbyStops: GetNearbyStops
) : BaseViewModel(executor) {

  private var photoRequested = false
  private val _photo = MutableLiveData<Bitmap>()
  val photo: LiveData<Bitmap> get() = _photo

  private val _nearby = MutableLiveData<Resource<List<NearbyStop>>>()
  val nearby: LiveData<Resource<List<NearbyStop>>> get() = _nearby

  fun loadPhoto(imageId: String?) {
    if (imageId == null || photoRequested) return
    photoRequested = true
    executor(
      useCase = { places.getImage(imageId).mapCatching(::decodePhoto) },
      onSuccess = { _photo.value = it }
    )
  }

  private fun decodePhoto(bytes: ByteArray): Bitmap {
    val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
    val size = maxOf(options.outWidth, options.outHeight)
    require(options.outWidth > 0 && options.outHeight > 0)
    options.inSampleSize = 1
    while (size > MAX_PHOTO_SIDE.toLong() * options.inSampleSize) {
      options.inSampleSize *= 2
    }
    options.inJustDecodeBounds = false
    return requireNotNull(BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options))
  }

  fun showNearby(center: Coordinates, mapStops: List<BusStopSearch>) {
    _nearby.value = Resource.loading()
    executor(
      useCase = { getNearbyStops(center, mapStops) },
      onSuccess = { _nearby.value = Resource.success(it) },
      onError = { _nearby.value = Resource.error(it) }
    )
  }
}
