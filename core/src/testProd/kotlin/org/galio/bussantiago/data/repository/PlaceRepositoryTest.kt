package org.galio.bussantiago.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okio.Buffer
import org.galio.bussantiago.core.model.Coordinates
import org.galio.bussantiago.core.model.Place
import org.galio.bussantiago.data.api.ApiClient
import org.galio.bussantiago.data.local.room.BusSantiagoDatabase
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PlaceRepositoryTest {

  private val server = MockWebServer()
  private val context: Context = ApplicationProvider.getApplicationContext()
  private val imageId = "00000000-0000-0000-0000-000000000001"
  private val place = Place(1, "Museo", "Praza", imageId, Coordinates(0.0, 1.0))
  private lateinit var database: BusSantiagoDatabase
  private lateinit var places: PlaceRepository

  @Before
  fun setUp() {
    server.start()
    openDatabase()
  }

  private fun openDatabase() {
    database = Room.databaseBuilder(context, BusSantiagoDatabase::class.java, "places-test.db")
      .allowMainThreadQueries()
      .build()
    places = PlaceRepository(ApiClient(context, server.url("/").toString()), database.placeDao())
  }

  @After
  fun tearDown() {
    database.close()
    server.shutdown()
  }

  @Test
  fun `cached places survive reopening and a failed refresh`() {
    val json = """
      [{"id":1,"nombre":"Museo","direccion":"Praza","imagen":"$imageId",
        "coordenadas":{"latitud":0.0,"longitud":1.0}}]
    """
    server.enqueue(MockResponse().setBody(json))
    assertEquals(listOf(place), places.getAll().getOrThrow())
    assertEquals("/lugares-interes", server.takeRequest().path)
    database.close()
    openDatabase()

    server.enqueue(MockResponse().setResponseCode(503))
    assertEquals(listOf(place), places.getAll().getOrThrow())
    assertEquals(1, server.requestCount)

    val dao = database.placeDao()
    dao.replace(dao.getAll().map { it.copy(updatedAt = 0) })
    assertEquals(listOf(place), places.getAll().getOrThrow())
    assertEquals(2, server.requestCount)
    assertEquals(1, dao.getAll().size)

    server.enqueue(MockResponse().setBody("[]"))
    assertTrue(places.getAll().getOrThrow().isEmpty())
    assertTrue(dao.getAll().isEmpty())
  }

  @Test
  fun `an error without a cache is different from an empty list`() {
    server.enqueue(MockResponse().setResponseCode(503))
    server.enqueue(MockResponse().setBody("[]"))
    assertTrue(places.getAll().isFailure)
    assertTrue(places.getAll().getOrThrow().isEmpty())
  }

  @Test
  fun `only a valid image id is requested and image errors are optional`() {
    assertTrue(places.getImage("unavailable").isFailure)
    assertEquals(0, server.requestCount)
    val bytes = byteArrayOf(1, 2, 3)
    server.enqueue(MockResponse().setBody(Buffer().write(bytes)))
    assertArrayEquals(bytes, places.getImage(imageId).getOrThrow())
    assertEquals("/imagenes/$imageId", server.takeRequest().path)
    server.enqueue(MockResponse().setResponseCode(404))
    assertTrue(places.getImage(imageId).isFailure)
  }

  @Test
  fun `an oversized chunked photo is rejected even with no content length`() {
    val body = Buffer().write(ByteArray(4 * 1024 * 1024 + 1))
    server.enqueue(MockResponse().setChunkedBody(body, 8192))
    assertTrue(places.getImage(imageId).isFailure)
  }
}
