package app.errang.com.poems.screenlocker.activity

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.Gravity
import android.view.WindowManager
import app.errang.com.poems.main.activity.base.BaseActivity

/** 保活占位 Activity（jadx 蓝本：screenlocker/activity/KeepAppAliveActivity.java）。 */
class KeepAppAliveActivity : BaseActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.setGravity(Gravity.TOP or Gravity.START)
        window.attributes.apply {
            y = 0
            x = 0
            height = 1
            width = 1
            alpha = 0f
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE)
    }

    companion object {
        /** 原静态 a(Context)。 */
        @JvmStatic
        fun start(context: Context) {
            val intent = Intent(context, KeepAppAliveActivity::class.java)
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        }
    }
}
