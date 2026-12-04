package app.errang.com.poems.books.model

import org.json.JSONArray
import org.json.JSONObject

/**
 * 典籍 JSON 解析（对应原 fastjson 反射反序列化）。
 *
 * 网关 [app.errang.com.poems.gateway.LegacyAdapter] 返回的字段名与旧接口一致，
 * 这里显式取值，避免再依赖反射。
 */
object BookParser {

    /** 原 a(String) 的典籍详情解析。 */
    fun parseBook(json: JSONObject): Book {
        val book = Book()
        var preface: BookView? = null

        json.optJSONObject("tb_book")?.let { obj ->
            val base = parseBaseInfo(obj)
            book.bookBaseInfo = base
            preface = BookView().apply {
                cont = base.cont
                id = -1
                nameStr = "前言"
            }
        }

        json.optJSONObject("tb_bookviews")?.optJSONArray("bookviews")?.let { array ->
            val list = ArrayList<BookView>()
            preface?.let { if (!it.cont.isNullOrEmpty()) list.add(it) }
            for (i in 0 until array.length()) {
                array.optJSONObject(i)?.let { list.add(parseView(it)) }
            }
            book.bookViews = BookViews().apply { bookviews = list }
        }

        json.optJSONObject("tb_author")?.let { book.bookAuthor = parseAuthor(it) }
        return book
    }

    /** 原 a(String) 的章节详情解析。 */
    fun parseChapter(json: JSONObject): BookViewDetail {
        val detail = BookViewDetail()
        detail.fanYi = ArrayList()
        detail.shangxi = ArrayList()

        json.optJSONObject("tb_bookview")?.let { detail.bookView = parseView(it) }

        json.optJSONObject("tb_fanyis")?.optJSONArray("bvfanyis")?.let { array ->
            val list = parseFanYiList(array)
            detail.fanYi = list
            if (list.isNotEmpty()) detail.fanYiDetail = pickDetail(list)
        }

        json.optJSONObject("tb_shangxis")?.optJSONArray("bvshangxis")?.let { array ->
            val list = parseFanYiList(array)
            detail.shangxi = list
            if (list.isNotEmpty()) detail.shangXiDetail = pickDetail(list)
        }
        return detail
    }

    /** 原译文/赏析默认项选择：优先 nameStr 含「译文」且正文非空，否则取第一条。 */
    private fun pickDetail(list: List<BookViewFanYi>): BookViewFanYi {
        var picked = BookViewFanYi()
        for (item in list) {
            if (item.nameStr?.contains("译文") == true) picked = item
        }
        if (picked.cont.isNullOrEmpty()) picked = list[0]
        return picked
    }

    fun parseBaseInfo(obj: JSONObject): BookBaseInfo = BookBaseInfo().apply {
        id = obj.optInt("id")
        nameStr = obj.optString("nameStr")
        author = obj.optString("author")
        chaodai = obj.optString("chaodai")
        cont = obj.optString("cont")
        fenlei = obj.optString("fenlei")
        axing = obj.optInt("axing")
        bxing = obj.optInt("bxing")
        cxing = obj.optInt("cxing")
        dxing = obj.optInt("dxing")
        exing = obj.optInt("exing")
        nameStrKey = obj.optString("nameStrKey")
        pic = obj.optString("pic")
        classStr = obj.optString("classStr")
        type = obj.optString("type")
        creTime = obj.optString("creTime")
    }

    fun parseView(obj: JSONObject): BookView = BookView().apply {
        id = obj.optInt("id")
        num = obj.optInt("num")
        nameStr = obj.optString("nameStr")
        author = obj.optString("author")
        cont = obj.optString("cont")
        bookName = obj.optString("bookName")
        fenlei = obj.optString("fenlei")
        yiyi = obj.optBoolean("yiyi")
        creTime = obj.optString("creTime")
        bookID = obj.optInt("bookID")
        isSelected = obj.optBoolean("selected")
    }

    private fun parseFanYiList(array: JSONArray): MutableList<BookViewFanYi> {
        val list = ArrayList<BookViewFanYi>()
        for (i in 0 until array.length()) {
            array.optJSONObject(i)?.let { obj ->
                list.add(BookViewFanYi().apply {
                    id = obj.optInt("id")
                    nameStr = obj.optString("nameStr")
                    author = obj.optString("author")
                    bookvID = obj.optInt("bookvID")
                    ok = obj.optInt("ok")
                    noOk = obj.optInt("noOk")
                    cont = obj.optString("cont")
                    isPass = obj.optBoolean("isPass")
                    creTime = obj.optString("creTime")
                    cankao = obj.optString("cankao")
                    isYuanchuang = obj.optBoolean("isYuanchuang")
                })
            }
        }
        return list
    }

    private fun parseAuthor(obj: JSONObject): BookAuthor = BookAuthor().apply {
        id = obj.optInt("id")
        nameStr = obj.optString("nameStr")
        cont = obj.optString("cont")
        chaodai = obj.optString("chaodai")
        pic = obj.optString("pic")
        likes = obj.optInt("likes")
        creTime = obj.optString("creTime")
    }
}
