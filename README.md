# Sổ Ký Sự

**© 2026 Frost1412 · Bảo lưu mọi quyền.** [Thông báo bản quyền](LICENSE)

Sổ chi tiêu cá nhân trên Android, viết bằng Kotlin, Jetpack Compose, Material 3 và Room. Bạn có thể nhập giao dịch ngoại tuyến, quản lý nhiều thẻ, chia hóa đơn và xem chi tiêu theo ngày hoặc tháng. Nếu thanh toán bằng Apple Pay trên iPhone, bạn có thể dùng Phím tắt để gửi giao dịch vào sổ.

**[Tải APK chính thức](https://github.com/Frost1412/finance__sync/releases/latest/download/so-ky-su.apk)** · [Trang phát hành](https://github.com/Frost1412/finance__sync/releases/latest) · [Ảnh màn Tổng quan với dữ liệu mẫu](docs/tong-quan.webp) · [Ảnh biểu đồ chi tiết](docs/bieu-do.webp)

## Cài ứng dụng Android

Bản phát hành chính thức là APK release đã ký, dành cho Android 8.0 trở lên.

1. Tải `so-ky-su.apk` từ link ở đầu trang. Mở tệp từ thông báo tải xuống hoặc thư mục **Tải xuống** trong ứng dụng **Tệp**. Nếu tải trên máy tính, bạn cũng có thể chép APK vào thư mục này trên điện thoại.
2. Nếu Android yêu cầu cấp quyền, mở **Cài đặt** từ hộp thoại đó, bật **Cho phép từ nguồn này** cho ứng dụng đang mở APK, rồi quay lại. Tên tùy chọn có thể khác theo hãng điện thoại. [Hướng dẫn cài APK của Google](https://support.google.com/pixelphone/answer/7391672)
3. Chọn **Cài đặt → Mở**. Bạn có thể bắt đầu ghi giao dịch ngay hoặc bấm **Xem sổ mẫu** để thử. Sổ mẫu dùng dữ liệu riêng trong bộ nhớ của phiên chạy.

### Chuyển từ bản thử nghiệm 1.0 sang bản chính thức

Bản thử nghiệm 1.0 và bản chính thức có chữ ký khác nhau, nên Android yêu cầu gỡ bản thử nghiệm trước khi cài bản chính thức. **Gỡ ứng dụng sẽ xóa dữ liệu đang lưu trên điện thoại.** Nếu bản thử nghiệm có giao dịch thật, hãy kết nối Google Sheets trên bản đó, bấm **Đồng bộ ngay**, kiểm tra thay đổi chờ gửi đã hết và dữ liệu đã có trong Sheets. Sau đó gỡ bản thử nghiệm, cài bản chính thức và kết nối lại cùng URL và token để tải dữ liệu về. Các lần cập nhật giữa những bản chính thức dùng cùng khóa ký có thể cài đè. [Tài liệu chữ ký ứng dụng Android](https://developer.android.com/studio/publish/app-signing)

### Cài qua USB bằng ADB

1. Cài Android SDK Platform-Tools và mở PowerShell trong thư mục chứa APK phát hành. Nếu chạy lệnh từ thư mục khác, dùng đường dẫn đầy đủ đến APK.
2. Trên điện thoại, bật **Gỡ lỗi USB** trong **Tùy chọn nhà phát triển**. Cắm cáp USB có truyền dữ liệu, mở khóa điện thoại và xác nhận yêu cầu tin cậy máy tính. [Hướng dẫn ADB của Android](https://developer.android.com/tools/adb)
3. Chạy `adb devices` để kiểm tra điện thoại có trạng thái `device`. Chạy lệnh cài và chờ kết quả `Success`.

```powershell
adb devices
adb install -r ".\so-ky-su.apk"
```

## Kết nối Apple Pay trên iPhone với sổ Android

**iPhone và Apple Wallet → Phím tắt → Google Apps Script → Google Sheets → Sổ Ký Sự trên Android**

Cần một thẻ thanh toán đã thêm vào Apple Wallet trên iPhone, một Google Sheet bạn có quyền chỉnh sửa và ứng dụng Android. Phím tắt này xử lý các lần chạm thanh toán mới được Wallet phát hiện trên thẻ đã chọn. Giao dịch nhập tay vẫn lưu trên Android khi ngoại tuyến. [Tài liệu trigger Transaction của Apple](https://support.apple.com/en-mide/guide/shortcuts/apd65c67538a/ios)

Kho mã cũng có [mẫu nguồn phím tắt](ios/So-Ky-Su-Apple-Pay.cherri) để tự biên dịch và ký. Mẫu hỏi URL và token khi nhập trên thiết bị. [Tài liệu ký phím tắt của Apple](https://support.apple.com/guide/shortcuts-mac/apd455c82f02/mac)

### 1. Tạo Google Sheet và địa chỉ nhận giao dịch

1. Tạo một Google Sheet trống. Trong URL của Sheet, sao chép chuỗi nằm giữa `/d/` và `/edit`. Đây là ID của bảng tính.
2. Trong Sheet, chọn **Tiện ích mở rộng → Apps Script** (**Extensions → Apps Script**). Mở tệp `Code.gs` trong trình soạn thảo, dán nội dung từ [Code.gs của dự án](apps-script/Code.gs) và lưu.
3. Trong **Project Settings → Script properties**, thêm từng dòng bên dưới. Token là khóa dùng chung giữa Apps Script, iPhone và Android. Hãy tạo một chuỗi ngẫu nhiên dài ít nhất 16 ký tự và giữ riêng.

   | Tên | Giá trị |
   | --- | --- |
   | `SPREADSHEET_ID` | ID bảng tính đã sao chép ở bước 1 |
   | `API_TOKEN` | Token ngẫu nhiên của bạn |
   | `TIME_ZONE` | Ví dụ `Europe/Berlin`, `Europe/Rome` hoặc `Asia/Ho_Chi_Minh` |
   | `DEFAULT_CURRENCY` | Ví dụ `EUR` hoặc `VND`. Dùng khi yêu cầu thiếu mã tiền tệ và số tiền không có đơn vị nhận diện được |

4. Quay lại **Editor**, chọn hàm `setupLedger` trong thanh công cụ và bấm **Run**. Khi Google hỏi, cấp cho script của bạn quyền cần thiết để thao tác với bảng tính. Trở lại Sheet và kiểm tra có ba tab `Transactions`, `Cards` và `CardTopups`.
5. Chọn **Deploy → New deployment → Web app**. Đặt **Execute as → Me** và **Who has access → Anyone**, rồi bấm **Deploy**. Cấu hình này cho phép Phím tắt gọi bằng token mà không cần phiên đăng nhập Google. Nếu tài khoản Google Workspace ẩn mục **Anyone**, hãy kiểm tra chính sách của tổ chức hoặc dùng một tài khoản cá nhân được phép triển khai.
6. Sao chép **Web app URL** kết thúc bằng `/exec`. Dùng cùng URL này trên iPhone và Android. Khi thay mã Apps Script, vào **Deploy → Manage deployments**, chỉnh deployment hiện tại và tạo **New version** để giữ URL đã cấu hình. [Tài liệu Web Apps của Google](https://developers.google.com/apps-script/guides/web)

### 2. Thử gửi giao dịch từ iPhone trước khi bật tự động hóa

Thử bằng một phím tắt chạy tay để kiểm tra token và quyền Web App mà không cần thanh toán.

1. Mở **Phím tắt** (**Shortcuts**) trên iPhone, vào tab **Phím tắt**, bấm **+** và đặt tên **Thử gửi vào Sổ Ký Sự**.
2. Thêm tác vụ **Lấy nội dung của URL** (**Get Contents of URL**) và dán URL `/exec`. Mở phần tuỳ chọn của tác vụ, chọn **Method → POST** và **Request Body → JSON**. [Tài liệu yêu cầu API trong Phím tắt](https://support.apple.com/en-lamr/guide/shortcuts/apd58d46713f/ios)
3. Trong JSON, bấm **Add new field** cho từng khóa. Dùng kiểu **Text** cho mọi dòng trừ `amount`, dùng kiểu **Number** cho dòng đó. Bảng dưới dùng giao dịch thử €1,50. Nếu muốn thử bằng VND, đặt `currency` là `VND` và `amount` là `1500`.

   | Khóa JSON | Kiểu | Giá trị thử |
   | --- | --- | --- |
   | `token` | Text | Token `API_TOKEN` thật trong Script properties |
   | `id` | Text | `ios-test-001` |
   | `amount` | Number | `1.50` |
   | `currency` | Text | `EUR` |
   | `merchant` | Text | `Thử kết nối iPhone` |
   | `card_raw` | Text | Tên thẻ bạn thấy trong Apple Wallet |
   | `tx_type` | Text | `EXPENSE` |

4. Thêm **Hiển thị kết quả** (**Show Result**) sau tác vụ gửi. Chọn đầu ra của **Get Contents of URL** làm nội dung hiển thị. Bấm **▶** và cho phép phím tắt kết nối tới Google nếu iOS hỏi.
5. Kết quả thành công có `status: ok` và `id: ios-test-001`. Kiểm tra tab `Transactions` trong Sheet có một dòng mang ID đó. Chạy lại với cùng `id` sẽ cập nhật dòng hiện tại. Bạn có thể xóa giao dịch thử từ **Nhật ký** trên Android sau khi hoàn tất đồng bộ.

### 3. Tạo automation Apple Pay trên iPhone

1. Trong **Phím tắt → Tự động hóa** (**Shortcuts → Automation**), bấm **+**. Chọn **Transaction** (**Giao dịch**) hoặc **Wallet** (**Ví**) tùy phiên bản iOS. Tìm mục **When I Tap** và chọn thẻ Wallet cần ghi nhận. Chọn **Run Immediately** (**Chạy ngay**) nếu iOS hiển thị tùy chọn này, rồi bấm **Next**. Nếu giao diện của bạn thêm trigger từ trình chỉnh sửa phím tắt, tạo phím tắt mới rồi mở **Edit → Automation** và chọn cùng trigger. [Tài liệu trigger của Apple](https://support.apple.com/en-mide/guide/shortcuts/apd65c67538a/ios) · [Cách thêm automation trong Phím tắt](https://support.apple.com/guide/shortcuts/add-automations-apdfbdbd7123/ios)
2. Chọn **New Blank Automation** (**Tự động hóa trống mới**) hoặc **Create New Shortcut** (**Tạo phím tắt mới**). Thêm **Get Contents of URL** với cùng URL `/exec`, **POST** và **JSON** như ở bước thử. Tạo các trường theo bảng automation bên dưới.
3. Để đưa dữ liệu Wallet vào một trường JSON, chạm ô **giá trị** của trường đó, bấm **Select Variable**, rồi chọn **Shortcut Input**. Chạm lại vào bong bóng màu xanh **Shortcut Input** vừa chèn và chọn đúng thuộc tính được ghi trong bảng, chẳng hạn **Amount**. Lặp lại cho từng trường động. [Cách chèn biến trong Phím tắt](https://support.apple.com/guide/shortcuts/use-variables-apdd02c2780c/ios) · [Cách chọn thuộc tính trong biến](https://support.apple.com/guide/shortcuts/apda36b9018b/ios)

   | Khóa JSON | Giá trị trong automation |
   | --- | --- |
   | `token` | Nhập token thật dưới dạng **Text** |
   | `tx_type` | Nhập `EXPENSE` dưới dạng **Text** |
   | `amount` | Dùng **Shortcut Input → Amount** (hoặc **Type: Currency Amount → Currency Amount** trên các bản iOS mới). API nhận số hoặc chuỗi tiền hợp lệ như `€12,50` |
   | `merchant` | Dùng **Shortcut Input → Merchant**. Có thể chọn **Name** nếu iOS chỉ hiện tên giao dịch. Khi bỏ trống, tên hiển thị là **Apple Pay** |
   | `card_raw` | Dùng **Shortcut Input → Card or Pass** (hoặc **Type: Payment Method → Name** nếu không thấy *Card or Pass*). Nếu vẫn không trả tên đọc được, nhập tên thẻ trực tiếp và dùng một automation riêng cho thẻ đó |
   | `currency` | Trên các bản iOS mới, dùng **Shortcut Input → Type: Currency Amount → Currency Code** để tự gửi đúng `EUR`, `VND`, `USD`… ngay cả khi chọn *Any Card*. Nếu automation chỉ dùng một loại tiền, có thể nhập mã cố định; hoặc bỏ trống để Apps Script tự đoán từ ký hiệu tiền tệ trong `amount` |

   Nếu chọn **Amount**, **Merchant** hoặc **Card or Pass** mà bong bóng vẫn ghi **Shortcut Input**, hãy chạm lại và xác nhận đúng thuộc tính đang được đánh dấu. Nếu kiểu **Number** của trường `amount` không cho chèn giá trị Wallet trên máy của bạn, chọn **Text** và vẫn chèn thuộc tính **Amount**. [Ví dụ cộng đồng về ba trường Wallet](https://cuentamo.com/en/manual/apple-pay/)

4. Bỏ trường `id` thử `ios-test-001` khỏi automation. Khi thiếu `id`, Apps Script cấp UUID riêng cho mỗi yêu cầu. Chỉ gửi `id` nếu bạn có mã ổn định của chính giao dịch đó và muốn gửi lại thay vì tạo thêm dòng. Có thể bỏ `date` và `time` để Apps Script ghi thời điểm nhận theo `TIME_ZONE`.
5. Lưu automation. Nếu chỉ dùng một loại tiền và Wallet cho chọn nhiều thẻ, bạn có thể dùng chung automation khi `card_raw` lấy được tên từng thẻ. Tránh đặt hai automation trùng thẻ và điều kiện vì một lần chạm có thể gửi hai yêu cầu.
6. Ở lần thanh toán chạm tiếp theo bằng iPhone với thẻ đã chọn, kiểm tra `Transactions` có dòng mới, đúng `amount`, `currency`, `merchant` và `card_raw`. Nút **▶** trong màn chỉnh automation chỉ chạy thử tác vụ và có thể chưa có **Shortcut Input** từ Wallet. Dùng phím tắt chạy tay ở bước 2 để kiểm tra riêng đường truyền.

### 4. Đưa giao dịch về Android

1. Trong **Sổ Ký Sự → Cài đặt → Kết nối**, nhập URL `/exec` và token giống trên iPhone. Bấm **Lưu kết nối**.
2. Vào **Cài đặt → Đồng bộ ngay**, sau đó vào **Nhật ký** để tìm giao dịch thử và giao dịch mới. App cũng tự đồng bộ khi mở hoặc quay lại.
3. Vào **Thẻ → Thêm thẻ**, chọn loại thẻ, mã tiền tệ và thêm tên Apple Wallet vào mục **Bí danh Wallet** nếu tên khác tên bạn đặt. Có thể mở giao dịch chưa nhận diện trong **Nhật ký** và chọn **Gán vào thẻ** để lưu bí danh.
4. Sau khi các bước trên hoạt động, mở giao dịch thử trong **Nhật ký**, chọn **Xóa khỏi sổ** và đồng bộ lại. Các yêu cầu sửa hoặc xóa được ghi qua app hoặc API để đồng bộ trạng thái giữa hai bên.

### Xử lý sự cố

| Dấu hiệu | Cách kiểm tra |
| --- | --- |
| Kết quả có `code: 401` | Kiểm tra `token` nằm trong body JSON, trùng hệt `API_TOKEN` trong Script properties và không có dấu ngoặc kép nhập kèm vào giá trị |
| Kết quả là trang đăng nhập Google thay vì JSON | Kiểm tra URL dùng `/exec`, Web App chạy dưới tài khoản bạn và quyền truy cập là **Anyone** |
| Phím tắt chạy tay ghi được, lần thanh toán thật không ghi | Kiểm tra automation đã bật, đúng thẻ và đúng điều kiện **When I Tap**. Mở lại biến ở dòng `amount` để chắc chắn đã chọn **Amount** |
| Có dòng trên Sheets nhưng Android chưa hiện | Kiểm tra URL/token trong **Cài đặt**, bấm **Đồng bộ ngay** và xem **Nhật ký đồng bộ**. Đảm bảo đang ở sổ chính |
| Số tiền hoặc tiền tệ sai | Kiểm tra **Amount** và mã `currency`. Với nhiều tiền tệ, đối chiếu mã tiền của giao dịch thực trước khi đặt giá trị cố định |
| Thẻ hiện chưa xác định | Đối chiếu `card_raw` trên Sheets với bí danh Wallet. Mã tiền của thẻ trong app cần khớp giao dịch |
| Có bản ghi trùng | Kiểm tra automation có bị tạo hai lần hoặc chạy lại sau khi Sheet đã ghi. Khi gửi lại qua API, giữ cùng `id` của giao dịch |

## Những gì app đang hỗ trợ

- **Tổng quan** hiển thị chi ròng hôm nay và trong tháng. Biểu đồ **Nhịp chi tiêu** cho chọn từng ngày hoặc từng khoảng 7 ngày trong tháng để xem số tiền và mở nhật ký. Biểu đồ danh mục và phương thức thanh toán cho thấy tỷ trọng các khoản chi trước hoàn tiền. Bộ lọc hỗ trợ 7 ngày hoặc tháng hiện tại, từng loại tiền và chế độ tổng hóa đơn hoặc phần mình chi.
- **Nhật ký** hỗ trợ nhập tay, sửa, hoàn tiền, hủy và xóa giao dịch. Bạn có thể chia đều hoặc nhập phần tùy chỉnh cho một hóa đơn hay nhiều hóa đơn cùng ngày và cùng tiền tệ.
- **Ví & thẻ** quản lý thẻ trả trước và trả sau. Với thẻ trả trước, bạn có thể nạp tiền và đối soát số dư. Với thẻ trả sau, app hiển thị chi ròng tháng hiện tại.
- **Đồng bộ** tự gửi các thay đổi đang chờ và tải dữ liệu mới về Android. Số tiền được tổng hợp riêng theo từng tiền tệ.

## Cấu hình riêng và bản quyền

Mỗi người dùng cấu hình URL Apps Script và token trong ứng dụng, cùng quyền truy cập của Google Sheet mình sở hữu. Token, khóa ký Android, cấu hình cá nhân và dữ liệu giao dịch được lưu ngoài kho mã công khai.

Các thành phần bên thứ ba tiếp tục tuân theo giấy phép riêng. Kho công khai cho phép xem và fork theo điều khoản GitHub. Việc tái sử dụng phần sở hữu của dự án tuân theo thông báo bản quyền. [Thông báo bản quyền](LICENSE) · [Tài liệu GitHub về giấy phép kho mã](https://docs.github.com/en/repositories/managing-your-repositorys-settings-and-features/customizing-your-repository/licensing-a-repository)

## Build và ký APK

Cần JDK 21, Android SDK 35 và Android Build Tools 35.0.0. Mở thư mục gốc bằng Android Studio hoặc chạy trên PowerShell. Nếu SDK ở vị trí khác, đặt `ANDROID_HOME` tương ứng.

```powershell
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
.\gradlew.bat :app:assembleRelease :app:testReleaseUnitTest :app:lintRelease
node --test apps-script/Code.test.cjs
```

`assembleRelease` tạo `app/build/outputs/apk/release/app-release-unsigned.apk`. Người phát hành dùng khóa riêng của dự án để ký APK bằng `apksigner`. Giữ keystore và mật khẩu ở nơi lưu trữ riêng để các bản sau có thể cài đè. Khi chỉ cần bản cài phát triển cục bộ, `:app:assembleDebug` tạo `app/build/outputs/apk/debug/app-debug.apk`. [Tài liệu apksigner](https://developer.android.com/tools/apksigner)

## Hướng mỹ thuật

Sổ Ký Sự dùng chữ serif Playfair Display, khung góc vát, màu son và xanh ngọc, họa tiết thiên văn và chuyển trang ngắn. Các tiêu đề và con số dùng tiếng Việt. Tranh bìa đặt tâm sáng về bên phải để tên sổ và ngày dễ đọc trên nền tối. Nguồn tham khảo về cách kết hợp hội họa, typography và chuyển động. [Buổi nói chuyện của Koji Ise tại GDC](https://gdcvault.com/play/1035332/From-Persona-to-Metaphor-ReFantazio), [ATLUS Exclusive Showcase](https://www.youtube.com/watch?v=AMO-eAwvvuY&t=1002s)

Tranh bìa được tạo bằng công cụ ImageGen tích hợp và lưu tại [astral_ledger.webp](app/src/main/res/drawable-nodpi/astral_ledger.webp). Giấy phép font ở [PlayfairDisplay-OFL.txt](app/src/main/assets/licenses/PlayfairDisplay-OFL.txt).

> Original landscape hero illustration for a Vietnamese fantasy personal-finance journal mobile application, rendered as dramatic Renaissance oil painting with dry-brushed graphic ink and screenprinted texture. Storm-black charcoal left half, nearly empty for an app title overlay. On the right half, one enormous meticulously engraved antique brass armillary sphere like a celestial compass, suspended above a dark mountainous city of original Gothic spires, carmine clouds and deep desaturated teal painted sky. Thin concentric chart marks and four point stars, distressed gold leaf, diagonal light and flowing rough red brush marks. Charcoal-to-black edges, premium dramatic art direction, rich tactile brush texture, architectural scale. Keep the armillary readable at phone size, primarily at x=72%, the background at left very dark. 3:2 landscape framing. No characters, text, letters, logos, UI or watermark.
