package cn.heyread.app.ui.screens

import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.Assert.assertTrue

class WaterfallColumnCountTest {
  @Test
  fun columnsReflowAtTheCurrentPaneWidth() {
    assertEquals(4, waterfallColumnCount(850f, 12f, photo = true))
    assertEquals(2, waterfallColumnCount(420f, 12f, photo = true))
    assertEquals(1, waterfallColumnCount(280f, 12f, photo = true))
    assertEquals(2, waterfallColumnCount(430f, 12f, photo = false))
    assertEquals(1, waterfallColumnCount(400f, 12f, photo = false))
  }

  @Test
  fun shortVisitsAndAutomaticFocusKeepTheOriginalPosition() {
    val full = LazyStaggeredGridState(7, 35)
    val focused = LazyStaggeredGridState(18, 0)
    val tracker = FeedScrollTracker(full)
    repeat(2) {
      tracker.switchTo(focused, 96f)
      tracker.onPostScroll(Offset(0f, -240f), Offset.Zero, NestedScrollSource.SideEffect)
      tracker.onPostScroll(Offset(0f, -80f), Offset.Zero, NestedScrollSource.UserInput)
      tracker.switchTo(full, 96f)
      assertEquals(7, full.firstVisibleItemIndex)
      assertEquals(35, full.firstVisibleItemScrollOffset)
    }
  }

  @Test
  fun browsingPastThresholdTransfersThePositionAtTheStartOfReturn() {
    val full = LazyStaggeredGridState(7, 35)
    val narrow = LazyStaggeredGridState(31, 42)
    val tracker = FeedScrollTracker(full)
    tracker.switchTo(narrow, 96f)
    tracker.onPostScroll(Offset(0f, -48f), Offset.Zero, NestedScrollSource.UserInput)
    tracker.switchTo(narrow, 96f)
    tracker.onPostScroll(Offset(0f, -48f), Offset.Zero, NestedScrollSource.UserInput)
    tracker.switchTo(full, 96f)
    assertEquals(31, full.firstVisibleItemIndex)
    assertEquals(42, full.firstVisibleItemScrollOffset)
  }

  @Test
  fun revealUsesTheSameProgressInBothDirections() {
    assertEquals(0f, feedReveal(0f), 0f)
    assertEquals(1f, feedReveal(1f), 0f)
    val opening = (0..100).map { feedReveal(it / 100f) }
    assertTrue(opening.zipWithNext().all { (a, b) -> b >= a && b - a <= 0.031f })
    assertEquals(0f, feedReveal(0.5f), 0f)
    assertEquals(0.5f, feedReveal(0.75f), 0.001f)
    assertEquals(1f, feedReveal(1.01f), 0f)
    assertEquals(0f, feedReveal(-0.01f), 0f)
  }
}
