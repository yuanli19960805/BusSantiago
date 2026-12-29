package org.galio.bussantiago.features.search

import org.galio.bussantiago.core.model.BusStopSearch

sealed class SearchEvent {
  data class ShowMapInfoWindow(val busStopSearch: BusStopSearch) : SearchEvent()
  data class RequestNearbyLocation(val request: Int) : SearchEvent()
  data object NearbyError : SearchEvent()
  data object PlacesError : SearchEvent()
  data object NoPlaces : SearchEvent()
  data object HistoryError : SearchEvent()
  data object ClearSearchText : SearchEvent()
  data object ShowMapMyLocation : SearchEvent()
}
