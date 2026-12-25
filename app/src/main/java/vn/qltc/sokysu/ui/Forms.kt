package vn.qltc.sokysu.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import vn.qltc.sokysu.data.newId

internal const val KEEP = "keep"

class FormWork(private val scope: CoroutineScope, private val s: AppStrings) {
    /** Fixed per form, so a second tap on save updates the same record. */
    val id = newId()
    var error by mutableStateOf("")
        private set
    var busy by mutableStateOf(false)
        private set

    fun submit(action: suspend () -> Unit) {
        if (busy) return
        busy = true
        error = ""
        scope.launch {
            try {
                action()
            } catch (e: CancellationException) {
                throw e
            } catch (_: java.time.DateTimeException) {
                error = s.dateError
            } catch (_: ArithmeticException) {
                error = s.amountError
            } catch (e: Exception) {
                error = s.saveError(e)
            } finally {
                busy = false
            }
        }
    }
}

@Composable
fun formWork(): FormWork {
    val scope = rememberCoroutineScope()
    val s = LocalStrings.current
    return remember(scope, s) { FormWork(scope, s) }
}

internal fun copy(context: Context, text: String) {
    val clipboard = context.getSystemService(ClipboardManager::class.java)
    clipboard.setPrimaryClip(ClipData.newPlainText("Split summary", text))
}
