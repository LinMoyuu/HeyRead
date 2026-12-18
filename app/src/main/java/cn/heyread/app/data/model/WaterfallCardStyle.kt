package cn.heyread.app.data.model

enum class WaterfallCardStyle(val storedValue: String, val title: String, val description: String) {
  CLASSIC("classic", "经典卡片", "沿用首页的 A/B/C 卡片布局"),
  PHOTO("photo", "图文卡片", "大图在上，标题和作者信息在下");

  companion object {
    fun fromStoredValue(value: String?): WaterfallCardStyle =
      entries.firstOrNull { it.storedValue == value } ?: CLASSIC
  }
}
