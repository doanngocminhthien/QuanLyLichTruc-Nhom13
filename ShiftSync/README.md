# ShiftSync

Ứng dụng Android quản lý ca làm thêm cho sinh viên, viết bằng Kotlin và Jetpack Compose.

## Chạy trên Android

1. Mở thư mục gốc **ShiftSync_Hoan_Thien** chứa `gradlew.bat`. Module `:app` trỏ tới `ShiftSync/app`.
2. Cài Android SDK Platform 34 trong **SDK Manager**. Trong terminal VS Code, đặt `JAVA_HOME` trỏ tới JDK 17 rồi chạy `.\gradlew.bat :app:assembleDebug`. Lần đầu có thể cần Internet để tải Gradle 8.7 và các thư viện. APK nằm tại `ShiftSync/app/build/outputs/apk/debug/app-debug.apk`.
3. Để chạy từ Android Studio, mở cùng thư mục gốc, chọn Gradle JDK 17 và Gradle Wrapper trong **Settings → Build, Execution, Deployment → Build Tools → Gradle**, rồi đồng bộ.
4. Tạo và khởi động AVD dùng system image API 34 trong **Device Manager**. Chọn AVD đó rồi nhấn **Run**. Để thử chụp ảnh chấm công, cấu hình camera sau của AVD thành **Virtual Scene** hoặc **Webcam**, sau đó khởi động lại emulator. Có thể dùng điện thoại Android 8.0 trở lên có ứng dụng camera.

## Tài khoản demo

Mật khẩu chung là `123`. Admin là `admin`. Nhân viên demo là `an`, `binh`, `chi` và `dung`. Tài khoản tự đăng ký có vai trò Nhân viên. Admin cấp quyền quản lý trong **Cài đặt → Nhân viên & lương theo giờ**.

## Cơ sở dữ liệu và nâng cấp từ bản 1.0

ShiftSync 1.1 tự tạo `shiftsync.db` bằng SQLite trong vùng dữ liệu riêng của ứng dụng. App sử dụng [schema.sql](database/schema.sql). Không cần cài SQL Server, mở SSMS hay chạy file SQL trước khi mở app.

Để giữ dữ liệu cũ, cài đè bản mới lên bản 1.0 có cùng mã ứng dụng và chữ ký. Lần mở đầu tiên sẽ nhập tài khoản, ca làm, lịch bận, yêu cầu đổi ca, thông báo và bản ghi chấm công. Ảnh thời khóa biểu và ảnh chấm công tiếp tục được đọc từ thư mục ảnh cũ. Các tệp lưu trữ cũ được giữ lại trên thiết bị sau khi nhập.

## Kịch bản kiểm thử

| Luồng | Cách kiểm tra và kết quả mong đợi |
|---|---|
| Đăng ký | Tạo tài khoản, thử đăng ký trùng, rồi đăng nhập. Tài khoản mới vào màn hình Nhân viên. |
| Gửi theo ca | Dùng Admin phân một ca chưa bắt đầu cho một nhân viên. Vào **Cài đặt → Gửi thông báo → Theo ca**, chọn ca và gửi. Đăng nhập người có tên trong ca để thấy tin trong chuông. Đăng nhập nhân viên ngoài ca để kiểm tra tin không xuất hiện. |
| Gửi tất cả | Chọn **Tất cả**, viết nội dung riêng và gửi. Kiểm tra ít nhất hai nhân viên, gồm một người chưa có ca, đều thấy tin. |
| Lịch học và đăng ký ca | Đánh dấu một ô bận, tải ảnh thời khóa biểu, chọn ca và thử vượt giới hạn. Ca trùng lịch học không đăng ký được. |
| Đổi ca | Phân hai nhân viên vào hai ca khác nhau chưa bắt đầu trong cùng tuần, bảo đảm ca mới của cả hai không trùng lịch học. A gửi yêu cầu, B chấp nhận, Admin duyệt. Kiểm tra ca của A và B đã đổi cùng với thông báo. |
| Chấm công | Phân một ca còn sắp tới trong ngày cho nhân viên. Đăng nhập nhân viên, thử chụp cuối ca trước, sau đó chụp vào và cuối ca. Thử chụp lặp, kiểm tra ảnh có dấu giờ và Admin tìm được bản ghi theo tên. |
| Lưu dữ liệu | Buộc dừng ứng dụng rồi mở lại. Đăng nhập và kiểm tra tài khoản mới, lịch, bản ghi chấm công, thông báo và trạng thái đã đọc. |

Đăng xuất và đổi tài khoản trên **cùng thiết bị** khi kiểm tra luồng Admin và Nhân viên. Dữ liệu và thông báo được lưu cục bộ, thông báo xem trong ứng dụng. Ảnh thời khóa biểu dùng để đối chiếu khi nhập lịch học và có tùy chọn điền lịch mẫu. Chấm công sử dụng ảnh xem trước từ camera hệ thống. Thống kê giờ và lương dự kiến dựa trên ca đã được phân.
