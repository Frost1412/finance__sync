# Sổ Ký Sự

Ứng dụng Android quản lý chi tiêu cá nhân bằng Kotlin, Jetpack Compose, Material 3 và Room. Giao dịch, thẻ, lịch sử nạp tiền và nhật ký đồng bộ được lưu trên thiết bị. Có thể bắt đầu nhập giao dịch khi chưa cấu hình Google Sheets.

## Tải và cài trên Android

**[Tải APK Sổ Ký Sự 1.0](https://github.com/Frost1412/finance__sync/releases/download/v1.0/so-ky-su-1.0.apk)** · Bản debug dành cho Android 8.0 trở lên. [Trang phát hành](https://github.com/Frost1412/finance__sync/releases/tag/v1.0)

### Cài trực tiếp trên điện thoại

1. Mở link tải trên điện thoại. Khi tải xong, mở `so-ky-su-1.0.apk` từ thông báo tải xuống hoặc thư mục **Tải xuống** trong ứng dụng **Tệp**. Nếu đã tải từ máy tính, bạn có thể chép APK sang thư mục này rồi mở.
2. Nếu Android hiện yêu cầu cấp quyền, vào **Cài đặt**, bật **Cho phép từ nguồn này** cho ứng dụng đang mở APK, rồi quay lại màn hình cài đặt. Tên menu có thể khác theo hãng điện thoại. [Hướng dẫn cài APK của Google](https://support.google.com/pixelphone/answer/7391672)
3. Chọn **Cài đặt**, rồi mở **Sổ Ký Sự**. Chọn **Xem sổ mẫu** để thử app. Bạn có thể tắt lại quyền **Cho phép từ nguồn này** sau khi cài.

### Cài qua USB bằng ADB trên Windows

1. Cài Android SDK Platform-Tools. Trên điện thoại, bật **Gỡ lỗi USB** trong **Tùy chọn nhà phát triển**. [Hướng dẫn ADB của Android](https://developer.android.com/tools/adb)
2. Kết nối bằng cáp USB có truyền dữ liệu. Mở khóa điện thoại và chấp nhận yêu cầu cho phép gỡ lỗi USB.
3. Mở PowerShell trong thư mục chứa APK. Nếu `adb` có trong `PATH`, chạy các lệnh sau. Khi `adb devices` hiện trạng thái `device`, lệnh cài sẽ trả về `Success` nếu hoàn tất.

```powershell
adb devices
adb install -r ".\so-ky-su-1.0.apk"
```

Nếu bạn tự build app, thay đường dẫn APK trong lệnh cài bằng `app/build/outputs/apk/debug/app-debug.apk` khi chạy từ thư mục gốc dự án.

## Chạy trên máy phát triển

Cần JDK 21, Android SDK 35 và Android Build Tools 35.0.0. Mở thư mục gốc bằng Android Studio hoặc chạy lệnh sau trong PowerShell. Nếu SDK nằm ở vị trí khác, đặt `ANDROID_HOME` trỏ đến SDK tương ứng.

```powershell
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
node --test apps-script/Code.test.cjs
```

APK nằm ở `app/build/outputs/apk/debug/app-debug.apk` và hỗ trợ Android 8.0 trở lên. Để xem đầy đủ các màn hình, bấm **Xem sổ mẫu** từ **Tổng quan** hoặc **Mở sổ mẫu** trong **Cài đặt**. Sổ mẫu dùng Room trong bộ nhớ của phiên chạy và có thể thử thêm, sửa, đối soát hoặc chia tiền mà không đưa giao dịch mẫu vào sổ chính.

[Ảnh màn Tổng quan với dữ liệu mẫu](docs/tong-quan.webp)

## Các luồng sử dụng

- **Tổng quan** hiển thị chi ròng hôm nay, chi ròng trong tháng, biểu đồ danh mục và ví. Chạm vào ô ngày hoặc tháng để mở chi tiết. Chọn **Phần mình chi** để áp dụng kết quả chia hóa đơn.
- **Nhật ký** gom giao dịch theo ngày. Mở một giao dịch để gán thẻ, sửa, hoàn tiền, hủy, xóa hoặc chia hóa đơn. Chọn **Chia cả ngày** rồi đánh dấu những hóa đơn cần chia. Mỗi lượt chia xử lý một loại tiền tệ. Phần đầu tiên là phần mình và các đơn vị lẻ được phân bổ sao cho tổng khớp hóa đơn. Sau khi lưu, bấm **Copy tóm tắt** để lấy nội dung chia sẻ.
- **Ví & thẻ** quản lý cả thẻ trả trước và trả sau. Thẻ trả trước tính số dư theo giá trị quẹt thẻ ban đầu. Chênh lệch khi khớp số dư được ghi riêng trong lịch sử đối soát. Thẻ trả sau hiển thị chi ròng tháng hiện tại. Khi gán tên Wallet vào thẻ, app lưu bí danh để nhận diện các giao dịch sau.
- **Cài đặt** quản lý kết nối Sheets và nhật ký đồng bộ. Khi mở lại app hoặc bấm **Đồng bộ ngay**, app gửi các bản ghi đang chờ rồi lấy dữ liệu mới theo mốc của máy chủ. Hủy hoặc xóa giao dịch vẫn giữ bản ghi trạng thái để đồng bộ hai chiều.

MVP giữ mỗi số tiền theo đơn vị nhỏ nhất của tiền tệ gốc và hiển thị tổng riêng cho từng loại tiền. Quy đổi tỷ giá và xuất CSV/PDF thuộc giai đoạn v1.1 trong đặc tả. App dùng múi giờ thiết bị cho giao dịch nhập tay. Nên đặt cùng múi giờ trên điện thoại và Apps Script.

## Kết nối Google Sheets

1. Tạo Google Sheet mới và mở **Extensions → Apps Script**. Chép [Code.gs](apps-script/Code.gs) vào dự án, bật hiển thị manifest trong **Project Settings** nếu cần chép [appsscript.json](apps-script/appsscript.json).
2. Thêm các **Script properties** sau.

   | Tên | Giá trị |
   | --- | --- |
   | `SPREADSHEET_ID` | Phần giữa `/d/` và `/edit` trong URL Google Sheet |
   | `API_TOKEN` | Mã ngẫu nhiên dài tối thiểu 16 ký tự |
   | `TIME_ZONE` | Ví dụ `Europe/Berlin` hoặc `Asia/Ho_Chi_Minh` |
   | `DEFAULT_CURRENCY` | Ví dụ `EUR` hoặc `VND`, dùng khi Shortcuts thiếu mã tiền tệ |

3. Chạy `setupLedger` trong Apps Script để cấp quyền Sheets và tạo ba bảng. Tạo **Deploy → New deployment → Web app**, chạy dưới tài khoản của bạn và đặt quyền truy cập **Anyone** nếu tài khoản cho phép.
4. Trong app, vào **Cài đặt → Kết nối**, nhập URL `https://script.google.com/macros/s/…/exec` cùng API token. Android lưu token bằng khóa từ Android Keystore.

Dùng endpoint để ghi hoặc sửa bản ghi, vì cursor đồng bộ được cập nhật khi Apps Script ghi. API gửi lỗi xác thực dưới dạng JSON có `code: 401`. Google Apps Script Content Service cung cấp nội dung qua chuyển hướng, và app xử lý chuyển hướng đến máy chủ Google. [Web Apps](https://developers.google.com/apps-script/guides/web), [Content Service](https://developers.google.com/apps-script/guides/content)

## Nối Apple Shortcuts khi sẵn sàng

Trong **Shortcuts → Automation**, tạo automation **Transaction** cho từng thẻ Wallet cần theo dõi. Chọn **Run Immediately** nếu có trên phiên bản iOS đang dùng. Thêm **Get Contents of URL**, dùng URL `/exec`, phương thức **POST** và kiểu body **JSON**. Đặt các khóa `token`, `amount`, `merchant`, `card_raw` và `tx_type` (`EXPENSE`). Lấy số tiền, tên nơi thanh toán và tên thẻ từ **Shortcut Input** khi iOS cung cấp. Truyền thêm `currency` cho giao dịch khác tiền tệ mặc định. Nếu automation có mã giao dịch ổn định, hãy gửi mã đó trong `id` khi thử lại để tránh trùng. Khi thiếu `id`, mỗi lần POST mới sẽ được cấp UUID. [Apple Support về Transaction trigger](https://support.apple.com/en-mide/guide/shortcuts/apd65c67538a/ios)

## Hướng mỹ thuật

Sổ Ký Sự dùng chữ serif Playfair Display, khung góc vát, màu son và xanh ngọc, họa tiết thiên văn và chuyển trang ngắn. Các tiêu đề và con số dùng tiếng Việt. Tranh bìa đặt tâm sáng về bên phải để tên sổ và ngày dễ đọc trên nền tối. Nguồn tham khảo về cách kết hợp hội họa, typography và chuyển động. [Buổi nói chuyện của Koji Ise tại GDC](https://gdcvault.com/play/1035332/From-Persona-to-Metaphor-ReFantazio), [ATLUS Exclusive Showcase](https://www.youtube.com/watch?v=AMO-eAwvvuY&t=1002s)

Tranh bìa được tạo bằng công cụ ImageGen tích hợp và lưu tại [astral_ledger.webp](app/src/main/res/drawable-nodpi/astral_ledger.webp). Giấy phép font ở [PlayfairDisplay-OFL.txt](app/src/main/assets/licenses/PlayfairDisplay-OFL.txt).

> Original landscape hero illustration for a Vietnamese fantasy personal-finance journal mobile application, rendered as dramatic Renaissance oil painting with dry-brushed graphic ink and screenprinted texture. Storm-black charcoal left half, nearly empty for an app title overlay. On the right half, one enormous meticulously engraved antique brass armillary sphere like a celestial compass, suspended above a dark mountainous city of original Gothic spires, carmine clouds and deep desaturated teal painted sky. Thin concentric chart marks and four point stars, distressed gold leaf, diagonal light and flowing rough red brush marks. Charcoal-to-black edges, premium dramatic art direction, rich tactile brush texture, architectural scale. Keep the armillary readable at phone size, primarily at x=72%, the background at left very dark. 3:2 landscape framing. No characters, text, letters, logos, UI or watermark.
