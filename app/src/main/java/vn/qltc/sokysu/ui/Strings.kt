package vn.qltc.sokysu.ui

import android.content.Context
import androidx.compose.runtime.staticCompositionLocalOf
import vn.qltc.sokysu.data.DashboardRange
import vn.qltc.sokysu.data.Kind
import vn.qltc.sokysu.data.PayMethod
import vn.qltc.sokysu.data.Wording
import vn.qltc.sokysu.data.displayDate
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

enum class AppLang(val code: String, val nativeName: String) {
    EN("en", "English"),
    VI("vi", "Tiếng Việt");

    companion object {
        const val PREFS = "app_prefs"
        const val KEY = "language"

        fun fromCode(code: String?): AppLang = entries.firstOrNull { it.code == code } ?: EN

        /** Also used by the reminder, which runs without any screen. */
        fun saved(context: Context): AppLang =
            fromCode(context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, EN.code))
    }
}

val LocalStrings = staticCompositionLocalOf { enStrings }

data class AppStrings(
    val lang: AppLang,
    val appTitleUpper: String,
    val demoBadge: String,
    val exitDemo: String,
    val syncing: String,
    val syncedStatus: String,
    val localLedger: String,
    val back: String,
    val addTransactionCd: String,
    // Tabs
    val tabDashboard: String,
    val tabJournal: String,
    val tabCards: String,
    val tabSettings: String,
    // Dashboard
    val totalBill: String,
    val myShare: String,
    val viewDemo: String,
    val recentEntries: String,
    // Charts
    val netSpend: String,
    val noCurrencyActivity: (String) -> String,
    val txCount: (Int) -> String,
    val openDay: String,
    val viewMonth: String,
    val byCategory: String,
    val showLess: String,
    val showMoreMethods: (Int) -> String,
    // Journal & Month
    val journalTitle: String,
    val journalEmpty: String,
    val dayEmpty: String,
    val transactionsCaps: String,
    val splitDay: String,
    // Cards
    val cardsTitle: String,
    val cardsSubtitle: String,
    val addCard: String,
    val cardsEmptyHint: String,
    val unassignedWarning: (Int) -> String,
    val prepaidCaps: String,
    val postpaidCaps: String,
    val availableBalance: String,
    val netThisMonth: String,
    val topUp: String,
    val reconcile: String,
    val editCard: String,
    val topupsSection: String,
    val reconciliationCaps: String,
    val topupCaps: String,
    val cardHistorySection: String,
    val cardNoHistory: String,
    val cashLabel: String,
    val assignCardShort: String,
    val unknownCardLabel: String,
    val voidedLabel: String,
    val splitSuffix: String,
    // Settings
    val settingsTitle: String,
    val settingsSubtitle: String,
    val languageTitle: String,
    val languageHint: String,
    val sheetsTitle: String,
    val sheetsConnectedHint: String,
    val sheetsDisconnectedHint: String,
    val pendingChanges: (Int) -> String,
    val connect: String,
    val editConnection: String,
    val syncNow: String,
    val syncingDots: String,
    val paymentMethodsTitle: String,
    val paymentMethodsHint: String,
    val manageCards: String,
    val demoTitle: String,
    val demoHint: String,
    val openDemo: String,
    val syncLogSection: String,
    val syncLogEmpty: String,
    val pushDirection: String,
    val pullDirection: String,
    val successBadge: String,
    val failedBadge: String,
    // Forms
    val close: String,
    val saving: String,
    val editEntryTitle: String,
    val newEntryTitle: String,
    val amountField: String,
    val merchantField: String,
    val typeField: String,
    val methodField: String,
    val currencyCodeField: String,
    val categoryField: String,
    val dateField: String,
    val timeField: String,
    val noteField: String,
    val saveEntry: String,
    val defaultMerchant: String,
    val walletRawPrefix: String,
    val syncSynced: String,
    val syncRetry: String,
    val syncPending: String,
    val noMatchingCardHint: (String) -> String,
    val assignCardField: String,
    val chooseCard: String,
    val saveCardAlias: String,
    val copySummary: String,
    val summaryCopied: String,
    val edit: String,
    val resplit: String,
    val splitBill: String,
    val refund: String,
    val removeSplit: String,
    val voidEntry: String,
    val deleteEntry: String,
    val confirmDelete: String,
    val confirmVoid: String,
    val confirmClearSplit: String,
    val confirm: String,
    val cancel: String,
    val splitTitle: String,
    val currencyField: String,
    val splitEven: String,
    val splitCustom: String,
    val peopleCountField: String,
    val myPortionField: String,
    val personNField: (Int) -> String,
    val mySharePreview: (String) -> String,
    val saveSplit: String,
    val pickOneBillError: String,
    val invalidPeopleError: String,
    val addCardTitle: String,
    val editCardTitle: String,
    val cardNameField: String,
    val cardTypeField: String,
    val initialBalanceField: String,
    val aliasesField: String,
    val cardColorField: String,
    val saveCard: String,
    val colorJade: String,
    val colorCopper: String,
    val colorGold: String,
    val colorViolet: String,
    val reconcileTitle: String,
    val topupTitle: String,
    val currentBalancePrefix: String,
    val actualBalanceLabel: String,
    val topupAmountLabel: String,
    val saveReconcile: String,
    val saveTopup: String,
    val refundTitle: String,
    val refundablePrefix: String,
    val refundAmountField: String,
    val saveRefund: String,
    val connectionTitle: String,
    val endpointField: String,
    val apiTokenField: String,
    val saveConnection: String,
    val disconnect: String,
    val dateError: String,
    val amountError: String,
    val genericSaveError: String,
    val unreadableConfigError: String,
    val dateLocale: Locale,
) : Wording {
    /** For a phrase used in one place only: both languages sit where they are shown. */
    override fun pick(vi: String, en: String): String = if (lang == AppLang.VI) vi else en

    fun days(count: Int): String = pick("$count ngày", if (count == 1) "1 day" else "$count days")

    /** "hôm nay", "ngày mai", "trong 3 ngày", for the middle of a sentence. */
    fun whenDue(date: LocalDate, today: LocalDate): String = when (val left = (date.toEpochDay() - today.toEpochDay()).toInt()) {
        0 -> pick("hôm nay", "today")
        1 -> pick("ngày mai", "tomorrow")
        else -> pick("trong $left ngày", "in $left days")
    }

    fun shortWeekday(day: DayOfWeek): String =
        pick(if (day == DayOfWeek.SUNDAY) "CN" else "T${day.value + 1}", day.getDisplayName(TextStyle.SHORT, Locale.ENGLISH))

    /** Repository messages are written in Vietnamese; map known messages clearly in English. */
    fun saveError(failure: Exception): String {
        val msg = failure.message ?: return genericSaveError
        if (lang == AppLang.VI && msg.any { char -> char in 'À'..'ỹ' }) return msg
        return englishValidation[msg] ?: msg.takeIf { it.isNotBlank() && it.none { char -> char in 'À'..'ỹ' } } ?: genericSaveError
    }

    fun formatCoverDate(today: LocalDate): String {
        val pattern = if (lang == AppLang.VI) "EEEE, dd.MM.yyyy" else "EEEE, MMM dd, yyyy"
        return today.format(DateTimeFormatter.ofPattern(pattern, dateLocale))
            .replaceFirstChar { it.titlecase(dateLocale) }
    }

    fun dateHeading(date: String, today: LocalDate): String = when (date) {
        today.toString() -> if (lang == AppLang.VI) "Hôm nay" else "Today"
        today.minusDays(1).toString() -> if (lang == AppLang.VI) "Hôm qua" else "Yesterday"
        else -> displayDate(date)
    }

    fun rangeLabel(range: DashboardRange): String = when (range) {
        DashboardRange.WEEK -> if (lang == AppLang.VI) "7 ngày" else "7 days"
        DashboardRange.MONTH -> pick("Tháng", "Month")
        DashboardRange.YEAR -> pick("Năm", "Year")
    }

    fun kindTitle(kind: Kind): String = when (kind) {
        Kind.EXPENSE -> if (lang == AppLang.VI) "Chi tiêu" else "Expense"
        Kind.INCOME -> pick("Tiền vào", "Money in")
        Kind.REFUND -> if (lang == AppLang.VI) "Hoàn tiền" else "Refund"
        Kind.TOPUP -> if (lang == AppLang.VI) "Nạp tiền" else "Top-up"
        Kind.VOID -> if (lang == AppLang.VI) "Đã hủy" else "Voided"
    }

    fun cardTypeTitle(prepaid: Boolean): String = if (lang == AppLang.VI) {
        if (prepaid) "Trả trước" else "Trả sau"
    } else {
        if (prepaid) "Prepaid" else "Postpaid"
    }

    override fun categoryLabel(raw: String): String {
        if (lang == AppLang.VI) return raw
        return when (raw) {
            "Ăn uống" -> "Dining"
            "Siêu thị" -> "Groceries"
            "Di chuyển" -> "Transit"
            "Mua sắm" -> "Shopping"
            "Hóa đơn" -> "Bills"
            "Giải trí" -> "Leisure"
            "Nhà ở" -> "Housing"
            "Sức khỏe" -> "Health"
            "Học tập" -> "Learning"
            "Lương" -> "Salary"
            "Thưởng" -> "Bonus"
            "Kinh doanh" -> "Business"
            "Được tặng" -> "Gift"
            "Khác" -> "Other"
            else -> raw
        }
    }

    fun methodLabel(method: PayMethod): String = when (method) {
        PayMethod.MONEY -> cashLabel
        PayMethod.TRANSFER -> pick("Chuyển khoản", "Bank transfer")
        PayMethod.EWALLET -> pick("Ví điện tử", "E-wallet")
        PayMethod.BANK_CARD -> pick("Thẻ ngân hàng", "Bank card")
    }

    fun paymentLabel(key: String, rawLabel: String): String = PayMethod.of(key)?.let(::methodLabel) ?: when {
        key == "unknown" -> if (lang == AppLang.VI) "Thẻ chưa gán" else "Unassigned"
        else -> rawLabel
    }

    fun syncMessage(raw: String): String {
        if (lang == AppLang.VI || raw.isBlank()) return raw
        return when {
            raw == "Đã đồng bộ" -> "Synced"
            raw.startsWith("Đã đồng bộ, bỏ qua") -> "Synced, skipped unreadable rows: " + raw.filter(Char::isDigit)
            raw.startsWith("Không đọc được") && "dòng trên Sheets" in raw -> "Unreadable rows in Sheets: " + raw.substringAfter(": ")
            raw.endsWith("bản ghi chờ gửi lại") -> raw.substringBefore(' ') + " records pending retry"
            raw == "Không có kết nối tới Google Sheets" -> "Cannot reach Google Sheets"
            raw == "Google Sheets phản hồi quá chậm" -> "Google Sheets timed out"
            raw == "Lỗi kết nối Google Sheets" -> "Google Sheets connection error"
            raw == "Không đọc được cấu hình Google Sheets" -> unreadableConfigError
            raw.startsWith("Kiểm tra cấu hình") -> "Check sync settings and sheet formatting"
            else -> raw
        }
    }
}

val enStrings = AppStrings(
    lang = AppLang.EN,
    appTitleUpper = "CHRONICLE LEDGER",
    demoBadge = "SAMPLE LEDGER",
    exitDemo = "Exit sample",
    syncing = "Syncing",
    syncedStatus = "Sync",
    localLedger = "Local only",
    back = "Back",
    addTransactionCd = "Add transaction",
    tabDashboard = "Today",
    tabJournal = "Journal",
    tabCards = "Cards",
    tabSettings = "Settings",
    totalBill = "Full bill",
    myShare = "My share",
    viewDemo = "Open sample",
    recentEntries = "Recent entries",
    netSpend = "NET SPEND",
    noCurrencyActivity = { "No $it transactions in this period." },
    txCount = { n -> if (n == 1) "1 entry" else "$n entries" },
    openDay = "Open day ›",
    viewMonth = "View month ›",
    byCategory = "By category",
    showLess = "Show less",
    showMoreMethods = { "Show $it more" },
    journalTitle = "Journal",
    journalEmpty = "No transactions recorded yet.",
    dayEmpty = "No transactions on this date.",
    transactionsCaps = "TRANSACTIONS",
    splitDay = "Split day",
    cardsTitle = "Wallets & cards",
    cardsSubtitle = "PAYMENT METHODS",
    addCard = "Add card",
    cardsEmptyHint = "Add cards to match Apple Pay transactions and track balances.",
    unassignedWarning = { "$it entries need a card assigned. Open them in Journal to assign." },
    prepaidCaps = "PREPAID",
    postpaidCaps = "POSTPAID",
    availableBalance = "Available balance",
    netThisMonth = "Net spend this month",
    topUp = "Top up",
    reconcile = "Reconcile",
    editCard = "Edit card",
    topupsSection = "Top-ups & adjustments",
    reconciliationCaps = "ADJUSTMENT",
    topupCaps = "TOP-UP",
    cardHistorySection = "Card history",
    cardNoHistory = "No transactions on this card yet.",
    cashLabel = "Cash",
    assignCardShort = "Assign",
    unknownCardLabel = "Unassigned card",
    voidedLabel = "Voided",
    splitSuffix = "Split",
    settingsTitle = "Settings",
    settingsSubtitle = "LEDGER CONFIG",
    languageTitle = "Language / Ngôn ngữ",
    languageHint = "Switch interface language instantly across every screen.",
    sheetsTitle = "Google Sheets",
    sheetsConnectedHint = "Sends after each entry and pulls new ones when the app opens.",
    sheetsDisconnectedHint = "Not connected. Entries stay safely on device.",
    pendingChanges = { "$it pending changes" },
    connect = "Connect",
    editConnection = "Edit connection",
    syncNow = "Sync now",
    syncingDots = "Syncing…",
    paymentMethodsTitle = "Payment methods",
    paymentMethodsHint = "Prepaid cards, postpaid cards, and Apple Pay aliases.",
    manageCards = "Manage cards",
    demoTitle = "Sample ledger",
    demoHint = "Explore charts, splitting, and cards in an isolated sandbox.",
    openDemo = "Open sample",
    syncLogSection = "Sync log",
    syncLogEmpty = "No sync runs recorded yet.",
    pushDirection = "PUSH TO SHEETS",
    pullDirection = "PULL FROM SHEETS",
    successBadge = "Success",
    failedBadge = "Failed",
    close = "Close",
    saving = "Saving…",
    editEntryTitle = "Edit entry",
    newEntryTitle = "New entry",
    amountField = "Amount",
    merchantField = "Merchant",
    typeField = "Type",
    methodField = "Payment method",
    currencyCodeField = "Currency code",
    categoryField = "Category",
    dateField = "Date",
    timeField = "Time",
    noteField = "Note",
    saveEntry = "Save entry",
    defaultMerchant = "Transaction",
    walletRawPrefix = "Wallet name · ",
    syncSynced = "Synced",
    syncRetry = "Retry pending",
    syncPending = "Pending sync",
    noMatchingCardHint = { "Create a card in $it under Cards to assign this entry." },
    assignCardField = "Assign to card",
    chooseCard = "Select card",
    saveCardAlias = "Save card & alias",
    copySummary = "Copy summary",
    summaryCopied = "Summary copied",
    edit = "Edit",
    resplit = "Re-split",
    splitBill = "Split bill",
    refund = "Refund",
    removeSplit = "Clear split",
    voidEntry = "Void entry",
    deleteEntry = "Delete entry",
    confirmDelete = "Delete this entry from the journal and exclude it from balances?",
    confirmVoid = "Mark this entry as voided and exclude it from balances?",
    confirmClearSplit = "Remove the split result from this bill?",
    confirm = "Confirm",
    cancel = "Cancel",
    splitTitle = "Split bill",
    currencyField = "Currency",
    splitEven = "Even split",
    splitCustom = "Custom",
    peopleCountField = "People (2–30)",
    myPortionField = "My share",
    personNField = { "Person $it" },
    mySharePreview = { "My share · $it" },
    saveSplit = "Save split",
    pickOneBillError = "Select at least one bill",
    invalidPeopleError = "Enter between 2 and 30 people",
    addCardTitle = "Add card",
    editCardTitle = "Edit card",
    cardNameField = "Card name",
    cardTypeField = "Card type",
    initialBalanceField = "Opening balance",
    aliasesField = "Wallet aliases (one per line)",
    cardColorField = "Accent color",
    saveCard = "Save card",
    colorJade = "Jade",
    colorCopper = "Copper",
    colorGold = "Antique Gold",
    colorViolet = "Amethyst",
    reconcileTitle = "Reconcile balance",
    topupTitle = "Top up card",
    currentBalancePrefix = "Current balance · ",
    actualBalanceLabel = "Actual balance",
    topupAmountLabel = "Top-up amount",
    saveReconcile = "Save adjustment",
    saveTopup = "Record top-up",
    refundTitle = "Record refund",
    refundablePrefix = " · Refundable: ",
    refundAmountField = "Refund amount",
    saveRefund = "Save refund",
    connectionTitle = "Google Sheets sync",
    endpointField = "Apps Script /exec URL",
    apiTokenField = "API token",
    saveConnection = "Save connection",
    disconnect = "Disconnect",
    dateError = "Check transaction date or time.",
    amountError = "Invalid amount or decimal precision.",
    genericSaveError = "Unable to save. Check your inputs.",
    unreadableConfigError = "Could not read Google Sheets configuration",
    dateLocale = Locale.ENGLISH,
)

val viStrings = AppStrings(
    lang = AppLang.VI,
    appTitleUpper = "SỔ KÝ SỰ",
    demoBadge = "SỔ MẪU",
    exitDemo = "Thoát sổ mẫu",
    syncing = "Đang đồng bộ",
    syncedStatus = "Đồng bộ",
    localLedger = "Sổ cục bộ",
    back = "Quay lại",
    addTransactionCd = "Thêm giao dịch",
    tabDashboard = "Hôm nay",
    tabJournal = "Nhật ký",
    tabCards = "Thẻ",
    tabSettings = "Cài đặt",
    totalBill = "Tổng hóa đơn",
    myShare = "Phần mình chi",
    viewDemo = "Xem sổ mẫu",
    recentEntries = "Ghi chép gần đây",
    netSpend = "CHI RÒNG",
    noCurrencyActivity = { "Chưa có giao dịch bằng $it trong kỳ này." },
    txCount = { "$it giao dịch" },
    openDay = "Mở ngày ›",
    viewMonth = "Xem tháng ›",
    byCategory = "Theo danh mục",
    showLess = "Thu gọn",
    showMoreMethods = { "Xem thêm $it phương thức" },
    journalTitle = "Nhật ký",
    journalEmpty = "Chưa có giao dịch trong nhật ký.",
    dayEmpty = "Chưa có giao dịch trong ngày này.",
    transactionsCaps = "CÁC GIAO DỊCH",
    splitDay = "Chia cả ngày",
    cardsTitle = "Ví & thẻ",
    cardsSubtitle = "PHƯƠNG THỨC THANH TOÁN",
    addCard = "Thêm thẻ",
    cardsEmptyHint = "Tạo thẻ để tự động nhận diện giao dịch Apple Pay và theo dõi số dư.",
    unassignedWarning = { "$it giao dịch cần gán thẻ. Mở giao dịch trong Nhật ký để gán." },
    prepaidCaps = "TRẢ TRƯỚC",
    postpaidCaps = "TRẢ SAU",
    availableBalance = "Số dư khả dụng",
    netThisMonth = "Chi ròng tháng này",
    topUp = "Nạp tiền",
    reconcile = "Khớp số dư",
    editCard = "Sửa thẻ",
    topupsSection = "Nạp tiền & đối soát",
    reconciliationCaps = "ĐỐI SOÁT",
    topupCaps = "NẠP TIỀN",
    cardHistorySection = "Lịch sử thẻ",
    cardNoHistory = "Thẻ này chưa có giao dịch.",
    cashLabel = "Tiền mặt",
    assignCardShort = "Gán thẻ",
    unknownCardLabel = "Thẻ chưa xác định",
    voidedLabel = "Đã hủy",
    splitSuffix = "Đã chia",
    settingsTitle = "Cài đặt",
    settingsSubtitle = "TÙY CHỈNH SỔ",
    languageTitle = "Ngôn ngữ / Language",
    languageHint = "Đổi ngôn ngữ giao diện ngay lập tức trên mọi màn hình.",
    sheetsTitle = "Google Sheets",
    sheetsConnectedHint = "Tự gửi sau mỗi lần ghi và tải khoản mới khi mở app.",
    sheetsDisconnectedHint = "Chưa kết nối. Giao dịch được lưu trên thiết bị.",
    pendingChanges = { "$it thay đổi chờ gửi" },
    connect = "Kết nối",
    editConnection = "Sửa kết nối",
    syncNow = "Đồng bộ ngay",
    syncingDots = "Đang đồng bộ…",
    paymentMethodsTitle = "Phương thức thanh toán",
    paymentMethodsHint = "Thẻ trả trước, thẻ trả sau và bí danh Apple Pay.",
    manageCards = "Quản lý thẻ",
    demoTitle = "Sổ mẫu",
    demoHint = "Thử ghi giao dịch và chia hóa đơn trong một sổ riêng.",
    openDemo = "Mở sổ mẫu",
    syncLogSection = "Nhật ký đồng bộ",
    syncLogEmpty = "Chưa có lần đồng bộ nào.",
    pushDirection = "GỬI LÊN SHEETS",
    pullDirection = "TẢI TỪ SHEETS",
    successBadge = "Thành công",
    failedBadge = "Thất bại",
    close = "Đóng",
    saving = "Đang lưu…",
    editEntryTitle = "Sửa giao dịch",
    newEntryTitle = "Ghi giao dịch",
    amountField = "Số tiền",
    merchantField = "Nơi giao dịch",
    typeField = "Loại giao dịch",
    methodField = "Phương thức",
    currencyCodeField = "Mã tiền tệ",
    categoryField = "Danh mục",
    dateField = "Ngày",
    timeField = "Giờ",
    noteField = "Ghi chú",
    saveEntry = "Lưu giao dịch",
    defaultMerchant = "Giao dịch",
    walletRawPrefix = "Tên từ Wallet · ",
    syncSynced = "Đã đồng bộ",
    syncRetry = "Chờ thử lại",
    syncPending = "Chờ đồng bộ",
    noMatchingCardHint = { "Tạo thẻ có tiền tệ $it trong mục Thẻ để gán giao dịch." },
    assignCardField = "Gán vào thẻ",
    chooseCard = "Chọn thẻ",
    saveCardAlias = "Lưu thẻ và bí danh",
    copySummary = "Copy tóm tắt",
    summaryCopied = "Đã copy tóm tắt",
    edit = "Sửa",
    resplit = "Chia lại",
    splitBill = "Chia hóa đơn",
    refund = "Hoàn tiền",
    removeSplit = "Bỏ chia",
    voidEntry = "Hủy giao dịch",
    deleteEntry = "Xóa khỏi sổ",
    confirmDelete = "Xóa giao dịch khỏi nhật ký và ngừng tính vào số dư?",
    confirmVoid = "Đánh dấu giao dịch đã hủy và ngừng tính vào số dư?",
    confirmClearSplit = "Bỏ kết quả chia của hóa đơn này?",
    confirm = "Xác nhận",
    cancel = "Quay lại",
    splitTitle = "Chia hóa đơn",
    currencyField = "Tiền tệ",
    splitEven = "Chia đều",
    splitCustom = "Tùy chỉnh",
    peopleCountField = "Số người (2–30)",
    myPortionField = "Phần mình",
    personNField = { "Người $it" },
    mySharePreview = { "Phần mình · $it" },
    saveSplit = "Lưu kết quả chia",
    pickOneBillError = "Chọn ít nhất một hóa đơn",
    invalidPeopleError = "Nhập từ 2 đến 30 người",
    addCardTitle = "Thêm thẻ",
    editCardTitle = "Sửa thẻ",
    cardNameField = "Tên thẻ",
    cardTypeField = "Loại thẻ",
    initialBalanceField = "Số dư ban đầu",
    aliasesField = "Bí danh Wallet (mỗi dòng một tên)",
    cardColorField = "Màu nhận diện",
    saveCard = "Lưu thẻ",
    colorJade = "Lục ngọc",
    colorCopper = "Đỏ đồng",
    colorGold = "Vàng cổ",
    colorViolet = "Tím",
    reconcileTitle = "Khớp số dư",
    topupTitle = "Nạp tiền",
    currentBalancePrefix = "Số dư hiện tại · ",
    actualBalanceLabel = "Số dư thực tế",
    topupAmountLabel = "Số tiền nạp",
    saveReconcile = "Lưu kết quả đối soát",
    saveTopup = "Ghi nhận tiền nạp",
    refundTitle = "Ghi nhận hoàn tiền",
    refundablePrefix = " · Còn có thể hoàn ",
    refundAmountField = "Số tiền hoàn",
    saveRefund = "Lưu khoản hoàn",
    connectionTitle = "Kết nối Google Sheets",
    endpointField = "URL Apps Script /exec",
    apiTokenField = "API token",
    saveConnection = "Lưu kết nối",
    disconnect = "Ngắt kết nối",
    dateError = "Kiểm tra lại ngày hoặc giờ giao dịch.",
    amountError = "Số tiền hoặc số chữ số thập phân không hợp lệ.",
    genericSaveError = "Không thể lưu. Kiểm tra dữ liệu đã nhập.",
    unreadableConfigError = "Không đọc được cấu hình Google Sheets",
    dateLocale = Locale.forLanguageTag("vi-VN"),
)

fun stringsFor(lang: AppLang): AppStrings = if (lang == AppLang.VI) viStrings else enStrings

private val englishValidation = mapOf(
    "Tệp không phải bản sao lưu Sổ Ký Sự hoặc đã bị hỏng" to "This is not a Chronicle backup, or the file is damaged.",
    "Nhập API token có ít nhất 16 ký tự" to "Enter an API token with at least 16 characters.",
    "Số tiền phải lớn hơn 0" to "Amount must be greater than 0.",
    "Giao dịch đã bị hủy hoặc xóa" to "This entry was voided or deleted.",
    "Tiền tệ giao dịch phải khớp với thẻ" to "Entry currency must match the selected card.",
    "Giao dịch đã có hoàn tiền liên kết" to "This entry already has linked refunds.",
    "Giá trị hoàn tiền vượt quá giao dịch gốc hoặc phương thức thanh toán đã thay đổi" to "Refund exceeds original entry or payment method changed.",
    "Chọn thẻ trả trước để nạp tiền" to "Choose a prepaid card to record a top-up.",
    "Hủy các giao dịch hoàn tiền liên kết trước" to "Void linked refunds first.",
    "Không tìm thấy giao dịch" to "Entry not found.",
    "Số tiền hoàn vượt quá phần có thể hoàn" to "Refund amount exceeds what can still be refunded.",
    "Nhập tên thẻ hợp lệ" to "Enter a valid card name.",
    "Tên hoặc bí danh đã được dùng cho một thẻ cùng tiền tệ" to "That name or alias is already used by another card in this currency.",
    "Không thể đổi tiền tệ của thẻ đã có lịch sử" to "Cannot change the currency of a card that already has history.",
    "Không thể xóa thẻ đã có giao dịch hoặc lịch sử nạp tiền" to "Cannot delete a card that already has entries or top-ups.",
    "Ngày reset phải từ 1 đến 31" to "Reset day must be between 1 and 31.",
    "Chỉ reset được thẻ trả trước" to "Only prepaid cards can be reset.",
    "Hạn mức phải lớn hơn 0" to "Limit must be greater than 0.",
    "Chỉ chốt được hôm nay hoặc hôm qua" to "Only today or yesterday can be closed.",
    "Không tìm thấy thẻ" to "Card not found.",
    "Chọn thẻ trả trước và nhập số tiền dương" to "Choose a prepaid card and enter a positive amount.",
    "Giao dịch đã biến mất" to "Entry no longer exists.",
    "Chọn hóa đơn chi tiêu cùng ngày và tiền tệ" to "Choose expense entries from the same day and currency.",
    "Tổng các phần phải bằng tổng hóa đơn" to "Shares must add up to the bill total.",
    "Tỷ giá phải lớn hơn 0" to "Exchange rate must be greater than 0.",
    "Ngày phải từ 1 đến 31" to "The day must be between 1 and 31.",
    "Tên người dài quá 60 ký tự" to "A name can have at most 60 characters.",
    "Số tiền trả phải lớn hơn 0 và không quá số còn nợ" to "Enter more than 0 and at most what is still owed.",
    "Nhập tên danh mục từ 1 đến 40 ký tự" to "Enter a category name of 1 to 40 characters.",
    "Danh mục này đã có" to "This category already exists.",
    "Không thể ẩn danh mục này" to "This category cannot be hidden.",
    "Đặt tên cho mục tiêu tiết kiệm" to "Give the savings goal a name.",
    "Không thể rút quá số đã để dành" to "You cannot take out more than you have saved.",
    "Không đọc được ảnh này" to "This picture could not be read.",
)
