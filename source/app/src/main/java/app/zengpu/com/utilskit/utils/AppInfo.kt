package app.zengpu.com.utilskit.utils

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager

/**
 * 应用信息工具（jadx: app/zengpu/com/utilskit/utils/a.java）。
 * 原版 c(Context) 里 umeng pro.j.h 常量即 PackageManager.GET_META_DATA(128)，
 * 去友盟后用系统常量，数值不变。
 */
object AppInfo {

    /** 原 a(Context)：版本名。 */
    @JvmStatic
    fun getVersionName(context: Context): String? =
        getPackageInfo(context)?.versionName

    /** 原 b(Context)：PackageInfo（flags=16384 即 GET_CONFIGURATIONS）。 */
    @JvmStatic
    fun getPackageInfo(context: Context): PackageInfo? = try {
        context.packageManager.getPackageInfo(context.packageName, 16384)
    } catch (e: Exception) {
        e.printStackTrace()
        null
    }

    /** 原 c(Context)：ApplicationInfo（含 metaData）。 */
    @JvmStatic
    fun getApplicationInfo(context: Context): ApplicationInfo? = try {
        context.packageManager.getApplicationInfo(context.packageName, PackageManager.GET_META_DATA)
    } catch (e: PackageManager.NameNotFoundException) {
        e.printStackTrace()
        null
    }
}
