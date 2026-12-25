package cn.heyread.app.ui.motion

import cn.heyread.app.data.model.HomeLayout

// Keep roughly one viewport of cards in reserve. Full-width footer rows also count as items.
internal fun shouldPrefetchHomePage(total: Int, lastVisible: Int, visibleCount: Int): Boolean =
  lastVisible in 0 until total && total - lastVisible - 1 <= visibleCount.coerceIn(4, 12)

internal data class HomeLayoutPaginationGate(
    val observedLayout: HomeLayout,
    val suppressAutoPagination: Boolean = false,
) {
  fun observeLayout(layout: HomeLayout): HomeLayoutPaginationGate =
      if (layout == observedLayout) this
      else copy(observedLayout = layout, suppressAutoPagination = true)

  fun userScrolled(): HomeLayoutPaginationGate =
      if (!suppressAutoPagination) this else copy(suppressAutoPagination = false)

  fun suppressForPaneResize(): HomeLayoutPaginationGate =
      if (suppressAutoPagination) this else copy(suppressAutoPagination = true)
}
