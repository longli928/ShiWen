package app.errang.com.poems.gateway

import android.app.Activity
import android.content.ContentValues
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.drawable.GradientDrawable
import android.media.MediaScannerConnection
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date

/**
 * 海报分享流程载体（透明 Activity，manifest 注册 Theme.Translucent.NoTitleBar）。
 *
 * v216 重做（BUG-03 收口）：**放弃 API 获取海报**，改为本地生成、预览、保存三步：
 * 1. 生成：选主题（8 张背景图）后由 [PosterRenderer] 在背景线程本地绘制，版式跟随阅读设置
 *    （横排=横向逐行居中；竖排=竖列顶部对齐、列序按「从左到右」开关），背景为自绘古风画，
 *    落款为仿印章「诗文」＋「来自诗文APP」；
 * 2. 预览：全屏卡片展示生成结果，可滚动查看整张海报（v167 只有「是否保存」确认框，无预览）；
 * 3. 保存：Android 10+ 走 MediaStore（Pictures/shiwen），9 及以下写公共目录 + 媒体扫描；
 *    未授权或写入异常时自动回落应用外部私有目录并在提示中说明实际位置；保存后弹框提示，
 *    与 v167 交互一致。
 *
 * 弹窗仍统一走 [PosterDialogs]（App 原生 dialog_tip_0 卡片 + utilskit 加载框）。
 * 入口：PosterEntry（Intent 携 title/content/author/dynasty/type）。
 */
class PosterActivity : Activity() {

    private var poemTitle: String = ""
    private var content: String = ""
    private var author: String = ""
    private var dynasty: String = ""
    private var poemType: String = ""
    private var posterTheme: String = PosterRenderer.DEFAULT_THEME
    /** v242：是否加落款（仿印章 + 来自诗文APP）。 */
    private var withSeal: Boolean = true

    /** 生成结果（预览与保存共用）。 */
    private var poster: Bitmap? = null

    override fun onCreate(bundle: Bundle?) {
        super.onCreate(bundle)
        // v242：透明宿主的状态栏原本落在 Holo 深色底上 → 变黑；改成透明并让内容探到状态栏下
        try {
            window.statusBarColor = 0x00000000
            window.addFlags(
                android.view.WindowManager.LayoutParams.FLAG_TRANSLUCENT_STATUS
            )
            window.decorView.systemUiVisibility =
                (View.SYSTEM_UI_FLAG_LAYOUT_STABLE or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN)
        } catch (ignored: Throwable) { }
        val incoming = intent
        poemTitle = safe(incoming?.getStringExtra("title"))
        content = safe(incoming?.getStringExtra("content"))
        author = safe(incoming?.getStringExtra("author"))
        dynasty = safe(incoming?.getStringExtra("dynasty"))
        poemType = safe(incoming?.getStringExtra("type"))
        if (poemTitle.isEmpty() || content.isEmpty()) {
            GwToast.show(this, "当前内容无法生成海报")
            finish()
            return
        }
        chooseTheme()
    }

    /** 选主题（v242：滚动轮 + 落款开关）；取消时若有预览则回到预览，否则退出。 */
    private fun chooseTheme() {
        PosterDialogs.pickTheme(this, object : PosterDialogs.ThemeChoice {
            override fun onChoice(theme: String, seal: Boolean) {
                posterTheme = theme
                withSeal = seal
                generate()
            }
        }, Runnable {
            val preview = poster
            if (preview != null) showPreview(preview) else finish()
        })
    }

    /** 本地绘制海报（服务端 /api/v1/poster 已弃用）。 */
    private fun generate() {
        PosterDialogs.showLoading(this)
        val spec = PosterRenderer.Spec(
            title = poemTitle,
            author = author,
            dynasty = dynasty,
            content = content,
            type = poemType,
            theme = posterTheme,
            withSeal = withSeal
        )
        object : Thread() {
            override fun run() {
                var result: Bitmap? = null
                try {
                    result = PosterRenderer.render(this@PosterActivity, spec)
                } catch (t: Throwable) {
                    android.util.Log.e("GwPage", "poster render failed: $t")
                }
                val rendered = result
                runOnUiThread(object : Runnable {
                    override fun run() {
                        // 生成期间用户按返回退出——已销毁的 Activity 上弹窗会 BadTokenException。
                        if (isFinishing) return
                        PosterDialogs.hideLoading()
                        if (rendered == null) {
                            GwToast.show(this@PosterActivity, "海报生成失败，请重试")
                            finish()
                        } else {
                            showPreview(rendered)
                        }
                    }
                })
            }
        }.start()
    }

    /** 预览：全屏遮罩 + 卡片（标题 / 可滚动海报 / 取消·保存）。v249：卡片与按钮跟昼夜主题走。 */
    private fun showPreview(bitmap: Bitmap) {
        poster = bitmap
        val density = resources.displayMetrics.density
        val screenHeight = resources.displayMetrics.heightPixels
        val night = isNight()

        val root = FrameLayout(this)
        root.setBackgroundColor(if (night) 0xCC000000.toInt() else 0xB3000000.toInt())

        val card = LinearLayout(this)
        card.orientation = LinearLayout.VERTICAL
        card.background = GradientDrawable().apply {
            cornerRadius = 16f * density
            setColor(if (night) 0xFF1B1A17.toInt() else 0xFFFDFBF8.toInt())
            setStroke(Math.round(1f * density), if (night) 0xFF3A372F.toInt() else 0x14000000)
        }
        card.elevation = 8f * density
        card.setPadding(dp(14), dp(14), dp(14), dp(8))

        val header = TextView(this)
        header.text = "海报预览"
        header.gravity = Gravity.CENTER
        header.typeface = LoginEntry.appFont(this)
        header.setTextColor(if (night) 0xFFE8E4DA.toInt() else 0xFF3D3D3D.toInt())
        header.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
        card.addView(header, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(34)
        ))

        val scroll = ScrollView(this)
        // v242：海报没超出窗口高度时上下居中（fillViewport 把子 View 撑满让 FIT_CENTER 生效）
        scroll.isFillViewport = true
        scroll.overScrollMode = View.OVER_SCROLL_NEVER
        val image = ImageView(this)
        image.adjustViewBounds = true
        image.scaleType = ImageView.ScaleType.FIT_CENTER
        image.setImageBitmap(bitmap)
        scroll.addView(image, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ))
        card.addView(scroll, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
        ))

        val buttons = LinearLayout(this)
        buttons.orientation = LinearLayout.HORIZONTAL
        val cancel = buttonView("取消", if (night) 0xFF8C867A.toInt() else 0xFF9A948A.toInt())
        val again = buttonView("换样式", if (night) 0xFF9AA894.toInt() else 0xFF6B7A6B.toInt())
        val save = buttonView("保存到相册", if (night) 0xFFD8AE5E.toInt() else 0xFFB8903F.toInt())
        buttons.addView(cancel, LinearLayout.LayoutParams(0, dp(48), 1f))
        buttons.addView(again, LinearLayout.LayoutParams(0, dp(48), 1f))
        buttons.addView(save, LinearLayout.LayoutParams(0, dp(48), 1f))
        card.addView(buttons)

        cancel.setOnClickListener { finish() }
        // v242：换样式 = 回到选主题界面（清掉预览，取消时再回到这张预览）
        again.setOnClickListener {
            setContentView(View(this))
            chooseTheme()
        }
        save.setOnClickListener { view ->
            view.isEnabled = false
            save()
        }

        val cardParams = FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            (screenHeight * 0.86f).toInt()
        )
        cardParams.leftMargin = dp(16)
        cardParams.rightMargin = dp(16)
        cardParams.gravity = Gravity.CENTER
        root.addView(card, cardParams)
        setContentView(root)
    }

    private fun buttonView(label: String, color: Int): TextView {
        val view = TextView(this)
        view.text = label
        view.gravity = Gravity.CENTER
        view.typeface = LoginEntry.appFont(this)
        view.setTextColor(color)
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
        view.isClickable = true
        return view
    }

    /** 保存入口：先要存储权限（targetSdk 28 走 legacy 存储，10+ 亦需授权），失败由 writeAndReport 兜底落应用目录。 */
    private fun save() {
        if (Build.VERSION.SDK_INT >= 23 &&
            checkSelfPermission(PERM_WRITE) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(PERM_WRITE), REQ_PERM)
            return
        }
        writeAndReport()
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        if (requestCode != REQ_PERM) return
        // 拒绝也继续走保存：writeAndReport 会自动回落到应用私有目录，保证海报不丢。
        writeAndReport()
    }

    /** 写入相册（10+ 媒体库 / 10 以下公共目录）；无权限或失败时回落应用外部目录，并提示实际位置。 */
    private fun writeAndReport() {
        val bitmap = poster
        if (bitmap == null) {
            PosterDialogs.tip(this, "保存失败，请重试", "好的", null, Runnable { finish() }, null)
            return
        }
        val fileName = "shiwen_"
            .plus(SimpleDateFormat("yyyyMMdd_HHmmss").format(Date()))
            .plus(".png")
        var inGallery = true
        val location: String? = try {
            if (Build.VERSION.SDK_INT >= 29) {
                writeMediaStore(bitmap, fileName)
            } else {
                writeLegacy(bitmap, fileName)
            }
        } catch (t: Throwable) {
            // 媒体库写入被拦：先试 legacy 公共目录（有 WRITE 权限时可用），再回落应用外部目录。
            try {
                writeLegacy(bitmap, fileName)
            } catch (ignored: Throwable) {
                try {
                    writeAppDir(bitmap, fileName).also { inGallery = false }
                } catch (ignoredToo: Throwable) {
                    null
                }
            }
        }
        val saved = location
        val message = when {
            saved == null -> "保存失败，请重试"
            inGallery -> "海报已保存\n$saved"
            else -> "未授予相册权限，海报已存到\n$saved"
        }
        PosterDialogs.tip(this, message, "好的", null, Runnable { finish() }, null)
    }

    /** Android 10+：写媒体库 Pictures/shiwen（本工程 targetSdk 28 属 legacy 存储，仍需 WRITE 授权，失败由上层回落）。 */
    private fun writeMediaStore(bitmap: Bitmap, fileName: String): String {
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/shiwen")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val resolver = contentResolver
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: throw IOException("media store insert failed")
        resolver.openOutputStream(uri)?.use { stream ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
        } ?: throw IOException("media store stream null")
        values.clear()
        values.put(MediaStore.Images.Media.IS_PENDING, 0)
        resolver.update(uri, values, null, null)
        return "相册 Pictures/shiwen/" + fileName
    }

    /** Android 9 及以下：写公共 Pictures/shiwen 并通知相册扫描（v167 同路径）。 */
    private fun writeLegacy(bitmap: Bitmap, fileName: String): String {
        val dir = File(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES),
            "shiwen"
        )
        if (!dir.exists()) dir.mkdirs()
        val file = File(dir, fileName)
        FileOutputStream(file).use { stream ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
        }
        try {
            MediaScannerConnection.scanFile(
                this, arrayOf(file.absolutePath), arrayOf("image/png"), null
            )
        } catch (ignored: Throwable) {
            // 扫描失败不影响文件落盘。
        }
        return file.absolutePath
    }

    /** 兜底：应用外部私有目录（无需任何权限）。 */
    private fun writeAppDir(bitmap: Bitmap, fileName: String): String {
        val dir = getExternalFilesDir("poster")
            ?: File(filesDir, "poster")
        if (!dir.exists()) dir.mkdirs()
        val file = File(dir, fileName)
        FileOutputStream(file).use { stream ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
        }
        return file.absolutePath
    }

    override fun onDestroy() {
        try {
            PosterDialogs.hideLoading()
        } catch (ignored: Throwable) {
        }
        super.onDestroy()
    }

    companion object {
        private const val PERM_WRITE = "android.permission.WRITE_EXTERNAL_STORAGE"
        private const val REQ_PERM = 4711

        private fun safe(value: String?): String = value?.trim() ?: ""
    }

    private fun dp(value: Int): Int = Math.round(value * resources.displayMetrics.density)

    /** v250：当前是否夜间——读 AppSettings（App 夜间由 AppCompatDelegate 下发，本页是普通 Activity，uiMode 不随之变）。 */
    private fun isNight(): Boolean =
        app.errang.com.poems.core.setting.AppSettings.isNightMode ||
            (resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
            android.content.res.Configuration.UI_MODE_NIGHT_YES
}
