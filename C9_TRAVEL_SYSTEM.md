# Yggdrasil Ascension • Hướng dẫn chơi thử

## Khởi động an toàn

1. Tạo **thư mục game riêng hoàn toàn trống** dùng Minecraft Java 26.3, JDK 25, Fabric Loader 0.20.1 và Fabric API 0.166.0+26.3. Giải nén gói P144.6 vào thư mục đó rồi thêm Fabric API vào `mods`. Nếu cài từ project, đặt Fabric API cùng **cả 5 JAR** trong `build/c9-p144.6/modules` vào `mods`. Không mở save của bản khác trong profile này. Không trộn với bản gộp P132, addon Height14400 P133, JAR test hoặc các mod thay đổi chiều cao. Bốn module nền có số phiên bản P132, trong đó có dữ liệu world cao từ nhánh P133.
2. Nếu cài từ project, chép `build/c9-p144.6/everterra-height14400.profile` vào **gốc thư mục game mới** cạnh thư mục mods. Thêm JVM argument `-Deverterra.height14400=true`. Cấu hình client thử dùng thêm `-Xmx4G -Deverterra.alpha.headOnly=true -Deverterra.alpha.lightweightStatues=true`. Giảm tầm nhìn ban đầu xuống 2–4 chunk. Dedicated thử cần thêm `-Deverterra.c9.dedicated=true` và `level-type=everterra_next:nine_heavens`.
3. Tạo **world mới** với preset **Nine Heavens**. Không bật thêm pack tùy chọn để thử C9. Không chép save cũ hoặc tự thêm marker cho bất kỳ save nào. Bản này đổi định dạng tọa độ trên toàn tiến trình. Mở lại world C9 bằng đúng profile, phiên bản và bộ JAR đã tạo nó.
4. Nếu profile không khớp, dừng ở lỗi chặn. Không xóa marker để ép mở. Đây là bản thử nghiệm có thể thay đổi định dạng. Cấu hình vị trí được tạo ở `config/everterra-c9.json`.

Bản P144.6 giữ nguyên dấu nhận diện chiều cao P144 và giao thức mạng. Tệp `everterra-height14400.profile` trong ZIP đã đúng. Không đổi chuỗi nhận diện theo tên bản vá. Dùng đúng bộ 5 JAR của cùng một ZIP trên client và server.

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

## Ghi chú lịch sử của P144.4
Bản thử P144.4 có 5 JAR và tệp marker `everterra-height14400.profile` (cùng profile kỹ thuật P144). Dùng **instance mới, world mới**, không thay thế 4 JAR của instance đang chơi hoặc mở save thử từ revision trước. Minecraft Java 26.3, JDK 25, Fabric Loader 0.20.1, Fabric API tương ứng 26.3. Thêm `-Deverterra.height14400=true` vào JVM arguments, marker nằm cạnh thư mục `mods`, không nằm trong `mods`. Mặc định render distance 2–4 chunk khi thử trên MSI 16 GiB. Không trộn bản monolithic hoặc Height14400 cũ. Chọn preset Nine Heavens. Với người chơi Survival, thao tác chuột phải Heart đã được kiểm chứng qua TCP. `/c9 travel <id>` và `/c9 return` là lệnh độc lập không yêu cầu OP, các lệnh `layer`, `unlock`, `locate`, `validate_*` vẫn dành cho OP. Các lệnh `/c9 ...` cũ giữ nguyên nhưng root EverTerra có thể bị yêu cầu OP, nên ưu tiên `/c9`.
