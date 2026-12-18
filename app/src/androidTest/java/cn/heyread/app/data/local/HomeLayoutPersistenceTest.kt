package cn.heyread.app.data.local

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import cn.heyread.app.data.model.ArticleOpenMode
import cn.heyread.app.data.model.HomeLayout
import cn.heyread.app.data.model.TabletLayout
import cn.heyread.app.data.model.WaterfallCardStyle
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HomeLayoutPersistenceTest {
    @get:Rule val recordsRule = RecordsTestRule()
    @Test
    fun tabletLayoutDefaultsToWaterfallAndReopensIndependently() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        fun reopen() = LibraryStore(context, recordsRule.preferences, recordsRule.records)
        val store = reopen()
        assertEquals(TabletLayout.WATERFALL, store.getTabletLayout())
        val cards = store.getHomeLayout()
        assertEquals(null, store.getArticleOpenMode())
        store.setArticleOpenMode(ArticleOpenMode.PAGE)
        assertEquals(ArticleOpenMode.PAGE, reopen().getArticleOpenMode())
        assertEquals(WaterfallCardStyle.CLASSIC, store.getWaterfallCardStyle())
        store.setWaterfallCardStyle(WaterfallCardStyle.PHOTO)
        store.setTabletLayout(TabletLayout.STRETCH)
        assertEquals(TabletLayout.STRETCH, reopen().getTabletLayout())
        assertEquals(cards, reopen().getHomeLayout())
        assertEquals(WaterfallCardStyle.PHOTO, reopen().getWaterfallCardStyle())
    }

    @Test
    fun homeLayoutPersistsIndependentlyOfOtherPreferencesAndHistories() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val store = LibraryStore(context, recordsRule.preferences, recordsRule.records)
        val beforeLayout = store.getHomeLayout()
        val beforeTheme = store.getTheme()
        val beforeAccent = store.getThemeAccent()
        val beforeMotion = store.getMotionEnabled()
        val beforeNoImages = store.getNoImages()
        val beforeGateway = store.getGateway()
        val beforeSearch = store.searchHistory()
        val beforeReading = store.history()
        try {
            store.setHomeLayout(HomeLayout.C)
            val reopened = LibraryStore(context, recordsRule.preferences, recordsRule.records)

            assertEquals(HomeLayout.C, reopened.getHomeLayout())
            assertEquals(beforeTheme, reopened.getTheme())
            assertEquals(beforeAccent, reopened.getThemeAccent())
            assertEquals(beforeMotion, reopened.getMotionEnabled())
            assertEquals(beforeNoImages, reopened.getNoImages())
            assertEquals(beforeGateway, reopened.getGateway())
            assertEquals(beforeSearch, reopened.searchHistory())
            assertEquals(beforeReading, reopened.history())
        } finally {
            store.setHomeLayout(beforeLayout)
        }
    }

    @Test
    fun storedLayoutAReopensAndDoesNotOverwriteHistories() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val store = LibraryStore(context, recordsRule.preferences, recordsRule.records)
        val beforeLayout = store.getHomeLayout()
        val beforeSearch = store.searchHistory()
        val beforeReading = store.history()
        try {
            store.setHomeLayout(HomeLayout.A)
            assertEquals(
                HomeLayout.A,
                LibraryStore(context, recordsRule.preferences, recordsRule.records).getHomeLayout(),
            )
            assertEquals(beforeSearch, store.searchHistory())
            assertEquals(beforeReading, store.history())
        } finally {
            store.setHomeLayout(beforeLayout)
        }
    }
}
