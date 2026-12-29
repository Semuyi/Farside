package hook.HyperBackscreen.ui.search

import java.util.Locale

/** 一条可搜索的设置：显示的标题、副标题，以及所在页面的路径文字（「背屏内容 › 歌词显示」）。 */
internal data class SearchDocument<T>(
    val key: T,
    val title: String,
    val summary: String?,
    val path: List<String>,
    val aliases: List<String> = emptyList(),
)

/**
 * 设置搜索的匹配与排序，纯计算。
 *
 * 每个关键词都要出现在标题、副标题、路径或别名中，忽略大小写。
 * 标题包含全部关键词时优先，其中以第一个词开头的排在最前，同一档按原索引顺序。
 */
internal object SettingsSearchMatcher {
    fun <T> search(documents: List<SearchDocument<T>>, query: String): List<SearchDocument<T>> {
        val words = query.trim().lowercase(Locale.ROOT).split(WHITESPACE).filter { it.isNotEmpty() }
        if (words.isEmpty()) return emptyList()
        return documents.withIndex()
            .mapNotNull { (index, document) -> rank(document, words)?.let { Triple(it, index, document) } }
            .sortedWith(compareBy({ it.first }, { it.second }))
            .map { it.third }
    }

    /** 不匹配返回 null；数字越小越靠前。 */
    private fun rank(document: SearchDocument<*>, words: List<String>): Int? {
        val title = document.title.lowercase(Locale.ROOT)
        val rest = (listOfNotNull(document.summary) + document.path + document.aliases)
            .joinToString("\n").lowercase(Locale.ROOT)
        if (!words.all { title.contains(it) || rest.contains(it) }) return null
        return when {
            title.startsWith(words.first()) && words.all { title.contains(it) } -> 0
            words.all { title.contains(it) } -> 1
            else -> 2
        }
    }

    private val WHITESPACE = Regex("\\s+")
}
