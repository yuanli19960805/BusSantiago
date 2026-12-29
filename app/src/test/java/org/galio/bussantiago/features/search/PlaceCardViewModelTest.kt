package org.galio.bussantiago.features.search

import android.app.Application
import android.graphics.Bitmap
import android.view.LayoutInflater
import android.view.View
import androidx.arch.core.executor.testing.InstantTaskExecutorRule
import org.galio.bussantiago.R
import org.galio.bussantiago.common.Resource
import org.galio.bussantiago.core.GetNearbyStops
import org.galio.bussantiago.core.Places
import org.galio.bussantiago.core.model.BusStopSearch
import org.galio.bussantiago.core.model.Coordinates
import org.galio.bussantiago.core.model.LineSearch
import org.galio.bussantiago.core.model.NearbyStop
import org.galio.bussantiago.databinding.PlaceCardBinding
import org.galio.bussantiago.util.TestUseCaseExecutor
import org.galio.bussantiago.util.mock
import org.galio.bussantiago.util.thenFailure
import org.galio.bussantiago.util.thenSuccess
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.Mockito.verifyNoInteractions
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.ByteArrayOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PlaceCardViewModelTest {

  @get:Rule
  val rule = InstantTaskExecutorRule()

  private val places = mock<Places>()
  private val nearby = mock<GetNearbyStops>()
  private val viewModel = PlaceCardViewModel(TestUseCaseExecutor(), places, nearby)

  @Test
  fun `no photo or invalid bytes do not prevent a nearby lookup using the place coordinates`() {
    viewModel.loadPhoto(null)
    verifyNoInteractions(places)
    whenever(places.getImage("photo")).thenSuccess(byteArrayOf(1, 2, 3))
    viewModel.loadPhoto("photo")
    assertNull(viewModel.photo.value)

    val center = Coordinates(1.0, 2.0)
    val mapStops = listOf(mock<BusStopSearch>())
    val result = listOf(NearbyStop(mapStops.single(), 22.0))
    whenever(nearby(center, mapStops)).thenSuccess(result)
    viewModel.showNearby(center, mapStops)

    assertEquals(Resource.success(result), viewModel.nearby.value)
    verify(nearby).invoke(center, mapStops)
  }

  @Test
  fun `a failed lookup can be retried and no stops is a successful result`() {
    val center = Coordinates(0.0, 0.0)
    val error = Exception()
    whenever(nearby(center, emptyList())).thenFailure(error)
    viewModel.showNearby(center, emptyList())
    assertEquals(Resource.error<List<NearbyStop>>(error), viewModel.nearby.value)

    whenever(nearby(center, emptyList())).thenSuccess(emptyList())
    viewModel.showNearby(center, emptyList())
    assertEquals(emptyList<NearbyStop>(), viewModel.nearby.value?.getOrNull())
  }

  @Test
  fun `large photos are sampled before display and reused on rotation`() {
    val bytes = ByteArrayOutputStream()
    Bitmap.createBitmap(2048, 512, Bitmap.Config.ARGB_8888)
      .compress(Bitmap.CompressFormat.PNG, 100, bytes)
    whenever(places.getImage("image")).thenSuccess(bytes.toByteArray())

    viewModel.loadPhoto("image")
    viewModel.loadPhoto("image")

    assertEquals(1024, viewModel.photo.value?.width)
    assertEquals(256, viewModel.photo.value?.height)
    verify(places).getImage("image")
  }

  @Test
  fun `card distinguishes empty results from errors and selecting a result opens that stop`() {
    val context = RuntimeEnvironment.getApplication()
    context.setTheme(R.style.AppTheme)
    val binding = PlaceCardBinding.inflate(LayoutInflater.from(context))
    binding.renderNearby(Resource.loading()) {}
    assertEquals(false, binding.nearbyButton.isEnabled)
    binding.renderNearby(Resource.error(Exception())) {}
    assertEquals(true, binding.nearbyButton.isEnabled)
    assertEquals(context.getString(R.string.retry), binding.nearbyButton.text)
    assertEquals(context.getString(R.string.nearby_error), binding.nearbyMessage.text)
    binding.renderNearby(Resource.success(emptyList())) {}
    assertEquals(context.getString(R.string.no_nearby_stops), binding.nearbyMessage.text)
    assertEquals(View.GONE, binding.nearbyButton.visibility)

    val lines = listOf(LineSearch("L1", "#df3b4c"))
    val stop = BusStopSearch(1, "1", "Museo", null, Coordinates(0.0, 1.0), lines)
    var selected: BusStopSearch? = null
    binding.renderNearby(Resource.success(listOf(NearbyStop(stop, 42.0)))) { selected = it }
    val adapter = binding.placeStops.adapter as SearchSuggestionsAdapter
    val holder = adapter.onCreateViewHolder(binding.placeStops, adapter.getItemViewType(0))
    adapter.onBindViewHolder(holder, 0)
    holder.itemView.performClick()
    assertEquals(stop, selected)
  }
}
