> **C9 dev4 Unified đã tích hợp module này.** Khi chơi mod nền, dùng [FULL-INSTALL](https://github.com/minh158246/EverTerra/releases/download/v1.0.0-c9-preview.144.25-mythic-realms.dev4-riverstitch.alpha3/EverTerra-C9-P144.25-MythicRealms-dev4-RiverStitch-alpha3-FULL-INSTALL.zip) và [cẩm nang hiện tại](../C9_MYTHIC_REALMS_VI.md); không cài add-on rời. Phần bên dưới mô tả bản prototype lịch sử.

# Níðhöggr • Niflheim Root Abyss

Bản chơi thử dành cho **EverTerra Nine Heavens P144.25 G** trên Minecraft Java 26.3. Níðhöggr đang ăn mòn rễ giữ thế giới từ bên dưới. Chaos vẫn thuộc tuyến riêng phía trên. Add-on không thay đổi trận Chaos.

## Cài thử riêng

1. Dùng instance thử, Java 25, Fabric Loader 0.20.1, Fabric API 0.166.0+26.3 và đủ [sáu JAR C9 P144.25 G](../build/c9-verified-p25-g/modules/).
2. Thêm [JAR Niflheim Root Abyss](build/alpha3/everterra-root-abyss-0.1.0-alpha3+mc26.3.jar) vào thư mục `mods`. Chỉ dùng một phiên bản add-on. Không cần cài GeckoLib hoặc thêm data pack cho boss. Client và máy chủ phải có cùng bộ mod.
3. **Tạo world mới** với preset Nine Heavens. Chọn seed `42` và bật lệnh nếu muốn tới thẳng đấu trường. Không dùng save đang chơi. Mod đăng ký block, item, thực thể và thêm cấu trúc khi sinh chunk mới. Giữ đủ các JAR nếu mở lại world thử.
4. Chạy `/nidhogg enter` trong Creative có quyền quản trị. Đợi thấy đủ bốn neo rễ. Chạy `/nidhogg awaken`. Màn mở đầu dài khoảng 10 giây, có thể bỏ qua bằng `/nidhogg skip`.
5. Dùng `/nidhogg leave` trong vực để trở về điểm trung chuyển tầng Nether Root. Dùng `/nidhogg locate` để xem tọa độ lối vào. Tọa độ phụ thuộc vào vị trí Yggdrasil của world.
6. Nếu đi Survival theo tiến trình C9, mở khóa tầng 0 và đi tới Nether Root bằng trục cây trước. Đứng cạnh tim cây ở tầng 0 rồi dùng `/nidhogg enter`. Khi cần vào lại, đi từ cùng điểm. Cơ chế bảo vệ tầng của C9 vẫn áp dụng. Chuẩn bị cung, vũ khí cận chiến, thức ăn và bảo vệ khỏi lửa.

Với seed 42 trong world thử, tâm sàn là X −15080, Y −1689, Z 8792. Lối vào nằm trên giếng phía nam, cách tâm 22 block. Ưu tiên dùng lệnh để kiểm tra mặt sàn trước khi dịch chuyển.

## Cách đánh

- **100–70% · The Rootbound Hunger** — Rồng cuộn quanh rễ giữa vực. Đánh đầu, né cú quét đuôi và lùi khỏi dấu đỏ khi rồng phá neo. Ba neo đầu vỡ lần lượt ở 90%, 80% và 70%. Sàn dưới neo biến thành vùng mục. Khi rồng há miệng, có 1,8 giây tránh luồng hơi. Cổ họng là điểm yếu.
- **70–35% · The Broken Root** — Né các hố sắp mở theo thứ tự. Khi rồng hút sinh lực, đánh tan cả ba nút sáng hoặc ở trong giếng sáng Urd liên tục để cắt nghi lễ. Canh lúc rồng choáng để đánh tim. Bám khoảng trống giữa những dải xoáy khi rồng xòe cánh. Khớp cánh nhận thêm sát thương. Dấu Ratatoskr giảm hiệu quả hồi máu và tăng sát thương mục. Trở lại vùng sáng để giải dấu.
- **35–0% · Ragnarök** — Neo cuối vỡ, rồng bay lên rồi bổ xuống. Dạt ra khỏi tâm va chạm và nhảy qua những đợt sóng. Ở 10% máu, phá ít nhất hai trong ba nút đỏ trước khi hết 7,8 giây để ngắt The Last Root. Nếu không kịp, lùi vào một trong bốn giếng Urd. Sau trận, lấy vật phẩm ở giếng phía nam.

Boss tối đa 960 máu. Trạng thái chết và sẹo trên bốn chân rễ được giữ trong world. Mỗi world chỉ thắng một lần. Đừng dùng lệnh xóa thực thể để kết thúc trận. Lệnh đó bỏ qua xử lý chiến thắng và khôi phục đấu trường.

## Tài nguyên và cách kiểm tra

- [Mô hình](build/alpha3/nidhogg-model/nidhogg.geo.json), [chuyển động](build/alpha3/nidhogg-model/nidhogg.animation.json) và [texture](build/alpha3/nidhogg-model/nidhogg.png) dùng cho việc xem và chỉnh sửa ngoài game. Trong game, renderer của add-on đọc hình học từ tệp geo và tính chuyển động theo vị trí thân, đầu, khớp và mục tiêu đồng bộ với máy chủ. Các clip xuất riêng chưa được thử qua runtime GeckoLib.
- [Báo cáo thử nghiệm và phần còn thiếu](QA.md). Bản alpha chưa cân bằng cho một lượt Survival hoàn chỉnh.
