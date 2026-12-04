package app.errang.com.poems.data.model

import java.io.Serializable

/**
 * 句子模型（jadx: poems/model/Sentence.java，字段名未混淆直译）。
 */
class Sentence : Serializable {

    var id: Int = 0
    var idnew: String? = null
    var nameStr: String? = null
    var classStr: String? = null
    var type: String? = null
    var shiID: Int = 0
    var shiIDnew: String? = null
    var author: String? = null
    var shiName: String? = null
    var exing: Int = 0
    var ipStr: Any? = null

    companion object {
        private const val serialVersionUID = 1L
    }
}
