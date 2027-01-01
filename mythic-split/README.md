# EverTerra Mythic Split — dev4

Bộ mod độc lập cho **Minecraft Java 26.3, Java 25, Fabric Loader 0.20.1+, Fabric API 0.166.0+26.3**. Chọn một trong ba gói FULL-INSTALL:

- **Bosses**: 6 boss, model, animation runtime, skill, hiệu ứng, SFX, nguyên liệu, vũ khí, giáp, phụ kiện, loot và sáu đấu trường gốc. Không cần EverTerra hay Structures.
- **Structures**: 25 kiểu công trình khám phá, bao gồm 5 đền Olympus (không có sân đánh boss), 3 cung quán Bồng Lai, 12 di tích Frontier và 5 công trình nhỏ Bồng Lai. Không có code chiến đấu boss và không cần Bosses.
- **Mythic Split**: cả hai. Chúng có hai dimension tách biệt; công trình dùng loot thần thoại gốc khi Bosses có mặt, loot vanilla tương ứng khi chỉ dùng Structures.

Giải nén ZIP, chép tất cả JAR trong mods/ vào instance Fabric mới. Không bỏ cả ZIP vào mods. Không cài thêm bộ Core/World/Mythology/C9/Height Engine cũ, Root Abyss addon C9 hoặc bản Bosses/Structures khác vào cùng instance. **Tạo world Minecraft thường mới.** Không mở save EverTerra đang chơi bằng các registry của bản tách. Không cần GeckoLib, Height Engine, shader hay LowSpec.

## Bosses

Đứng trên nền chắc ở Overworld. Các lệnh dịch chuyển đều đưa người chơi đến lối vào sân riêng, không sinh đấu trường đè lên Overworld:

- /bosses zeus
- /bosses poseidon
- /bosses hades
- /bosses chronos
- /bosses chaos
- /bosses nidhogg
- /bosses leave

Zeus, Poseidon và Hades tự xuất hiện khi người chơi bước vào sân thích hợp. Chronos dùng ba đồng hồ với đáp án phụ thuộc seed; đọc câu đố của altar và chỉnh từng đồng hồ. Chaos yêu cầu chiến thắng và bốn chiến lợi phẩm của Zeus, Poseidon, Hades, Chronos; mang đến các bệ lễ trong sanctum. Níðhöggr: /nidhogg awaken, /nidhogg skip để bỏ intro, /bosses leave hoặc /nidhogg leave để về. Níðhöggr giữ ba phase, 960 HP, chiến thắng một lần mỗi world. Chronos, Chaos, Zeus, Poseidon và Hades giữ các giá trị và logic đánh gốc.

Có hòm tiếp tế nhỏ ngoài sân Zeus/Poseidon (không sửa phần sân chiến đấu) chứa các loot table gốc của đền đã tách, cùng ba altar trao đổi ngọc Bồng Lai ở ngoài sân Poseidon. Ore liên quan vẫn sinh trong các biome vanilla thích hợp; không cần mod công trình để luyện trang bị. Các hòm dùng cơ chế loot seed một lần của Minecraft.

## Structures

Dùng /structures list xem tên, /structures <tên> vào lối tiếp cận, /structures leave quay lại. Các khu nằm trong dimension terrain noise vanilla riêng, có vị trí phụ thuộc seed, cách nhau xa. Có 25 loại trong danh mục cố định, không phải worldgen vô hạn hay toàn bộ Cửu Thiên. Mỗi kiểu có một địa điểm trong danh mục. Đền Zeus/Poseidon/Hades thật dùng để đấu boss, Chronos, Chaos, Níðhöggr nằm trong Bosses; ở đây không có altar triệu hồi boss. Tượng kiến trúc dùng ID riêng để hai mod hoạt động chung. Khu sunken reliquary là hồ bậc nước nông giữ hình học di tích cũ; không phải mô phỏng lại đảo/địa hình Bồng Lai.

## Phạm vi và lưu ý

Bosses giữ nguyên toàn bộ 4.695 asset gốc của Mythology và 48 asset Root Abyss; các thay đổi là phần ghép runtime, đăng ký, dimension, loot tùy chọn, nguồn tiếp tế và lưu chiến thắng. Vì giữ chất lượng tài nguyên, Bosses vẫn khoảng 109 MB. Structures khoảng 5 MB và không chứa texture boss, SFX boss hay logic combat. Bản EverTerra C9/Mythology cũ nguyên vẹn, đây không phải một JAR thay thế riêng lẻ cho Mythology của save C9.

Xem QA.md để biết phạm vi kiểm thử và các giới hạn. Đây là preview, chưa phải bản cân bằng hoàn chỉnh.

## Tái tạo bản build

Dùng sáu module G đã kiểm tra của [P144.25 Living Streets gốc](https://github.com/minh158246/EverTerra/releases/tag/v1.0.0-c9-preview.144.25) (không SaveFix1) ở build/c9-verified-p25-g/modules với SHA256.txt tương ứng gồm đúng sáu JAR EverTerra; không đưa Fabric API vào thư mục modules. Kiểm tra SHA theo BUILD_INPUTS.txt. Cần môi trường Fabric 26.3 đã thiết lập launch config hoặc MC26_CLASSPATH phù hợp. Tạo Root Abyss alpha3 bằng root-abyss/build_abyss.py alpha3; assembler yêu cầu checksum JAR đúng như BUILD_INPUTS.txt. Chạy:

- python mythic-split/assemble.py dev4
- python mythic-split/structures.py dev4
- powershell -File mythic-split/client.ps1 -Tag dev4 -Trial explore2 (và both1, solo2, dragon1 lần lượt)
- python mythic-split/release.py dev4

Không chạy lại cùng một output tag đã tồn tại; chọn tag mới khi sửa. Native QA dùng instance cô lập, không chỉnh save đang chơi.
