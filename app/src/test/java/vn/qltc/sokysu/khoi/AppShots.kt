package vn.qltc.sokysu.khoi

import android.app.Application
import android.content.ComponentName
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.HardwareRenderer
import android.graphics.PixelFormat
import android.graphics.RenderNode
import android.media.ImageReader
import android.os.Handler
import android.os.Looper
import android.view.Choreographer
import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Recomposer
import androidx.compose.runtime.snapshots.Snapshot as StateSnapshot
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.AndroidUiDispatcher
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.AnnotatedString
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.time.Duration
import java.time.LocalDate
import kotlin.coroutines.ContinuationInterceptor
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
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
import vn.qltc.sokysu.Gate
import vn.qltc.sokysu.LedgerModel
import vn.qltc.sokysu.Snapshot
import vn.qltc.sokysu.data.LedgerDatabase
import vn.qltc.sokysu.data.LedgerIndex
import vn.qltc.sokysu.data.NumberStyle
import vn.qltc.sokysu.data.Overview
import vn.qltc.sokysu.data.overviewOf
import vn.qltc.sokysu.data.sampleLedger
import vn.qltc.sokysu.khoi.ef.EfStrings
import vn.qltc.sokysu.khoi.ef.EfTheme
import vn.qltc.sokysu.ui.AppLang
import vn.qltc.sokysu.ui.LocalStrings
import vn.qltc.sokysu.ui.stringsFor

/**
 * Base for tests that draw a screen on a 390 × 844 dp phone and press things on it. Pictures go to the folder in the environment
 * variable EF_SHOTS, or to build/ef-shots. A subclass needs nothing but its own @Test functions.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = Application::class, qualifiers = "w390dp-h844dp-xhdpi")
abstract class AppShots {
    protected val app: Application = ApplicationProvider.getApplicationContext()
    private val folder = File(System.getenv("EF_SHOTS") ?: "build/ef-shots").apply { mkdirs() }
    private var screen: ActivityController<ComponentActivity>? = null

    /** The day the sample ledger ends on; pictures stay the same whenever they are taken. */
    protected val today: LocalDate = LocalDate.of(2026, 12, 25)
    protected val sample: Snapshot = sampleLedger(today).run { Snapshot(index = LedgerIndex(entries, cards, emptyList(), today), goals = goals, checks = checks.map { it.date }, loaded = true) }
    protected fun overview(state: Snapshot = sample, lang: AppLang = AppLang.VI): Overview =
        overviewOf(state.entries, state.cards, state.goals, state.checks, today, stringsFor(lang), state.exchange)

    @Before fun framesFollowTheClock() {
        freshDatabase()
        freshGlobals()
        ShadowChoreographer.setPaused(true)
        ShadowChoreographer.setFrameDelay(Duration.ofMillis(16))
        resyncUiDispatcher()
        InstrumentationRegistry.getInstrumentation().setInTouchMode(true)
    }

    @After fun leave() {
        screen?.pause()?.stop()?.destroy()
        screen = null
        // Let destroyed recomposers finish shutting down before Robolectric resets the main Looper between tests.
        var tries = 0
        while (Recomposer.runningRecomposers.value.isNotEmpty() && tries++ < 100) {
            settle(16)
            if (Recomposer.runningRecomposers.value.isNotEmpty()) Thread.sleep(5)
        }
        settle(64)
        freshGlobals()
        freshDatabase()
    }

    /**
     * Robolectric wipes the main Looper queue and Choreographer flags between tests, while Compose keeps AndroidUiDispatcher.Main
     * in a ThreadLocal. If a background coroutine (e.g. Dispatchers.IO in produceState) posts during teardown, the dispatcher's
     * scheduled* flags remain true with no callback on the new queue, permanently stalling all recompositions in later tests.
     */
    private fun resyncUiDispatcher() {
        val disp = AndroidUiDispatcher.Main[ContinuationInterceptor] ?: return
        val cls = disp.javaClass
        fun field(name: String) = cls.getDeclaredField(name).apply { isAccessible = true }
        val lock = field("lock").get(disp) ?: return
        val handler = field("handler").get(disp) as Handler
        val choreographer = field("choreographer").get(disp) as Choreographer
        val callback = field("dispatchCallback").get(disp)
        val trampolined = field("toRunTrampolined").get(disp) as Collection<*>
        val onFrame = field("toRunOnFrame").get(disp) as Collection<*>
        val schedTramp = field("scheduledTrampolineDispatch")
        val schedFrame = field("scheduledFrameDispatch")
        var repost = false
        synchronized(lock) {
            if (schedTramp.getBoolean(disp)) {
                if (trampolined.isEmpty()) schedTramp.setBoolean(disp, false)
                else { handler.post(callback as Runnable); repost = true }
            }
            if (schedFrame.getBoolean(disp)) {
                if (onFrame.isEmpty()) schedFrame.setBoolean(disp, false)
                else { choreographer.postFrameCallback(callback as Choreographer.FrameCallback); repost = true }
            }
        }
        if (repost) settle(64)
    }

    private fun freshGlobals() {
        RuntimeEnvironment.setFontScale(1f)
        NumberStyle.current = NumberStyle.DOTS
        Gate::class.java.getDeclaredField("left").run { isAccessible = true; set(null, null) }
    }

    private fun freshDatabase() = LedgerDatabase::class.java.getDeclaredField("shared").run { isAccessible = true; set(null, null) }

    /** The skin under test; the block one unless a subclass says otherwise. */
    @Composable
    protected open fun Look(dark: Boolean, lang: AppLang, content: @Composable () -> Unit) =
        EfTheme(dark, if (lang == AppLang.EN) EfStrings.English else EfStrings.Vietnamese, content = content)

    @Composable
    protected open fun Whole(model: LedgerModel) = LedgerApp(model)

    /** Puts [content] on screen inside the app's theme and strings. */
    protected fun show(dark: Boolean = true, lang: AppLang = AppLang.VI, content: @Composable () -> Unit): ComponentActivity {
        shadowOf(app.packageManager).addActivityIfNotPresent(ComponentName(app, ComponentActivity::class.java))
        screen?.pause()?.stop()?.destroy()
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).also { screen = it }.setup().get()
        activity.setContent { Look(dark, lang) { CompositionLocalProvider(LocalStrings provides stringsFor(lang), content = content) } }
        settle()
        activity.currentFocus?.clearFocus()
        settle(32)
        return activity
    }

    /** Opens [type] as another app would. */
    protected fun <T : ComponentActivity> launch(type: Class<T>, intent: Intent): T {
        screen?.pause()?.stop()?.destroy()
        val opened = Robolectric.buildActivity(type, intent)
        @Suppress("UNCHECKED_CAST")
        screen = opened as ActivityController<ComponentActivity>
        return opened.setup().get().also { settle() }
    }

    /** The whole app on the sample ledger (its last day is the real today). Dark or light follows the qualifier "night". */
    protected fun showApp(lang: AppLang = AppLang.VI): LedgerModel {
        val model = LedgerModel(app)
        model.setLanguage(lang)
        runBlocking { model.showDemo() }
        show { Whole(model) }
        await { model.overview.value != null && model.snapshot.value.demo && model.snapshot.value.loaded }
        settle()
        return model
    }

    /** Lets work on other threads finish. */
    protected fun await(ready: () -> Boolean) {
        repeat(500) { if (ready()) return settle(200); settle(16); Thread.sleep(10) }
        error("Chờ quá lâu")
    }

    /** Moves the clock frame by frame, so animations and delays run as on a phone. */
    @OptIn(ExperimentalComposeUiApi::class)
    protected fun settle(millis: Long = 700) {
        repeat((millis / 16).toInt()) {
            StateSnapshot.sendApplyNotifications()
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(16))
        }
        // Lazy lists only compose their rows once they are measured, which nothing asks for here until a picture is taken.
        screen?.get()?.window?.decorView?.let { view -> roots(view).forEach { it.measureAndLayoutForTest() } }
    }

    /** The window as it is drawn right now. */
    protected fun snap(): Bitmap = picture(screen!!.get().window.decorView)

    /** Saves what is on screen, with the topmost open dialog over it, as [name].png. */
    protected fun shot(name: String) {
        val view = screen!!.get().window.decorView
        val under = picture(view)
        val dialog = ShadowDialog.getShownDialogs().lastOrNull { it.isShowing }?.window?.decorView
        val whole = if (dialog == null) under else picture(dialog, under)
        File(folder, "$name.png").outputStream().use { whole.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun picture(view: View, under: Bitmap? = null): Bitmap {
        val node = RenderNode("shot").apply { setPosition(0, 0, under?.width ?: view.width, under?.height ?: view.height) }
        node.beginRecording().let { canvas ->
            under?.let { canvas.drawBitmap(it, 0f, 0f, null); canvas.translate((it.width - view.width) / 2f, (it.height - view.height) / 2f) }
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

    private fun roots(view: View): List<RootForTest> =
        (if (view is RootForTest) listOf(view) else emptyList()) + if (view is ViewGroup) (0 until view.childCount).flatMap { roots(view.getChildAt(it)) } else emptyList()

    /** Everything on screen, open dialogs included, as a screen reader would meet it. */
    protected fun nodes(merged: Boolean = true): List<SemanticsNode> =
        (roots(screen!!.get().window.decorView) + ShadowDialog.getShownDialogs().filter { it.isShowing }.flatMap { roots(it.window!!.decorView) })
            .flatMap { it.semanticsOwner.getAllSemanticsNodes(mergingEnabled = merged) }

    protected fun SemanticsNode.words() = (config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() +
        config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } + listOfNotNull(config.getOrNull(SemanticsProperties.EditableText)?.text)).joinToString(" ")

    protected fun sees(text: String) = nodes(merged = false).any { text in it.words() }

    /**
     * What [search] finds, now or shortly. Saving writes on another thread, and the form closes a moment after the ledger already
     * shows the change; on a busy machine the next step comes in between.
     */
    protected fun <T : Any> soon(missing: () -> String, search: () -> T?): T {
        repeat(300) { search()?.let { return it }; settle(16); Thread.sleep(10) }
        error(missing())
    }

    protected fun missing(text: String) = "Không có nút “$text”. Đang có: " + nodes().filter { SemanticsActions.OnClick in it.config }.joinToString(" | ") { it.words() }

    /** Presses the first thing that can be pressed and whose words contain [text]. */
    protected fun press(text: String) {
        val target = soon({ missing(text) }) { nodes().firstOrNull { SemanticsActions.OnClick in it.config && text in it.words() } }
        target.config[SemanticsActions.OnClick].action!!()
        settle()
    }

    /** Types into the field whose label or value contains [field]. */
    protected fun type(field: String, text: String) {
        soon({ "Không có ô “$field”" }) { nodes().firstOrNull { SemanticsActions.SetText in it.config && field in it.words() } }.config[SemanticsActions.SetText].action!!(AnnotatedString(text))
        settle(200)
    }
}
