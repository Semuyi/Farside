package hook.HyperBackscreen.ui.components

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** 每次打开创建独立请求，先消费请求再执行动作。 */
internal class Confirmation<T>(val value: T) {
    var active by mutableStateOf(true)
        private set

    fun cancel() { active = false }

    fun confirm(action: (T) -> Unit) {
        if (!active) return
        active = false
        action(value)
    }
}
