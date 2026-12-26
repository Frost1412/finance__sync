package vn.qltc.sokysu

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.hardware.biometrics.BiometricManager.Authenticators.BIOMETRIC_WEAK
import android.hardware.biometrics.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import vn.qltc.sokysu.ui.AppLang
import vn.qltc.sokysu.ui.stringsFor

/**
 * Asks for the fingerprint, face or screen lock of the phone itself; the app keeps no secret of its own.
 * Off until the user turns it on. A phone without a screen lock cannot be asked, so it is never locked out.
 */
object AppLock {
    private const val ON = "app_lock"
    /** Long enough to look something up in another app, or to pick a file, without unlocking again. */
    const val GRACE_MS = 60_000L

    private fun prefs(context: Context) = context.getSharedPreferences(AppLang.PREFS, Context.MODE_PRIVATE)
    private fun keyguard(context: Context) = context.getSystemService(KeyguardManager::class.java)

    fun available(context: Context): Boolean = keyguard(context).isDeviceSecure
    fun chosen(context: Context): Boolean = prefs(context).getBoolean(ON, false)
    fun choose(context: Context, value: Boolean) = prefs(context).edit().putBoolean(ON, value).apply()
    fun active(context: Context): Boolean = chosen(context) && available(context)

    /** [left] is when the app went to the background, or null right after it was started. */
    fun due(left: Long?, now: Long): Boolean = left == null || now - left >= GRACE_MS || now < left

    @Suppress("DEPRECATION")
    fun credentialIntent(context: Context, title: String): Intent? = keyguard(context).createConfirmDeviceCredentialIntent(title, null)
}

/** The lock of one open activity. Create it before the activity is started. */
class Gate(private val activity: ComponentActivity) {
    var locked by mutableStateOf(AppLock.active(activity) && AppLock.due(left, SystemClock.elapsedRealtime()))
        private set
    /** The prompt comes up by itself once per return; after "cancel" it waits for a tap. */
    private var offered = false
    private var waiting: ((Boolean) -> Unit)? = null
    private val credential = activity.registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        finish(it.resultCode == Activity.RESULT_OK)
    }

    fun started() {
        if (!AppLock.active(activity)) locked = false
        else if (AppLock.due(left, SystemClock.elapsedRealtime())) locked = true
    }

    fun resumed() {
        if (!locked || offered) return
        offered = true
        unlock()
    }

    /** Another page of the app opens before this one has stopped, and must not find it locked. */
    fun paused() { if (!locked) left = SystemClock.elapsedRealtime() }

    fun stopped() {
        if (!locked) left = SystemClock.elapsedRealtime()
        // Asking for the PIN can itself cover the app; that is not a new visit.
        if (waiting == null) offered = false
    }

    fun unlock() = confirm { if (it) { left = SystemClock.elapsedRealtime(); locked = false } }

    private fun finish(success: Boolean) {
        waiting.also { waiting = null }?.invoke(success)
    }

    /** Asks the owner of the phone to confirm, for unlocking as well as for changing the setting. */
    fun confirm(done: (Boolean) -> Unit) {
        if (waiting != null) return
        val s = stringsFor(AppLang.saved(activity))
        val title = s.pick("Mở khóa Sổ Ký Sự", "Unlock Chronicle")
        waiting = done
        if (Build.VERSION.SDK_INT < 30) {
            val intent = AppLock.credentialIntent(activity, title)
            return if (intent == null) finish(true) else credential.launch(intent)
        }
        BiometricPrompt.Builder(activity).setTitle(title).setAllowedAuthenticators(BIOMETRIC_WEAK or DEVICE_CREDENTIAL).build()
            .authenticate(CancellationSignal(), activity.mainExecutor, object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = finish(true)
                override fun onAuthenticationError(code: Int, message: CharSequence) = finish(false)
            })
    }

    private companion object {
        /** Kept for the process, so turning the phone or a rebuilt activity does not ask again. */
        var left: Long? = null
    }
}
