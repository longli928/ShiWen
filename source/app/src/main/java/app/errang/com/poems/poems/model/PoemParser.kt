package app.errang.com.poems.poems.model

import org.json.JSONArray
import org.json.JSONObject

/**
 * 网关详情 JSON -> 模型（对应旧实现 fastjson 的 parseObject/parseArray）。
 *
 * JSON 形状由 [app.errang.com.poems.gateway.LegacyAdapter.detailPayload] 保证：
 * tb_gushiwen / tb_fanyis.fanyis / tb_shangxis.shangxis / tb_author。
 */
object PoemParser {

    @JvmStatic
    fun parseDetail(json: JSONObject): Poem? {
        if (!json.has("tb_gushiwen")) return null
        val poemDetails = parseDetails(json.optJSONObject("tb_gushiwen")) ?: return null
        val poem = Poem()
        poem.poemDetails = poemDetails
        poem.poemFanYiList = parseFanYiList(json.optJSONObject("tb_fanyis")?.optJSONArray("fanyis"))
        poem.poemShangxiList = parseShangxiList(json.optJSONObject("tb_shangxis")?.optJSONArray("shangxis"))
        poem.poemAuthor = parseAuthor(json.optJSONObject("tb_author"))
        return poem
    }

    /** 列表行 -> 模型（tb_gushiwen 同源字段）。 */
    @JvmStatic
    fun parsePoem(json: JSONObject): Poem {
        val poem = Poem()
        poem.id = json.optInt("id")
        poem.idnew = str(json, "idnew")
        poem.nameStr = str(json, "nameStr")
        poem.author = str(json, "author")
        poem.chaodai = str(json, "chaodai")
        poem.cont = str(json, "cont")
        poem.type = str(json, "type")
        poem.tag = str(json, "tag")
        return poem
    }

    /** 章句列表行 -> 模型（mingjus 同源字段）。 */
    @JvmStatic
    fun parseSentence(json: JSONObject): Sentence {
        val sentence = Sentence()
        sentence.id = json.optInt("id")
        sentence.idnew = str(json, "idnew")
        sentence.nameStr = str(json, "nameStr")
        sentence.classStr = str(json, "classStr")
        sentence.type = str(json, "type")
        sentence.shiID = json.optInt("shiID")
        sentence.shiIDnew = str(json, "shiIDnew")
        sentence.exing = json.optInt("exing")
        sentence.author = str(json, "author")
        sentence.shiName = str(json, "shiName")
        sentence.ipStr = json.opt("ipStr")
        return sentence
    }

    @JvmStatic
    fun parseSentenceList(array: JSONArray?): MutableList<Sentence> {
        val list = ArrayList<Sentence>()
        if (array == null) return list
        for (i in 0 until array.length()) {
            val json = array.optJSONObject(i) ?: continue
            list.add(parseSentence(json))
        }
        return list
    }

    @JvmStatic
    fun parseDetails(json: JSONObject?): PoemDetails? {
        if (json == null) return null
        val d = PoemDetails()
        d.id = json.optInt("id")
        d.idnew = str(json, "idnew")
        d.nameStr = str(json, "nameStr")
        d.author = str(json, "author")
        d.chaodai = str(json, "chaodai")
        d.cont = str(json, "cont")
        d.type = str(json, "type")
        d.tag = str(json, "tag")
        d.langsongAuthor = str(json, "langsongAuthor")
        d.langsongAuthorPY = str(json, "langsongAuthorPY")
        d.axing = json.optInt("axing")
        d.bxing = json.optInt("bxing")
        d.cxing = json.optInt("cxing")
        d.dxing = json.optInt("dxing")
        d.exing = json.optInt("exing")
        return d
    }

    private fun parseFanYiList(array: JSONArray?): MutableList<PoemFanYi> {
        val list = ArrayList<PoemFanYi>()
        if (array == null) return list
        for (i in 0 until array.length()) {
            val json = array.optJSONObject(i) ?: continue
            val item = PoemFanYi()
            item.id = json.optInt("id")
            item.nameStr = str(json, "nameStr")
            item.author = str(json, "author")
            item.shiID = json.optInt("shiID")
            item.ok = json.optInt("ok")
            item.noOk = json.optInt("noOk")
            item.cont = str(json, "cont")
            item.cankao = str(json, "cankao")
            item.isYuanchuang = json.optBoolean("isYuanchuang")
            item.isLoaded = json.optBoolean("loaded")
            list.add(item)
        }
        return list
    }

    private fun parseShangxiList(array: JSONArray?): MutableList<PoemShangxi> {
        val list = ArrayList<PoemShangxi>()
        if (array == null) return list
        for (i in 0 until array.length()) {
            val json = array.optJSONObject(i) ?: continue
            val item = PoemShangxi()
            item.id = json.optInt("id")
            item.nameStr = str(json, "nameStr")
            item.author = str(json, "author")
            item.shiID = json.optInt("shiID")
            item.ok = json.optInt("ok")
            item.noOk = json.optInt("noOk")
            item.cont = str(json, "cont")
            item.isYuanchuang = json.optBoolean("isYuanchuang")
            item.isLoaded = json.optBoolean("loaded")
            list.add(item)
        }
        return list
    }

    private fun parseAuthor(json: JSONObject?): PoemAuthor? {
        if (json == null) return null
        val author = PoemAuthor()
        author.id = json.optInt("id")
        author.idnew = str(json, "idnew")
        author.nameStr = str(json, "nameStr")
        author.cont = str(json, "cont")
        author.chaodai = json.opt("chaodai")
        author.pic = str(json, "pic")
        author.likes = json.optInt("likes")
        author.ipStr = json.opt("ipStr")
        author.creTime = str(json, "creTime")
        return author
    }

    private fun str(json: JSONObject, key: String): String =
        if (json.isNull(key)) "" else json.optString(key, "")
}
