package hook.HyperBackscreen.ui.state

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** 在主线程接收编辑和合并回读。每个键只保留最后一个尚未开始的请求。 */
internal class OrderedSettingsWrites<T>(private val scope: CoroutineScope) {
    private class Write<T>(val change: T.() -> T, val persist: suspend () -> Unit)
    private val pending = linkedMapOf<String, Write<T>>()
    private var running = false

    fun project(snapshot: T): T = pending.values.fold(snapshot) { value, write -> write.change(value) }

    fun submit(key: String, change: T.() -> T, persist: suspend () -> Unit) {
        pending.remove(key)
        pending[key] = Write(change, persist)
        if (running) return
        running = true
        scope.launch {
            try {
                while (pending.isNotEmpty()) {
                    val (name, write) = pending.entries.first()
                    try {
                        write.persist()
                    } finally {
                        pending.remove(name, write)
                    }
                }
            } finally {
                running = false
            }
        }
    }
}
