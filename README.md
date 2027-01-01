# Sổ Ký Sự

**© 2026 Frost1412 · Bảo lưu mọi quyền.** [Thông báo bản quyền](LICENSE) · Thực hiện bởi **Frost1412** & **Duo**

Sổ chi tiêu cá nhân chạy trên Android, viết bằng Kotlin, Jetpack Compose, Material 3 và Room. App hoạt động tốt ngay cả khi ngoại tuyến: bạn có thể ghi tay mọi khoản chi, theo dõi nhiều thẻ trả trước và trả sau, chia hóa đơn cùng bạn bè và xem nhịp chi tiêu theo ngày hoặc tháng. Nếu dùng iPhone để quẹt Apple Pay, bạn có thể nối thẳng giao dịch từ **Phím tắt** (*Shortcuts*) về Google Sheets để app Android tự kéo về.

**[Tải APK bản mới nhất](https://github.com/Frost1412/finance__sync/releases/latest/download/so-ky-su.apk)** · [Trang phát hành](https://github.com/Frost1412/finance__sync/releases/latest) · [Hướng dẫn Apple Pay](#kết-nối-apple-pay-trên-iphone-với-sổ-android) · [Google Sheets & Apps Script](#1-tạo-google-sheet-và-mã-nhận-giao-dịch) · [Build từ mã nguồn](#build-và-kiểm-thử-từ-mã-nguồn)

<p align="center">
  <img src="docs/tong-quan.webp" alt="Cổ điển, màn Hôm nay: nhịp chi, hạn mức và chuỗi chốt sổ" width="250" />
  &nbsp;&nbsp;
  <img src="docs/chot-so.webp" alt="Cổ điển, chốt sổ xong: ngọn lửa bùng lên ở cột mốc 7 ngày" width="250" />
  &nbsp;&nbsp;
  <img src="docs/bieu-do.webp" alt="Cổ điển, Phân tích: tháng này so với tháng trước và hạn mức" width="250" />
</p>

<p align="center"><em>Kiểu Cổ điển</em></p>

<p align="center">
  <img src="docs/khoi-hom-nay.webp" alt="Khối, màn Hôm nay trên nền tối" width="250" />
  &nbsp;&nbsp;
  <img src="docs/khoi-the.webp" alt="Khối, Ví &amp; thẻ trên nền sáng: số dư và vạch trên thẻ vừa bị trừ" width="250" />
  &nbsp;&nbsp;
  <img src="docs/khoi-phan-tich.webp" alt="Khối, Phân tích tháng trên nền tối" width="250" />
</p>

<p align="center"><em>Kiểu Khối</em></p>

<p align="center">
  <img src="docs/chao-sang.webp" alt="Cổ điển, màn chào buổi sáng với logo của app" width="250" />
  &nbsp;&nbsp;
  <img src="docs/chao-khuya.webp" alt="Cổ điển, màn chào lúc khuya" width="250" />
  &nbsp;&nbsp;
  <img src="docs/khoi-chao-trua.webp" alt="Khối, màn chào buổi trưa" width="250" />
</p>

<p align="center"><em>Màn chào theo buổi của hai kiểu</em></p>

*(Ảnh dựng từ chế độ **Sổ mẫu**, toàn bộ số liệu là dữ liệu minh họa. Xem chi tiết từng bản phát hành ở [Releases](https://github.com/Frost1412/finance__sync/releases).)*

---

## Vì sao làm sổ này?

Tụi mình muốn một cuốn sổ chi tiêu gọn nhẹ, không quảng cáo, không phải gửi dữ liệu tài chính cá nhân cho máy chủ lạ. Toàn bộ giao dịch nằm ngay trên điện thoại và trong Google Sheet thuộc quyền sở hữu của chính bạn. Khi dùng song song **iPhone (Apple Pay)** và **Android**, chỉ cần một Web App Google Apps Script vài trăm dòng là hai máy nói chuyện được với nhau mà không cần thuê server.

---

## Giao diện & tính năng hiện có

- **Hai kiểu giao diện:** **Cổ điển** (mặc định, luôn tối) và **Khối** (sáng hoặc tối theo máy). Hai kiểu có cùng tính năng và dùng chung một sổ; widget cũng đổi theo. Đổi trong **Cài đặt → Kiểu giao diện**.
- **Màn mở app & chuyển động:** Khi mở app, mỗi kiểu có màn chào riêng theo buổi trong ngày, chạm là bỏ qua; mở từ widget hoặc thông báo thì vào thẳng trang cần. Ghi một khoản chi thì con số chạy tới mức mới kèm số tiền vừa trừ, vạch trên thẻ trả trước vỡ ra, và chốt sổ thì ngọn lửa bùng lên. Nếu máy tắt hiệu ứng động hoặc bạn bật **Giảm chuyển động**, app không phát màn chào.
- **Chuyển cảnh riêng cho từng kiểu:** Ở **Cổ điển**, các tab trượt ngang theo một vệt sáng mảnh, mở chi tiết thì một vòng đồng nở ra từ chỗ ngón tay chạm, còn màn ghi nhanh bung ra từ con dấu. Ở **Khối**, trang bị cắt thành từng hàng chạy như băng chuyền, trang chi tiết được đẩy vào sau một thanh vàng chéo, còn màn ghi nhanh dựng lên từng cột. Đổi giữa hai kiểu cũng có cảnh riêng cho mỗi chiều.
- **Giảm chuyển động:** Mặc định tắt, bật trong **Cài đặt → Chung**. Khi bật, app bỏ hiệu ứng lúc mở app, chuyển màn và cập nhật số liệu ở cả hai kiểu; cuộn trang vẫn như bình thường.
- **Hướng dẫn lần đầu:** Khoảng một phút, mỗi màn một câu hỏi: ngôn ngữ, điều bạn cần, loại tiền, hạn mức tháng, cách trả, giờ nhắc, rồi ghi thử khoản đầu tiên. Màn nào cũng quay lại hoặc bỏ qua được, tắt app giữa chừng thì mở lại đúng bước đó, và hạn mức chỉ được lưu khi kết thúc. Người đã có sổ không gặp màn này; muốn xem lại thì vào **Cài đặt → Xem lại hướng dẫn**.
- **Hôm nay:** Một con số chính là số tiền hôm nay còn chi được, tính từ hạn mức tháng chia đều cho những ngày còn lại. Bên dưới là chuỗi chốt sổ và ba mục: **Gần đây**, **Khoản quen** để ghi lại bằng một chạm, và **Đáng chú ý**.
- **Ghi nhanh:** Bàn phím số lớn, chạm danh mục, lưu. Thời gian mặc định là **Bây giờ**, đổi sang hôm qua hoặc giờ khác ngay dưới số tiền; nút cạnh số tiền đổi loại tiền tệ. Cách trả nằm sát nút Lưu: thẻ của bạn, tiền mặt, chuyển khoản, ví điện tử hoặc thẻ ngân hàng. App đoán sẵn cách trả và danh mục từ những lần trước, có nút hoàn tác ngay sau khi lưu. Tiền Việt có phím `000`.
- **Tiền ra và tiền vào:** Chọn ngay đầu màn ghi nhanh. Thu nhập có danh mục riêng (lương, thưởng, kinh doanh, được tặng), được tính riêng với chi tiêu và không làm tăng hạn mức. Hoàn tiền và nạp thẻ không phải thu nhập. Phân tích cho biết vào bao nhiêu, ra bao nhiêu và còn lại bao nhiêu trong kỳ, đặt cạnh cùng kỳ trước.
- **Nhiều loại tiền trong một sổ & hiển thị song song `EUR ↔ VND`:** Mặc định ưu tiên cặp **`EUR` và `VND`** (không để `USD` gây rối ở danh sách chọn nhanh). App tự lấy tỷ giá tham khảo cho **mọi loại tiền đang dùng** mỗi ngày lúc **~03:30 sáng** qua `open.er-api.com` (không cần API key) và làm mới khi mở app nếu đã cũ; tắt được trong **Cài đặt**. Mỗi tỷ giá ghi rõ là *nhập tay* hay *tham khảo*; tỷ giá bạn tự nhập trong **Cài đặt → Tiền tệ** được giữ nguyên, muốn quay lại tự động thì bấm **Lấy tỷ giá tham khảo** rồi lưu. Mọi màn chính (*Hôm nay*, *Nhật ký*, *Thẻ*, *Ghi nhanh*, *Chi tiết*, *Chốt sổ*) đều hiện số tiền quy đổi song song mang dấu **≈** (ví dụ `50,00 €` kèm `≈ 1.390.650 ₫`). Các loại tiền khác vẫn nhập riêng và quy đổi được khi đặt tỷ giá.
- **Sao lưu & xuất dữ liệu cục bộ:** Trong **Cài đặt → Sổ → Sao lưu & xuất dữ liệu**, xuất bảng **CSV** (UTF-8 BOM mở chuẩn trên Excel, chống formula injection) hoặc bản sao lưu **JSON** đầy đủ toàn bộ bảng qua Android SAF mà không cần quyền bộ nhớ. **Báo cáo PDF** khổ A4 cho từng tháng cũng nằm ở đây. **Khôi phục từ tệp JSON** thêm lại những gì sổ còn thiếu và không ghi đè dữ liệu đang có; nếu đã nối Google Sheets, bản trên Sheet được ưu tiên hơn bản trong tệp.
- **Nhắc chốt sổ & hóa đơn định kỳ:** Thông báo buổi tối (mặc định tắt, không hiện số tiền trên màn hình khóa) nhắc khi bạn chưa chốt sổ hôm nay, có hóa đơn định kỳ sắp đến hạn trong 0–2 ngày, hoặc thẻ trả sau sắp chốt sao kê hay đến hạn trả trong 3 ngày. Đặt hai ngày đó trong **Sửa thẻ**; bấm **Đã trả kỳ này** thì thôi nhắc.
- **Chốt sổ mỗi ngày:** Chừng một phút, mỗi màn một câu hỏi (khoản này thuộc danh mục nào, trả bằng thẻ nào), rồi xác nhận sổ đã đủ. Chuỗi ngày chỉ tính việc **chốt sổ**: ngày không chi vẫn được tính như ngày chi nhiều, và giao dịch Apple Pay tự đổ về không tự kéo dài chuỗi. Quên hôm qua thì chốt bù được trong hôm nay. Có thể bật thông báo nhắc buổi tối (mặc định tắt, không hiện số tiền).
- **Ai còn nợ mình:** Khi chia hóa đơn, đặt tên cho từng người là app theo dõi phần của họ. Nhận tiền từng phần được, khoản cũ được trừ trước. Tiền được trả lại không tính là thu nhập. Sổ nợ chỉ nằm trên máy; tên bạn đặt cũng có trong ghi chú chia tiền gửi lên Google Sheets.
- **Để dành:** Mục tiêu cho một món hay một chuyến đi, tách khỏi hạn mức tháng. Đặt hạn thì app tính mỗi tháng cần để dành bao nhiêu.
- **Danh mục của riêng bạn:** Thêm, đổi tên, chọn biểu tượng, ẩn những danh mục không dùng. Đổi tên thì các khoản cũ đổi theo; xóa thì khoản cũ vẫn giữ tên. Giao dịch Apple Pay ở nơi đã từng ghi được xếp vào đúng danh mục bạn chọn lần trước (cần `Code.gs` bản mới).
- **Ảnh hóa đơn:** Chụp hoặc chọn ảnh trong chi tiết giao dịch. Ảnh được thu nhỏ, bỏ thông tin vị trí và **chỉ lưu trên máy này**: không lên Google Sheets, không nằm trong bản sao lưu JSON, và bị xóa cùng giao dịch.
- **Khóa ứng dụng:** Mặc định tắt. Khi bật, app hỏi vân tay, khuôn mặt hoặc mã khóa của máy lúc mở và khi quay lại sau một phút, đồng thời ẩn nội dung ở màn ứng dụng gần đây. Widget nằm ngoài khóa, nên hãy ẩn số tiền trên widget nếu cần.
- **Mục tiêu tháng:** Hạn mức cho cả tháng và cho từng danh mục, với ba mức gợi ý lấy từ chính các tháng trước của bạn.
- **Phân tích:** Xem theo 7 ngày, tháng hoặc năm và lùi về kỳ cũ. Gồm so sánh với **cùng kỳ** (tháng đang dở chỉ so với đúng số ngày đó của tháng trước), đường tổng dồn so với hạn mức, dự báo cuối tháng, lịch chi tiêu, danh mục tăng giảm, nơi chi nhiều nhất, thứ tốn nhất trong tuần, khoản định kỳ tự nhận ra và khoản lớn khác thường. Chạm vào danh mục hay nơi chi để mở đúng các giao dịch phía sau con số. Có thể chuyển giữa **Phần mình chi** và **Tổng hóa đơn**, lọc theo thẻ hay cách trả, hoặc bỏ một danh mục ra khỏi phép tính.
- **Nhật ký giao dịch:** Tìm theo nơi chi, ghi chú, thẻ (không cần gõ dấu), lọc theo danh mục hoặc các khoản **Cần xử lý**. Sửa, ghi nhận hoàn tiền (có kiểm tra số dư còn có thể hoàn), hủy hoặc xóa mềm giao dịch. Chia đều hoặc chia tùy chỉnh cho một hóa đơn hay cả ngày (cùng tiền tệ), kèm nút copy tóm tắt để gửi cho bạn bè.
- **Chín kiểu widget:** Đặt bao nhiêu cái cũng được, thêm từ **Cài đặt → Widget màn hình chính** hoặc từ danh sách widget của máy. Bạn chọn hiện hay ẩn số tiền cho mọi widget. Ở kiểu **Khối**, mỗi widget còn có cài đặt riêng trong **Cài đặt → Sửa widget đang đặt**: hiện con số nào, bật tắt từng phần, chọn và kéo để xếp thẻ, khoản để dành hay danh mục, chọn nút ở chân. Trên máy Honor, widget kiểu Khối thu nhỏ được còn một ô và khi đó chỉ giữ con số chính. Widget chỉ vẽ lại khi dữ liệu đổi và khi sang ngày mới, không đánh thức máy.

  | Widget | Hiện gì |
  | --- | --- |
  | Hôm nay còn chi được | Số tiền còn chi được, thanh hạn mức, chuỗi chốt sổ, nút **Tiền ra** và **Tiền vào** |
  | Ghi nhanh | Ba nút **Tiền ra**, **Tiền vào**, **Chốt sổ** và các danh mục hay dùng, chạm là mở sẵn danh mục đó |
  | Tháng này | Tổng đã chi, tiền vào và biểu đồ cột từng ngày |
  | Tiền đi đâu | Tháng này tiền đi vào những danh mục nào |
  | Số dư thẻ | Số dư thẻ trả trước, số đã chi của thẻ trả sau |
  | Chuỗi chốt sổ | Chuỗi ngày, bảy ngày gần nhất và nút **Chốt sổ** |
  | Khoản gần đây | Những khoản mới ghi |
  | Sắp đến hạn | Hóa đơn định kỳ, ngày chốt sao kê và hạn trả thẻ |
  | Để dành | Tiến độ từng mục tiêu tiết kiệm |
- **Hai ngôn ngữ, hai cách viết số:** Đổi giữa Tiếng Việt và English, giữa `1.234,56` và `1,234.56` trong **Cài đặt**, áp dụng cho mọi màn, widget và thông báo nhắc.
- **Ví & thẻ (hỗ trợ thẻ VNĐ trả EUR, xóa thẻ & reset chu kỳ):** Phân biệt thẻ **trả trước** (nạp tiền, đối soát khớp số dư, thanh năng lượng 10 vạch) và thẻ **trả sau** (chi ròng tháng hiện tại). Mỗi thẻ lưu **bí danh Wallet** để tự nhận diện giao dịch gửi từ Apple Pay. Nếu bạn dùng thẻ **`VND`** (ví dụ `54.000.000 ₫`) để thanh toán **`EUR`** ở châu Âu, chỉ cần gắn giao dịch `EUR` vào thẻ `VND` — app tự quy đổi **`EUR → VND`** để trừ vào số dư theo tỷ giá lúc ghi. Số đã trừ được lưu cùng giao dịch, nên tỷ giá đổi về sau không làm số dư đổi theo. Thẻ trả trước còn hỗ trợ **đặt ngày reset hằng tháng (1–31)** với chế độ **Tự động đúng ngày** hoặc **Thủ công** kèm nút **Reset số dư** 2 bước chạm ngay trong màn chi tiết thẻ (tạo một mốc reset đồng bộ về Sheets, giữ nguyên lịch sử giao dịch cũ). Chế độ tự động tính từ đúng ngày của chu kỳ dù bạn mở app muộn vài hôm, và khoản của kỳ cũ về muộn không trừ vào kỳ mới. Thẻ thêm nhầm chưa có lịch sử có thể **xóa an toàn 2 chạm** (đồng bộ xóa trên Sheets qua `delete_card`).
- **Đồng bộ hai chiều qua Google Sheets:** App tự gửi vài giây sau mỗi lần ghi và kéo giao dịch mới về khi mở hoặc quay lại màn hình. Nhiều bản ghi được gửi chung một lần. Sửa tay hoặc thêm dòng ngay trên Sheet cũng về điện thoại ở lần đồng bộ sau; muốn xóa thì đặt `deleted` thành `TRUE` thay vì xóa hẳn dòng. Một dòng sửa tay bị sai định dạng trên Sheets chỉ bị bỏ qua và báo lại, không chặn các dòng khác. Giao dịch đã hủy (`VOID` / `deleted=TRUE`) được **giữ 5 ngày** trên Sheets rồi tự động dọn sạch; danh sách `purged_ids` được gửi về để điện thoại xóa theo (không bao giờ đụng tới giao dịch đang hoạt động). **Nhật ký đồng bộ** trong **Cài đặt** ghi rõ thời điểm, chiều `PUSH`/`PULL` và trạng thái thành công hay lỗi. Tab **`Tổng quan`** của Google Sheets cho xem đã chi hôm nay và trong tháng, tiền vào, còn lại, chi theo ngày, danh mục tốn nhất và sáu tháng gần đây; chọn `EUR`, `VND` hay `USD` ở ô vàng góc phải. Bên dưới là 15 giao dịch gần nhất.
- **Sổ mẫu độc lập:** Bấm **Xem sổ mẫu trước** ở màn hướng dẫn, hoặc **Cài đặt → Sổ → Mở sổ mẫu**, để thử toàn bộ biểu đồ, chia hóa đơn và thẻ trên cơ sở dữ liệu riêng trong bộ nhớ, không đụng vào sổ thật.

---

### Cách các con số được tính

| Con số | Cách tính |
| --- | --- |
| Hôm nay còn chi được | (hạn mức − đã chi trước hôm nay) ÷ số ngày còn lại kể cả hôm nay − đã chi hôm nay |
| Hạn mức của tháng đầu | hạn mức × số ngày từ khoản đầu tiên đến cuối tháng ÷ số ngày trong tháng. App không biết phần đã chi trước khi có sổ, nên không chia cả tháng cho vài ngày còn lại. Từ tháng sau tính đủ |
| Dự báo cuối tháng | đã chi + khoản định kỳ còn đến hạn + tuần điển hình (trung vị tối đa 4 tuần gần nhất) × số ngày còn lại ÷ 7. Khoảng dao động lấy từ tuần nhẹ nhất và nặng nhất. Từ ngày 5 mới so với hạn mức, vì trước đó gần như chỉ là thói quen của tháng trước |
| Khoản định kỳ | cùng nơi chi, ít nhất 3 lần cách nhau 24–38 ngày và giá lệch không quá 25%, hoặc 4 lần hằng tuần lệch không quá 10% |
| Số quy đổi (≈) | từng giao dịch × tỷ giá bạn nhập, làm tròn một lần về đơn vị nhỏ nhất của đồng tiền báo cáo (nửa đơn vị trở lên thì tăng), rồi mới cộng, nên các phần luôn cộng lại đúng tổng. Hai loại tiền không có tỷ giá trực tiếp được tính qua đồng chung |
| Hạn mức khi có nhiều loại tiền | đủ tỷ giá của mọi loại đã chi trong tháng thì tính cả phần quy đổi, thiếu một loại thì chỉ tính đúng loại tiền của hạn mức. Loại tiền có hạn mức riêng chỉ tính ở hạn mức đó |
| Khoản lớn khác thường | lớn hơn 3 lần trung vị của danh mục và vượt xa nhóm 25% cao nhất, khi danh mục có từ 8 khoản trong 180 ngày |

Khi sổ chưa đủ dài để so sánh hay dự báo, app nói rõ điều đó thay vì đưa ra một con số. Hạn mức, tỷ giá, chuỗi chốt sổ, ngày của thẻ, danh mục riêng, sổ nợ và mục tiêu để dành **chỉ lưu trên máy**, chưa đồng bộ qua Sheets. Tất cả đều có trong bản sao lưu JSON, trừ ảnh hóa đơn. Hãy **Sao lưu JSON** trước khi gỡ app hoặc đổi máy.

**Giới hạn của tỷ giá:** mỗi loại tiền có một tỷ giá hiện hành, dùng cho mọi ngày kể cả giao dịch cũ. App chưa lưu tỷ giá theo từng ngày, nên sửa tỷ giá là các con số ≈ của tháng trước cũng đổi theo. Số tiền gốc và số đã trừ vào thẻ khác loại tiền không đổi. Giao dịch có từ trước khi app lưu số đã trừ được chốt một lần theo tỷ giá đang có lúc cập nhật.

---

## Cài đặt ứng dụng Android

Bản phát hành chính thức là APK release đã ký, hỗ trợ **Android 8.0 (API 26)** trở lên.

### Cách 1: Cài trực tiếp trên điện thoại

1. Tải `so-ky-su.apk` từ [link tải ở đầu trang](https://github.com/Frost1412/finance__sync/releases/latest/download/so-ky-su.apk).
2. Mở tệp vừa tải từ thanh thông báo hoặc thư mục **Tải xuống** trong ứng dụng **Tệp**. Nếu tải trên máy tính, chép APK vào điện thoại trước rồi mở.
3. Khi Android hỏi quyền cài từ nguồn ngoài, chọn **Cài đặt**, bật **Cho phép từ nguồn này** cho trình duyệt hoặc ứng dụng quản lý tệp đang mở APK, rồi quay lại. ([Hướng dẫn cài APK của Google](https://support.google.com/pixelphone/answer/7391672))
4. Bấm **Cài đặt → Mở**. Bạn có thể ghi giao dịch ngoại tuyến ngay hoặc mở **sổ mẫu** để trải nghiệm trước.

### Cách 2: Cài qua USB bằng ADB

Dành cho khi bạn muốn cập nhật nhanh từ máy tính mà không cần chép tay file APK.

1. Cài Android SDK Platform-Tools và mở PowerShell tại thư mục chứa `so-ky-su.apk`.
2. Trên điện thoại, bật **Gỡ lỗi USB** trong **Tùy chọn nhà phát triển**, cắm cáp USB truyền dữ liệu, mở khóa máy và chấp nhận hộp thoại tin cậy máy tính. ([Hướng dẫn ADB của Android](https://developer.android.com/tools/adb))
3. Chạy hai lệnh dưới đây và chờ kết quả `Success`:

```powershell
adb devices
adb install -r ".\so-ky-su.apk"
```

### Lưu ý khi chuyển từ bản thử nghiệm 1.0 sang bản chính thức

Bản thử nghiệm 1.0 và bản chính thức dùng khóa ký khác nhau nên Android bắt gỡ bản cũ trước khi cài bản mới. **Gỡ ứng dụng sẽ xóa toàn bộ dữ liệu đang nằm cục bộ trên điện thoại.** Nếu bản thử nghiệm đang có giao dịch thật, hãy kết nối Google Sheets trên bản cũ, bấm **Đồng bộ ngay**, kiểm tra mục thay đổi chờ gửi đã về `0` và dữ liệu đã có đủ trong Sheet. Sau đó mới gỡ bản thử nghiệm, cài bản chính thức và nhập lại cùng URL `/exec` và token để tải sổ về.

Từ các bản chính thức trở đi (cùng khóa ký), bạn có thể cài đè trực tiếp bằng file APK hoặc `adb install -r` mà không mất dữ liệu. ([Tài liệu chữ ký ứng dụng Android](https://developer.android.com/studio/publish/app-signing))

---

## Kết nối Apple Pay trên iPhone với sổ Android

Luồng dữ liệu đi theo một đường thẳng:

```text
iPhone (Apple Wallet) → Phím tắt (Automation) → Google Apps Script → Google Sheets → Sổ Ký Sự (Android)
```

Bạn cần một thẻ đã thêm vào Apple Wallet, một Google Sheet trống của riêng bạn và ứng dụng Android. Tự động hóa chỉ chạy cho các lần thanh toán chạm mới được Wallet phát hiện; các khoản chi khác bạn vẫn nhập tay trên Android bình thường. ([Tài liệu trigger Transaction của Apple](https://support.apple.com/en-mide/guide/shortcuts/apd65c67538a/ios))

*(Kho mã có kèm [mẫu nguồn Cherri](ios/So-Ky-Su-Apple-Pay.cherri) nếu bạn muốn tự biên dịch và ký trên máy Mac. Do Apple chặn nhập tệp `.shortcut` chưa có chữ ký số, nếu chỉ có iPhone và Windows thì cách nhanh nhất là dựng trực tiếp một tác vụ `Get Contents of URL` theo hướng dẫn dưới đây — mất khoảng 2 phút và làm đúng một lần. [Tài liệu ký phím tắt của Apple](https://support.apple.com/guide/shortcuts-mac/apd455c82f02/mac))*

### 1. Tạo Google Sheet và mã nhận giao dịch

1. Tạo một Google Sheet trống. Trên thanh địa chỉ, chép đoạn ký tự nằm giữa `/d/` và `/edit` — đó là `SPREADSHEET_ID`.
2. Trong Sheet, mở **Extensions → Apps Script** (**Tiện ích mở rộng → Apps Script**). Dán toàn bộ nội dung từ [apps-script/Code.gs](apps-script/Code.gs) vào tệp `Code.gs` rồi lưu (`Ctrl+S`).
3. Vào **Project Settings** (biểu tượng bánh răng ở cột trái) → kéo xuống **Script properties**, thêm 4 biến sau. `API_TOKEN` là khóa bí mật dùng chung giữa Apps Script, iPhone và Android — hãy tự tạo một chuỗi ngẫu nhiên dài tối thiểu 16 ký tự.

   | Tên | Giá trị |
   | --- | --- |
   | `SPREADSHEET_ID` | ID bảng tính đã chép ở bước 1 |
   | `API_TOKEN` | Token ngẫu nhiên riêng của bạn |
   | `TIME_ZONE` | Ví dụ `Europe/Berlin`, `Europe/Rome` hoặc `Asia/Ho_Chi_Minh` |
   | `DEFAULT_CURRENCY` | Ví dụ `EUR` hoặc `VND`. Dùng khi yêu cầu thiếu mã tiền tệ và số tiền không kèm đơn vị |

4. Quay lại **Editor**, chọn hàm `setupLedger` ở thanh công cụ rồi bấm **Run**. Cấp quyền khi Google hỏi. Hàm này sẽ tự tạo ba tab dữ liệu (`Transactions`, `Cards`, `CardTopups`), áp sẵn giao diện, bật bộ lọc, ẩn bốn cột chỉ script cần (`card_raw`, `refund_of`, `sync_status`, `updated_at`), xóa `Sheet1` trống và dựng thêm tab **`Tổng quan`** có công thức tự động. Khi cập nhật `Code.gs`, chạy lại hàm này để nhận giao diện mới; dữ liệu giữ nguyên.
5. Bấm **Deploy → New deployment → Web app**. Chọn **Execute as → Me** và **Who has access → Anyone**, rồi bấm **Deploy**. Chép lại **Web app URL** kết thúc bằng `/exec` (không dùng *Deployment ID* ở dòng trên).
   *(Lưu ý: về sau khi cập nhật `Code.gs`, hãy vào **Deploy → Manage deployments** → sửa bản triển khai hiện tại sang **New version** để giữ nguyên URL đã dán trên iPhone và Android. Hai cột mới `charged_amount` và `charged_currency` được tự thêm vào cuối tab `Transactions`. App mới vẫn chạy với `Code.gs` cũ, nhưng chậm hơn, token còn nằm trong URL khi kéo dữ liệu, và sửa tay trên Sheet chưa về điện thoại. [Tài liệu Web Apps của Google](https://developers.google.com/apps-script/guides/web))*

### 2. Chạy thử một giao dịch từ iPhone (tùy chọn)

Nếu muốn kiểm tra đường truyền, token và quyền Web App trước khi thanh toán thật, tạo một phím tắt chạy tay tạm trong tab **Shortcuts** tên **Thử gửi vào Sổ Ký Sự**:

1. Thêm tác vụ **Get Contents of URL** (**Lấy nội dung của URL**), dán URL `/exec`, mở tùy chọn chọn **Method → `POST`** và **Request Body → `JSON`**. ([Tài liệu gọi API trong Phím tắt](https://support.apple.com/en-lamr/guide/shortcuts/apd58d46713f/ios))
2. Thêm các trường bên dưới (dùng **Text** cho mọi dòng trừ `amount` dùng **Number**):

   | Khóa JSON | Kiểu | Giá trị thử |
   | --- | --- | --- |
   | `token` | Text | `API_TOKEN` thật (không kèm dấu ngoặc kép) |
   | `id` | Text | `ios-test-001` |
   | `amount` | Number | `1.50` *(hoặc `1500` nếu thử VND)* |
   | `currency` | Text | `EUR` *(hoặc `VND`)* |
   | `merchant` | Text | `Thử kết nối iPhone` |
   | `card_raw` | Text | Tên thẻ trong Apple Wallet |
   | `tx_type` | Text | `EXPENSE` |

3. Thêm tác vụ **Show Result** (**Hiển thị kết quả**) ngay bên dưới rồi bấm **▶**. Khi kết quả trả về `status: ok` và `id: ios-test-001`, mở tab `Transactions` trong Sheet sẽ thấy dòng vừa gửi. Chạy lại cùng `id` sẽ cập nhật đè lên dòng cũ thay vì tạo trùng.

### 3. Bật tự động hóa Apple Pay trên iPhone

1. Mở **Shortcuts → Automation** (**Phím tắt → Tự động hóa**) → bấm **+**.
2. Chọn **Transaction** (**Giao dịch**) hoặc **Wallet** (**Ví**) tùy phiên bản iOS. Chọn thẻ (*Any Card* hoặc từng thẻ cụ thể), bật **Run Immediately** (**Chạy ngay**) để tự gửi ngầm không hỏi xác nhận mỗi lần chạm, rồi bấm **Next**. ([Tài liệu trigger của Apple](https://support.apple.com/en-mide/guide/shortcuts/apd65c67538a/ios) · [Cách thêm automation](https://support.apple.com/guide/shortcuts/add-automations-apdfbdbd7123/ios))
3. Chọn **New Blank Automation** → thêm tác vụ **Get Contents of URL** → dán URL `/exec`, đặt **Method → `POST`** và **Request Body → `JSON`**.
4. Với từng trường động, chạm vào ô giá trị → **Select Variable** → chọn **Shortcut Input**, sau đó chạm lại vào bong bóng xanh **Shortcut Input** vừa chèn để chọn đúng thuộc tính bên dưới. ([Dùng biến trong Phím tắt](https://support.apple.com/guide/shortcuts/use-variables-apdd02c2780c/ios) · [Chọn thuộc tính biến](https://support.apple.com/guide/shortcuts/apda36b9018b/ios))

   | Khóa JSON | Kiểu | Giá trị trong automation |
   | --- | --- | --- |
   | `token` | Text | `API_TOKEN` thật của bạn |
   | `tx_type` | Text | `EXPENSE` |
   | `amount` | Number *(hoặc Text nếu Number không cho chèn biến)* | **Shortcut Input → Amount** *(trên iOS mới: `Type: Currency Amount → Currency Amount`)*. `Code.gs` tự đọc được cả số thuần lẫn chuỗi như `€12,50` hay `50.000 ₫` |
   | `merchant` | Text | **Shortcut Input → Merchant** *(hoặc **Name** nếu không hiện *Merchant*)* |
   | `card_raw` | Text | **Shortcut Input → Card or Pass** *(nếu không thấy, chọn `Type: Payment Method → Name`; trường hợp vẫn không lấy được tên đọc được thì gõ thẳng tên thẻ và tách riêng 1 automation cho mỗi thẻ)* |
   | `currency` | Text | Trên iOS mới: **Shortcut Input → `Type: Currency Amount` → `Currency Code`** để tự gửi đúng `EUR`, `VND`, `USD`... ngay cả khi chọn *Any Card*. Nếu mỗi automation chỉ dùng 1 tiền tệ, bạn có thể ghi cứng mã tiền; hoặc xóa dòng `currency` để `Code.gs` tự đoán từ ký hiệu trong `amount` |

   *Lưu ý:* Không thêm trường `id` cố định vào tự động hóa thật — khi bỏ trống `id`, Apps Script tự sinh UUID riêng cho mỗi lần chạm. Có thể bỏ qua `date` và `time` để script tự ghi theo `TIME_ZONE`. Nếu dùng **Number** ở `amount` mà bong bóng vẫn hiển thị chữ `Shortcut Input`, hãy chạm lại xác nhận đã tích ✓ `Currency Amount` / `Amount`; nếu khi quẹt thật không thấy dòng mới, đổi kiểu dòng đó sang **Text** rồi gắn lại biến. ([Tham khảo thêm từ cộng đồng](https://cuentamo.com/en/manual/apple-pay/))

5. Bấm **`<`** hoặc **Done** để lưu. Tránh tạo hai automation trùng thẻ vì một lần chạm sẽ gửi hai yêu cầu. Nút **▶** trong màn chỉnh automation không có dữ liệu Wallet thật nên cần kiểm tra bằng một lần quẹt thật (hoặc phím tắt thử ở bước 2).

### 4. Kết nối Android và gán bí danh thẻ

1. Trên Android, mở **Sổ Ký Sự → Cài đặt** (bánh răng góc trên) **→ Kết nối**, nhập cùng URL `/exec` và `API_TOKEN`, rồi bấm **Lưu kết nối**.
2. Bấm **Đồng bộ ngay**, sang **Nhật ký** kiểm tra giao dịch thử hoặc giao dịch Apple Pay mới.
3. Vào **Thẻ → Thêm thẻ**, đặt tên, chọn loại thẻ (**Trả trước** / **Trả sau**), chọn đúng mã tiền tệ và điền tên thẻ Apple Wallet trả về vào mục **Bí danh Wallet**. Hoặc mở thẳng giao dịch chưa nhận diện trong **Nhật ký** rồi bấm **Gán vào thẻ** để lưu bí danh nhanh.
4. Nếu có chạy giao dịch thử `ios-test-001`, mở nó trong **Nhật ký → Xóa khỏi sổ** và đồng bộ lại.

### Xử lý sự cố thường gặp

| Dấu hiệu | Cách kiểm tra |
| --- | --- |
| Phản hồi có `code: 401` | Kiểm tra `token` nằm trong body JSON, trùng khớp từng ký tự với `API_TOKEN` trong Script properties và không bị dính dấu ngoặc kép |
| Trả về trang đăng nhập Google thay vì JSON | Đảm bảo URL kết thúc bằng `/exec`, Web App đặt **Execute as: Me** và **Who has access: Anyone** |
| Chạy tay được nhưng quẹt Apple Pay không ghi | Kiểm tra automation đã bật đúng điều kiện *When I Tap* và chạm lại bong bóng xanh ở `amount` xem đã chọn `Amount` / `Currency Amount` |
| Có dòng trên Sheets nhưng Android chưa hiện | Kiểm tra URL/token ở **Cài đặt**, bấm **Đồng bộ ngay**, xem **Nhật ký đồng bộ** và chắc chắn đang không ở **Sổ mẫu** |
| Sai số tiền hoặc nhầm `VND` thành `EUR` | Đừng ghi cứng `currency = EUR` nếu bạn quẹt cả `VND` — dùng **`Currency Code`** hoặc xóa dòng `currency` để script tự đoán; kiểm tra lại `amount` |
| Thẻ hiện chưa xác định | Đối chiếu cột `card_raw` trong tab `Transactions` với mục **Bí danh Wallet** của thẻ (mã tiền tệ của thẻ phải khớp giao dịch) |
| Giao dịch bị nhân đôi | Kiểm tra xem có vô tình tạo 2 automation trùng thẻ hay không; nếu gửi lại qua API thì giữ nguyên `id` |

---

## Cấu trúc kho mã

```text
app/                Ứng dụng Android (Kotlin, Jetpack Compose, Material 3, Room)
  src/main/java/vn/qltc/sokysu/
    data/           Room database, repository, đồng bộ Sheets
      Analysis.kt   So sánh kỳ, dự báo, khoản định kỳ, bất thường, nhận xét
      CardDue.kt    Ngày chốt sao kê, hạn trả thẻ và những gì sắp đến
      CardReset.kt  Chu kỳ reset ngày 1–31 & reset thủ công/tự động cho thẻ trả trước
      Categories.kt Danh mục tự đặt, ẩn, đổi tên
      Debts.kt      Ai còn nợ mình sau khi chia hóa đơn
      Export.kt     Xuất CSV (UTF-8 BOM), sao lưu và đọc lại JSON qua SAF
      Habit.kt      Chuỗi chốt sổ, hạn mức, gợi ý từ thói quen
      Onboarding.kt Luồng hướng dẫn lần đầu: màn nào hiện, thứ tự, khôi phục bước
      Report.kt     Số liệu của báo cáo tháng
      Savings.kt    Mục tiêu để dành
      Rates.kt      Tỷ giá, hiển thị song song và phép quy đổi chính xác
    ui/             Kiểu Cổ điển: hệ thống thiết kế Fantasy HUD (Design.kt), màn hình, biểu đồ, form
    khoi/           Kiểu Khối: màn hình và widget riêng, component trong khoi/ef
    AppMotion.kt    Công tắc Giảm chuyển động, theo cả thiết lập hiệu ứng của máy
    Skin.kt         Khai báo các kiểu giao diện
    SkinChange.kt   Cảnh đổi từ kiểu này sang kiểu kia
    widget/         Chín kiểu widget (WidgetKind.kt liệt kê, WidgetData.kt tính, WidgetSetup.kt giữ cài đặt của từng cái, MoreViews.kt vẽ, HonorLauncher.kt lo phần riêng của máy Honor)
    AppLock.kt      Khóa bằng vân tay, khuôn mặt hoặc mã khóa của máy
    Moments.kt      Số chạy, tiền trừ, vạch vỡ và ngọn lửa, dùng chung cho hai kiểu
    Opening.kt      Nhịp của màn mở app và lời chào theo buổi
    PageHost.kt     Xếp trang cũ và trang mới khi chuyển tab, trang và form
    Scenery.kt      Quy ước chung của chuyển cảnh; mỗi kiểu có bản riêng trong Scenes.kt
    RateSync.kt     Cập nhật tỷ giá tham khảo ngầm mỗi ngày lúc ~03:30 sáng
    Receipts.kt     Ảnh hóa đơn lưu riêng trong máy
    Reminder.kt     Thông báo nhắc chốt sổ, hóa đơn định kỳ và hạn thẻ
    ReportPdf.kt    Vẽ báo cáo tháng ra PDF
  src/test/         Test cho tính toán, thói quen, nâng cấp database, nhắc nhở và các màn của hai kiểu
apps-script/
  Code.gs           Web App Google Apps Script (doPost, doGet, onEdit, setupLedger)
  Code.test.cjs     Unit test chạy bằng Node.js cho chuẩn hóa dữ liệu và bảo mật token
ios/
  So-Ky-Su-Apple-Pay.cherri   Mã nguồn phím tắt mẫu (không chứa cấu hình cá nhân)
scripts/
  bump-version.sh   Tăng versionName và versionCode, dùng khi phát hành
docs/               Ảnh chụp màn hình chế độ Sổ mẫu dùng trong README
```

---

## Build và kiểm thử từ mã nguồn

Mỗi lần đẩy mã, [GitHub Actions](.github/workflows/ci.yml) chạy toàn bộ test, lint và build release.

Yêu cầu **JDK 21**, **Android SDK 35** và **Android Build Tools 35.0.0** (và Node.js để chạy test Apps Script).

```powershell
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
.\gradlew.bat :app:assembleRelease :app:testReleaseUnitTest :app:lintRelease
node --test apps-script/Code.test.cjs
```

Lệnh build tạo `app/build/outputs/apk/release/app-release-unsigned.apk`, đã qua R8; giữ lại `app/build/outputs/mapping/release/mapping.txt` của từng bản phát hành để đọc được báo cáo lỗi. Ký bằng `apksigner` với keystore riêng của bạn để các bản cập nhật về sau cài đè được lên nhau (giữ keystore và mật khẩu ngoài kho mã công khai). Nếu chỉ cần bản chạy thử cục bộ, dùng `:app:assembleDebug` để tạo `app-debug.apk`; bản này có mã `vn.qltc.sokysu.debug` nên cài song song, không đụng tới sổ thật. ([Tài liệu apksigner](https://developer.android.com/tools/apksigner))

### Phát hành tự động

Có hai workflow:

- [Auto APK](.github/workflows/auto-apk.yml) tự chạy mỗi khi `main` nhận thay đổi về mã và phát hành một bản vá mới (ví dụ `1.7.2` → `1.7.3`). Thay đổi chỉ gồm tệp `.md`, `LICENSE` hoặc thư mục `docs/` thì không tạo bản mới.
- [Release](.github/workflows/release.yml) chạy tay từ nhánh `main` (**Actions → Release → Run workflow**), dùng khi muốn tự chọn số phiên bản, chẳng hạn `1.8.0`.

Cả hai đều tăng phiên bản, chạy test và lint, build, ký APK, so khóa ký với bản phát hành trước, gắn tag và tạo Release kèm SHA-256 và `mapping.txt.gz`. Sau mỗi lần phát hành, `main` có thêm một commit `Release v…`, nên hãy pull trước khi làm tiếp. Cần đặt trước hai secret trong environment `release` (**Settings → Environments**, chỉ cho phép nhánh `main`): `RELEASE_KEYSTORE_BASE64` (tệp keystore `.p12` mã hóa base64) và `RELEASE_KEYSTORE_PASSWORD`. Khóa chỉ có mặt ở bước ký, tách khỏi máy chạy Gradle.

---

## Nhóm thực hiện

- **Frost1412** — Chủ dự án, phát triển và chủ sở hữu bản quyền.
- **Duo** — Cộng tác phát triển dự án.

---

## Quyền riêng tư và bản quyền

Kho mã này chỉ chứa mã nguồn và tài sản giao diện chung. URL Apps Script, `API_TOKEN`, ID Google Sheet, khóa ký Android và toàn bộ dữ liệu giao dịch đều được lưu cục bộ ngoài GitHub. Bạn tự kiểm soát bảng tính Google và tài khoản của mình.

Bản quyền toàn bộ mã nguồn, tranh minh họa, tài liệu và bản dựng gốc của **Sổ Ký Sự** thuộc về **Frost1412** (**© 2026 Frost1412 · Bảo lưu mọi quyền**). Các thư viện và font bên thứ ba giữ nguyên giấy phép gốc. Kho công khai cho phép xem và fork theo điều khoản của GitHub; mọi việc sao chép, chỉnh sửa hoặc phân phối lại phần tài nguyên gốc cần tuân theo [thông báo bản quyền](LICENSE). ([Tài liệu GitHub về giấy phép kho mã](https://docs.github.com/en/repositories/managing-your-repositorys-settings-and-features/customizing-your-repository/licensing-a-repository))

---

## Hướng mỹ thuật

Giao diện **Sổ Ký Sự** lấy cảm hứng từ cách dàn trang sách cổ và menu RPG tối màu: phông serif **Playfair Display**, nền obsidian – xanh ngọc trầm, điểm nhấn vàng đồng và đỏ son, khung vát góc kép có ngàm *filigree*, họa tiết la bàn thiên văn và chuyển động nhấn lò xo ngắn. Nguồn tham khảo về cách phối hội họa, typography và nhịp chuyển động: [Buổi nói chuyện của Koji Ise tại GDC](https://gdcvault.com/play/1035332/From-Persona-to-Metaphor-ReFantazio) và [ATLUS Exclusive Showcase](https://www.youtube.com/watch?v=AMO-eAwvvuY&t=1002s).

Phần trên là kiểu **Cổ điển** (gói `ui`). Kiểu **Khối** (gói `khoi`) dùng chung sổ, thiết lập và chuỗi chữ, nhưng có màn và widget riêng: mảng vàng vát chéo, số cực đậm trên lưới chấm, thanh có ô icon đầu dòng, sáng hoặc tối theo máy. Component của nó nằm trong `khoi/ef`, chuyển từ Endfield UI Kit. Đổi kiểu ở Cài đặt; thêm kiểu mới thì khai báo trong `Skin.kt`.

- Giấy phép của kiểu Khối: [HarmonyOS Sans](app/src/main/assets/licenses/HarmonyOS_Sans-LICENSE.txt) (chữ), [Phosphor Icons](app/src/main/assets/licenses/PhosphorIcons-LICENSE.txt) (icon).
- Tranh bìa: [astral_ledger.webp](app/src/main/res/drawable-nodpi/astral_ledger.webp) (tạo bằng công cụ ImageGen tích hợp, prompt gốc lưu bên dưới để tham khảo).
- Giấy phép font: [PlayfairDisplay-OFL.txt](app/src/main/assets/licenses/PlayfairDisplay-OFL.txt).

<details>
<summary>Xem prompt gốc của tranh bìa</summary>

> Original landscape hero illustration for a Vietnamese fantasy personal-finance journal mobile application, rendered as dramatic Renaissance oil painting with dry-brushed graphic ink and screenprinted texture. Storm-black charcoal left half, nearly empty for an app title overlay. On the right half, one enormous meticulously engraved antique brass armillary sphere like a celestial compass, suspended above a dark mountainous city of original Gothic spires, carmine clouds and deep desaturated teal painted sky. Thin concentric chart marks and four point stars, distressed gold leaf, diagonal light and flowing rough red brush marks. Charcoal-to-black edges, premium dramatic art direction, rich tactile brush texture, architectural scale. Keep the armillary readable at phone size, primarily at x=72%, the background at left very dark. 3:2 landscape framing. No characters, text, letters, logos, UI or watermark.

</details>
