package cn.heyread.app.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Density
import cn.heyread.app.ui.screens.ResponsiveFeedGrid
import cn.heyread.app.ui.screens.rememberFeedViewport
import androidx.compose.ui.unit.sp
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.util.concurrent.atomic.AtomicReference
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TabletSplitPaneTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun bothPanesMoveDuringOpenAndClose() {
        val open = androidx.compose.runtime.mutableStateOf(false)
        compose.mainClock.autoAdvance = false
        compose.setContent {
            AdaptiveSplitPane(
                savedLeftFraction = 0.4f, paneOpen = open.value, splitArticle = true,
                bottomBarVisible = false, onFractionChanged = {},
                mainContent = { modifier, _ -> Box(modifier.testTag("list-width")) },
                detailContent = { modifier, _, _ -> Box(modifier) }, bottomBar = {},
            )
        }
        fun width() = compose.onNodeWithTag("list-width").getBoundsInRoot().let { (it.right - it.left).value }
        val full = width()
        compose.runOnIdle { open.value = true }
        compose.mainClock.advanceTimeBy(96)
        val opening = width()
        compose.mainClock.advanceTimeBy(400)
        val narrow = width()
        assertTrue(narrow < full)
        assertTrue(opening > narrow && opening < full)
        compose.runOnIdle { open.value = false }
        compose.mainClock.advanceTimeBy(96)
        val closing = width()
        assertTrue(closing > narrow && closing < full)
        compose.mainClock.advanceTimeBy(400)
        assertEquals(full, width(), 1f)
    }

    @Test
    fun waterfallMovesWithTheDividerWithoutStretchingItsCards() {
        val open = androidx.compose.runtime.mutableStateOf(true)
        compose.mainClock.autoAdvance = false
        compose.setContent {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val deviceDensity = LocalDensity.current
                val virtualDensity = Density(maxWidth.value * deviceDensity.density / 1100f)
                CompositionLocalProvider(LocalDensity provides virtualDensity, LocalWaterfall provides true) {
                    AdaptiveSplitPane(
                        savedLeftFraction = .4f,
                        paneOpen = open.value,
                        splitArticle = true,
                        bottomBarVisible = false,
                        onFractionChanged = {},
                        mainContent = { modifier, _ ->
                            ResponsiveFeedGrid(
                                viewport = rememberFeedViewport(rememberLazyStaggeredGridState()),
                                modifier = modifier.testTag("resizing-waterfall"),
                                contentPadding = PaddingValues(),
                            ) {
                                items(24) { index ->
                                    Box(Modifier.height(44.dp).testTag("resizing-card-$index"))
                                }
                            }
                        },
                        detailContent = { modifier, _, _ -> Box(modifier) },
                        bottomBar = {},
                    )
                }
            }
        }
        fun width() = compose.onNodeWithTag("resizing-waterfall").getBoundsInRoot().let { (it.right - it.left).value }
        fun firstRowHasThirdCard(): Boolean =
            compose.onNodeWithTag("resizing-card-0").getBoundsInRoot().top ==
                compose.onNodeWithTag("resizing-card-2").getBoundsInRoot().top
        try {
            compose.mainClock.advanceTimeByFrame()
            val narrow = width()
            assertTrue(!firstRowHasThirdCard())
            compose.runOnIdle { open.value = false }
            compose.mainClock.advanceTimeBy(176)
            assertTrue(width() > narrow)
            val first = compose.onNodeWithTag("resizing-card-0").getBoundsInRoot()
            assertTrue((first.right - first.left).value < narrow * 0.6f)
            compose.mainClock.advanceTimeBy(350)
            assertTrue(firstRowHasThirdCard())
            val fullWidth = width()
            assertTrue(fullWidth > narrow)
            compose.runOnIdle { open.value = true }
            compose.mainClock.advanceTimeBy(32)
            var previous = fullWidth
            repeat(24) {
                val current = width()
                assertTrue(current >= narrow - 1f && current <= previous + 1f)
                previous = current
                compose.mainClock.advanceTimeByFrame()
            }
            assertEquals(narrow, width(), 1f)
            assertTrue(!firstRowHasThirdCard())
        } finally {
            compose.mainClock.autoAdvance = true
        }
    }

    @Test
    fun openingFromALaterColumnKeepsAllOriginalLaneOffsetsOnReturn() {
        val open = androidx.compose.runtime.mutableStateOf(false)
        val visible = AtomicReference<cn.heyread.app.ui.screens.FeedViewport>()
        compose.setContent {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val density = Density(maxWidth.value * LocalDensity.current.density / 1100f)
                CompositionLocalProvider(LocalDensity provides density, LocalWaterfall provides true) {
                    AdaptiveSplitPane(
                        savedLeftFraction = 0.33f, paneOpen = open.value, splitArticle = true,
                        bottomBarVisible = false, onFractionChanged = {},
                        mainContent = { modifier, _ ->
                            val viewport = rememberFeedViewport(
                                rememberLazyStaggeredGridState(), if (open.value) "post-4" else null,
                            )
                            SideEffect { visible.set(viewport) }
                            ResponsiveFeedGrid(viewport, modifier, PaddingValues()) {
                                items(200, key = { "post-$it" }) { index ->
                                    Box(Modifier.height((100 + index % 4 * 20).dp))
                                }
                            }
                        },
                        detailContent = { modifier, _, _ -> Box(modifier) }, bottomBar = {},
                    )
                }
            }
        }
        fun positions() = visible.get().full.layoutInfo.visibleItemsInfo.associate { it.key to it.offset }
        val initial = compose.runOnIdle { positions() }
        assertTrue(initial.containsKey("post-4"))
        compose.mainClock.autoAdvance = false
        try {
            compose.runOnIdle { open.value = true }
            compose.mainClock.advanceTimeBy(112)
            compose.runOnIdle {
                assertEquals(4, visible.get().active.firstVisibleItemIndex)
                assertEquals(initial, positions())
            }
            compose.mainClock.advanceTimeBy(400)
            compose.runOnIdle { open.value = false }
            compose.mainClock.advanceTimeBy(96)
            compose.runOnIdle { assertEquals(initial, positions()) }
            compose.mainClock.advanceTimeBy(400)
            compose.runOnIdle { assertEquals(initial, positions()) }
        } finally {
            compose.mainClock.autoAdvance = true
        }
    }

    @Test
    fun dividerBackgroundSeparatesBothPanesThroughoutTheAnimation() {
        val open = androidx.compose.runtime.mutableStateOf(false)
        compose.mainClock.autoAdvance = false
        compose.setContent {
            AdaptiveSplitPane(
                savedLeftFraction = 0.4f, paneOpen = open.value, splitArticle = true,
                bottomBarVisible = false, onFractionChanged = {},
                mainContent = { modifier, _ ->
                    Box(modifier.testTag("article-test-list").background(Color.Red))
                },
                detailContent = { modifier, _, _ ->
                    Box(modifier.testTag("article-test-detail").background(Color.Black)) {
                        Box(Modifier.width(8.dp).fillMaxHeight().background(Color.Green))
                    }
                },
                bottomBar = {},
            )
        }
        val layout = compose.onNodeWithTag("adaptive-pane-layout")
        val bounds = layout.getBoundsInRoot()
        val gap = SPLIT_PANE_DIVIDER_DP.dp
        val expectedLeft = bounds.left + (bounds.right - bounds.left - gap) * 0.4f + gap
        fun assertArticleEdge() {
            val detail = compose.onNodeWithTag("article-test-detail").getBoundsInRoot()
            val list = compose.onNodeWithTag("article-test-list").getBoundsInRoot()
            val background = compose.onNodeWithTag("split-pane-divider-background").getBoundsInRoot()
            assertEquals(list.right.value, background.left.value, 1f)
            assertEquals(gap.value, (background.right - background.left).value, 1f)
            assertEquals(background.right.value, detail.left.value, 1f)
            assertEquals(bounds.right.value, detail.right.value, 1f)
            val pixels = layout.captureToImage().toPixelMap()
            fun pixelAt(x: androidx.compose.ui.unit.Dp) =
                pixels[with(compose.density) { (x - bounds.left).roundToPx() }, pixels.height / 4]
            assertEquals(Color.Green, pixelAt(detail.left + 2.dp))
            val backgroundPixel = pixelAt(background.left + 2.dp)
            assertTrue(backgroundPixel != Color.Red && backgroundPixel != Color.Green)
        }
        repeat(2) {
            compose.runOnIdle { open.value = true }
            compose.mainClock.advanceTimeBy(96)
            val list = compose.onNodeWithTag("article-test-list").getBoundsInRoot()
            assertTrue(list.right > expectedLeft - gap)
            val slidingDetail = compose.onNodeWithTag("article-test-detail").getBoundsInRoot()
            assertTrue(slidingDetail.left > expectedLeft)
            assertTrue(slidingDetail.left < bounds.right)
            val movingGap = compose.onNodeWithTag("split-pane-divider-background").getBoundsInRoot()
            assertEquals(list.right.value, movingGap.left.value, 1f)
            assertEquals(movingGap.right.value, slidingDetail.left.value, 1f)
            compose.mainClock.advanceTimeBy(400)
            assertArticleEdge()
            assertEquals(expectedLeft.value,
                compose.onNodeWithTag("article-test-detail").getBoundsInRoot().left.value, 1f)
            compose.runOnIdle { open.value = false }
            compose.mainClock.advanceTimeBy(96)
            val closingList = compose.onNodeWithTag("article-test-list").getBoundsInRoot()
            assertTrue(closingList.right > expectedLeft - gap && closingList.right < bounds.right)
            val closingGap = compose.onNodeWithTag("split-pane-divider-background").getBoundsInRoot()
            val closingDetail = compose.onNodeWithTag("article-test-detail").getBoundsInRoot()
            assertEquals(closingList.right.value, closingGap.left.value, 1f)
            assertEquals(closingGap.right.value, closingDetail.left.value, 1f)
            compose.mainClock.advanceTimeBy(400)
            assertEquals(bounds.right.value,
                compose.onNodeWithTag("article-test-list").getBoundsInRoot().right.value, 1f)
        }
    }

    @Test
    fun actualTabletWidthStartsAtOneToTwoAndDragReflowsTextAtBothLimits() {
        val mainLayout = AtomicReference<TextMeasure?>(null)
        val detailLayout = AtomicReference<TextMeasure?>(null)
        val availableWidth = AtomicReference<Float?>(null)
        val fraction = mutableFloatStateOf(SPLIT_PANE_DEFAULT_LEFT_FRACTION)
        val body =
            "Adaptive reading text must reflow naturally as the available pane width changes. "
                .repeat(16)

        compose.setContent {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                SideEffect { availableWidth.set(maxWidth.value) }
                AdaptiveSplitPane(
                    modifier = Modifier.fillMaxSize(),
                    savedLeftFraction = fraction.floatValue,
                    paneOpen = true, splitArticle = true,
                    bottomBarVisible = false,
                    onFractionChanged = { fraction.floatValue = it },
                    mainContent = { modifier, _ ->
                        MeasuredPaneText(modifier.testTag("tablet-main"), body, mainLayout)
                    },
                    detailContent = { modifier, _, _ ->
                        MeasuredPaneText(modifier.testTag("tablet-detail"), body, detailLayout)
                    },
                    bottomBar = { Box(it) },
                )
            }
        }
        compose.waitForIdle()

        val windowWidth = requireNotNull(availableWidth.get())
        val windowWidthPx = windowWidth * compose.density.density
        assertTrue(
            "run this production-layout regression on the configured tablet",
            windowWidth >= 1200f,
        )
        assertPaneGeometry(windowWidth)
        val initialMainBounds =
            compose.onNodeWithTag("tablet-main", useUnmergedTree = true).getBoundsInRoot()
        val initialDetailBounds =
            compose.onNodeWithTag("tablet-detail", useUnmergedTree = true).getBoundsInRoot()
        assertEquals(
            "default main and detail panes use a one-to-two width ratio",
            0.5f,
            (initialMainBounds.right - initialMainBounds.left).value /
                (initialDetailBounds.right - initialDetailBounds.left).value,
            0.01f,
        )
        val initialMain = requireNotNull(mainLayout.get())
        val initialDetail = requireNotNull(detailLayout.get())
        assertTrue("initial main text has multiple real layout lines", initialMain.lineCount > 1)
        assertTrue(
            "initial detail text has multiple real layout lines",
            initialDetail.lineCount > 1,
        )

        val handle = compose.onNodeWithTag("split-pane-divider")
        handle.performTouchInput {
            down(center)
            moveTo(center.copy(x = center.x - windowWidthPx * 0.20f), delayMillis = 300)
            up()
        }
        compose.waitForIdle()
        assertPaneGeometry(windowWidth)
        assertEquals(
            "left drag reaches the real minimum allocation",
            clampSplitFraction(windowWidth, SPLIT_PANE_DIVIDER_DP, 0f),
            fraction.floatValue,
            0.002f,
        )
        val atMinimum = requireNotNull(mainLayout.get())
        assertTrue(
            "narrow main text wraps to more lines",
            atMinimum.lineCount > initialMain.lineCount,
        )
        assertTrue(
            "narrow main first line contains fewer characters",
            atMinimum.firstLineCharacters < initialMain.firstLineCharacters,
        )

        compose.onNodeWithTag("split-pane-divider").performTouchInput {
            down(center)
            moveTo(center.copy(x = center.x + windowWidthPx * 0.60f), delayMillis = 450)
            up()
        }
        compose.waitForIdle()
        assertPaneGeometry(windowWidth)
        assertEquals(
            "right drag reaches the real maximum allocation",
            clampSplitFraction(windowWidth, SPLIT_PANE_DIVIDER_DP, 1f),
            fraction.floatValue,
            0.002f,
        )
        val atMaximum = requireNotNull(mainLayout.get())
        val narrowDetail = requireNotNull(detailLayout.get())
        assertTrue(
            "expanded main text wraps to fewer lines",
            atMaximum.lineCount < initialMain.lineCount,
        )
        assertTrue(
            "expanded main first line contains more characters",
            atMaximum.firstLineCharacters > initialMain.firstLineCharacters,
        )
        assertTrue(
            "narrow detail text wraps to more lines",
            narrowDetail.lineCount > initialDetail.lineCount,
        )
        assertTrue(
            "narrow detail first line contains fewer characters",
            narrowDetail.firstLineCharacters < initialDetail.firstLineCharacters,
        )
    }

    @Test
    fun dividerSemanticsSetProgressAndRestoreDefaultRatio() {
        val fraction = mutableFloatStateOf(0.55f)
        val width = AtomicReference<Float?>(null)
        compose.setContent {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                SideEffect { width.set(maxWidth.value) }
                AdaptiveSplitPane(
                    modifier = Modifier.fillMaxSize(),
                    savedLeftFraction = fraction.floatValue,
                    paneOpen = true, splitArticle = true,
                    bottomBarVisible = false,
                    onFractionChanged = { fraction.floatValue = it },
                    mainContent = { modifier, _ -> Box(modifier.testTag("semantic-main")) },
                    detailContent = { modifier, _, _ -> Box(modifier.testTag("semantic-detail")) },
                    bottomBar = { Box(it) },
                )
            }
        }
        compose.waitForIdle()
        val windowWidth = requireNotNull(width.get())
        assertTrue(
            "run this production-layout regression on the configured tablet",
            windowWidth >= 1200f,
        )

        compose.onNodeWithTag("split-pane-divider").performSemanticsAction(
            SemanticsActions.SetProgress
        ) { action ->
            assertTrue("semantic progress action is handled", action(0.62f))
        }
        compose.waitForIdle()
        assertEquals(0.62f, fraction.floatValue, 0.001f)
        assertPaneGeometryForSemanticCase(windowWidth, "semantic-main", "semantic-detail")

        val customActions =
            compose
                .onNodeWithTag("split-pane-divider")
                .fetchSemanticsNode()
                .config[SemanticsActions.CustomActions]
        val restore = customActions.single { it.label == "恢复默认左右比例" }
        compose.runOnIdle { assertTrue("restore action reports success", restore.action()) }
        compose.waitForIdle()
        assertEquals(SPLIT_PANE_DEFAULT_LEFT_FRACTION, fraction.floatValue, 0.001f)
        assertPaneGeometryForSemanticCase(windowWidth, "semantic-main", "semantic-detail")

        val range =
            compose
                .onNodeWithTag("split-pane-divider")
                .fetchSemanticsNode()
                .config[SemanticsProperties.ProgressBarRangeInfo]
        assertTrue("divider exposes its current bounded fraction", range is ProgressBarRangeInfo)
    }

    @Test
    fun savedFractionIsReclampedWhenTheAvailableWidthChanges() {
        val width = mutableFloatStateOf(1200f)
        val fraction = mutableFloatStateOf(0.99f)
        val measuredWidth = AtomicReference<Float?>(null)
        compose.setContent {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                BoxWithConstraints(Modifier.width(width.floatValue.dp)) {
                    SideEffect { measuredWidth.set(maxWidth.value) }
                    AdaptiveSplitPane(
                        modifier = Modifier.fillMaxSize(),
                        savedLeftFraction = fraction.floatValue,
                        paneOpen = true, splitArticle = true,
                        bottomBarVisible = false,
                        onFractionChanged = { fraction.floatValue = it },
                        mainContent = { modifier, _ -> Box(modifier.testTag("resize-main")) },
                        detailContent = { modifier, _, _ ->
                            Box(modifier.testTag("resize-detail"))
                        },
                        bottomBar = { Box(it) },
                    )
                }
            }
        }
        compose.waitForIdle()

        val wideWidth = requireNotNull(measuredWidth.get())
        assertEquals(1200f, wideWidth, 1f)
        assertPaneGeometryForSemanticCase(wideWidth, "resize-main", "resize-detail")
        val wideMaximum = clampSplitFraction(wideWidth, SPLIT_PANE_DIVIDER_DP, 1f)
        assertEquals(wideMaximum, fraction.floatValue, 0.001f)

        compose.runOnIdle { width.floatValue = 840f }
        compose.waitForIdle()
        val narrowWidth = requireNotNull(measuredWidth.get())
        assertEquals(840f, narrowWidth, 1f)
        val narrowMaximum = clampSplitFraction(narrowWidth, SPLIT_PANE_DIVIDER_DP, 1f)
        assertEquals(narrowMaximum, fraction.floatValue, 0.001f)
        assertTrue("width change reclamps the retained fraction", fraction.floatValue < wideMaximum)
        assertPaneGeometryForSemanticCase(narrowWidth, "resize-main", "resize-detail")
    }

    private fun assertPaneGeometry(availableWidth: Float) {
        val main = compose.onNodeWithTag("tablet-main", useUnmergedTree = true).getBoundsInRoot()
        val detail =
            compose.onNodeWithTag("tablet-detail", useUnmergedTree = true).getBoundsInRoot()
        assertPaneSizesAndGap(availableWidth, main.left, main.right, detail.left, detail.right)
        assertHandleBoundsAndAlignment(main.right, detail.left)
    }

    private fun assertPaneGeometryForSemanticCase(
        availableWidth: Float,
        mainTag: String,
        detailTag: String,
    ) {
        val main = compose.onNodeWithTag(mainTag, useUnmergedTree = true).getBoundsInRoot()
        val detail = compose.onNodeWithTag(detailTag, useUnmergedTree = true).getBoundsInRoot()
        assertPaneSizesAndGap(availableWidth, main.left, main.right, detail.left, detail.right)
        assertHandleBoundsAndAlignment(main.right, detail.left)
    }

    private fun assertPaneSizesAndGap(
        availableWidth: Float,
        mainLeft: androidx.compose.ui.unit.Dp,
        mainRight: androidx.compose.ui.unit.Dp,
        detailLeft: androidx.compose.ui.unit.Dp,
        detailRight: androidx.compose.ui.unit.Dp,
    ) {
        val mainWidth = mainRight - mainLeft
        val detailWidth = detailRight - detailLeft
        val gap = detailLeft - mainRight
        assertTrue(
            "main pane remains at least a quarter of the full width",
            mainWidth.value >= availableWidth * 0.25f - 1f,
        )
        assertTrue(
            "detail pane remains at least a quarter of the full width",
            detailWidth.value >= availableWidth * 0.25f - 1f,
        )
        assertEquals("divider gap is measured separately", SPLIT_PANE_DIVIDER_DP, gap.value, 1f)
        assertEquals(
            "pane widths and gap conserve the measured window width",
            availableWidth,
            mainWidth.value + gap.value + detailWidth.value,
            0.5f,
        )
    }

    private fun assertHandleBoundsAndAlignment(
        mainRight: androidx.compose.ui.unit.Dp,
        detailLeft: androidx.compose.ui.unit.Dp,
    ) {
        val bounds = compose.onNodeWithTag("split-pane-divider").getBoundsInRoot()
        assertEquals(48f, bounds.right.value - bounds.left.value, 0.5f)
        assertEquals(72f, bounds.bottom.value - bounds.top.value, 0.5f)
        assertEquals(
            "handle center aligns to the divider gap",
            (mainRight.value + detailLeft.value) / 2f,
            (bounds.left.value + bounds.right.value) / 2f,
            1f,
        )
    }

    @Composable
    private fun MeasuredPaneText(
        modifier: Modifier,
        text: String,
        result: AtomicReference<TextMeasure?>,
    ) {
        Text(
            text = text,
            modifier = modifier,
            fontSize = 16.sp,
            onTextLayout = { layout ->
                result.set(TextMeasure(layout.lineCount, layout.getLineEnd(0, visibleEnd = true)))
            },
        )
    }

    private data class TextMeasure(val lineCount: Int, val firstLineCharacters: Int)
}
