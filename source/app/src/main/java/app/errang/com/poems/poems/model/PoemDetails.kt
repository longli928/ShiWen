package app.errang.com.poems.poems.model

import java.io.Serializable

/**
 * 诗文正文详情（蓝本 poems/model/PoemDetails.java）。
 */
class PoemDetails : Serializable {
    var id: Int = 0
    var idnew: String? = null
    var nameStr: String? = null
    var author: String? = null
    var chaodai: String? = null
    var cont: String? = null
    var axing: Int = 0
    var bxing: Int = 0
    var cxing: Int = 0
    var dxing: Int = 0
    var exing: Int = 0
    var type: String? = null
    var tag: String? = null
    var langsongAuthor: String? = null
    var langsongAuthorPY: String? = null

    companion object {
        private const val serialVersionUID = 1L
    }
}
