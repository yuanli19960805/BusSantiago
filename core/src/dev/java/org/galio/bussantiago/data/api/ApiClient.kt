package org.galio.bussantiago.data.api

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import org.galio.bussantiago.data.entity.BusStopRequest
import org.galio.bussantiago.data.entity.BusStopRemainingTimesEntity
import org.galio.bussantiago.data.entity.BusStopSearchEntity
import org.galio.bussantiago.data.entity.LineDetailsEntity
import org.galio.bussantiago.data.entity.LineEntity
import org.galio.bussantiago.data.entity.PlaceResponse
import org.galio.bussantiago.data.exception.ServiceException
import java.io.InputStreamReader

internal class ApiClient(
  private val context: Context,
  baseEndpoint: String = ""
) {

  private val gson = Gson()

  fun getPlaces(): Result<List<PlaceResponse>> = readJsonAsset("places.json")

  fun getPlaceImage(imageId: String): Result<ByteArray> = Result.failure(ServiceException())

  fun getLines(): Result<List<LineEntity>> = readJsonAsset("lines.json")

  fun getLineDetails(id: Int): Result<LineDetailsEntity> = readJsonAsset("line_details.json")

  fun getBusStopRemainingTimes(code: String): Result<BusStopRemainingTimesEntity> =
    readJsonAsset("remaining_times.json")

  // Dev uses the existing local stops fixture to calculate distances without a location service.
  fun getNearbyStops(latitude: Double, longitude: Double): Result<List<BusStopSearchEntity>> =
    Result.failure(UnsupportedOperationException("Use local stops in development"))

  fun searchBusStop(request: BusStopRequest): Result<List<BusStopSearchEntity>> =
    readJsonAsset("bus_stop_search.json")

  private inline fun <reified T> readJsonAsset(fileName: String): Result<T> {
    return try {
      val inputStream = context.assets.open("mock/$fileName")
      val reader = InputStreamReader(inputStream)
      val type = object : TypeToken<T>() {}.type
      val data: T = gson.fromJson(reader, type)
      Result.success(data)
    } catch (e: Exception) {
      Result.failure(e)
    }
  }
}
