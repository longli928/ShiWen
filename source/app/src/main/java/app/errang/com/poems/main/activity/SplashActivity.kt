package app.errang.com.poems.main.activity

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.View
import android.view.animation.AlphaAnimation
import android.view.animation.Animation
import android.view.animation.ScaleAnimation
import android.widget.RelativeLayout
import android.widget.TextView
import app.errang.com.poems.core.setting.AppSettings
import app.errang.com.poems.gateway.SplashDate
import app.errang.com.poems.gateway.SplashPoem
import app.errang.com.poems.main.activity.base.BaseActivity
import app.zengpu.com.utilskit.widget.textView.VerticalTextView
import com.ShiWen.R

/**
 * 开屏页（v167 Smali 逐条还原）。
 *
 * 原版行为：logo 淡入 3000ms、根布局 1→1.05 缓慢放大 3000ms、日期/竖排诗句/落款
 * 延迟 1000ms 后 2000ms 淡入，4500ms 后按首启标记分流引导页/主页。
 * 诗句与日期分别来自 SplashPoem（今日诗词缓存）与 SplashDate（农历/公历）。
 */
class SplashActivity : BaseActivity() {

    private val handler = Handler(Looper.getMainLooper())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_splash)
        Log.e(TAG, "splash open (kotlin v320)")
        bindAndAnimate()
    }

    /** 原 n()：取词/取日期 + 三段动画 + 4500ms 后分流。 */
    private fun bindAndAnimate() {
        // 原 Q：低版本自绘状态栏在开屏页隐藏。
        customStatusBar?.visibility = View.INVISIBLE

        val poemView = findViewById<VerticalTextView>(R.id.tv_sentence)
        poemView.text = SplashPoem.text(this) { latest ->
            if (!isFinishing && !isDestroyed) poemView.text = latest
        }

        val logo = findViewById<RelativeLayout>(R.id.rl_logo)
        val logoFade = AlphaAnimation(0f, 1f).apply { duration = 3000L }
        logo.animation = logoFade
        logoFade.start()

        val root = findViewById<RelativeLayout>(R.id.rl_root)
        val rootScale = ScaleAnimation(
            1f, 1.05f, 1f, 1.05f,
            Animation.RELATIVE_TO_SELF, 0.5f,
            Animation.RELATIVE_TO_SELF, 0.5f
        ).apply {
            duration = 3000L
            fillAfter = true
        }
        root.animation = rootScale
        rootScale.start()

        val dateView = findViewById<TextView>(R.id.tv_date)
        dateView.text = SplashDate.text(this)
        val tipView = findViewById<TextView>(R.id.tv_app_tip)

        val delayedFade = AlphaAnimation(0f, 1f).apply {
            duration = 2000L
            startOffset = 1000L
        }
        dateView.animation = delayedFade
        poemView.animation = delayedFade
        tipView.animation = delayedFade
        delayedFade.start()

        handler.postDelayed({
            if (AppSettings.isFirstIn) {
                IndicatorActivity.start(this)
            } else {
                MainActivity.start(this)
            }
            finish()
        }, 4500L)
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        closeDatabase()
        super.onDestroy()
    }

    companion object {
        private const val TAG = "GwPage"
    }
}
