package app.errang.com.poems.gateway

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * 登录页等网关外直连场景使用的简单 HTTP 传输（HttpURLConnection，JVM/Android 通用）。
 *
 * 实现 [PoetryApi.Transport]；由 gateway 各调用方 `HttpTransport()` 构造后注入 [PoetryApi]。
 * ai/ 请求（大模型生成）读取超时放宽到 60s，其余接口仍 30s。
 */
class HttpTransport : PoetryApi.Transport {

    @Throws(IOException::class)
    override fun execute(
        method: String,
        url: String,
        json: String?,
        bearer: String?
    ): PoetryApi.Reply {
        val connection = URL(url).openConnection() as HttpURLConnection
        try {
            connection.requestMethod = method
            connection.connectTimeout = 15000
            connection.readTimeout = if (url.contains("/api/v1/ai/")) 60000 else 30000
            connection.setRequestProperty("Accept", "application/json")
            if (bearer != null) connection.setRequestProperty("Authorization", "Bearer $bearer")
            if (json != null) {
                connection.setDoOutput(true)
                connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                val out = connection.outputStream
                try {
                    out.write(json.toByteArray(charset("UTF-8")))
                } finally {
                    out.close()
                }
            }
            val status = connection.responseCode
            val input = if (status >= 400) connection.errorStream else connection.inputStream
            val buffer = ByteArrayOutputStream()
            if (input != null) {
                try {
                    val chunk = ByteArray(8192)
                    while (true) {
                        val read = input.read(chunk)
                        if (read == -1) break
                        buffer.write(chunk, 0, read)
                    }
                } finally {
                    input.close()
                }
            }
            return PoetryApi.Reply(status, String(buffer.toByteArray(), charset("UTF-8")))
        } finally {
            connection.disconnect()
        }
    }
}
