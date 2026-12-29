package org.galio.bussantiago.data.api

import android.content.Context
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import org.galio.bussantiago.data.entity.BusStopRequest
import org.galio.bussantiago.data.exception.NetworkConnectionException
import org.galio.bussantiago.data.exception.ServiceException
import retrofit2.Call
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.io.IOException
import java.net.ConnectException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit

private const val BASE_URL = "https://app.tussa.org/tussa/api/"

private const val MAX_IMAGE_BYTES = 4L * 1024 * 1024

internal class ApiClient(
  private val context: Context,
  baseEndpoint: String = BASE_URL
) {

  private val service: ApiService

  init {
    val interceptor = HttpLoggingInterceptor().apply {
      level = HttpLoggingInterceptor.Level.BODY
    }

    val client = OkHttpClient.Builder()
      .connectTimeout(20, TimeUnit.SECONDS) // time to establish connection (default 10)
      .readTimeout(20, TimeUnit.SECONDS)    // time to wait for server response (default 10)
      .writeTimeout(20, TimeUnit.SECONDS)   // time to send request data (default 10)
      .addInterceptor { chain ->
        val request = chain.request()
        // Avoid logging coordinates or buffering streaming images in the body logger.
        val path = request.url.encodedPath
        when {
          "/paradas/" in path -> chain.proceed(request)
          "/imagenes/" in path -> chain.proceed(request).also {
            // Retrofit would otherwise buffer the entire error body.
            if (!it.isSuccessful) {
              it.close()
              throw IOException("Image unavailable")
            }
          }
          else -> interceptor.intercept(chain)
        }
      }
      .build()

    val retrofit = Retrofit.Builder()
      .baseUrl(baseEndpoint)
      .client(client)
      .addConverterFactory(GsonConverterFactory.create())
      .build()

    service = retrofit.create(ApiService::class.java)
  }

  fun getPlaces() = callService { service.getPlaces() }

  fun getPlaceImage(imageId: String): Result<ByteArray> =
    callService { service.getPlaceImage(imageId) }.mapCatching { response ->
      response.use {
        val source = it.source()
        if (it.contentLength() > MAX_IMAGE_BYTES || source.request(MAX_IMAGE_BYTES + 1)) {
          throw ServiceException()
        }
        source.readByteArray()
      }
    }

  fun getLines() = callService {
    service.getLines()
  }

  fun getLineDetails(id: Int) = callService {
    service.getLineDetails(id)
  }

  fun getBusStopRemainingTimes(code: String) = callService {
    service.getBusStopRemainingTimes(code)
  }

  fun getNearbyStops(latitude: Double, longitude: Double) = callService {
    service.getNearbyStops(latitude, longitude)
  }

  fun searchBusStop(request: BusStopRequest) = callService {
    service.searchBusStop(request)
  }

  private fun <T> callService(callback: () -> Call<T>): Result<T> {
    return try {
      val response = callback().execute()
      val responseBody = response.body()
      if (response.isSuccessful && responseBody != null) {
        Result.success(responseBody)
      } else {
        Result.failure(ServiceException())
      }
    } catch (e: IOException) {
      val exception = when (e) {
        is UnknownHostException, is ConnectException -> NetworkConnectionException()
        else -> ServiceException()
      }
      Result.failure(exception)
    }
  }
}
