package vn.qltc.sokysu.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import vn.qltc.sokysu.AppLock
import vn.qltc.sokysu.Gate
import vn.qltc.sokysu.Skin
import vn.qltc.sokysu.setMotionContent
import vn.qltc.sokysu.khoi.LockCover
import vn.qltc.sokysu.khoi.ef.EfStrings
import vn.qltc.sokysu.khoi.ef.EfTheme
import vn.qltc.sokysu.khoi.widget.SetupScreen
import vn.qltc.sokysu.ui.AppLang
import vn.qltc.sokysu.ui.LocalStrings
import vn.qltc.sokysu.ui.LockedApp
import vn.qltc.sokysu.ui.stringsFor

/** The settings of one placed widget: opened from the settings of the app, and by launchers that offer them on the widget itself. */
class WidgetSetupActivity : ComponentActivity() {
    private lateinit var gate: Gate

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Launchers have to be able to open this page, so it is open to others too; for them it only knows widgets of its own.
        val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        val manager = getSystemService(AppWidgetManager::class.java)
        val kind = runCatching { manager?.getAppWidgetInfo(id)?.provider }.getOrNull()?.let { place -> WidgetKind.entries.firstOrNull { it.component(this) == place } }
        if (kind == null) { setResult(RESULT_CANCELED); return finish() }
        // A widget is complete without any of this. Whoever leaves while placing one still wants it.
        setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id))
        if (Skin.saved(this) != Skin.BLOCK) return finish()

        val clear = android.graphics.Color.TRANSPARENT
        enableEdgeToEdge(SystemBarStyle.auto(clear, clear), SystemBarStyle.dark(clear))
        window.setBackgroundDrawable(ColorDrawable(if (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES) 0xFF0C1012.toInt() else 0xFFDCDADA.toInt()))
        gate = Gate(this)
        secure()
        val size = shownSize(manager.getAppWidgetOptions(id), kind.sizes)
        setMotionContent {
            val lang = remember { AppLang.saved(this) }
            val data by produceState<WidgetData?>(null) { value = withContext(Dispatchers.IO) { LedgerWidget.widgetData(applicationContext) } }
            LockedApp(gate, ::secure, { LockCover(it) }) {
                EfTheme(isSystemInDarkTheme(), if (lang == AppLang.EN) EfStrings.English else EfStrings.Vietnamese) {
                    CompositionLocalProvider(LocalStrings provides remember(lang) { stringsFor(lang) }) {
                        SetupScreen(kind, size, data, remember { WidgetSetups.load(this, id) }, { WidgetSetups.save(applicationContext, id, it); LedgerWidget.redraw(applicationContext, kind); finish() }, ::finish)
                    }
                }
            }
        }
    }

    /** With the lock on, Recents and screenshots show nothing either. */
    private fun secure() {
        if (AppLock.chosen(this)) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE) else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
    }

    override fun onStart() { super.onStart(); if (::gate.isInitialized) gate.started() }
    override fun onResume() { super.onResume(); if (::gate.isInitialized) gate.resumed() }
    override fun onPause() { super.onPause(); if (::gate.isInitialized) gate.paused() }
    override fun onStop() { super.onStop(); if (::gate.isInitialized) gate.stopped() }

    companion object {
        fun open(context: Context, id: Int) = Intent(context, WidgetSetupActivity::class.java).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
    }
}
