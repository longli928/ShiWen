package app.errang.com.poems.gateway

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import org.json.JSONException
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.OutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.regex.Pattern

/**
 * 头像图床上传（无需登录）：
 * POST multipart/form-data，字段 image；必须携带 Origin/Referer（缺失 403）。
 * 主备双站互为备份；响应 JSON 的 data.url 为图片直链。
 * 上传前本地居中裁剪成 1:1 正方形（含 EXIF 方向矫正），限边 512px、JPEG 压缩。
 *
 * 调用方：LoginActivity（上传头像）、AvatarCropActivity（decodeOriented/squareJpeg）。
 */
@Suppress("DEPRECATION")
object AvatarUpload {
    const val PRIMARY = "https://aapi.helioho.st/upload.php"
    const val BACKUP = "https://mtbed.netsons.org/upload.php"
    private const val ORIGIN = "https://695402.xyz"
    private const val REFERER = "https://695402.xyz/mt/"
    private const val MAX_SIDE = 512

    /** 读取所选图片 → EXIF 方向矫正 → 限边解码（裁切页取原图用，maxSide 建议 2048）。 */
    @JvmStatic
    @Throws(IOException::class)
    fun decodeOriented(context: Context, source: Uri, maxSide: Int): Bitmap {
        val temp = File.createTempFile("cp_avatar", null, context.getCacheDir())
        try {
            copy(context, source, temp)
            val options = bounded(temp, maxSide)
            var bitmap = BitmapFactory.decodeFile(temp.getAbsolutePath(), options)
                ?: throw IOException("所选文件不是有效图片。")
            val rotation = exifRotation(temp.getAbsolutePath())
            if (rotation != 0) {
                val matrix = Matrix()
                matrix.postRotate(rotation.toFloat())
                val rotated = Bitmap.createBitmap(
                    bitmap, 0, 0, bitmap.getWidth(), bitmap.getHeight(), matrix, true
                )
                bitmap = rotated
            }
            return bitmap
        } finally {
            temp.delete()
        }
    }

    /** 正方形位图 → 限边 ≤512px → JPEG 字节（上传用）。 */
    @JvmStatic
    @Throws(IOException::class)
    fun squareJpeg(square: Bitmap?): ByteArray {
        if (square == null || square.getWidth() <= 0 || square.getHeight() <= 0) {
            throw IOException("裁剪结果无效。")
        }
        var target = square
        if (target.getWidth() > MAX_SIDE || target.getHeight() > MAX_SIDE) {
            target = Bitmap.createScaledBitmap(target, MAX_SIDE, MAX_SIDE, true)
        }
        val out = ByteArrayOutputStream()
        if (!target.compress(Bitmap.CompressFormat.JPEG, 88, out)) {
            throw IOException("图片压缩失败。")
        }
        return out.toByteArray()
    }

    /** 上传：主站失败自动换备站，任一成功即返回图片 URL。 */
    @JvmStatic
    @Throws(IOException::class)
    fun upload(jpeg: ByteArray): String {
        return try {
            uploadTo(PRIMARY, jpeg)
        } catch (primaryFailed: IOException) {
            uploadTo(BACKUP, jpeg)
        }
    }

    @JvmStatic
    @Throws(IOException::class)
    fun uploadTo(endpoint: String, jpeg: ByteArray): String {
        val connection = URL(endpoint).openConnection() as HttpURLConnection
        val boundary = "----cpwz" + java.lang.Long.toHexString(System.nanoTime())
        try {
            connection.setRequestMethod("POST")
            connection.setConnectTimeout(15000)
            connection.setReadTimeout(60000)
            connection.setDoOutput(true)
            connection.setRequestProperty("Content-Type", "multipart/form-data; boundary=" + boundary)
            connection.setRequestProperty("Origin", ORIGIN)
            connection.setRequestProperty("Referer", REFERER)
            connection.setRequestProperty("Accept", "application/json")
            val out = connection.getOutputStream()
            try {
                write(out, "--" + boundary + "\r\n")
                write(out, "Content-Disposition: form-data; name=\"image\"; filename=\"avatar.jpg\"\r\n")
                write(out, "Content-Type: image/jpeg\r\n\r\n")
                out.write(jpeg)
                write(out, "\r\n--" + boundary + "--\r\n")
                out.flush()
            } finally {
                out.close()
            }
            val status = connection.getResponseCode()
            val body = readBody(connection, status)
            if (status < 200 || status >= 300) {
                throw IOException("图床返回 " + status + "，请稍后重试。")
            }
            val url = parseUrl(body) ?: throw IOException("图床未返回图片链接。")
            return url
        } finally {
            connection.disconnect()
        }
    }

    /** 响应取链接：优先 JSON data.url（msg 供错误提示），否则正文首个 http 链接。 */
    @JvmStatic
    fun parseUrl(body: String?): String? {
        return parseUrl(body, arrayOfNulls<String>(1))
    }

    /** 同时带出 JSON msg（失败提示用）。 */
    @JvmStatic
    fun parseUrl(body: String?, message: Array<String?>?): String? {
        if (body == null) return null
        val trimmed = body.trim { it <= ' ' }
        try {
            val root = JSONObject(trimmed)
            if (message != null && message.size > 0) {
                message[0] = root.optString("msg", "")
            }
            val data = root.optJSONObject("data")
            val url = if (data == null) null else LegacyAdapter.text(data, "url")
            if (url != null && url.length > 0) return url
        } catch (notJson: JSONException) {
            // 走文本兜底。
        }
        val matcher = Pattern.compile("https?://[\\w\\-./%?=&#]+").matcher(trimmed)
        return if (matcher.find()) matcher.group() else null
    }

    private fun bounded(file: File, maxSide: Int): BitmapFactory.Options {
        val probe = BitmapFactory.Options()
        probe.inJustDecodeBounds = true
        BitmapFactory.decodeFile(file.getAbsolutePath(), probe)
        val options = BitmapFactory.Options()
        val largest = Math.max(probe.outWidth, probe.outHeight)
        var sample = 1
        while (largest / (sample * 2) >= maxSide) sample *= 2
        options.inSampleSize = sample
        return options
    }

    /** 相册照片常见的 EXIF 方向 → 旋转角。 */
    private fun exifRotation(path: String): Int {
        try {
            val orientation = ExifInterface(path)
                .getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
            if (orientation == ExifInterface.ORIENTATION_ROTATE_180) return 180
            if (orientation == ExifInterface.ORIENTATION_ROTATE_90) return 90
            if (orientation == ExifInterface.ORIENTATION_ROTATE_270) return 270
        } catch (ignored: Throwable) {
            // 读不到 EXIF 按原图处理。
        }
        return 0
    }

    @Throws(IOException::class)
    private fun copy(context: Context, source: Uri, target: File) {
        val input = context.getContentResolver().openInputStream(source)
            ?: throw IOException("无法读取所选图片。")
        val out = FileOutputStream(target)
        try {
            val chunk = ByteArray(8192)
            while (true) {
                val read = input.read(chunk)
                if (read == -1) break
                out.write(chunk, 0, read)
            }
        } finally {
            out.close()
            input.close()
        }
    }

    @Throws(IOException::class)
    private fun write(out: OutputStream, text: String) {
        out.write(text.toByteArray(Charsets.UTF_8))
    }

    @Throws(IOException::class)
    private fun readBody(connection: HttpURLConnection, status: Int): String {
        val input = if (status >= 400) connection.getErrorStream() else connection.getInputStream()
        val out = ByteArrayOutputStream()
        if (input != null) {
            try {
                val chunk = ByteArray(8192)
                while (true) {
                    val read = input.read(chunk)
                    if (read == -1) break
                    out.write(chunk, 0, read)
                }
            } finally {
                input.close()
            }
        }
        return String(out.toByteArray(), Charsets.UTF_8)
    }
}
