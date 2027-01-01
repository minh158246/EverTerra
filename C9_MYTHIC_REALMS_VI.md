# C9 Mythic Realms dev1 - vị trí boss và kiến trúc

## Bố trí mới (world Nine Heavens mới)
| Cõi | Boss / công trình gốc |
|---|---|
| Nether Root (Y -1536) | Hvergelmir Hall; Níðhöggr giữ nguyên trong Niflheim Root Abyss |
| Layer 1 Underworld (Y 1536) | Hades; ba Elysium và ba Tartarus |
| Layer 2 Midgard (Y 3072) | ba Avalon và Mimir Well |
| Layer 5 Penglai (Y 7680) | ba thánh địa Bồng Lai, Phương Trượng, Doanh Châu và năm công trình phụ gốc |
| Layer 6 Olympus (Y 9216) | Zeus giữ nguyên; Poseidon về phía tây; đền Chronos riêng phía bắc; Pantheon, Athena, Poseidon Oracle, Apollo, Hera |
| Layer 9 Crown (Y 13824) | Urd Shrine |
| Primordial Void (Y 14160) | đấu trường Chaos nguyên bản trên đảo hư vô đường kính 300 block |

25 kiểu công trình gốc. Tọa độ X/Z theo seed và địa hình; tọa độ Y công trình có thể thay đổi nhỏ theo nền đất. Không đổi tỉ lệ 9 tầng, hình thể, kỹ năng, loot table gốc, cơ chế ba đồng hồ hoặc bốn lễ vật. Đấu trường Chaos chỉ dành cho người đã đến Crown; Shift + nhấp phải vào Heart để chọn Primordial Void, nhấp phải để đi. Nhấp phải Heart tại điểm đáp để trở về. Không tính là tầng 10. Cõi có bầu trời sao tím riêng, không dựng landmark Yggdrasil từ xa. Không cần chỉnh đối số JVM.

## Lệnh
- `/c9 boss zeus|poseidon|hades|chronos|chaos|nidhogg` (chọn một tên): tìm tọa độ.
- `/c9 locate monument <id>`: lệnh tìm công trình, gợi ý tên trong chat.
- `/c9 mythicvisit <id>`: camera Creative/Spectator có quyền quản trị.
- `/c9 chaos enter` / `/c9 chaos leave`: cách đi tương đương; Survival chỉ đi từ Crown đã mở.
- `/nidhogg enter`, `/nidhogg awaken`, `/nidhogg leave`: add-on Root Abyss nguyên bản.

## Tương thích
World cũ không tự di dời công trình: cờ bố trí chỉ ghi một lần lúc tạo world mới, không sửa chunk đã sinh hoặc xóa nhà của người chơi. Tạo world mới để thấy thay đổi. Không cài Bosses/Structures standalone dev4 cùng C9. Giữ bộ sáu mod C9 khớp, và Root Abyss nếu muốn đủ sáu boss.
