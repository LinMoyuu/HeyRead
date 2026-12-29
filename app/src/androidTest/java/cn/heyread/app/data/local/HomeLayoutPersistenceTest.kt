package cn.heyread.app.data.local

import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import cn.heyread.app.data.model.ArticleOpenMode
import cn.heyread.app.data.model.HomeLayout
import cn.heyread.app.data.model.TabletLayout
import cn.heyread.app.data.model.WaterfallCardStyle
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.first
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HomeLayoutPersistenceTest {
    @get:Rule val recordsRule = RecordsTestRule()
    @Test
    fun resetRestoresDefaultsAndKeepsUnrelatedData() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val store = LibraryStore(context, recordsRule.preferences, recordsRule.records)
        val unrelated = stringPreferencesKey("unrelated_data")
        recordsRule.preferences.edit { it[unrelated] = "preserve" }
        store.saveSettings("dark", true, "https://example.test")
        store.setHomeLayout(HomeLayout.C)
        store.setTabletLayout(TabletLayout.STRETCH)
        store.setArticleOpenMode(ArticleOpenMode.PAGE)
        store.setWaterfallCardStyle(WaterfallCardStyle.PHOTO)

        store.setMiuix(true)
        store.setMiuixGlass(false)
        store.setMiuixHaptics(false)
        store.setMiuixMonet(true)
        store.resetSettings()
        val reset = store.getStartupAppearance()
        assertEquals(false, reset.miuix)
        assertEquals(false, reset.miuixMonet)
        assertEquals(true, reset.miuixGlass)
        assertEquals(true, reset.miuixHaptics)

        assertEquals("system", store.getTheme())
        assertEquals("", store.getGateway())
        assertEquals(false, store.getNoImages())
        assertEquals(HomeLayout.A, store.getHomeLayout())
        assertEquals(TabletLayout.WATERFALL, store.getTabletLayout())
        assertEquals(WaterfallCardStyle.CLASSIC, store.getWaterfallCardStyle())
        assertEquals(null, store.getArticleOpenMode())
        assertEquals("preserve", recordsRule.preferences.data.first()[unrelated])
    }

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
    fun styleRestoresFromStartupSnapshot() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        fun open() = LibraryStore(context, recordsRule.preferences, recordsRule.records)
        val original = open().getStartupAppearance()
        assertEquals(false, original.miuix)
        open().setMiuix(true)
        assertEquals(original.copy(miuix = true), open().getStartupAppearance())
        open().setMiuixMonet(true)
        assertEquals(original.copy(miuix = true, miuixMonet = true), open().getStartupAppearance())
        open().setMiuixGlass(false)
        assertEquals(false, open().getStartupAppearance().miuixGlass)
        open().setMiuixGlass(true)
        open().setMiuixHaptics(false)
        assertEquals(false, open().getStartupAppearance().miuixHaptics)
        open().setMiuixHaptics(true)
        open().setMiuixMonet(false)
        open().setMiuix(false)
        assertEquals(original, open().getStartupAppearance())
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
