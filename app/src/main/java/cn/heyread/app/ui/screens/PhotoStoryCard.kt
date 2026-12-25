package cn.heyread.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.heyread.app.data.model.Story
import cn.heyread.app.ui.components.StoryAuthorAvatar
import cn.heyread.app.ui.motion.PressScaleColumn

internal fun photoAspectRatio(width: Float, height: Float): Float =
  if (width > 0 && height > 0 && width.isFinite() && height.isFinite())
    (width / height).coerceIn(0.75f, 16f / 9f)
  else 1f

@Composable
internal fun PhotoStoryCard(
  story: Story,
  noImages: Boolean,
  onOpen: (Story) -> Unit,
  onBlock: (() -> Unit)?,
  selected: Boolean = false,
) {
  val title = story.title.ifBlank { story.excerpt }
  val author = story.authorProfile?.name.orEmpty().ifBlank { story.author }
  val hasCover = !noImages && !story.image.isNullOrBlank()
  val colors = MaterialTheme.colorScheme
  PressScaleColumn(
    modifier = Modifier.fillMaxWidth().testTag("home-card-photo-${story.id}"),
    onClick = { onOpen(story) },
    onLongClick = onBlock,
  ) {
    if (hasCover) {
      Box(Modifier.fillMaxWidth()) {
        Cover(story, false, Modifier.fillMaxWidth().testTag("home-cover-${story.id}"), naturalAspect = true)
        if (story.feedVideo != null) {
          Icon(
            Icons.Filled.PlayArrow, "视频",
            Modifier.align(Alignment.TopEnd).padding(10.dp).size(22.dp)
              .background(Color.Black.copy(alpha = 0.48f), CircleShape).padding(3.dp),
            tint = Color.White,
          )
        }
      }
      Text(
        title, Modifier.padding(start = 6.dp, end = 6.dp, top = 9.dp),
        style = MaterialTheme.typography.titleSmall,
        fontWeight = if (selected) FontWeight.Bold else null,
        color = if (selected) colors.primary else colors.onSurface,
        maxLines = 2, overflow = TextOverflow.Ellipsis,
      )
    } else {
      val (background, foreground) = when (Math.floorMod(story.id.hashCode(), 5)) {
        0 -> Color(0xFFCFF6F2) to Color(0xFF224A48)
        1 -> Color(0xFFDAFBD1) to Color(0xFF314C32)
        2 -> Color(0xFFFFE4ED) to Color(0xFF593842)
        3 -> Color(0xFFFFEECF) to Color(0xFF534127)
        else -> Color(0xFFEAE5FF) to Color(0xFF41395B)
      }
      val dark = colors.surface.luminance() < 0.35f
      Box(
        Modifier.fillMaxWidth().aspectRatio(if (title.length > 22) 0.75f else 1f)
          .background(if (dark) foreground else background, RoundedCornerShape(14.dp))
          .padding(20.dp),
      ) {
        val ink = if (dark) background else foreground
        Text("“", color = ink.copy(alpha = 0.26f), fontSize = 46.sp, lineHeight = 48.sp)
        Text(
          title, Modifier.align(Alignment.CenterStart).padding(vertical = 26.dp),
          color = if (selected) colors.primary else ink, fontSize = 20.sp, lineHeight = 29.sp, fontWeight = FontWeight.Bold,
          maxLines = 6, overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.align(Alignment.BottomEnd).size(16.dp, 3.dp).background(ink.copy(alpha = 0.3f)))
      }
    }
    Row(
      Modifier.fillMaxWidth().padding(horizontal = 6.dp).padding(top = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      StoryAuthorAvatar(story, author, noImages)
      Text(author, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall,
        color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
      Text(story.date, Modifier.widthIn(max = 92.dp), style = MaterialTheme.typography.bodySmall,
        color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
  }
}
