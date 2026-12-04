package app.errang.com.poems.main.home

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.errang.com.poems.core.event.AppBarOffsetEvent
import app.errang.com.poems.core.event.EventHub
import app.errang.com.poems.core.setting.AppSettings
import app.errang.com.poems.gateway.DrawerAccount
import app.errang.com.poems.gateway.HomeDrawerContent
import com.ShiWen.R
import dev.chrisbanes.haze.HazeDefaults
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.haze
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

private val titleHeight = 52.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeShell(
    mode: String, tabs: List<String>, selected: Int, account: DrawerAccount, showActions: Boolean,
    onTab: (Int) -> Unit, onDrawerItem: (Int) -> Unit, onAccount: () -> Unit,
    onSearch: () -> Unit, onFilter: () -> Unit, onBack: () -> Unit,
    content: @Composable (Modifier) -> Unit
) {
    val night = AppSettings.isNightMode
    val surface = colorResource(R.color.colorPrimary)
    val ink = colorResource(R.color.color_poem_title)
    val gold = colorResource(R.color.colorAccent)
    val scheme = (if (night) darkColorScheme() else lightColorScheme()).copy(
        primary = gold, onPrimary = Color(0xFF302911), background = surface, onBackground = ink,
        surface = surface, onSurface = ink, onSurfaceVariant = colorResource(R.color.color_poem_content),
        secondaryContainer = lerp(surface, gold, if (night) .23f else .19f), onSecondaryContainer = ink
    )
    MaterialTheme(colorScheme = scheme) {
        val drawer = rememberDrawerState(DrawerValue.Closed)
        val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
        val scope = rememberCoroutineScope()
        val drawerVisible = drawer.isOpen || drawer.targetValue == DrawerValue.Open || drawer.isAnimationRunning
        var expanded by remember(mode, selected, showActions) { mutableStateOf(false) }
        val openDrawer: () -> Unit = { expanded = false; scope.launch { drawer.open() } }
        val closeDrawer: () -> Unit = { scope.launch { drawer.close() } }
        val collapse = rememberSaveable(mode) { mutableFloatStateOf(0f) }
        val topBarPx = remember { mutableIntStateOf(0) }
        LaunchedEffect(mode, selected) {
            snapshotFlow { collapse.floatValue == 0f }.collect { fullyOpen ->
                EventHub.post(AppBarOffsetEvent(if (fullyOpen) 0 else -1))
            }
        }
        CompactModalDrawer(
            drawer = drawer,
            scrimColor = if (night) Color.Black.copy(alpha = .18f) else Color(0xFF443E33).copy(alpha = .09f),
            modifier = Modifier.pointerInput(drawer, expanded, rtl) {
                // 只从起始边缘拉出抽屉，页面中间的横滑仍交给 ViewPager。
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    val fromEdge = if (rtl) size.width - down.position.x else down.position.x
                    if (!drawer.isClosed || expanded || fromEdge > 28.dp.toPx()) return@awaitEachGesture
                    do {
                        val p = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: break
                        val delta = p.position - down.position
                        if (abs(delta.y) > viewConfiguration.touchSlop && abs(delta.y) >= abs(delta.x)) break
                        if (abs(delta.x) > viewConfiguration.touchSlop && abs(delta.x) > abs(delta.y)) {
                            if ((if (rtl) -delta.x else delta.x) > 0f) {
                                p.consume()
                                openDrawer()
                            }
                            break
                        }
                    } while (p.pressed)
                }
            },
            drawerContent = { width, haze ->
                HomeDrawerContent(mode, account, haze, width,
                    { closeDrawer(); onDrawerItem(it) }, { closeDrawer(); onAccount() })
            }
        ) {
            BackHandler {
                when {
                    drawerVisible -> closeDrawer()
                    expanded -> expanded = false
                    else -> onBack()
                }
            }
            Scaffold(
                modifier = Modifier.pointerInput(collapse, drawerVisible, expanded) {
                    if (drawerVisible || expanded) return@pointerInput
                    val distance = titleHeight.toPx()
                    val slop = viewConfiguration.touchSlop
                    coroutineScope {
                        var settle: Job? = null
                        var settlingTo = 0f
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                            if (down.position.y < topBarPx.intValue) return@awaitEachGesture
                            val interrupted = if (settle?.isActive == true) settlingTo else null
                            settle?.cancel()
                            val drag = HomeHeaderDrag(down.position.x, down.position.y, slop, slop * .5f)
                            do {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                if (event.changes.size != 1) break
                                val p = event.changes.single()
                                if (p.id != down.id) break
                                val delta = drag.step(p.position.x, p.position.y)
                                if (delta != 0f) {
                                    collapse.floatValue = (collapse.floatValue + delta / distance).coerceIn(0f, 1f)
                                }
                            } while (p.pressed)
                            val target = drag.settleTarget ?: interrupted
                            if (target != null && target != collapse.floatValue) {
                                settlingTo = target
                                settle = launch {
                                    animate(collapse.floatValue, target, animationSpec = tween(160)) { value, _ ->
                                        collapse.floatValue = value
                                    }
                                }
                            }
                        }
                    }
                },
                containerColor = surface,
                contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal),
                topBar = {
                    Box(Modifier.fillMaxWidth().background(surface).clipToBounds().onSizeChanged { topBarPx.intValue = it.height }) {
                        HomeHeaderScenery(night, Modifier.matchParentSize())
                        Column(Modifier.fillMaxWidth().windowInsetsPadding(
                            WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))) {
                            val hidden by remember(collapse) { derivedStateOf { collapse.floatValue == 1f } }
                            if (!hidden) {
                                Row(Modifier.fillMaxWidth().clipToBounds().layout { measurable, constraints ->
                                    val row = measurable.measure(constraints)
                                    val lost = (row.height * collapse.floatValue).roundToInt()
                                    layout(row.width, row.height - lost) { row.place(0, -lost / 2) }
                                }.height(titleHeight).graphicsLayer {
                                    val visible = 1f - collapse.floatValue
                                    transformOrigin = TransformOrigin(if (rtl) 1f else 0f, .5f)
                                    scaleX = visible; scaleY = visible; alpha = visible
                                }.padding(start = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(onClick = openDrawer, modifier = Modifier.size(48.dp)) {
                                        Icon(Icons.Default.Menu, "打开导航抽屉", tint = ink)
                                    }
                                    Text(if (mode == HomePageAdapter.MODE_POEMS) "诗文" else "典籍",
                                        Modifier.padding(start = 8.dp), color = ink, style = MaterialTheme.typography.titleLarge,
                                        fontFamily = FontFamily.Serif, fontWeight = FontWeight.Medium, letterSpacing = 3.sp)
                                }
                            }
                            LiquidGlassTabs(tabs, selected, night, onTab)
                        }
                    }
                },
                floatingActionButton = {
                    val visibility = remember { Animatable(if (showActions) 1f else 0f) }
                    val actions = remember { Animatable(0f) }
                    LaunchedEffect(showActions) { visibility.animateTo(if (showActions) 1f else 0f) }
                    LaunchedEffect(expanded) { actions.animateTo(if (expanded) 1f else 0f, spring(dampingRatio = .82f)) }
                    if (showActions || visibility.value > .01f) {
                        Column(Modifier.navigationBarsPadding().graphicsLayer {
                            alpha = visibility.value.coerceIn(0f, 1f)
                            translationY = (1f - visibility.value) * 84.dp.toPx()
                        }, horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (expanded || actions.value > .01f) {
                                Column(Modifier.graphicsLayer {
                                    alpha = actions.value.coerceIn(0f, 1f)
                                    translationY = (1f - actions.value) * 30.dp.toPx()
                                }, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    ActionChip("筛选", R.drawable.ic_filter_list_black_24dp, expanded) { expanded = false; onFilter() }
                                    ActionChip("搜索", R.drawable.ic_search_black_24dp, expanded) { expanded = false; onSearch() }
                                }
                            }
                            FloatingActionButton(onClick = { if (showActions) expanded = !expanded }, shape = CircleShape,
                                containerColor = colorResource(R.color.ui_cyan_surface), contentColor = colorResource(R.color.ui_cyan_on_surface),
                                elevation = FloatingActionButtonDefaults.elevation(0.dp, 0.dp, 0.dp, 0.dp)) {
                                Icon(Icons.Default.Add, if (expanded) "收起操作" else "展开搜索和筛选",
                                    Modifier.graphicsLayer { rotationZ = 45f * actions.value })
                            }
                        }
                    }
                }
            ) { insets ->
                Box(Modifier.fillMaxSize().padding(insets).consumeWindowInsets(insets).clipToBounds()) {
                    content(Modifier.fillMaxSize().layout { measurable, limits ->
                        // 滑动中只移动/裁切列表窗口，不逐像素改变 ViewPager、列表和刷新控件的测量高度。
                        val title = titleHeight.roundToPx()
                        val fraction = collapse.floatValue
                        val extra = if (fraction == 0f) 0 else title - (title * fraction).roundToInt()
                        val page = measurable.measure(Constraints.fixed(limits.maxWidth, limits.maxHeight + extra))
                        layout(limits.maxWidth, limits.maxHeight) { page.place(0, 0) }
                    })
                    if (expanded) Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = .24f))
                        .clickable(remember { MutableInteractionSource() }, indication = null, onClickLabel = "收起操作") { expanded = false })
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CompactModalDrawer(drawer: DrawerState, scrimColor: Color, modifier: Modifier,
    drawerContent: @Composable (Dp, HazeState?) -> Unit, content: @Composable () -> Unit) {
    val haze = remember { HazeState() }
    BoxWithConstraints(modifier.fillMaxSize().clipToBounds()) {
        val width = minOf(maxWidth, DrawerDefaults.MaximumDrawerWidth) * .6f
        val screen = LocalDensity.current
        val travel = with(screen) { width.toPx() }
        val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
        val surface = MaterialTheme.colorScheme.surface
        // Material3 1.2.1 的关闭锚点写死为 360dp；只换算容器锚点，内容、触区和字体仍用真机密度。
        val anchors = remember(screen, width) {
            Density(screen.density * (width / DrawerDefaults.MaximumDrawerWidth), screen.fontScale)
        }
        val progress = remember(drawer, travel) {
            derivedStateOf {
                val x = drawer.currentOffset
                if (x.isFinite() && travel > 0f) (1f + x / travel).coerceIn(0f, 1f)
                else if (drawer.isOpen) 1f else 0f
            }
        }
        // Haze 0.6.2 不剔除屏外区域；抽屉未露出一个像素时不注册区域，让首页走普通绘制。
        val glassVisible by remember(progress, travel) { derivedStateOf { (progress.value * travel).roundToInt() > 0 } }
        CompositionLocalProvider(LocalDensity provides anchors) {
            ModalNavigationDrawer(drawerState = drawer, gesturesEnabled = drawer.isOpen || drawer.isAnimationRunning,
                scrimColor = scrimColor, drawerContent = {
                    CompositionLocalProvider(LocalDensity provides screen) {
                        // 原生锚点负责横向行程，额外的二次曲线只移动面板位置，模糊区域和触区随之移动。
                        Box(Modifier.offset {
                            val p = progress.value
                            IntOffset(0, (10.dp.toPx() * 4f * p * (1f - p)).roundToInt())
                        }) { drawerContent(width, if (glassVisible) haze else null) }
                    }
                }) {
                CompositionLocalProvider(LocalDensity provides screen) {
                    Box(Modifier.fillMaxSize().haze(haze, HazeDefaults.style(tint = colorResource(R.color.ui_cyan_surface).copy(alpha = .32f),
                        blurRadius = 24.dp, noiseFactor = .03f)).background(surface)) {
                        Box(Modifier.matchParentSize().graphicsLayer {
                            val p = progress.value
                            translationX = (if (rtl) -1f else 1f) * travel * .16f * p
                            translationY = -7.dp.toPx() * 4f * p * (1f - p)
                            scaleX = 1f - .018f * p; scaleY = scaleX
                            transformOrigin = TransformOrigin(if (rtl) 0f else 1f, 0f)
                        }) { content() }
                    }
                }
            }
        }
    }
}

@Composable
private fun ActionChip(label: String, icon: Int, enabled: Boolean, action: () -> Unit) {
    val night = AppSettings.isNightMode
    val water = colorResource(R.color.ui_cyan_surface)
    val ink = if (night) Color(0xFFE9F5F2) else colorResource(R.color.ui_cyan_on_surface)
    // 半透明淡青打底，上面再画与 Tab 同一套水纹和描边；不带阴影，避免下缘叠出深色。
    val veil = if (night) Color(0xCC263D3B) else water.copy(alpha = .58f)
    Row(Modifier.height(48.dp).clip(CircleShape).background(veil)
        .liquidGlassCapsule(MaterialTheme.colorScheme.surface, water, night)
        .clickable(enabled = enabled, onClick = action)
        .padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(painterResource(icon), null, Modifier.size(20.dp), tint = ink)
        Text(label, color = ink, fontSize = 15.sp, fontWeight = FontWeight.Medium)
    }
}
