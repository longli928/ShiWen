package app.errang.com.poems.poems.model

import java.io.Serializable

/**
 * 诗文作者（蓝本 poems/model/PoemAuthor.java；chaodai/ipStr 原为 Object，服务端可能返回数字或字符串）。
 */
class PoemAuthor : Serializable {
    var id: Int = 0
    var idnew: String? = null
    var nameStr: String? = null
    var cont: String? = null
    var chaodai: Any? = null
    var pic: String? = null
    var likes: Int = 0
    var ipStr: Any? = null
    var creTime: String? = null

    companion object {
        private const val serialVersionUID = 1L
    }
}
