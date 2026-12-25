package cn.heyread.app.ui.screens

import android.util.LruCache
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import cn.heyread.app.data.model.Story
import coil.compose.AsyncImagePainter
import coil.decode.DataSource
import kotlinx.coroutines.delay

private val decodedCoverRatios = LruCache<String, Float>(512)

@Composable
internal fun feedCoverRatio(
  story: Story,
  success: AsyncImagePainter.State.Success?,
  motion: Boolean,
): Float {
  val url = story.image ?: return 1f
  val supplied = story.coverSize?.takeIf { it.width > 0 && it.height > 0 }
  val knownRatio = supplied?.let { photoAspectRatio(it.width.toFloat(), it.height.toFloat()) }
  var learned by remember(url) { mutableStateOf(decodedCoverRatios.get(url)) }
  val size = success?.painter?.intrinsicSize
  val decoded = size?.takeIf {
    it != androidx.compose.ui.geometry.Size.Unspecified &&
      it.width.isFinite() && it.height.isFinite() && it.width > 0 && it.height > 0
  }?.let { photoAspectRatio(it.width, it.height) }
  if (knownRatio == null && decoded != null && learned != decoded) {
    SideEffect {
      decodedCoverRatios.put(url, decoded)
      learned = decoded
    }
  }
  if (knownRatio != null) return knownRatio
  return animateFloatAsState(
    targetValue = decoded ?: learned ?: 1f,
    animationSpec = if (motion && success?.result?.dataSource != DataSource.MEMORY_CACHE)
      tween(220) else snap(),
    label = "feed cover ratio",
  ).value
}

@Composable
internal fun feedCoverAlpha(success: AsyncImagePainter.State.Success?, motion: Boolean): State<Float> =
  animateFloatAsState(
    targetValue = if (success != null) 1f else 0f,
    animationSpec = if (motion && success != null && success.result.dataSource != DataSource.MEMORY_CACHE)
      tween(260) else snap(),
    label = "feed cover reveal",
  )

@Composable
internal fun FeedCoverLoading(modifier: Modifier = Modifier) {
  // Fast cache hits need neither a sweep nor a transient loading indicator.
  var show by remember { mutableStateOf(false) }
  LaunchedEffect(Unit) {
    delay(120)
    show = true
  }
  if (!show) return
  val highlight = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.07f)
  val phase by rememberInfiniteTransition(label = "feed cover loading").animateFloat(
    initialValue = -0.4f,
    targetValue = 1.4f,
    animationSpec = infiniteRepeatable(tween(1250, easing = LinearEasing)),
    label = "feed cover light sweep",
  )
  Canvas(modifier) {
    val left = size.width * phase
    drawRect(
      Brush.linearGradient(
        colors = listOf(highlight.copy(alpha = 0f), highlight, highlight.copy(alpha = 0f)),
        start = Offset(left - size.width * 0.35f, 0f),
        end = Offset(left + size.width * 0.35f, size.height * 0.18f),
      )
    )
  }
}
