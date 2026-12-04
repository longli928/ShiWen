package app.errang.com.poems.app.list

/**
 * 多类型列表的过渡元素基类（jadx 蓝本：app/errang/com/poems/app/a/d.java）。
 *
 * 子类以 [type] 区分条目布局，配合 [AbstractListAdapter] 使用。
 */
abstract class TransitionElement {

    /** 原字段 a：条目类型。 */
    var type: Int = 0
        protected set
}
