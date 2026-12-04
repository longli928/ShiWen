package app.errang.com.poems.data.db

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import app.errang.com.poems.data.model.FavoriteItem

/**
 * 收藏/生字仓库（jadx: b/a.java）。
 * 表 Favorite（诗文收藏）+ Guhanzi（生字收藏）。
 */
class FavoriteRepository(context: Context) {

    private val helper = FavoriteDbHelper(context)

    /** 原 a(a.a)：插入一条诗文收藏。 */
    fun insert(item: FavoriteItem): Boolean = try {
        val values = ContentValues()
        values.put("name", item.name)
        values.put("author", item.author)
        values.put("cont", item.cont)
        values.put("type", item.type)
        values.put("type_id", item.typeId)
        values.put("type_id_str", item.typeIdStr)
        helper.writableDatabase.insert("Favorite", null, values)
        true
    } catch (e: Exception) {
        e.printStackTrace()
        false
    }

    /** 原 a(b)：该生字是否已收藏（字典卡「已收藏」标志）。 */
    fun isFavorited(entry: app.errang.com.poems.data.model.DictEntry): Boolean {
        readableDb().use { db ->
            db.query("Guhanzi", null, "hanzi=?", arrayOf(entry.hanzi), null, null, null).use { c ->
                return c.moveToNext()
            }
        }
    }

    /** 原 b()：全部诗文收藏（新插入在前）。 */
    fun listFavorites(): List<FavoriteItem> {
        val list = ArrayList<FavoriteItem>()
        readableDb().use { db ->
            db.query("Favorite", null, null, null, null, null, "id desc").use { c ->
                while (c.moveToNext()) {
                    list.add(readFavorite(c))
                }
            }
        }
        return list
    }

    /** 云端收藏 tab：Favorite 表中非本地收藏（type=1 云端诗文 / type=2 典籍）。 */
    fun listCloudFavorites(): List<FavoriteItem> {
        val list = ArrayList<FavoriteItem>()
        readableDb().use { db ->
            db.query("Favorite", null, "type<>3", null, null, null, "id desc").use { c ->
                while (c.moveToNext()) {
                    list.add(readFavorite(c))
                }
            }
        }
        return list
    }

    /** 云端收藏 tab「清理全部」：仅清 type=1/2，保留 type=3 本地收藏。 */
    fun clearCloudFavorites() {
        helper.writableDatabase.delete("Favorite", "type<>3", null)
    }

    /** 原 b(a.a)：删除一条诗文收藏。 */
    fun deleteFavorite(item: FavoriteItem): Boolean = try {
        helper.writableDatabase.delete(
            "Favorite",
            "name=? and author=? and type=? and type_id=? and type_id_str=?",
            arrayOf(
                item.name, item.author, item.type.toString(),
                item.typeId.toString(), item.typeIdStr.toString()
            )
        )
        true
    } catch (e: Exception) {
        e.printStackTrace()
        false
    }

    /** 原 b(b)：插入生字收藏，返回是否成功。 */
    fun insertDictChar(entry: app.errang.com.poems.data.model.DictEntry): Boolean {
        return try {
            val values = ContentValues()
            values.put("hanzi", entry.hanzi)
            values.put("yinjie", entry.yinjie)
            values.put("bushou", entry.bushou)
            values.put("bushoubihuashu", entry.bushouStroke)
            values.put("zongbihuashu", entry.totalStroke)
            values.put("bishun", entry.bishun)
            values.put("shiyi", entry.shiyi)
            helper.writableDatabase.insert("Guhanzi", null, values) != -1L
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    /** 原 c()：全部生字收藏（新插入在前）。 */
    fun listDictChars(): List<app.errang.com.poems.data.model.DictEntry> {
        val list = ArrayList<app.errang.com.poems.data.model.DictEntry>()
        readableDb().use { db ->
            db.query("Guhanzi", null, null, null, null, null, "id desc").use { c ->
                while (c.moveToNext()) {
                    val entry = app.errang.com.poems.data.model.DictEntry()
                    entry.id = c.getInt(c.getColumnIndex("id"))
                    entry.hanzi = c.getString(c.getColumnIndex("hanzi"))
                    entry.yinjie = c.getString(c.getColumnIndex("yinjie"))
                    entry.bushou = c.getString(c.getColumnIndex("bushou"))
                    entry.bushouStroke = c.getInt(c.getColumnIndex("bushoubihuashu"))
                    entry.totalStroke = c.getInt(c.getColumnIndex("zongbihuashu"))
                    entry.bishun = c.getString(c.getColumnIndex("bishun"))
                    entry.shiyi = c.getString(c.getColumnIndex("shiyi"))
                    list.add(entry)
                }
            }
        }
        return list
    }

    /** 原 c(a.a)：该诗文收藏是否已存在。 */
    fun isFavoriteExists(item: FavoriteItem): Boolean {
        readableDb().use { db ->
            db.query(
                "Favorite", arrayOf("name"),
                "name=? and author=? and type=? and type_id=? and type_id_str=?",
                arrayOf(
                    item.name ?: "", item.author ?: "", item.type.toString(),
                    item.typeId.toString(), item.typeIdStr ?: ""
                ),
                null, null, null
            ).use { c ->
                return c.moveToNext()
            }
        }
    }

    /** 原 c(b)：删除生字收藏，返回是否成功。 */
    fun deleteDictChar(entry: app.errang.com.poems.data.model.DictEntry): Boolean {
        return try {
            helper.writableDatabase.delete("Guhanzi", "hanzi=?", arrayOf(entry.hanzi))
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    /** 原 d()：清空生字收藏。 */
    fun clearDictChars() {
        helper.writableDatabase.delete("Guhanzi", null, null)
    }

    private fun readableDb() = helper.readableDatabase

    private fun readFavorite(c: Cursor): FavoriteItem {
        val item = FavoriteItem()
        item.name = c.getString(c.getColumnIndex("name"))
        item.author = c.getString(c.getColumnIndex("author"))
        item.cont = c.getString(c.getColumnIndex("cont"))
        item.type = c.getInt(c.getColumnIndex("type"))
        item.typeId = c.getInt(c.getColumnIndex("type_id"))
        item.typeIdStr = c.getString(c.getColumnIndex("type_id_str"))
        return item
    }
}
