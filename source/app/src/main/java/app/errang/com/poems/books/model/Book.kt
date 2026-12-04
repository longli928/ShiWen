package app.errang.com.poems.books.model

import java.io.Serializable

/**
 * 典籍详情聚合（jadx 蓝本：books/model/Book.java）。
 */
class Book : Serializable {

    var bookBaseInfo: BookBaseInfo? = null
    var bookViews: BookViews? = null
    var bookAuthor: BookAuthor? = null

    companion object {
        private const val serialVersionUID = 1L
    }
}
