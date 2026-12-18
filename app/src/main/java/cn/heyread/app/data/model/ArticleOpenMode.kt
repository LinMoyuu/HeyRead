package cn.heyread.app.data.model

enum class ArticleOpenMode(val key: String, val title: String, val description: String) {
  RIGHT("right", "在右侧上方区域打开卡片", "在列表右侧阅读，点击其他文章时替换当前卡片"),
  PAGE("page", "打开新页面", "在应用内进入文章详情页，返回后继续浏览列表");

  companion object {
    fun fromStoredValue(value: String?): ArticleOpenMode? =
      if (value == "window") PAGE else entries.firstOrNull { it.key == value }

    fun resolve(preference: ArticleOpenMode?, layout: TabletLayout): ArticleOpenMode =
      preference ?: if (layout == TabletLayout.WATERFALL) PAGE else RIGHT
  }
}
