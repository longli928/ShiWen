package app.errang.com.poems.data.db

import android.content.Context
import android.database.Cursor
import android.database.SQLException
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteException
import app.errang.com.poems.data.model.DictEntry
import app.zengpu.com.utilskit.utils.AppLog
import app.zengpu.com.utilskit.utils.StringUtils
import java.io.File
import java.io.FileOutputStream
import java.io.IOException

/**
 * assets 数据库搬运与查询（jadx: a/b.java）。
 *
 * 库放在 `filesDir/databases/`（与原版一致），ghydict.db 表名 `GuHanZi`、
 * 笔画列 `bushoubihuashu/zongbihuashu` 均按原库结构访问。
 */
class AssetsDatabaseHelper(private val context: Context, private val dbName: String) {

    private var database: SQLiteDatabase? = null

    /** 原 c()：库文件是否已存在且可打开。 */
    private fun exists(): Boolean {
        var db: SQLiteDatabase? = null
        try {
            db = SQLiteDatabase.openDatabase(dataDir() + dbName, null, SQLiteDatabase.OPEN_READONLY)
        } catch (ignored: SQLiteException) {
        }
        db?.close()
        return db != null
    }

    /** 原 e()：数据库目录（filesDir/databases/）。 */
    private fun dataDir(): String {
        val dir = context.filesDir.absolutePath + "/databases/"
        AppLog.d("AssetsDataBaseHelper", "database dir: $dir")
        val file = File(dir)
        if (!file.exists()) file.mkdir()
        return dir
    }

    /** 原 d()：assets -> 私有目录拷贝。 */
    @Throws(IOException::class)
    private fun copyFromAssets() {
        val input = context.assets.open(dbName)
        val output = FileOutputStream(dataDir() + dbName)
        val buffer = ByteArray(1024)
        while (true) {
            val len = input.read(buffer)
            if (len <= 0) {
                output.flush()
                output.close()
                input.close()
                return
            }
            output.write(buffer, 0, len)
        }
    }

    /** 原 a()：确保库就位（不存在则拷入）。 */
    @Throws(IOException::class)
    fun prepare() {
        if (exists()) return
        // 与原版一致：先触发一次 readable database 以创建目录
        try {
            SQLiteDatabase.openOrCreateDatabase(dataDir() + dbName, null).close()
        } catch (ignored: Exception) {
        }
        copyFromAssets()
    }

    /** 原 b()：打开库（只读，flags=1）。 */
    @Throws(SQLException::class)
    fun open() {
        database = SQLiteDatabase.openDatabase(dataDir() + dbName, null, SQLiteDatabase.OPEN_READONLY)
    }

    /** 原 a()（SQLiteOpenHelper#close）。 */
    fun close() {
        database?.close()
    }

    /** 原 a(int,String)：pon.db 子表按 id 查 shiIDnew（onePoem 上限 11400，其余 600）。 */
    fun findShiIdNewById(id: Int, table: String): String? {
        if (dbName != "pon.db") return null
        val max = if ("onePoem" == table) 11400 else 600
        if (id > max || id < 2) return null
        val c: Cursor = database?.query(
            table, arrayOf("id", "id_ori", "shiIDnew"), "id = ?", arrayOf(id.toString()),
            null, null, null
        ) ?: return null
        c.use {
            while (it.moveToNext()) {
                return it.getString(it.getColumnIndex("shiIDnew"))
            }
        }
        return null
    }

    /** 原 a(String,String)：字典检索（拼音精确 / 汉字逐字）。 */
    fun queryDict(text: String, mode: String): List<DictEntry> {
        val list = ArrayList<DictEntry>()
        if (dbName != "ghydict.db" || StringUtils.isEmpty(text)) return list
        val columns = arrayOf("ID", "hanzi", "yinjie", "bushou", "bushoubihuashu", "zongbihuashu", "bishun", "shiyi")
        if (mode == "拼音") {
            val c = database?.query("GuHanZi", columns, "yinjie = ?", arrayOf(text), null, null, null)
            c?.use {
                while (it.moveToNext()) list.add(readDictEntry(it))
            }
        }
        if (mode == "汉字") {
            for (i in text.indices) {
                val ch = text[i].toString()
                if (ch.isEmpty()) continue
                val c = database?.query("GuHanZi", columns, "hanzi = ?", arrayOf(ch), null, null, null)
                c?.use {
                    while (it.moveToNext()) list.add(readDictEntry(it))
                }
            }
        }
        return list
    }

    /** 原 a(String)：逐字取释义（供选词「翻译」弹窗）。 */
    fun queryDictMeanings(text: String): Map<String, String>? {
        if (dbName != "ghydict.db" || StringUtils.isEmpty(text)) return null
        val map = HashMap<String, String>()
        for (i in text.indices) {
            val ch = text[i].toString()
            if (ch.isEmpty()) continue
            val c = database?.query(
                "GuHanZi", arrayOf("hanzi", "shiyi"), "hanzi = ?", arrayOf(ch), null, null, null
            )
            c?.use {
                while (it.moveToNext()) {
                    map[it.getString(it.getColumnIndex("hanzi"))] =
                        it.getString(it.getColumnIndex("shiyi"))
                }
            }
        }
        return map
    }

    private fun readDictEntry(c: Cursor): DictEntry {
        val entry = DictEntry()
        entry.hanzi = c.getString(c.getColumnIndex("hanzi"))
        entry.shiyi = c.getString(c.getColumnIndex("shiyi"))
        entry.id = c.getInt(c.getColumnIndex("ID"))
        entry.yinjie = c.getString(c.getColumnIndex("yinjie"))
        entry.bushou = c.getString(c.getColumnIndex("bushou"))
        entry.bushouStroke = c.getInt(c.getColumnIndex("bushoubihuashu"))
        entry.totalStroke = c.getInt(c.getColumnIndex("zongbihuashu"))
        entry.bishun = c.getString(c.getColumnIndex("bishun"))
        entry.favorited = FavoriteRepository(context).isFavorited(entry)
        return entry
    }
}
