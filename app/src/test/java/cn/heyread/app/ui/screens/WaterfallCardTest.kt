package cn.heyread.app.ui.screens

import cn.heyread.app.data.model.ArticleOpenMode
import cn.heyread.app.data.model.TabletLayout
import cn.heyread.app.data.model.WaterfallCardStyle
import org.junit.Assert.assertEquals
import org.junit.Test

class WaterfallCardTest {
  @Test fun sharedArticlePreferenceOverridesEachLayoutsDefault() {
    assertEquals(ArticleOpenMode.PAGE, ArticleOpenMode.resolve(null, TabletLayout.WATERFALL))
    assertEquals(ArticleOpenMode.RIGHT, ArticleOpenMode.resolve(null, TabletLayout.STRETCH))
    for (layout in TabletLayout.entries) {
      assertEquals(ArticleOpenMode.PAGE, ArticleOpenMode.resolve(ArticleOpenMode.fromStoredValue("window"), layout))
      assertEquals(ArticleOpenMode.PAGE, ArticleOpenMode.resolve(ArticleOpenMode.fromStoredValue("page"), layout))
      assertEquals(ArticleOpenMode.RIGHT, ArticleOpenMode.resolve(ArticleOpenMode.fromStoredValue("right"), layout))
    }
  }

  @Test fun missingOrUnknownStyleUsesClassic() {
    assertEquals(WaterfallCardStyle.CLASSIC, WaterfallCardStyle.fromStoredValue(null))
    assertEquals(WaterfallCardStyle.CLASSIC, WaterfallCardStyle.fromStoredValue("unknown"))
    WaterfallCardStyle.entries.forEach { assertEquals(it, WaterfallCardStyle.fromStoredValue(it.storedValue)) }
  }

  @Test fun coverRatiosAreBounded() {
    assertEquals(0.75f, photoAspectRatio(10f, 100f), 0.001f)
    assertEquals(1.5f, photoAspectRatio(300f, 200f), 0.001f)
    assertEquals(16f / 9f, photoAspectRatio(400f, 100f), 0.001f)
    assertEquals(1f, photoAspectRatio(Float.NaN, 0f), 0.001f)
  }
}
