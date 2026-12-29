package org.galio.bussantiago.features.search

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.os.Bundle
import android.text.TextUtils
import android.view.LayoutInflater
import android.view.Menu
import android.view.MenuInflater
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.view.MenuHost
import androidx.core.view.MenuProvider
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationServices
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.MapView
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.Marker
import com.google.android.gms.maps.model.MarkerOptions
import org.galio.bussantiago.R
import org.galio.bussantiago.common.animateToLatLng
import org.galio.bussantiago.common.clearText
import org.galio.bussantiago.common.disableMapButtons
import org.galio.bussantiago.common.handleException
import org.galio.bussantiago.common.hideKeyboard
import org.galio.bussantiago.common.initActionBar
import org.galio.bussantiago.common.moveToLatLng
import org.galio.bussantiago.common.showKeyboard
import org.galio.bussantiago.core.model.BusStopSearch
import org.galio.bussantiago.core.model.Coordinates
import org.galio.bussantiago.core.model.Place
import org.galio.bussantiago.databinding.SearchFragmentBinding
import org.galio.bussantiago.navigation.Navigator
import org.koin.android.ext.android.inject
import org.koin.androidx.viewmodel.ext.android.viewModel

private const val MAP_ZOOM = 18f

class SearchFragment : Fragment() {

  private var _binding: SearchFragmentBinding? = null
  private val binding get() = _binding!!

  internal val viewModel: SearchViewModel by viewModel()
  private val navigator: Navigator by lazy { Navigator(this) }
  private val searchUtils: SearchUtils by inject()

  private var mapView: MapView? = null
  private var googleMap: GoogleMap? = null
  private lateinit var requestPermissionLauncher: ActivityResultLauncher<Array<String>>
  private lateinit var fusedLocationClient: FusedLocationProviderClient

  private val placeMarkers = PlaceMarkers()
  private val busStopMarkers = mutableMapOf<Int, Marker>()
  private var selectedMarker: Marker? = null

  // The default location is the center of the city (Santiago de Compostela)
  private val defaultLocation = LatLng(42.877295815283944, -8.544272857240758)

  override fun onCreate(bundle: Bundle?) {
    super.onCreate(bundle)

    // Listener to intercept back button clicks
    activity?.onBackPressedDispatcher?.addCallback(
      this,
      object : OnBackPressedCallback(true) {
        override fun handleOnBackPressed() {
          if (_binding?.searchSuggestionsRecyclerView?.isVisible == true) {
            dismissSearch()
          } else {
            activity?.finish()
          }
        }
      }
    )

    requestPermissionLauncher =
      registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        if (_binding != null && requireContext().hasSearchLocationPermission()) {
          enableMyLocation()
          viewModel.requestNearbyLocation()
        }
      }

    fusedLocationClient = LocationServices.getFusedLocationProviderClient(requireActivity())
  }

  override fun onCreateView(
    inflater: LayoutInflater,
    container: ViewGroup?,
    savedInstanceState: Bundle?
  ): View {
    _binding = SearchFragmentBinding.inflate(inflater, container, false)
    val view = binding.root

    mapView = view.findViewById(R.id.mapView)
    mapView?.onCreate(savedInstanceState)
    mapView?.getMapAsync { map ->
      if (_binding?.root === view) setUpMap(map)
    }

    return view
  }

  override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
    super.onViewCreated(view, savedInstanceState)

    initActionBar(title = getString(R.string.app_name))

    setUpMenu()
    setUpSuggestions()
    setUpPlaces()

    viewModel.searchEvent.observe(viewLifecycleOwner) { event ->
      when (event) {
        SearchEvent.ClearSearchText -> clearSearchText()
        is SearchEvent.RequestNearbyLocation -> lastLocation {
          viewModel.onLocationAvailable(event.request, it)
        }
        SearchEvent.NearbyError ->
          Toast.makeText(requireContext(), R.string.nearby_error, Toast.LENGTH_SHORT).show()
        SearchEvent.PlacesError ->
          Toast.makeText(requireContext(), R.string.places_error, Toast.LENGTH_SHORT).show()
        SearchEvent.NoPlaces ->
          Toast.makeText(requireContext(), R.string.no_places, Toast.LENGTH_SHORT).show()
        SearchEvent.HistoryError ->
          Toast.makeText(requireContext(), R.string.search_history_error, Toast.LENGTH_SHORT).show()
        is SearchEvent.ShowMapInfoWindow -> showMapInfoWindow(event.busStopSearch)
        SearchEvent.ShowMapMyLocation -> centerInMyLocation()
      }
    }

    viewModel.busStops.observe(viewLifecycleOwner) { resource ->
      resource.fold(
        onLoading = {
          binding.progressBar.visibility = View.VISIBLE
          binding.searchAutocompleteTextView.isEnabled = false
          binding.closeButtonImageView.isEnabled = false
        },
        onError = {
          binding.progressBar.visibility = View.GONE
          handleException(it) { viewModel.loadBusStops() }
        },
        onSuccess = { busStops ->
          binding.progressBar.visibility = View.GONE
          setUpAutocompleteTextView(busStops)
          setUpCloseButtonImageView()
          addBusStopMarkers(busStops)
        }
      )
    }

    viewModel.navigationEvent.observe(viewLifecycleOwner) { navScreen ->
      navigator.navigate(navScreen)
    }

    viewModel.init()
  }

  private fun setUpPlaces() {
    binding.placesToggle.setOnClickListener {
      dismissSearch()
      viewModel.onPlacesToggled(binding.placesToggle.isChecked)
    }
    viewModel.placeLayer.observe(viewLifecycleOwner) { state ->
      binding.placesToggle.isChecked = state.enabled
      val loading = state.enabled && state.places.isEmpty()
      binding.placesToggle.setText(if (loading) R.string.loading_places else R.string.places)
      googleMap?.let { placeMarkers.show(requireContext(), it, state.places) }
    }
  }

  private fun setUpMap(map: GoogleMap) {
    googleMap = map
    placeMarkers.show(requireContext(), map, viewModel.placeLayer.value?.places.orEmpty())
    googleMap?.run {
      disableMapButtons()
      // We set the camera first in the default location
      moveToLatLng(defaultLocation, MAP_ZOOM)
      setOnMapClickListener { dismissSearch() }
      setOnMarkerClickListener { marker ->
        dismissSearch()
        when (val item = marker.tag) {
          is Place -> PlaceDialogFragment.newInstance(item).show(childFragmentManager, "place")
          is BusStopSearch -> {
            selectMarker(marker)
            viewModel.onMarkerClicked(item)
          }
        }
        true // Return true to consume the click and prevent default InfoWindow
      }
    }
    checkForLocationPermission()
  }

  private fun checkForLocationPermission() {
    if (requireContext().hasSearchLocationPermission()) {
      enableMyLocation()
    } else {
      requestPermissionLauncher.launch(
        arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
      )
    }
  }

  @SuppressLint("MissingPermission")
  private fun enableMyLocation() {
    googleMap?.isMyLocationEnabled = true
    binding.myLocationFAB.isVisible = !binding.searchSuggestionsRecyclerView.isVisible
    binding.myLocationFAB.setOnClickListener {
      viewModel.onMyLocationButtonClicked()
    }
    centerInMyLocation()
  }

  private fun centerInMyLocation() {
    lastLocation {
      googleMap?.animateToLatLng(LatLng(it.latitude, it.longitude), MAP_ZOOM)
    }
  }

  @SuppressLint("MissingPermission")
  private fun lastLocation(onAvailable: (Coordinates) -> Unit) {
    if (!requireContext().hasSearchLocationPermission()) return
    val owner = viewLifecycleOwner
    try {
      fusedLocationClient.lastLocation.addOnSuccessListener(requireActivity()) { location ->
        if (location != null && viewLifecycleOwnerLiveData.value === owner &&
          requireContext().hasSearchLocationPermission()
        ) {
          onAvailable(Coordinates(location.latitude, location.longitude))
        }
      }
    } catch (_: SecurityException) {
      // Permission may be revoked between checking and asking Play services.
    }
  }

  private fun setUpAutocompleteTextView(busStops: List<BusStopSearch>) {
    with(binding) {
      val adapter = BusStopSearchAdapter(
        context = requireContext(),
        busStops = busStops,
        searchUtils = searchUtils
      )
      searchAutocompleteTextView.run {
        setAdapter(adapter)
        setOnItemClickListener { _, _, position, _ ->
          adapter.getItem(position)?.let(::openSuggestion)
        }
        isEnabled = true
        clearText()
        clearFocus()
      }
    }
  }

  private fun setUpSuggestions() {
    val input = binding.searchAutocompleteTextView
    fun update() = viewModel.onEmptySearchChanged(input.hasFocus() && input.text.isEmpty())

    input.setOnFocusChangeListener { _, _ -> update() }
    input.doAfterTextChanged { update() }
    viewModel.suggestions.observe(viewLifecycleOwner) { rows ->
      binding.placesToggle.isVisible = rows.isEmpty()
      binding.myLocationFAB.isVisible = rows.isEmpty() && googleMap?.isMyLocationEnabled == true
      binding.searchSuggestionsRecyclerView.run {
        val scrollState = if (isVisible) layoutManager?.onSaveInstanceState() else null
        isVisible = rows.isNotEmpty()
        adapter = if (rows.isEmpty()) null else SearchSuggestionsAdapter(
          rows, ::openSuggestion, viewModel::removeRecent, viewModel::clearHistory
        )
        if (isVisible && scrollState != null) layoutManager?.onRestoreInstanceState(scrollState)
      }
    }
  }

  private fun openSuggestion(stop: BusStopSearch) {
    dismissSearch()
    viewModel.onSuggestionItemClicked(stop)
  }

  private fun dismissSearch() {
    hideKeyboard()
    binding.searchAutocompleteTextView.clearFocus()
  }

  private fun setUpCloseButtonImageView() {
    binding.closeButtonImageView.run {
      isEnabled = true
      setOnClickListener { viewModel.onClearTextButtonClicked() }
    }
  }

  private fun addBusStopMarkers(busStops: List<BusStopSearch>) {
    busStops.forEach { busStop ->
      val latLng = LatLng(busStop.coordinates.latitude, busStop.coordinates.longitude)

      googleMap?.addMarker(MarkerOptions().position(latLng))?.let { marker ->
        marker.tag = busStop
        busStopMarkers[busStop.id] = marker
      }
    }
  }

  private fun selectMarker(marker: Marker) {
    selectedMarker?.setIcon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_RED))
    marker.setIcon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_AZURE))
    selectedMarker = marker
  }

  private fun showMapInfoWindow(busStopSearch: BusStopSearch) {
    // Highlight the corresponding marker immediately
    busStopMarkers[busStopSearch.id]?.let { selectMarker(it) }

    // Set the text truncated in the edit text
    val searchTextView = binding.searchAutocompleteTextView
    val width: Int = searchTextView.measuredWidth -
      (searchTextView.paddingStart + searchTextView.paddingEnd)

    val truncatedText = TextUtils.ellipsize(
      busStopSearch.toString(),
      searchTextView.paint,
      width.toFloat(),
      TextUtils.TruncateAt.END
    )
    if (truncatedText.isNotEmpty()) {
      searchTextView.setText(truncatedText, false)
    }

    // Cached stops can be usable before the map is ready.
    val map = googleMap ?: return viewModel.onMarkerCentered(busStopSearch)
    map.animateToLatLng(
      latLng = LatLng(busStopSearch.coordinates.latitude, busStopSearch.coordinates.longitude),
      zoom = MAP_ZOOM
    ) {
      viewModel.onMarkerCentered(busStopSearch)
    }
  }

  private fun clearSearchText() {
    binding.searchAutocompleteTextView.run {
      clearText()
      showKeyboard()
    }
  }

  private fun setUpMenu() {
    val menuHost: MenuHost = requireActivity()

    menuHost.addMenuProvider(object : MenuProvider {
      override fun onCreateMenu(menu: Menu, menuInflater: MenuInflater) {
        menuInflater.inflate(R.menu.search_menu, menu)
      }

      override fun onMenuItemSelected(menuItem: MenuItem): Boolean {
        dismissSearch()
        return when (menuItem.itemId) {
          R.id.show_favorites_action -> {
            viewModel.onFavoritesActionButtonClicked()
            true
          }

          R.id.lines_action -> {
            viewModel.onLinesActionButtonClicked()
            true
          }

          R.id.about_action -> {
            viewModel.onAboutActionButtonClicked()
            true
          }

          else -> false
        }
      }
    }, viewLifecycleOwner)
  }

  override fun onResume() {
    super.onResume()
    mapView?.onResume()
  }

  override fun onPause() {
    super.onPause()
    mapView?.onPause()
  }

  override fun onLowMemory() {
    super.onLowMemory()
    mapView?.onLowMemory()
  }

  override fun onDestroyView() {
    hideKeyboard()
    viewModel.onEmptySearchChanged(false)
    super.onDestroyView()
    placeMarkers.clear()
    googleMap = null
    mapView?.onDestroy()
    _binding = null
  }
}

internal fun Context.hasSearchLocationPermission() =
  ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) ==
    PackageManager.PERMISSION_GRANTED ||
    ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) ==
    PackageManager.PERMISSION_GRANTED
