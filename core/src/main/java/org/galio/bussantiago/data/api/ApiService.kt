package org.galio.bussantiago.data.api

import okhttp3.ResponseBody
import org.galio.bussantiago.data.entity.BusStopRemainingTimesEntity
import org.galio.bussantiago.data.entity.BusStopRequest
import org.galio.bussantiago.data.entity.BusStopSearchEntity
import org.galio.bussantiago.data.entity.LineDetailsEntity
import org.galio.bussantiago.data.entity.LineEntity
import org.galio.bussantiago.data.entity.PlaceResponse
import retrofit2.Call
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Headers
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Streaming

internal interface ApiService {

  @GET("lugares-interes")
  fun getPlaces(): Call<List<PlaceResponse>>

  @Streaming
  @GET("imagenes/{imageId}")
  fun getPlaceImage(@Path("imageId") imageId: String): Call<ResponseBody>

  @GET("lineas")
  fun getLines(): Call<List<LineEntity>>

  @GET("lineas/{id}?lang=es")
  fun getLineDetails(@Path("id") id: Int): Call<LineDetailsEntity>

  @GET("lineas/0/parada/{code}")
  fun getBusStopRemainingTimes(@Path("code") code: String): Call<BusStopRemainingTimesEntity>

  @Headers("Content-Type: application/json;charset=UTF-8")
  @POST("paradas/{latitude}/{longitude}")
  fun getNearbyStops(
    @Path("latitude") latitude: Double,
    @Path("longitude") longitude: Double,
    @Body body: Map<String, String> = emptyMap()
  ): Call<List<BusStopSearchEntity>>

  @Headers("Content-Type: application/json;charset=UTF-8")
  @POST("paradas")
  fun searchBusStop(@Body body: BusStopRequest): Call<List<BusStopSearchEntity>>
}
