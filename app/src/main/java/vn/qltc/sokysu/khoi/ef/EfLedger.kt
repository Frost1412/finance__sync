package vn.qltc.sokysu.khoi.ef

import androidx.compose.ui.graphics.vector.ImageVector
import vn.qltc.sokysu.data.PayMethod

/** Icon of a category by the name it is stored under; anything unknown gets the empty sign. */
fun efCategoryIcon(category: String): ImageVector = when (category) {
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
