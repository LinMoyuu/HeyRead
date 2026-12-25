package cn.heyread.app.data.model

enum class ArticleOpenMode(val key: String, val title: String, val description: String) {
  RIGHT("right", "在右侧打开卡片", "在右栏打开文章或从文章进入的用户主页"),
  PAGE("page", "打开新页面", "在应用内打开独立的文章或用户主页");

  companion object {
    fun fromStoredValue(value: String?): ArticleOpenMode? =
      if (value == "window") PAGE else entries.firstOrNull { it.key == value }

    fun resolve(preference: ArticleOpenMode?, layout: TabletLayout): ArticleOpenMode =
      preference ?: if (layout == TabletLayout.WATERFALL) PAGE else RIGHT
  }
}
