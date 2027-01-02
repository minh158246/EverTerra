# EverTerra Next — Cẩm nang người chơi

> P144.25 Mythic Realms dev4 RiverStitch alpha3 / Minecraft 26.3. [Tải đủ 8 JAR](https://github.com/minh158246/EverTerra/releases/download/v1.0.0-c9-preview.144.25-mythic-realms.dev4-riverstitch.alpha3/EverTerra-C9-P144.25-MythicRealms-dev4-RiverStitch-alpha3-FULL-INSTALL.zip). Playtest: sao lưu, tạo world mới.

## 1. Cài đặt đúng phiên bản

EverTerra là bộ mod Minecraft Java 26.3 chạy trên Fabric, không phải mod Forge 1.20.1 hay mod Bedrock. Bộ đầy đủ gồm Core, World, Ocean & Weather, Mythology, Height Engine, C9, Fabric API và GeckoLib. Cài Fabric Loader 0.20.1, Java 25 (Temurin), Fabric API tương thích 26.3; tải các JAR đã đóng gói cùng release. Không cài hai phiên bản cùng module; không cài thêm monolith EverTerra cũ hoặc một Height Engine thứ hai. Các texture item/block đã nằm trong mod, không cần resource pack Art418 riêng.

- **Core:** nền tảng dữ liệu, địa lý, hệ thống chung. **World:** địa hình, quần xã, công trình, phân bố khoáng sản. **Ocean & Weather:** dòng biển, sóng, xoáy và thời tiết. **Mythology:** đền thần, boss, vật phẩm, combat, giáp và phụ kiện. **Height Engine:** mở dải Y thật. **C9:** Cửu Thiên, Yggdrasil, dải địa hình, khu dân cư, nhiệm vụ và khóa tầng.
- Trên Prism, tạo một instance 26.3 mới, cài Fabric, chọn đúng Java; chép cả 8 JAR trong FULL-INSTALL: sáu module, Fabric API và GeckoLib 5.5.7 vào thư mục mods. Kiểm tra bảng Mods không thấy trùng ID. Sau khi chạy game, chọn preset Nine Heavens (C9) khi tạo world. Đừng ép một save cũ sang chiều cao hoặc kiến trúc mới: tạo world thử riêng, sao lưu toàn bộ save. Không gỡ Height Engine giữa chừng trong save đã mở rộng Y.
- Sodium là renderer đã được thử bên cạnh vanilla OpenGL. Lithium và một số mod Prism đã có kiểm thử cô lập; không suy từ một bản test rằng mọi phiên bản mod khác, shader, Vulkan, C2ME hoặc Distant Horizons tương thích. Thêm từng mod một, thử world mới. LowSpec là tùy chọn, không bắt buộc.
- Với iGPU Iris Xe/16 GB RAM, bắt đầu render 6, simulation 4, FPS cap 60 hoặc 90 và không shader. Nếu đi vào vùng mới vẫn khựng, thử render 4. Render distance thấp không chữa được mọi vấn đề generation; tránh max FPS 260 vô ích trên máy yếu. Giữ dư RAM cho Windows và iGPU; không phân hết RAM cho Java. Cài bản đồ hoặc mod dungeon thêm có thể tăng tải. Phân biệt FPS (khung hình) với độ trễ server (khối chậm hiện, NPC đứng yên, block bị trễ).

## 2. Bản đồ và luật Cửu Thiên

Preset có dải Y từ −2032 đến 14399, tổng 16.432 block chiều cao và 1.027 section/chunk. Mỗi tầng thiên giới dày 384 block; các tầng 1–9 cách nhau 1.536 block từ tâm đến tâm, khoảng rỗng 1.152 block. Nether Root là vùng thứ 10 ở dưới Overworld, không phải thay thế dimension Nether vanilla. Tọa độ X/Z của cây và công trình thay đổi theo seed; không copy tọa độ ảnh showcase sang world khác. Bán kính lõi địa hình mặc định 736, Frontier mở rộng ngang cho tầng 1–9, giới hạn an toàn X/Z của Height Engine khoảng ±8 triệu. Không có nghĩa mọi vùng đều đã có đủ hang động/dungeon như Overworld vanilla. Trần/tầng trên được lọc theo tầng trong renderer đã kiểm thử; không cam kết với LOD bên thứ ba.

| ID | Vùng | Y tâm | Trọng lực cấu hình | Môi trường, công trình và nguồn lợi |
|---|---|---:|---:|---|
| 0 | Nether Root | −1536 | 1.00 | Tro, basalt/blackstone, lò rèn; quartz, Nether gold, blaze powder; Emblem Hephaestus ở kho lớn. Có sát thương nhiệt trong vùng nguy hiểm. |
| 1 | Root Underworld | 1536 | 1.00 | Linh hồn, lăng mộ, Styx; gold/redstone, Stygian Seal, Divine Ichor hiếm; sân Hades. Soul sand có nguy cơ sát thương. |
| 2 | Mortal Midgard | 3072 | 1.00 | Grasslands, làng/chợ, nhà gỗ; coal/copper/iron, thức ăn, Demeter/Hestia Emblem; tầng mở đầu. |
| 3 | End Taixu | 4608 | 0.60 | Đảo End stone, portal ruins, rift và hai trăng; lapis/gold, echo shard/chorus, Pandora Emblem. Rơi chậm hơn. Không phải End dimension vanilla. |
| 4 | Kunlun Jotun | 6144 | 0.95 | Tuyết, tu viện, tháp canh, sét; Nephrite/Stormvein, Hermes Emblem; chuẩn bị chống lạnh/sét. |
| 5 | Penglai Alfheim | 7680 | 0.90 | Quần đảo, bến tàu, hải đăng, sương biển; Cloudjade, ba đảo phong ấn, Poseidon/Tide/Aphrodite relics; nước và xoáy có lực. |
| 6 | Olympus Heavenly Court | 9216 | 1.00 | Quartz/calcite, quảng trường và đền cột; Aether, gold/diamond, Zeus/Oath/Dawn seals, Athena/Hera/Apollo Emblems, Ichor; sân Zeus/Poseidon; citadel Chronos riêng. |
| 7 | Shanhai Beast Frontier | 10752 | 1.00 | Podzol/tuff, rừng thú, trại thợ săn và hóa thạch; iron/diamond/leather, Ares Emblem. Guardian khó hơn. |
| 8 | Immortal Spirit Forest | 12288 | 0.84 | Rừng hoa anh đào, vườn linh mộc và suối; emerald/lapis, Artemis/Dionysus Emblems; nước có thể hồi máu theo vitality. |
| 9 | Yggdrasil Crown | 13824 | 0.70 | Tán cây, thiên văn, trời sao; Aether/diamond/emerald, Adamant/Ananke Emblem. Nhiệm vụ cuối, không đồng nghĩa boss Ragnarok đã hoàn thiện. |

Chú ý: các giá trị gravity là profile; code hỗ trợ rơi khi đang ở trong vùng, không phải mô phỏng vật lý mới toàn bộ. Sấm/bão, hạt bụi, ambience được điều chỉnh cục bộ; vùng an toàn cạnh ga không áp toàn bộ hiểm họa. Cây thế giới là kiến trúc có khối thật ở vùng gần và silhouette xa, có cành lớn, ga, ngõ, nhà, hành lang, dungeon; phần LOD không phải khối có collision từ xa. Mọi world cũ giữ cấu trúc đã sinh, không tự đổi thành Realm Bearer.

## 3. Chơi Survival từ đầu

1. Bắt đầu trên mặt đất bình thường. Chuẩn bị đồ ăn, giáp, cuốc, kiếm, compass và phương tiện đi xa. Craft **Norn Compass**: 1 Compass + 1 Oak Sapling + 1 Amethyst Shard, công thức shapeless. Cầm ở tay chính, bấm chuột phải để hiện hướng tới World Tree và khoảng cách tương đối. Ban đầu chỉ có 4 hướng; khi có từ 2 Fragment hiển thị 8, từ 5 Fragment là 16.
2. Tìm World Root Echo (các cụm gốc/moss nhỏ trên mặt đất khô theo seed, không phải mọi vùng đều có). Chuột phải vào Echo ở khoảng gần, chừa ô đồ trống. Mỗi Echo nhận một Fragment mỗi người; compass không tự cấp Fragment. Các Fragment cải thiện độ chính xác định hướng. Không cần mò lối vào Nether giả.
3. Đi tới **World Tree Heart** ở thân cây trên Overworld. Đứng trên bệ Heart / Aperture vững và có đủ không gian. Tầng Midgard (ID 2) mở sẵn. Chuột phải khi ở Heart đưa lên Midgard. Shift + chuột phải trên Heart chọn điểm đã mở; chuột phải thường để bắt đầu dịch chuyển. Đứng yên trên bệ khoảng 44 tick (~2,2 giây ở 20 TPS), xuống khỏi bệ hoặc đang cưỡi sẽ hủy. Khi địa điểm chưa tải/đường bị chặn, chờ thông báo rồi thử lại. Đây là cơ chế di chuyển tự nhiên; lệnh admin không phải cách chơi Survival.
4. Tại tầng đã mở, đi tìm **Norn Sigil** và chuột phải để attune. Chuỗi thật theo cấu hình: 2 Midgard → 1 Underworld; từ 1 mở cả 0 Nether Root và 3 Taixu. Sau đó 3→4→5→6→7→8→9. Attune giúp tăng vitality 4 và sap tầng 18 (giới hạn 100), mở tầng kế tiếp; nhận Fragment nếu còn điều kiện. Tầng 9 đặt cờ trạng thái cuối, không phải tự động tải nội dung boss mới.
5. Có thể quay lại tầng đã mở qua Heart; tại một ga tầng mặc định quay về Heart mặt đất nếu không chọn hướng khác. Đừng bay xuyên các tầng khóa: Celestial Seal kiểm soát di chuyển và đưa người chơi về ga. Các node và seal bảo vệ khỏi phá/hủy ngoài cơ chế được thiết kế.
6. Mỗi tầng hãy thử một dungeon, khai thác khoáng tại địa hình đặc trưng, giao dịch tại khu dân cư; tích nguyên liệu theo recipe. Sau khi hoàn thành ba thần và Chronos, dùng trophies đúng luật Chaos. Không nhầm loot đền (Emblem/Seal) và trophy boss chiến thắng.

### Root Vault và Root Guardian

Đi tới Root Vault tại tầng đã mở, bấm chuột phải bằng tay chính trong phạm vi 6 block. Difficulty phải khác Peaceful. Guardian hiện tại dùng mob vanilla tùy vùng được đổi tên, phát sáng và tăng chỉ số; không phải toàn bộ đều là model boss riêng. HP cơ bản = 28 + 6 × ID và attack = 4 + 0,6 × ID. Trial 180 giây, giữ trong vùng 48 block người chơi/32 block Guardian để không hủy. Sau khi hạ, bấm Vault lại để nhận World Root Fragment và nguyên liệu vùng. Claim một lần mỗi người/vị trí; có inventory trống. Vitality +2, sap +8. Near living sapwood và sap cao có thể hồi máu chậm.

## 4. Mười expedition trên cành

Dùng Norn Compass **Shift + chuột phải khi đang ở tầng đã mở** để chỉ hướng, khoảng cách và độ cao tới expedition. Đi theo cầu/đường bộ thực tế, tìm lối dưới đài. Đọc biển dấu và bấm altar trước để xem luật; mỗi dungeon có ba trạm, altar là nơi nhận thưởng. Các thứ tự ngẫu nhiên theo seed, không có đáp án chung. Dùng Survival/Adventure, không phải Creative. Chật túi đồ thì dọn trước khi claim. Loot rương riêng và nhiệm vụ không thay yêu cầu boss.

| ID | Nhiệm vụ | Ba trạm | Cách giải / thưởng |
|---|---|---|---|
| 0 | Cinder cooling valves | Furnace – Vent – Cistern | Theo thứ tự altar; 2 blaze powder. |
| 1 | Styx burial rites | Grave – Ferryman – Ossuary | Cúi và bấm cả 3, bất kỳ thứ tự; 3 crying obsidian. |
| 2 | Waystation supplies | Granary – Forge – Archive | Bất kỳ thứ tự; 4 iron ingot. |
| 3 | Echo reversal | Origin – Echo – Future | Đọc đường nhớ rồi làm ngược; 2 echo shard. |
| 4 | Mountain pilgrimage | Trail – Frost – Refuge | Theo thứ tự, cúi ở Frost; 2 Stormshard. |
| 5 | Tidal treasury valves | Intake – Sluice – Outlet | Theo thứ tự trong 60 giây; 2 Cloudjade Shard. |
| 6 | Oracle’s conductors | Dawn – Zenith – Dusk | Theo thứ tự; 1 Aether Crystal. |
| 7 | Fossil survey | Track – Fang – Rib | Bất kỳ thứ tự, cúi ở Rib; 2 diamond. |
| 8 | Spirit spring rite | Moss – Blossom – Spring | Bất kỳ thứ tự, cúi ở Spring; 1 golden apple. |
| 9 | Astral orbit | Axis – Star – Crown | Theo đúng vòng altar, quay lại trạm đầu; 1 Adamant Ingot. |

## 5. Khoáng sản trong C9 và tiến trình vật phẩm

Độ sâu bên dưới **mặt địa hình tại chỗ**, không phải Y tuyệt đối. Bảng source C9Progression quy định mỗi loại có một phép thử anchor theo chunk; tỉ lệ là xác suất đề xuất mạch, không phải số quặng chắc chắn vì host, khe rỗng và lớp bảo vệ có thể ngăn đặt. Mỗi mạch nhỏ, bán kính 1–2, tránh xuyên đáy đảo.

| ID | Quặng (xác suất anchor, độ sâu block) |
|---|---|
| 0 | Nether quartz 85%, 5–19; Nether gold 55%, 8–23 |
| 1 | Gold 40%, 7–18; Redstone 45%, 8–22 |
| 2 | Coal 90%, 4–13; Copper 75%, 6–18; Iron 55%, 7–20 |
| 3 | Lapis 48%, 5–15; Gold 28%, 8–20 |
| 4 | Nephrite 42%, 5–19; Stormvein 24%, 7–24; Iron 40%, 6–15 |
| 5 | Cloudjade 42%, 5–22; Copper 36%, 7–20 |
| 6 | Aether Crystal 20%, 7–24; Gold 36%, 6–20; Diamond 9%, 10–24 |
| 7 | Iron 45%, 6–18; Diamond 14%, 10–24 |
| 8 | Emerald 26%, 7–20; Lapis 50%, 5–18 |
| 9 | Aether 25%, 7–19; Diamond 14%, 12–25; Emerald 18%, 8–22 |

Ngoài C9, tìm các biome gốc Kunlun, Thunder Valley, Penglai, Olympus bằng cơ chế exploration/locate biome vanilla. Đào cẩn thận, dùng Fortune/Silk Touch theo loot table của quặng tương ứng. Dùng cửa hàng/recipe book khi có. Adamant Ingot: 1 Aether Crystal + 2 Iron Ingot + 1 Diamond + 1 Blaze Powder, được 2 ingot. Các seal ở ba khu Penglai dùng 3 Cloudjade Shard mỗi altar tương ứng. Các vật phẩm boss không tự có trong rương. **Bảng công thức chi tiết:** xem [EVERTERRA_RECIPES_VI.md](EVERTERRA_RECIPES_VI.md), có bố cục chế tạo, số lượng, ID và tách 23 công thức standalone chỉ chạy khi không có World. Không dùng các công thức standalone để bỏ qua boss trong bộ đầy đủ.

## 6. Mob và dân làng

Mười loài quái mới có model/ID, chỉ số khác nhau. HP tính theo điểm máu (2 HP = 1 tim), damage cơ bản trước giáp/difficulty. Cùng lúc vẫn có sinh vật vanilla thích nghi môi trường. Bảng dân làng dùng profession vanilla, texture và VillagerType theo tầng; có thể tương tác trade ở khu phát sinh hợp lệ.

| ID | Quái | HP | Damage | Armor | Nghề cư dân |
|---|---|---:|---:|---:|---|
| 0 | Cinder Newt | 18 | 3 | 3 | Armorer |
| 1 | Ferry Warden | 24 | 4 | 4 | Cleric |
| 2 | Thorn Hound | 14 | 3 | 0 | Farmer |
| 3 | Rift Mite | 12 | 3 | 1 | Cartographer |
| 4 | Rime Ram | 23 | 4 | 3 | Toolsmith |
| 5 | Tide Skate | 16 | 3 | 1 | Fisherman |
| 6 | Sun Hoplite | 26 | 4 | 6 | Mason |
| 7 | Tusk Boar | 28 | 5 | 3 | Fletcher |
| 8 | Briar Mantis | 16 | 3 | 1 | Shepherd |
| 9 | Star Jackal | 24 | 5 | 2 | Librarian |

Cinder Newt miễn lửa, bơi dung nham; Tide Skate truy đuổi dưới nước; Thorn Hound, Rift Mite, Star Jackal nhảy lao; Rime Ram và Tusk Boar có cú lao. Midgard chợ trên cành có quầy hàng và khách đi lại, test seed 42 đủ 4 vendor + 2 visitor, sinh một lần; không cam kết mỗi mọi seed và mọi góc camera có đúng 6 cùng trên màn hình. Nếu NPC không thấy, kiểm tra `spawn_mobs`, difficulty, đủ chunk đang nạp, giữ mình gần chợ; không bật/tắt mod để ép sinh lại.

## 7. Các thần, thần khí và phụ kiện

**Dev4:** [Cẩm nang 8 boss và trang bị mới](C9_MYTHIC_REALMS_VI.md). Nidhogg tại Nether Root, Fenrir tại Midgard, Chúc Long tại Taixu; Zeus/Poseidon/Chronos ở Olympus, Hades Underworld, Chaos Primordial Void trên Crown. Không cài các add-on riêng; chúng đã nằm trong C9.


Ba mini-boss một phase (5 kỹ năng từ đầu), không có 3 phase như tài liệu cũ P117. Sân Hades ở Underworld 1, Zeus và Poseidon cùng Olympus 6; cũng có các đền tương ứng thuộc worldgen Mythology gốc. Đi tới sân bằng Survival/Adventure; boss tự thức tỉnh khi đến khoảng 20 block tâm sân nếu hợp lệ.

| Boss | Máu | Armor/toughness | Bộ skill boss |
|---|---:|---|---|
| Zeus | 920 | 22/10 | Sky Verdict, Thunderstep, Storm Crown, Heavenfall, Olympian Judgment |
| Poseidon | 850 | 23/11 | Tidal Spear, Whirlpool Command, Earth-Shaker, Abyssal Wall, World Flood |
| Hades | 980 | 24/12 | Stygian Cleave, Soul Chain, Underworld Gate, Styx Eruption, King's Sentence |

Thực chiến: Zeus tránh vùng sét theo chuyển động và giữ khoảng cách khỏi flash/thiên phạt; Poseidon tránh tâm xoáy, không đứng trong sóng va chạm; Hades tránh portal, chain, các đường đánh và kết thúc implosion. Boss damage phụ thuộc gear, không lấy số cap trong code làm damage trực tiếp đi xuyên mọi giáp. Poseidon xoáy có lực hút/xoay/xuống thật sơ tuyển bằng test boat, không chỉ là visual.

**Chronos:** tìm đền và ba đồng hồ; đọc gợi ý ở altar hoặc sneak-use dial. Mỗi dial có Reverse, Freeze, Accelerate; đáp án phụ thuộc seed và tọa độ temple, 27 tổ hợp (seed khác có thể trùng). Chuột phải xoay đến đúng. Khi cả ba chuẩn, Chronos thức tỉnh. Hạ Chronos để thực sự nhận Crown of Eternity.

**Chaos:** hạ Zeus, Poseidon, Hades và Chronos, thu đúng 4 chiến lợi phẩm: Thunderheart, Abyssal Pearl, Stygian Soul, Crown of Eternity. Mang tới sanctuary có 4 tượng và pedestal tương ứng (không còn tượng Ananke trong nghi lễ). Đặt vật phẩm bằng tương tác, bốn tia hiệu ứng hội tụ sau khi đủ, đánh Chaos. Server kiểm tra cá nhân có chiến thắng và item chính xác. Sneak-use tay không để lấy lại vật đã đặt nếu chưa hoàn thành; không dùng Void Germ làm đường tắt. Không phải mọi miniboss temple sinh từ C9 frontier. Hãy tìm đúng sân/đền.

### Phím điều khiển thần khí

Mặc định V/B/R/Z/X cho thứ tự 5 skill; đổi trong Controls → Divine Skills nếu xung đột. G chuyển trang đối với Aion/Apeiron. Cầm đúng thần khí ở tay chính và xem HUD cooldown, tránh bấm khi menu đang mở. H là Apeiron Spatial Gate, chức năng riêng; không phải phím kỹ năng của mọi vũ khí.

- **Eternal Moonhunt** (Artemis): bắn thường RMB giữ rồi nhả, tạo tên từ hư không, không tiêu hao tên và không nhặt lại tên conjured. Z Crescent Hunt, X Lunar Pursuit, R Moonfall; V nhấn/giữ để bắn nhanh hoặc tích tụ; B The Final Eclipse (ba trăng hấp thụ, lotus) nếu đủ Focus theo HUD. Homing tìm cả mob thụ động hợp lệ, không auto-target người chơi/đồng đội/thú nuôi; vật cản/collision có hiệu lực. Thông số logic P119 được giữ trong module Mythology hiện tại, trước modifier: thường ×2.7; X 20/26 HP mỗi projectile, R 20/28 HP mỗi mũi (tối đa 3 hit rain/target) và final 70/98, charged V direct tối đa 140, B cap 360. Các số là giới hạn theo logic, không cam kết one-shot mọi mục tiêu.
- **Keraunos** (Zeus): V Sky Verdict, B Thunderstep, R Storm Crown, Z Heavenfall, X Olympian Judgment.
- **Stygian Bident** (Hades): V Stygian Cleave, B Soul Chain, R Underworld Gate, Z Styx Procession, X King’s Sentence. Tên skill vũ khí khác skill boss ở Z.
- **Tidesovereign** (Poseidon): V/RMB Thalassic Serpent ở nguồn nước đủ lớn, Aquifer Spear ở nguồn nhỏ hoặc Earth-Shaker trên cạn; B/Shift+RMB Ocean Breaker ở biển, Leviathan's Maw ở nước lớn trong đất liền hoặc Earth-Shaker Wrath trên cạn. R Tidal Grasp/Condensed Brine, nhìn để điều khiển, R lần nữa phóng, Shift+R để trả nước; Z Call the Waves/Current Pulse/Brine Pulse. X không có skill riêng ở logic này.
- **Aion** (Chronos): trang 1 V Moment of Decay, B Temporal Lock, R Temporal Paradox, Z Epoch Acceleration, X End of Ages; trang 2 V Temporal Reversal, B Chrono Step, R Future Severance, Z Eternal Recurrence, X Absolute Time Zero.
- **Apeiron** (Chaos): trang 1 V Astral Rupture, B Primordial Disorder, R Event Horizon, Z Cosmic Unmaking, X World Seam; trang 2 V Primordial Genesis, B Chaos Sea, R Law Dissolution, Z Causality Break, X Probability Collapse; trang 3 V Primordial Convergence, B Before Existence. HUD hiển thị các mode hợp lệ. Không yêu cầu kill-charge cho timeline Aion/Apeiron.

### Trang bị và phụ kiện

Tìm nhóm Weapons, Armor, Accessories & Relics, Materials & Ores, Blocks, Bosses & Rituals trong Creative. Bốn giáp thần (Athena/Hermes/Ares/Hephaestus) và các phụ kiện có passive khác nhau, cần nguyên liệu đúng thần/emblem, recipe chi tiết đi kèm. Trinkets nếu có phải đúng phiên bản; không phải toàn bộ item trong inventory tự có tác dụng. Giao diện và cách đeo dựa trên bridge/tooltip. Các dòng jade ở Kunlun và ba seal Penglai là nấc trước vật phẩm Olympus; các phụ kiện Epic như Aegis Mantle, Sovereign Signet, Forgeheart Gauntlet, Cestus of Desire, Harvest Ring, Hearthbound Charm có proc server-authoritative và cooldown; không stack bằng đổi trang bị/relog. Xem tooltip trong game và bảng công thức. Heavenstorm Talisman nạp từ sét đủ điều kiện, gồm hit sét Zeus Sky Verdict, giới hạn tầng charge theo logic. Xem bảng thông số dưới đây.

### Thông số trang bị theo registry/tooltip

| Thần khí | Đòn cận chiến cơ bản nếu có | Tốc độ đánh attribute | Độ bền |
|---|---:|---:|---:|
| Aion, Reaper of Eternity | 28 HP | 1,45 | 3.600 |
| Apeiron, Heart of the Uncreated | Không cộng attack damage cận chiến; phép tầm xa | 1,55 | 4.000 |
| Keraunos | Không cộng attack damage cận chiến; phép tầm xa | 1,65 | 2.200 |
| Tidesovereign | 22 HP | 1,50 | 2.400 |
| Stygian Bident | 24 HP | 1,35 | 2.400 |
| Eternal Moonhunt | Dmg theo draw/projectile, không tính như kiếm | n/a | 1.340 |

Repair Adamant; chỉ số không bao gồm buff/phép. Aion/Apeiron có cooldown riêng từng mode. Tidesovereign biến ngữ cảnh theo nguồn nước chứ không tự tạo mặt biển vĩnh viễn. R ở nguồn thích hợp nâng/điều khiển/phóng rồi cho trả nước.

| Bộ giáp thần | Slot | Armor / Toughness | Hiệu ứng chính (tooltip) |
|---|---|---|---|
| Crown of Divine Wisdom (Athena) | Helmet | 3 / 3 | Divine Analysis thích nghi damage cùng loại đến 20%; Foresight phát hiện nguy hiểm, né/chặn và khai thác mục tiêu đã phân tích. |
| Heart of Eternal War (Ares) | Chestplate | 8 / 3 | Endless War tối đa 10 Fury từ damage hostile; mạnh hơn khi máu thấp, hồi máu sau kill hợp lệ. |
| Greaves of the Eternal Forge (Hephaestus) | Leggings | 6 / 4 | Eternal Furnace tích nhiệt chống damage, giải thermal impact; giữ độ bền và chống heavy combat/nổ. |
| Talaria of the Boundless Sky (Hermes) | Boots | 3 / 2 | Sprint tích Momentum tối đa 100; double-jump Skywalk; Space lên, Sneak xuống; miễn fall damage khi đeo. |

Mặc đúng slot để passive chạy. Skywalk không cho bypass seal hay tầng chưa mở. Đừng đọc thông số của bộ giáp cũ P96 thay cho tooltip hiện tại P98.

| Phụ kiện | Hiệu ứng chính theo tooltip / source |
|---|---|
| Wyrmheart Pendant | +2 max HP, +10% healing nhận. |
| Jade Archer's Ring | +10% projectile damage, +5% bow draw speed. |
| Twinwyrm Bangle | +5% movement speed, +8% attack speed. |
| Heavenstorm Talisman | +12% melee damage, +15% attack speed cơ bản; tối đa 10 lớp Stormforce từ sét hoặc kỹ năng sét Zeus đủ điều kiện, mỗi lớp +1% damage/+1,5% attack speed; full charge hit cận chiến kế tiếp +4 damage, tốn 1 lớp. |
| Frost Sovereign's Ring | +2 armor, +4 max HP; mất 4 HP tích 1 Frostforce, mỗi lớp giảm 1% damage, tối đa 10; hit từ 8 damage trở lên khi đủ lớp tạo ward 6 HP, tốn 3 lớp, cooldown 15s. |
| Tideward Pearl | RMB la bàn sanctuary; Water Breathing 12s, bơi/đi thuyền có Dolphin’s Grace + Resistance I 4s, ở Penglai giảm 55% lực drift biển (không miễn xoáy), cooldown 30s, repair Cloudjade. |
| Aegis Mantle | +2 armor; phản tối đa 3 HP damage của mob hostile, cooldown 1,5s; không phản PvP. |
| Sovereign Signet | Loại một harmful effect được whitelist, Resistance I 5s, cooldown 30s. |
| Forgeheart Gauntlet | +20% mining speed và cơ hội giữ 1 điểm độ bền tool. |
| Cestus of Desire | Mob hostile thường phát hiện người chơi ở phạm vi ngắn hơn ngoài combat. |
| Harvest Ring | Thu hoạch crop chín kích thích tối đa 2 crop non lân cận, cooldown 2s. |
| Hearthbound Charm | Hồi 1 HP mỗi 4s khi không combat tối thiểu 10s. |

Các phụ kiện giống nhau không stack hiệu ứng; proc theo người đeo, không reset bằng đổi slot/relog. Thông số trích từ tooltip thực tế và source; điều kiện nội bộ không được quảng cáo như đảm bảo tác dụng mọi lúc.

## 8. Lệnh và xử lý lỗi

| Lệnh | Công dụng |
|---|---|
| `/c9 inspect` | Profile vùng hiện tại/vitality; tuân theo tầng đã mở. |
| `/c9 resources` hoặc `/c9 resources 4` | Gợi ý quặng/loot tại tầng hoặc chỉ định ID. |
| `/c9 travel <id>` | Bắt đầu travel khi đang ở ga hợp lệ, không bypass khóa. `-1` là Heart mặt đất. |
| `/c9 return` | Trở về node gần nhất đã lưu nếu đã tiến vào C9; không phải teleport tự do từ mặt đất. |
| `/c9 locate yggdrasil` | Admin: tọa độ Heart. `/everterra c9 ...` cũng đăng ký alias. |
| `/c9 locate layer <0..9>` | Admin: tọa độ node. |
| `/c9 locate site <id> <small/medium/large/great>` | Admin: địa điểm theo kích thước, xác nhận gợi ý trong game. |
| `/c9 locate district <id> <arm>` | Admin: khu dân cư trên cành, số arm hợp lệ thay đổi tầng. |
| `/c9 locate expedition <0..9>` | Admin: cửa expedition. |
| `/c9 locate frontier <1..9>` | Admin: địa điểm công trình xa gần vị trí khảo sát. |
| `/c9 vista` / `/c9 vista <id> [number]` | Creative/Spectator + quyền admin: viewpoint, không phải tiến trình Survival. |
| `/c9 unlock <id>` / `/c9 layer <id>` | Admin mở tầng / đưa người chơi đến node; chỉ sử dụng test. |
| `/everterra currents locate whirlpool` | Tìm xoáy biển gần, cần vùng đã có đủ điều kiện. |

- **Preparing for world creation:** mod sinh biome/terrain phức tạp, thời gian có thể dài hơn vanilla. Nếu vượt vài phút và log không tiến, lấy `latest.log`/crash report, ghi bộ mod/seed và bước tái hiện; không tắt cưỡng bức lúc đang ghi save nếu còn tiến triển.
- **Không thấy tầng mới:** kiểm tra correct preset, đúng C9/Height Engine, tránh save có stamp cũ, tạo world mới. Tầng chưa mở phải attune đúng Norn Sigil, không cố bay qua barrier.
- **Native crash:** kiểm tra exact Java 25, driver đồ họa, Fabric Loader/API, mod trùng, ngừng shader/Vulkan hoặc addon renderer chưa kiểm. Thử Vanilla OpenGL trong instance cô lập. Không xóa save chính để khắc phục.
- **Lag khi đi xa:** thử lượng chunk mới thấp, đứng đợi vùng mới load, giữ cài đặt render/sim theo khuyến nghị. Đây là vấn đề cả tính toán generation, ánh sáng, I/O và chiều cao; giảm particle không thay thế tối ưu code. P144.25 giảm một số chi phí nhưng vẫn còn khựng khi dịch chuyển lạnh; xem bảng đo trong QA.
- **Không thấy nội dung/boss từ update:** kiến trúc thủ tục chỉ sinh ở vùng mới hoặc save đúng stamp; các đền cũ không tự chuyển sang nghi lễ mới. Khi thử boss, tránh dùng Creative nếu mục đích là progression. Sao lưu trước khi thay mod.

### Địa hình bề mặt, hải lưu và thời tiết

Bản World vẫn giữ vùng mặt đất và các biome thần thoại gốc, không chỉ Cửu Thiên. Hệ địa hình lớn dựa trên mô hình lục địa, rìa lục địa/bờ biển, các vùng khoảng cách khác nhau theo seed; các phép tìm kiếm kiểm tra world đang nạp, không phải tọa độ cố định. Ocean & Weather hoạt động với nước, sóng gió, các mô hình dòng sông/biển, cửa sông, nước đổ sau mưa, ghềnh và hồ; độ mạnh phụ thuộc địa hình và điều kiện thời tiết. Không nhầm hải lưu tự nhiên với đòn skill của Poseidon. Khi biển động, thuyền và entity có thể bị đẩy, xoáy còn có lực hút, quay và xuống; tránh vùng tâm và chuẩn bị đường thoát. Tideward Pearl giảm drift biển, **không miễn whirlpool**. Ở Penglai C9, test 30 tick xác nhận thuyền di chuyển 2.015 block và thuyền ngoài vùng đối chứng 0; số này là phép đo của một fixture, không phải mọi xoáy có cùng lực. Không hứa độ sâu/vận tốc cố định ở tất cả seed.

| Lệnh admin Ocean/Weather | Ý nghĩa |
|---|---|
| `/everterra currents` | Khảo sát dòng nước tại vị trí hiện tại. |
| `/everterra currents locate` | Tìm vùng biển mở đủ điều kiện. |
| `/everterra currents locate whirlpool` | Tìm xoáy gần vùng đang nạp; nếu không thấy, đi khảo sát xa hơn. |
| `/everterra currents whirlpool power` | Đọc override sức mạnh của xoáy. |
| `/everterra currents whirlpool power <21..100>` | Đặt phần trăm sức mạnh trong phạm vi lệnh, phục vụ thử nghiệm. |
| `/everterra currents whirlpool power reset` | Hủy override đang áp dụng. |
| `/everterra waves` | Thông tin sóng gió cục bộ. |
| `/everterra runoff` | Dòng chảy/mưa. |
| `/everterra rapids` | Ghềnh nước. |
| `/everterra lake` | Trạng thái hồ. |
| `/everterra coastal` | Trạng thái vùng bờ biển. |

Nếu chỉ cài Ocean độc lập, thông tin biển có giới hạn khác; khảo sát bản đồ hành tinh cần World. Các lệnh khảo sát yêu cầu đủ điều kiện và quyền, không ép spawn khoáng/loot hay bỏ qua tiến trình. Những hệ thống hydrology sâu hơn có thể là log mô hình thay vì mọi đại lượng đều có UI hiển thị trực tiếp.

## 9. Nguồn, phạm vi kiểm chứng và phụ lục

Bản hướng dẫn sử dụng logic hiện có của `C9Travel`, `C9State`, `C9Progression`, `C9ExpeditionChallenge`, `C9Wildling`, `C9Residents`, `OlympianMiniBossEntity`, `OlympianChronoInput`, `DivineAscendantSystem`, tài liệu P117/P119/P131 đối chiếu source hiện tại. Công thức và danh mục loot trích trực tiếp từ các JAR Mythic Realms dev4 và module con; xem [công thức](EVERTERRA_RECIPES_VI.md), [danh mục loot và ID](EVERTERRA_LOOT_VI.md) và [QA dev4](C9_MYTHIC_REALMS_DEV4_QA.md). Credits công trình xem [C9_ARCHITECTURE_SOURCES.md](C9_ARCHITECTURE_SOURCES.md). Ngữ cảnh chơi Survival đầy đủ, cân bằng dài hạn, shader và mọi mod ngoài tổ hợp đã thử vẫn chưa được xác minh.

## RiverStitch alpha3
Sông mặt đất được nối theo lưu vực 2048 block; mạng hướng chảy xuyên ô thống nhất, hạ lưu tích lũy lưu vực, hồ giữ nước rõ ràng. Nhánh phụ hẹp hơn, bờ cong và cửa sông được kiểm lại. [QA](RIVER_STITCH_QA.md). Địa hình gốc, C9, boss, loot và cơ chế sóng/xoáy không đổi. Chung world cũ/mới có thể khác sông ở ranh giới chunk, nên tạo world mới hoặc backup trước.
