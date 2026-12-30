# Yggdrasil Ascension • Hướng dẫn chơi thử

## Khởi động an toàn

1. Dùng một thư mục game trống dành riêng cho Cửu Thiên. Cài Minecraft Java 26.3, JDK 25, Fabric Loader 0.20.1 và Fabric API 0.166.0+26.3.
2. Chép đúng sáu JAR EverTerra của cùng bộ vào `mods`. P144.18 dùng C9 mới cùng Core và Mythology Perf419, World và Ocean Weather 132.1, Height Engine 1.0.0. Thêm Fabric API riêng. Không ghép hai C9, bản gộp, Height14400 cũ hay JAR kiểm thử. Tắt gói tài nguyên Art416–418 cũ.
3. Chọn preset **Nine Heavens**, world mới, ban đầu đặt tầm nhìn 2 chunk. Height Engine tự tạo tệp nhận diện cho thư mục mới. Client không cần thêm cờ chiều cao hoặc chép tệp nhận diện. Máy chủ riêng cần `-Deverterra.c9.dedicated=true` và `level-type=everterra_next:nine_heavens`.
4. Giữ save chơi chính ở profile riêng. Dùng lại đúng bộ mod khi mở world thử. Nếu có cảnh báo sai định dạng, giữ nguyên tệp nhận diện. Không sửa marker để mở ép. Đường và nhà mới được sinh ở chunk mới, chỗ tiếp giáp chunk cũ có thể không liền mạch.

## Đến bên ngoài cây từ P144.15

Dùng **`/c9 vista`** trong Overworld Nine Heavens với quyền lệnh ở Creative hoặc Spectator. Lệnh tìm cây của world hiện tại, đợi vùng đích nạp rồi đặt bạn cách trục cây 450 block về phía đông, nhìn về phía tây. Ở Creative, lệnh bật bay để bạn đứng yên trên không. Không mở khóa tầng hoặc đổi chế độ chơi. Nếu đang đi thang hoặc gọi rễ, đợi chuyến đi kết thúc.

Trên các bản cũ, `/c9 locate yggdrasil` chỉ báo tọa độ Heart và `/c9 layer -1` đưa bạn vào sảnh bên trong. Seed 42 mặc định có thể dùng `/tp @s -14742 192 8712 90 4` ở Spectator.

## Các khu trên cành từ P144.15

Bật lệnh trong world thử. Gõ `/c9 locate district 5 2` để lấy tọa độ giữa sân hải đăng. Chuyển sang Spectator rồi dùng `/tp @s X Y Z` với tọa độ trả về. Bay lên khoảng 30 block để nhìn đường đi vào hai đầu sân. Số đầu là tầng, số sau là nhánh đánh từ 0. Tầng 0 có 10 nhánh, tầng 9 có 12, các tầng khác có 8. Lệnh tính vị trí theo seed nên không ép sinh chunk ở xa.

| Tầng | Khu trên cành | Lô xây dựng trong 4 lô |
| --- | --- | --- |
| 0 Nether Root | Lò luyện đá đen | 2 |
| 1 Root Underworld | Sân bia và đèn hồn | 2 |
| 2 Mortal Midgard | Chợ mái sọc và nhà dân | 4 |
| 3 End Taixu | Vòm pha lê | 1 |
| 4 Kunlun Jotun | Tháp canh | 2 |
| 5 Penglai Alfheim | Hải đăng | 3 |
| 6 Olympus Heavenly Court | Sảnh cột thạch anh | 4 |
| 7 Shanhai Beast Frontier | Trại lều | 1 |
| 8 Immortal Spirit Forest | Vườn anh đào | 2 |
| 9 Yggdrasil Crown | Đài thiên văn | 1 |

Các lô còn lại là sân vườn, đá hoặc cụm tinh thể. Vòm và đài là kiến trúc cảnh quan. Để thử công trình trên đảo, dùng `/c9 locate site 2 great`, thay `2` bằng tầng 0–9 và `great` bằng `small`, `medium` hoặc `large`. Mật độ trên đảo độc lập với số lô trên cành. Bán kính đảo tùy chỉnh nhỏ có thể thiếu chỗ cho công trình rất lớn.

## Xem nhanh trong world thử

Chọn seed `42`, bật lệnh rồi dùng `/c9 locate yggdrasil`. Với cấu hình mặc định, Heart nằm ở **−15192 100 8712**. Trong Creative, dùng `/c9 layer -1` để đến sảnh. Đợi nạp vùng nếu đang ở xa. Để xem tán ở góc chụp thử, chuyển sang Spectator rồi dùng `/tp @s -12592 13950 8712 90 4`. Để xem rễ, dùng `/tp @s -14742 192 8712 90 4`. Để xem tầng 8, dùng `/tp @s -13492 12390 8712 90 4`. Trở về Creative trước khi gọi lại lệnh layer. Hãy ở trên sàn an toàn rồi mới đổi sang Sinh tồn.

Để xem block thật ở làng tầng 8, chuyển sang Creative trong world thử seed 42 mặc định rồi chạy `/tp @s -15069.5 12425 9726.5 83.15 0`. Đây là điểm đứng trên sàn mà client kiểm tra. Ở góc xa, game dùng hình 3D đơn giản hóa. Khi tới gần, nhân vật đi trên các khối được sinh trong chunk. Hình xa không có va chạm hoặc vật phẩm riêng.

## Chơi Sinh tồn

Ghép không theo hình một la bàn, một chồi sồi và một mảnh thạch anh tím. Dùng Norn Compass để xem hướng và khoảng cách tương đối tới cây. Tìm cụm vỏ cây, rêu và nhựa cây trên đất khô ở Y 65–190. Bấm chuột phải vào World Root Echo ở giữa, nhớ để trống chỗ trong túi. Mỗi nhân vật nhận một World Root Fragment tại mỗi di tích. Một vùng 512 × 512 có tối đa một vị trí ứng viên. Bấm la bàn nhiều lần không cấp mảnh. Hướng tăng từ 4 lên 8 rồi 16 hướng ở mốc 2 và 5 mảnh. Độ chính xác dựa vào số mảnh từng nhận.

Vào đường xuyên rễ tới Heart. Đứng trong vòng 7 block quanh trục và dùng chuột phải trên đài để tới Midgard. Tìm Norn Sigil ở phía đông, cách tâm 48 block và cao hơn sàn 1 block. Bấm chuột phải rồi quay lại đài. Giữ Shift và bấm chuột phải để chọn đích, thả Shift và bấm lần nữa để đi. Chờ trên đài 44 tick, xuống thú cưỡi trước. Từ mặt đất đến tầng 2 rồi mở tầng 1. Tầng 1 cho phép mở cả Nether Root (0) và tầng 3. Sau đó đi theo tuyến 3 → 4 → 5 → 6 → 7 → 8 → 9. Từ trạm đã mở có thể chọn về mặt đất. Đài cùng trục X/Z nên chunk đích thường đã nạp.

- `/c9 inspect` xem tên tầng, giờ địa phương, loại và cường độ thời tiết, nhiệt độ ước tính và sức sống của cây. Dùng `/c9` trực tiếp khi không có quyền quản trị. Lệnh qua `/everterra c9` có thể bị khóa bởi quyền của lệnh gốc. `/c9 travel <id>` chọn đích đã mở khi đứng trên đài. `/c9 return` gọi lại trạm hợp lệ ở tầng hiện tại nếu bị lạc, có thể mất vài giây khi giếng chưa nạp.
- Với quyền quản trị dùng `/c9 locate yggdrasil`, `/c9 locate layer <0..9>`, `/c9 layer <-1..9>` để đến ngay và `/c9 unlock <0..9>` để mở khóa. Mã -1 là mặt đất. Các lệnh thay đổi quyền mở tầng của nhân vật thử.
- `/c9 validate_geometry`, `validate_tree`, `validate_seals` kiểm tra cấu hình hoặc mẫu tại giếng. `/c9 test_travel` chạy chuyến đến tầng 2 hoặc về mặt đất từ tầng 2. Lệnh người chơi chạy từ console cần tiền tố `execute as @a at @s run` trên server thử một người.

## Tránh kẹt

Máy chủ kiểm tra sàn, hai ô không khí, va chạm, biên thế giới và vị trí của người chơi khác. Đi khỏi đài khi đang chờ sẽ hủy chuyến. Nếu điểm đến bị chặn, nhân vật ở lại. Trạng thái quyền mở tầng, mảnh, điện đã dùng và điểm đến cuối lưu theo UUID. Chuyến đang đếm giờ được hủy khi thoát. Khi cứu hộ, máy chủ thử trạm gần nhất đã ghi rồi thử sảnh mặt đất. Hành khách phải xuống trước khi đi. Chỉ thử trong world riêng.

## P144.18: công trình trên mặt đất và khu chuyên biệt trên cành

Dùng `/c9 vista 2` cho chợ Midgard, `/c9 vista 5` cho hải đăng Penglai. Có thể thêm số thứ tự, ví dụ `/c9 vista 2 4`. Lệnh yêu cầu Creative/Spectator có quyền. Seed 42 bán kính 736 có 411 vị trí cũ và 62 điểm mới. C9 tích hợp 30 block riêng, không cần resourcepack. Giữ nguyên Nether và End portal theo yêu cầu hiện tại.
