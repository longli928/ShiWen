package app.errang.com.poems.books.model

import java.io.Serializable

/**
 * 典籍章节详情（jadx 蓝本：books/model/BookViewDetail.java）。
 */
class BookViewDetail : Serializable {

    var bookView: BookView? = null
    var fanYi: MutableList<BookViewFanYi>? = null
    var shangxi: MutableList<BookViewFanYi>? = null
    var prevId: Int = 0
    var nextId: Int = 0
    var fanYiDetail: BookViewFanYi? = null
    var shangXiDetail: BookViewFanYi? = null
    var pageTextList: MutableList<String>? = null
    var isMutiPage: Boolean = false
    var isFanYiLoaded: Boolean = false
    var isShangXiLoaded: Boolean = false

    companion object {
        private const val serialVersionUID = 1L
    }
}
