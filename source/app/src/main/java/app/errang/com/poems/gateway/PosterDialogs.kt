package app.errang.com.poems.gateway

import android.app.Activity
import android.app.Dialog
import android.content.Context
import android.graphics.Color
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.widget.LinearLayout
import android.widget.TextView
import app.zengpu.com.utilskit.widget.LoadingUtils

/**
 * v81：海报流程弹窗统一改为 App 原生风格（用户要求：系统 AlertDialog/ProgressDialog 是
 * 安卓 4 观感，丑）。全部复用 App 自带资源，零新增样式：
 * - 确认/提示弹窗：inflate App 原生 dialog_tip_0 布局（与设置页「交流群」等弹窗同款卡片，
 *   含 logo 标题 tv_title_v / 正文 tv_msg / 确认 tv_ok / 取消 tv_cancel），
 *   以无标题、透明底、居中的 Dialog 展示（与 screenlocker/widget/a 同参数）。
 * - 主题选择：同款卡片，正文区注入两列主题项（8 张背景图，App 字体，选中色 colorAccent）。
 * - 生成中转圈：反射 App 原生 utilskit 加载框（a.b.a(Context) 显示 / a.b.a() 关闭），
 *   反射失败退回同款卡片静态「海报生成中…」。
 *
 * 注入点/调用方：PosterActivity（tip/pickTheme/showLoading/hideLoading）。
 */
@Suppress("DEPRECATION")
object PosterDialogs {
    private var fallbackLoading: Dialog? = null

    /**
     * v250：是否夜间。**必须读 AppSettings**——App 的夜间是 `AppCompatDelegate.setDefaultNightMode`
     * 下发的，宿主 [PosterActivity] 是普通 `Activity`（非 AppCompat），其 `uiMode` 不会跟着变，
     * v249 用 `uiMode` 判断永远拿到日间 → 卡片依旧是白的。
     */
    private fun isNight(context: Context): Boolean =
        app.errang.com.poems.core.setting.AppSettings.isNightMode ||
            (context.resources.configuration.uiMode and
                android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
            android.content.res.Configuration.UI_MODE_NIGHT_YES

    /** 卡片标题类文字颜色（夜间浅米白，日间走 App 资源色）。 */
    private fun titleColor(context: Context): Int =
        if (isNight(context)) 0xFFE6E2D8.toInt()
        else color(context, "color_poem_title", 0xff3d3d3d.toInt())

    /** 夜间重刷原生卡片：深色卡面 + 浅色文字（`tv_ok` 保留金色强调）。 */
    private fun nightSkin(root: View, context: Context) {
        try {
            val card = root.findViewById<View>(id(context, "cv_container"))
            if (card != null) {
                // CardView 不吃 background（会被自身卡面覆盖），必须走 setCardBackgroundColor
                if (card is androidx.cardview.widget.CardView) {
                    card.setCardBackgroundColor(0xFF1B1A17.toInt())
                    try {
                        card.radius = dip(context, 14).toFloat()
                    } catch (ignored: Throwable) { }
                } else {
                    card.background = android.graphics.drawable.GradientDrawable().apply {
                        cornerRadius = dip(context, 14).toFloat()
                        setColor(0xFF1B1A17.toInt())
                        setStroke(Math.max(1, dip(context, 1)), 0xFF3A372F.toInt())
                    }
                }
            }
            val okId = id(context, "tv_ok")
            tintTexts(root, okId)
        } catch (ignored: Throwable) { }
    }

    private fun tintTexts(view: View, okId: Int) {
        if (view is TextView) {
            view.setTextColor(if (view.id == okId) 0xFFD2A757.toInt() else 0xFFE6E2D8.toInt())
            return
        }
        if (view is ViewGroup) {
            for (i in 0 until view.childCount) tintTexts(view.getChildAt(i), okId)
        }
    }

    /** App 原生确认/提示弹窗。cancelText 为 null 时隐藏取消按钮且不可点外部关闭。
     *  v150：cancelText 非空时可被系统返回键/点外部 dismiss——挂 dismiss 监听补跑 onCancel
     *  （按钮与 dismiss 二路互斥，回调恰好执行一次），防透明宿主 Activity 残留吞返回键。 */
    @JvmStatic
    fun tip(context: Context, message: String?, okText: String?, cancelText: String?,
            onOk: Runnable?, onCancel: Runnable?): Dialog {
        val dialog = nativeCard(context)
        val done = booleanArrayOf(false)
        val msg = dialog.findViewById<TextView>(id(context, "tv_msg"))
        val ok = dialog.findViewById<TextView>(id(context, "tv_ok"))
        val cancel = dialog.findViewById<TextView>(id(context, "tv_cancel"))
        if (msg != null) {
            msg.text = message
            msg.typeface = LoginEntry.appFont(context)
        }
        if (ok != null) {
            ok.text = okText ?: "确定"
            ok.typeface = LoginEntry.appFont(context)
            ok.setOnClickListener(object : View.OnClickListener {
                override fun onClick(view: View) {
                    if (done[0]) return
                    done[0] = true
                    dialog.dismiss()
                    onOk?.run()
                }
            })
        }
        if (cancel != null) {
            if (cancelText == null) {
                cancel.visibility = View.GONE
                dialog.setCancelable(false)
            } else {
                cancel.text = cancelText
                cancel.typeface = LoginEntry.appFont(context)
                cancel.setOnClickListener(object : View.OnClickListener {
                    override fun onClick(view: View) {
                        if (done[0]) return
                        done[0] = true
                        dialog.dismiss()
                        onCancel?.run()
                    }
                })
                dialog.setOnDismissListener { _ ->
                    if (done[0]) return@setOnDismissListener
                    done[0] = true
                    onCancel?.run()
                }
            }
        }
        dialog.show()
        return dialog
    }

    /** 主题选择（v242）：横向滚动轮选主题 + 「落款 是/否」开关。 */
    @JvmStatic
    fun pickTheme(context: Context, choice: ThemeChoice?, onCancel: Runnable?) {
        val dialog = nativeCard(context)
        val themes = PosterRenderer.THEME_KEYS
        val names = PosterRenderer.THEME_LABELS
        val msg = dialog.findViewById<TextView>(id(context, "tv_msg"))
        val ok = dialog.findViewById<TextView>(id(context, "tv_ok"))
        val cancel = dialog.findViewById<TextView>(id(context, "tv_cancel"))
        val chosen = booleanArrayOf(false)
        val withSeal = booleanArrayOf(true)
        val wheel = Wheel(context, names)
        val box = drawable(context, "selector_filter_item_bg")
        if (box != 0) wheel.setItemBackground(box)
        wheel.index = 0
        if (msg != null) {
            val list = LinearLayout(context)
            list.orientation = LinearLayout.VERTICAL
            val side = dip(context, 22)
            list.setPadding(side, 0, side, 0)
            val parent = msg.parent as ViewGroup
            val index = parent.indexOfChild(msg)
            parent.removeView(msg)
            val rowGap = dip(context, 6)
            var btnTop = dip(context, 10)
            try {
                if (ok != null && ok.parent is LinearLayout) {
                    btnTop = ((ok.parent as LinearLayout).layoutParams
                        as LinearLayout.LayoutParams).topMargin
                }
            } catch (ignored: Throwable) { }
            val title = TextView(context)
            title.text = "选择海报主题"
            title.gravity = Gravity.CENTER
            title.typeface = LoginEntry.appFont(context)
            title.setTextColor(titleColor(context))
            title.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX,
                if (cancel != null) cancel.textSize else 16f)
            val titleParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            titleParams.bottomMargin = btnTop + rowGap
            list.addView(title, titleParams)

            // 横向滚动轮：左右滑动选主题，居中项即选中（竖排文字，远小近大）
            // v247：字号加大 + 字间距 0.5 字高 → 选项框从 132dp 加长到 178dp（四字竖排不截断）
            val wheelParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dip(context, 178))
            wheelParams.bottomMargin = dip(context, 60)
            list.addView(wheel, wheelParams)

            // 落款开关：是 / 否（决定是否画仿印章与「来自诗文APP」）
            val sealRow = LinearLayout(context)
            sealRow.orientation = LinearLayout.HORIZONTAL
            sealRow.gravity = Gravity.CENTER
            val sealLabel = TextView(context)
            sealLabel.text = "落款"
            sealLabel.typeface = LoginEntry.appFont(context)
            sealLabel.setTextColor(titleColor(context))
            sealLabel.setTextSize(16f)
            sealRow.addView(sealLabel, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT))
            val yes = optionCell(context, "是", box)
            val no = optionCell(context, "否", box)
            val yesParams = LinearLayout.LayoutParams(dip(context, 74),
                ViewGroup.LayoutParams.WRAP_CONTENT)
            yesParams.leftMargin = dip(context, 14)
            yesParams.rightMargin = rowGap
            sealRow.addView(yes, yesParams)
            sealRow.addView(no, LinearLayout.LayoutParams(dip(context, 74),
                ViewGroup.LayoutParams.WRAP_CONTENT))
            yes.isActivated = true
            val paint = { on: Boolean ->
                yes.isActivated = on
                no.isActivated = !on
            }
            yes.setOnClickListener(object : View.OnClickListener {
                override fun onClick(view: View) {
                    withSeal[0] = true
                    paint(true)
                }
            })
            no.setOnClickListener(object : View.OnClickListener {
                override fun onClick(view: View) {
                    withSeal[0] = false
                    paint(false)
                }
            })
            val sealParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            sealParams.bottomMargin = rowGap
            list.addView(sealRow, sealParams)

            parent.addView(list, index)
            val card = dialog.findViewById<View>(id(context, "cv_container"))
            calibrate(card, null, title, rowGap)
        }
        if (ok != null) {
            ok.text = "生成海报"
            ok.typeface = LoginEntry.appFont(context)
            ok.setOnClickListener(object : View.OnClickListener {
                override fun onClick(view: View) {
                    chosen[0] = true
                    val theme = themes[wheel.index.coerceIn(0, themes.size - 1)]
                    dialog.dismiss()
                    choice?.onChoice(theme, withSeal[0])
                }
            })
        }
        if (cancel != null) {
            cancel.text = "取消"
            cancel.typeface = LoginEntry.appFont(context)
            cancel.setOnClickListener(object : View.OnClickListener {
                override fun onClick(view: View) {
                    dialog.dismiss()
                }
            })
        }
        dialog.setOnDismissListener { _ ->
            if (chosen[0]) return@setOnDismissListener
            if (onCancel != null) onCancel.run() else if (context is Activity) context.finish()
        }
        dialog.show()
        wheel.post(object : Runnable {
            override fun run() { wheel.snapTo(0) }
        })
    }

    /** 选项小格（与主题项同款 activated 方框）。 */
    private fun optionCell(context: Context, text: String, box: Int): TextView {
        val cell = TextView(context)
        cell.text = text
        cell.gravity = Gravity.CENTER
        cell.typeface = LoginEntry.appFont(context)
        cell.setTextColor(titleColor(context))
        cell.setTextSize(16f)
        cell.setPadding(0, dip(context, 8), 0, dip(context, 8))
        if (box != 0) cell.setBackgroundResource(box)
        return cell
    }

    /**
     * 横向滚动轮（v243）：主题名**竖排**，左右拖动；
     * 滚动时按离中心的距离做「远小近大 + 远近浓淡」缩放动画，松手吸附到最近一格。
     * 滚动过程中只改 scaleX/scaleY/alpha（不触发测权重排），保证跟手不卡。
     */
    private class Wheel(context: Context, labels: Array<String>) :
        android.widget.HorizontalScrollView(context) {

        private val row = LinearLayout(context)
        private val cells = ArrayList<TextView>()
        /** v249：常态色随昼夜主题（夜间用更浅的灰，避免在深色卡片上看不清）。
         *  v311：选中色改为与选中框描边同色（selector_filter_item_bg 的 ui_cyan_control）。 */
        private val accent = color(context, "ui_cyan_control",
            if (isNight(context)) 0xFF96C9C3.toInt() else 0xFF427A74.toInt())
        private val normal = if (isNight(context)) 0xFFBDB6A8.toInt() else 0xFF9A948A.toInt()
        /** 视口内可见格数：左 2 + 中间选中 + 右 2（v244）。 */
        private val visibleCount = 5
        /** 基础字号（sp）：所有格统一按「主选项」字号排版，实际大小由线性缩放到位（v248）。 */
        private val baseSp = 21.6f
        /** 主选项字号 = 基础 × 1.2。 */
        private val centerSp = baseSp * 1.2f
        /** 字间距＝0.5 个字高（竖排时表现为行间距）。 */
        private val charGap = 0.5f
        /** 单格宽度（按视口 1/5 算，v244 由 96dp 收窄到约一半）。 */
        private var cellWidth = dip(context, 56)
        /** 只取一次字体（v243：appFont 已缓存，这里再省掉 8 次调用）。 */
        private val font = LoginEntry.appFont(context)

        /** 当前居中（选中）的主题序号。 */
        var index = 0
            set(value) {
                field = value.coerceIn(0, (cells.size - 1).coerceAtLeast(0))
                highlight()
            }

        init {
            isHorizontalScrollBarEnabled = false
            overScrollMode = OVER_SCROLL_NEVER
            row.orientation = LinearLayout.HORIZONTAL
            addView(row, LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT))
            for (label in labels) {
                val cell = TextView(context)
                // 竖排：逐字换行（比 StaticLayout 便宜，且天然居中）
                cell.text = label.map { it.toString() }.joinToString("\n")
                cell.gravity = Gravity.CENTER
                cell.typeface = font
                cell.includeFontPadding = false
                cell.setPadding(dip(context, 2), 0, dip(context, 2), 0)
                // 统一按主选项字号排版（v248：实际大小靠连续缩放，避免逐帧 setTextSize 卡顿）
                cell.setTextSize(centerSp)
                cell.setLineSpacing(centerSp * charGap * resources.displayMetrics.scaledDensity, 1f)
                row.addView(cell, LinearLayout.LayoutParams(
                    cellWidth, ViewGroup.LayoutParams.MATCH_PARENT))
                cells.add(cell)
            }
            highlight()
        }

        fun setItemBackground(box: Int) {
            if (box == 0) return
            for (cell in cells) cell.setBackgroundResource(box)
            cells[0].isActivated = true
        }

        /** 选中态只改颜色/激活（便宜），缩放与浓淡由 [updateTransforms] 每帧算。 */
        private fun highlight() {
            for (i in cells.indices) {
                val on = i == index
                cells[i].isActivated = on
                cells[i].setTextColor(if (on) accent else normal)
            }
            updateTransforms()
        }

        /**
         * 字号随距离**连续线性**变化（v248：替代原来的三档跳变，滚动时不再一格一格地变）：
         * d=0（正中）→1.0；d=0.4（左1右1）→0.871（即 (+10%)×0.95）；d=0.8（左2右2）→0.788（即 (+5%)×0.90）。
         */
        private fun sizeFactor(d: Float): Float {
            val d1 = 0.871f
            val d2 = 0.788f
            return when {
                d <= 0f -> 1f
                d <= 0.4f -> 1f + (d1 - 1f) * (d / 0.4f)
                d <= 0.8f -> d1 + (d2 - d1) * ((d - 0.4f) / 0.4f)
                else -> d2 - 0.06f * ((d - 0.8f) / 0.2f)
            }
        }

        /** 连续缩放 + 淡出：每帧只改 scale/alpha，不触发测量与排版。 */
        private fun updateTransforms() {
            if (cells.isEmpty() || width == 0) return
            val center = scrollX + width / 2f
            val half = width / 2f
            for (cell in cells) {
                val distance = (Math.abs((cell.left + cell.right) / 2f - center) / half)
                    .coerceIn(0f, 1f)
                val scale = sizeFactor(distance)
                cell.scaleX = scale
                cell.scaleY = scale
                cell.alpha = 1f - distance * 0.45f
            }
        }

        /** 把第 i 格滚到正中。 */
        fun snapTo(i: Int) {
            index = i
            post(object : Runnable {
                override fun run() {
                    if (cells.isEmpty() || width == 0) return
                    scrollTo(centerOf(index), 0)
                    updateTransforms()
                }
            })
        }

        private fun centerOf(i: Int): Int {
            if (cells.isEmpty()) return 0
            val cell = cells[i.coerceIn(0, cells.size - 1)]
            return (cell.left + cell.right) / 2 - width / 2
        }

        /** 测量前按视口宽度定好每格宽度（v245：改在 onMeasure 里做，避免 onSizeChanged 期间改宽导致内容宽度不刷新、后面的主题滚不到）。 */
        override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
            val viewport = MeasureSpec.getSize(widthMeasureSpec)
            val target = if (viewport > 0) {
                Math.max(dip(context, 40), viewport / visibleCount)
            } else {
                cellWidth
            }
            if (target != cellWidth) {
                cellWidth = target
                for (cell in cells) {
                    val lp = cell.layoutParams as LinearLayout.LayoutParams
                    if (lp.width != cellWidth) {
                        lp.width = cellWidth
                        cell.layoutParams = lp
                    }
                }
                row.setPadding(((viewport - cellWidth) / 2).coerceAtLeast(0), 0,
                    ((viewport - cellWidth) / 2).coerceAtLeast(0), 0)
            }
            super.onMeasure(widthMeasureSpec, heightMeasureSpec)
        }

        override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
            super.onSizeChanged(w, h, oldw, oldh)
            // 左右各留半屏，首尾也能滚到正中
            val pad = ((w - cellWidth) / 2).coerceAtLeast(0)
            row.setPadding(pad, 0, pad, 0)
            post(object : Runnable {
                override fun run() {
                    scrollTo(centerOf(index), 0)
                    updateTransforms()
                }
            })
        }

        override fun onScrollChanged(l: Int, t: Int, oldl: Int, oldt: Int) {
            super.onScrollChanged(l, t, oldl, oldt)
            if (cells.isEmpty() || width == 0) return
            updateTransforms()
            val center = l + width / 2
            var best = 0
            var bestDistance = Int.MAX_VALUE
            for (i in cells.indices) {
                val d = Math.abs((cells[i].left + cells[i].right) / 2 - center)
                if (d < bestDistance) {
                    bestDistance = d
                    best = i
                }
            }
            if (best != index) index = best
        }

        override fun onTouchEvent(ev: android.view.MotionEvent): Boolean {
            val handled = super.onTouchEvent(ev)
            if (ev.actionMasked == android.view.MotionEvent.ACTION_UP ||
                ev.actionMasked == android.view.MotionEvent.ACTION_CANCEL
            ) {
                postDelayed(object : Runnable {
                    override fun run() { smoothScrollTo(centerOf(index), 0) }
                }, 40)
            }
            return handled
        }

        private fun dip(context: Context, value: Int): Int =
            Math.round(value * context.resources.displayMetrics.density)
    }

    /** 生成中转圈：优先 App 原生 utilskit 加载框，失败退回同款卡片静态提示。 */
    @JvmStatic
    fun showLoading(context: Context) {
        try {
            LoadingUtils.show(context)
        } catch (ignored: Throwable) { }
    }

    @JvmStatic
    fun hideLoading() {
        try {
            LoadingUtils.dismiss()
        } catch (ignored: Throwable) { }
        val dialog = fallbackLoading
        if (dialog != null) {
            try { dialog.dismiss() } catch (ignored: Throwable) { }
            fallbackLoading = null
        }
    }

    /** App 原生 dialog_tip_0 卡片弹窗：无标题、透明底、居中（screenlocker/widget/a 同款参数）。 */
    private fun nativeCard(context: Context): Dialog {
        // v84：宿主 PosterActivity 是 Translucent(深色 Holo)主题，直接用会把 CardView
        // 解析成黑底——包一层 App 主题的 ContextThemeWrapper 再建 Dialog/inflate。
        var themed = context
        try {
            val style = context.resources
                .getIdentifier("AppTheme", "style", context.packageName)
            if (style != 0) themed = android.view.ContextThemeWrapper(context, style)
        } catch (ignored: Throwable) { }
        val dialog = Dialog(themed)
        // v83：requestFeature 必须在 setContentView 之前（v81 顺序反了 → 点分享闪退）。
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        val layout = themed.resources
            .getIdentifier("dialog_tip_0", "layout", themed.packageName)
        if (layout != 0) {
            val view = LayoutInflater.from(themed).inflate(layout, null as ViewGroup?)
            dialog.setContentView(view)
            // v84：隐藏整个 logo 区域，避免留下圆形底座和顶部空位。
            val logo = view.findViewById<View>(id(themed, "rl_logo"))
            if (logo != null) (logo.parent as View).visibility = View.GONE
            // v86：圆角改由共享布局 XML 提供（cardCornerRadius=14dip，App 全部 dialog_tip 卡片统一）。
            // v86：内容上边距 = 按钮行下边距（上下对称）。
            val body = view.findViewById<View>(id(themed, "ll_sub_contaner"))
            var topPad = dip(themed, 22)
            try {
                val okView = view.findViewById<TextView>(id(themed, "tv_ok"))
                if (okView != null && okView.parent is LinearLayout) {
                    topPad = ((okView.parent as LinearLayout).layoutParams
                        as LinearLayout.LayoutParams).bottomMargin
                }
            } catch (ignored: Throwable) { }
            if (body != null) {
                body.setPadding(body.paddingLeft, topPad,
                    body.paddingRight, body.paddingBottom)
            }
            // v87：布局完成后再按按钮行内文字实际位置精调（行高 x130、文字居中，
            // margin 相等时视觉并不相等——加上行内空白补偿才是像素级对称）。
            calibrate(view, body, null, 0)
            // v250：夜间把原生卡片刷成深色（宿主是普通 Activity，uiMode 不随 App 夜间变）
            if (isNight(context)) nightSkin(view, themed)
        } else {
            // 布局缺失兜底：极简白卡
            val box = LinearLayout(themed)
            box.orientation = LinearLayout.VERTICAL
            box.setPadding(dip(themed, 24), dip(themed, 24), dip(themed, 24), dip(themed, 24))
            box.setBackgroundColor(Color.WHITE)
            dialog.setContentView(box)
        }
        val window = dialog.window
        if (window != null) {
            window.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(0))
            val params = window.attributes
            params.gravity = Gravity.CENTER
            window.attributes = params
        }
        dialog.setCancelable(true)
        return dialog
    }

    private fun id(context: Context, name: String): Int {
        return context.resources.getIdentifier(name, "id", context.packageName)
    }

    private fun drawable(context: Context, name: String): Int {
        return context.resources.getIdentifier(name, "drawable", context.packageName)
    }

    private fun color(context: Context, name: String, fallback: Int) = GwRes.color(context, name, fallback)

    /**
     * v87：布局完成后按按钮行内文字的实际位置做像素级对称校准。
     * 按钮行文字垂直居中在高 x130 的行内，仅靠 margin 对称时视觉差约半行空白。
     * - body != null：内容上边距 = 按钮 margin 下边距 + 行内空白（=「取消」文字到卡片底）。
     * - title != null：标题下间距 = rowGap + 按钮 margin 上边距 + 行内空白（=「选项→取消文字」视觉距离）。
     */
    private fun calibrate(root: View?, body: View?, title: TextView?, rowGap: Int) {
        val target = root ?: return
        target.post(object : Runnable {
            override fun run() {
                try {
                    val ok = target.findViewById<TextView>(id(target.context, "tv_ok"))
                    if (ok == null || ok.parent !is View) return
                    val btnRow = ok.parent as View
                    val lp = btnRow.layoutParams as LinearLayout.LayoutParams
                    val fm = ok.paint.fontMetrics
                    val textH = Math.ceil((fm.bottom - fm.top).toDouble()).toInt()
                    val inner = Math.max(0, (btnRow.height - textH) / 2)
                    if (body != null) {
                        body.setPadding(body.paddingLeft, lp.bottomMargin + inner,
                            body.paddingRight, body.paddingBottom)
                    }
                    if (title != null
                        && title.layoutParams is LinearLayout.LayoutParams) {
                        val tp = title.layoutParams as LinearLayout.LayoutParams
                        tp.bottomMargin = rowGap + lp.topMargin + inner
                        title.layoutParams = tp
                    }
                } catch (ignored: Throwable) { }
            }
        })
    }

    private fun dip(context: Context, value: Int): Int {
        return Math.round(value * context.resources.displayMetrics.density)
    }

    /** 主题选择回调（v242：主题 + 是否加落款）。 */
    interface ThemeChoice {
        fun onChoice(theme: String, seal: Boolean)
    }
}
