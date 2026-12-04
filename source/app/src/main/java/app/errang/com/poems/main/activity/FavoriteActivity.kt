package app.errang.com.poems.main.activity

import android.graphics.PorterDuff
import android.os.Build
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import android.widget.ImageView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.widget.Toolbar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.res.colorResource
import androidx.core.content.ContextCompat
import androidx.viewpager.widget.ViewPager
import app.errang.com.poems.core.setting.AppSettings
import app.errang.com.poems.data.db.FavoriteRepository
import app.errang.com.poems.data.model.FavoriteItem
import app.errang.com.poems.gateway.AiPoemStore
import app.errang.com.poems.gateway.HttpTransport
import app.errang.com.poems.gateway.LegacyAdapter
import app.errang.com.poems.gateway.PoetryApi
import app.errang.com.poems.gateway.TokenStore
import app.errang.com.poems.main.activity.base.BaseActivity
import app.errang.com.poems.main.favorite.FavoritePagerAdapter
import app.errang.com.poems.main.favorite.FavoriteSupport
import app.errang.com.poems.main.home.LiquidGlassTabs
import app.zengpu.com.utilskit.utils.SystemBarHelper
import app.zengpu.com.utilskit.widget.ToastUtils
import com.ShiWen.R
import java.io.File

/**
 * 收藏页（jadx 蓝本：main/activity/FavoriteActivity.java）。
 *
 * 三个 tab：云端收藏（type=1/2）/ 收藏的文字 / 本地收藏（type=3，AI 与未登录收藏）。
 * 打开时做一次云端收藏 -> 本地补插（未登录静默跳过）；「清理全部」按当前 tab 分流。
 */
class FavoriteActivity : BaseActivity() {

    private lateinit var toolbar: Toolbar
    private lateinit var viewPager: ViewPager
    private lateinit var tabs: ComposeView
    private lateinit var pagerAdapter: FavoritePagerAdapter
    /** v315：收藏页顶部 Tab 复用首页液态玻璃胶囊，选中项随 ViewPager 同步。 */
    private val tabIndex = mutableStateOf(0)

    /** 云端同步进行中（下拉刷新与打开页并发时复用同一次结果）。 */
    @Volatile
    private var syncingCloud = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_favorite)
        // 本地 AI 诗文仓目录注入（网关 FavoriteEntry.attach 的等价动作）。
        AiPoemStore.persistTo(File(filesDir, "ai_poems"))
        setupToolbar()
        setupPager()
        syncCloudFavorites(false)
    }

    /** 原 n()：标题栏、返回图标与低版本着色。 */
    private fun setupToolbar() {
        toolbar = findViewById(R.id.toolbar)
        findViewById<ImageView>(R.id.iv_status_bar).layoutParams.height =
            SystemBarHelper.getStatusBarHeight(this)
        setSupportActionBar(toolbar)
        // v315：setSupportActionBar 后同步 ActionBar 标题，避免左上角回落到应用名。
        supportActionBar?.title = "收藏"
        toolbar.title = "收藏"
        toolbar.setTitleTextColor(ContextCompat.getColor(this, R.color.color_poem_title))
        val backIcon = if (Build.VERSION.SDK_INT < 21) {
            R.drawable.ic_back_black_24dp
        } else {
            R.drawable.ic_arrow_back_black_24dp
        }
        toolbar.setNavigationIcon(backIcon)
        if (Build.VERSION.SDK_INT < 21) {
            toolbar.navigationIcon?.setColorFilter(
                ContextCompat.getColor(this, R.color.color_poem_title),
                PorterDuff.Mode.SRC_IN
            )
        }
        toolbar.setNavigationOnClickListener { finish() }
    }

    /** 原 o()：ViewPager + 3 个 tab，全部页面常驻（offscreenPageLimit=3）。 */
    private fun setupPager() {
        viewPager = findViewById(R.id.favorite_viewpager)
        tabs = findViewById(R.id.tabs)
        pagerAdapter = FavoritePagerAdapter(supportFragmentManager)
        viewPager.adapter = pagerAdapter
        viewPager.currentItem = 0
        viewPager.offscreenPageLimit = pagerAdapter.count
        // v315：顶部 Tab 与首页共用液态玻璃胶囊，点击切页、左右滑页回写选中项。
        tabs.setContent {
            val night = AppSettings.isNightMode
            MaterialTheme(
                colorScheme = (if (night) darkColorScheme() else lightColorScheme()).copy(
                    surface = colorResource(R.color.colorPrimary)
                )
            ) {
                LiquidGlassTabs(
                    pagerAdapter.titles.toList(), tabIndex.value, night
                ) { index -> viewPager.setCurrentItem(index, true) }
            }
        }
        viewPager.addOnPageChangeListener(object : ViewPager.OnPageChangeListener {
            override fun onPageScrolled(position: Int, positionOffset: Float, positionOffsetPixels: Int) {}
            override fun onPageSelected(position: Int) {
                tabIndex.value = position
                invalidateOptionsMenu()
            }

            override fun onPageScrollStateChanged(state: Int) {}
        })
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.menu_favorite, menu)
        return true
    }

    override fun onPrepareOptionsMenu(menu: Menu): Boolean {
        val enabled = if (::pagerAdapter.isInitialized) hasItems(viewPager.currentItem) else false
        menu.findItem(R.id.action_clear_all)?.isEnabled = enabled
        return super.onPrepareOptionsMenu(menu)
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId == R.id.action_clear_all) {
            confirmClearAll()
            return true
        }
        return super.onOptionsItemSelected(item)
    }

    /** 供各 Fragment 在数据变化后刷新菜单可用态。 */
    fun refreshMenuState() {
        invalidateOptionsMenu()
    }

    private fun hasItems(tab: Int): Boolean = when (tab) {
        0 -> pagerAdapter.poemFragment.hasItems()
        1 -> pagerAdapter.hanziFragment.hasItems()
        2 -> pagerAdapter.localFragment.hasItems()
        else -> false
    }

    /** 原「三思乃后行，君欲尽然删诸所藏焉？」确认框。 */
    private fun confirmClearAll() {
        AlertDialog.Builder(this)
            .setTitle("三思乃后行，君欲尽然删诸所藏焉？")
            .setPositiveButton("意已决") { _, _ -> clearCurrentTab() }
            .setNegativeButton("三思之", null)
            .show()
    }

    /** 原 clearByTab：0=清除云端/典籍收藏并清云端；1=清生字；2=清 type=3 本地收藏。 */
    private fun clearCurrentTab() {
        val tab = viewPager.currentItem
        Thread({
            val repository = FavoriteRepository(applicationContext)
            if (tab == 0) {
                // 仅清 type=1/2，type=3 本地收藏必须保留（第三个 tab）。
                repository.clearCloudFavorites()
                runOnUiThread { pagerAdapter.poemFragment.refresh() }
                clearCloudFavorites()
            } else if (tab == 1) {
                repository.clearDictChars()
                runOnUiThread { pagerAdapter.hanziFragment.refresh() }
            } else {
                FavoriteSupport.clearLocalFavorites(applicationContext)
                runOnUiThread { pagerAdapter.localFragment.refresh() }
            }
        }, "favorite-clear-tab").start()
    }

    /** 云端收藏逐条删除（未登录跳过；单条失败继续）。 */
    private fun clearCloudFavorites() {
        if (TokenStore.token(this).isEmpty()) return
        try {
            PoetryApi.auth = TokenStore.session(applicationContext)
            val api = PoetryApi(HttpTransport())
            val items = api.favorites().optJSONArray("favorites") ?: return
            for (i in 0 until items.length()) {
                val item = items.optJSONObject(i) ?: continue
                try {
                    api.removeFavorite(LegacyAdapter.text(item, "poemId"))
                } catch (_: Throwable) {
                    // 单条失败继续。
                }
            }
        } catch (_: Throwable) {
            // 云端不可达时本地已清理完成，静默。
        }
    }

    /** 供第一 tab（云端收藏）下拉刷新调用：同步云端收藏并在结束后回收刷新动画。 */
    fun syncFromCloud(onDone: (() -> Unit)?) {
        syncCloudFavorites(true, onDone)
    }

    /**
     * 网关 FavoriteEntry.syncCloudToLocal：以 GET /favorites/sync（全部收藏 + syncToken）
     * 为准补插本地 type=1；本地有而云端无的 cp: 条目先 POST /favorites 补传。
     * fromRefresh=true（下拉刷新）时补充提示；onDone 在任意结果后回调。
     */
    private fun syncCloudFavorites(fromRefresh: Boolean, onDone: (() -> Unit)? = null) {
        if (TokenStore.token(this).isEmpty()) {
            if (fromRefresh) {
                ToastUtils.show(this, "未登录，无云端收藏可同步。")
                onDone?.invoke()
            }
            return
        }
        if (syncingCloud) {
            onDone?.invoke()
            return
        }
        syncingCloud = true
        Thread({
            var added = 0
            var uploaded = 0
            var error: String? = null
            try {
                PoetryApi.auth = TokenStore.session(applicationContext)
                val api = PoetryApi(HttpTransport())
                val repository = FavoriteRepository(applicationContext)
                val data = api.favoritesSync()
                val rows = data.optJSONArray("favorites")
                val localRows = repository.listFavorites()

                // 云端 poemId 集合
                val serverIds = HashSet<String>()
                if (rows != null) {
                    for (i in 0 until rows.length()) {
                        val row = rows.optJSONObject(i) ?: continue
                        val poemId = LegacyAdapter.text(row, "poemId")
                        if (poemId.isNotEmpty()) serverIds.add(poemId)
                    }
                }

                // 本地已有键（兼容历史无 cp: 前缀的 type=1 条目）
                val localIds = HashSet<String>()
                val pendingUpload = ArrayList<FavoriteItem>()
                for (local in localRows) {
                    if (local.type != 1) continue
                    val key = local.typeIdStr ?: continue
                    val poemId = if (key.startsWith("cp:")) key.substring(3) else key
                    if (poemId.isEmpty() || !poemId.all { ch -> ch in '0'..'9' }) continue
                    localIds.add(poemId)
                    if (!serverIds.contains(poemId)) pendingUpload.add(local)
                }

                // 1) 本地有、云端无：POST /favorites 补传（失败保留本地，下次再试）
                for (local in pendingUpload) {
                    val key = local.typeIdStr ?: continue
                    val poemId = if (key.startsWith("cp:")) key.substring(3) else key
                    try {
                        api.addFavorite(poemId, local.name, local.author, local.dynasty)
                        uploaded++
                    } catch (_: Throwable) {
                        // 保留本地，等待下次同步。
                    }
                }

                // 2) 云端有、本地无：补插 type=1（cp:<poemId> 为本地键）
                if (rows != null) {
                    for (i in 0 until rows.length()) {
                        val row = rows.optJSONObject(i) ?: continue
                        val poemId = LegacyAdapter.text(row, "poemId")
                        if (poemId.isEmpty() || localIds.contains(poemId)) continue
                        val item = FavoriteItem()
                        item.name = LegacyAdapter.text(row, "poemTitle")
                        item.author = LegacyAdapter.text(row, "poemAuthor")
                        item.dynasty = LegacyAdapter.text(row, "poemDynasty")
                        item.cont = item.name
                        item.type = 1
                        item.typeId = 0
                        item.typeIdStr = "cp:$poemId"
                        if (repository.insert(item)) {
                            localIds.add(poemId)
                            added++
                        }
                    }
                }

                // 3) 记录 syncToken（多端同步游标）
                val syncToken = data.optString("syncToken", "")
                if (syncToken.isNotEmpty()) {
                    getSharedPreferences("favorite_sync", MODE_PRIVATE).edit()
                        .putString("sync_token_" + TokenStore.email(this), syncToken)
                        .apply()
                }
            } catch (failure: Throwable) {
                error = PoetryApi.userMessage(failure)
            }
            val newCount = added
            val uploadedCount = uploaded
            val failure = error
            runOnUiThread {
                syncingCloud = false
                if (failure != null) {
                    ToastUtils.show(this, failure)
                } else if (newCount > 0) {
                    ToastUtils.show(this, "已同步云端收藏（新增 $newCount 条）")
                } else if (uploadedCount > 0) {
                    ToastUtils.show(this, "已上传 $uploadedCount 条收藏到云端")
                } else if (fromRefresh) {
                    ToastUtils.show(this, "云端收藏已是最新")
                }
                if (newCount > 0) pagerAdapter.poemFragment.refresh()
                onDone?.invoke()
            }
        }, "favorite-cloud-sync").start()
    }

    companion object {
        /** 原静态 a(Context)。 */
        @JvmStatic
        fun start(context: android.content.Context) {
            context.startActivity(
                android.content.Intent(context, FavoriteActivity::class.java)
            )
        }
    }
}
