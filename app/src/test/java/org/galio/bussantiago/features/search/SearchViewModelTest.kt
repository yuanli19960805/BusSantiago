package org.galio.bussantiago.features.search

import androidx.arch.core.executor.testing.InstantTaskExecutorRule
import androidx.lifecycle.Observer
import org.galio.bussantiago.R
import org.galio.bussantiago.common.Resource
import org.galio.bussantiago.common.mapper.BusStopUiMapper
import org.galio.bussantiago.common.model.BusStopUiModel
import org.galio.bussantiago.core.GetBusStopFavorites
import org.galio.bussantiago.core.GetNearbyStops
import org.galio.bussantiago.core.Places
import org.galio.bussantiago.core.SearchAllBusStops
import org.galio.bussantiago.core.StopSearchHistory
import org.galio.bussantiago.core.model.BusStopFavorite
import org.galio.bussantiago.core.model.BusStopSearch
import org.galio.bussantiago.core.model.Coordinates
import org.galio.bussantiago.core.model.NearbyStop
import org.galio.bussantiago.core.model.Place
import org.galio.bussantiago.framework.analytics.AnalyticsEvents
import org.galio.bussantiago.framework.analytics.AnalyticsParams
import org.galio.bussantiago.framework.analytics.AnalyticsTracker
import org.galio.bussantiago.framework.analytics.Screens
import org.galio.bussantiago.navigation.NavScreen
import org.galio.bussantiago.util.TestUseCaseExecutor
import org.galio.bussantiago.util.mock
import org.galio.bussantiago.util.thenFailure
import org.galio.bussantiago.util.thenSuccess
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestRule
import org.mockito.BDDMockito.verify
import org.mockito.Mockito.verifyNoInteractions
import org.mockito.kotlin.whenever

class SearchViewModelTest {

  @get:Rule
  var rule: TestRule = InstantTaskExecutorRule()

  private val executor = TestUseCaseExecutor()
  private val searchAllBusStops = mock<SearchAllBusStops>()
  private val favorites = mock<GetBusStopFavorites>()
  private val history = mock<StopSearchHistory>()
  private val nearby = mock<GetNearbyStops>()
  private val places = mock<Places>()
  private val analyticsTracker = mock<AnalyticsTracker>()
  private val busStopUiMapper = mock<BusStopUiMapper>()
  private val busStopsObserver = mock<Observer<Resource<List<BusStopSearch>>>>()
  private val searchEventObserver = mock<Observer<SearchEvent>>()
  private val navEventObserver = mock<Observer<NavScreen>>()

  private val searchViewModel = SearchViewModel(
    executor, searchAllBusStops, analyticsTracker, busStopUiMapper, favorites, history, nearby, places
  )

  @Before
  fun setUp() {
    whenever(history.record("53")).thenSuccess(Unit)
    searchViewModel.busStops.observeForever(busStopsObserver)
    searchViewModel.searchEvent.observeForever(searchEventObserver)
    searchViewModel.navigationEvent.observeForever(navEventObserver)
  }

  @Test
  fun `load all bus stops successfully should return the data received`() {
    val busStops = listOf<BusStopSearch>(mock())
    whenever(searchAllBusStops()).thenSuccess(busStops)

    searchViewModel.loadBusStops()

    verify(busStopsObserver).onChanged(Resource.loading())
    verify(busStopsObserver).onChanged(Resource.success(busStops))
  }

  @Test
  fun `when load all bus stops fails should return the exception`() {
    val exception = mock<Exception>()
    whenever(searchAllBusStops()).thenFailure(exception)

    searchViewModel.loadBusStops()

    verify(busStopsObserver).onChanged(Resource.loading())
    verify(busStopsObserver).onChanged(Resource.error(exception))
  }

  @Test
  fun `when onMarkerClicked should navigate to MapMarker with mapped model`() {
    val busStopSearch = stop("53")
    val busStopUiModel = mock<BusStopUiModel>()
    whenever(busStopUiMapper.map(busStopSearch)).thenReturn(busStopUiModel)

    searchViewModel.onMarkerClicked(busStopSearch)

    verify(history).record("53")

    verify(navEventObserver).onChanged(NavScreen.MapMarker(busStopUiModel))
  }

  @Test
  fun `when onMarkerCentered should navigate to MapMarker with mapped model`() {
    val busStopSearch = stop("53")
    val busStopUiModel = mock<BusStopUiModel>()
    whenever(busStopUiMapper.map(busStopSearch)).thenReturn(busStopUiModel)

    searchViewModel.onMarkerCentered(busStopSearch)

    verify(navEventObserver).onChanged(NavScreen.MapMarker(busStopUiModel))
  }

  @Test
  fun `when onSuggestionItemClicked should show info window with model received`() {
    val busStopSearch = stop("53")

    searchViewModel.onSuggestionItemClicked(busStopSearch)

    verify(history).record("53")

    verify(searchEventObserver).onChanged(SearchEvent.ShowMapInfoWindow(busStopSearch))
  }

  @Test
  fun `when onClearTextButtonClicked should clear the search text`() {
    searchViewModel.onClearTextButtonClicked()

    verify(searchEventObserver).onChanged(SearchEvent.ClearSearchText)
  }

  @Test
  fun `when onMyLocationButtonClicked should show my location`() {
    searchViewModel.onMyLocationButtonClicked()

    verify(searchEventObserver).onChanged(SearchEvent.ShowMapMyLocation)
  }

  @Test
  fun `when onFavoritesActionButtonClicked should navigate to the expected screen`() {
    searchViewModel.onFavoritesActionButtonClicked()

    verify(navEventObserver).onChanged(NavScreen.Favorites)
  }

  @Test
  fun `when onLinesActionButtonClicked should navigate to the expected screen`() {
    searchViewModel.onLinesActionButtonClicked()

    verify(navEventObserver).onChanged(NavScreen.Lines)
  }

  @Test
  fun `when onAboutActionButtonClicked should navigate to the expected screen`() {
    searchViewModel.onAboutActionButtonClicked()

    verify(navEventObserver).onChanged(NavScreen.About)
  }

  @Test
  fun `when init is called should track the Search screen`() {
    whenever(searchAllBusStops()).thenSuccess(emptyList())

    searchViewModel.init()

    verify(analyticsTracker).trackScreen(Screens.SEARCH)
  }

  @Test
  fun `when a suggestion is clicked should track the select suggestion event`() {
    val busStopSearch = mock<BusStopSearch>()
    whenever(busStopSearch.code).thenReturn("53")
    whenever(busStopSearch.name).thenReturn("As Pereiras")

    searchViewModel.onSuggestionItemClicked(busStopSearch)

    verify(analyticsTracker).trackEvent(
      AnalyticsEvents.SELECT_SUGGESTION,
      mapOf(
        AnalyticsParams.STOP_CODE to "53",
        AnalyticsParams.STOP_NAME to "As Pereiras"
      )
    )
  }

  @Test
  fun `empty search resolves current stops and puts favorites first without duplicates`() {
    val stops = listOf(stop("8"), stop("9"), stop("53"))
    whenever(searchAllBusStops()).thenSuccess(stops)
    whenever(favorites()).thenSuccess(listOf(BusStopFavorite("9", "Old name")))
    whenever(history.recentCodes()).thenSuccess(listOf("53", "9", "retired", "8"))
    searchViewModel.loadBusStops()

    searchViewModel.onEmptySearchChanged(true)

    assertEquals(
      listOf(
        SearchSuggestion.Section(R.string.favorites),
        SearchSuggestion.Stop(stops[1]),
        SearchSuggestion.Section(R.string.recent_stops),
        SearchSuggestion.Stop(stops[2], recent = true),
        SearchSuggestion.Stop(stops[0], recent = true),
        SearchSuggestion.ClearHistory
      ),
      searchViewModel.suggestions.value
    )
    searchViewModel.onEmptySearchChanged(false)
    assertEquals(emptyList<SearchSuggestion>(), searchViewModel.suggestions.value)
  }

  @Test
  fun `removing one recent and clearing the rest leaves favorites visible`() {
    val favorite = stop("9")
    whenever(searchAllBusStops()).thenSuccess(listOf(favorite, stop("8"), stop("53")))
    whenever(favorites()).thenSuccess(listOf(BusStopFavorite("9", favorite.name)))
    whenever(history.recentCodes()).thenSuccess(listOf("53", "8"))
    whenever(history.remove("8")).thenSuccess(Unit)
    whenever(history.clear()).thenSuccess(Unit)
    searchViewModel.loadBusStops()
    searchViewModel.onEmptySearchChanged(true)

    whenever(history.recentCodes()).thenSuccess(listOf("53"))
    searchViewModel.removeRecent("8")
    verify(history).remove("8")
    assertEquals(
      listOf("9", "53"),
      searchViewModel.suggestions.value?.filterIsInstance<SearchSuggestion.Stop>()?.map { it.stop.code }
    )

    whenever(history.recentCodes()).thenSuccess(emptyList())
    searchViewModel.clearHistory()
    verify(history).clear()
    assertEquals(
      listOf(SearchSuggestion.Section(R.string.favorites), SearchSuggestion.Stop(favorite)),
      searchViewModel.suggestions.value
    )
  }

  @Test
  fun `a failed history write still opens the chosen stop`() {
    val stop = stop("53")
    whenever(history.record(stop.code)).thenFailure(Exception())

    searchViewModel.onSuggestionItemClicked(stop)

    verify(searchEventObserver).onChanged(SearchEvent.ShowMapInfoWindow(stop))
  }

  @Test
  fun `with no location callback only local rows are shown and no network request is made`() {
    val stops = listOf(stop("53"))
    whenever(searchAllBusStops()).thenSuccess(stops)
    whenever(history.recentCodes()).thenSuccess(listOf("53"))
    whenever(favorites()).thenSuccess(emptyList())
    searchViewModel.loadBusStops()

    searchViewModel.onEmptySearchChanged(true)

    verifyNoInteractions(nearby)
    assertEquals(
      listOf(
        SearchSuggestion.Section(R.string.recent_stops),
        SearchSuggestion.Stop(stops.first(), recent = true),
        SearchSuggestion.ClearHistory
      ),
      searchViewModel.suggestions.value
    )
  }

  @Test
  fun `nearby results follow local rows and survive clearing recent history`() {
    val center = Coordinates(0.0, 0.0)
    val stops = listOf(stop("8"), stop("9"), stop("53"))
    val match = NearbyStop(stops.first(), 75.0)
    whenever(searchAllBusStops()).thenSuccess(stops)
    whenever(history.recentCodes()).thenSuccess(listOf("53"))
    whenever(favorites()).thenSuccess(listOf(BusStopFavorite("9", "Parque")))
    whenever(nearby(center, stops)).thenSuccess(listOf(match))
    whenever(history.clear()).thenSuccess(Unit)
    searchViewModel.loadBusStops()
    searchViewModel.onEmptySearchChanged(true)

    val request = searchViewModel.searchEvent.value as SearchEvent.RequestNearbyLocation
    searchViewModel.onLocationAvailable(request.request, center)

    val sections = searchViewModel.suggestions.value.orEmpty().filterIsInstance<SearchSuggestion.Section>()
    assertEquals(
      listOf(R.string.favorites, R.string.recent_stops, R.string.nearby_stops),
      sections.map { it.title }
    )
    whenever(history.recentCodes()).thenSuccess(emptyList())
    searchViewModel.clearHistory()
    assertEquals(SearchSuggestion.Nearby(match), searchViewModel.suggestions.value?.last())
    verify(nearby).invoke(center, stops)
  }

  @Test
  fun `late location callbacks cannot submit coordinates after typing or reopening search`() {
    val stops = listOf(stop("53"))
    whenever(searchAllBusStops()).thenSuccess(stops)
    whenever(history.recentCodes()).thenSuccess(emptyList())
    whenever(favorites()).thenSuccess(emptyList())
    searchViewModel.loadBusStops()
    searchViewModel.onEmptySearchChanged(true)
    val previous = searchViewModel.searchEvent.value as SearchEvent.RequestNearbyLocation

    searchViewModel.onEmptySearchChanged(false)
    searchViewModel.onLocationAvailable(previous.request, Coordinates(0.0, 0.0))
    searchViewModel.onEmptySearchChanged(true)
    searchViewModel.onLocationAvailable(previous.request, Coordinates(0.0, 0.0))

    verifyNoInteractions(nearby)
    assertEquals(emptyList<SearchSuggestion>(), searchViewModel.suggestions.value)
  }

  @Test
  fun `nearby errors leave favorites available`() {
    val center = Coordinates(0.0, 0.0)
    val stops = listOf(stop("8"))
    whenever(searchAllBusStops()).thenSuccess(stops)
    whenever(history.recentCodes()).thenSuccess(emptyList())
    whenever(favorites()).thenSuccess(listOf(BusStopFavorite("8", "Parque")))
    whenever(nearby(center, stops)).thenFailure(Exception())
    searchViewModel.loadBusStops()
    searchViewModel.onEmptySearchChanged(true)

    val request = searchViewModel.searchEvent.value as SearchEvent.RequestNearbyLocation
    searchViewModel.onLocationAvailable(request.request, center)

    verify(searchEventObserver).onChanged(SearchEvent.NearbyError)
    assertEquals(SearchSuggestion.Stop(stops.first()), searchViewModel.suggestions.value?.last())
  }

  @Test
  fun `places are disabled until requested and can be hidden independently`() {
    val place = Place(1, "Museo", "Praza", null, Coordinates(0.0, 0.0))
    whenever(places.getAll()).thenSuccess(listOf(place))
    assertEquals(PlaceLayerState(), searchViewModel.placeLayer.value)

    searchViewModel.onPlacesToggled(true)
    assertEquals(PlaceLayerState(true, listOf(place)), searchViewModel.placeLayer.value)
    searchViewModel.onPlacesToggled(false)

    assertEquals(PlaceLayerState(), searchViewModel.placeLayer.value)
    verify(places).getAll()
    verifyNoInteractions(nearby)
  }

  @Test
  fun `a failed place lookup and an empty list reset the switch with different messages`() {
    whenever(places.getAll()).thenFailure(Exception())
    searchViewModel.onPlacesToggled(true)
    assertEquals(PlaceLayerState(), searchViewModel.placeLayer.value)
    verify(searchEventObserver).onChanged(SearchEvent.PlacesError)

    whenever(places.getAll()).thenSuccess(emptyList())
    searchViewModel.onPlacesToggled(true)
    assertEquals(PlaceLayerState(), searchViewModel.placeLayer.value)
    verify(searchEventObserver).onChanged(SearchEvent.NoPlaces)
  }

  @Test
  fun `a place response cannot put markers back after the layer is hidden`() {
    val place = Place(1, "Museo", "Praza", null, Coordinates(0.0, 0.0))
    whenever(places.getAll()).thenSuccess(listOf(place))
    searchViewModel.placeLayer.observeForever {
      if (it.enabled && it.places.isEmpty()) searchViewModel.onPlacesToggled(false)
    }

    searchViewModel.onPlacesToggled(true)

    assertEquals(PlaceLayerState(), searchViewModel.placeLayer.value)
  }

  private fun stop(code: String) =
    BusStopSearch(code.toInt(), code, "Parque", null, Coordinates(42.0, -8.0), emptyList())
}
