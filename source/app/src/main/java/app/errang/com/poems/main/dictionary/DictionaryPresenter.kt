package app.errang.com.poems.main.dictionary

import android.content.Context
import android.os.Handler
import android.os.Looper
import app.errang.com.poems.data.db.AssetsDatabaseHelper
import app.errang.com.poems.data.db.FavoriteRepository
import app.errang.com.poems.data.model.DictEntry
import app.zengpu.com.utilskit.widget.LoadingUtils

/**
 * 古汉语字典 Presenter（jadx 蓝本：main/e/b/a.java）。
 */
class DictionaryPresenter(private val view: View) {

    /** 原 main/e/c/a.java：字典页回调。 */
    interface View {
        /** 原 a(List)：检索结果。 */
        fun onEntries(list: List<DictEntry>)

        /** 原 a(boolean,boolean)：收藏结果（true=收藏, false=取消）。 */
        fun onFavoriteChanged(add: Boolean, success: Boolean)
    }

    /** 原 a(Context,b,String,String)：词典检索。 */
    fun search(context: Context, database: AssetsDatabaseHelper?, text: String, mode: String) {
        LoadingUtils.show(context)
        val list = if (database == null) ArrayList() else database.queryDict(text, mode)
        post { view.onEntries(list) }
    }

    /** 原 a(Context,b)：收藏生字。 */
    fun add(context: Context, entry: DictEntry) {
        LoadingUtils.show(context)
        val success = FavoriteRepository(context).insertDictChar(entry)
        post { view.onFavoriteChanged(true, success) }
    }

    /** 原 b(Context,b)：取消收藏生字。 */
    fun remove(context: Context, entry: DictEntry) {
        LoadingUtils.show(context)
        val success = FavoriteRepository(context).deleteDictChar(entry)
        post { view.onFavoriteChanged(false, success) }
    }

    private fun post(block: () -> Unit) {
        Handler(Looper.getMainLooper()).post(block)
    }
}
