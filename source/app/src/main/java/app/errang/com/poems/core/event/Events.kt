package app.errang.com.poems.core.event

import app.errang.com.poems.data.model.FavoriteItem

/**
 * 全 App 事件定义（jadx: main 等目录下 a~e 五个事件类 + poems/model/a/a.java 的 EventBus 事件类集合）。
 * 事件载荷字段与原版一一对应，原单字母方法（a、b）语义化。
 */

/** jadx: main/d/a/c.java——夜间模式切换（SettingSystemActivity 发，MainActivity 收）。 */
data class NightModeEvent(val isNight: Boolean)

/** jadx: main/d/a/d.java——列表滚动（tag+dy+velocity，列表 Fragment 发，MainActivity 收以收展 FAB）。 */
data class ScrollEvent(
    val tag: String,
    val dy: Int,
    val velocity: Int,
    /** v213：true = 手指抬起（该浮现 FAB）；false = 滑动进行中（该隐藏 FAB）。 */
    val touchUp: Boolean = false
)

/** jadx: main/d/a/a.java——收藏状态变更（详情页发，列表 Fragment 收）。 */
data class FavoriteChangedEvent(val isFavorite: Boolean, val item: FavoriteItem?)

/** jadx: main/d/a/b.java——筛选条件变更（FilterActivity 发，三个列表 Fragment 收）。 */
data class FilterChangedEvent(val value: String)

/** jadx: main/d/a/e.java——阅读设置变更（SettingReadActivity 发，阅读相关 Fragment 收）。 */
class ReadSettingsChangedEvent

/** jadx: poems/model/a/a.java——AppBar 偏移（MainActivity 发，诗文/典籍 Fragment 收）。 */
data class AppBarOffsetEvent(val offset: Int)
