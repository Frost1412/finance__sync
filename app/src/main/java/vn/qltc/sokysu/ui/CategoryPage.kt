package vn.qltc.sokysu.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import vn.qltc.sokysu.LedgerModel
import vn.qltc.sokysu.data.CategoryBook
import vn.qltc.sokysu.data.CustomCategory
import vn.qltc.sokysu.data.OTHER
import vn.qltc.sokysu.data.addCategory
import vn.qltc.sokysu.data.categories
import vn.qltc.sokysu.data.categoryIcons
import vn.qltc.sokysu.data.editCategory
import vn.qltc.sokysu.data.income
import vn.qltc.sokysu.data.incomeCategories
import vn.qltc.sokysu.data.removeCategory

/** The user's own categories, for every place that offers or draws one. */
val LocalCategories = staticCompositionLocalOf { CategoryBook() }

@Composable
fun CategoriesScreen(book: CategoryBook, hide: (String, Boolean) -> Unit, edit: (CustomCategory?, Boolean) -> Unit, back: () -> Unit) = Column(Modifier.fillMaxSize()) {
    val s = LocalStrings.current
    PageHead(s.pick("Danh mục", "Categories"), back)
    PageList { groups(book, s, hide, edit) }
}

private fun LazyListScope.groups(book: CategoryBook, s: AppStrings, hide: (String, Boolean) -> Unit, edit: (CustomCategory?, Boolean) -> Unit) {
    listOf(false, true).forEach { income ->
        item("group-$income") {
            LedgerPanel(accent = if (income) Jade else Antique) {
                Headline(if (income) s.pick("Tiền vào", "Money in") else s.pick("Tiền ra", "Money out"), size = 22)
                (if (income) incomeCategories else categories).filter { it != OTHER }.forEach { name ->
                    val hidden = name in book.hidden
                    CategoryLine(name, s.categoryLabel(name), hidden, if (hidden) s.pick("Hiện lại", "Show") else s.pick("Ẩn", "Hide")) { hide(name, !hidden) }
                }
                book.custom.filter { it.income == income }.forEach { CategoryLine(it.name, it.name, false, s.edit) { edit(it, income) } }
                Action(s.pick("Thêm danh mục", "Add a category"), primary = false) { edit(null, income) }
            }
        }
    }
    item("note") {
        Quiet(s.pick("Ẩn hoặc xóa chỉ làm danh mục không còn trong danh sách chọn. Các khoản cũ giữ nguyên tên. Danh sách này lưu trên máy; tên danh mục của từng khoản vẫn đồng bộ lên Sheets.",
            "Hiding or deleting only takes a category off the list to choose from. Older entries keep it. The list stays on this device; the category of each entry still syncs to Sheets."))
    }
}

@Composable
private fun CategoryLine(name: String, label: String, dimmed: Boolean, action: String, click: () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Sigil(categoryIcon(name), if (dimmed) OutlineInk else Antique, Modifier.size(20.dp))
        Text(label, Modifier.weight(1f), color = if (dimmed) Muted else Paper, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        Link(action, click)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CategoryForm(model: LedgerModel, category: CustomCategory?, income: Boolean, close: () -> Unit) {
    val s = LocalStrings.current
    val work = formWork()
    var name by rememberSaveable { mutableStateOf(category?.name.orEmpty()) }
    var icon by rememberSaveable { mutableStateOf(category?.icon ?: categoryIcons.first()) }
    var confirm by rememberSaveable { mutableStateOf(false) }
    TaskPage(if (category == null) s.pick("Danh mục mới", "New category") else s.pick("Sửa danh mục", "Edit category"), work, close, actions = {
        if (category != null) Link(s.pick("Xóa", "Delete"), { confirm = true }, color = Rose)
    }, foot = {
        BigAction(s.pick("Lưu danh mục", "Save category"), enabled = !work.busy) {
            work.submit {
                model.edit { if (category == null) addCategory(CustomCategory(name, icon, income)) else editCategory(category.name, icon, name) }
                close()
            }
        }
    }) {
        Field(s.pick("Tên danh mục", "Category name"), name, { name = it.take(40) })
        Caption(s.pick("BIỂU TƯỢNG", "ICON"), Antique)
        FlowRow(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            categoryIcons.forEachIndexed { index, option ->
                val chosen = option == icon
                Box(
                    Modifier.size(48.dp).background(if (chosen) Jade.copy(alpha = .22f) else PanelRaised, Cut(8f))
                        .border(if (chosen) 1.8.dp else 1.dp, if (chosen) JadeBright else OutlineInk, Cut(8f))
                        .semantics { contentDescription = s.pick("Biểu tượng ${index + 1}", "Icon ${index + 1}") }
                        .selectable(chosen, role = Role.RadioButton) { icon = option },
                    contentAlignment = Alignment.Center,
                ) { Sigil(option, if (chosen) JadeBright else Antique, Modifier.size(21.dp)) }
            }
        }
        if (category != null) Quiet(s.pick("Đổi tên sẽ đổi luôn các khoản và hạn mức đang dùng tên cũ.", "A new name also moves the entries and limits that use the old one."))
    }
    if (confirm && category != null) Confirm(
        s.pick("Xóa danh mục", "Delete category"), s.pick("“${category.name}” sẽ không còn trong danh sách chọn. Các khoản cũ giữ nguyên tên.", "“${category.name}” leaves the list to choose from. Older entries keep it."),
        s.pick("Xóa", "Delete"), { confirm = false }, danger = true,
    ) { confirm = false; work.submit { model.edit { removeCategory(category.name) }; close() } }
}
