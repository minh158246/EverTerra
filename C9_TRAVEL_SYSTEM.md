# Yggdrasil Ascension • Hướng dẫn chơi thử

## Khởi động an toàn

1. Dùng một thư mục game trống dành riêng cho Cửu Thiên. Cài Minecraft Java 26.3, JDK 25, Fabric Loader 0.20.1 và Fabric API 0.166.0+26.3.
2. Giải nén [FULL-INSTALL Mythic Realms dev4](https://github.com/minh158246/EverTerra/releases/download/v1.0.0-c9-preview.144.25-mythic-realms.dev4-riverstitch.alpha3/EverTerra-C9-P144.25-MythicRealms-dev4-RiverStitch-alpha3-FULL-INSTALL.zip) và chép đủ 8 JAR trong mods/. Không cài Fenrir, Root Abyss, Zhulong rời; đã tích hợp trong C9. GeckoLib 5.5.7 và Fabric API đã kèm. Giữ Height Engine storagefix.2.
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

## Công trình và vật liệu trong P144.20

Dùng `/c9 vista 2` cho chợ Midgard, `/c9 vista 5` cho hải đăng Bồng Lai. Số cuối chọn điểm từ 1 trở đi, ví dụ `/c9 vista 2 4`. Lệnh yêu cầu Creative/Spectator có quyền. Seed 42 bán kính 736 có 411 vị trí công trình trên đảo và 62 điểm đất khô. Mở Atlas-Seed42.html sau khi giải nén để xem tọa độ và ảnh. Cổng Nether và End giữ nguyên.

Mỗi vùng có 6 block trong nhóm Building Blocks của Creative. Đất, đá vân, gạch, phù điêu, đá trời và đèn dùng ID riêng. Gõ `/give @s everterra_c9:lagoon_lantern` để thử đèn ngọc trai. Gõ `/give @s everterra_c9:meadow_lantern` để so với đèn hội. Bộ này có 60 ID, gồm 40 ID cũ và 20 ID mới. Đèn và phù điêu có mô hình riêng. Phù điêu giữ va chạm nguyên khối để sàn đi lại được.

|Mã|Vùng|Dấu hiệu ở điểm mặt đất|
|---|---|---|
|0|Rễ Nether|Lò cao, song sắt và máng than|
|1|Âm Phủ|Hốc mộ, bia vỡ và sườn xương|
|2|Midgard|Chợ mở, tám sạp, đài phun nước và nhà hội có đồng hồ|
|3|Thái Hư|Vòng nứt và cụm tinh thể nhô lệch|
|4|Côn Luân|Tháp cao, cổng gỗ và diềm tuyết|
|5|Bồng Lai|Hải đăng sọc sáng, sàn gỗ và cọc buộc thuyền|
|6|Olympus|Sân cột đá, bậc thềm và ghế đá hai bên|
|7|Sơn Hải|Lều, khung phơi và bàn sơ chế|
|8|Linh Lâm|Giàn hoa anh đào, ghế đá rêu|
|9|Tán Yggdrasil|Vòng thiên văn và bàn quan sát hình cung|

### Đi chợ Midgard

Ở seed 42, thử lần lượt `/c9 vista 2` (49×49), `/c9 vista 2 2` (39×39) và `/c9 vista 2 3` (43×43). Từ cổng đi ngang hai quầy đầu, vòng qua bồn nước rồi vào nhà hội. Thử đi theo lối bên hông tới xe chở hàng và lò rèn. Khi luật sinh mob đang bật, các quầy gần người chơi nhận tối đa bốn dân làng có nghề, mỗi vị trí chỉ sinh một lần. Dùng Creative để tương tác với dân làng. Khu trên cành vẫn có phiên bản chợ nhỏ riêng.

## Mở rộng ngang (Frontier tích hợp trong C9)

- Sáu JAR EverTerra như cũ; không cài JAR Frontier riêng. Tạo **world mới** từ preset Nine Heavens để bật mở rộng. World cũ không tự chuyển đổi, tránh đường giáp chunk và thay đổi công trình đã xây.
- 9 tầng 1–9 có địa hình bên ngoài bán kính trung tâm 736 block. Nether Root không mở rộng. Tầm X/Z tuân theo giới hạn Height Engine (khoảng ±8 triệu block). Chỉ tạo từng tầng ở các chunk đã nạp gần người chơi, tối đa một cột mỗi tick. Dữ liệu tạo sẵn được lưu theo chunk; mở lại không sinh đè.
- Cơ chế khóa tầng, Yggdrasil, vật liệu, công trình và boss ở vùng trung tâm giữ nguyên. Không bỏ khóa an toàn chunk. Các vùng xa có địa hình riêng, lớp đá sâu hơn, cây cối/khối sinh thái riêng, quặng theo bảng phân bố từng tầng, công trình bản địa theo seed. Chưa có bộ hang động và dungeon đầy đủ như một dimension vanilla. Không dùng bản cũ để mở lại world đã bật Frontier.
- Để test, dùng Creative hoặc Spectator ở world mới, chọn tầng 2 và bay ra ngoài vùng trung tâm. Chờ địa hình mới hiện rõ trước khi hạ cánh. Với Iris Xe nên bắt đầu ở 2–4 chunk. FPS phụ thuộc cấu hình và lượng chunk mới; chưa hứa không lag.


## P144.21: các miền trời và kiến trúc vùng xa

Các tầng có bầu trời chia theo độ cao, mây ở cao độ riêng, màu ánh sáng, mặt trời/trăng và sao theo bản sắc. Midgard và Olympus không bị ép sương môi trường dày khi trời quang; Bồng Lai có sương biển nhẹ, Côn Luân có mây núi, Âm Phủ và Thái Hư tối và phủ sương. Bộ lọc section của vanilla và Sodium giữ lại tầng đang ở, kể cả khoảng không xung quanh, thay vì dùng sương để che cả tầng trên. **Bật Clouds: Fast/Fancy nếu muốn nhìn mây**; khi Off, mod tôn trọng cấu hình máy. Không cam kết tương thích với trình render LOD ngoài Sodium đã kiểm tra.

`/c9 locate frontier <1..9>` báo tọa độ và loại công trình gần khu khảo sát trong world Nine Heavens đã bật Frontier. Có thể đi xa bằng Creative/Spectator để kiểm chứng. Ở world đã chơi P144.20, chunk/tầng đã sinh sẽ không bị sinh lại; chỉ vùng chưa sinh nhận nội dung P144.21. Tạo world mới nếu muốn toàn bộ địa hình đồng bộ. Không buộc sinh chunk khi tìm. Mỗi vùng quy hoạch tối đa một điểm trong ô 256×256, kiểm tra mặt đất, độ dốc, khoảng cách cây; chọn vị trí thực tế tùy seed.
1. Styx necropolis (lăng và bia đá)
2. Timber hamlet (khu nhà gỗ và sân hàng)
3. Echo observatory (đài quan sát tinh thể)
4. Snow monastery (tu viện tuyết)
5. Coastal beacon / Tidal sanctuary (điểm ven biển hoặc điện thủy triều)
6. Marble acropolis (quảng trường cột đá)
7. Fossil hunters' lodge (trại săn, xương hóa thạch)
8. Spirit garden (vườn linh mộc)
9. Celestial observatory (đài thiên văn)

Vùng trung tâm, các đền boss và cơ chế tiến tầng không bị thay thế. Công trình mới ngoài xa không cấp thẳng thần khí hoặc vật phẩm boss; quặng dùng phân bố từng tầng. Tạo thế giới và sinh nhiều chunk mới có thể lag tạm thời; giới hạn theo thời gian tải để tránh sinh cả chín tầng một lúc.

## Boss mới
Xem [vị trí, điều kiện vào và lệnh boss dev4](C9_MYTHIC_REALMS_VI.md).
