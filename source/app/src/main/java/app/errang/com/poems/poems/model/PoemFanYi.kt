package app.errang.com.poems.poems.model

import java.io.Serializable

/**
 * 诗文翻译（蓝本 poems/model/PoemFanYi.java）。
 */
class PoemFanYi : Serializable {
    var id: Int = 0
    var nameStr: String? = null
    var author: String? = null
    var shiID: Int = 0
    var ok: Int = 0
    var noOk: Int = 0
    var cont: String? = null
    var cankao: String? = null
    var isYuanchuang: Boolean = false
    var isLoaded: Boolean = false

    companion object {
        private const val serialVersionUID = 1L
    }
}
