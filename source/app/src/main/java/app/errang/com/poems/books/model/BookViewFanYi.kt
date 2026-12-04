package app.errang.com.poems.books.model

import java.io.Serializable

/**
 * 典籍译文 / 赏析（jadx 蓝本：books/model/BookViewFanYi.java）。
 */
class BookViewFanYi : Serializable {

    var id: Int = 0
    var nameStr: String? = null
    var author: String? = null
    var bookvID: Int = 0
    var ok: Int = 0
    var noOk: Int = 0
    var cont: String? = null
    var isPass: Boolean = false
    var ipStr: Any? = null
    var creTime: String? = null
    var cankao: String? = null
    var isYuanchuang: Boolean = false

    companion object {
        private const val serialVersionUID = 1L
    }
}
