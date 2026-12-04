package app.errang.com.poems.poems.model

import java.io.Serializable

/**
 * 诗文条目（与蓝本 poems/model/Poem.java 字段一一对应，序列化键顺序保持）。
 */
class Poem : Serializable {
    var id: Int = 0
    var idnew: String? = null
    var nameStr: String? = null
    var author: String? = null
    var chaodai: String? = null
    var cont: String? = null
    var type: String? = null
    var axing: Int = 0
    var bxing: Int = 0
    var cxing: Int = 0
    var dxing: Int = 0
    var exing: Int = 0
    var tag: String? = null
    var langsongAuthor: String? = null
    var langsongAuthorPY: String? = null
    var headerUrl: String? = null
    var searchType: String? = null
    var poemDetails: PoemDetails? = null
    var poemFanYiList: MutableList<PoemFanYi>? = null
    var poemShangxiList: MutableList<PoemShangxi>? = null
    var poemAuthor: PoemAuthor? = null

    companion object {
        private const val serialVersionUID = 1L
    }
}
