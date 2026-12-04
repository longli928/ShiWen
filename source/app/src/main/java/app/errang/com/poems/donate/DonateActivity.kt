package app.errang.com.poems.donate

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import app.errang.com.poems.main.activity.base.BaseActivity

/**
 * 友情捐赠页（jadx: donate/DonateActivity.java，M1-batch2 桩，M7 落地）。
 */
class DonateActivity : BaseActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this)
        root.layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )
        root.orientation = LinearLayout.VERTICAL
        root.gravity = Gravity.CENTER
        val title = TextView(this)
        title.text = "友情捐赠"
        title.textSize = 22f
        root.addView(title)
        setContentView(root)
    }

    companion object {
        /** 原静态 a(Context)。 */
        @JvmStatic
        fun start(context: Context) {
            context.startActivity(Intent(context, DonateActivity::class.java))
        }
    }
}
