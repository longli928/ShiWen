package app.errang.com.poems.data.db

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/**
 * 句子收藏库 gushiwen_s.db 的 SQLiteOpenHelper（jadx: a/g.java）。
 */
class SentenceDbHelper(context: Context) :
    SQLiteOpenHelper(context, "gushiwen_s.db", null, 1) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS sentences (_id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT, cont TEXT, type_id INTEGER, type_id_str TEXT, author TEXT)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {}
}
