package vn.qltc.sokysu.data

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** What one saving goal says today. */
data class SavingStatus(val saving: Saving, val today: LocalDate) {
    val left get() = (saving.target - saving.saved).coerceAtLeast(0)
    val done get() = left == 0L
    val progress get() = (saving.saved.toDouble() / saving.target).coerceIn(0.0, 1.0).toFloat()
    private val due = saving.due.takeIf(String::isNotEmpty)?.let(LocalDate::parse)
    val late get() = !done && due != null && due < today

    /** What to put aside each month to make it, or null without a date ahead. The month running counts as one. */
    val monthly: Long? get() {
        if (done || due == null || due < today) return null
        val months = ChronoUnit.MONTHS.between(today.withDayOfMonth(1), due.withDayOfMonth(1)).coerceAtLeast(0) + 1
        return (left + months - 1) / months
    }
}

suspend fun Repository.saveSaving(saving: Saving) {
    currencyCode(saving.currency)
    require(saving.name.isNotBlank() && saving.name.length <= 60) { "Đặt tên cho mục tiêu tiết kiệm" }
    require(saving.target > 0) { "Số tiền phải lớn hơn 0" }
    if (saving.due.isNotEmpty()) LocalDate.parse(saving.due)
    dao.upsert(saving.copy(name = saving.name.trim()))
}

/** Puts money aside, or takes it back with a negative [amount]. Neither is spending or income. */
suspend fun Repository.moveSaving(id: String, amount: Long) {
    require(amount != 0L) { "Số tiền phải lớn hơn 0" }
    require(dao.addToSaving(id, amount) == 1) { "Không thể rút quá số đã để dành" }
}
