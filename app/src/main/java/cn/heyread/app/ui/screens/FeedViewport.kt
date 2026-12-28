package cn.heyread.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.staggeredgrid.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import cn.heyread.app.navigation.LocalFeedPaneWidths
import cn.heyread.app.navigation.LocalPhotoCards
import cn.heyread.app.navigation.LocalWaterfall
import cn.heyread.app.ui.components.LocalPaneContentActive
import cn.heyread.app.ui.components.LocalPaneWidthAnimating
import cn.heyread.app.ui.motion.LocalSharedCoverCoordinator
import cn.heyread.app.ui.motion.pageInputGate
import kotlin.math.abs

internal val LocalSecondaryFeed = compositionLocalOf { false }

internal data class FeedViewport(
  val full: LazyStaggeredGridState,
  val narrow: LazyStaggeredGridState?,
  val active: LazyStaggeredGridState,
  val scroll: FeedScrollTracker,
)

internal class FeedScrollTracker(private val full: LazyStaggeredGridState) : NestedScrollConnection {
  private var active = full
  private var travel = 0f

  override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
    if (active !== full && source == NestedScrollSource.UserInput) travel += abs(consumed.y)
    return Offset.Zero
  }

  fun switchTo(target: LazyStaggeredGridState, threshold: Float) {
    if (target === active) return
    // Leave the full grid's per-lane offsets untouched for short visits.
    if (target === full && travel >= threshold) {
      full.requestScrollToItem(active.firstVisibleItemIndex, active.firstVisibleItemScrollOffset)
    }
    travel = 0f
    active = target
  }
}

@Composable
internal fun rememberFeedViewport(
  full: LazyStaggeredGridState,
  selected: String? = null,
): FeedViewport {
  val panes = LocalFeedPaneWidths.current.takeIf { LocalWaterfall.current }
  val scroll = remember(full) { FeedScrollTracker(full) }
  val threshold = with(LocalDensity.current) { 96.dp.toPx() }
  // Seed the new layout before its first measure. Never scroll the old layout to focus a card.
  val narrow = remember(full, panes != null) {
    if (panes == null) null else {
      val clicked = full.layoutInfo.visibleItemsInfo.firstOrNull { it.key == selected }
      if (clicked != null) LazyStaggeredGridState(clicked.index, 0)
      else LazyStaggeredGridState(full.firstVisibleItemIndex, full.firstVisibleItemScrollOffset)
    }
  }
  val target = narrow?.takeIf { panes?.expanded == true } ?: full
  SideEffect { scroll.switchTo(target, threshold) }
  LaunchedEffect(target, selected) {
    if (target === full || selected == null || target.isScrollInProgress) return@LaunchedEffect
    val layout = target.layoutInfo
    val card = layout.visibleItemsInfo.firstOrNull { it.key == selected } ?: return@LaunchedEffect
    val start = layout.viewportStartOffset + layout.beforeContentPadding
    val end = layout.viewportEndOffset - layout.afterContentPadding
    if (card.offset.y < start || (card.offset.y > start && card.offset.y + card.size.height > end)) {
      target.requestScrollToItem(card.index)
    }
  }
  return FeedViewport(full, narrow, target, scroll)
}

// Keep the full layout visible while the selected card is measured and its image is attached.
internal fun feedReveal(progress: Float): Float {
  val t = ((progress - 0.5f) * 2f).coerceIn(0f, 1f)
  return t * t * (3f - 2f * t)
}

@Composable
internal fun ResponsiveFeedGrid(
  viewport: FeedViewport,
  modifier: Modifier,
  contentPadding: PaddingValues,
  content: LazyStaggeredGridScope.() -> Unit,
) {
  val photo = LocalPhotoCards.current
  val waterfall = LocalWaterfall.current
  val panes = LocalFeedPaneWidths.current.takeIf { waterfall }
  val transition = panes?.takeIf { LocalPaneWidthAnimating.current }
  val moving = transition != null
  val direction = LocalLayoutDirection.current
  val spacing = if (photo) 16.dp else 12.dp
  val padding = contentPadding.calculateLeftPadding(direction) + contentPadding.calculateRightPadding(direction)
  val background = MaterialTheme.colorScheme.background
  val active = LocalPaneContentActive.current
  val coordinator = LocalSharedCoverCoordinator.current
  BoxWithConstraints(modifier.clipToBounds().nestedScroll(viewport.scroll).pageInputGate(!moving)) {
    // Measure only the two real layouts. The outer pane clips the full grid at the moving
    // divider. No partially visible lane is squeezed back on top of its neighbour.
    for (state in listOfNotNull(viewport.full, viewport.narrow)) {
      val split = state === viewport.narrow
      val secondary = state !== viewport.active
      if (secondary && !moving) continue
      key(state) {
        val width = when {
          transition == null -> maxWidth
          split -> transition.split
          else -> transition.full
        }
        val count = if (waterfall) waterfallColumnCount((width - padding).value, spacing.value, photo) else 1
        CompositionLocalProvider(
          LocalSecondaryFeed provides secondary,
          LocalPaneContentActive provides (active && !secondary),
          LocalSharedCoverCoordinator provides if (secondary) null else coordinator,
        ) {
          LazyVerticalStaggeredGrid(
            columns = StaggeredGridCells.Fixed(count),
            state = state,
            modifier = Modifier
              .then(if (secondary) Modifier.clearAndSetSemantics {} else Modifier)
              .then(
                if (transition == null) Modifier
                else Modifier.graphicsLayer {
                  val progress = transition.progress.value.coerceIn(0f, 1f)
                  // The divider clips the moving edge. Keep text and images at their real size.
                  if (split) {
                    alpha = feedReveal(progress)
                    translationX = -12.dp.toPx() * (1f - alpha)
                  } else {
                    translationX = -12.dp.toPx() * progress
                  }
                }.background(background)
              )
              .layout { measurable, constraints ->
                val px = width.roundToPx()
                val grid = measurable.measure(constraints.copy(minWidth = px, maxWidth = px))
                layout(constraints.maxWidth, grid.height) { grid.placeRelative(0, 0) }
              }
              .fillMaxSize(),
            contentPadding = contentPadding,
            horizontalArrangement = Arrangement.spacedBy(spacing),
            verticalItemSpacing = if (photo) 20.dp else 10.dp,
            content = content,
          )
        }
      }
    }
  }
}
