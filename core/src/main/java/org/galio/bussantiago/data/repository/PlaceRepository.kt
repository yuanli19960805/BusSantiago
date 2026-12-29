package org.galio.bussantiago.data.repository

import org.galio.bussantiago.core.Places
import org.galio.bussantiago.core.model.Coordinates
import org.galio.bussantiago.core.model.Place
import org.galio.bussantiago.data.api.ApiClient
import org.galio.bussantiago.data.exception.ServiceException
import org.galio.bussantiago.data.local.room.PlaceDao
import org.galio.bussantiago.data.local.room.entity.PlaceEntity
import java.util.concurrent.TimeUnit

private val CACHE_LIFETIME = TimeUnit.DAYS.toMillis(7)
private val IMAGE_ID = Regex("[0-9a-fA-F]{8}(-[0-9a-fA-F]{4}){3}-[0-9a-fA-F]{12}")

internal class PlaceRepository(
  private val apiClient: ApiClient,
  private val dao: PlaceDao
) : Places {

  override fun getAll(): Result<List<Place>> {
    val cached = runCatching { dao.getAll() }.getOrDefault(emptyList())
    val now = System.currentTimeMillis()
    if (cached.isNotEmpty() && now - cached.first().updatedAt in 0 until CACHE_LIFETIME) {
      return Result.success(cached.map { it.toDomain() })
    }

    val fetched = try {
      apiClient.getPlaces().map { rows ->
        rows.map {
          require(it.nombre.isNotBlank())
          require(it.coordenadas.latitud in -90.0..90.0 && it.coordenadas.longitud in -180.0..180.0)
          PlaceEntity(
            it.id, it.nombre, it.direccion, it.imagen?.takeIf(IMAGE_ID::matches),
            it.coordenadas.latitud, it.coordenadas.longitud, now
          )
        }.distinctBy { it.id }
      }
    } catch (_: Exception) {
      Result.failure(ServiceException())
    }

    if (fetched.isFailure && cached.isNotEmpty()) return Result.success(cached.map { it.toDomain() })
    return fetched.map { places ->
      // A storage error should not prevent a successful response from appearing on the map.
      runCatching { dao.replace(places) }
      places.map { it.toDomain() }
    }
  }

  override fun getImage(imageId: String): Result<ByteArray> {
    if (!IMAGE_ID.matches(imageId)) return Result.failure(ServiceException())
    return apiClient.getPlaceImage(imageId)
  }

  private fun PlaceEntity.toDomain() =
    Place(id, name, address, imageId, Coordinates(latitude, longitude))
}
