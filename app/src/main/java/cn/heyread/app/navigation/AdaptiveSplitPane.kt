package cn.heyread.app.navigation

import cn.heyread.app.ui.theme.*
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.semantics.stateDescription
import kotlin.math.roundToInt
import androidx.compose.ui.unit.dp
import cn.heyread.app.ui.components.LocalPaneWidthAnimating
import cn.heyread.app.ui.components.ScrollChromeState
import cn.heyread.app.ui.components.rememberChromeBarMotion
import cn.heyread.app.ui.motion.CoverCoordinateTransform
import cn.heyread.app.ui.motion.LocalCoverCoordinateTransforms
import cn.heyread.app.ui.motion.MotionFrameRateHint
import cn.heyread.app.ui.motion.MotionTokens
import cn.heyread.app.ui.motion.pageInputGate

internal data class FeedPaneWidths(
    val full: Dp,
    val split: Dp,
    val expanded: Boolean,
    val progress: androidx.compose.runtime.State<Float>,
)
internal val LocalFeedPaneWidths = compositionLocalOf<FeedPaneWidths?> { null }

internal data class PaneEdges(val top: Dp = 0.dp, val bottom: Dp = 0.dp)
internal val LocalPaneEdges = compositionLocalOf { PaneEdges() }
internal val LocalTabletWindow = compositionLocalOf { false }
internal val LocalFloatingBarInset = compositionLocalOf { 0.dp }

@Composable
internal fun AdaptiveSplitPane(
    modifier: Modifier = Modifier,
    savedLeftFraction: Float,
    paneOpen: Boolean,
    splitArticle: Boolean = false,
    onFullWidthPlaced: () -> Unit = {},
    bottomBarVisible: Boolean,
    motionEnabled: Boolean = true,
    onFractionChanged: (Float) -> Unit,
    onResizeStarted: () -> Unit = {},
    onResizeFinished: () -> Unit = {},
    onWindowWidthChanged: () -> Unit = {},
    mainContent: @Composable (Modifier, Boolean) -> Unit,
    detailContent:
        @Composable
        (modifier: Modifier, paneVisible: Boolean, isDualPane: Boolean) -> Unit,
    scrollChrome: ScrollChromeState? = null,
    dividerResetCount: Int = 0,
    systemEdges: PaneEdges = PaneEdges(),
    floatingBottomBar: Boolean = false,
    rootRailWidth: Dp = 0.dp,
    keepRootStationary: Boolean = false,
    bottomBar: @Composable (Modifier) -> Unit,
) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        val availableWidth = (maxWidth - rootRailWidth).coerceAtLeast(0.dp).value
        val viewportWidthPx = with(LocalDensity.current) { maxWidth.toPx() }
        var previousAvailableWidth by remember { mutableFloatStateOf(availableWidth) }
        SideEffect {
            if (previousAvailableWidth != availableWidth) {
                previousAvailableWidth = availableWidth
                onWindowWidthChanged()
            }
        }
        val isDualPane = splitArticle && paneOpen
        val dividerWidth = SPLIT_PANE_DIVIDER_DP.coerceAtMost(availableWidth)
        var preferredFraction by remember(dividerResetCount) {
            mutableFloatStateOf(savedLeftFraction)
        }
        val fraction = clampSplitFraction(availableWidth, dividerWidth, preferredFraction)
        val widths = splitPaneWidths(availableWidth, dividerWidth, fraction)
        val rootVisible = isDualPane || !paneOpen
        val detailVisible = isDualPane || paneOpen
        val barMotion = key(scrollChrome) {
            rememberChromeBarMotion(
                hidden = scrollChrome?.hideBottom == true,
                motionEnabled = scrollChrome?.motionEnabled == true,
            )
        }
        val showBottomBar = bottomBarVisible && barMotion.occupiesSpace
        val barHeight = if (floatingBottomBar) {
            80.dp + 16.dp * (LocalDensity.current.fontScale - 1f).coerceAtLeast(0f)
        } else 80.dp
        val barActive = showBottomBar && barMotion.acceptsInput
        val reservesBar = barActive && !floatingBottomBar
        val mainEdges = if (reservesBar) systemEdges.copy(bottom = 0.dp) else systemEdges
        // Move the pane boundary in layout. The article never changes its measured
        // width while sliding, even if the user reverses the transition.
        val splitTransition = updateTransition(isDualPane, label = "article split")
        val visibility = splitTransition.animateFloat(
            transitionSpec = {
                if (motionEnabled) tween(SPLIT_MOTION_MS, easing = MotionTokens.STANDARD)
                else snap()
            },
            label = "split visibility",
        ) { open -> if (open) 1f else 0f }
        val splitChanging = motionEnabled &&
            (splitTransition.currentState != isDualPane || splitTransition.isRunning ||
                visibility.value != if (isDualPane) 1f else 0f)
        val splitFrame = holdsSplitPaneGeometry(isDualPane, paneOpen, splitChanging)
        val feedWidths = if (splitFrame) {
            FeedPaneWidths(availableWidth.dp, widths.left.dp, isDualPane, visibility)
        } else null
        val animatePhonePane = motionEnabled && !splitArticle && !splitFrame
        val phoneTransition =
            if (animatePhonePane) remember { Animatable(if (paneOpen) 1f else 0f) } else null
        var previousPaneOpen by remember { mutableStateOf(paneOpen) }
        var paneAnimationActive by remember { mutableStateOf(false) }
        SideEffect { previousPaneOpen = paneOpen }
        LaunchedEffect(phoneTransition, paneOpen) {
            val progress = phoneTransition ?: return@LaunchedEffect
            paneAnimationActive = progress.value != if (paneOpen) 1f else 0f
            try {
                progress.animateTo(
                    if (paneOpen) 1f else 0f,
                    tween(MotionTokens.PAGE, easing = MotionTokens.EMPHASIZED),
                )
            } finally {
                paneAnimationActive = false
            }
        }
        MotionFrameRateHint(splitTransition.isRunning || phoneTransition?.isRunning == true)
        val transitionStarted = animatePhonePane && paneOpen != previousPaneOpen
        val transitioning =
            animatePhonePane &&
                (paneAnimationActive || phoneTransition?.isRunning == true || transitionStarted)
        val parentTransforms = LocalCoverCoordinateTransforms.current
        val moveRoot = animatePhonePane && !keepRootStationary
        val rootTransforms = if (moveRoot) {
            remember(parentTransforms, phoneTransition, viewportWidthPx) {
                derivedStateOf {
                    parentTransforms.value + CoverCoordinateTransform(
                        translationX = -viewportWidthPx * (phoneTransition?.value ?: 0f) * 0.25f
                    )
                }
            }
        } else parentTransforms
        val detailTransforms =
            if (animatePhonePane) {
                remember(parentTransforms, phoneTransition, viewportWidthPx) {
                    derivedStateOf {
                        parentTransforms.value +
                            CoverCoordinateTransform(
                                translationX =
                                    (1f - (phoneTransition?.value ?: 0f)) * viewportWidthPx * 0.25f
                            )
                    }
                }
            } else parentTransforms
        val glass = rememberGlassSource(showBottomBar && floatingBottomBar)
        Layout(
            content = {
                CompositionLocalProvider(
                    LocalFeedPaneWidths provides feedWidths,
                    LocalCoverCoordinateTransforms provides rootTransforms,
                    LocalPaneWidthAnimating provides splitChanging,
                    LocalPaneEdges provides mainEdges,
                    LocalFloatingBarInset provides if (barActive && floatingBottomBar) barHeight else 0.dp,
                ) {
                    Box(
                        Modifier.fillMaxSize()
                            .clipToBounds()
                            .then(if (moveRoot) Modifier.graphicsLayer {
                                translationX = -size.width * (phoneTransition?.value ?: 0f) * 0.25f
                            } else Modifier).glassSource(glass),
                        propagateMinConstraints = true,
                    ) {
                        mainContent(
                            Modifier.fillMaxSize().clipToBounds().onGloballyPositioned {
                                if (!paneOpen && it.size.width == viewportWidthPx.roundToInt()) {
                                    onFullWidthPlaced()
                                }
                            },
                            rootVisible,
                        )
                    }
                }
                CompositionLocalProvider(
                    LocalCoverCoordinateTransforms provides detailTransforms,
                    LocalPaneEdges provides systemEdges,
                ) {
                    Box(
                        Modifier.fillMaxSize()
                            .then(
                                if (splitFrame) {
                                    Modifier.clipToBounds().pageInputGate(isDualPane)
                                } else if (animatePhonePane) {
                                    Modifier.graphicsLayer {
                                        translationX = size.width * (1f - (phoneTransition?.value ?: 0f)) * 0.25f
                                    }
                                } else Modifier
                            )
                    ) {
                        detailContent(Modifier.fillMaxSize(), detailVisible, isDualPane)
                    }
                }
                Box(
                    Modifier.fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                        .testTag("split-pane-divider-background")
                )
                Box(Modifier.fillMaxSize().pageInputGate(isDualPane && !splitChanging)) {
                    if (splitFrame) {
                        SplitPaneDivider(
                            availableWidth = availableWidth,
                            dividerWidth = dividerWidth,
                            fraction = fraction,
                            onFractionChange = {
                                preferredFraction = it
                                onFractionChanged(it)
                            },
                            onResizeStarted = onResizeStarted,
                            onResizeFinished = onResizeFinished,
                        )
                    }
                }
                Box(
                    Modifier.fillMaxSize()
                        .graphicsLayer {
                            if (moveRoot) translationX = -size.width * (phoneTransition?.value ?: 0f) * 0.25f
                            translationY = size.height * barMotion.fraction
                        }
                        .pageInputGate(rootVisible && !transitioning && barActive),
                ) {
                    if (showBottomBar) {
                        Box(Modifier.fillMaxSize().padding(bottom = systemEdges.bottom)) {
                            CompositionLocalProvider(LocalBarGlass provides glass) {
                                bottomBar(Modifier.fillMaxSize())
                            }
                        }
                    }
                }
            },
            modifier = Modifier.fillMaxSize().clipToBounds().testTag("adaptive-pane-layout"),
        ) { measurables, constraints ->
            val widthPx = constraints.maxWidth
            val heightPx = constraints.maxHeight
            val frame = splitPaneFrame(
                widthPx, widths.divider.dp.roundToPx(), (widths.left.dp + rootRailWidth).roundToPx(),
                splitFrame, if (motionEnabled) visibility.value else if (isDualPane) 1f else 0f,
            )
            val leftPx = frame.listWidth
            val rightPx = frame.articleWidth
            val barHeightPx = if (showBottomBar) barHeight.roundToPx() + systemEdges.bottom.roundToPx() else 0
            val reservedBarHeight = if (reservesBar) barHeightPx else 0
            val rootHeight = (heightPx - reservedBarHeight).coerceAtLeast(0)
            val root = measurables[0].measure(Constraints.fixed(leftPx, rootHeight))
            val detail = measurables[1].measure(Constraints.fixed(rightPx, heightPx))
            val dividerBackground =
                measurables[2].measure(Constraints.fixed(frame.dividerWidth, heightPx))
            val divider =
                measurables[3].measure(
                    Constraints.fixed(
                        if (splitFrame) 48.dp.roundToPx() else 0,
                        if (splitFrame) heightPx else 0,
                    )
                )
            val barWidth = if (splitFrame) leftPx else widthPx
            val bar = measurables[4].measure(Constraints.fixed(barWidth, barHeightPx))
            layout(widthPx, heightPx) {
                if (isDualPane || rootVisible || transitioning) root.place(0, 0, zIndex = 0f)
                if (splitFrame || detailVisible || transitioning)
                    detail.place(frame.articleLeft, 0, zIndex = 1f)
                if (frame.dividerWidth > 0) {
                    dividerBackground.place(leftPx, 0, zIndex = 2f)
                    divider.place(
                        leftPx + frame.dividerWidth / 2 - divider.width / 2, 0, zIndex = 3f,
                    )
                }
                if (showBottomBar && (rootVisible || transitioning)) bar.place(0, heightPx - barHeightPx, zIndex = 0.5f)
            }
        }
    }
}

@Composable
internal fun SplitPaneDivider(
    availableWidth: Float,
    dividerWidth: Float,
    fraction: Float,
    onFractionChange: (Float) -> Unit,
    onResizeStarted: () -> Unit,
    onResizeFinished: () -> Unit,
) {
    val currentFraction by rememberUpdatedState(fraction)
    val changeFraction by rememberUpdatedState(onFractionChange)
    val startResize by rememberUpdatedState(onResizeStarted)
    val finishResize by rememberUpdatedState(onResizeFinished)
    var handleCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var dragging by remember { mutableStateOf(false) }
    val leftPercent = (fraction * 100).roundToInt()
    val proportions = "$leftPercent% / ${100 - leftPercent}%"
    val popupOffset = with(LocalDensity.current) { 50.dp.roundToPx() }
    if (dragging) {
        Popup(
            alignment = Alignment.Center,
            offset = IntOffset(0, -popupOffset),
            properties = PopupProperties(focusable = false, dismissOnClickOutside = false),
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.inverseSurface,
            ) {
                Text(
                    proportions,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    color = MaterialTheme.colorScheme.inverseOnSurface,
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }
    }
    val hairline = with(LocalDensity.current) { 1.toDp() }
    Box(Modifier.fillMaxSize().testTag("split-pane-divider-slot")) {
        Box(
            Modifier.align(Alignment.Center)
                .width(hairline)
                .fillMaxHeight()
                .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.28f))
        )
        Box(
            Modifier.align(Alignment.Center)
                .requiredSize(48.dp, 72.dp)
                .onGloballyPositioned { handleCoordinates = it }
                .pointerInput(availableWidth, dividerWidth) {
                    var initialFraction = currentFraction
                    var initialX: Float? = null
                    try {
                        detectDragGestures(
                            onDragStart = {
                                initialFraction = currentFraction
                                initialX = null
                                dragging = true
                                startResize()
                            },
                            onDragEnd = {
                                dragging = false
                                finishResize()
                            },
                            onDragCancel = {
                                dragging = false
                                finishResize()
                            },
                        ) { change, dragAmount ->
                            val coordinates = handleCoordinates?.takeIf { it.isAttached }
                                ?: return@detectDragGestures
                            val rootX = coordinates.localToRoot(change.position).x
                            if (!rootX.isFinite()) return@detectDragGestures
                            val origin = initialX ?: (rootX - dragAmount.x).also { initialX = it }
                            change.consume()
                            changeFraction(
                                adjustSplitFractionForDrag(
                                    availableWidth, dividerWidth, initialFraction, (rootX - origin) / density,
                                )
                            )
                        }
                    } finally {
                        if (dragging) {
                            dragging = false
                            finishResize()
                        }
                    }
                }
                .semantics {
                    contentDescription = "调整左右栏宽度"
                    stateDescription = proportions
                    val paneWidth = (availableWidth - dividerWidth).coerceAtLeast(1f)
                    val minimum =
                        (availableWidth * SPLIT_PANE_MIN_FRACTION / paneWidth).coerceAtMost(0.5f)
                    progressBarRangeInfo = ProgressBarRangeInfo(fraction, minimum..(1f - minimum))
                    setProgress { requested ->
                        onResizeStarted()
                        onFractionChange(
                            clampSplitFraction(availableWidth, dividerWidth, requested)
                        )
                        onResizeFinished()
                        true
                    }
                    customActions =
                        listOf(
                            CustomAccessibilityAction("恢复默认左右比例") {
                                onResizeStarted()
                                onFractionChange(
                                    clampSplitFraction(
                                        availableWidth,
                                        dividerWidth,
                                        SPLIT_PANE_DEFAULT_LEFT_FRACTION,
                                    )
                                )
                                onResizeFinished()
                                true
                            }
                        )
                }
                .onKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown) return@onKeyEvent false
                    val step = 0.025f
                    val next =
                        when (event.key) {
                            Key.DirectionLeft -> fraction - step
                            Key.DirectionRight -> fraction + step
                            Key.Home -> SPLIT_PANE_DEFAULT_LEFT_FRACTION
                            else -> return@onKeyEvent false
                        }
                    onResizeStarted()
                    onFractionChange(clampSplitFraction(availableWidth, dividerWidth, next))
                    onResizeFinished()
                    true
                }
                .focusable()
                .testTag("split-pane-divider")
        )
        Box(
            Modifier.align(Alignment.Center)
                .width(2.dp)
                .heightIn(min = 18.dp, max = 24.dp)
                .clip(RoundedCornerShape(50))
                .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.48f))
        )
    }
}
