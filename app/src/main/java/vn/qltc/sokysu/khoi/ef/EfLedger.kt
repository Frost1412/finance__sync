package vn.qltc.sokysu.khoi.ef

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.vector.ImageVector
import vn.qltc.sokysu.data.CategoryBook
import vn.qltc.sokysu.data.PayMethod
import vn.qltc.sokysu.ui.LocalCategories

/** Icon of a category by the name it is stored under: the one its owner chose, or the built-in one. */
@Composable
@ReadOnlyComposable
fun efCategoryIcon(category: String): ImageVector = efCategoryIcon(category, LocalCategories.current)

/** The same where nothing is being composed. */
fun efCategoryIcon(category: String, book: CategoryBook): ImageVector = book.icon(category)?.let(::efPickedIcon) ?: when (category) {
    "Ăn uống" -> EfIcons.Food
    "Siêu thị" -> EfIcons.Market
    "Di chuyển" -> EfIcons.Train
    "Mua sắm" -> EfIcons.Shop
    "Hóa đơn" -> EfIcons.Bill
    "Giải trí" -> EfIcons.Ticket
    "Nhà ở" -> EfIcons.Home
    "Sức khỏe" -> EfIcons.Heart
    "Học tập" -> EfIcons.Book
    "Lương" -> EfIcons.Coins
    "Thưởng" -> EfIcons.Star
    "Kinh doanh" -> EfIcons.Briefcase
    "Được tặng" -> EfIcons.Gift
    else -> EfIcons.Empty
}

fun efMethodIcon(method: PayMethod): ImageVector = when (method) {
    PayMethod.MONEY -> EfIcons.Cash
    PayMethod.TRANSFER -> EfIcons.Transfer
    PayMethod.EWALLET -> EfIcons.Wallet
    PayMethod.BANK_CARD -> EfIcons.CreditCard
}

/** The kit's drawing for each name in `data.categoryIcons`. */
fun efPickedIcon(name: String): ImageVector = when (name) {
    "food" -> EfIcons.Food
    "store" -> EfIcons.Market
    "travel" -> EfIcons.Train
    "bag" -> EfIcons.Shop
    "bill" -> EfIcons.Bill
    "play" -> EfIcons.Ticket
    "home" -> EfIcons.Home
    "heart" -> EfIcons.Heart
    "book" -> EfIcons.Book
    "gift" -> EfIcons.Gift
    "star" -> EfIcons.Star
    "cash" -> EfIcons.Cash
    "phone" -> EfIcons.Phone
    "cards" -> EfIcons.CreditCard
    "clock" -> EfIcons.Clock
    else -> EfIcons.Grid
}
