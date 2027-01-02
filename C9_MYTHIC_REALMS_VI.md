# C9 Mythic Realms dev4 Unified — Cẩm nang boss và kiến trúc
[Tải FULL-INSTALL (8 JAR)](https://github.com/minh158246/EverTerra/releases/download/v1.0.0-c9-preview.144.25-mythic-realms.dev4-riverstitch.alpha3/EverTerra-C9-P144.25-MythicRealms-dev4-RiverStitch-alpha3-FULL-INSTALL.zip) · [Release](https://github.com/minh158246/EverTerra/releases/tag/v1.0.0-c9-preview.144.25-mythic-realms.dev4-riverstitch.alpha3) · [Cẩm nang tổng](EVERTERRA_GUIDE_VI.md) · [Công thức](EVERTERRA_RECIPES_VI.md) · [Loot](EVERTERRA_LOOT_VI.md)

## Bố trí theo world Nine Heavens mới
| Cõi | Tâm Y | Boss / công trình |
|---|---:|---|
| Nether Root | -1536 | Nidhogg, Niflheim Root Abyss, Hvergelmir Hall |
| Underworld 1 | 1536 | Hades; ba Elysium, ba Tartarus |
| Midgard 2 | 3072 | Fenrir trên đảo Lyngvi; ba Avalon, Mimir Well |
| Taixu 3 | 4608 | Chúc Long tại Chung Sơn / Bell Mountain |
| Kunlun 4 | 6144 | Chưa có boss thần thoại riêng mới trong dev4 |
| Penglai 5 | 7680 | Ba thánh địa Bồng Lai, Phương Trượng, Doanh Châu và năm công trình phụ |
| Olympus 6 | 9216 | Zeus, Poseidon cùng cõi; Chronos ở citadel riêng; Pantheon, Athena, Poseidon Oracle, Apollo, Hera |
| Shanhai 7 | 10752 | Chưa có boss thần thoại riêng mới trong dev4 |
| Immortal Spirit Forest 8 | 12288 | Chưa có boss thần thoại riêng mới trong dev4 |
| Crown 9 | 13824 | Urd Shrine |
| Primordial Void | 14160 | Chaos: đấu trường riêng phía trên Crown, không phải tầng 10 |

Tọa độ X/Z phụ thuộc seed. Midgard nằm trong Overworld Nine Heavens, không phải dimension riêng. 25 công trình gốc của Mythic Realms dev1 vẫn giữ. Vào Primordial Void từ Heart ở Crown đã mở; Shift + chuột phải chọn đích, chuột phải để đi. Chuột phải Heart tại đích để trở lại.

## Boss và cách gặp
- **Nidhogg:** mở Nether Root, đứng cạnh Heart tầng 0, `/nidhogg enter`; đợi đủ bốn neo rễ, `/nidhogg awaken`. `/nidhogg skip` bỏ intro, `/nidhogg leave` về tầng 0. `/nidhogg locate` hiện tọa độ. Ba pha và bộ VFX alpha9 được giữ nguyên trong Root Abyss alpha41. Không triệu hồi trực tiếp bằng /summon.
- **Fenrir:** tạo Fetter Compass (Compass + Bone + Iron Ingot), đứng tại Heart Midgard đã mở, chuột phải hoặc `/fenrir enter`. Lyngvi cách Heart 1840 block về đông. Tại sáu bia lễ vật: Feather, String, Iron Ingot, Leather, Prismarine Shard, Gold Ingot (mỗi loại 1 mặc định). Nhấp tảng khắc ở tâm sau khi đủ bia. Ba pha ngưỡng 70% và 30%; không còn skill gọi sói/đầu sói. `/fenrir locate`, `/fenrir leave`.
- **Chúc Long:** mở Taixu, đứng cạnh Heart tầng 3, `/zhulong enter`. Chung Sơn cách Heart 1824 block về nam; `/zhulong locate` hiện tâm. Chuột phải vào chuông giữa sàn (hoặc `/zhulong awaken` trong phạm vi 7 block). 1200 HP mặc định, ba pha ngưỡng 65% và 30%. 81 đoạn sống × 1.59 block, bốn chân; tông đỏ huyết/vàng ngày, đỏ tím đêm, không đổi trời Taixu. `/zhulong leave` trở về Heart. Vật phẩm riêng chưa được làm.
- Zeus, Poseidon, Hades: ba mini-boss 1 pha, 5 chiêu mỗi boss. Chronos: xoay ba đồng hồ theo gợi ý. Chaos: bốn trophy từ Zeus, Poseidon, Hades, Chronos.
- Lệnh quản trị cũ: `/c9 boss zeus|poseidon|hades|chronos|chaos|nidhogg` chọn một tên; `/c9 locate monument <id>`, `/c9 mythicvisit <id>`, `/c9 chaos enter`, `/c9 chaos leave`. Dùng lệnh riêng Fenrir/Zhulong ở trên.

## Chúc Long — 12 chiêu
| Pha | Chiêu |
|---|---|
| 1 | Daybreak Gaze, Nightfall Nine Darknesses, Scarlet Serpent Sweep, Torch Breath |
| 2 | Winter Breath, Summer Breath, Heaven Splitting Wind, Red Rain Northern Wilderness |
| 3 | Eclipse Judgment, Torch of Nine Darknesses, Primordial Daybreak, Eternal Night Collapse |
Đọc cảnh báo trước khi ra đòn: tránh đường quét thân, né vùng sáng/tối, trú sau cột khi gió, rời hồ đỏ và vùng băng. Có thể tấn công các vùng va chạm thân/đuôi thật. `config/zhulong.properties`: health=1200, damage=1, effectTicks=90, shake=0.45, quality=1, debug=false; quality 0/1/2. Debug skill chỉ dành QA/admin, không phải Survival bình thường.

## Trang bị Legendary mới
| Item / ID | Nội tại, kỹ năng |
|---|---|
| Vanargandr (`fenrir:vanargandr`) | Predator's Brand: tối đa 3 dấu trên một mob, hết sau 7s. Chuột phải Fetterbreaker lao/chém tiêu dấu, damage cơ bản 15+4 mỗi dấu, hồi 6s. |
| Fenrir's Mantle (`fenrir:mantle`) | Giáp ngực lông thú; chống đóng băng, Resistance I khi dưới 35% máu. |
| Rootgnawer (`everterra_abyss:rootgnawer`) | Dread Rot: 3 dấu cận chiến giảm giáp 3 trong 5s. Cầm hai vuốt, chuột phải Gnarled Hunger, 3 cụm rễ, damage 12–15 trước giáp, Slowness IV 36 tick, hút 18% máu đã gây mất (cap 4 HP), hồi 7s. |
| Corpsewing (`everterra_abyss:corpsewing`) | Chest hoặc Back với Trinkets tương thích. Left Alt cất cánh khi đứng đất / Abyssal Surge khi bay; chuột điều hướng, Sprint tách biệt khỏi boost. Boost 45 tick, hồi 70 tick; tốn độ bền và thức ăn. Gravefall: Sprint+Shift khi bay tự do hoặc Shift lúc lướt, hồi 15s. Đáp đất như bình thường. |

Bộ giáp Mythic Athena (Owlcrest Helm), Ares (Warborn Plate), Hephaestus (Divine Forged Greaves), Hermes (Talaria) dùng mesh mới; cơ chế và công thức gốc không đổi. Xem [cẩm nang tổng](EVERTERRA_GUIDE_VI.md).

## Tương thích
Cài đủ 8 JAR từ FULL-INSTALL, không cài child Fenrir, Root Abyss, Zhulong riêng. GeckoLib 5.5.7 và Fabric API 0.166.0+26.3 đã có trong ZIP. Better Combat, Trinkets, Sodium, LowSpec tùy chọn, chưa kiểm thử lại mọi tổ hợp ở dev4. Tạo world mới để sinh đúng đảo/đền; không xóa hoặc ép nâng save cũ. Test OpenGL tích hợp đã nhận 3 boss, 4 gear Legendary, 4 giáp và chạy 12 chiêu Chúc Long đủ pha, chết, dọn va chạm và trở về Taixu. Không khẳng định cân bằng Survival tự nhiên hoặc FPS. 
