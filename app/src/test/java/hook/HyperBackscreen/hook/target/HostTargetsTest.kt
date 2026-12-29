package hook.HyperBackscreen.hook.target

import hook.HyperBackscreen.common.Constants
import hook.HyperBackscreen.common.RearCallButtons
import java.io.File
import java.util.zip.ZipFile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assume.assumeTrue
import org.junit.Test

/**
 * 在真实宿主 APK 上逐条验证定位特征：每个目标必须恰好命中一个，成员也能按签名认出来。
 *
 * 样本放在 `.tmp/host/<任意子目录>/`，文件名为 `subscreencenter.apk`、`thememanager.apk`、
 * `personalassistant.apk`；没有样本时跳过。换目录用 `-Dhost.apk.dir=<目录>`。单独运行：
 * `gradlew :app:testDebugUnitTest --tests "hook.HyperBackscreen.hook.target.HostTargetsTest"`
 */
class HostTargetsTest {

    @Test
    fun rearCenterTargetsAreUnique() = forEachHost("subscreencenter.apk") { dex ->
        val found = SubScreenTargets.all.associate { it.id to dex.unique(it) }
        fun owner(target: ClassTarget) = found.getValue(target.id)

        dex.unique(SubScreenTargets.deviceConfigAppWidget(owner(SubScreenTargets.DEVICE_CONFIG).name))
        dex.unique(SubScreenTargets.launcherGesturePrecheck(owner(SubScreenTargets.LAUNCHER_GESTURE).name))

        val manager = owner(SubScreenTargets.PIN_MANAGER)
        val notes = requireNotNull(SubScreenMembers.stickyNotes(manager))
        dex.unique(SubScreenTargets.pinLimitCheck("receive", notes.receive))
        dex.unique(SubScreenTargets.pinLimitCheck("commit", notes.commit))
        notes.assistantCommit?.let { dex.unique(SubScreenTargets.pinLimitCheck("assistant", it)) }

        val entry = owner(SubScreenTargets.LAUNCHER_ENTRY)
        val listManager = owner(SubScreenTargets.APP_LIST_MANAGER)
        assertNotNull("app list", SubScreenMembers.appList(listManager, entry))
        assertNotNull("entry exporter", SubScreenMembers.entryExporter(listManager, entry))
        assertNotNull(
            "list callback",
            SubScreenMembers.appListCallback(owner(SubScreenTargets.APP_LIST_LISTENER), entry)
        )
        assertNotNull("holder entry", SubScreenMembers.holderEntry(owner(SubScreenTargets.LAUNCHER_HOLDER), entry))
        assertNotNull("entry name", SubScreenMembers.entryNameSetter(entry))
        assertNotNull("guide hidden", SubScreenMembers.guideHidden(owner(SubScreenTargets.GUIDE_SETTINGS)))
    }

    @Test
    fun stickyNoteAssistantChecksAreUniqueWhenAvailable() = forEachHost("subscreencenter.apk") { dex ->
        val functions = "com.xiaomi.subscreencenter.appfunction."
        val helper = functions + "PinAppFunctionHelper"
        if (helper !in dex) return@forEachHost
        val notes = requireNotNull(SubScreenMembers.stickyNotes(dex.unique(SubScreenTargets.PIN_MANAGER)))
        assertNotNull("助手写入便利贴", notes.assistantCommit)
        for ((anchor, count) in mapOf(
            "addText validation failed: CARD_LIMIT_EXCEEDED" to 2,
            "addImage validation failed: CARD_LIMIT_EXCEEDED" to 3,
            "AppFunction miclaw try pin a message to subscreen" to 2,
            "Card limit reached at index " to 4,
        )) {
            val hits = dex.methodsUsing(helper, anchor)
            assertEquals("$anchor -> $hits", 1, hits.size)
            assertEquals(anchor, count, hits.single().parameterTypes.size)
        }
        val intType = Integer.TYPE
        fun result(model: String) = dex.load("${functions}model.${model}\$Companion")
        result("StickyNoteList").getDeclaredMethod("ofPins", List::class.java, intType)
        result("AddStickyNoteResult").getDeclaredMethod("ofSuccess", intType, String::class.java, intType, intType)
        val batch = result("BatchAddStickyNotesResult")
        batch.getDeclaredMethod("ofSuccess", intType, intType, intType, intType)
        batch.getDeclaredMethod("ofPartial", intType, intType, intType, intType, String::class.java, String::class.java)
    }

    @Test
    fun rearPhoneTemplateAndControls() {
        val apks = File(System.getProperty("host.apk.dir").orEmpty()).walk().filter { apk ->
            apk.name == "subscreencenter.apk" && ZipFile(apk).use { zip ->
                val template = zip.getEntry("assets/smart_assistant/phone") ?: return@use false
                zip.getInputStream(template).use { RearCallButtons.matchesTemplate(it) }
            }
        }.toList()
        assumeTrue("没有适用版本的来电模板", apks.isNotEmpty())
        for (apk in apks) {
            val dex = HostDex(apk)
            fun maml(name: String) = dex.load("com.miui.maml.$name")
            val root = maml("ScreenElementRoot")
            val view = maml("component.MamlView")
            val function = maml("elements.FunctionElement")
            val text = String::class.java
            assertEquals(Boolean::class.javaPrimitiveType, root.getDeclaredMethod("load").returnType)
            assertEquals(root, view.getDeclaredField("mRoot").type)
            assertEquals(Boolean::class.javaPrimitiveType,
                view.getDeclaredMethod("onTouchEvent", android.view.MotionEvent::class.java).returnType)
            assertEquals(Void.TYPE, function.getDeclaredMethod("perform").returnType)
            assertEquals(root, function.getMethod("getRoot").returnType)
            assertEquals(text, function.getMethod("getName").returnType)
            val variables = function.getMethod("getVariables").returnType
            assertEquals(Double::class.javaPrimitiveType, variables.getMethod("getDouble", text).returnType)
            assertEquals(Boolean::class.javaPrimitiveType, variables.getMethod("existsDouble", text).returnType)
            root.getMethod("findElement", text)
            val manager = root.getMethod("getContext").returnType.getField("mResourceManager").type
            manager.getMethod("getResourceLoader")
            assertEquals(text, maml("util.ZipResourceLoader").getMethod("getResourcePath").returnType)
            assertEquals(Boolean::class.javaPrimitiveType, maml("util.IntentCommandExUtils")
                .getDeclaredMethod("filterBroadcastAction", android.content.Intent::class.java).returnType)
        }
    }

    @Test
    fun systemPhoneRegistersEachCommand() = forEachHost("InCallUI.apk") { dex ->
        val owner = RearCallButtons.PHONE_PACKAGE + ".FocusBackScreenReceiver"
        for ((button, state) in listOf("onEnd" to 0.0, "onAnswer" to 0.0, "onEnd" to 1.0, "onSpeaker" to 1.0)) {
            val action = requireNotNull(RearCallButtons.action(button, state))
            val methods = dex.methodsUsing(owner, action).map { it.name }.toSet()
            assertEquals(action, setOf("onReceive", "register"), methods)
        }
    }

    @Test
    fun mainPanelAnchorsAreUnique() = forEachHost("subscreencenter.apk") { dex ->
        val signatures = MainPanelAnchors.all.associateWith { dex.signaturesUsing(Constants.HOOK_CLASS_MAIN_PANEL, it) }

        signatures.forEach { (anchor, hits) -> assertEquals("$anchor -> $hits", 1, hits.size) }
        listOf(MainPanelAnchors.RESUME, MainPanelAnchors.PAUSE, MainPanelAnchors.DESTROY).forEach {
            assertEquals(it, listOf("void()"), signatures[it])
        }
        assertEquals(listOf("void(boolean)"), signatures[MainPanelAnchors.AOD_CHANGED])
        assertEquals(listOf("void(int,java.util.List)"), signatures[MainPanelAnchors.SWITCH_WALLPAPER])
    }

    @Test
    fun themeStoreTargetsAreUnique() = forEachHost("thememanager.apk") { dex ->
        ThemeClassTargets.all.forEach { dex.unique(it) }
        ThemeMethodTargets.all.forEach { dex.unique(it) }
        val filters = dex.signaturesUsing(Constants.THEME_REAR_DATA_MANAGER_CLASS, ThemeRearList.DB_LIST_FILTER_LOG)
        assertEquals("rear list filter -> $filters", 1, filters.size)
    }

    @Test
    fun personalAssistantTargetsAreUnique() = forEachHost("personalassistant.apk") { dex ->
        AssistantTargets.all.forEach { dex.unique(it) }
    }

    private fun HostDex.unique(target: ClassTarget): Class<*> {
        val hits = find(target)
        assertEquals("${target.id} -> ${hits.map { it.name }}", 1, hits.size)
        return hits.single()
    }

    private fun HostDex.unique(target: MethodTarget) {
        val hits = find(target)
        // 已知的等价别名取任意一个即可，至少要命中一个。
        val expected = if (target.pickFirstWhenAmbiguous) hits.size.coerceAtLeast(1) else 1
        assertEquals("${target.id} in ${target.ownerClass} -> $hits", expected, hits.size)
    }

    /** 对每个样本执行 [check]，全部跑完再一起报告，方便一次看清哪些版本失配。 */
    private fun forEachHost(fileName: String, check: (HostDex) -> Unit) {
        val apks = File(System.getProperty("host.apk.dir").orEmpty()).walk().filter { it.name == fileName }.toList()
        assumeTrue("没有宿主样本 $fileName", apks.isNotEmpty())
        val failures = apks.mapNotNull { apk ->
            runCatching { check(HostDex(apk)) }.exceptionOrNull()?.let { "${apk.parentFile?.name}: $it" }
        }
        if (failures.isNotEmpty()) throw AssertionError(failures.joinToString("\n"))
    }
}
