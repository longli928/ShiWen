package app.errang.com.poems.data.db

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/**
 * 本地收藏库 p.db 的 SQLiteOpenHelper（jadx: a/c.java）。
 *
 * 【原位升级关键】建表语句一字不改——覆盖安装后既有 Favorite/Guhanzi 数据必须原样可见（M10 专项回归）。
 * version 3：仅把旧版 type=1 的裸新站 id 归一为 cp:<id>，与云端 poemId 对齐，不动表结构与既有数据。
 */
class FavoriteDbHelper(context: Context) :
    SQLiteOpenHelper(context, "p.db", null, 3) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(CREATE_FAVORITE)
        db.execSQL(CREATE_GUHANZI)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 3) {
            db.execSQL(
                "update Favorite set type_id_str='cp:'||type_id_str where type=1 " +
                    "and type_id_str is not null and type_id_str<>'' " +
                    "and type_id_str not like 'cp:%' and type_id_str not like 'ai:%'"
            )
        }
    }

    companion object {
        /** 原 a 字段：诗句收藏表。 */
        const val CREATE_FAVORITE =
            "create table Favorite(id integer primary key autoincrement,name text,author text," +
                "type integer,type_id integer,type_id_str text,cont text)"

        /** 原 b 字段：生字收藏表。 */
        const val CREATE_GUHANZI =
            "create table Guhanzi(id integer primary key autoincrement,hanzi text,yinjie text," +
                "shiyi text,bushou text,bushoubihuashu integer,zongbihuashu integer,bishun text)"
    }
}
