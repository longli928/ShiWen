package app.zengpu.com.utilskit.utils

/**
 * 字符串工具（jadx: app/zengpu/com/utilskit/utils/g.java）。
 */
object StringUtils {

    /** 原 a(String)：null 或空串判断。 */
    @JvmStatic
    fun isEmpty(str: String?): Boolean = str == null || str.isEmpty()
}
