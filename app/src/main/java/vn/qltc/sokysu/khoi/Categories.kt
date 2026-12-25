package vn.qltc.sokysu.khoi

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import vn.qltc.sokysu.LedgerModel
import vn.qltc.sokysu.data.CategoryBook
import vn.qltc.sokysu.data.CustomCategory
import vn.qltc.sokysu.data.OTHER
import vn.qltc.sokysu.data.addCategory
import vn.qltc.sokysu.data.categories
import vn.qltc.sokysu.data.categoryIcons
import vn.qltc.sokysu.data.editCategory
import vn.qltc.sokysu.data.incomeCategories
import vn.qltc.sokysu.data.removeCategory
import vn.qltc.sokysu.khoi.ef.*
import vn.qltc.sokysu.ui.LocalStrings
import vn.qltc.sokysu.ui.formWork

@Composable
fun CategoriesScreen(book: CategoryBook, hide: (String, Boolean) -> Unit, edit: (CustomCategory?, Boolean) -> Unit, back: () -> Unit) {
    val s = LocalStrings.current
    var income by rememberSaveable { mutableStateOf(false) }
    val custom = remember(book, income) { book.custom.filter { it.income == income } }
    Column(Modifier.fillMaxSize()) {
        EfHeader(s.pick("Danh mục", "Categories"), leading = { EfHeaderButton(EfIcons.ArrowLeft, s.back, back) }, below = 3.dp)
        EfTabRail(
            listOf(EfTab(s.pick("Tiền ra", "Money out"), EfIcons.ArrowUp), EfTab(s.pick("Tiền vào", "Money in"), EfIcons.ArrowDown)),
            if (income) 1 else 0, { income = it == 1 },
        )
        key(income) {
            LazyColumn(
                Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(horizontal = EfSpace.gutter, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(EfSpace.bars),
            ) {
                item {
                    EfBar(s.pick("Thêm danh mục", "Add a category"), icon = EfIcons.Plus, selected = true, onClick = { edit(null, income) })
                }
                items(custom, key = { it.name }) { category ->
                    EfBar(category.name, icon = efPickedIcon(category.icon), note = s.edit, tail = EfIcons.Edit, onClick = { edit(category, income) })
                }
                items((if (income) incomeCategories else categories).filter { it != OTHER }, key = { it }) { name ->
                    val hidden = name in book.hidden
                    EfBar(
                        s.categoryLabel(name), icon = efCategoryIcon(name, book), muted = hidden,
                        note = if (hidden) s.pick("Hiện lại", "Show") else s.pick("Ẩn", "Hide"),
                        onClick = { hide(name, !hidden) },
                    )
                }
                item {
                    Text(
                        s.pick("Ẩn hoặc xóa chỉ làm danh mục không còn trong danh sách chọn. Các khoản cũ giữ nguyên tên. Danh sách này lưu trên máy; tên danh mục của từng khoản vẫn đồng bộ lên Sheets.",
                            "Hiding or deleting only takes a category off the list to choose from. Older entries keep it. The list stays on this device; the category of each entry still syncs to Sheets."),
                        Modifier.padding(vertical = 12.dp), style = EfType.ui, color = Ef.colors.textMuted,
                    )
                }
            }
        }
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
    val delete = s.pick("Xóa danh mục", "Delete category")
    FullPage(
        if (category == null) s.pick("Danh mục mới", "New category") else s.pick("Sửa danh mục", "Edit category"),
        work, close,
        footer = {
            EfButton(s.pick("Lưu danh mục", "Save category"), {
                work.submit {
                    model.edit { if (category == null) addCategory(CustomCategory(name, icon, income)) else editCategory(category.name, icon, name) }
                    close()
                }
            }, Modifier.weight(1f), EfIcons.Check, size = EfSize.Large, busy = work.busy)
        },
        actions = {
            if (category != null) EfHeaderButton(EfIcons.Trash, delete, { if (!work.busy) confirm = true })
        },
    ) {
        EfTextField(name, { name = it.take(40) }, s.pick("Tên danh mục", "Category name"), Modifier.padding(top = 12.dp))
        EfSection(s.pick("Biểu tượng", "Icon"))
        FlowRow(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            categoryIcons.forEachIndexed { index, option ->
                val chosen = option == icon
                Box(
                    Modifier.size(48.dp).background(if (chosen) EfFill.accent else Ef.colors.surfaceInset).efRim(Ef.colors.barRim)
                        .semantics { contentDescription = s.pick("Biểu tượng ${index + 1}", "Icon ${index + 1}") }
                        .selectable(chosen, role = Role.RadioButton) { icon = option },
                    Alignment.Center,
                ) { Icon(efPickedIcon(option), null, Modifier.size(24.dp), if (chosen) EfFill.ink else Ef.colors.text) }
            }
        }
        if (category != null) Text(
            s.pick("Đổi tên sẽ đổi luôn các khoản và hạn mức đang dùng tên cũ.", "A new name also moves the entries and limits that use the old one."),
            Modifier.padding(top = 12.dp), style = EfType.ui, color = Ef.colors.textMuted,
        )
    }
    if (confirm && category != null) EfConfirm(
        delete, category.name, s.pick("Xóa", "Delete"), s.pick("Hủy", "Cancel"),
        { confirm = false; work.submit { model.edit { removeCategory(category.name) }; close() } },
        { confirm = false }, danger = true,
    )
}
