> **C9 dev4 Unified đã tích hợp module này.** Khi chơi mod nền, dùng [FULL-INSTALL](https://github.com/minh158246/EverTerra/releases/download/v1.0.0-c9-preview.144.25-mythic-realms.dev4-riverstitch.alpha3/EverTerra-C9-P144.25-MythicRealms-dev4-RiverStitch-alpha3-FULL-INSTALL.zip) và [cẩm nang hiện tại](../C9_MYTHIC_REALMS_VI.md); không cài add-on rời. Phần bên dưới mô tả bản prototype lịch sử.

# Chúc Long ở Chung Sơn, Taixu

Bản thử cho EverTerra C9 P144.25 Mythic Realms dev3 Legendary alpha41. Đây là mod bổ sung cho Cửu Thiên. Dùng một hồ sơ Minecraft 26.3 riêng, Fabric Loader 0.20.1, Java 25, cấp khoảng 6 GB cho game. Người chơi và máy chủ đều cần cùng bộ mod.

Alpha 2 có 81 đoạn sống lưng, dài 128,79 block dọc theo thân. Nếu đã thử Alpha 1, thay riêng JAR của Chúc Long trong hồ sơ thử. Giữ GeckoLib 5.5.7. Không nạp hai bản Chúc Long cùng lúc.

## Cài bản thử

1. Chọn **một** trong hai gói. Với hồ sơ mới, dùng gói FULL và chép cả 9 JAR từ thư mục `mods` vào thư mục `mods` trống. Nếu đã có nguyên bộ 7 JAR alpha41, dùng gói ADDON để thêm `zhulong-taixu-…+mc26.3.jar` và `geckolib-fabric-26.3-5.5.7.jar`. Chỉ giữ một phiên bản cho mỗi mod trong hồ sơ thử.
2. Gói FULL có sáu JAR EverTerra gồm C9, Core, Height Engine, Mythology, Ocean Weather và World, cùng Fabric API 0.166.0+26.3, GeckoLib 5.5.7 và Chúc Long. Không cần bật thêm data pack cho Chúc Long. Xem SHA256.txt trong gói để kiểm tra từng JAR.
3. Tạo **world mới** với preset **Nine Heavens**. Để tái hiện bài thử, dùng seed `42`, cho phép lệnh. Giữ hồ sơ và save đang chơi riêng. Bản này sinh đảo lúc tạo chunk mới, chưa kiểm tra chuyển đổi world cũ.

## Lộ trình thử

- Quản trị viên có thể dùng `/c9 layer 3` rồi chờ tới Tâm Taixu. Ở Survival bình thường, mở khóa tầng 3 qua hệ thống di chuyển C9 và đứng tại Tâm Taixu. Dùng `/zhulong enter` để tới lối vào Chung Sơn.
- `/zhulong locate` báo tọa độ nền dưới chuông của seed hiện tại. Seed 42 có tâm tại X −15192, Y 4608, Z 10536. Lối vào cách tâm 35 block. Nhìn về phía Bắc để thấy chuông.
- Nhấp chuột phải vào chuông giữa sân bằng tay chính hoặc dùng `/zhulong awaken` cách tâm tối đa 7 block. Gọi một lần cho mỗi world. Đi xa sẽ tạm dừng trận khi không còn ai ở gần. Quay lại để đánh tiếp. Khi đã thắng, tạo world thử khác nếu muốn lặp lại.
- Dùng Creative để quan sát ở ngang đầu rồng, rồi bay sang bên để kiểm tra gáy, hai vai, các vuốt và dáng đuôi. Khi muốn thử sát thương hãy chuyển sang Survival. Mang cung và giáp tốt. Có thể đánh vào mõm, cổ, thân và bàn chân. Đợi rồng hạ thấp để đánh gần.
- Đầu trận, tránh các dấu vàng, nhảy qua sóng tối và lùi vào trong vạch khi rồng quét thân. Qua mốc 65% máu, tránh mưa đỏ, đứng sau trụ khi có gió và đi vào khoảng hở giữa các dải băng. Qua 30%, quan sát nửa sân sáng tối. Khi mặt trời bùng sáng, vào một trong bốn khe tối. Khi đêm sụp xuống, chạy theo vành sáng an toàn.
- Dùng `/zhulong leave` khi ở Chung Sơn để về Tâm Taixu. Bầu trời, sương và ánh sáng môi trường theo chu kỳ gốc Taixu. Phân biệt trạng thái bằng sắc vảy, bờm và hào quang của rồng. Khi trúng Night Seal, người chơi vẫn bị giảm tầm nhìn trong thời gian ngắn.

## Tùy chỉnh

Sau lần mở đầu, đóng game hoặc máy chủ trước khi sửa `config/zhulong.properties`. Giá trị mặc định là `health=1200`, `damage=1`, `effectTicks=90`, `quality=1`, `shake=0.45`, `debug=false`. Máu áp dụng khi gọi boss mới. Đặt `quality=0` để giảm chi tiết vảy và hiệu ứng hoặc `shake=0` để tắt rung máy. Các giá trị này nằm trên client. Khi bật debug ở server, quản trị viên có thể dùng `/zhulong test` với tên chiêu gợi ý khi trận đang diễn ra.

## Kiểm định trong workspace

Các script dùng môi trường JDK 25, Python, FFmpeg và bộ Minecraft đã chuẩn bị trong project. Thay alpha2 bằng nhãn mới trước khi build lại để giữ các bản cũ.

```powershell
python -u zhulong/build.py alpha2
.\zhulong\client.ps1 -Tag alpha2 -Trial taixu
python -u zhulong/audit.py alpha2 -91234567
python -u zhulong/release.py alpha2 -91234567
```

GeckoLib 5.5.7 cho Fabric 26.3 lấy từ [Modrinth](https://modrinth.com/mod/geckolib/version/kSxHvs99). Bản dựng kiểm SHA-512 trước khi dùng. Giấy phép MIT nằm trong JAR và kèm theo gói cài. Tạo hình, chuyển động và âm thanh Chúc Long được tạo trong project.
