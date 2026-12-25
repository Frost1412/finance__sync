package vn.qltc.sokysu.data

import org.json.JSONArray
import org.json.JSONObject

const val CATEGORY_PREF = "category_book"

/** Icons a custom category can choose from, all drawn by the app itself. */
val categoryIcons = listOf(
    "diamond", "food", "store", "travel", "bag", "bill", "play", "home", "heart", "book", "gift", "star", "cash", "phone", "cards", "clock",
)

data class CustomCategory(val name: String, val icon: String = categoryIcons.first(), val income: Boolean = false)

/**
 * Which categories are offered. Entries store the name itself, so removing or hiding one here never changes an old
 * entry, and names that arrive from the sheet work without being listed. Stays on this device.
 */
data class CategoryBook(val custom: List<CustomCategory> = emptyList(), val hidden: Set<String> = emptySet()) {
    private val icons = custom.associate { it.name to it.icon }

    /** Built-in ones first, then the user's own; "Khác" always closes the list and cannot be hidden. */
    fun options(income: Boolean): List<String> =
        ((if (income) incomeCategories else categories) - OTHER + custom.filter { it.income == income }.map(CustomCategory::name))
            .filter { it !in hidden } + OTHER

    fun icon(name: String): String? = icons[name]
    fun knows(name: String): Boolean = name in categories || name in incomeCategories || name in icons

    fun json(): String = JSONObject()
        .put("custom", JSONArray().apply { custom.forEach { put(JSONObject().put("name", it.name).put("icon", it.icon).put("income", it.income)) } })
        .put("hidden", JSONArray(hidden)).toString()

    /** Everything of both; where they differ, this one wins. */
    fun merge(other: CategoryBook) = CategoryBook(custom + other.custom.filter { !knows(it.name) }, hidden + other.hidden)
}

fun decodeCategories(raw: String?): CategoryBook = runCatching {
    val json = JSONObject(raw!!)
    val rows = json.getJSONArray("custom")
    val hidden = json.getJSONArray("hidden")
    CategoryBook(
        List(rows.length()) { rows.getJSONObject(it) }.map {
            CustomCategory(it.getString("name"), it.optString("icon").takeIf { icon -> icon in categoryIcons } ?: categoryIcons.first(), it.optBoolean("income"))
        }.filter { it.name.isNotBlank() }.distinctBy(CustomCategory::name),
        List(hidden.length()) { hidden.getString(it) }.toSet() - OTHER,
    )
}.getOrDefault(CategoryBook())

private fun validName(name: String, others: List<String>): String {
    val clean = name.trim().replace(Regex("\\s+"), " ")
    require(clean.length in 1..40) { "Nhập tên danh mục từ 1 đến 40 ký tự" }
    require(others.none { searchText(it) == searchText(clean) }) { "Danh mục này đã có" }
    return clean
}

private suspend fun Repository.changeCategories(change: (CategoryBook) -> CategoryBook) =
    dao.upsert(Preference(CATEGORY_PREF, change(decodeCategories(dao.preferenceValue(CATEGORY_PREF))).json()))

suspend fun Repository.addCategory(category: CustomCategory) = changeCategories { book ->
    book.copy(custom = book.custom + category.copy(name = validName(category.name, categories + incomeCategories + book.custom.map(CustomCategory::name))))
}

suspend fun Repository.hideCategory(name: String, hide: Boolean) = changeCategories { book ->
    require(name != OTHER) { "Không thể ẩn danh mục này" }
    book.copy(hidden = if (hide) book.hidden + name else book.hidden - name)
}

/** Old entries keep the name; it is just no longer offered. */
suspend fun Repository.removeCategory(name: String) = changeCategories { book -> book.copy(custom = book.custom.filter { it.name != name }) }

/** A new name moves every entry and limit along, so totals never split in two. */
suspend fun Repository.editCategory(old: String, icon: String, name: String) {
    val book = decodeCategories(dao.preferenceValue(CATEGORY_PREF))
    val next = validName(name, categories + incomeCategories + book.custom.map(CustomCategory::name).filter { it != old })
    changeCategories { current -> current.copy(custom = current.custom.map { if (it.name == old) it.copy(name = next, icon = icon) else it }) }
    if (next != old) moveCategory(old, next)
}
