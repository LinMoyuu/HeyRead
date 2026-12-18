package cn.heyread.app.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Test

class WaterfallColumnCountTest {
  @Test
  fun columnsReflowAtTheCurrentPaneWidth() {
    assertEquals(4, waterfallColumnCount(850f, 12f, photo = true))
    assertEquals(2, waterfallColumnCount(420f, 12f, photo = true))
    assertEquals(1, waterfallColumnCount(280f, 12f, photo = true))
    assertEquals(2, waterfallColumnCount(430f, 12f, photo = false))
    assertEquals(1, waterfallColumnCount(400f, 12f, photo = false))
  }
}
