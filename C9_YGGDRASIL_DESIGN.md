# EverTerra Next P144.6 • Yggdrasil và Cửu Thiên

## Yêu cầu bổ sung của chủ dự án

Yggdrasil phải là đại công trình quy mô thế giới. Một trục duy nhất nối Nether Root bên dưới tầng 1 tới Crown of Yggdrasil ở tầng 9. Mỗi đoạn trục vượt đủ 1.152 block giữa hai cảnh giới. Thân đủ rộng cho giếng vận chuyển, Heart, cầu, khoang, nhựa cây, hầm ngục, điện thờ, cổng tầng, người canh giữ và sân boss. Từ xa vẫn phải nhận ra phần tương ứng của cây. Tạo rễ, lớp vỏ, tán, sương và hình cây từ xa theo mức chi tiết phù hợp với hiệu năng.

Cây là mốc định hướng, tuyến đi tự nhiên duy nhất giữa các tầng, mạng hầm ngục, hệ vận chuyển, hệ sinh thái sống và trung tâm cốt truyện. Đây là mục tiêu sản phẩm. Phạm vi đã chạy và các phần còn thiếu được tách riêng trong [báo cáo kiểm thử](C9_TEST_REPORT.md).

## Hình học và tỷ lệ

|Bộ phận|Quy mô của mã P144|Cách tạo|
|---|---|---|
|Nether Root|Đường kính danh nghĩa 1.020 block|Vỏ đỏ xoắn nhiều múi. Bán kính mục tiêu 510, thay đổi theo góc|
|Rễ dưới|Bán kính 1.120, trải khoảng 2.240 block|10 rễ lớn, chia nhánh và chìm xuống dưới biển dung nham|
|Thân từ tầng 1 đến 9|Đường kính 128–384 block|Bán kính 64–192 tùy cao độ và hướng, vỏ kép với khoảng rỗng, gân và cửa|
|Giếng giữa|Đường kính ngoài khoảng 17–22 block|Ống riêng có đài tại 11 điểm dừng. Có đường thoát ngang|
|Khoang|Vòng hành lang ở bán kính 29–56|Lối chữ thập, phòng bên, cầu, đèn và tầng nền. Điện chính ở X +48|
|Cành giữa|Bán kính 587–869 block ở tầng 1–7|Tám cành chính uốn theo bán kính, nhánh phụ, phần lớn cành dày có khoang rỗng|
|Tầng 8|Bán kính 1.380 block|Cành và tán phụ|
|Tầng 9|Bán kính 2.150, trải khoảng 4.300 block|12 cành chính và vòm lá. Hình xa dùng lưới 3D theo trục thật|
|Sân boss|Tâm ở X +244, Z +0 tính từ giếng|Sân thật ở tầng 1, 5, 6. Nhận dạng bằng chữ ký sàn của hệ cũ|

Chiều cao mặc định từ đáy phong ấn ở Y −1.728 tới vai thân ở Y 13.926. Từ đây vỏ thu hẹp tới Y 14.254. Tán phụ trên tầng 9 có ba lớp gồm lần lượt 10, 8 và 6 nhánh, bán kính 1.870, 1.320 và 760 block. Phần này thuộc cây, không tạo thêm tầng thứ 10. Giới hạn sinh tán là giá trị nhỏ hơn giữa Y tâm tầng 9 cộng 490 và Y 14.389. Phạm vi đảo mặc định bán kính 736, có biên thay đổi theo nhiễu và khoảng trống giữa các đảo. Cành vượt khỏi đảo. Chưa có thành phố hoàn chỉnh trên các cành. Bề rộng đo theo đường kính mô hình, không phải số block đặc.

## Tích hợp

- Đã kiểm tra dự án ở nền Git `9fafa1e`, gồm các thay đổi P132 chưa commit và nhánh thử độ cao P133. Dùng Minecraft 26.3, Fabric, Loom 1.19.7, tên chính thức, Gradle 9.8.2, JDK 25.0.5. Không đổi phiên bản hay loader.
- Giữ hệ địa hình hiện tại. `C9World` dùng trường độ cao `PlanetTerrainDensity`, kiểm tra 9 điểm đất, vùng Olympus và các cấu trúc gần điểm đặt trước khi chọn. Tối đa 256 ứng viên từ seed. Tâm giếng nằm tại ô (8,8) trong chunk. Mặc định cách điểm sinh 10.000–25.000 block, ưu tiên 12.000–18.000. Nếu không tìm được điểm phù hợp, báo lỗi. Phạm vi rà cấu trúc tập trung ở lõi. Chưa loại trừ mọi giao cắt ngoài rìa.
- `C9State` dùng SavedData để giữ một điểm neo, độ cao, vị trí sinh gốc, cấu hình hình học, tiến trình người chơi và sức sống chung. Sau khi tạo world, không thay đổi offset, bán kính hoặc quy tắc sinh. Phiên bản này không hỗ trợ di trú save.
- `C9GenerationMixin` chạy trên ProtoChunk ở cuối bước features, trước chiếu sáng. Mỗi cột tính theo tọa độ thế giới, chỉ ghi chunk sở hữu. `C9Terrain` đặt biome, đảo, điện và sân. `TreeScale` và `Yggdrasil` tạo vỏ, cành, lõi và khoang. Không cần thêm data pack thủ công.
- `C9Horizon` dùng hệ dựng mesh có sẵn của mod, tô màu theo tầng và khoảng cách. Máy chủ gửi thông số ở vùng 4.608 block quanh cây. Không cần nạp cả vòm tán. Hình xa là mô hình đơn giản hóa, không có va chạm. Block trong chunk thật quyết định va chạm.
- `C9Courts` cùng mixin tra cứu sân tái sử dụng khối trang trí và điều kiện nhận diện của `OlympianMiniBossSites`. Không sửa AI, đòn đánh, âm thanh, sát thương, vật phẩm hay mô phỏng nước Poseidon. Tầng 5 gọi lại hàm gió, sóng và xoáy của hệ biển. Chưa có mô phỏng thủy lực tuần hoàn nhựa cây xuyên chín tầng.
- `C9ProtectionMixin` chặn thao tác đổi block tại biên trên và dưới và quanh đài. Vòng Seal vật lý nằm ở chân mỗi tầng quanh trục. Aperture là đài vận chuyển có ánh sáng. Quá trình đi qua biên do máy chủ điều phối. Hệ kiểm tra đích dịch chuyển, va chạm ngọc Ender và vị trí cuối tick của người Sinh tồn. Không tạo mặt phẳng phong ấn toàn thế giới. Không tuyên bố phòng được mọi mod có quyền ghi trực tiếp chunk.
- C9 đóng gói riêng bằng `tools/height14400/c9.py` để chỉ kích hoạt thay đổi định dạng trong profile tự nguyện. Mã C9 ở `src/c9` không chạy trong JAR Gradle thường. Dùng đúng bộ 5 module. Nếu chỉ lấy một JAR hoặc cài chồng lên bản thường sẽ thiếu điều kiện chạy.

### Hiển thị từ xa trong P144.1

`HorizonProjection` dùng cùng hệ số thu nhỏ cho tọa độ mô hình và bán kính vùng đã tải. Trước đây, khi đứng cách trục 2.600 block và đặt tầm nhìn 2 chunk, ngưỡng 42% của 32 block áp lên hình đã thu nhỏ tương ứng khoảng 1.278 block trong thế giới. Nó có thể ẩn đầu cành chỉ cách camera 450 block. Nay ngưỡng trong thế giới là khoảng cách tải cộng bán kính phần được vẽ. Mỗi đoạn cành vẫn được lấy mẫu tại đầu đoạn phía ngoài, nên giao cắt rất gần camera cần xem thêm khi bay liên tục.

`C9Canopy` lấy các mặt cắt lá dọc theo đường cong ở tầng 8, 9 và ba tầng cành phụ. Chiều rộng thay đổi theo vị trí và khoảng cách. Tán xa được xấp xỉ để tránh che hết cảnh. Hình lá không khớp từng block. Không đổi tâm, đường đi, hình học va chạm, sinh chunk, giao thức hay dữ liệu ghi trên đĩa.

### Mốc P144.5 và P144.6

P144.5 đã có 72 cụm tán rỗng, cành chống, nhà trên cây, chiếu sáng theo tầng và sửa hiển thị hình cây phía sau khối gần. P144.6 giữ nguyên hình học và dữ liệu world. Tọa độ và thời gian trò chơi đã được đồng bộ qua dữ liệu có sẵn. `C9RealmCycle` lấy mẫu từ đó mà không ghi thêm trạng thái vào save hay gửi seed cho client. Phía server, `C9Travel` cập nhật môi trường theo phạm vi cành và vẫn gửi vị trí cây cho Spectator. Phía client, sky, fog, lightmap và lớp mưa sử dụng trạng thái của tầng đang xem. Xem [luật chi tiết từng tầng](C9_REALM_LAYER_REFERENCE.md).

## Tài liệu đi kèm

[Bảng độ cao](C9_GEOMETRY_REPORT.md) · [Nội dung từng tầng](C9_REALM_LAYER_REFERENCE.md) · [Cài và di chuyển](C9_TRAVEL_SYSTEM.md) · [Kiểm thử](C9_TEST_REPORT.md) · [Hiệu năng](C9_PERFORMANCE_REPORT.md)

## Yêu cầu gốc bổ sung cho P141

> YGGDRASIL MUST BE A COLOSSAL WORLD-SCALE MEGASTRUCTURE.
>
> It must extend vertically from the Nether Root below Layer 1 to the Crown of Yggdrasil at Layer 9, crossing every 1,152-block vertical gap.
>
> It must not look like a thin giant tree, a decorative pillar, or a normal Minecraft tree.
>
> The main trunk must be wide enough to contain a central transportation shaft, internal chambers, World Tree Heart, bridges, roots and sap channels, dungeon spaces, shrines, realm access nodes, boss and guardian areas.
>
> Use a variable scale.
>
> - Nether Root — extremely wide, approximately 600–1,200 blocks across.
> - Lower root system — hundreds to thousands of blocks wide.
> - Main trunk — approximately 128–384 blocks wide depending on altitude.
> - Middle branches — hundreds of blocks long.
> - Upper crown — branches spreading across several kilometers.
> - Layer-specific branches — large enough to create structures, paths, settlements, and arenas.
>
> The tree must be visually readable from extremely far away. From each realm, the player should see a massive portion of the tree appropriate to that layer.
>
> Do not generate the tree as one solid block mass. Use a hollow or semi-hollow megastructure with procedural roots, layered bark, internal chambers, branches, fog, distant silhouettes, and sparse detail generation for performance.
>
> The tree must function as the vertical axis of the Nine Heavens, the only natural route between layers, a visible world landmark, a dungeon network, a transportation system, a living ecosystem, and the central lore object of EverTerra.

## P141 — cải tiến sau P134
- Thêm tấm Celestial Seal vật lý dày 1 block ở biên dưới của tất cả 10 vùng trong bán kính hữu hạn của vùng đất; chừa lỗ lõi giếng d<7. Không tạo mặt phẳng vô hạn. Cơ chế server-authoritative vẫn chặn vượt biên ngoài phần đất.
- Sửa LOD: chỉ vẽ tầng hiện tại theo Y thật, kể cả khi tải xa; thân cây chỉ hiện đoạn tương ứng, bỏ toàn bộ các tầng khác khỏi mesh LOD. Chế độ overview dành riêng kiểm thử có thể bật bằng -Dc9.auditOverview=true và Spectator.
- Thêm tán nhiều lớp và các múi hình khối cong hơn, cành dày, vân thân; lá vật lý có nhiều lớp, không chỉ mặt phẳng.
- Thêm mái tầng, đầu mái cong, đỉnh tháp Purpur và cột đèn linh hồn theo chủ đề. Vẫn chưa phải thành phố hoàn chỉnh.
- Sky/fog theo từng tầng trên renderer vanilla; không tác động bên ngoài vùng cây hoặc dimension khác. Không cam kết với mọi shader/LOD ngoài mod.
P141: branch paths, vaulted guardian rooms, village/garden districts on boughs, native section gate, exact NBT palette-cache and bounded save queue. All 11 stations + district tested in actual gameplay, not final visual design.

P141: curved physical hollow buttress arches, unique bark/sapwood and rune textures, middle branch foliage, volumetric distant canopy, real branch district silhouettes, improved vault/road illumination. More ecological and cultural content to follow.
