package vn.qltc.sokysu

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import vn.qltc.sokysu.data.Entry
import vn.qltc.sokysu.data.newId
import java.io.File
import kotlin.math.max

/**
 * Pictures of bills, in the private folder of the app and nowhere else: neither the sheet nor a JSON backup has them.
 * A file is named after its entry, so no table is needed to find it again.
 */
object Receipts {
    /** Enough to read small print on a long bill, at roughly 300 KB a picture. */
    private const val LONG_SIDE = 2000
    private const val QUALITY = 80
    /** Ids can come from a sheet or a file; only these characters may become part of a path. */
    private val safeId = Regex("[A-Za-z0-9_-]{1,96}")

    private fun folder(context: Context) = File(context.filesDir, "receipts")
    private fun camera(context: Context) = File(context.cacheDir, "camera")

    fun possible(entry: Entry): Boolean = entry.id.matches(safeId)

    fun of(context: Context, entryId: String): List<File> =
        if (!entryId.matches(safeId)) emptyList()
        else folder(context).listFiles { file -> owner(file) == entryId }.orEmpty().sortedBy(File::lastModified)

    private fun owner(file: File) = file.name.substringBefore('.')

    /** Stores a smaller copy. Drawing it anew also drops the place and device a photo carries along. */
    suspend fun add(context: Context, entryId: String, source: Uri): File = withContext(Dispatchers.IO) {
        require(entryId.matches(safeId))
        val picture = requireNotNull(runCatching { read(context, source, LONG_SIDE) }.getOrNull()) { "Không đọc được ảnh này" }
        val target = File(folder(context).apply { mkdirs() }, "$entryId.${newId()}.jpg")
        val draft = File(target.path + ".part")
        draft.outputStream().use { check(picture.compress(Bitmap.CompressFormat.JPEG, QUALITY, it)) }
        check(draft.renameTo(target))
        target
    }

    fun load(file: File, longSide: Int): Bitmap? = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, bounds)
        BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample(bounds, longSide) })
    }.getOrNull()

    /** Where the camera app may put the next picture. */
    fun cameraTarget(context: Context): Uri {
        val file = File(camera(context).apply { mkdirs() }, "receipt.jpg")
        return FileProvider.getUriForFile(context, "${context.packageName}.files", file)
    }

    fun clearCamera(context: Context) { camera(context).deleteRecursively() }

    /** Removes pictures whose entry was deleted here, or is gone after a sync from elsewhere. */
    fun sweep(context: Context, entries: List<Entry>) {
        val files = folder(context).listFiles().orEmpty()
        if (files.isEmpty()) return
        val kept = entries.filter { !it.deleted }.mapTo(HashSet(), Entry::id)
        files.filter { owner(it) !in kept || it.name.endsWith(".part") }.forEach(File::delete)
    }

    private fun sample(bounds: BitmapFactory.Options, longSide: Int): Int {
        var step = 1
        while (max(bounds.outWidth, bounds.outHeight) / (step * 2) >= longSide) step *= 2
        return step
    }

    private fun read(context: Context, source: Uri, longSide: Int): Bitmap? {
        val resolver = context.contentResolver
        if (Build.VERSION.SDK_INT >= 28) return ImageDecoder.decodeBitmap(ImageDecoder.createSource(resolver, source)) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val scale = longSide.toFloat() / max(info.size.width, info.size.height)
            if (scale < 1) decoder.setTargetSize((info.size.width * scale).toInt().coerceAtLeast(1), (info.size.height * scale).toInt().coerceAtLeast(1))
        }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(source)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        val picture = resolver.openInputStream(source)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample(bounds, longSide) })
        } ?: return null
        // Older decoders ignore how the phone was held.
        val turn = resolver.openInputStream(source)?.use {
            when (ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
        } ?: 0f
        return if (turn == 0f) picture else Bitmap.createBitmap(picture, 0, 0, picture.width, picture.height, Matrix().apply { postRotate(turn) }, true)
    }
}
