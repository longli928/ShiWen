package app.errang.com.poems.main.search

import app.errang.com.poems.app.list.TransitionElement
import app.errang.com.poems.books.model.BookBaseInfo
import app.errang.com.poems.books.model.BookView
import app.errang.com.poems.poems.model.Poem

/**
 * 搜索结果条目（jadx 蓝本：main/d/a.java）。
 *
 * type：1=诗文、2=典籍、3=典籍章节。
 */
class SearchItem(
    type: Int,
    val poem: Poem? = null,
    val bookBaseInfo: BookBaseInfo? = null,
    val bookView: BookView? = null
) : TransitionElement() {

    init {
        this.type = type
    }
}
