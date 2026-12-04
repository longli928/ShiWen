package app.errang.com.poems.core.event

import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList

/**
 * EventBus 自研替代（决策 D-006：全库仅夜间模式/滚动/筛选等少量事件，不引入 EventBus 依赖）。
 *
 * 与 greenrobot EventBus 的差异：
 * - 无 @Subscribe 注解与反射，按事件类型注册类型安全 handler；
 * - post 同步分发（与 EventBus 默认 ThreadMode.POSTING 一致）；
 * - 注册方须在 onDestroy 反注册，避免泄漏。
 */
object EventHub {

    private val handlers = ConcurrentHashMap<Class<*>, CopyOnWriteArrayList<(Any) -> Unit>>()

    /** 注册事件处理器，返回的 handler 引用供 unregister 使用。 */
    @JvmStatic
    fun <T : Any> register(eventType: Class<T>, handler: (T) -> Unit) {
        @Suppress("UNCHECKED_CAST")
        handlers.getOrPut(eventType) { CopyOnWriteArrayList() }.add(handler as (Any) -> Unit)
    }

    /** 反注册（成对使用）。 */
    @JvmStatic
    fun <T : Any> unregister(eventType: Class<T>, handler: (T) -> Unit) {
        @Suppress("UNCHECKED_CAST")
        handlers[eventType]?.remove(handler as (Any) -> Unit)
    }

    /** 同步发布事件。 */
    @JvmStatic
    fun post(event: Any) {
        handlers[event.javaClass]?.forEach { handler ->
            runCatching { handler(event) }
        }
    }
}
