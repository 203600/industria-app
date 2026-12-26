package be.industriaapp.data

import java.text.Normalizer

/** Something that the search can find. [words] are looked through but not shown. */
class Findable(val title: String, val detail: String, val words: String = "", val open: () -> Unit)

object Search {
    private val marks = Regex("\\p{Mn}+")

    fun plain(text: String) = Normalizer.normalize(text, Normalizer.Form.NFD).replace(marks, "").lowercase()

    /** Everything that has all words of [query], with titles that start with it first. */
    fun find(query: String, all: List<Findable>, most: Int = 40): List<Findable> {
        val asked = plain(query).trim()
        val words = asked.split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (words.isEmpty()) return emptyList()
        return all.mapNotNull { item ->
            val title = plain(item.title)
            val text = plain("${item.title} ${item.detail} ${item.words}")
            val rank = when {
                words.any { it !in text } -> return@mapNotNull null
                title.startsWith(asked) -> 0
                words.all { it in title } -> 1
                else -> 2
            }
            rank to item
        }.sortedBy { it.first }.map { it.second }.take(most)
    }
}
