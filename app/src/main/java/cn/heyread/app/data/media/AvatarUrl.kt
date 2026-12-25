package cn.heyread.app.data.media

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

internal fun normalizedAvatarUrl(raw: String?): String? {
    val value = raw?.trim()?.takeIf {
        it.isNotEmpty() &&
            it.length <= 2048 &&
            it.none { char -> char.isWhitespace() || char.code < 0x20 || char.code in 0x7f..0x9f }
    } ?: return null
    val candidate = if (value.startsWith("//")) "https:$value" else value
    if (!candidate.startsWith("https://", ignoreCase = true)) return null
    val url = candidate.toHttpUrlOrNull()?.takeIf { it.isHttps } ?: return null
    if ('@' in candidate.substringAfter("://", "").takeWhile { it !in "/?#" }) return null
    if (url.username.isNotEmpty() || url.password.isNotEmpty() || '\\' in candidate) return null
    return candidate
}
