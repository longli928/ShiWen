package app.errang.com.poems.gateway

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import java.io.File
import java.io.FileOutputStream
import java.io.IOException

/**
 * 头像裁剪页：深色全屏，中央固定 1:1 取景框；拖动平移、双指缩放，
 * 取景框始终被图片覆盖（无法裁到图外）。确定后输出正方形 JPEG 到缓存文件，
 * 通过 result extra "path" 回传登录页上传。
 *
 * 调用方：LoginActivity（选图后 startActivityForResult，EXTRA_SOURCE 传入原图 URI；
 * 回传 EXTRA_PATH 缓存文件路径）；解码/压缩由 AvatarUpload 提供。
 */
class AvatarCropActivity : Activity(), View.OnClickListener {

    private var cropView: CropView? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val launched = intent
        val raw: String? = if (launched == null) null else launched.getStringExtra(EXTRA_SOURCE)
        if (raw == null || raw.length == 0) {
            finish()
            return
        }
        // 解码移后台——相机原图（2048 边采样）在 onCreate 主线程解码会卡顿/ANR。
        // 先铺深色底防白屏闪烁，完成后回主线程搭建裁剪 UI。
        val loading = View(this)
        loading.setBackgroundColor(0xff1f1f1f.toInt())
        setContentView(loading)
        val source = raw
        Thread(Runnable {
            val bitmap: Bitmap? = try {
                AvatarUpload.decodeOriented(
                    this@AvatarCropActivity, Uri.parse(source), DECODE_SIDE
                )
            } catch (failure: IOException) {
                null
            }
            val ready = bitmap
            runOnUiThread(Runnable {
                if (isFinishing) {
                    ready?.recycle()
                } else if (ready == null) {
                    GwToast.show(this@AvatarCropActivity, "无法读取所选图片。")
                    finish()
                } else {
                    setContentView(buildUi(ready))
                }
            })
        }, "cp-avatar-decode").start()
    }

    private fun buildUi(source: Bitmap): View {
        val font = LoginEntry.appFont(this)
        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setBackgroundColor(0xff1f1f1f.toInt())

        val statusBar = View(this)
        statusBar.setBackgroundColor(0xff141414.toInt())
        statusBar.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, statusBarHeight()
        )
        root.addView(statusBar)

        val bar = LinearLayout(this)
        bar.orientation = LinearLayout.HORIZONTAL
        bar.gravity = Gravity.CENTER_VERTICAL
        bar.setBackgroundColor(0xff141414.toInt())
        bar.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(50)
        )

        bar.addView(
            barText("取消", "cancel", 0xffb9b9b9.toInt(), font),
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
        )

        val title = TextView(this)
        title.text = "裁剪头像"
        title.setTextColor(0xffffffff.toInt())
        title.typeface = font
        title.gravity = Gravity.CENTER
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f)
        bar.addView(
            title,
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1.6f)
        )

        val confirm = barText("确 定", "confirm", 0xffcead53.toInt(), font)
        confirm.paint.isFakeBoldText = true
        bar.addView(
            confirm,
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
        )
        root.addView(bar)

        val stage = FrameLayout(this)
        stage.setBackgroundColor(0xff1f1f1f.toInt())
        cropView = CropView(this, source)
        stage.addView(
            cropView,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
            )
        )
        root.addView(
            stage,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        )
        return root
    }

    private fun barText(label: String, tag: String, color: Int, font: Typeface?): TextView {
        val view = TextView(this)
        view.text = label
        view.tag = tag
        view.setOnClickListener(this)
        view.setTextColor(color)
        view.typeface = font
        view.gravity = Gravity.CENTER
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
        return view
    }

    override fun onClick(view: View) {
        val tag = view.tag.toString()
        if ("cancel" == tag) {
            finish()
            return
        }
        if ("confirm" == tag) confirm()
    }

    /** 裁剪 → 压缩 → 缓存文件 → 回传路径。 */
    private fun confirm() {
        try {
            val square = cropView!!.crop()
            val jpeg = AvatarUpload.squareJpeg(square)
            val output = File(cacheDir, "cp_avatar_crop.jpg")
            val out = FileOutputStream(output)
            try {
                out.write(jpeg)
            } finally {
                out.close()
            }
            val result = Intent()
            result.putExtra(EXTRA_PATH, output.absolutePath)
            setResult(RESULT_OK, result)
            finish()
        } catch (failure: IOException) {
            GwToast.show(this, "裁剪失败，请重试。")
        }
    }

    /** 拖动 + 双指缩放的 1:1 取景裁切控件（API 14 可用）。 */
    class CropView(context: Context, private val source: Bitmap) : View(context) {
        private val bitmapPaint = Paint(Paint.FILTER_BITMAP_FLAG)
        private val dimPaint = Paint()
        private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val matrix = Matrix()
        private val scaleDetector: ScaleGestureDetector
        private var scale = 1f
        private var transX = 0f
        private var transY = 0f
        private var minScale = 1f
        private var windowLeft = 0f
        private var windowTop = 0f
        private var windowSide = 0f
        private var lastX = 0f
        private var lastY = 0f

        init {
            this.dimPaint.setColor(0xb3000000.toInt())
            this.borderPaint.setColor(0xffffffff.toInt())
            this.borderPaint.setStrokeWidth(
                Math.max(2f, context.resources.displayMetrics.density)
            )
            this.borderPaint.setStyle(Paint.Style.STROKE)
            this.scaleDetector = ScaleGestureDetector(
                context,
                object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
                    override fun onScale(detector: ScaleGestureDetector): Boolean {
                        val next = clampScale(scale * detector.scaleFactor)
                        val focusX = detector.focusX
                        val focusY = detector.focusY
                        transX = focusX - (focusX - transX) * (next / scale)
                        transY = focusY - (focusY - transY) * (next / scale)
                        scale = next
                        clamp()
                        invalidate()
                        return true
                    }
                }
            )
        }

        private fun clampScale(value: Float): Float {
            return Math.min(Math.max(value, minScale), minScale * MAX_ZOOM_TIMES)
        }

        override fun onSizeChanged(width: Int, height: Int, oldW: Int, oldH: Int) {
            super.onSizeChanged(width, height, oldW, oldH)
            if (width <= 0 || height <= 0) return
            windowSide = Math.min(width, height) * WINDOW_RATIO
            windowLeft = (width - windowSide) / 2f
            windowTop = (height - windowSide) / 2f
            minScale = Math.max(windowSide / source.width, windowSide / source.height)
            scale = minScale
            center()
        }

        private fun center() {
            transX = windowLeft + (windowSide - source.width * scale) / 2f
            transY = windowTop + (windowSide - source.height * scale) / 2f
        }

        override fun onTouchEvent(event: MotionEvent): Boolean {
            scaleDetector.onTouchEvent(event)
            if (!scaleDetector.isInProgress) {
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        lastX = event.x
                        lastY = event.y
                    }
                    MotionEvent.ACTION_MOVE -> {
                        transX += event.x - lastX
                        transY += event.y - lastY
                        lastX = event.x
                        lastY = event.y
                        clamp()
                        invalidate()
                    }
                    else -> {}
                }
            }
            return true
        }

        /** 保证取景框始终落在图片内；不足处自动升缩放或贴边。 */
        private fun clamp() {
            var imageWidth = source.width * scale
            var imageHeight = source.height * scale
            if (imageWidth < windowSide || imageHeight < windowSide) {
                val need = Math.max(windowSide / imageWidth, windowSide / imageHeight)
                scale = clampScale(scale * need)
                imageWidth = source.width * scale
                imageHeight = source.height * scale
            }
            if (imageWidth <= windowSide) {
                transX = windowLeft + (windowSide - imageWidth) / 2f
            } else {
                if (transX > windowLeft) transX = windowLeft
                if (transX + imageWidth < windowLeft + windowSide) {
                    transX = windowLeft + windowSide - imageWidth
                }
            }
            if (imageHeight <= windowSide) {
                transY = windowTop + (windowSide - imageHeight) / 2f
            } else {
                if (transY > windowTop) transY = windowTop
                if (transY + imageHeight < windowTop + windowSide) {
                    transY = windowTop + windowSide - imageHeight
                }
            }
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            matrix.reset()
            matrix.setScale(scale, scale)
            matrix.postTranslate(transX, transY)
            canvas.drawBitmap(source, matrix, bitmapPaint)
            val right = windowLeft + windowSide
            val bottom = windowTop + windowSide
            canvas.drawRect(0f, 0f, width.toFloat(), windowTop, dimPaint)
            canvas.drawRect(0f, bottom, width.toFloat(), height.toFloat(), dimPaint)
            canvas.drawRect(0f, windowTop, windowLeft, bottom, dimPaint)
            canvas.drawRect(right, windowTop, width.toFloat(), bottom, dimPaint)
            canvas.drawRect(windowLeft, windowTop, right, bottom, borderPaint)
            val third = windowSide / 3f
            borderPaint.alpha = 120
            for (i in 1..2) {
                val x = windowLeft + third * i
                canvas.drawLine(x, windowTop, x, bottom, borderPaint)
                val y = windowTop + third * i
                canvas.drawLine(windowLeft, y, right, y, borderPaint)
            }
            borderPaint.alpha = 255
        }

        /** 取景框当前内容 → 正方形位图。 */
        fun crop(): Bitmap {
            val inverse = 1f / scale
            val rawX = (windowLeft - transX) * inverse
            val rawY = (windowTop - transY) * inverse
            var side = Math.round(windowSide * inverse)
            var x = Math.round(rawX)
            var y = Math.round(rawY)
            x = Math.max(0, Math.min(x, source.width - 1))
            y = Math.max(0, Math.min(y, source.height - 1))
            side = Math.min(side, Math.min(source.width - x, source.height - y))
            if (side <= 0) side = 1
            return Bitmap.createBitmap(source, x, y, side, side)
        }

        companion object {
            private const val MAX_ZOOM_TIMES = 6f
            private const val WINDOW_RATIO = 0.82f
        }
    }

    private fun statusBarHeight(): Int {
        try {
            val id = resources.getIdentifier("status_bar_height", "dimen", "android")
            if (id != 0) return resources.getDimensionPixelSize(id)
        } catch (ignored: Throwable) {
            // 退回默认估值。
        }
        return dp(24)
    }

    private fun dp(value: Int): Int {
        return Math.round(value * resources.displayMetrics.density)
    }

    companion object {
        const val EXTRA_SOURCE = "source"
        const val EXTRA_PATH = "path"
        private const val DECODE_SIDE = 2048
    }
}
