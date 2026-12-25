package vn.qltc.sokysu

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import vn.qltc.sokysu.khoi.LedgerApp as BlockApp
import vn.qltc.sokysu.ui.AppLang
import vn.qltc.sokysu.ui.AppStrings
import vn.qltc.sokysu.ui.LedgerApp as ClassicApp

/** How the app looks. Every skin works on the same ledger and settings; only its screens and its widget are its own. */
enum class Skin(val code: String) {
    /** The painted ledger: package `ui`. */
    CLASSIC("classic"),
    /** Slabs and large figures, light or dark with the phone: package `khoi`. */
    BLOCK("khoi");

    fun title(s: AppStrings) = when (this) {
        CLASSIC -> s.pick("Cổ điển", "Classic")
        BLOCK -> s.pick("Khối", "Block")
    }

    companion object {
        private const val KEY = "skin"

        private fun prefs(context: Context) = context.getSharedPreferences(AppLang.PREFS, Context.MODE_PRIVATE)

        /** Also used by the widget, which runs without any screen. */
        fun saved(context: Context): Skin = prefs(context).getString(KEY, null).let { code -> entries.firstOrNull { it.code == code } } ?: CLASSIC

        /** The widget follows this file and redraws by itself. */
        fun save(context: Context, skin: Skin) = prefs(context).edit().putString(KEY, skin.code).apply()
    }
}

@Composable
fun SkinnedApp(model: LedgerModel) {
    val skin by model.skin.collectAsStateWithLifecycle()
    when (skin) {
        Skin.CLASSIC -> ClassicApp(model)
        Skin.BLOCK -> BlockApp(model)
    }
}
