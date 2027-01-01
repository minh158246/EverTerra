# Niflheim Root Abyss · biên bản alpha3

## Cấu hình

- [JAR alpha3](build/alpha3/everterra-root-abyss-0.1.0-alpha3+mc26.3.jar) nặng 292.412 byte. SHA-256 `363b0148b8699a4b9193c6f4697494958c0849c8b16bee2387a6e05ef1b2f7cd`.
- Minecraft 26.3, Java 25, Fabric Loader 0.20.1, Fabric API 0.166.0+26.3, bộ sáu JAR G nguyên bản. Client OpenGL 1280 × 720, giới hạn 4 CPU, 4 GiB heap, tầm nhìn 3, mô phỏng 5, giới hạn 40 FPS. Server riêng 3.400 MiB, tầm nhìn và mô phỏng 2. Toàn bộ bài thử chạy trong thư mục riêng.
- Điểm đặt tương đối so với tim Nether Root là X +112, Y −153, Z +80. Móc vào C9Terrain trong lúc điền chunk mới, trước khi tính chiều cao và chiếu sáng. Bài thử không bật LowSpec Chunks. Trận đánh sử dụng các block đánh dấu sẵn. Không có lệnh quét xóa khu vực hoặc tái sinh chunk cũ.

## Kết quả trên client seed 42

- [Log Minecraft](../build/root-abyss/alpha3/client-survival/stdout.txt). Vào vực và gọi boss bằng lệnh người chơi. Mở đầu chạy tự do, không khóa góc nhìn. [Đầu rồng](../build/root-abyss/alpha3/client-survival/rootbound.png) · [Thân cuộn và bốn neo](../build/root-abyss/alpha3/client-survival/coil.png).
- Survival đoạn ngắn có kiểm soát. Bài thử đặt quyền tới tầng 0, cho người chơi kháng lửa để cô lập sát thương. Đứng ở giếng ngắt Blood of the Dead, sau đó mất máu bởi cú đập. Kiểm tra tự động chuyển lại Creative để đi tiếp toàn trận.
- Tác nhân kiểm thử gọi đường nhận đòn trên các bộ phận với nguồn sát thương là người chơi. Kiểm chứng chuyển pha 2 và 3, sàn hở và đóng sau Root Collapse, ngắt The Last Root bằng hai nút, boss biến mất, bốn sẹo, không còn vùng nhận đòn phụ và trở về Nether Root. Có ép chọn một số kỹ năng và góc máy để đo lặp lại. Phần này không đo khả năng ngắm bắn của người chơi thật. [Pha 2](../build/root-abyss/alpha3/client-survival/phase-2.png) · [Pha 3](../build/root-abyss/alpha3/client-survival/phase-3.png) · [Bổ nhào](../build/root-abyss/alpha3/client-survival/descent.png) · [Chiêu cuối](../build/root-abyss/alpha3/client-survival/last-root.png) · [Kết trận](../build/root-abyss/alpha3/client-survival/death.png).
- Thoát bình thường, mã 0. Sau khi đóng game, kiểm tra tệp c9_world.dat thấy nidhoggDefeatedV1 = 1. Vùng lưu thực thể có nidhogg_fang, nidhogg_scale, rootheart_shard và corpse_wing_fragment. Không còn ID nidhogg, nidhogg_plate hoặc nidhogg_joint. Lõi hiếm có xác suất 1/20 theo mã, không rơi trong lượt này.
- Cảnh báo máy chủ tích hợp chạy chậm cao nhất ghi nhận 27,456 giây gần lúc vào khu vực. Còn hai đợt 2,918 và 2,450 giây. Chưa cô lập nguyên nhân và chưa đo đối chứng FPS. Đây là độ trễ tích lũy của tick máy chủ, không suy ra thời gian sinh một chunk.

## Máy chủ và tài nguyên

- Thử nghiệm ban đầu ở seed 42 phát hiện bài kiểm tra đọc boss trước khi dữ liệu thực thể sẵn sàng. Đã xác nhận boss trong tệp vùng, sửa việc chờ tải ở bài thử và lệnh đánh thức. [Lần chạy lại](../build/root-abyss/probe3/server42/qa-abyss/reload.log) khôi phục nghi lễ trong bản kiểm tra trước alpha3.
- Trên JAR alpha3, seed −91234567 có tâm X 16840, Y −1689, Z −2584. [Tạo world](../build/root-abyss/alpha3/server-91234567/qa-abyss/create.log) và [mở lại](../build/root-abyss/alpha3/server-91234567/qa-abyss/reload.log). Mỗi lượt kiểm 10.125 khoảng nối của mô hình, kiểm giếng, neo, và lấy mẫu 13 vùng sát thương trên sàn. Mỗi kiểu đánh được kiểm có vị trí trúng và vị trí ngoài tầm tại thời điểm lấy mẫu. Đối chiếu này chưa xét thời gian chạy bộ thực tế giữa các điểm. Khi mở lại, máy chủ khôi phục boss có 812 máu, đang thi triển Blood of the Dead và đủ ba nút nghi lễ.
- Mô hình gồm 29 xương, 513 khối tạo hình. Kiểm tra tệp JAR, cây xương, 34 clip và giải mã 13 tệp âm thanh OGG. Các hiệu ứng âm thanh tổng hợp mới, chưa đánh giá phối âm bằng tai. Không đóng gói lớp kiểm thử vào JAR.

## Giới hạn thực tế

- Chưa thử toàn trận Survival từ đầu tới cuối, cung và cận chiến bằng tay, nhiều người, Sodium hoặc các phiên bản C9 khác. Chưa kiểm chứng phục hồi sau sự cố mất điện hoặc lệnh cưỡng bức xóa boss. Không dùng cho save đang chơi.
- Khi lên cao, cánh có thể xuyên rễ hoặc che đầu ở vài góc. Đuôi, chân, gốc cánh và va chạm vẫn là xấp xỉ. Boss di chuyển theo quỹ đạo quanh rễ. Khi không có người trong vực trận tạm dừng. Chưa có cảnh quan sát và gặm rễ thường trực trước khi gọi boss.
- Nước Hvergelmir và linh hồn là hiệu ứng 3D theo vùng sát thương. Chưa có mô phỏng chất lỏng, rắn và sóc có AI riêng, hoặc đủ 14 loại hạt độc lập. Chuyển pha, sụp sàn, hút, mục, hồi máu, choáng và giếng sáng có logic thật. Các cảnh mở đầu và kết thúc còn rút gọn, chưa có biến dạng toàn chiều không gian, bóng rồng bay xa, âm thanh nghẹt toàn cảnh và hồi phục rễ dần theo thời gian.
- Nối vào tầng 0 của C9. Không tạo cổng sang chiều Nether vanilla. Chưa có chuỗi nhiệm vụ, công thức sử dụng chiến lợi phẩm hoặc bộ giáp cuối game. Mỗi world mới có một trận. Chưa có giao diện tái đấu.

## Chạy lại

Chạy từ thư mục gốc EverTerra. Bài thử dùng các thư mục mới, bộ JAR G đã xác minh và cấu hình khởi chạy có sẵn. Thay nhãn build, tên lượt client hoặc seed bằng nhãn chưa dùng trước khi chạy lại. Trình tạo tài nguyên dùng FFmpeg.

```powershell
python root-abyss/build_abyss.py alpha3
python root-abyss/verify_assets.py alpha3
& .\root-abyss\client.ps1 -Tag alpha3 -Trial survival
python root-abyss/verify_victory.py alpha3 survival
python root-abyss/audit.py alpha3 -91234567
```
