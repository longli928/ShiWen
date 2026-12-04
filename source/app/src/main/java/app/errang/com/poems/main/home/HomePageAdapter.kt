package app.errang.com.poems.main.home

import android.os.Bundle
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentManager
import androidx.fragment.app.FragmentPagerAdapter
import app.errang.com.poems.books.ui.BooksListFragment
import app.errang.com.poems.books.ui.OneArticleFragment
import app.errang.com.poems.poems.ui.OnePoemFragment
import app.errang.com.poems.poems.ui.PoemsListFragment
import app.errang.com.poems.poems.ui.SentenceListFragment

@Suppress("DEPRECATION")
class HomePageAdapter(manager: FragmentManager, mode: String) :
    FragmentPagerAdapter(manager, BEHAVIOR_RESUME_ONLY_CURRENT_FRAGMENT) {
    val titles = if (mode == MODE_POEMS) listOf("一首", "诗文", "章句") else listOf("一文", "典籍")
    private val pages: MutableList<Fragment> = if (mode == MODE_POEMS) mutableListOf(
        OnePoemFragment.newInstance(Bundle()), PoemsListFragment.newInstance(Bundle()),
        SentenceListFragment.newInstance(Bundle())
    ) else mutableListOf(OneArticleFragment.newInstance(Bundle()), BooksListFragment.newInstance(Bundle()))

    override fun instantiateItem(container: ViewGroup, position: Int): Any {
        val page = super.instantiateItem(container, position) as Fragment
        // 系统重建时 Fragment 的视图可能早于 Compose 容器恢复，需要接回原页。
        pages[position] = page
        page.view?.takeIf { page.isAdded && it.parent == null }?.let { container.addView(it) }
        return page
    }

    override fun getItem(position: Int) = pages[position]
    override fun getPageTitle(position: Int) = titles[position]
    override fun getCount() = titles.size
    fun getPageTag(position: Int): String = pages[position].javaClass.simpleName

    companion object {
        const val MODE_POEMS = "poems"
        const val MODE_BOOKS = "books"
    }
}
