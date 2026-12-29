package org.galio.bussantiago.features.search

import android.os.Bundle
import android.os.Parcelable
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.os.bundleOf
import androidx.core.view.isVisible
import kotlinx.parcelize.Parcelize
import org.galio.bussantiago.R
import org.galio.bussantiago.common.BaseBottomSheetDialogFragment
import org.galio.bussantiago.common.Resource
import org.galio.bussantiago.common.getParcelableArgument
import org.galio.bussantiago.core.model.BusStopSearch
import org.galio.bussantiago.core.model.Coordinates
import org.galio.bussantiago.core.model.NearbyStop
import org.galio.bussantiago.core.model.Place
import org.galio.bussantiago.databinding.PlaceCardBinding
import org.koin.androidx.viewmodel.ext.android.viewModel

class PlaceDialogFragment : BaseBottomSheetDialogFragment() {

  private val viewModel: PlaceCardViewModel by viewModel()

  override fun onCreateContentView(inflater: LayoutInflater, container: ViewGroup): View =
    PlaceCardBinding.inflate(inflater, container, true).root

  override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
    super.onViewCreated(view, savedInstanceState)
    val binding = PlaceCardBinding.bind(view.findViewById(R.id.placeCard))
    val place = requireNotNull(getParcelableArgument<PlaceArgs>(ARG_PLACE))
    val search = (requireParentFragment() as SearchFragment).viewModel

    binding.placeName.text = place.name
    binding.placeAddress.text = place.address
    binding.placeAddress.isVisible = !place.address.isNullOrBlank()
    viewModel.photo.observe(viewLifecycleOwner) { photo ->
      binding.placeImage.setImageBitmap(photo)
      binding.placeImage.isVisible = true
    }
    viewModel.loadPhoto(place.imageId)

    binding.nearbyButton.setOnClickListener {
      viewModel.showNearby(
        Coordinates(place.latitude, place.longitude),
        search.busStops.value?.getOrNull().orEmpty()
      )
    }
    viewModel.nearby.observe(viewLifecycleOwner) { resource ->
      binding.renderNearby(resource) {
        dismiss()
        search.onSuggestionItemClicked(it)
      }
    }
  }

  @Parcelize
  internal data class PlaceArgs(
    val name: String,
    val address: String?,
    val imageId: String?,
    val latitude: Double,
    val longitude: Double
  ) : Parcelable

  companion object {
    private const val ARG_PLACE = "place"

    fun newInstance(place: Place) = PlaceDialogFragment().apply {
      val coordinates = place.coordinates
      val args = PlaceArgs(
        place.name, place.address, place.imageId, coordinates.latitude, coordinates.longitude
      )
      arguments = bundleOf(ARG_PLACE to args)
    }
  }
}

internal fun PlaceCardBinding.renderNearby(
  result: Resource<List<NearbyStop>>,
  onStopClick: (BusStopSearch) -> Unit
) {
  result.fold(
    onLoading = {
      nearbyButton.isEnabled = false
      nearbyButton.setText(R.string.finding_stops)
      nearbyMessage.isVisible = false
    },
    onError = {
      nearbyButton.isEnabled = true
      nearbyButton.setText(R.string.retry)
      nearbyMessage.isVisible = true
      nearbyMessage.setText(R.string.nearby_error)
    },
    onSuccess = { stops ->
      nearbyButton.isVisible = false
      nearbyMessage.isVisible = true
      nearbyMessage.setText(if (stops.isEmpty()) R.string.no_nearby_stops else R.string.nearby_stops)
      placeStops.adapter = SearchSuggestionsAdapter(
        stops.map { SearchSuggestion.Nearby(it) },
        onStopClick = onStopClick,
        onRemove = {},
        onClear = {}
      )
    }
  )
}
