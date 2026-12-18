package cn.heyread.app.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SplitPanePolicyTest {
  @Test
  fun gapSeparatesBothPanesAtEveryFrameWithoutResizingTheArticle() {
    for (step in 0..100) {
      val frame = splitPaneFrame(1200, 14, 400, step / 100f, split = true)
      assertEquals(786, frame.articleWidth)
      assertEquals(frame.listWidth + frame.dividerWidth, frame.articleLeft)
      assertEquals(frame.articleLeft - 414, frame.articleOffset)
      assertTrue(frame.dividerWidth in 0..14)
    }
    assertEquals(SplitPaneFrame(400, 14, 414, 786, 0),
        splitPaneFrame(1200, 14, 400, 1f, split = true))
    assertEquals(SplitPaneFrame(1200, 0, 0, 1200, 0),
        splitPaneFrame(1200, 14, 400, 0f, split = false))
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
