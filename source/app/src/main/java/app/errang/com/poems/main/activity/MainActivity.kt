package app.errang.com.poems.main.activity

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.viewpager.widget.ViewPager
import app.errang.com.poems.core.event.EventHub
import app.errang.com.poems.core.event.NightModeEvent
import app.errang.com.poems.core.event.ScrollEvent
import app.errang.com.poems.core.setting.AppSettings
import app.errang.com.poems.donate.DonateActivity
import app.errang.com.poems.gateway.AgreementGate
import app.errang.com.poems.gateway.DrawerAccount
import app.errang.com.poems.gateway.LoginEntry
import app.errang.com.poems.main.activity.base.BaseActivity
import app.errang.com.poems.main.home.HomePageAdapter
import app.errang.com.poems.main.home.HomePageAdapter.Companion.MODE_BOOKS
import app.errang.com.poems.main.home.HomePageAdapter.Companion.MODE_POEMS
import app.errang.com.poems.main.home.HomeShell
import app.errang.com.poems.poems.ui.PoemsListFragment
import app.errang.com.poems.poems.ui.SentenceListFragment
import app.errang.com.poems.screenlocker.activity.LockScreenSettingActivity
import app.zengpu.com.utilskit.widget.ToastUtils
import com.ShiWen.R
import kotlin.math.abs

class MainActivity : BaseActivity() {
    private var mode by mutableStateOf(MODE_POEMS)
    private var poemTab by mutableIntStateOf(0)
    private var bookTab by mutableIntStateOf(0)
    private var draggingList by mutableStateOf(false)
    private lateinit var account: MutableState<DrawerAccount>
    private lateinit var poems: HomePageAdapter
    private lateinit var books: HomePageAdapter
    private lateinit var poemPager: ViewPager
    private lateinit var bookPager: ViewPager
    private val currentAdapter get() = if (mode == MODE_POEMS) poems else books
    private val currentTab get() = if (mode == MODE_POEMS) poemTab else bookTab
    private var lastBack = 0L
    private val touchSlop by lazy { ViewConfiguration.get(this).scaledTouchSlop }

    private val nightHandler: (NightModeEvent) -> Unit = {
        AppCompatDelegate.setDefaultNightMode(if (it.isNight) AppCompatDelegate.MODE_NIGHT_YES else AppCompatDelegate.MODE_NIGHT_NO)
        recreate()
        SettingSystemActivity.start(this)
    }
    private val scrollHandler: (ScrollEvent) -> Unit = {
        if (it.tag == currentAdapter.getPageTag(currentTab)) {
            if (it.touchUp) draggingList = false else if (abs(it.dy) > touchSlop) draggingList = true
        }
    }

    @Suppress("DEPRECATION")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.clearFlags(WindowManager.LayoutParams.FLAG_TRANSLUCENT_STATUS)
        window.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS)
        window.statusBarColor = if (Build.VERSION.SDK_INT < 23 && !AppSettings.isNightMode) 0x90000000.toInt() else Color.TRANSPARENT
        if (Build.VERSION.SDK_INT >= 28) window.attributes = window.attributes.apply {
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        if (Build.VERSION.SDK_INT >= 29) window.isStatusBarContrastEnforced = false
        poems = HomePageAdapter(supportFragmentManager, MODE_POEMS)
        books = HomePageAdapter(supportFragmentManager, MODE_BOOKS)
        mode = savedInstanceState?.getString("home.mode") ?: MODE_POEMS
        poemTab = savedInstanceState?.getInt("home.poemTab") ?: 0
        bookTab = savedInstanceState?.getInt("home.bookTab") ?: 0
        account = mutableStateOf(DrawerAccount.read(this))
        AppSettings.isFirstIn = false
        EventHub.register(NightModeEvent::class.java, nightHandler)
        EventHub.register(ScrollEvent::class.java, scrollHandler)
        setContent {
            HomeShell(
                mode = mode, tabs = currentAdapter.titles, selected = currentTab,
                account = account.value, showActions = currentTab != 0 && !draggingList,
                onTab = ::selectTab, onDrawerItem = ::navigate, onAccount = { LoginEntry.open(this) },
                onSearch = { SearchActivity.start(this, currentAdapter.getPageTag(currentTab)) },
                onFilter = { FilterActivity.start(this, currentAdapter.getPageTag(currentTab)) },
                onBack = ::exitOnSecondBack
            ) { modifier ->
                AndroidView(modifier = modifier, factory = {
                    layoutInflater.inflate(R.layout.activity_main, null).also { root ->
                        poemPager = root.findViewById(R.id.poem_viewpager)
                        bookPager = root.findViewById(R.id.book_viewpager)
                        bindPager(poemPager, poems, MODE_POEMS, poemTab)
                        bindPager(bookPager, books, MODE_BOOKS, bookTab)
                    }
                }, update = {
                    poemPager.visibility = if (mode == MODE_POEMS) View.VISIBLE else View.GONE
                    bookPager.visibility = if (mode == MODE_BOOKS) View.VISIBLE else View.GONE
                })
            }
        }
        requestBaselinePermissions(arrayOf(android.Manifest.permission.INTERNET,
            android.Manifest.permission.READ_EXTERNAL_STORAGE, android.Manifest.permission.WRITE_EXTERNAL_STORAGE)) { _, _ -> }
        AgreementGate.check(this)
    }

    private fun bindPager(pager: ViewPager, adapter: HomePageAdapter, pagerMode: String, initial: Int) {
        pager.adapter = adapter
        pager.offscreenPageLimit = adapter.count
        pager.setCurrentItem(initial, false)
        pager.addOnPageChangeListener(object : ViewPager.SimpleOnPageChangeListener() {
            override fun onPageSelected(position: Int) {
                if (pagerMode == MODE_POEMS) poemTab = position else bookTab = position
                if (mode == pagerMode) draggingList = false
                // v320：切到诗文/章句列表 Tab 时，目标页条目标错峰滑入（1.5s 内完成）。
                if (pagerMode == MODE_POEMS) {
                    when (val page = adapter.getItem(position)) {
                        is PoemsListFragment -> page.playRevealAnimation()
                        is SentenceListFragment -> page.playRevealAnimation()
                    }
                }
            }
        })
    }

    private fun selectTab(index: Int) {
        val pager = if (mode == MODE_POEMS) poemPager else bookPager
        pager.setCurrentItem(index, true)
        if (mode == MODE_POEMS) {
            when (val page = poems.getItem(index)) {
                is PoemsListFragment -> page.scrollToTopFast()
                is SentenceListFragment -> page.scrollToTopFast()
            }
        }
    }

    private fun navigate(id: Int) {
        draggingList = false
        when (id) {
            R.id.nav_poems -> mode = MODE_POEMS
            R.id.nav_books -> mode = MODE_BOOKS
            R.id.nav_favorities -> FavoriteActivity.start(this)
            R.id.nav_lockscreen -> LockScreenSettingActivity.start(this)
            R.id.nav_dict -> DictionaryActivity.start(this)
            R.id.nav_seting -> SettingSystemActivity.start(this)
            R.id.nav_help -> IndicatorActivity.start(this)
            R.id.nav_donate -> DonateActivity.start(this)
        }
    }

    private fun exitOnSecondBack() {
        val now = SystemClock.elapsedRealtime()
        if (lastBack != 0L && now - lastBack <= 2000) finish() else {
            lastBack = now
            ToastUtils.show(this, "再按一次退出古诗文")
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString("home.mode", mode)
        outState.putInt("home.poemTab", poemTab)
        outState.putInt("home.bookTab", bookTab)
        super.onSaveInstanceState(outState)
    }

    override fun onResume() {
        super.onResume()
        account.value = DrawerAccount.read(this)
        WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars = !AppSettings.isNightMode
    }

    override fun onDestroy() {
        EventHub.unregister(NightModeEvent::class.java, nightHandler)
        EventHub.unregister(ScrollEvent::class.java, scrollHandler)
        super.onDestroy()
    }

    companion object {
        @JvmStatic fun start(context: Context) = context.startActivity(Intent(context, MainActivity::class.java))
    }
}
