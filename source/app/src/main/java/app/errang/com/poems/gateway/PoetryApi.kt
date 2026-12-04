package app.errang.com.poems.gateway

import android.util.Log
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.URLEncoder
import java.util.LinkedHashMap

/**
 * ChinesePoetry 文档接口。公开接口匿名可用；鉴权接口按登录态注入 Bearer token。
 *
 * AI 主备：ai/ 请求优先走主接口，5xx/网络异常/超时/无法解析/INTERNAL_ERROR 时自动回落
 * FALLBACK_BASE_URL；主接口 401、429 与其他业务错误不回落（见 [request]）。
 *
 * 调用方：LegacyAdapter / ChapterPrefetch / SplashPrefetch / GatewayInterceptor /
 * LoginActivity / SystemSpeech 等（gateway 内）。userMessage 被厂商 smali 注入调用。
 */
class PoetryApi(private val transport: Transport) {

    interface Transport {
        @Throws(IOException::class)
        fun execute(method: String, url: String, json: String?, bearer: String?): Reply
    }

    /** 登录态来源：token 由存储层提供；收到 401 时回写失效，绝不伪装成功。 */
    interface AuthSession {
        fun token(): String
        fun onUnauthorized()
    }

    /** 由 App 侧（网关拦截器/登录页）安装；JVM 自测可注入假会话。 */
    companion object {
        const val BASE_URL = "https://www.chinesepoetry.space/api/v1/"

        /** 备用 AI 接口地址（只用于 ai/ 路径），响应结构与主接口一致。 */
        const val FALLBACK_BASE_URL = "https://shiwen.longli.cc.cd/api/v1/"

        @Volatile
        @JvmField
        var auth: AuthSession? = null

        @JvmStatic
        fun hasToken(): Boolean {
            val session = auth ?: return false
            val token = session.token()
            return token.trim { it <= ' ' }.isNotEmpty()
        }

        /** 文档标注 🔒 的路径才注入 Authorization；公开接口不带任何凭据。 */
        @JvmStatic
        fun authNeeded(path: String): Boolean {
            return path.startsWith("ai/") || path.startsWith("user/profile")
                || path.startsWith("favorites") || path.startsWith("history")
        }

        private fun bearerFor(path: String, session: AuthSession?): String? {
            if (session == null || !authNeeded(path)) return null
            var token = session.token()
            token = token.trim { it <= ' ' }
            return if (token.isEmpty()) null else token
        }

        private fun textOf(value: JSONObject?, key: String): String {
            return if (value == null || value.isNull(key)) "" else value.optString(key, "")
        }

        @JvmStatic
        fun params(vararg items: Any?): Map<String, String> {
            val result = LinkedHashMap<String, String>()
            var i = 0
            while (i < items.size) {
                if (items[i + 1] != null) result[items[i].toString()] = items[i + 1].toString()
                i += 2
            }
            return result
        }

        @JvmStatic
        fun json(vararg items: Any?): JSONObject {
            val result = JSONObject()
            try {
                var i = 0
                while (i < items.size) {
                    if (items[i + 1] != null) result.put(items[i].toString(), items[i + 1])
                    i += 2
                }
            } catch (invalid: JSONException) {
                throw IllegalArgumentException(invalid)
            }
            return result
        }

        private fun record(id: String?, title: String?, author: String?, dynasty: String?): JSONObject {
            return json("poemId", id, "poemTitle", title, "poemAuthor", author, "poemDynasty", dynasty)
        }

        @JvmStatic
        fun userMessage(failure: Throwable?): String {
            var cause: Throwable? = failure
            while (cause != null) {
                if (cause is ApiException) return cause.message ?: "请求失败，请检查网络后重试。"
                if (cause is SocketTimeoutException) return "请求超时，请稍后重试。"
                cause = cause.cause
            }
            return "请求失败，请检查网络后重试。"
        }

        @JvmStatic
        @Throws(IOException::class)
        fun encode(value: String): String {
            return URLEncoder.encode(value, "UTF-8")
        }

        /** 末尾非自然终止符且足够长 → 视为被打断。 */
        @JvmStatic
        fun truncated(piece: String?): Boolean {
            if (piece == null) return false
            val value = piece.trim { it <= ' ' }
            if (value.length < 60) return false
            val last = value[value.length - 1]
            return "。！？；：…”」』】)）!?;: \n".indexOf(last) < 0
        }

        /** 拼接并去掉续写开头的重复重叠（AI 续写常复述断点前若干字）。 */
        @JvmStatic
        fun joinDedup(previous: String?, next: String?): String {
            if (previous == null || previous.isEmpty()) return next?.trim { it <= ' ' } ?: ""
            if (next == null) return previous
            var addition = next.trim { it <= ' ' }
            if (addition.isEmpty() || previous.contains(addition)) return previous
            val max = minOf(minOf(previous.length, addition.length), 200)
            var overlap = max
            while (overlap >= 8) {
                val tailPart = previous.substring(previous.length - overlap)
                if (addition.startsWith(tailPart)) {
                    addition = addition.substring(overlap)
                    break
                }
                overlap--
            }
            if (addition.isEmpty()) return previous
            return previous + (if (previous.endsWith("\n")) "" else "\n") + addition
        }

        /** 取末尾 n 字（去换行拼成一行）。 */
        @JvmStatic
        fun tail(value: String?, n: Int): String {
            if (value == null) return ""
            val flat = value.replace("\n", "")
            return if (flat.length <= n) flat else flat.substring(flat.length - n)
        }
    }

    class Reply(@JvmField val status: Int, @JvmField val body: String)

    class ApiException(
        @JvmField val status: Int,
        @JvmField val code: String,
        message: String?
    ) : IOException(message)

    /**
     * 主接口优先；ai/ 请求失败且满足回落条件时用备用接口重放同一请求。
     * 备用也失败则抛出主接口原异常；main 的 401 仍按原逻辑清登录态，备用 401 不清。
     */
    @Throws(IOException::class)
    fun request(
        method: String,
        path: String,
        query: Map<String, String>?,
        body: JSONObject?
    ): Any? {
        val bearer = bearerFor(path, auth)
        if (!isAiPath(path)) {
            return execute(method, BASE_URL, path, query, body, bearer, true)
        }
        val primaryStart = System.currentTimeMillis()
        try {
            val data = execute(method, BASE_URL, path, query, body, bearer, true)
            Log.i(
                "GwPage",
                "AI primary ok path=$path cost=${System.currentTimeMillis() - primaryStart}ms"
            )
            return data
        } catch (failure: IOException) {
            if (!fallbackWanted(failure)) throw failure
            Log.w(
                "GwPage",
                "AI primary fail path=$path cost=${System.currentTimeMillis() - primaryStart}ms"
                    + " cause=" + reason(failure)
            )
            val backupStart = System.currentTimeMillis()
            try {
                val data = execute(method, FALLBACK_BASE_URL, path, query, body, bearer, false)
                Log.i(
                    "GwPage",
                    "AI fallback ok path=$path cost=${System.currentTimeMillis() - backupStart}ms"
                )
                return data
            } catch (backupFailure: IOException) {
                Log.e(
                    "GwPage",
                    "AI fallback fail path=$path cost=${System.currentTimeMillis() - backupStart}ms"
                        + " cause=" + reason(backupFailure)
                )
                throw failure
            }
        }
    }

    @Throws(IOException::class)
    private fun execute(
        method: String,
        base: String,
        path: String,
        query: Map<String, String>?,
        body: JSONObject?,
        bearer: String?,
        clearOnUnauthorized: Boolean
    ): Any? {
        val url = urlOf(base, path, query)
        val reply = transport.execute(
            method, url,
            body?.toString(), bearer
        )
        if (reply.status !in 200..299) {
            Log.e("GwPage", "API HTTP ${reply.status} url=$url body=${reply.body.take(200)}")
        }
        if (reply.status == 401) {
            if (clearOnUnauthorized && bearer != null && auth != null) auth!!.onUnauthorized()
            throw ApiException(
                401, "UNAUTHORIZED",
                if (bearer == null) {
                    "此功能需要登录。请到「系统设置 → 账户与登录」中登录后使用。"
                } else {
                    "登录已过期或已失效，请到「系统设置 → 账户与登录」重新登录。"
                }
            )
        }
        if (reply.status == 429) {
            throw ApiException(429, "RATE_LIMITED", "请求过于频繁，请稍后再试。")
        }
        try {
            val envelope = JSONObject(reply.body)
            if (reply.status < 200 || reply.status >= 300 || !envelope.optBoolean("success")) {
                throw ApiException(
                    reply.status, envelope.optString("code", "HTTP_ERROR"),
                    envelope.optString("message", "新 API 请求失败（" + reply.status + "）")
                )
            }
            val data = envelope.opt("data")
            // ai/ 一律按对象解析：缺失或类型不对视为无法解析，交给 request 决定是否回落。
            if (isAiPath(path) && data !is JSONObject) {
                throw ApiException(502, "INVALID_RESPONSE", "新 API 响应缺少对象数据。")
            }
            return if (data === JSONObject.NULL) null else data
        } catch (invalid: JSONException) {
            Log.e("GwPage", "API 非 JSON url=$url status=${reply.status} body=${reply.body.take(200)}")
            throw ApiException(reply.status, "INVALID_RESPONSE", "新 API 返回了无法解析的数据。")
        }
    }

    private fun urlOf(base: String, path: String, query: Map<String, String>?): String {
        val url = StringBuilder(base).append(path)
        if (query != null) {
            var first = true
            for (item in query.entries) {
                if (item.value.isEmpty()) continue
                url.append(if (first) '?' else '&')
                first = false
                url.append(encode(item.key)).append('=').append(encode(item.value))
            }
        }
        return url.toString()
    }

    private fun isAiPath(path: String): Boolean = path.startsWith("ai/")

    /** 网络异常/超时、5xx、无法解析、或主接口明确 INTERNAL_ERROR 时回落；401/429 等不回落。 */
    private fun fallbackWanted(failure: IOException): Boolean {
        if (failure !is ApiException) return true
        if (failure.status >= 500) return true
        return "INVALID_RESPONSE" == failure.code || "INTERNAL_ERROR" == failure.code
    }

    private fun reason(failure: IOException): String {
        return if (failure is ApiException) {
            "HTTP " + failure.status + "/" + failure.code
        } else {
            failure.javaClass.simpleName
        }
    }

    @Throws(IOException::class)
    fun `object`(
        method: String,
        path: String,
        query: Map<String, String>?,
        body: JSONObject?
    ): JSONObject {
        val data = request(method, path, query, body)
        if (data !is JSONObject) {
            throw ApiException(502, "INVALID_RESPONSE", "新 API 响应缺少对象数据。")
        }
        return data
    }

    @Throws(IOException::class)
    fun categories(): JSONObject = get("categories", null)

    @Throws(IOException::class)
    fun poems(page: Int, pageSize: Int, dynasty: String?, type: String?, author: String?): JSONObject {
        return get(
            "poems", params(
                "page", page, "pageSize", pageSize, "dynasty", dynasty,
                "type", type, "author", author
            )
        )
    }

    @Throws(IOException::class)
    fun poem(id: Long): JSONObject = get("poems/$id", null)

    @Throws(IOException::class)
    fun random(author: String?, type: String?, dynasty: String?, character: String?): JSONObject {
        return get(
            "poems/random", params(
                "author", author, "type", type, "dynasty", dynasty,
                "char", character
            )
        )
    }

    @Throws(IOException::class)
    fun search(query: String?, type: String?, page: Int, pageSize: Int): JSONObject {
        return get("search", params("q", query, "type", type, "page", page, "pageSize", pageSize))
    }

    // 登录/注册为公开接口；返回 data 内含 token 与 user，由调用方保存。
    @Throws(IOException::class)
    fun login(email: String?, password: String?): JSONObject {
        return post("user/login", json("email", email, "password", password))
    }

    @Throws(IOException::class)
    fun register(email: String?, password: String?, name: String?): JSONObject {
        return post("user/register", json("email", email, "password", password, "name", name))
    }

    // 鉴权接口按文档封装；未登录时保留真实 401，不生成假数据或匿名 token。
    @Throws(IOException::class)
    fun analyse(title: String?, content: String?, author: String?, dynasty: String?): JSONObject {
        return post("ai/analyse", json("title", title, "content", content, "author", author, "dynasty", dynasty))
    }

    @Throws(IOException::class)
    fun ask(question: String?, context: String?): JSONObject {
        return post("ai/ask", json("question", question, "context", context))
    }

    // ---- AI 长回答截断续写闭环 ----
    // 原文过长时 AI 回答会因输出字数上限被打断：检测非自然结尾后自动追问“继续”，
    // 去重拼接，循环至回答完整（上限 3 轮追问）。所有 AI 展示入口统一走 Complete 版本。

    /** ask + 截断续写（译文/注解/问AI/词句/在线搜索等 answer 单字段场景）。 */
    @Throws(IOException::class)
    fun askComplete(question: String, context: String?): String {
        var answer = ""
        var prompt: String = question
        for (round in 0 until 4) {
            val piece = textOf(ask(prompt, context), "answer")
            if (piece.isEmpty()) break
            val joined = joinDedup(answer, piece)
            if (joined == answer) break // 纯重复，无新内容
            answer = joined
            if (!truncated(piece)) break
            prompt = ("你刚才的回答因字数限制被截断了，结尾是：\n" + tail(answer, 80)
                + "\n请从断点继续输出剩余内容，不要重复已输出的内容，也不要任何说明。")
        }
        return answer
    }

    /** analyse + 赏析/背景各自续写（多字段场景，拼回原字段）。 */
    @Throws(IOException::class)
    fun analyseComplete(
        title: String?,
        content: String?,
        author: String?,
        dynasty: String?
    ): JSONObject {
        val data = analyse(title, content, author, dynasty)
        continueField(data, "appreciation", "赏析", title, content)
        continueField(data, "background", "创作背景", title, content)
        return data
    }

    @Throws(IOException::class)
    private fun continueField(
        data: JSONObject, field: String, label: String, title: String?,
        content: String?
    ) {
        val value = textOf(data, field)
        if (!truncated(value)) return
        val more = askComplete(
            ("你刚才对《" + title + "》的" + label + "输出被截断，结尾是：\n"
                + tail(value, 80) + "\n请从断点继续输出" + label + "剩余内容，不要重复已输出内容。"),
            if (content.isNullOrEmpty()) null else content
        )
        try {
            data.put(field, joinDedup(value, more))
        } catch (ignored: Throwable) {
            // org.json 不抛实际异常。
        }
    }

    @Throws(IOException::class)
    fun updateProfile(name: String?, avatar: String?): JSONObject {
        return `object`("PUT", "user/profile", null, json("name", name, "avatar", avatar))
    }

    @Throws(IOException::class)
    fun favorites(): JSONObject = get("favorites", null)

    /** 收藏同步：全部收藏 + syncToken（updatedAt 时间戳），用于多端同步。 */
    @Throws(IOException::class)
    fun favoritesSync(): JSONObject = get("favorites/sync", null)

    @Throws(IOException::class)
    fun addFavorite(poemId: String?, title: String?, author: String?, dynasty: String?): JSONObject {
        return post("favorites", record(poemId, title, author, dynasty))
    }

    @Throws(IOException::class)
    fun removeFavorite(poemId: String?) {
        request("DELETE", "favorites/" + encode(poemId!!), null, null)
    }

    @Throws(IOException::class)
    fun addHistory(poemId: String?, title: String?, author: String?, dynasty: String?): JSONObject {
        return post("history", record(poemId, title, author, dynasty))
    }

    @Throws(IOException::class)
    private fun get(path: String, query: Map<String, String>?): JSONObject {
        return `object`("GET", path, query, null)
    }

    @Throws(IOException::class)
    private fun post(path: String, body: JSONObject): JSONObject {
        return `object`("POST", path, null, body)
    }
}
