package org.galio.bussantiago.core

import org.galio.bussantiago.core.model.BusStopSearch
import org.galio.bussantiago.core.model.Coordinates
import org.galio.bussantiago.core.model.NearbyStop

interface GetNearbyStops {
  /** Uses the stops already loaded on the map when the server is unavailable. */
  operator fun invoke(
    center: Coordinates,
    mapStops: List<BusStopSearch>
  ): Result<List<NearbyStop>>
}
