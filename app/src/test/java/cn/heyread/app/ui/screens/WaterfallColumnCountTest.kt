package cn.heyread.app.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Test
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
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
  fun bothCardStylesStayWithinTheirEndpointWidthsInEitherDirection() {
    for (photo in listOf(false, true)) {
      val gap = if (photo) 16 else 12
      val cells = MovingFeedCells(1100.dp, 340.dp, gap.dp, photo)
      val density = Density(1f)
      with(cells) {
        val wide = density.calculateCrossAxisCellSizes(1100, gap)
        val narrow = density.calculateCrossAxisCellSizes(340, gap)
        assertEquals(1, narrow.size)
        assertTrue(wide.size >= 4)
        for (width in 340..1100) {
          val sizes = density.calculateCrossAxisCellSizes(width, gap)
          assertTrue(sizes.all { it in (wide.min() - 1)..341 })
          assertTrue(sizes.sum() + sizes.size * gap >= width)
        }
      }
    }
  }
}
