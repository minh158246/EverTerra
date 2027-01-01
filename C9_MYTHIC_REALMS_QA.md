# C9 Mythic Realms dev1 — kiểm thử
Minecraft 26.3, Fabric Loader 0.20.1, Java 25, OpenGL, Intel Iris Xe (driver 32.0.101.7095), seed 42.
C9 JAR SHA-256: `220b209ad8c3fee682917df140fe244671b848d7962c459edea66e00a47de228`. 
Nền SaveFix1, năm module đồng hành cùng bản, Root Abyss alpha3 byte-identical.
- Native Vanilla: 5/5 vị trí boss, marker mini-boss, altar Chronos/Chaos và 3 đồng hồ; 25/25 điểm khám phá có rương native và loot table thực, tất cả sinh vật phẩm sau mở rương.
- Lượt quét tất cả 25 điểm trong một lần giữ quá nhiều chunk đã sinh trong heap 4 GB: thiếu RAM sau khi đủ kết quả. Không coi là PASS end-to-end. Test dịch chuyển được tách riêng.
- Native Vanilla travel1: Survival chọn Primordial Void bằng Heart Crown, tải đích, vào đảo Chaos Y=14161, dùng Heart trở về Crown, lưu và thoát bình thường: PASS.
- Native Vanilla rites3: auto-awaken thực tế Zeus, Poseidon, Hades, chiến thắng và nhận đủ ba trophy; giải 3 đồng hồ, gọi Chronos, chiến thắng và nhận trophy thứ tư; vào Chaos từ Crown, tiêu thụ bốn trophy tại bốn bệ, gọi Chaos thật, chiến thắng và trở về Crown. Lưu/thoát sạch. Dùng sát thương kiểm thử lớn để xác minh đường dẫn encounter, không phải đánh giá cân bằng combat. PASS.
- Lượt Sodium1 đóng đột ngột lúc tải world, sau phát hành, lượt sodiumtravel2 với 4 GB heap, Sodium 0.9.3-beta.5 và cùng JAR đã PASS Survival Crown → Chaos → Crown, lưu và thoát sạch. Không phải kiểm thử toàn bộ combat trên Sodium.
- Luồng world cũ có cờ bố trí không bật; mã không tự di dời chunk cũ. Chưa chạy test migration mới; luôn sao lưu và tạo world mới để chơi bố trí mới.

## Tọa độ thử boss
- hades -14948, 1537, 8712
- zeus -14948, 9217, 8712
- poseidon -15436, 9217, 8712
- chronos -15192, 9217, 8468
- chaos -12592, 14161, 8712

## 25 rương (tên, tầng, tọa độ, loot table, số vật phẩm)
- pantheon L6 -13068, 9223, 7612 everterra_next:chests/olympus_pantheon 16
- athena L6 -13340, 9214, 10275 everterra_next:chests/olympus_athena 7
- poseidon_oracle L6 -15943, 9203, 10769 everterra_next:chests/olympus_poseidon 6
- apollo L6 -17435, 9218, 8385 everterra_next:chests/olympus_apollo 8
- hera L6 -15502, 9225, 6329 everterra_next:chests/olympus_hera 7
- penglai_palace L5 -17704, 7688, 8519 everterra_next:chests/penglai_palace 7
- fangzhang_skywatch L5 -16647, 7694, 6991 everterra_next:chests/fangzhang_skywatch 6
- yingzhou_moon_pavilion L5 -14707, 7689, 6398 everterra_next:chests/yingzhou_moon_pavilion 3
- penglai_waygate L5 -13466, 7691, 7545 everterra_next:chests/penglai_waygate 4
- penglai_watchtower L5 -12970, 7709, 9295 everterra_next:chests/penglai_watchtower 4
- penglai_way_shrine L5 -13641, 7699, 10436 everterra_next:chests/penglai_way_shrine 3
- penglai_hermitage L5 -15487, 7695, 11222 everterra_next:chests/penglai_hermitage 3
- penglai_sunken_reliquary L5 -17203, 7671, 10266 everterra_next:chests/penglai_sunken_reliquary 5
- elysium_hero_temple L1 -17183, 1526, 7746 everterra_next:chests/elysium_hero_temple 2
- elysium_wind_colonnade L1 -15626, 1549, 6388 everterra_next:chests/elysium_wind_colonnade 2
- elysium_memorial L1 -13250, 1547, 7450 everterra_next:chests/elysium_memorial 4
- tartarus_bronze_gate L1 -12913, 1540, 9680 everterra_next:chests/tartarus_bronze_gate 3
- tartarus_titan_vault L1 -14662, 1538, 10944 everterra_next:chests/tartarus_titan_vault 3
- tartarus_ash_obelisk L1 -16845, 1537, 10357 everterra_next:chests/tartarus_ash_obelisk 4
- avalon_stone_circle L2 -15700, 3078, 6398 everterra_next:chests/avalon_stone_circle 3
- avalon_chapel L2 -12686, 3069, 8113 everterra_next:chests/avalon_chapel 4
- avalon_tor_keep L2 -14780, 3068, 11028 everterra_next:chests/avalon_tor_keep 3
- yggdrasil_urd_shrine L9 -14868, 13839, 10859 everterra_next:chests/yggdrasil_urd_shrine 3
- yggdrasil_mimir_well L2 -17410, 3079, 9032 everterra_next:chests/yggdrasil_mimir_well 4
- yggdrasil_hvergelmir_hall L0 -17731, -1525, 8494 everterra_next:chests/yggdrasil_hvergelmir_hall 2
