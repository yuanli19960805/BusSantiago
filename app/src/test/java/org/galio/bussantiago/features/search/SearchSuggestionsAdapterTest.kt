package org.galio.bussantiago.features.search

import android.app.Application
import android.view.View
import android.widget.FrameLayout
import org.galio.bussantiago.R
import org.galio.bussantiago.core.model.BusStopSearch
import org.galio.bussantiago.core.model.Coordinates
import org.galio.bussantiago.core.model.LineSearch
import org.galio.bussantiago.core.model.NearbyStop
import org.galio.bussantiago.databinding.SearchNearbyItemBinding
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class SearchSuggestionsAdapterTest {

  @Test
  fun `recent actions never remove or open a favorite when the row is recycled`() {
    val context = RuntimeEnvironment.getApplication()
    context.setTheme(R.style.AppTheme)
    val parent = FrameLayout(context)
    val recent = BusStopSearch(8, "8", "Parque", null, Coordinates(42.0, -8.0), emptyList())
    val favorite = recent.copy(code = "9", id = 9)
    var opened: BusStopSearch? = null
    var removed: String? = null
    var cleared = false
    val adapter = SearchSuggestionsAdapter(
      listOf(
        SearchSuggestion.Stop(recent, recent = true),
        SearchSuggestion.Stop(favorite),
        SearchSuggestion.ClearHistory
      ),
      { opened = it }, { removed = it }, { cleared = true }
    )
    val row = adapter.onCreateViewHolder(parent, adapter.getItemViewType(0))
    adapter.onBindViewHolder(row, 0)
    val remove = row.itemView.findViewById<View>(R.id.removeRecentButton)
    assertEquals(View.VISIBLE, remove.visibility)
    assertEquals(context.getString(R.string.remove_recent_stop, recent.toString()), remove.contentDescription)
    remove.performClick()
    assertEquals(recent.code, removed)
    assertNull(opened)
    row.itemView.performClick()
    assertEquals(recent, opened)

    adapter.onBindViewHolder(row, 1)
    assertEquals(View.GONE, remove.visibility)
    row.itemView.performClick()
    assertEquals(favorite, opened)

    val clearButton = adapter.onCreateViewHolder(parent, adapter.getItemViewType(2))
    adapter.onBindViewHolder(clearButton, 2)
    clearButton.itemView.performClick()
    assertEquals(true, cleared)
  }

  @Test
  fun `nearby rows retain the stop action and clear old badges and zone when recycled`() {
    val context = RuntimeEnvironment.getApplication()
    context.setTheme(R.style.AppTheme)
    val parent = FrameLayout(context)
    val lines = listOf(LineSearch("L6", "#d73983"), LineSearch("P1", "#226499"))
    val first = BusStopSearch(1, "1", "Parque", "Centro", Coordinates(0.0, 0.0), lines)
    val next = first.copy(code = "2", id = 2, zone = null, lines = listOf(LineSearch("L1", "invalid")))
    var chosen: BusStopSearch? = null
    val adapter = SearchSuggestionsAdapter(
      listOf(
        SearchSuggestion.Nearby(NearbyStop(first, 40.2)),
        SearchSuggestion.Nearby(NearbyStop(next, 150.0))
      ),
      { chosen = it }, {}, {}
    )
    val row = adapter.onCreateViewHolder(parent, adapter.getItemViewType(0))
    adapter.onBindViewHolder(row, 0)
    val binding = SearchNearbyItemBinding.bind(row.itemView)
    assertEquals("Centro", binding.nearbyZone.text)
    assertEquals(context.getString(R.string.nearby_distance, 40), binding.nearbyDistance.text)
    assertEquals(2, binding.nearbyFlow.referencedIds.size)

    adapter.onBindViewHolder(row, 1)
    assertEquals(View.GONE, binding.nearbyZone.visibility)
    assertEquals(1, binding.nearbyFlow.referencedIds.size)
    row.itemView.performClick()
    assertEquals(next, chosen)
  }
}
