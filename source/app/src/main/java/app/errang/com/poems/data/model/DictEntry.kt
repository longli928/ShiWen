package app.errang.com.poems.data.model

import java.io.Serializable

/**
 * 字典条目模型（jadx: b/a/b.java，ghydict 查询结果）。
 * 原混淆 setter（a~e String / a~c int / a boolean）按列语义命名。
 */
class DictEntry : Serializable {

    var id: Int = 0
    var hanzi: String? = null
    var yinjie: String? = null
    var bushou: String? = null
    var bushouStroke: Int = 0
    var totalStroke: Int = 0
    var bishun: String? = null
    var shiyi: String? = null
    var explain: String? = null
    var favorited: Boolean = false

    override fun toString(): String =
        "ID: " + id +
            " hanzi: " + hanzi +
            " yinjie: " + yinjie +
            " bushou: " + bushou +
            " bushouStroke: " + bushouStroke +
            " totalStroke: " + totalStroke +
            " bishun: " + bishun +
            " shiyi: " + shiyi +
            " explain: " + explain

    companion object {
        private const val serialVersionUID = 1L
    }
}
