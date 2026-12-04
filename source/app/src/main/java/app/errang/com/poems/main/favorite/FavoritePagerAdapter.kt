package app.errang.com.poems.main.favorite

import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentManager
import androidx.fragment.app.FragmentPagerAdapter

/**
 * 收藏页 3 tab 适配器（jadx 蓝本：main/a/c.java，网关 FavoriteEntry.addTab3 合并）。
 *
 * 0=云端收藏（type=1/2），1=收藏的文字（本地 GuhanZi），2=本地收藏（type=3，
 * 含 AI 搜索收藏与未登录时的收藏）。
 */
class FavoritePagerAdapter(fragmentManager: FragmentManager) :
    FragmentPagerAdapter(fragmentManager, BEHAVIOR_RESUME_ONLY_CURRENT_FRAGMENT) {

    val poemFragment = FavoritePoemFragment()
    val hanziFragment = FavoriteHanziFragment()
    val localFragment = LocalFavoriteFragment()

    private val pages = arrayOf<Fragment>(poemFragment, hanziFragment, localFragment)
    val titles = arrayOf("云端收藏", "收藏的文字", "本地收藏")

    override fun getItem(position: Int): Fragment = pages[position]

    override fun getCount(): Int = pages.size

    override fun getPageTitle(position: Int): CharSequence = titles[position]
}
