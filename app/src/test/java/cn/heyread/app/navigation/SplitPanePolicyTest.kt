package cn.heyread.app.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SplitPanePolicyTest {
  @Test
  fun railPreferenceOnlyChangesNavigationOnLandscapeTablets() {
    assertTrue(isLandscapeTablet(800f, 600f))
    assertTrue(!isLandscapeTablet(1200f, 599f))
    assertTrue(!isLandscapeTablet(900f, 1200f))
    assertTrue(!isLandscapeTablet(840f, 840f))
    for (route in listOf("discover", "games", "dynamic", "mine")) {
      assertEquals(RootNavigation.RAIL, rootNavigation(true, true, route))
      assertEquals(RootNavigation.BOTTOM, rootNavigation(true, false, route))
      assertEquals(RootNavigation.BOTTOM, rootNavigation(false, true, route))
    }
    assertEquals(RootNavigation.HIDDEN, rootNavigation(true, true, "search"))
    assertEquals(RootNavigation.HIDDEN, rootNavigation(true, false, null))
  }

  @Test
  fun sharedEdgeMovesMonotonicallyAndArticleKeepsItsFinalWidth() {
    for (target in listOf(300, 400, 600, 870)) {
      var lastWidth = 1200
      for (step in 0..100) {
        val progress = step / 100f
        val frame = splitPaneFrame(1200, 14, target, split = true, progress = progress)
        assertTrue(frame.listWidth in target..lastWidth)
        assertEquals(1200 - target - 14, frame.articleWidth)
        assertEquals(frame.listWidth + frame.dividerWidth, frame.articleLeft)
        assertTrue(frame.articleLeft + frame.articleWidth >= 1200)
        if (step == 50) assertEquals((1200 + target) / 2, frame.listWidth)
        lastWidth = frame.listWidth
      }
      assertEquals(target, lastWidth)
    }
  }

  @Test
  fun closingKeepsTheMovingEdgeUntilTheArticleHasLeftTheViewport() {
    val closing = splitPaneFrame(1200, 14, 400, holdsSplitPaneGeometry(false, false, true), 0.25f)
    assertEquals(1000, closing.listWidth)
    assertEquals(786, closing.articleWidth)
    val closed = splitPaneFrame(1200, 14, 400, holdsSplitPaneGeometry(false, false, false))
    assertEquals(SplitPaneFrame(1200, 0, 0, 1200), closed)
  }

  @Test
  fun switchingToAFullPageDoesNotRetainTheSplitWidths() {
    assertEquals(false, holdsSplitPaneGeometry(false, true, true))
  }

  @Test
  fun defaultRatioAndMinimumWidthsRespectAvailableWidth() {
    val widths = splitPaneWidths(1200f)

    assertEquals(1f / 3f, widths.left / (widths.left + widths.right), 0.001f)
    assertEquals(1200f, widths.total, 0.001f)
    assertTrue(widths.left >= 300f)
    assertTrue(widths.right >= 300f)
  }

  @Test
  fun resizingIsClampedToQuarterOfWholeWindowAndWidthChangesReclamp() {
    val tooFarLeft = adjustSplitFractionForDrag(1200f, 12f, 1f / 3f, -1000f)
    val narrowAfterResize = splitPaneWidths(840f, 12f, tooFarLeft)

    assertTrue(narrowAfterResize.left >= 210f)
    assertTrue(narrowAfterResize.right >= 210f)
    assertEquals(840f, narrowAfterResize.total, 0.001f)
  }

  @Test
  fun invalidFractionFallsBackToDefaultThenClamps() {
    val widths = splitPaneWidths(840f, leftFraction = Float.NaN)

    assertEquals(
        SPLIT_PANE_DEFAULT_LEFT_FRACTION, widths.left / (widths.left + widths.right), 0.001f)
    assertEquals(840f, widths.total, 0.001f)
  }
}
