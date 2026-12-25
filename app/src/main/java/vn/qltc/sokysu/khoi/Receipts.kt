package vn.qltc.sokysu.khoi

import android.content.ActivityNotFoundException
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import vn.qltc.sokysu.Receipts
import vn.qltc.sokysu.data.Entry
import vn.qltc.sokysu.khoi.ef.Ef
import vn.qltc.sokysu.khoi.ef.EfButton
import vn.qltc.sokysu.khoi.ef.EfConfirm
import vn.qltc.sokysu.khoi.ef.EfFill
import vn.qltc.sokysu.khoi.ef.EfIcons
import vn.qltc.sokysu.khoi.ef.EfSection
import vn.qltc.sokysu.khoi.ef.EfSpace
import vn.qltc.sokysu.khoi.ef.EfTone
import vn.qltc.sokysu.khoi.ef.EfType
import vn.qltc.sokysu.khoi.ef.efRim
import vn.qltc.sokysu.ui.FormWork
import vn.qltc.sokysu.ui.LocalStrings

/** Photos of the bill behind one entry. */
@Composable
internal fun ReceiptStrip(entry: Entry, work: FormWork) {
    if (!Receipts.possible(entry)) return
    val s = LocalStrings.current
    val context = LocalContext.current
    var changes by remember { mutableIntStateOf(0) }
    val files by produceState(emptyList<File>(), entry.id, changes) { value = withContext(Dispatchers.IO) { Receipts.of(context, entry.id) } }
    var open by remember { mutableStateOf<File?>(null) }
    /** Survives the camera app pushing this one out of memory. */
    var target by rememberSaveable { mutableStateOf<Uri?>(null) }
    fun keep(source: Uri) = work.submit {
        Receipts.add(context, entry.id, source)
        withContext(Dispatchers.IO) { Receipts.clearCamera(context) }
        changes++
    }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> uri?.let(::keep) }
    val shoot = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { taken -> if (taken) target?.let(::keep) }
    EfSection(s.pick("Ảnh biên lai", "Receipt photos"))
    if (files.isNotEmpty()) LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(files, key = File::getName) { file ->
            Box(
                Modifier.size(92.dp).background(Ef.colors.surfaceInset).efRim(Ef.colors.border).clickable(role = Role.Button) { open = file },
                contentAlignment = Alignment.Center,
            ) {
                photo(file, 300)?.let { Image(it, s.pick("Ảnh biên lai", "Receipt photo"), Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
            }
        }
    }
    Row(Modifier.padding(vertical = EfSpace.x2).height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(EfSpace.x2)) {
        EfButton(s.pick("Chụp", "Take photo"), {
            val uri = Receipts.cameraTarget(context)
            target = uri
            // A tablet may have no camera app at all; picking a picture still works there.
            try { shoot.launch(uri) } catch (_: ActivityNotFoundException) { target = null }
        }, Modifier.weight(1f).fillMaxHeight(), EfIcons.Camera, EfTone.Secondary, enabled = !work.busy)
        EfButton(s.pick("Chọn ảnh", "Choose photo"), {
            pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }, Modifier.weight(1f).fillMaxHeight(), EfIcons.Image, EfTone.Tertiary, enabled = !work.busy)
    }
    Text(s.pick("Ảnh chỉ nằm trên máy này: không lên Sheets, không có trong bản sao lưu JSON, và mất khi gỡ app.",
        "Photos stay on this device: not on Sheets, not in the JSON backup, and gone when the app is removed."), style = EfType.ui, color = Ef.colors.textMuted)
    open?.let { file ->
        Viewer(file, close = { open = null }) {
            open = null
            work.submit { withContext(Dispatchers.IO) { file.delete() }; changes++ }
        }
    }
}

@Composable
private fun photo(file: File, side: Int): ImageBitmap? =
    produceState<ImageBitmap?>(null, file, side) { value = withContext(Dispatchers.IO) { Receipts.load(file, side)?.asImageBitmap() } }.value

@Composable
private fun Viewer(file: File, close: () -> Unit, delete: () -> Unit) {
    val s = LocalStrings.current
    var zoom by remember { mutableFloatStateOf(1f) }
    var shift by remember { mutableStateOf(Offset.Zero) }
    var confirm by remember { mutableStateOf(false) }
    Dialog(close, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Box(Modifier.fillMaxSize().background(EfFill.ink)) {
            photo(file, 2000)?.let { picture ->
                Image(
                    picture, s.pick("Ảnh biên lai", "Receipt photo"),
                    Modifier.fillMaxSize().pointerInput(Unit) {
                        detectTransformGestures { _, pan, change, _ ->
                            zoom = (zoom * change).coerceIn(1f, 5f)
                            val reach = Offset(size.width * (zoom - 1) / 2, size.height * (zoom - 1) / 2)
                            shift = (shift + pan).let { Offset(it.x.coerceIn(-reach.x, reach.x), it.y.coerceIn(-reach.y, reach.y)) }
                        }
                    }.graphicsLayer { scaleX = zoom; scaleY = zoom; translationX = shift.x; translationY = shift.y },
                    contentScale = ContentScale.Fit,
                )
            }
            Row(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(EfFill.ink.copy(alpha = .8f)).navigationBarsPadding(),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                EfButton(s.close, close, tone = EfTone.Secondary)
                EfButton(s.pick("Xóa ảnh", "Delete photo"), { confirm = true }, tone = EfTone.Danger)
            }
            if (confirm) EfConfirm(
                s.pick("Xác nhận xóa ảnh", "Confirm delete"), s.pick("Xóa ảnh biên lai này?", "Delete this receipt photo?"),
                s.confirm, s.cancel, delete, { confirm = false }, danger = true,
            )
        }
    }
}
