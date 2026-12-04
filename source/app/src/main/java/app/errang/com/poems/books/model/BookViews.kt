package app.errang.com.poems.books.model

import java.io.Serializable

/**
 * 典籍目录（jadx 蓝本：books/model/BookViews.java）。
 */
class BookViews : Serializable {

    var bookviews: MutableList<BookView>? = null

    companion object {
        private const val serialVersionUID = 1L
    }
}
