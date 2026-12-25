package cn.heyread.app.data.remote

import cn.heyread.app.data.model.StoryCoverSize
import org.json.JSONObject

internal data class FeedCover(val url: String, val size: StoryCoverSize?)

internal fun parseFeedCover(post: JSONObject): FeedCover? {
  val cover = post.opt("cover")
  val images = post.optJSONArray("imgs")
  val firstImage = images?.opt(0)
  val coverUrl = imageUrl(cover)
  val url = coverUrl ?: imageUrl(firstImage) ?: return null
  val explicitSize = if (coverUrl != null) {
    (cover as? JSONObject)?.imageSize()
      ?: dimensions(post.optInt("cover_width"), post.optInt("cover_height"))
  } else null
  val matchingImageSize = (0 until (images?.length() ?: 0)).firstNotNullOfOrNull { index ->
    images?.optJSONObject(index)?.takeIf { imageUrl(it) == url }?.imageSize()
  }
  return FeedCover(url, explicitSize ?: matchingImageSize)
}

private fun imageUrl(value: Any?): String? = when (value) {
  is String -> value.nonBlankUrl()
  is JSONObject ->
    sequenceOf("url", "origin_url", "src").mapNotNull { key ->
      (value.opt(key) as? String)?.nonBlankUrl()
    }.firstOrNull()
  else -> null
}

private fun String.nonBlankUrl(): String? = trim().takeIf { it.isNotEmpty() }

private fun JSONObject.imageSize(): StoryCoverSize? =
  dimensions(optInt("width", optInt("w")), optInt("height", optInt("h")))

private fun dimensions(width: Int, height: Int): StoryCoverSize? =
  if (width > 0 && height > 0) StoryCoverSize(width, height) else null
