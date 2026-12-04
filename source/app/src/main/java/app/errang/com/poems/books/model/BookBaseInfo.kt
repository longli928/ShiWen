package app.errang.com.poems.books.model

import java.io.Serializable

/**
 * 典籍基础信息（jadx 蓝本：books/model/BookBaseInfo.java）。
 *
 * 字段按原 fastjson 属性名保留，便于网关 JSON 直接映射。
 */
class BookBaseInfo : Serializable {

    var id: Int = 0
    var nameStr: String? = null
    var author: String? = null
    var chaodai: String? = null
    var cont: String? = null
    var fenlei: String? = null
    var axing: Int = 0
    var bxing: Int = 0
    var cxing: Int = 0
    var dxing: Int = 0
    var exing: Int = 0
    var ipStr: Any? = null
    var nameStrKey: String? = null
    var pic: String? = null
    var classStr: String? = null
    var type: String? = null
    var creTime: String? = null

    companion object {
        private const val serialVersionUID = 1L
    }
}
