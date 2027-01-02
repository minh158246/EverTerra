> **C9 dev4 Unified đã tích hợp module này.** Khi chơi mod nền, dùng [FULL-INSTALL](https://github.com/minh158246/EverTerra/releases/download/v1.0.0-c9-preview.144.25-mythic-realms.dev4-riverstitch.alpha3/EverTerra-C9-P144.25-MythicRealms-dev4-RiverStitch-alpha3-FULL-INSTALL.zip) và [cẩm nang hiện tại](../C9_MYTHIC_REALMS_VI.md); không cài add-on rời. Phần bên dưới mô tả bản prototype lịch sử.

# Fenrir • Lyngvi, Midgard

Bản thử nghiệm cho Minecraft Java 26.3, JDK 25, Fabric Loader 0.20.1 và Fabric API 0.166.0+26.3. Chọn **một** bản trong `fenrir/build/alpha25/`. Cài cùng bản trên client và server. Cả hai dùng ID `fenrir`.

* **fenrir-c9-alpha25+mc26.3.jar** đặt đảo Lyngvi trong Midgard của Cửu Thiên. Dùng cùng bộ EverTerra C9 MythicRealms dev1 đầy đủ (8 JAR, gồm Fabric API và Root Abyss) trong instance riêng; thêm Fenrir là 9 JAR. Không trộn với Fenrir SOLO hoặc các bản C9 khác chỉ vì cùng số 144.25. Kết quả kiểm thử chính xác ở QA.md.
* **fenrir-solo-alpha25+mc26.3.jar** chứa riêng Fenrir và đảo trong dimension `fenrir:midgard`. Tạo world Minecraft thường. Có thể ghép thêm `everterra-bosses-dev4+mc26.3.jar` để có sáu boss cũ. Structures tùy chọn, không cần bộ EverTerra chính. Không trộn với C9.

**Tạo instance và world mới để thử.** Đảo được đặt khi sinh chunk mới. Không đưa bản thử vào save đang chơi. Chưa có di trú cho world cũ, khôi phục vật phẩm đã mất hoặc tái đấu sau chiến thắng. Chỉ có một lượt thắng cho cả world. Đừng để rơi chiến lợi phẩm xuống vực.

## Cách đến đảo và mở phong ấn

1. Ghép không theo hình một la bàn, một xương và một thỏi sắt thành Fetter Compass.
2. C9 cần mở tầng 2 và đứng gần Heart tại Midgard. Trong world mới cho phép lệnh, dùng `/c9 layer 2` rồi chờ đáp xuống. Đảo cách Heart 1.840 block về phía Đông. Với Solo, đứng trên mặt đất chắc, đầu thoáng tại Overworld.
3. Nhấp phải với la bàn hoặc gõ `/fenrir enter`. Dùng `/fenrir locate` để xem tâm. Lệnh `/fenrir leave` hoặc dùng lại la bàn sau hồi chiêu để về. C9 trả về Heart, Solo lưu vị trí vào theo từng người chơi.
4. Tìm sáu khối khắc ký hiệu nhỏ ở giữa từng cặp trụ có đèn. Nhấp tay không để xem yêu cầu, sau đó nhấp phải khi cầm lễ vật. Bia sáng là đã nhận. Có thể làm theo thứ tự bất kỳ.
5. Quay về tâm, nhấp phải khối khắc đỏ trên nền để đánh thức Fenrir. Nên mang giáp cuối game, khiên, đồ hồi máu và vũ khí mạnh. Nếu chết, quay lại bằng la bàn hoặc lệnh vào đảo.

| Lệch X, Z so với tâm | Lễ vật mặc định |
| --- | --- |
| 0, +66 gần lối vào | 1 lông gà |
| +57, +33 | 1 sợi chỉ |
| +57, −33 | 1 thỏi sắt |
| 0, −66 | 1 da thuộc |
| −57, −33 | 1 mảnh prismarine |
| −57, +33 | 1 thỏi vàng |

## Đọc đòn

Fenrir có 3.000 HP cơ bản. Khi thanh máu còn 70% và 30%, xích lần lượt gãy, bộ chiêu và cách nối đòn thay đổi. Mỗi người chơi ở gần khi triệu hồi tăng 38% máu từ người thứ hai. Tránh bị đánh liên tiếp vì Predation cộng tối đa 5 lần, mất sau 12 giây né liên tục.

* Pha 1 có Godbreaker Fang, Rending Claws, Calamity Pounce, Gleipnir’s Wrath, Howl of Fimbulwinter và Vanargandr’s Hunt. Quan sát vai và mõm, né ngang sau khi nó chốt hướng. Nhảy qua đợt chấn động sát đất. Có thể đỡ tiếng hú bằng khiên.
* Pha 2: River of Van, Divine Flesh Rend, Earthshatter Rampage, Fetterstorm, Ravenous Trench. Né các đường xích đang quét và các rãnh móng đang tiến tới; đừng đứng trong dòng nước độc.
* Pha 3: Eclipse Hunger, Odin's Demise, Devour the Nine Realms, Ragnarok End of the Gods. Né các khe nứt theo hướng, tránh vùng tâm khi chín đường nứt hội tụ và nhảy tránh dư chấn mặt đất. Không có sói hay đầu sói triệu hồi.

## Vật phẩm sau chiến thắng

Sáu vật liệu đủ cho bốn công thức không theo hình, cần thêm nguyên liệu Minecraft.

| Trang bị | Nguyên liệu | Cách dùng |
| --- | --- | --- |
| Vanargandr | Divine Fang, God-Eater’s Claw, kiếm netherite | Nhấp phải để lao và chém các mob ở phía trước |
| Gleipnir | Gleipnir Remnant, chỉ, thỏi vàng | Nhấp phải để làm chậm mob gần và trong tầm nhìn |
| Heart of Ragnarök | Heart of Vanargandr, Rune of Ragnarök, bột blaze | Cầm tay phụ khi vừa tấn công và vừa chịu đòn từ mob để nhận Strength II |
| Fenrir’s Mantle | Primordial Wolf Hide, áo netherite | Mặc ở ngực để chống đóng băng và được Resistance khi dưới 35% máu |

## Cấu hình và phát triển

Sau lần chạy đầu chỉnh `config/fenrir.properties` rồi khởi động lại. Mặc định dùng `health=3000`, `perExtraPlayer=0.38`, `damage=1.0`, `maxFury=0.14`, `offerings=1`, `quality=medium`, `shake=0.55`, `debug=false`. Chọn low, medium hoặc high. Low giảm chi tiết mesh và hiệu ứng. Có thể đặt shake bằng 0. Số lễ vật cho mỗi bia từ 0 đến 8. Chọn trước khi mở phong ấn.

Khi bật debug trên server, quản trị viên có `/fenrir test awaken` gần tâm và `/fenrir test <tên_chiêu>` theo tên viết thường trong `java/Move.java`, ví dụ `/fenrir test calamity_pounce`. Có hiển thị trạng thái, tick, HP và tốc độ. Dùng F3+B của Minecraft để xem khối va chạm. Chỉ dùng lệnh thử ở save dùng một lần.

Từ thư mục gốc của dự án có cache phát triển 26.3, chạy `python -u fenrir/build_wolf.py alpha8` với tên mới chưa tồn tại. Dùng JDK 25, Python 3, FFmpeg, helper trong lowspec-chunks và sáu module G. Xem `fenrir/QA.md` để tái hiện thử nghiệm. Thư mục editable chứa nguồn Blockbench, geometry, animation và texture. Âm thanh OGG ở resources/assets/fenrir/sounds. Không cần GeckoLib khi chơi.
