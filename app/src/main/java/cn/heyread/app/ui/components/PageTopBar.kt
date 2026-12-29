package cn.heyread.app.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import cn.heyread.app.ui.motion.LocalMotionEnabled
import cn.heyread.app.ui.motion.MotionTokens
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity

@Composable
fun PageTopBar(
    title: String,
    isRoot: Boolean,
    onBack: () -> Unit,
    scrolled: Boolean = false,
    titleContent: (@Composable () -> Unit)? = null,
    actions: @Composable () -> Unit = {},
) {
    val largeText = LocalDensity.current.fontScale >= 1.4f
    val miuix = cn.heyread.app.ui.theme.LocalMiuix.current
    val collapsible = miuix && isRoot && !largeText
    val titleStyle = when {
        collapsible -> MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.SemiBold)
        largeText -> MaterialTheme.typography.titleMedium
        else -> MaterialTheme.typography.titleLarge
    }
    val titleMotion = if (collapsible) {
        val target = if (scrolled) 1f else 0f
        val progress = if (LocalMotionEnabled.current) {
            androidx.compose.animation.core.animateFloatAsState(
                target, androidx.compose.animation.core.tween(MotionTokens.CHILD_FADE, easing = MotionTokens.STANDARD),
                label = "miuix-title-collapse",
            )
        } else null
        val anchor = if (LocalLayoutDirection.current == LayoutDirection.Rtl) 1f else 0f
        Modifier.graphicsLayer {
            val fraction = progress?.value ?: target
            transformOrigin = TransformOrigin(anchor, .5f)
            scaleX = 1f - .31f * fraction
            scaleY = scaleX
        }
    } else Modifier
    val barHeight = if (largeText) with(LocalDensity.current) {
        titleStyle.lineHeight.toDp() * 2 + 16.dp
    } else if (collapsible) 72.dp else 64.dp
    val divider = MaterialTheme.colorScheme.outlineVariant
    Surface(color = MaterialTheme.colorScheme.background) {
        Row(
            Modifier.fillMaxWidth().height(barHeight).testTag("page-top-bar")
                .drawWithContent {
                    drawContent()
                    if (scrolled && !miuix) drawLine(divider, Offset(0f, size.height - .5f), Offset(size.width, size.height - .5f))
                }
                .padding(start = if (isRoot) 16.dp else 4.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (!isRoot) {
                IconButton(onClick = onBack, modifier = Modifier.size(48.dp).testTag("page-back")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                }
                Spacer(Modifier.width(4.dp))
            }
            Box(
                Modifier.weight(1f).height(if (largeText) barHeight - 16.dp else 48.dp).testTag("page-title-slot"),
                contentAlignment = if (titleContent == null) Alignment.CenterStart else Alignment.Center,
            ) {
                if (titleContent != null) titleContent() else Text(
                    title,
                    style = titleStyle,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = if (largeText) 2 else 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = titleMotion.testTag("page-title"),
                )
            }
            Row(Modifier.height(48.dp), verticalAlignment = Alignment.CenterVertically) { actions() }
        }
    }
}
