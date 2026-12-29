package org.galio.bussantiago.features.search

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import org.galio.bussantiago.R
import org.galio.bussantiago.common.BaseViewModel
import org.galio.bussantiago.common.Resource
import org.galio.bussantiago.common.SingleLiveEvent
import org.galio.bussantiago.common.mapper.BusStopUiMapper
import org.galio.bussantiago.core.GetBusStopFavorites
import org.galio.bussantiago.core.GetNearbyStops
import org.galio.bussantiago.core.Places
import org.galio.bussantiago.core.SearchAllBusStops
import org.galio.bussantiago.core.StopSearchHistory
import org.galio.bussantiago.core.model.BusStopSearch
import org.galio.bussantiago.core.model.Coordinates
import org.galio.bussantiago.core.model.Place
import org.galio.bussantiago.executor.UseCaseExecutor
import org.galio.bussantiago.framework.analytics.AnalyticsEvents
import org.galio.bussantiago.framework.analytics.AnalyticsParams
import org.galio.bussantiago.framework.analytics.AnalyticsTracker
import org.galio.bussantiago.framework.analytics.Screens
import org.galio.bussantiago.navigation.NavScreen

internal data class PlaceLayerState(
  val enabled: Boolean = false,
  val places: List<Place> = emptyList()
)

class SearchViewModel(
  private val executor: UseCaseExecutor,
  private val searchAllBusStops: SearchAllBusStops,
  private val analyticsTracker: AnalyticsTracker,
  private val busStopUiMapper: BusStopUiMapper,
  private val getBusStopFavorites: GetBusStopFavorites,
  private val history: StopSearchHistory,
  private val getNearbyStops: GetNearbyStops,
  private val places: Places
) : BaseViewModel(executor) {

  private val _placeLayer = MutableLiveData(PlaceLayerState())
  internal val placeLayer: LiveData<PlaceLayerState> get() = _placeLayer
  private var placeRequest = 0
  private val _searchEvent = SingleLiveEvent<SearchEvent>()
  private val _busStops = MutableLiveData<Resource<List<BusStopSearch>>>()
  private val _suggestions = MutableLiveData<List<SearchSuggestion>>()
  private var emptySearchActive = false
  private var suggestionRequest = 0
  private var nearbyRequest = 0
  private var localRows = emptyList<SearchSuggestion>()
  private var nearbyRows = emptyList<SearchSuggestion>()
  private val _navigationEvent = SingleLiveEvent<NavScreen>()

  val busStops: LiveData<Resource<List<BusStopSearch>>>
    get() = _busStops

  internal val suggestions: LiveData<List<SearchSuggestion>>
    get() = _suggestions

  val searchEvent: LiveData<SearchEvent>
    get() = _searchEvent

  val navigationEvent: LiveData<NavScreen>
    get() = _navigationEvent

  fun init() {
    analyticsTracker.trackScreen(Screens.SEARCH)
    loadBusStops()
  }

  fun loadBusStops() {
    _busStops.value = Resource.loading()
    executor(
      useCase = { searchAllBusStops() },
      onSuccess = {
        _busStops.value = Resource.success(it)
        if (emptySearchActive) refreshSuggestions()
      },
      onError = {
        _busStops.value = Resource.error(it)
      }
    )
  }

  internal fun onPlacesToggled(show: Boolean) {
    val request = ++placeRequest
    _placeLayer.value = PlaceLayerState(enabled = show)
    if (!show) return
    executor(
      useCase = { places.getAll() },
      onSuccess = { items ->
        if (request == placeRequest) {
          _placeLayer.value = PlaceLayerState(enabled = items.isNotEmpty(), places = items)
          if (items.isEmpty()) _searchEvent.value = SearchEvent.NoPlaces
        }
      },
      onError = {
        if (request == placeRequest) {
          _placeLayer.value = PlaceLayerState()
          _searchEvent.value = SearchEvent.PlacesError
        }
      }
    )
  }

  internal fun onEmptySearchChanged(active: Boolean) {
    if (active == emptySearchActive) return
    emptySearchActive = active
    if (active) {
      refreshSuggestions()
      requestNearbyLocation()
    } else {
      localRows = emptyList()
      nearbyRows = emptyList()
      _suggestions.value = emptyList()
    }
  }

  internal fun requestNearbyLocation() {
    if (emptySearchActive) _searchEvent.value = SearchEvent.RequestNearbyLocation(++nearbyRequest)
  }

  internal fun onLocationAvailable(request: Int, center: Coordinates) {
    if (!emptySearchActive || request != nearbyRequest) return
    val stops = _busStops.value?.getOrNull() ?: return
    executor(
      useCase = { getNearbyStops(center, stops) },
      onError = {
        if (emptySearchActive && request == nearbyRequest) _searchEvent.value = SearchEvent.NearbyError
      },
      onSuccess = { nearby ->
        if (emptySearchActive && request == nearbyRequest && nearby.isNotEmpty()) {
          nearbyRows = listOf(SearchSuggestion.Section(R.string.nearby_stops)) +
            nearby.map { SearchSuggestion.Nearby(it) }
          _suggestions.value = localRows + nearbyRows
        }
      }
    )
  }

  private fun refreshSuggestions() {
    val stops = _busStops.value?.getOrNull() ?: return
    val request = ++suggestionRequest
    executor(
      useCase = {
        Result.success(
          searchSuggestions(
            stops,
            getBusStopFavorites().getOrNull().orEmpty(),
            history.recentCodes().getOrNull().orEmpty()
          )
        )
      },
      onSuccess = {
        if (emptySearchActive && request == suggestionRequest) {
          localRows = it
          _suggestions.value = localRows + nearbyRows
        }
      }
    )
  }

  internal fun removeRecent(code: String) = editHistory { history.remove(code) }

  internal fun clearHistory() = editHistory { history.clear() }

  private fun editHistory(action: () -> Result<Unit>) {
    executor(
      useCase = action,
      onSuccess = { if (emptySearchActive) refreshSuggestions() },
      onError = { _searchEvent.value = SearchEvent.HistoryError }
    )
  }

  private fun remember(stop: BusStopSearch) {
    executor(
      useCase = { history.record(stop.code) },
      onSuccess = { if (emptySearchActive) refreshSuggestions() }
    )
  }

  fun onMarkerClicked(busStopSearch: BusStopSearch) {
    remember(busStopSearch)
    _navigationEvent.value = NavScreen.MapMarker(busStopUiMapper.map(busStopSearch))
  }

  fun onMarkerCentered(busStopSearch: BusStopSearch) {
    _navigationEvent.value = NavScreen.MapMarker(busStopUiMapper.map(busStopSearch))
  }

  fun onSuggestionItemClicked(busStopSearch: BusStopSearch) {
    remember(busStopSearch)
    analyticsTracker.trackEvent(
      AnalyticsEvents.SELECT_SUGGESTION,
      mapOf(
        AnalyticsParams.STOP_CODE to busStopSearch.code,
        AnalyticsParams.STOP_NAME to busStopSearch.name
      )
    )
    _searchEvent.value = SearchEvent.ShowMapInfoWindow(busStopSearch)
  }

  fun onClearTextButtonClicked() {
    _searchEvent.value = SearchEvent.ClearSearchText
  }

  fun onMyLocationButtonClicked() {
    _searchEvent.value = SearchEvent.ShowMapMyLocation
  }

  fun onFavoritesActionButtonClicked() {
    _navigationEvent.value = NavScreen.Favorites
  }

  fun onLinesActionButtonClicked() {
    _navigationEvent.value = NavScreen.Lines
  }

  fun onAboutActionButtonClicked() {
    _navigationEvent.value = NavScreen.About
  }
}
