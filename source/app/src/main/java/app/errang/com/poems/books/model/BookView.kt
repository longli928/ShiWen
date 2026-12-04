package app.errang.com.poems.books.model

import java.io.Serializable

/**
 * 典籍章节（jadx 蓝本：books/model/BookView.java）。
 */
class BookView : Serializable {

    var id: Int = 0
    var num: Int = 0
    var nameStr: String? = null
    var author: String? = null
    var cont: String? = null
    var bookName: String? = null
    var fenlei: String? = null
    var yiyi: Boolean = false
    var creTime: String? = null
    var bookID: Int = 0
    var isSelected: Boolean = false

    companion object {
        private const val serialVersionUID = 1L
    }
}
