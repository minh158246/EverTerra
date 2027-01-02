# Cửu Thiên • Các tầng của Yggdrasil

Tất cả điểm đến thuộc cùng Overworld. Tầng 0 là Nether Root bổ sung. Mã -1 dùng cho sảnh tại mặt đất thường. Xem [bảng biên Y](C9_GEOMETRY_REPORT.md).

|Mã|Cảnh giới|Tâm Y|Biome ở điện|Sinh vật theo luật C9|Hiệu ứng|Trọng lực khi rơi|Mở từ|
|---|---|---:|---|---|---|---:|---|
|0|Nether Root|-1536|minecraft:basalt_deltas|magma_cube|ash|1|1|
|1|Root Underworld|1536|everterra_next:tartarus_ashen_spurs|skeleton|soul|1|2|
|2|Mortal Midgard|3072|minecraft:meadow|villager|breeze|1|Sẵn có|
|3|End Taixu|4608|minecraft:end_highlands|enderman|rift|0.6|1|
|4|Kunlun Jotun|6144|everterra_next:kunlun_thunder_valley|goat|thunder|0.95|3|
|5|Penglai Alfheim|7680|everterra_next:penglai_veiled_sea|dolphin|tide|0.9|4|
|6|Olympus Heavenly Court|9216|everterra_next:olympus_mytikas_crown|iron_golem|storm|1|5|
|7|Shanhai Beast Frontier|10752|everterra_next:yggdrasil_hvergelmir_ridge|ravager|spores|1|6|
|8|Immortal Spirit Forest|12288|everterra_next:yggdrasil_urd_meadow|allay|pollen|0.84|7|
|9|Yggdrasil Crown|13824|everterra_next:yggdrasil_mimir_hollow|phantom|stars|0.7|8|

## Điểm cần xem trong world mới

- **0** có nền basalt, rễ đỏ và biển dung nham. Vùng ngoài sảnh gây sát thương nhiệt, chặn đặt nước thông thường.
- **1** có nền linh hồn, rãnh cát linh hồn và đường sang sân Hades.
- **2** là trạm đầu có đồng cỏ, dấu tích nông trại và điện mở đường xuống tầng 1.
- **3** có đảo End Stone rời, tháp purpur, chorus, Enderman và giảm gia tốc rơi.
- **4** có núi cao, tuyết, quặng Stormvein trên cao và sét bằng hệ có sẵn.
- **5** có biển, đảo và sân Poseidon. Tâm xoáy gần X −84, Z +10 tính từ giếng. Lực lên người trong nước dùng mẫu gió, sóng và vận tốc xoáy của EverTerra.
- **6** có nền thạch anh, sét và sân Zeus.
- **7** có núi, rừng, xương, Ravager và rãnh đất đỏ.
- **8** có rừng anh đào, hồ hồi phục, phấn hoa và cành cao.
- **9** có tán lớn, điện có vòng vàng và cờ khởi động Ragnarök trong dữ liệu thế giới.

## Nhịp môi trường của P144.6

|Tầng|Giờ chủ đạo|Nền nhiệt thiết kế|Phạm vi cập nhật phía server với cấu hình mặc định|
|---|---|---:|---:|
|0|Đêm|65 °C|1.152 block|
|1|Hoàng hôn|6 °C|736 block|
|2|Ban ngày|22 °C|736 block|
|3|Đêm|−8 °C|736 block|
|4|Bình minh|−18 °C|760 block|
|5|Ban ngày|25 °C|807 block|
|6|Giữa trưa|16 °C|854 block|
|7|Hoàng hôn|30 °C|901 block|
|8|Bình minh|23 °C|1.412 block|
|9|Đêm|10 °C|2.182 block|

- Tại mỗi tầng dùng `/c9 inspect`. Thời điểm dao động quanh khung giờ của cảnh giới. Nhiệt độ hiển thị thay đổi theo ánh sáng và cường độ thời tiết, chưa gây thêm sát thương.
- `C9RealmCycle` tính từ tick thế giới, tọa độ cây và mã tầng. Người chơi cùng tầng vào cùng thời điểm có chung điều kiện. Không cần chờ người đầu tiên tới để khởi động chu kỳ. Khi máy chủ dừng, thời gian trò chơi cũng dừng.
- Mặt trời, trăng, sao, màu trời, sương và ánh sáng nền phản ánh trạng thái cục bộ. Client ngừng vẽ màn mưa và tuyết Overworld khi ở trong cảnh giới. Hiệu ứng hạt và âm thanh riêng thay đổi cường độ. Ở Côn Luân và Olympus, sét của C9 chỉ được gọi khi cường độ từ 60% và các điều kiện cũ thỏa mãn. Không thay đổi lực nước của Poseidon.
- Vùng hoạt động lấy giá trị lớn hơn giữa bán kính đảo và chiều dài cành cộng 32 block. Ranh giới gây sát thương, gọi sét và sinh quái hoang giữ ở bán kính đảo. Không chặn sinh vật vanilla. Vùng nền ngoài tầm nhìn, mặt đất và các khe không được gán giờ địa phương. Hình xa của cây vẫn nhìn được tới 4.608 block khi cùng tầng.

## Phạm vi triển khai

Dữ liệu nằm trong `src/c9/resources/c9/realms.json`. Sửa trước khi đóng gói và tạo world mới. Các trường đã dùng gồm tên, tâm, biome, vật liệu, khoảng cách điện, sinh vật, hiệu ứng hạt, giảm trọng lực, âm thanh, màu sương trên hình cây xa và điều kiện mở khóa. Luật theo tầng bổ sung địa hình, sát thương, dòng nước và sét. Tỷ lệ văn hóa định hướng kiến trúc cụm nhà. Cảnh giới dùng chung dữ liệu thời gian nền của Overworld. Giờ cục bộ không dịch chuyển đồng hồ dùng cho ngủ, cây trồng, redstone hoặc AI vanilla. Biome ở đây tái sử dụng registry hiện có.

Các điện dùng chung kết cấu cột và mái với biến thể vật liệu, hoa văn và tỷ lệ. Còn thiếu thành phố End đầy đủ, rồng End trong Overworld, đại đô thị trên cây, phe phái, chuỗi nhiệm vụ, sự kiện Ragnarök hoàn chỉnh và kiểm thử cân bằng. Nether và End gốc vẫn tồn tại cho tương thích. Chúng không thuộc tuyến C9.

Từ P141, các điện có mái nhiều tầng và vật liệu riêng. Từ P142 có cư dân và lực nước lên thuyền. P144 mở rộng đỉnh cây bằng ba lớp cành trên tầng 9. P144.5 thêm ánh sáng nền. P144.6 thêm giờ và điều kiện cục bộ. Các hệ này chưa mô phỏng toàn bộ khí hậu độc lập. Các hệ thống boss cũ được giữ nguyên byte-for-byte.

## Bố trí boss thực tế Mythic Realms dev4
Xem [bảng vùng/boss mới](C9_MYTHIC_REALMS_VI.md). Các tầng 4,5,7,8,9 chưa có boss thần thoại riêng mới; không nhầm kế hoạch với nội dung phát hành.
