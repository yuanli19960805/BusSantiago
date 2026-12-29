package org.galio.bussantiago.domain

import org.galio.bussantiago.core.GetNearbyStops
import org.galio.bussantiago.core.model.BusStopSearch
import org.galio.bussantiago.core.model.Coordinates
import org.galio.bussantiago.core.model.NearbyStop
import org.galio.bussantiago.data.repository.SearchBusStopRepository
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

private const val EARTH_RADIUS_METERS = 6_371_000.0
private const val MAX_NEARBY_STOPS = 30

internal class GetNearbyStopsImpl(
  private val searchBusStopRepository: SearchBusStopRepository
) : GetNearbyStops {

  override fun invoke(
    center: Coordinates,
    mapStops: List<BusStopSearch>
  ): Result<List<NearbyStop>> {
    val response = searchBusStopRepository.getNearbyStops(center)
    val candidates = response.getOrElse {
      mapStops.map { stop -> NearbyStop(stop, center.distanceTo(stop.coordinates)) }
    }
    val matches = candidates.asSequence()
      .filter { it.stop.lines.isNotEmpty() && it.distanceMeters.isFinite() && it.distanceMeters >= 0 }
      .sortedBy { it.distanceMeters }
      .distinctBy { it.stop.code }
      .take(MAX_NEARBY_STOPS)
      .toList()

    // Preserve a network error if no usable local data exists. A successful [] is authoritative.
    return if (response.isFailure && matches.isEmpty()) response else Result.success(matches)
  }

  // Straight-line distance for stops in the local cache, using the haversine formula.
  private fun Coordinates.distanceTo(other: Coordinates): Double {
    val dLat = sin(Math.toRadians(other.latitude - latitude) / 2)
    val dLon = sin(Math.toRadians(other.longitude - longitude) / 2)
    val a = dLat * dLat + cos(Math.toRadians(latitude)) * cos(Math.toRadians(other.latitude)) * dLon * dLon
    return 2 * EARTH_RADIUS_METERS * asin(sqrt(a.coerceIn(0.0, 1.0)))
  }
}
