package app.errang.com.poems.data.model

import java.io.Serializable

/**
 * 收藏条目模型（jadx: b/a/a.java，Favorite 表行）。
 * 原混淆 getter/setter（a~e）按列语义命名。
 */
class FavoriteItem : Serializable {

    /** 名称（诗文标题）。 */
    var name: String? = null

    /** 作者。 */
    var author: String? = null

    /** 内容。 */
    var cont: String? = null

    /** 类型（3=本地收藏，AI 收藏同用）。 */
    var type: Int = 0

    /** type_id（原 d 字段，int）。 */
    var typeId: Int = 0

    /** type_id_str（网关 FavoriteEntry 依赖 getIdKey()）。 */
    var typeIdStr: String? = null

    /** 朝代：仅用于云端收藏上报（POST /favorites 的 poemDynasty），不落库。 */
    var dynasty: String? = null

    companion object {
        private const val serialVersionUID = 1L
    }
}
