package vn.qltc.sokysu.ui.ef

import android.app.Application
import android.content.ComponentName
import android.graphics.Bitmap
import android.graphics.HardwareRenderer
import android.graphics.PixelFormat
import android.graphics.RenderNode
import android.media.ImageReader
import android.os.Looper
import android.provider.Settings
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.time.Duration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowChoreographer
import org.robolectric.shadows.ShadowDialog

/**
 * Draws the kit on a 390 dp phone and checks what a picture cannot show. Pictures go to the folder in the environment variable
 * EF_SHOTS, or to build/ef-shots.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = Application::class, qualifiers = "w390dp-h844dp-xhdpi")
class EfKitTest {
    private val app: Application = ApplicationProvider.getApplicationContext()
    private val folder = File(System.getenv("EF_SHOTS") ?: "build/ef-shots").apply { mkdirs() }

    /** Frames follow the test clock; otherwise a turning icon would ask for frames for ever without time moving on. */
    @Before fun framesFollowTheClock() {
        ShadowChoreographer.setPaused(true)
        ShadowChoreographer.setFrameDelay(Duration.ofMillis(16))
        // A finger, not a keyboard: otherwise the first field takes the focus and shows its ring.
        InstrumentationRegistry.getInstrumentation().setInTouchMode(true)
    }

    private var screen: ActivityController<ComponentActivity>? = null

    /**
     * Takes the screen down and lets its last frames run out. Compose keeps one dispatcher per thread, which would otherwise wait
     * for a frame that was asked for on the previous test's looper and never draw again.
     */
    @After fun leave() {
        screen?.pause()?.stop()?.destroy()
        screen = null
        settle(64)
    }

    private fun show(dark: Boolean = true, content: @Composable () -> Unit): ComponentActivity {
        shadowOf(app.packageManager).addActivityIfNotPresent(ComponentName(app, ComponentActivity::class.java))
        leave()
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).also { screen = it }.setup().get()
        activity.setContent { EfTheme(dark) { content() } }
        settle()
        activity.currentFocus?.clearFocus()
        settle(32)
        return activity
    }

    /**
     * Frame by frame; one big step would give every animation a single frame. State written by the test itself is announced
     * here, as it is after every event on a phone.
     */
    private fun settle(millis: Long = 700) = repeat((millis / 16).toInt()) {
        Snapshot.sendApplyNotifications()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(16))
    }

    /** Goes through the renderer a phone uses, so shaders, blurs and alpha masks take the same path as on a screen. */
    private fun picture(view: View, height: Int = view.height, under: Bitmap? = null, dim: Int = 0): Bitmap {
        val node = RenderNode("shot").apply { setPosition(0, 0, under?.width ?: view.width, under?.height ?: height) }
        node.beginRecording().let { canvas ->
            under?.let { canvas.drawBitmap(it, 0f, 0f, null); canvas.drawColor(dim); canvas.translate((it.width - view.width) / 2f, (it.height - view.height) / 2f) }
            view.draw(canvas)
        }
        node.endRecording()
        return ImageReader.newInstance(node.width, node.height, PixelFormat.RGBA_8888, 1).use { reader ->
            val renderer = HardwareRenderer().apply { setSurface(reader.surface); setContentRoot(node); start() }
            renderer.createRenderRequest().setWaitForPresent(true).syncAndDraw()
            val image = reader.acquireNextImage()
            val plane = image.planes[0]
            val padded = Bitmap.createBitmap(plane.rowStride / plane.pixelStride, node.height, Bitmap.Config.ARGB_8888).apply { copyPixelsFromBuffer(plane.buffer) }
            image.close(); renderer.destroy()
            Bitmap.createBitmap(padded, 0, 0, node.width, node.height)
        }
    }

    private fun save(name: String, bitmap: Bitmap) = File(folder, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }

    private fun roots(view: View): List<RootForTest> =
        (if (view is RootForTest) listOf(view) else emptyList()) + if (view is ViewGroup) (0 until view.childCount).flatMap { roots(view.getChildAt(it)) } else emptyList()

    private fun nodes(activity: ComponentActivity, merged: Boolean = true): List<SemanticsNode> =
        (roots(activity.window.decorView) + ShadowDialog.getShownDialogs().filter { it.isShowing }.flatMap { roots(it.window!!.decorView) })
            .flatMap { it.semanticsOwner.getAllSemanticsNodes(mergingEnabled = merged) }

    private fun SemanticsNode.name() = (config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() + config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text }).joinToString(" ")
    private fun List<SemanticsNode>.named(name: String) = first { name in it.name() }
    private fun SemanticsNode.press() { config[SemanticsActions.OnClick].action!!(); settle() }

    private val today: Pair<String, @Composable () -> Unit> = "hom-nay" to { EfTodaySample(insets = WindowInsets(0)) }
    private val pages = efGalleryPages + today
    private val surfaces = listOf(true to "toi", false to "sang")

    @Test @Config(qualifiers = "w390dp-h1400dp-xhdpi")
    fun galleryPictures() = surfaces.forEach { (dark, surface) ->
        efGalleryPages.forEach { (name, page) ->
            var height = 0
            val activity = show(dark) { Box(Modifier.fillMaxSize().background(Ef.colors.canvas)) { Box(Modifier.onSizeChanged { height = it.height }) { page() } } }
            save("$name-$surface", picture(activity.window.decorView, height))
        }
    }

    @Test fun screenPictures() = surfaces.forEach { (dark, surface) ->
        for (dong in listOf(false, true)) save("hom-nay${if (dong) "-viet" else ""}-$surface", picture(show(dark) { EfTodaySample(dong = dong, insets = WindowInsets(0)) }.window.decorView))
    }

    /** A finger held down on one thing after another; each strip is cut from its own picture. */
    @Test fun pressedPictures() = surfaces.forEach { (dark, surface) ->
        val names = listOf("Lưu", "Chốt sổ", "Để sau", "Xóa", "Đóng", "Trattoria", "Nhắc", "Khoản quen", "ON", "Danh mục", "7", "Thẻ", "Ghi")
        val activity = show(dark) {
            Column(Modifier.fillMaxSize().background(Ef.colors.canvas).padding(16.dp)) {
                EfButton("Lưu", {}, Modifier.fillMaxWidth(), EfIcons.Check, size = EfSize.Large)
                EfButton("Chốt sổ", {}, Modifier.fillMaxWidth(), EfIcons.Check, EfTone.Secondary)
                EfButton("Để sau", {}, Modifier.fillMaxWidth(), EfIcons.SkipNext, EfTone.Tertiary)
                EfButton("Xóa", {}, Modifier.fillMaxWidth(), EfIcons.Trash, EfTone.Danger)
                EfIconButton(EfIcons.Close, "Đóng", {})
                EfBar("Trattoria", icon = EfIcons.Food, amount = "15,50 €", onClick = {})
                EfSwitchBar("Nhắc", true, {})
                EfTabs(listOf("Gần đây", "Khoản quen"), 0, {})
                EfSegmented(listOf("ON", "OFF"), 0, {}, "Bật tắt")
                EfSelect("Danh mục", listOf(EfOption(1, "Ăn uống")), 1, {})
                EfKeypad({})
                EfNavBar(sampleTabs, 0, {}, sampleAdd, {}, Modifier.efBleed(), WindowInsets(0))
            }
        }
        val root = activity.window.decorView
        val strips = names.map { name ->
            val box = nodes(activity).first { SemanticsActions.OnClick in it.config && it.name().startsWith(name) }.boundsInRoot
            fun touch(action: Int) = MotionEvent.obtain(0, android.os.SystemClock.uptimeMillis(), action, box.center.x, box.center.y, 0).let { root.dispatchTouchEvent(it); it.recycle() }
            touch(MotionEvent.ACTION_DOWN)
            settle(240)
            val strip = Bitmap.createBitmap(picture(root), 0, box.top.toInt().coerceAtLeast(0), root.width, box.height.toInt())
            touch(MotionEvent.ACTION_CANCEL)
            settle(240)
            strip
        }
        val sheet = Bitmap.createBitmap(root.width, strips.sumOf { it.height + 8 }, Bitmap.Config.ARGB_8888)
        var y = 0f
        strips.forEach { android.graphics.Canvas(sheet).drawBitmap(it, 0f, y, null); y += it.height + 8 }
        save("nhan-$surface", sheet)
    }

    @Test @Config(qualifiers = "w360dp-h740dp-xhdpi")
    fun narrowPhonePictures() = surfaces.forEach { (dark, surface) -> save("360-hom-nay-$surface", picture(show(dark, today.second).window.decorView)) }

    @Test @Config(qualifiers = "w390dp-h1900dp-xhdpi")
    fun largeTextPictures() {
        RuntimeEnvironment.setFontScale(1.3f)
        save("chu-130-hom-nay", picture(show { EfTodaySample(insets = WindowInsets(0)) }.window.decorView, 844 * 2))
        efGalleryPages.forEach { (name, page) ->
            var height = 0
            val activity = show { Box(Modifier.fillMaxSize().background(Ef.colors.canvas)) { Box(Modifier.onSizeChanged { height = it.height }) { page() } } }
            save("chu-130-$name", picture(activity.window.decorView, height))
        }
    }

    private fun eachPage(check: (String, List<SemanticsNode>) -> Unit) {
        pages.forEach { (name, page) ->
            val activity = show { page() }
            check(name, nodes(activity))
        }
    }

    @Test @Config(qualifiers = "w390dp-h1900dp-xhdpi")
    fun everyTargetIsAtLeast48Dp() = eachPage { page, nodes ->
        val targets = nodes.filter { SemanticsActions.OnClick in it.config }
        assertTrue("$page không có gì để bấm", targets.isNotEmpty() || page == "so")
        val dp = app.resources.displayMetrics.density
        val boxes = targets.map { it.boundsInRoot }
        // Compose widens a small target to 48 dp, but only over ground that no neighbour covers.
        fun reach(start: Float, end: Float, before: Float, after: Float) = ((48 * dp - (end - start)) / 2).coerceAtLeast(0f).let { (end - start) + minOf(it, start - before) + minOf(it, after - end) }
        val small = targets.mapNotNull { node ->
            val box = node.boundsInRoot
            val beside = boxes.filter { it != box && it.top < box.bottom && it.bottom > box.top }
            val along = boxes.filter { it != box && it.left < box.right && it.right > box.left }
            val width = reach(box.left, box.right, beside.filter { it.right <= box.left }.maxOfOrNull { it.right } ?: -1e4f, beside.filter { it.left >= box.right }.minOfOrNull { it.left } ?: 1e5f)
            val height = reach(box.top, box.bottom, along.filter { it.bottom <= box.top }.maxOfOrNull { it.bottom } ?: -1e4f, along.filter { it.top >= box.bottom }.minOfOrNull { it.top } ?: 1e5f)
            "${node.name()} ${width / dp} x ${height / dp}".takeIf { width < 47.5f * dp || height < 47.5f * dp }
        }
        assertEquals(page, emptyList<String>(), small)
    }

    @Test @Config(qualifiers = "w390dp-h1900dp-xhdpi")
    fun everyTargetHasANameAndARole() = eachPage { page, nodes ->
        val targets = nodes.filter { SemanticsActions.OnClick in it.config && SemanticsProperties.EditableText !in it.config }
        assertEquals(page, emptyList<String>(), targets.filter { it.name().isBlank() || it.config.getOrNull(SemanticsProperties.Role) == null }.map { "'${it.name()}' ${it.boundsInRoot}" })
    }

    private fun isCut(text: TextLayoutResult) = text.multiParagraph.didExceedMaxLines || (0 until text.lineCount).any(text::isLineEllipsized) ||
        text.size.height + 1 < text.multiParagraph.height || (0 until text.lineCount).any { text.getLineRight(it) - text.getLineLeft(it) > text.size.width + 1 }

    @Test @Config(qualifiers = "w390dp-h1900dp-xhdpi")
    fun largerTextIsCutOnlyWhereOneLineIsTheRule() {
        RuntimeEnvironment.setFontScale(1.3f)
        pages.forEach { (page, content) ->
            val activity = show { content() }
            val cut = nodes(activity, merged = false).mapNotNull { node ->
                val layouts = mutableListOf<TextLayoutResult>()
                node.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(layouts)
                layouts.firstOrNull()?.takeIf(::isCut)?.layoutInput?.text?.text
            }
            // Names on bars end in "…" by design.
            assertEquals(page, emptyList<String>(), cut.filterNot { it.startsWith("Siêu thị, tên rất dài") || it.startsWith("Ăn uống ít hơn") || it.startsWith("Đồng bộ bảng tính") })
        }
    }

    @Test fun choicesTellTheirStateAndReactToAPress() {
        val activity = show { Column { efGalleryPages.first { it.first == "thanh" }.second() } }
        fun tab(name: String) = nodes(activity).first { it.config.getOrNull(SemanticsProperties.Role) == Role.Tab && it.name() == name }
        assertEquals(true, tab("Gần đây").config[SemanticsProperties.Selected])
        tab("Khoản quen").press()
        assertEquals(false, tab("Gần đây").config[SemanticsProperties.Selected])
        assertEquals(true, tab("Khoản quen").config[SemanticsProperties.Selected])
        fun remind() = nodes(activity).named("Nhắc chốt sổ")
        assertEquals(Role.Switch, remind().config[SemanticsProperties.Role])
        assertEquals(ToggleableState.On, remind().config[SemanticsProperties.ToggleableState])
        remind().press()
        assertEquals(ToggleableState.Off, remind().config[SemanticsProperties.ToggleableState])
        assertEquals(.4f, nodes(activity).named("Revolut").config[SemanticsProperties.ProgressBarRangeInfo].current)
    }

    @Test fun selectOpensASheetAndClosesOnChoice() {
        var chosen by mutableStateOf<String?>("Ăn uống")
        val activity = show(dark = false) {
            Column(Modifier.fillMaxSize().efPage().padding(16.dp)) {
                EfSelect("Danh mục", listOf("Ăn uống", "Siêu thị", "Di chuyển", "Mua sắm").map { EfOption(it, it, efCategoryIcon(it)) }, chosen, { chosen = it })
            }
        }
        val field = nodes(activity).named("Danh mục")
        assertEquals("Ăn uống", field.config[SemanticsProperties.StateDescription])
        field.press()
        assertEquals(true, nodes(activity).first { it.name() == "Ăn uống" }.config[SemanticsProperties.Selected])
        val sheet = ShadowDialog.getLatestDialog().window!!.decorView
        save("tam-chon-that-sang", picture(sheet, under = picture(activity.window.decorView)))
        nodes(activity).first { it.name() == "Siêu thị" }.press()
        assertEquals("Siêu thị", chosen)
        assertFalse(ShadowDialog.getLatestDialog().isShowing)
    }

    @Test fun confirmRunsOnlyTheChosenSide() {
        var log = ""
        val activity = show { EfConfirm("Xóa khoản này?", "Trattoria Aurora, 15,50 €", "Xóa", "Giữ lại", { log += "xóa" }, { log += "giữ" }, danger = true) }
        save("hop-thoai-that-toi", picture(ShadowDialog.getLatestDialog().window!!.decorView, under = picture(activity.window.decorView), dim = 0x99000000.toInt()))
        nodes(activity).first { it.name() == "Giữ lại" }.press()
        assertEquals("giữ", log)
    }

    @Test fun toastCanBeUndoneAndLeavesByItself() {
        val toasts = EfToasts()
        lateinit var scope: CoroutineScope
        val activity = show {
            scope = rememberCoroutineScope()
            Box(Modifier.fillMaxSize().padding(16.dp), Alignment.BottomCenter) { EfToastHost(toasts, Modifier.fillMaxWidth()) }
        }
        var answer: Boolean? = null
        scope.launch { answer = toasts.show("Đã lưu Trattoria Aurora", action = "Hoàn tác") }
        settle()
        save("toast-that-toi", picture(activity.window.decorView))
        assertNull(answer)
        nodes(activity).named("Hoàn tác").press()
        assertEquals(true, answer)
        assertTrue(nodes(activity).none { "Đã lưu" in it.name() })
        answer = null
        scope.launch { answer = toasts.show("Đã đồng bộ 12 khoản", EfMood.Success, duration = 400) }
        settle(300)
        assertTrue(nodes(activity).any { "Đã đồng bộ" in it.name() })
        // The pause runs on real time.
        repeat(100) { if (answer == null) { Thread.sleep(50); settle(32) } }
        settle(300)
        assertEquals(false, answer)
        assertTrue(nodes(activity).none { "Đã đồng bộ" in it.name() })
    }

    @Test fun systemWithoutAnimationsGetsNone() {
        Settings.Global.putFloat(app.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        lateinit var motion: EfMotion
        var tab by mutableStateOf(0)
        show { motion = Ef.motion; Column { EfButton("Đang lưu", {}, busy = true); EfProgress("Đang gửi", null); EfLoading("Đang đọc"); EfTabs(listOf("Một", "Hai"), tab, { tab = it }) } }
        assertTrue(motion.still)
        // Nothing on screen may keep asking for frames.
        assertEquals(Duration.ZERO, shadowOf(Looper.getMainLooper()).lastScheduledTaskTime.let { if (it.isZero) it else it.minusMillis(android.os.SystemClock.uptimeMillis()).coerceAtLeast(Duration.ZERO) })
    }

    @Test fun amountsAreSplitWhereTheSmallPartBegins() {
        assertEquals("42" to ",15 €", splitAmount("42,15 €"))
        assertEquals("1.250" to ".000 ₫", splitAmount("1.250.000 ₫"))
        assertEquals("1.284.500" to " ₫", splitAmount("1.284.500 ₫"))
        assertEquals("≈1.250" to ",00 €", splitAmount("≈1.250,00 €"))
        assertEquals("−3" to ",40 GBP", splitAmount("−3,40 GBP"))
        assertEquals("8" to ",4 tr", splitAmount("8,4 tr"))
        assertEquals("88" to "%", splitAmount("88%"))
        assertEquals("17:25" to "", splitAmount("17:25"))
    }
}
