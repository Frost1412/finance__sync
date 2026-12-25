package vn.qltc.sokysu

import android.app.Application
import android.app.KeyguardManager
import android.graphics.Bitmap
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import vn.qltc.sokysu.data.Entry
import java.io.File

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = Application::class)
class ReceiptsAndLockTest {
    private val app: Application = ApplicationProvider.getApplicationContext()

    private fun photo(width: Int, height: Int): Uri {
        val file = File(app.cacheDir, "photo-$width.png")
        file.outputStream().use { Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.PNG, 100, it) }
        return Uri.fromFile(file)
    }

    private fun entry(id: String, deleted: Boolean = false) =
        Entry(id = id, date = "2026-12-25", time = "10:00", amount = 100, currency = "EUR", merchant = "x", deleted = deleted)

    @Test
    fun picturesAreShrunkKeptWithTheirEntryAndSweptAfterIt() = runBlocking {
        val kept = Receipts.add(app, "a", photo(3000, 1500))
        Receipts.add(app, "b", photo(40, 60))
        Receipts.load(kept, 4000)!!.let { assertEquals(2000 to 1000, it.width to it.height) }
        assertEquals(listOf(kept), Receipts.of(app, "a"))
        assertTrue("Tên gần giống không lẫn sang nhau", Receipts.of(app, "aa").isEmpty())
        Receipts.sweep(app, listOf(entry("a"), entry("b", deleted = true)))
        assertEquals(1 to 0, Receipts.of(app, "a").size to Receipts.of(app, "b").size)
        Receipts.sweep(app, emptyList())
        assertTrue(Receipts.of(app, "a").isEmpty())
    }

    @Test
    fun strangeIdsNeverBecomePathsAndBrokenFilesAreRefused() {
        listOf("../x", "a/b", "", "a.b").forEach { id ->
            assertFalse(Receipts.possible(entry(id)))
            assertTrue(Receipts.of(app, id).isEmpty())
            assertThrows(IllegalArgumentException::class.java) { runBlocking { Receipts.add(app, id, photo(10, 10)) } }
        }
        val text = File(app.cacheDir, "note.txt").apply { writeText("không phải ảnh") }
        assertThrows(IllegalArgumentException::class.java) { runBlocking { Receipts.add(app, "a", Uri.fromFile(text)) } }
        assertTrue(Receipts.of(app, "a").isEmpty())
    }

    @Test
    fun theLockIsOffByDefaultAndNeedsAScreenLock() {
        val keyguard = shadowOf(app.getSystemService(KeyguardManager::class.java))
        assertFalse(AppLock.chosen(app))
        AppLock.choose(app, true)
        assertFalse("Máy không có khóa màn hình thì không được nhốt chủ máy ở ngoài", AppLock.active(app))
        keyguard.setIsDeviceSecure(true)
        assertTrue(AppLock.active(app))
        assertTrue("Vừa mở app", AppLock.due(null, 5))
        assertFalse(AppLock.due(1_000, 1_000 + AppLock.GRACE_MS - 1))
        assertTrue(AppLock.due(1_000, 1_000 + AppLock.GRACE_MS))
        assertTrue("Máy vừa khởi động lại", AppLock.due(1_000, 10))
    }
}
