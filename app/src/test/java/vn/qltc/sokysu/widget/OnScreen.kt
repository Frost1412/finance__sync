package vn.qltc.sokysu.widget

import android.app.Application
import android.util.SizeF
import android.view.View
import android.view.View.MeasureSpec
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.RemoteViews
import android.widget.TextView
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import vn.qltc.sokysu.R

/** Laid out as a launcher would, at exactly [size]. */
internal fun onScreen(app: Application, views: RemoteViews, size: SizeF): View {
    val density = app.resources.displayMetrics.density
    val root = views.apply(app, FrameLayout(app))
    fun exact(dp: Float) = MeasureSpec.makeMeasureSpec((dp * density).toInt(), MeasureSpec.EXACTLY)
    // Shrinking text settles on the second pass, exactly as it does on screen.
    repeat(2) { root.measure(exact(size.width), exact(size.height)); root.layout(0, 0, root.measuredWidth, root.measuredHeight) }
    return FrameLayout(app).apply { addView(root); layout(0, 0, root.width, root.height) }.getChildAt(0)
}

internal fun View.all(): List<View> =
    listOf(this) + if (this is ViewGroup) (0 until childCount).flatMap { getChildAt(it).all() } else emptyList()

/** Not View.isShown, which is always false without a window. */
internal fun View.seen(): Boolean = generateSequence(this) { it.parent as? View }.all { it.visibility == View.VISIBLE }

/** Names the user typed may be shortened; everything else has to be readable in full. */
private val shortened = setOf(R.id.widget_row_label, R.id.widget_button)

internal fun checkLayout(app: Application, root: View, where: String) {
    val density = app.resources.displayMetrics.density
    root.all().filter { it.seen() }.forEach { view ->
        val name = where + " " + runCatching { app.resources.getResourceEntryName(view.id) }.getOrDefault("?")
        val parent = view.parent as View
        assertTrue("$name lọt khung", view === root || view.left >= 0 && view.top >= 0 && view.right <= parent.width && view.bottom <= parent.height)
        if (view is TextView && view.text.isNotEmpty()) {
            assertTrue("$name một dòng", view.lineCount <= if (view.id == R.id.widget_empty) 3 else 1)
            if (view.id !in shortened) assertEquals("$name bị cắt bằng dấu …", 0, view.layout.getEllipsisCount(view.lineCount - 1))
            assertTrue("$name tràn ngang", view.layout.getLineMax(0) <= view.width - view.paddingLeft - view.paddingRight + 1)
            assertTrue("$name tràn dọc", view.layout.height <= view.height + density)
        }
        if (view.hasOnClickListeners()) assertTrue("$name nhỏ hơn 44dp", minOf(view.width, view.height) >= 44 * density - 1)
    }
}
