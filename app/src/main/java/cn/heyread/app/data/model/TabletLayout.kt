package cn.heyread.app.data.model

enum class TabletLayout(val storedValue: String, val title: String, val description: String) {
    WATERFALL("waterfall", "瀑布流", "多列浏览文章"),
    STRETCH("stretch", "直接拉伸", "单列浏览文章");

    companion object {
        fun fromStoredValue(value: String?): TabletLayout =
            entries.firstOrNull { it.storedValue == value } ?: WATERFALL
    }
}
