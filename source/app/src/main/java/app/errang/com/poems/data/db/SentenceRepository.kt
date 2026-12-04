package app.errang.com.poems.data.db

import android.content.ContentValues
import android.content.Context
import app.errang.com.poems.data.model.Sentence

/**
 * 句子收藏仓库（jadx: b/b.java，gushiwen_s.db / sentences 表）。
 */
class SentenceRepository(context: Context) {

    private val helper = SentenceDbHelper(context)

    /** 原 b.a(a.g.Sentence)：插入一条句子收藏。 */
    fun insert(sentence: Sentence) {
        val values = ContentValues()
        values.put("name", sentence.nameStr)
        values.put("cont", sentence.nameStr)
        values.put("type_id", sentence.shiID)
        values.put("type_id_str", sentence.shiIDnew)
        values.put("author", sentence.author)
        helper.writableDatabase.insert("sentences", null, values)
    }
}
