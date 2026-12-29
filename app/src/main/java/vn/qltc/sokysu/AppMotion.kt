package vn.qltc.sokysu

import android.content.Context
import android.content.SharedPreferences
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.createLifecycleAwareWindowRecomposer
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import vn.qltc.sokysu.ui.AppLang

@Stable
internal class AppMotion(context: Context) : MotionDurationScale, DefaultLifecycleObserver {
    private val prefs = context.getSharedPreferences(AppLang.PREFS, Context.MODE_PRIVATE)
    private val resolver = context.contentResolver
    private var systemScale by mutableFloatStateOf(readSystemScale())
    var reduced by mutableStateOf(prefs.getBoolean(KEY, false))
        private set

    override val scaleFactor: Float get() = if (reduced) 0f else systemScale

    private val preferenceListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == KEY || key == null) reduced = prefs.getBoolean(KEY, false)
    }
    private val systemListener = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) { systemScale = readSystemScale() }
    }

    fun setReducedMotion(value: Boolean) {
        reduced = value
        prefs.edit().putBoolean(KEY, value).apply()
    }

    override fun onCreate(owner: LifecycleOwner) {
        prefs.registerOnSharedPreferenceChangeListener(preferenceListener)
        resolver.registerContentObserver(Settings.Global.getUriFor(ANIMATOR_DURATION_SCALE), false, systemListener)
        reduced = prefs.getBoolean(KEY, false)
        systemScale = readSystemScale()
    }

    override fun onDestroy(owner: LifecycleOwner) {
        prefs.unregisterOnSharedPreferenceChangeListener(preferenceListener)
        resolver.unregisterContentObserver(systemListener)
    }

    private fun readSystemScale() = Settings.Global.getFloat(resolver, ANIMATOR_DURATION_SCALE, 1f)

    private companion object {
        const val KEY = "reduce_motion"
        const val ANIMATOR_DURATION_SCALE = Settings.Global.ANIMATOR_DURATION_SCALE
    }
}

internal val LocalAppMotion = staticCompositionLocalOf<AppMotion?> { null }

@Composable
internal fun appMotion(): AppMotion {
    val context = LocalContext.current
    return LocalAppMotion.current ?: remember(context) { AppMotion(context) }
}

@Composable
internal fun motionIsOff(): Boolean = LocalAppMotion.current?.scaleFactor == 0f

@OptIn(ExperimentalComposeUiApi::class)
internal fun ComponentActivity.setMotionContent(motion: AppMotion = AppMotion(this), content: @Composable () -> Unit) {
    lifecycle.addObserver(motion)
    val parent = window.decorView.createLifecycleAwareWindowRecomposer(coroutineContext = motion, lifecycle = lifecycle)
    setContent(parent = parent) { CompositionLocalProvider(LocalAppMotion provides motion, content = content) }
}
