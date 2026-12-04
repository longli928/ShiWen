package app.errang.com.poems.gateway

import android.content.Context
import android.widget.ImageView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import app.errang.com.poems.main.home.HomePageAdapter.Companion.MODE_BOOKS
import app.errang.com.poems.main.home.HomePageAdapter.Companion.MODE_POEMS
import app.zengpu.com.utilskit.utils.AppInfo
import app.zengpu.com.utilskit.utils.DateUtils
import com.ShiWen.R
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeChild
import java.util.Date

data class DrawerAccount(val loggedIn: Boolean, val label: String, val avatar: String) {
    companion object {
        fun read(context: Context): DrawerAccount {
            if (TokenStore.token(context).isEmpty()) {
                return DrawerAccount(false, "v${AppInfo.getVersionName(context) ?: "1.3.2"}", "")
            }
            val label = TokenStore.name(context).ifEmpty { TokenStore.email(context) }.ifEmpty { "已登录" }
            return DrawerAccount(true, label, TokenStore.avatar(context))
        }
    }
}

private data class DrawerOption(val id: Int, val name: String, val icon: Int)

private val options = listOf(
    DrawerOption(R.id.nav_poems, "诗文列表", R.mipmap.icon_menu_poem),
    DrawerOption(R.id.nav_books, "典籍列表", R.mipmap.icon_menu_book),
    DrawerOption(R.id.nav_favorities, "我的收藏", R.mipmap.icon_menu_favorite),
    DrawerOption(R.id.nav_lockscreen, "诗笺锁屏", R.mipmap.icon_menu_lock),
    DrawerOption(R.id.nav_dict, "文言词典", R.mipmap.icon_menu_dict),
    DrawerOption(R.id.nav_seting, "系统设置", R.mipmap.icon_menu_setting),
    DrawerOption(R.id.nav_help, "阅读引导", R.mipmap.icon_menu_help),
    DrawerOption(R.id.nav_donate, "友情捐赠", R.mipmap.icon_menu_donate)
)

@Suppress("DEPRECATION")
@Composable
fun HomeDrawerContent(mode: String, account: DrawerAccount, haze: HazeState?, width: Dp,
    onSelect: (Int) -> Unit, onAccount: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val edge = RoundedCornerShape(topEnd = 18.dp, bottomEnd = 18.dp)
    val night = colors.surface.luminance() < .5f
    val frost = remember(night) { Brush.linearGradient(if (night) listOf(
        Color(0xDB1F3B39), Color(0xD9193533), Color(0xDE24423E)
    ) else listOf(Color(0xE4DCEFEA), Color(0xE0D3E9E3), Color(0xE6E2F2EE))) }
    val headerFrost = remember(night) { Brush.verticalGradient(if (night) listOf(
        Color(0xDB2A4743), Color(0xD91E3835)
    ) else listOf(Color(0xE8DFF0EB), Color(0xE4D6EBE5))) }
    val readingVeil = if (night) Color(0xCC1E3734) else Color(0xD4E7F4F0)
    val selectedVeil = colorResource(R.color.home_glass_feedback).compositeOver(readingVeil)
    val ink = if (night) Color(0xFFF1F4F2) else Color(0xFF202A27)
    val rim = remember(night) { Brush.linearGradient(listOf(Color.White.copy(alpha = if (night) .37f else .88f),
        Color(0xFF8DAAA5).copy(alpha = .38f), Color(0xFF739096).copy(alpha = if (night) .56f else .44f))) }
    val selectedId = when (mode) { MODE_POEMS -> R.id.nav_poems; MODE_BOOKS -> R.id.nav_books; else -> 0 }
    val glass = if (haze != null) Modifier.hazeChild(haze, shape = edge) else Modifier
    Column(Modifier.width(width).fillMaxHeight().then(glass).clip(edge)
        .background(frost).border(1.dp, rim, edge)
        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Start + WindowInsetsSides.Vertical))
        .verticalScroll(rememberScrollState()).padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Column(Modifier.fillMaxWidth().heightIn(min = 64.dp).background(headerFrost)
            .clickable(role = Role.Button, onClickLabel = "打开账户", onClick = onAccount)
            .semantics { contentDescription = "账户，${account.label}" }.padding(horizontal = 2.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            if (account.loggedIn) {
                key(account.avatar, account.label) {
                    AndroidView(factory = { context -> ImageView(context).apply {
                        AvatarKit.into(this, account.avatar, account.label)
                    } }, modifier = Modifier.size(38.dp))
                }
            } else {
                Image(painterResource(R.mipmap.ic_gsw_black), null, Modifier.size(44.dp, 34.dp)
                    .background(Color(0xFFFDFBF8), RoundedCornerShape(7.dp)).padding(3.dp), contentScale = ContentScale.Fit)
            }
            Spacer(Modifier.height(4.dp))
            Text(account.label,
                Modifier.clearAndSetSemantics {}, color = ink, fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium,
                maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
        }
        Divider(color = colors.onSurface.copy(alpha = .20f))
        options.forEach { option ->
            if (option.id == R.id.nav_donate && !DateUtils.isAfterNow(Date(119, 8, 31))) return@forEach
            if (option.id == R.id.nav_dict) {
                Divider(color = colors.onSurface.copy(alpha = .20f))
                Text("工具", Modifier.fillMaxWidth().background(readingVeil).padding(start = 16.dp, top = 8.dp, bottom = 4.dp),
                    color = ink, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            }
            val active = option.id == selectedId
            Row(Modifier.fillMaxWidth().heightIn(min = 60.dp)
                .background(if (active) selectedVeil else readingVeil)
                .clickable(role = Role.Button, onClickLabel = "打开${option.name}") { onSelect(option.id) }
                .semantics { contentDescription = option.name; if (active) selected = true }
                .padding(horizontal = 14.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                // 原图的书法在 RGB 通道；按透明度统一着色会把八枚图章画成同一块实色。
                Image(painterResource(option.icon), null, Modifier.size(32.dp), contentScale = ContentScale.Fit)
                Text(option.name, Modifier.weight(1f).clearAndSetSemantics {}, color = ink,
                    fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.Medium)
            }
        }
    }
}
