# Cửu Thiên & Yggdrasil — nghiên cứu thiết kế EverTerra

**Trạng thái:** nghiên cứu/spec, chưa triển khai địa hình trên cao hoặc cây thật. Bản Preview115 đã hoàn thiện mở rộng các biome mặt đất và giãn công trình. Giữ nguyên hướng trải nghiệm: thần thoại phương Đông và Tây có bản sắc riêng, tên tiếng Anh trong game, cấu trúc lớn tự nhiên, không lặp cùng một loại vòng tròn/hiệu ứng.

## 1. Phân biệt nguồn thần thoại và thiết kế game

- *Hoài Nam Tử*, Thiên Văn Huấn, mô tả chín miền trời theo trung tâm, bốn chính hướng và bốn phương góc; không phải sơ đồ chín tầng thẳng đứng. Xem [Chinese Text Project — Astronomical Teachings 5](https://ctext.org/text.pl?if=en&node=3059&show=parallel), [Lã Thị Xuân Thu — 有始](https://ctext.org/lv-shi-chun-qiu/you-shi).
- Cửu Thiên trong EverTerra có thể lấy những tên ấy để sáng tạo chín tầng dọc theo phong cách tiên hiệp, nhưng thứ tự tầng, khí hậu, sinh vật và thử thách dưới đây là **lore game**, không tự nhận là vị trí cổ thư.
- *Gylfaginning* trong [Prose Edda, bản Brodeur 1916](https://en.wikisource.org/wiki/The_Prose_Edda_%281916_translation_by_Arthur_Gilchrist_Brodeur%29/Gylfaginning) mô tả Yggdrasil là cây tần bì vũ trụ có ba rễ lớn, các giếng Urðr, Mímir, Hvergelmir; Norns chăm sóc cây, Níðhöggr ở phía dưới. [Völuspá, bản Bellows](https://en.wikisource.org/wiki/The_Poetic_Edda_%28tr._Bellows%29/Voluspo) nhắc chín thế giới. Danh sách cố định và sắp xếp chính xác của cả chín không hoàn toàn thống nhất. Không đánh đồng chín thế giới Bắc Âu với Cửu Thiên Trung Hoa.

## 2. Kiểm tra nền tảng EverTerra thực tế

- Preset `everterra_next:nine_heavens` đã tồn tại từ Preview93. Dimension type có `min_y=-2032`, `height=4064`, `logical_height=4064`, tức phạm vi block **Y=-2032..2031**; không phải vô hạn. Overworld thông thường và Nether/End vẫn có preset/giới hạn riêng.
- Điểm quan trọng: preset Cửu Thiên hiện dùng noise settings `planet_olympus_rivers` với min=-64, cao384. Nó **chỉ mở giới hạn xây dựng** chứ chưa sinh đất lên các tầng trời hoặc xuống vực sâu. Không đổi height noise lên 4064 một cách mù quáng: sẽ tăng lượng ô phải xử lý và ảnh hưởng performance.
- `KunlunBiomeSource.wrap()` hiện phân loại theo X/Z và độ cao so với địa hình đất, nên biome mặt đất có thể kéo lên không khí cao. Cần phân loại theo altitude/realm *trước* logic mặt đất, chỉ khi preset Cửu Thiên bật.
- `ChunkTerrainMixin` buildTerrain hậu xử lý sông, hồ, các vùng thần thoại và công trình ở từng chunk. `PlanetTerrainDensity` đang giữ height field mặt đất X/Z. Tách height field mặt đất khỏi field bầu trời; không dùng heightmap trên cùng để tính mặt biển, dòng sông, điểm spawn đất, nước ngọt hoặc cổng an toàn trên mặt đất.
- Yggdrasil hiện có ba biome Urd Meadow, Mimir Hollow, Hvergelmir Ridge và ba monument; chưa có cây thực tế. Dùng đúng tọa độ seed-owned của những biome/monument đang tồn tại, thay vì sinh một cây ngẫu nhiên ở mỗi chunk.

## 3. Cửu Thiên — kiến trúc địa lý đề xuất

Phương án ưu tiên: **cùng một Overworld mở rộng**, giữ mặt đất cũ ở khoảng Y≤319, dựng chín dải trên không, không trộn vào Overworld tiêu chuẩn. Đề xuất bước cao 176 block, phần thân đảo dày khoảng 35–100 block, giữa các tầng có khoảng trống, thác mây và lối bay. Độ cao chính xác điều chỉnh sau benchmark. Không phải tầng nào cũng có đảo cùng một cột X/Z: cụm đảo cấp cao dịch lệch theo seed, không biến bầu trời thành chín tấm trần liền nhau.

| Tầng (đề xuất) | Y | Tên game (English) | Bản sắc và vùng lõi |
|---|---:|---|---|
| 1 | 384–559 | Azure Heaven (Cang Tian) | Biển mây, đảo đá xanh, rừng trúc gió, cổng thiên giới đầu tiên. |
| 2 | 560–735 | Changing Heaven (Bian Tian) | Đảo xếp tầng, vệt gió và thời tiết chuyển đổi, tháp quan tượng. |
| 3 | 736–911 | Deep Heaven (Xuan Tian) | Mây băng đậm, đầm trời phản chiếu sao, núi băng lam đen. |
| 4 | 912–1087 | Hidden Heaven (You Tian) | Vực mây tím than, khe không gian, phế tích nửa ẩn. |
| 5 | 1088–1263 | Bright Heaven (Hao Tian) | Đảo đá trắng ánh bạc, thác sáng, cung điện đá ngọc. |
| 6 | 1264–1439 | Vermilion Heaven (Zhu Tian) | Đá đỏ son, rặng phù thạch, cánh hoa và mây đỏ, cổng son. |
| 7 | 1440–1615 | Flame Heaven (Yan Tian) | Sông plasma/địa nhiệt giả tưởng, núi nổi đồng vàng, cột lửa; không phải Nether thứ hai. |
| 8 | 1616–1791 | Radiant Heaven (Yang Tian) | Biển ánh sáng vàng lam, thác sao, cầu phù thạch lớn. |
| 9 | 1792–1967 | Central Heaven (Jun Tian) | Trung tâm tối cao, cung điện trên biển mây, tinh tú xoay quanh, cổng đại điện lớn. |

Giữ Y1968–2031 làm khoảng trời, tránh đặt khối ngoài giới hạn. Mỗi tầng có một hệ nhóm đảo hiếm và rộng 800–3,000 block theo hướng địa hình, không rải đảo đồng đều hoặc xây hình tròn, ít nhất 120–200 block khoảng trống giữa các đảo con. Trung tâm công trình quan trọng cách nhau ≥700 block (điều chỉnh theo kích thước), cảnh quan đi bộ có hoạt động tự nhiên; không làm chín biome chỉ khác màu texture.
**Heavenly Gate:** cổng lớn bằng khối đá và ngọc với độ sâu thật, cửa năng lượng 3D hoạt ảnh mở dần, safe landing, hai chiều. Chủ đề riêng ở từng tầng. Không khóa cưỡng ép người có Hermes/Chaos, không thêm grind mặc định; có thể chọn cổng lên/xuống, bay xuyên khoảng trời, hoặc đi nhánh của Yggdrasil khi phù hợp lore. Cổng không xóa vùng đất, không spawn vô tội vạ.

## 4. Yggdrasil — World Tree

### Silhouette và địa hình
- Một cây chính ở lõi mỗi vùng Yggdrasil hợp lệ (không phải mỗi chunk). Cây tần bì vũ trụ cổ xưa, thân không tròn đều, xương gỗ vàng nâu/xám bạc, khe mạch xanh-lục/ngọc và vàng nhạt. Rễ mảng lớn ôm núi, nhiều hốc rỗng, khối phủ rêu. Không xây cột thẳng hoặc chồng quả cầu lá.
- Ba rễ chính phân nhánh dài 400–800 block, ngoằn ngoèo theo địa hình hướng về ba vùng giếng tương ứng. Chừa ≥80–120 block quanh nền monument hiện hữu. Truncus phình ở gốc, thân lệch theo nhiều đoạn cong, bán kính gốc đề xuất 35–55 block, thân chính 20–45; cao 900–1,350 block trên preset Cửu Thiên, vòm lá nhiều tầng, bán kính tán 220–360 block. Thân rỗng có đường đi và hang, cành có thung lũng/đảo nhỏ riêng, rễ uốn tránh mặt công trình.
- Preset thường (cao319): không cố ghi cây khổng lồ vượt nóc. Cân nhắc phiên bản low-canopy riêng hoặc chỉ sinh cây thật trong preset Cửu Thiên; giữ ba biome/giếng hiện tại chơi được.
- Các nhánh mở lối đến những cõi Bắc Âu theo narrative (Asgard, Midgard, Jotunheim, v.v.), không đồng nhất các nhánh với chín tầng trời Trung Hoa. Giếng Urd, Mimir, Hvergelmir là ba điểm trụ chính, định danh và công trình sẵn có. Norns/Níðhöggr dành cho phase boss sau, chưa bắt buộc.

### Thuật toán có thể làm bằng Java/Fabric
1. `WorldTreeSite` dữ liệu seed-owned: center, terrain root elevation, ba sanctuary anchors, hướng rễ theo spline, thân và branch graph. Cell moat đủ bán kính; reserve có thể kết hợp selector Preview115 để công trình không mọc xuyên thân.
2. Tạo spline Catmull-Rom hoặc Bézier cho từng rễ/cành, mỗi segment có bán kính thon, vòng gồ/khuyết bark bằng noise seed. Biểu diễn thể tích ống có AABB, loại bằng chunk + section intersection trước khi voxel hóa. Không tạo entity cho từng nhánh/leaf. Dùng block thật/chunk ownership, dạng lớp bark/core/hollow; rễ và cành đủ rộng để đi bộ.
3. Canopy: ellipsoid lobes bất đối xứng, coarse density + finer fragmentation; tán rời nhau, nhiều lớp lá đan xen; điểm rơi ánh sáng và thác nước tại cành. Chọn block palette theo tuổi/altitude, ánh sáng giới hạn (không hàng triệu block phát sáng).
4. Chunk-local generator không đọc block từ chunk chưa load; mỗi chunk chỉ ghi đoạn giao với bounding boxes của cây. Đ deterministic từ seed; xử lý giao cành bằng ưu tiên cố định, cache cell/branch graph có giới hạn. Phân bố cây thưa, không build đồng thời cả cây bằng /fill. Có lệnh locate và lệnh diagnostic trả đúng vị trí/khối lượng dự kiến.
5. Render VFX riêng aura nhẹ, không spawn particle liên tục toàn bộ cây; LOD theo khoảng cách và shader/tint tùy chọn, Sodium vẫn là renderer mặc định.

## 5. Kiến trúc worldgen và hiệu năng cần ưu tiên

- Không nâng noise range lên 4064 trước khi kiểm chứng. Thử `CelestialRegion` seed placement và altitude-aware biome resolver riêng. Tận dụng dimension có section trên cao, phát sinh các section solid đúng chunk khi có island/tree intersection, thay vì duyệt 256×4064 block mỗi chunk. Điều tra hook *sau* terrain ground và feature generation nhưng trước lighting/heightmap hoàn tất để không làm vanilla structures/vegetation chuyển lên đảo; chọn dựa trên native 26.3 source, không giả định API Forge1.20.1.
- Tách ground height query (existing `PlanetTerrainDensity`) và surface trên trời thực. Kiểm sông/biển/whirlpool/hydrology/vanilla structures với ảnh layer; nếu trên cùng heightmap làm hỏng cơ chế đất, fix từng dependency hoặc dùng dimension tầng riêng đóng vai trò fallback. Giữ preset chuẩn về nguyên trạng.
- Vertical biome registration cần thêm tier-aware sampling, lookup custom locate biome/structures có cả Y. Đảm bảo Nether/End không bị áp tầng. Gate landing kiểm block thực, tránh suffocation, rơi, lava, void; không load hàng loạt chunk.
- Kết xuất và ánh sáng: hạn chế entity particle, không sử dụng texture toàn màn hình đục. Các tầng phân biệt nhờ địa hình, vật liệu, skyline, mây, cây, âm thanh riêng. Cổng có opening/traverse/close đồng bộ server/client.
- Migration: world thử mới trước; không đổi kích thước một save đang chơi trực tiếp. Ủy quyền phát hành chỉ sau native QA.
- Benchmark máy cấu hình thấp: so preset height-lab hiện tại và prototype 1 tầng, sau đó 3/9 tầng. Đo thời gian tạo chunk median/P95, TPS/MSPT, heap, FPS vùng sky và ground cùng Sodium + optional LowSpec0.4.0; so độ cao, lighting, fluid, biome actual, chunk boundary, random load order, save/reload, safe gates. Ngưỡng ban đầu P95 chunk time không tăng quá 30% ở cột không có đảo; giảm số segment/section hoạt động và tán cây nếu vượt.

## 6. Trình tự thiết kế/triển khai

A. Kiến trúc height-aware, xây thử Azure Heaven duy nhất với một quần đảo và cổng, giữ nguyên ground. Chạy kiểm cả hai preset và nhiều seed.
B. Chốt 9 dải và thêm từng kiểu địa hình, mỗi tầng tối thiểu 2–3 biome có đặc trưng thật. Sinh cổng ở khoảng cách hợp lý, kiểm locate 3D.
C. Sinh World Tree thân + ba rễ trước ở một vùng test Yggdrasil, sau đó cành/tán/giếng và lối vào. So ảnh từ dưới đất, trên cao, bên trong với camera nhiều khoảng cách.
D. Bổ sung chi tiết công trình, âm thanh, thực thể vùng, progression/portals sau khi thiết kế được duyệt silhouette/địa hình. Không làm boss mới trước khi nền địa hình ổn.
