package vn.qltc.sokysu.khoi

import androidx.compose.runtime.Composable
import vn.qltc.sokysu.LedgerModel
import vn.qltc.sokysu.data.CategoryBook
import vn.qltc.sokysu.data.CustomCategory

@Composable
fun CategoriesScreen(book: CategoryBook, hide: (String, Boolean) -> Unit, edit: (CustomCategory?, Boolean) -> Unit, back: () -> Unit) = Unit

@Composable
fun CategoryForm(model: LedgerModel, category: CustomCategory?, income: Boolean, close: () -> Unit) = Unit
