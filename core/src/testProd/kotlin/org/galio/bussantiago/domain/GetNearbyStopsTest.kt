package org.galio.bussantiago.domain

import androidx.test.core.app.ApplicationProvider
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.galio.bussantiago.core.model.BusStopSearch
import org.galio.bussantiago.core.model.Coordinates
import org.galio.bussantiago.core.model.LineSearch
import org.galio.bussantiago.data.api.ApiClient
import org.galio.bussantiago.data.exception.ServiceException
import org.galio.bussantiago.data.mapper.BusStopSearchMapper
import org.galio.bussantiago.data.mapper.CoordinatesMapper
import org.galio.bussantiago.data.mapper.LineSearchMapper
import org.galio.bussantiago.data.repository.SearchBusStopRepository
import org.galio.bussantiago.util.mock
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class GetNearbyStopsTest {

  private val server = MockWebServer()
  private val center = Coordinates(0.0, 0.0)
  private val line = LineSearch("L1", "#f32621")
  private val local = BusStopSearch(7, "7", "Parque", null, Coordinates(0.0, 0.001), listOf(line))
  private lateinit var nearby: GetNearbyStopsImpl

  @Before
  fun setUp() {
    server.start()
    val client = ApiClient(ApplicationProvider.getApplicationContext(), server.url("/").toString())
    val mapper = BusStopSearchMapper(CoordinatesMapper(), LineSearchMapper())
    nearby = GetNearbyStopsImpl(SearchBusStopRepository(client, mapper, mock(), mock(), mock()))
  }

  @After
  fun tearDown() {
    server.shutdown()
  }

  @Test
  fun `sends an empty JSON object and lists served stops by distance with zone and line colors`() {
    val lines = """[{"sinoptico":"L1","estilo":"#f32621"}]"""
    fun stop(id: Int, distance: Double, routes: String) = """
      {"id":$id,"codigo":"00$id","nombre":"Praza","zona":"Norte","distancia":$distance,
       "coordenadas":{"latitud":0.0,"longitud":0.002},"lineas":$routes}
    """
    val body = listOf(stop(1, 90.0, lines), stop(2, 2.4, "[]"), stop(3, 80.2, lines))
    server.enqueue(MockResponse().setBody(body.joinToString(prefix = "[", postfix = "]")))

    val result = nearby(Coordinates(1.5, -2.5), listOf(local)).getOrThrow()

    val request = server.takeRequest()
    assertEquals("POST", request.method)
    assertEquals("/paradas/1.5/-2.5", request.path)
    assertEquals("{}", request.body.readUtf8())
    assertEquals(listOf("3", "1"), result.map { it.stop.code })
    assertEquals(80.2, result.first().distanceMeters, 0.001)
    assertEquals("Norte", result.first().stop.zone)
    assertEquals(listOf(line), result.first().stop.lines)
  }

  @Test
  fun `an empty response does not invent stops from the map`() {
    server.enqueue(MockResponse().setBody("[]"))
    assertTrue(nearby(center, listOf(local)).getOrThrow().isEmpty())
  }

  @Test
  fun `service failures calculate local distances only for stops with lines`() {
    server.enqueue(MockResponse().setResponseCode(503))
    val farther = local.copy(code = "8", coordinates = Coordinates(0.002, 0.0))
    val unserved = local.copy(code = "9", lines = emptyList())

    val result = nearby(center, listOf(farther, local, unserved)).getOrThrow()

    assertEquals(listOf("7", "8"), result.map { it.stop.code })
    assertEquals(111.2, result.first().distanceMeters, 0.1)
    assertEquals(222.4, result.last().distanceMeters, 0.1)
  }

  @Test
  fun `offline search takes the nearest thirty distinct stop codes`() {
    server.enqueue(MockResponse().setResponseCode(503))
    val stops = (35 downTo 1).map {
      local.copy(id = it, code = it.toString(), coordinates = Coordinates(0.0, it * 0.001))
    }

    val result = nearby(center, stops + stops.last()).getOrThrow()

    assertEquals((1..30).map(Int::toString), result.map { it.stop.code })
  }

  @Test
  fun `an invalid response with no map data remains an error`() {
    server.enqueue(MockResponse().setBody("[{}]"))
    assertTrue(nearby(center, emptyList()).exceptionOrNull() is ServiceException)
  }
}
