package app.errang.com.poems.books.model

import java.io.Serializable

/**
 * 典籍作者（jadx 蓝本：books/model/BookAuthor.java）。
 */
class BookAuthor : Serializable {

    var id: Int = 0
    var nameStr: String? = null
    var cont: String? = null
    var chaodai: String? = null
    var pic: String? = null
    var likes: Int = 0
    var ipStr: Any? = null
    var creTime: String? = null

    companion object {
        private const val serialVersionUID = 1L
    }
}
