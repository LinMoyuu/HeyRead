package cn.heyread.app.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.dismiss
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import cn.heyread.app.data.media.MediaExporter
import cn.heyread.app.data.media.MediaImage
import cn.heyread.app.data.media.MediaUrlPolicy
import cn.heyread.app.data.media.MediaPixelOffset
import cn.heyread.app.data.media.MediaPixelSize
import cn.heyread.app.data.media.MediaViewportGeometry
import cn.heyread.app.data.media.StagedMedia
import cn.heyread.app.ui.motion.LocalMotionEnabled
import cn.heyread.app.ui.motion.MotionFrameRateHint
import coil.compose.AsyncImagePainter
import coil.compose.LocalImageLoader
import coil.request.ImageRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first

internal fun articleThumbnailRequest(context: android.content.Context, image: MediaImage, retry: Int = 0): ImageRequest =
    ImageRequest.Builder(context)
        .data(image.animationUrl ?: image.previewUrl)
        .memoryCacheKey("article-preview:${image.animationUrl ?: image.previewUrl}:$retry")
        .size(1080, 1080)
        .precision(coil.size.Precision.INEXACT)
        .scale(coil.size.Scale.FIT)
        .build()

@Composable
fun MediaImageThumbnail(
    image: MediaImage,
    modifier: Modifier = Modifier,
    fitToBounds: Boolean = false,
    articlePreview: Boolean = false,
    onClick: () -> Unit,
) {
    val context = LocalContext.current
    val source = rememberMediaPreviewSource()
    var retry by remember(image.previewUrl) { mutableIntStateOf(0) }
    var state by remember(image.previewUrl) { mutableStateOf<AsyncImagePainter.State?>(null) }
    Box(
        modifier.then(if (fitToBounds) Modifier else Modifier.heightIn(min = 176.dp)).then(source.modifier).clickable {
            source.capture(image.previewUrl)
            onClick()
        },
        contentAlignment = Alignment.Center,
    ) {
        AnimatedImage(
            model =
                remember(context, image.previewUrl, image.animationUrl, retry, articlePreview) {
                    if (articlePreview) articleThumbnailRequest(context, image, retry)
                    else ImageRequest.Builder(context)
                        .data(image.animationUrl ?: image.previewUrl)
                        .memoryCacheKey("${image.animationUrl ?: image.previewUrl}-$retry")
                        .build()
                },
            contentDescription = "查看${image.description.ifBlank { "图片" }}",
            contentScale = if (fitToBounds) ContentScale.Fit else ContentScale.FillWidth,
            modifier = if (fitToBounds) Modifier.fillMaxSize() else Modifier.fillMaxWidth().heightIn(min = 176.dp),
            onState = { state = it },
        )
        if (state !is AsyncImagePainter.State.Success) {
            Surface(color = Color.Black.copy(alpha = .68f), shape = MaterialTheme.shapes.small) {
                Text(
                    if (state is AsyncImagePainter.State.Error) "图片加载失败 · 点击重试" else "图片加载中",
                    Modifier.clickable { if (state is AsyncImagePainter.State.Error) retry++ }
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    color = Color.White,
                    style = MaterialTheme.typography.labelSmall,
                )
            }
        }
    }
}

internal class MediaPreviewSource(private val captureOrigin: (String, LayoutCoordinates) -> Unit) {
    private var coordinates: LayoutCoordinates? = null
    val modifier = Modifier.onGloballyPositioned { coordinates = it }

    fun capture(url: String) {
        coordinates?.takeIf { it.isAttached }?.let { captureOrigin(url, it) }
    }
}

private class MediaPreviewOrigin(val coordinates: LayoutCoordinates, val openingBounds: Rect) {
    fun currentBounds(): Rect? =
        coordinates.takeIf { it.isAttached }?.boundsInRoot()
            ?.takeIf { it.width > 1f && it.height > 1f }
}

private class MediaPreviewHostState {
    var preview by mutableStateOf<(@Composable () -> Unit)?>(null)
    private var pending: Pair<String, MediaPreviewOrigin>? = null

    fun capture(url: String, coordinates: LayoutCoordinates) {
        val bounds = coordinates.boundsInRoot()
        pending = if (bounds.width > 1f && bounds.height > 1f)
            url to MediaPreviewOrigin(coordinates, bounds) else null
    }

    fun takeOrigin(url: String): MediaPreviewOrigin? {
        val candidate = pending
        pending = null
        return candidate?.takeIf { it.first == url }?.second
    }
}

private val LocalMediaPreviewHost = staticCompositionLocalOf<MediaPreviewHostState?> { null }

@Composable
internal fun rememberMediaPreviewSource(): MediaPreviewSource {
    val host = LocalMediaPreviewHost.current
    return remember(host) {
        MediaPreviewSource { url, coordinates -> host?.capture(url, coordinates) }
    }
}

@Composable
internal fun MediaPreviewHost(darkTheme: Boolean, content: @Composable () -> Unit) {
    if (LocalMediaPreviewHost.current != null) {
        content()
        return
    }
    val host = remember { MediaPreviewHostState() }
    val preview = host.preview
    val window = LocalActivity.current?.window
    val view = LocalView.current
    SideEffect {
        if (window != null) {
            val lightBackground = !darkTheme && preview == null
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = lightBackground
                isAppearanceLightNavigationBars = lightBackground
            }
        }
    }
    Box(Modifier.fillMaxSize()) {
        Box(
            if (preview == null) Modifier
            else Modifier.semantics { hideFromAccessibility() }
        ) {
            CompositionLocalProvider(LocalMediaPreviewHost provides host, content = content)
        }
        preview?.invoke()
    }
}

@Suppress("DEPRECATION")
@Composable
fun MediaPreviewOverlay(
    image: MediaImage,
    onDismiss: () -> Unit,
    onExportPrepared: ((StagedMedia) -> Unit)? = null,
    gallery: List<MediaImage> = listOf(image),
    initialIndex: Int = 0,
) {
    val host = LocalMediaPreviewHost.current
    if (host == null) {
        MediaPreviewContent(image, onDismiss, onExportPrepared, gallery, initialIndex)
        return
    }
    val imageLoader = LocalImageLoader.current
    val latestContent = rememberUpdatedState<@Composable (MediaPreviewOrigin?) -> Unit> { origin ->
        CompositionLocalProvider(LocalImageLoader provides imageLoader) {
            MediaPreviewContent(image, onDismiss, onExportPrepared, gallery, initialIndex, origin)
        }
    }
    DisposableEffect(host) {
        val origin = host.takeOrigin(image.previewUrl)
        val content: @Composable () -> Unit = { latestContent.value(origin) }
        host.preview = content
        onDispose { if (host.preview === content) host.preview = null }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MediaPreviewContent(
    image: MediaImage,
    onDismiss: () -> Unit,
    onExportPrepared: ((StagedMedia) -> Unit)? = null,
    gallery: List<MediaImage> = listOf(image),
    initialIndex: Int = 0,
    origin: MediaPreviewOrigin? = null,
) {
    val context = LocalContext.current
    val exporter = remember(context) { MediaExporter(context.applicationContext) }
    val scope = rememberCoroutineScope()
    val gallerySnapshot = remember(image, gallery) { gallery.ifEmpty { listOf(image) }.toList() }
    val safeInitialIndex = initialIndex.coerceIn(0, gallerySnapshot.lastIndex)
    val pagerState =
        rememberPagerState(initialPage = safeInitialIndex, pageCount = { gallerySnapshot.size })
    val currentIndex = pagerState.settledPage.coerceIn(0, gallerySnapshot.lastIndex)
    val currentImage = gallerySnapshot[currentIndex]
    val parentPaneActive = LocalPaneContentActive.current
    val motionEnabled = LocalMotionEnabled.current
    var zoomJob by remember(gallerySnapshot) { mutableStateOf<Job?>(null) }
    val originalPages = remember(gallerySnapshot) { mutableStateMapOf<Int, Boolean>() }
    var menuOpen by remember(gallerySnapshot) { mutableStateOf(false) }
    val originalPhases = remember(gallerySnapshot) { mutableStateMapOf<Int, MediaImageLoadPhase>() }
    val retryByIndex = remember(gallerySnapshot) { mutableStateMapOf<Int, Int>() }
    val imageStates = remember(gallerySnapshot) { mutableStateMapOf<Int, MediaImageLoadPhase>() }
    val sourceSizes = remember(gallerySnapshot) { mutableStateMapOf<Int, MediaPixelSize>() }
    val gestureCentroid = remember(gallerySnapshot) { mutableStateOf(Offset.Zero) }
    var viewportSize by remember(gallerySnapshot) { mutableStateOf(MediaPixelSize(0f, 0f)) }
    var scale by remember(gallerySnapshot) { mutableFloatStateOf(1f) }
    var pan by remember(gallerySnapshot) { mutableStateOf(Offset.Zero) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var stagedForSave by remember { mutableStateOf<StagedMedia?>(null) }
    val currentPageIsOriginal = originalPages[currentIndex] == true
    val fittedImageSize =
        sourceSizes[currentIndex]?.let { MediaViewportGeometry.fitSize(it, viewportSize) }
    val canChangePage = !busy && stagedForSave == null
    fun isOnImage(point: Offset): Boolean {
        val fitted = fittedImageSize ?: return false
        val center = Offset(viewportSize.width / 2f, viewportSize.height / 2f) + pan
        return kotlin.math.abs(point.x - center.x) <= fitted.width * scale / 2f &&
            kotlin.math.abs(point.y - center.y) <= fitted.height * scale / 2f
    }
    val saveDocument =
        rememberLauncherForActivityResult(SaveImageDocument()) { uri: Uri? ->
            val staged = stagedForSave
            stagedForSave = null
            if (uri != null && staged != null)
                scope.launch {
                    busy = true
                    message = null
                    try {
                        exporter.copyToUri(staged, uri)
                        message = "图片已保存"
                    } catch (error: CancellationException) {
                        throw error
                    } catch (error: Exception) {
                        message = error.localizedMessage ?: "保存失败"
                    } finally {
                        busy = false
                    }
                }
            else staged?.file?.delete()
        }
    val transformState = rememberTransformableState { zoom, delta, _ ->
        zoomJob?.cancel()
        zoomJob = null
        val oldScale = scale
        val newScale = (oldScale * zoom).coerceIn(1f, 6f)
        val centroid = gestureCentroid.value
        val zoomedPan =
            MediaViewportGeometry.zoomAroundCentroid(
                MediaPixelOffset(pan.x, pan.y),
                oldScale,
                newScale,
                MediaPixelOffset(centroid.x, centroid.y),
                viewportSize,
            )
        val boundedPan =
            MediaViewportGeometry.constrainPan(
                MediaPixelOffset(zoomedPan.x + delta.x, zoomedPan.y + delta.y),
                fittedImageSize,
                viewportSize,
                newScale,
            )
        scale = newScale
        pan = Offset(boundedPan.x, boundedPan.y)
    }
    LaunchedEffect(pagerState.settledPage) {
        zoomJob?.cancel()
        zoomJob = null
        scale = 1f
        pan = Offset.Zero
        message = null
        menuOpen = false
    }
    fun saveImage() {
        if (!busy && stagedForSave == null)
            scope.launch {
                val exportIndex = currentIndex
                val exportImage = currentImage
                busy = true
                message = null
                try {
                    val staged =
                        exporter.prepare(
                            exportImage.exportUrl ?: error("没有可用的原图链接")
                        )
                    if (onExportPrepared != null) onExportPrepared(staged)
                    else if (Build.VERSION.SDK_INT >= 29) {
                        try {
                            exporter.saveToMediaStore(staged)
                            if (pagerState.settledPage == exportIndex)
                                message = "已保存到 Pictures/HeyRead"
                        } catch (error: CancellationException) {
                            throw error
                        } catch (error: Exception) {
                            staged.file.delete()
                            if (pagerState.settledPage == exportIndex)
                                message = error.localizedMessage ?: "保存失败"
                        }
                    } else {
                        stagedForSave = staged
                        saveDocument.launch(
                            SaveImageRequest(
                                staged.displayName,
                                staged.mimeType,
                            )
                        )
                    }
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Exception) {
                    if (pagerState.settledPage == exportIndex)
                        message = error.localizedMessage ?: "图片下载失败"
                } finally {
                    busy = false
                }
            }
    }
    fun shareImage() {
        if (!busy && stagedForSave == null)
            scope.launch {
                val exportIndex = currentIndex
                val exportImage = currentImage
                busy = true
                message = null
                try {
                    val staged =
                        exporter.prepare(
                            MediaUrlPolicy.originalOrPreview(exportImage.previewUrl, exportImage.originalUrl)
                                ?: error("没有可分享的图片链接")
                        )
                    val intent = exporter.shareIntent(staged)
                    context.startActivity(
                        Intent.createChooser(intent, "分享图片")
                    )
                    if (pagerState.settledPage == exportIndex)
                        message = "已打开系统分享面板"
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Exception) {
                    if (pagerState.settledPage == exportIndex)
                        message = error.localizedMessage ?: "图片准备失败"
                } finally {
                    busy = false
                }
            }
    }

    val latestOnDismiss by rememberUpdatedState(onDismiss)
    var shown by remember { mutableStateOf(false) }
    var closing by remember { mutableStateOf(false) }
    var dismissConfirmed by remember { mutableStateOf(false) }
    var closingOrigin by remember(origin) { mutableStateOf<Rect?>(null) }
    var viewportOrigin by remember { mutableStateOf(Offset.Zero) }
    fun beginClosing() {
        if (!closing) closingOrigin = origin?.currentBounds()
        closing = true
    }
    LaunchedEffect(Unit) { shown = true }
    val reveal = animateFloatAsState(
        if (shown && !closing) 1f else 0f,
        if (motionEnabled) {
            if (closing) tween(180, easing = FastOutLinearInEasing) else tween(230)
        } else snap(),
        label = "image preview visibility",
    )
    LaunchedEffect(dismissConfirmed) {
        if (dismissConfirmed) {
            snapshotFlow { reveal.value }.first { it <= 0f }
            latestOnDismiss()
        }
    }
    val confirmDismiss: () -> Unit = {
        beginClosing()
        dismissConfirmed = true
    }
    BackHandler {
        if (menuOpen) menuOpen = false else confirmDismiss()
    }
    fun zoomOnDoubleTap(centroid: Offset) {
        val fit = fittedImageSize ?: return
        val viewport = viewportSize
        val startScale = scale
        val targetScale = if (startScale > 1f) 1f else 2.5f
        val startPan = MediaPixelOffset(pan.x, pan.y)
        val anchor = MediaPixelOffset(centroid.x, centroid.y)
        fun updateZoom(nextScale: Float) {
            val zoomedPan = MediaViewportGeometry.zoomAroundCentroid(
                startPan, startScale, nextScale, anchor, viewport,
            )
            val centeredPan = MediaViewportGeometry.constrainPan(zoomedPan, fit, viewport, nextScale)
            scale = nextScale
            pan = Offset(centeredPan.x, centeredPan.y)
        }
        zoomJob?.cancel()
        if (!motionEnabled) {
            zoomJob = null
            updateZoom(targetScale)
        } else {
            zoomJob = scope.launch {
                try {
                    animate(startScale, targetScale, animationSpec = tween(240, easing = FastOutSlowInEasing)) { value, _ ->
                        updateZoom(value)
                    }
                } finally {
                    // A cancelled animation must not clear a newer zoom job.
                    val activeJob = kotlin.coroutines.coroutineContext[Job]
                    if (zoomJob === activeJob) zoomJob = null
                }
            }
        }
    }

    val onPreviewTap by rememberUpdatedState<(Offset) -> Boolean> { point ->
        beginClosing()
        !dismissConfirmed && isOnImage(point)
    }
    val onPreviewDoubleTap by rememberUpdatedState<(Offset) -> Unit> { point ->
        if (!dismissConfirmed) {
            closing = false
            zoomOnDoubleTap(point)
        }
    }
    val onPreviewLongPress by rememberUpdatedState<(Offset) -> Unit> { point ->
        if (isOnImage(point) && canChangePage && !pagerState.isScrollInProgress && !closing)
            menuOpen = true
    }
    val controlFill = Color.White.copy(alpha = 0.14f)
    val controlTextStyle = MaterialTheme.typography.labelSmall.copy(
        fontFeatureSettings = "tnum",
    )
    val pageCount = gallerySnapshot.size
    val measurer = rememberTextMeasurer()
    val indicatorSize = measurer.measure(
        AnnotatedString("$pageCount/$pageCount"), style = controlTextStyle, maxLines = 1,
    ).size
    val controlHeight = with(LocalDensity.current) {
        maxOf(indicatorSize.height.toDp() + 8.dp, indicatorSize.width.toDp() + 6.dp)
    }
    val controlRowHeight = controlHeight + 12.dp
    val activeOrigin = (if (closing) closingOrigin else origin?.openingBounds)
        ?.takeIf { motionEnabled }?.translate(-viewportOrigin)

    MotionFrameRateHint(pagerState.isScrollInProgress || zoomJob != null ||
        (reveal.value > 0f && reveal.value < 1f))
    Box(
        Modifier.fillMaxSize()
            .pointerInput(Unit) { detectTapGestures(onTap = { confirmDismiss() }) }
            .testTag("media-preview")
            .semantics {
                paneTitle = "图片预览"
                dismiss {
                    confirmDismiss()
                    true
                }
            }
    ) {
        Box(Modifier.matchParentSize().graphicsLayer { alpha = reveal.value }.background(Color.Black))
        Box(Modifier.fillMaxSize().safeDrawingPadding()) {
            Box(
                Modifier.fillMaxSize()
                    .clipToBounds()
                    .onGloballyPositioned { viewportOrigin = it.positionInRoot() }
                    .drawWithContent {
                        val from = activeOrigin
                        val progress = reveal.value
                        if (from == null || progress >= 1f) drawContent()
                        else clipRect(
                            left = from.left * (1f - progress),
                            top = from.top * (1f - progress),
                            right = from.right + (size.width - from.right) * progress,
                            bottom = from.bottom + (size.height - from.bottom) * progress,
                        ) { this@drawWithContent.drawContent() }
                    }
                    .onSizeChanged {
                        val nextViewport =
                            MediaPixelSize(it.width.toFloat(), it.height.toFloat())
                        viewportSize = nextViewport
                        val nextFit =
                            sourceSizes[currentIndex]?.let {
                                MediaViewportGeometry.fitSize(it, nextViewport)
                            }
                        val bounded =
                            MediaViewportGeometry.constrainPan(
                                MediaPixelOffset(pan.x, pan.y),
                                nextFit,
                                nextViewport,
                                scale,
                            )
                        pan = Offset(bounded.x, bounded.y)
                    }
                    .pointerInput(gallerySnapshot.size) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            do {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                val centroid = event.calculateCentroid(useCurrent = false)
                                if (centroid.isSpecified) gestureCentroid.value = centroid
                            } while (event.changes.any { it.pressed })
                        }
                    }
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            val down = awaitFirstDown()
                            down.consume()
                            val press = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                                // The wrapper distinguishes a timeout from a cancelled tap.
                                Pair(Unit, waitForUpOrCancellation())
                            }
                            if (press == null) {
                                onPreviewLongPress(down.position)
                                do {
                                    val event = awaitPointerEvent()
                                    event.changes.forEach { it.consume() }
                                } while (event.changes.any { it.pressed })
                                return@awaitEachGesture
                            }
                            val up = press.second ?: return@awaitEachGesture
                            up.consume()
                            // Start closing at release. A second tap reverses the transition.
                            if (!onPreviewTap(up.position)) {
                                confirmDismiss()
                                return@awaitEachGesture
                            }
                            val second = withTimeoutOrNull(viewConfiguration.doubleTapTimeoutMillis) {
                                var next = awaitFirstDown()
                                while (next.uptimeMillis < up.uptimeMillis + viewConfiguration.doubleTapMinTimeMillis)
                                    next = awaitFirstDown()
                                next
                            }
                            if (second == null) {
                                confirmDismiss()
                            } else {
                                second.consume()
                                closing = false
                                val secondUp = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                                    waitForUpOrCancellation()
                                }
                                if (secondUp != null) {
                                    secondUp.consume()
                                    onPreviewDoubleTap(secondUp.position)
                                } else confirmDismiss()
                            }
                        }
                    }
                    .semantics {
                        this[MediaScaleSemanticsKey] = scale
                        this[MediaPanXSemanticsKey] = pan.x
                        this[MediaPanYSemanticsKey] = pan.y
                        stateDescription = "放大 ${scale} 倍"
                        if (fittedImageSize != null && canChangePage) {
                            onLongClick(label = "图片操作") {
                                menuOpen = true
                                true
                            }
                        }
                    }
                    .testTag("media-image"),
                contentAlignment = Alignment.Center,
            ) {
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxSize().graphicsLayer {
                        val progress = reveal.value
                        val from = activeOrigin
                        if (from != null && progress < 1f && size.width > 0f && size.height > 0f) {
                            val fitted = fittedImageSize ?: MediaViewportGeometry.fitSize(
                                MediaPixelSize(from.width, from.height), viewportSize,
                            ) ?: MediaPixelSize(from.width, from.height)
                            val w = (fitted.width * scale).coerceAtLeast(1f)
                            val h = (fitted.height * scale).coerceAtLeast(1f)
                            val fromScale = maxOf(from.width / w, from.height / h)
                            val remaining = 1f - progress
                            val transitionScale = 1f + (fromScale - 1f) * remaining
                            scaleX = transitionScale
                            scaleY = transitionScale
                            translationX = (from.center.x - size.width / 2f - pan.x * fromScale) * remaining
                            translationY = (from.center.y - size.height / 2f - pan.y * fromScale) * remaining
                            alpha = (progress * 10f).coerceAtMost(1f)
                        } else {
                            scaleX = 1f
                            scaleY = 1f
                            translationX = 0f
                            translationY = 0f
                            alpha = progress
                        }
                    }.testTag("media-gallery-pager"),
                    userScrollEnabled = scale <= 1f && canChangePage,
                    key = { it },
                ) { page ->
                    val pageImage = gallerySnapshot[page]
                    val stablePage =
                        page == pagerState.settledPage && !pagerState.isScrollInProgress
                    val pageUsesOriginal = originalPages[page] == true
                    val requestUrl = pageImage.animationUrl ?: pageImage.previewUrl
                    val originalUrl = pageImage.exportUrl?.takeIf { pageUsesOriginal }
                    var originalReady by remember(originalUrl) { mutableStateOf(false) }
                    val retry = retryByIndex[page] ?: 0
                    val pageState = imageStates[page] ?: MediaImageLoadPhase.Loading
                    CompositionLocalProvider(
                        LocalPaneContentActive provides (parentPaneActive && stablePage)
                    ) {
                        Box(
                            Modifier.fillMaxSize()
                                .transformable(transformState, canPan = { scale > 1f })
                                .then(
                                    if (stablePage) Modifier
                                    else Modifier.semantics { hideFromAccessibility() }
                                )
                        ) {
                            fun recordSize(state: AsyncImagePainter.State) {
                                val intrinsic = (state as? AsyncImagePainter.State.Success)?.painter?.intrinsicSize
                                if (intrinsic == null || !intrinsic.width.isFinite() ||
                                    !intrinsic.height.isFinite() || intrinsic.width <= 0f ||
                                    intrinsic.height <= 0f) return
                                val size = MediaPixelSize(intrinsic.width, intrinsic.height)
                                sourceSizes[page] = size
                                if (stablePage) {
                                    val bounded = MediaViewportGeometry.constrainPan(
                                        MediaPixelOffset(pan.x, pan.y),
                                        MediaViewportGeometry.fitSize(size, viewportSize),
                                        viewportSize,
                                        scale,
                                    )
                                    pan = Offset(bounded.x, bounded.y)
                                }
                            }
                            val transform = Modifier.fillMaxSize().graphicsLayer {
                                scaleX = if (stablePage) scale else 1f
                                scaleY = if (stablePage) scale else 1f
                                translationX = if (stablePage) pan.x else 0f
                                translationY = if (stablePage) pan.y else 0f
                            }
                            val description = if (stablePage) pageImage.description.ifBlank { "图片" } else null
                            CompositionLocalProvider(
                                LocalPaneContentActive provides (parentPaneActive && stablePage && !originalReady)
                            ) {
                                AnimatedImage(
                                    model = remember(requestUrl, retry) {
                                        ImageRequest.Builder(context).data(requestUrl)
                                            .memoryCacheKey("$requestUrl-$retry").crossfade(false).build()
                                    },
                                    contentDescription = if (originalReady) null else description,
                                    contentScale = ContentScale.Fit,
                                    modifier = transform.graphicsLayer { alpha = if (originalReady) 0f else 1f }
                                        .testTag("media-image-page-$page"),
                                    onState = { state ->
                                        imageStates[page] = state.loadPhase()
                                        if (!originalReady) recordSize(state)
                                    },
                                )
                            }
                            if (originalUrl != null) {
                                AnimatedImage(
                                    model = remember(originalUrl) {
                                        ImageRequest.Builder(context).data(originalUrl)
                                            .memoryCacheKey("$originalUrl-0").crossfade(false).build()
                                    },
                                    contentDescription = if (originalReady) description else null,
                                    contentScale = ContentScale.Fit,
                                    modifier = transform.graphicsLayer { alpha = if (originalReady) 1f else 0f },
                                    onState = { state ->
                                        originalPhases[page] = state.loadPhase()
                                        originalReady = state is AsyncImagePainter.State.Success
                                        if (originalReady) recordSize(state)
                                    },
                                )
                            }
                            if (stablePage && pageState != MediaImageLoadPhase.Success && !originalReady) {
                                Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(if (pageState == MediaImageLoadPhase.Error) "图片加载失败" else "图片加载中…",
                                        color = Color.White)
                                    if (pageState == MediaImageLoadPhase.Error)
                                        TextButton(onClick = { retryByIndex[page] = retry + 1 }) {
                                            Text("重试", color = Color.White)
                                        }
                                }
                            }
                        }
                    }
                }
            }
            Box(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                    .height(controlRowHeight).graphicsLayer { alpha = reveal.value }
                    .padding(horizontal = 12.dp)
            ) {
                Surface(
                    onClick = ::saveImage,
                    enabled = canChangePage && !pagerState.isScrollInProgress,
                    modifier = Modifier.align(Alignment.CenterStart).size(controlHeight)
                        .testTag("media-save-button").semantics { contentDescription = "保存原图" },
                    shape = RoundedCornerShape(4.dp),
                    color = controlFill,
                    contentColor = Color.White,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        MediaDownloadIcon()
                    }
                }
                val originalPhase = originalPhases[currentIndex]
                if (currentImage.hasHigherResolutionSource &&
                    (!currentPageIsOriginal || originalPhase == MediaImageLoadPhase.Error)) {
                    Surface(
                        onClick = {
                            message = null
                            if (currentPageIsOriginal) {
                                originalPages.remove(currentIndex)
                                originalPhases.remove(currentIndex)
                            } else originalPages[currentIndex] = true
                        },
                        enabled = canChangePage && !pagerState.isScrollInProgress,
                        modifier = Modifier.align(Alignment.Center).height(controlHeight)
                            .widthIn(min = controlHeight + 16.dp).testTag("media-original-toggle"),
                        shape = RoundedCornerShape(4.dp),
                        color = controlFill,
                        contentColor = Color.White,
                    ) {
                        Box(Modifier.padding(horizontal = 9.dp), contentAlignment = Alignment.Center) {
                            Text(
                                if (currentPageIsOriginal) "返回预览" else "查看原图",
                                style = controlTextStyle,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                } else if (currentPageIsOriginal && originalPhase != MediaImageLoadPhase.Success) {
                    CircularProgressIndicator(
                        Modifier.align(Alignment.Center).size(16.dp),
                        color = Color.White, strokeWidth = 2.dp,
                    )
                }
                if (gallerySnapshot.size > 1) {
                    Box(
                        Modifier.align(Alignment.CenterEnd).size(controlHeight)
                            .background(controlFill, RoundedCornerShape(4.dp))
                            .testTag("media-page-indicator").semantics(mergeDescendants = true) {},
                        contentAlignment = Alignment.Center,
                    ) {
                        Text((pagerState.currentPage + 1).toString() + "/" + gallerySnapshot.size,
                            color = Color.White, style = controlTextStyle, maxLines = 1, softWrap = false)
                    }
                }
            }
            if (currentPageIsOriginal && originalPhases[currentIndex] == MediaImageLoadPhase.Error) {
                Text("原图加载失败", Modifier.align(Alignment.TopCenter).padding(12.dp)
                    .background(Color(0xFF303030), RoundedCornerShape(4.dp)).padding(8.dp), color = Color.White)
            }
            if (busy) {
                CircularProgressIndicator(
                    Modifier.align(Alignment.TopCenter).padding(12.dp).size(22.dp),
                    color = Color.White,
                    strokeWidth = 2.dp,
                )
            }
            message?.let {
                Text(
                    it,
                    Modifier.align(Alignment.TopCenter).padding(12.dp)
                        .background(Color.Black.copy(alpha = .68f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    color = Color.White,
                )
            }
        }
        if (menuOpen) {
            Box(
                Modifier.fillMaxSize().background(Color.Black.copy(alpha = .42f))
                    .clickable(interactionSource = null, indication = null) { menuOpen = false },
            )
            Surface(
                modifier = Modifier.align(Alignment.Center).padding(horizontal = 24.dp)
                    .width(224.dp).testTag("media-actions-menu"),
                shape = RoundedCornerShape(12.dp),
                tonalElevation = 6.dp,
            ) {
                Column(Modifier.padding(vertical = 8.dp), horizontalAlignment = Alignment.Start) {
                    Text("保存图片", Modifier.fillMaxWidth()
                        .clickable(enabled = canChangePage) {
                            menuOpen = false
                            saveImage()
                        }.padding(horizontal = 24.dp, vertical = 15.dp).testTag("media-save"))
                    Text("分享图片", Modifier.fillMaxWidth()
                        .clickable(enabled = canChangePage) {
                            menuOpen = false
                            shareImage()
                        }.padding(horizontal = 24.dp, vertical = 15.dp).testTag("media-share"))
                }
            }
        }
    }
}

@Composable
private fun MediaDownloadIcon() {
    Canvas(Modifier.size(16.dp)) {
        val stroke = 1.5.dp.toPx()
        fun line(x1: Float, y1: Float, x2: Float, y2: Float) =
            drawLine(Color.White, Offset(size.width * x1, size.height * y1),
                Offset(size.width * x2, size.height * y2), stroke, StrokeCap.Round)
        line(.5f, .15f, .5f, .62f)
        line(.28f, .41f, .5f, .63f)
        line(.5f, .63f, .72f, .41f)
        line(.2f, .82f, .8f, .82f)
    }
}

private fun AsyncImagePainter.State.loadPhase(): MediaImageLoadPhase = when (this) {
    is AsyncImagePainter.State.Success -> MediaImageLoadPhase.Success
    is AsyncImagePainter.State.Error -> MediaImageLoadPhase.Error
    else -> MediaImageLoadPhase.Loading
}

private enum class MediaImageLoadPhase {
    Loading,
    Success,
    Error,
}

internal val MediaScaleSemanticsKey = SemanticsPropertyKey<Float>("MediaScale")
internal val MediaPanXSemanticsKey = SemanticsPropertyKey<Float>("MediaPanX")
internal val MediaPanYSemanticsKey = SemanticsPropertyKey<Float>("MediaPanY")

private data class SaveImageRequest(val name: String, val mime: String)

private class SaveImageDocument : ActivityResultContract<SaveImageRequest, Uri?>() {
    override fun createIntent(context: Context, input: SaveImageRequest): Intent =
        Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = input.mime
            putExtra(Intent.EXTRA_TITLE, input.name)
        }

    override fun parseResult(resultCode: Int, intent: Intent?): Uri? =
        if (resultCode == android.app.Activity.RESULT_OK) intent?.data else null
}
