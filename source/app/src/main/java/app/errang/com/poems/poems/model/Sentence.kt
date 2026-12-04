package app.errang.com.poems.poems.model

import java.io.Serializable

/**
 * 章句条目（jadx 蓝本：app/errang/com/poems/poems/model/Sentence.java）。
 *
 * 字段与原类一一对应，序列化键顺序保持不变。
 */
class Sentence : Serializable {
    var id: Int = 0
    var idnew: String? = null
    var nameStr: String? = null
    var classStr: String? = null
    var type: String? = null
    var shiID: Int = 0
    var shiIDnew: String? = null
    var exing: Int = 0
    var author: String? = null
    var shiName: String? = null
    var ipStr: Any? = null

    companion object {
        private const val serialVersionUID = 1L
    }
}
