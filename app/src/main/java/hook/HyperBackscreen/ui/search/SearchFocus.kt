package hook.HyperBackscreen.ui.search

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.layout.onPlaced
import kotlinx.coroutines.flow.first
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import hook.HyperBackscreen.ui.navigation.HomeRoute
import kotlinx.coroutines.delay
import kotlinx.coroutines.CompletableDeferred
import androidx.compose.runtime.withFrameNanos
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 搜索结果跳转后要定位的那一项。由主界面持有：点结果时设置 [request]，目标页的锚点找到自己后
 * 滚动过去并高亮，结束时清掉。
 */
internal class SearchFocus {
    /** 每次点结果新建一个，重复点同一项也会重新定位。 */
    class Request(val target: SearchTarget) {
        val index = CompletableDeferred<Int>()
        var ready by mutableStateOf(target.page == HomeRoute.Main)
    }

    var request by mutableStateOf<Request?>(null)
        private set

    fun focus(target: SearchTarget) {
        request = if (target.anchored) Request(target) else null
    }

    fun clear(done: Request) {
        if (request === done) request = null
    }
}

internal val LocalSearchFocus = staticCompositionLocalOf<SearchFocus?> { null }

/** 当前页面的路由（导航条目里提供）：锚点和滚动只在目标页面上生效，被盖住的下层页面不动。 */
internal val LocalPageRoute = staticCompositionLocalOf<HomeRoute?> { null }

private const val HIGHLIGHT_HOLD_MS = 700L
private const val HIGHLIGHT_FADE_MS = 900
private const val HIGHLIGHT_ALPHA = 0.16f

/** 标出一行设置：搜索跳转到 [target] 时滚动到这一行并闪一下主题色底。 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun Modifier.searchAnchor(target: SearchTarget): Modifier {
    val focus = LocalSearchFocus.current ?: return this
    val route = LocalPageRoute.current
    val requester = remember { BringIntoViewRequester() }
    val highlight = remember { Animatable(0f) }
    val color = MiuixTheme.colorScheme.primary
    val request = focus.request
    var placed by remember { mutableStateOf(false) }
    LaunchedEffect(request, target) {
        highlight.snapTo(0f)
        if (request == null || request.target != target || route != target.page) return@LaunchedEffect
        snapshotFlow { placed && request.ready }.first { it }
        requester.bringIntoView()
        highlight.snapTo(1f)
        delay(HIGHLIGHT_HOLD_MS)
        highlight.animateTo(0f, tween(HIGHLIGHT_FADE_MS))
        focus.clear(request)
    }
    return this
        .onPlaced { placed = true }
        .bringIntoViewRequester(requester)
        .drawBehind {
            val amount = highlight.value
            if (amount > 0f) drawRect(color.copy(alpha = HIGHLIGHT_ALPHA * amount))
        }
}

/** 按页面注册的列表键查找分组，在列表生成期间只报告位置。 */
internal class SearchGroups(
    private val list: LazyListScope,
    private val request: SearchFocus.Request,
) : LazyListScope by list {
    private var index = 0

    override fun item(key: Any?, contentType: Any?, content: @Composable LazyItemScope.() -> Unit) {
        if (key == request.target.groupKey) request.index.complete(index)
        index++
        list.item(key, contentType, content)
    }

    override fun items(count: Int, key: ((Int) -> Any)?, contentType: (Int) -> Any?,
                       itemContent: @Composable LazyItemScope.(Int) -> Unit) {
        index += count
        list.items(count, key, contentType, itemContent)
    }
}

@Composable
internal fun searchScrollRequest(listState: LazyListState, leading: Int): SearchFocus.Request? {
    val focus = LocalSearchFocus.current ?: return null
    val route = LocalPageRoute.current
    val request = focus.request?.takeIf { it.target.page == route } ?: return null
    LaunchedEffect(request, leading) {
        val index = request.index.await()
        withFrameNanos { }
        listState.scrollToItem(index + leading)
        snapshotFlow { listState.layoutInfo.visibleItemsInfo.any { it.key == request.target.groupKey } }.first { it }
        request.ready = true
    }
    return request
}
