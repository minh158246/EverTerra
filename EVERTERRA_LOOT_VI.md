# EverTerra P144.25 — Danh mục loot và vật phẩm theo JAR

163 bảng rương, 10 bảng mob mới, 71 bảng block. Các hàng là dữ liệu JSON có trong sáu JAR. Một số bảng cũ có thể chỉ dùng cho biến thể công trình hoặc data pack; không khẳng định tất cả đều xuất hiện mỗi world. Weight là trọng số tương đối trong cùng pool, không phải xác suất %; rolls là số lần chọn. Điều kiện, Fortune, Silk Touch, function và biến thể quyết định kết quả thật. Không suy từ danh mục loot ra cách bypass boss.

## Bảng rương (chest loot)

| Bảng loot (namespace/path) | Pools — số roll và vật phẩm có thể nhận |
|---|---|
| `everterra_next:chests/avalon_chapel` | roll 2–4: `minecraft:apple` (w=12), `minecraft:amethyst_shard` (w=12), `minecraft:iron_ingot` (w=12), `minecraft:glow_berries` (w=12), `minecraft:golden_apple` (w=2) |
| `everterra_next:chests/avalon_stone_circle` | roll 2–4: `minecraft:apple` (w=12), `minecraft:amethyst_shard` (w=12), `minecraft:iron_ingot` (w=12), `minecraft:glow_berries` (w=12), `minecraft:golden_apple` (w=2) |
| `everterra_next:chests/avalon_tor_keep` | roll 2–4: `minecraft:apple` (w=12), `minecraft:amethyst_shard` (w=12), `minecraft:iron_ingot` (w=12), `minecraft:glow_berries` (w=12), `minecraft:golden_apple` (w=2) |
| `everterra_next:chests/c9/expedition/realm_0` | roll 2: `minecraft:cooked_porkchop` ×1–3 (w=4), `minecraft:gold_nugget` ×1–3 (w=4), `minecraft:torch` ×1–3 (w=4); roll 2: `minecraft:quartz` ×1–3 (w=4), `minecraft:magma_cream` ×1–3 (w=4), `minecraft:copper_ingot` ×1–3 (w=4); roll 1: `minecraft:blaze_powder` (w=1), empty |
| `everterra_next:chests/c9/expedition/realm_1` | roll 2: `minecraft:bread` ×1–3 (w=4), `minecraft:torch` ×1–3 (w=4), `minecraft:bone_meal` ×1–3 (w=4); roll 2: `minecraft:bone` ×1–3 (w=4), `minecraft:gold_nugget` ×1–3 (w=4), `minecraft:redstone` ×1–3 (w=4); roll 1: `minecraft:crying_obsidian` (w=1), empty |
| `everterra_next:chests/c9/expedition/realm_2` | roll 2: `minecraft:bread` ×1–3 (w=4), `minecraft:apple` ×1–3 (w=4), `minecraft:torch` ×1–3 (w=4); roll 2: `minecraft:iron_ingot` ×1–3 (w=4), `minecraft:copper_ingot` ×1–3 (w=4), `minecraft:coal` ×1–3 (w=4); roll 1: `minecraft:gold_ingot` (w=1), empty |
| `everterra_next:chests/c9/expedition/realm_3` | roll 2: `minecraft:chorus_fruit` ×1–3 (w=4), `minecraft:bread` ×1–3 (w=4), `minecraft:torch` ×1–3 (w=4); roll 2: `minecraft:lapis_lazuli` ×1–3 (w=4), `minecraft:gold_ingot` ×1–3 (w=4), `minecraft:amethyst_shard` ×1–3 (w=4); roll 1: `minecraft:echo_shard` (w=1), empty |
| `everterra_next:chests/c9/expedition/realm_4` | roll 2: `minecraft:cooked_beef` ×1–3 (w=4), `minecraft:coal` ×1–3 (w=4), `minecraft:torch` ×1–3 (w=4); roll 2: `minecraft:iron_ingot` ×1–3 (w=4), `minecraft:amethyst_shard` ×1–3 (w=4), `minecraft:packed_ice` ×1–3 (w=4); roll 1: `everterra_next:stormshard` (w=1), empty |
| `everterra_next:chests/c9/expedition/realm_5` | roll 2: `minecraft:cooked_cod` ×1–3 (w=4), `minecraft:dried_kelp` ×1–3 (w=4), `minecraft:torch` ×1–3 (w=4); roll 2: `minecraft:prismarine_shard` ×1–3 (w=4), `minecraft:copper_ingot` ×1–3 (w=4), `minecraft:prismarine_crystals` ×1–3 (w=4); roll 1: `everterra_next:cloudjade_shard` (w=1), empty |
| `everterra_next:chests/c9/expedition/realm_6` | roll 2: `minecraft:bread` ×1–3 (w=4), `minecraft:golden_carrot` ×1–3 (w=4), `minecraft:torch` ×1–3 (w=4); roll 2: `minecraft:gold_ingot` ×1–3 (w=4), `minecraft:copper_ingot` ×1–3 (w=4), `minecraft:amethyst_shard` ×1–3 (w=4); roll 1: `everterra_next:aether_crystal` (w=1), empty |
| `everterra_next:chests/c9/expedition/realm_7` | roll 2: `minecraft:cooked_beef` ×1–3 (w=4), `minecraft:leather` ×1–3 (w=4), `minecraft:torch` ×1–3 (w=4); roll 2: `minecraft:bone` ×1–3 (w=4), `minecraft:iron_ingot` ×1–3 (w=4), `minecraft:flint` ×1–3 (w=4); roll 1: `minecraft:diamond` (w=1), empty |
| `everterra_next:chests/c9/expedition/realm_8` | roll 2: `minecraft:honey_bottle` ×1–3 (w=4), `minecraft:bread` ×1–3 (w=4), `minecraft:torch` ×1–3 (w=4); roll 2: `minecraft:emerald` ×1–3 (w=4), `minecraft:amethyst_shard` ×1–3 (w=4), `minecraft:lapis_lazuli` ×1–3 (w=4); roll 1: `minecraft:golden_apple` (w=1), empty |
| `everterra_next:chests/c9/expedition/realm_9` | roll 2: `minecraft:golden_carrot` ×1–3 (w=4), `minecraft:bread` ×1–3 (w=4), `minecraft:torch` ×1–3 (w=4); roll 2: `minecraft:amethyst_shard` ×1–3 (w=4), `minecraft:gold_ingot` ×1–3 (w=4), `minecraft:lapis_lazuli` ×1–3 (w=4); roll 1: `everterra_next:aether_crystal` (w=1), empty |
| `everterra_next:chests/c9/realm_0_great` | roll 4–5: `minecraft:quartz` ×1–3 (w=5), `minecraft:gold_nugget` ×1–3 (w=5), `minecraft:coal` ×1–3 (w=5), `minecraft:blaze_powder` ×1–3 (w=5); roll 1: `minecraft:iron_ingot` ×1–2 (w=3), `minecraft:fire_charge` ×1–2 (w=3), empty |
| `everterra_next:chests/c9/realm_0_great_gift_0_1` | roll 4–5: `minecraft:quartz` ×1–3 (w=5), `minecraft:gold_nugget` ×1–3 (w=5), `minecraft:coal` ×1–3 (w=5), `minecraft:blaze_powder` ×1–3 (w=5); roll 1: `minecraft:iron_ingot` ×1–2 (w=3), `minecraft:fire_charge` ×1–2 (w=3), empty; roll 1: `everterra_next:hephaestus_emblem` (w=1) |
| `everterra_next:chests/c9/realm_0_large` | roll 3–4: `minecraft:quartz` ×1–3 (w=5), `minecraft:gold_nugget` ×1–3 (w=5), `minecraft:coal` ×1–3 (w=5), `minecraft:blaze_powder` ×1–3 (w=5); roll 1: `minecraft:iron_ingot` ×1–2 (w=3), `minecraft:fire_charge` ×1–2 (w=3), empty |
| `everterra_next:chests/c9/realm_0_large_gift_0_1` | roll 3–4: `minecraft:quartz` ×1–3 (w=5), `minecraft:gold_nugget` ×1–3 (w=5), `minecraft:coal` ×1–3 (w=5), `minecraft:blaze_powder` ×1–3 (w=5); roll 1: `minecraft:iron_ingot` ×1–2 (w=3), `minecraft:fire_charge` ×1–2 (w=3), empty; roll 1: `everterra_next:hephaestus_emblem` (w=1) |
| `everterra_next:chests/c9/realm_0_medium` | roll 2–3: `minecraft:quartz` ×1–2 (w=5), `minecraft:gold_nugget` ×1–2 (w=5), `minecraft:coal` ×1–2 (w=5), `minecraft:blaze_powder` ×1–2 (w=5); roll 1: `minecraft:iron_ingot` (w=3), `minecraft:fire_charge` (w=3), empty |
| `everterra_next:chests/c9/realm_0_medium_gift_0_1` | roll 2–3: `minecraft:quartz` ×1–2 (w=5), `minecraft:gold_nugget` ×1–2 (w=5), `minecraft:coal` ×1–2 (w=5), `minecraft:blaze_powder` ×1–2 (w=5); roll 1: `minecraft:iron_ingot` (w=3), `minecraft:fire_charge` (w=3), empty; roll 1: `everterra_next:hephaestus_emblem` (w=1) |
| `everterra_next:chests/c9/realm_0_small` | roll 1–2: `minecraft:quartz` ×1–2 (w=5), `minecraft:gold_nugget` ×1–2 (w=5), `minecraft:coal` ×1–2 (w=5), `minecraft:blaze_powder` ×1–2 (w=5) |
| `everterra_next:chests/c9/realm_1_great` | roll 4–5: `minecraft:bone` ×1–3 (w=5), `minecraft:gold_ingot` ×1–3 (w=5), `minecraft:soul_sand` ×1–3 (w=5), `minecraft:crying_obsidian` ×1–3 (w=5); roll 1: `everterra_next:divine_ichor` ×1–2 (w=3), `minecraft:wither_skeleton_skull` ×1–2 (w=3), empty |
| `everterra_next:chests/c9/realm_1_great_gift_0_1` | roll 4–5: `minecraft:bone` ×1–3 (w=5), `minecraft:gold_ingot` ×1–3 (w=5), `minecraft:soul_sand` ×1–3 (w=5), `minecraft:crying_obsidian` ×1–3 (w=5); roll 1: `everterra_next:divine_ichor` ×1–2 (w=3), `minecraft:wither_skeleton_skull` ×1–2 (w=3), empty; roll 1: `everterra_next:hades_seal` (w=1) |
| `everterra_next:chests/c9/realm_1_large` | roll 3–4: `minecraft:bone` ×1–3 (w=5), `minecraft:gold_ingot` ×1–3 (w=5), `minecraft:soul_sand` ×1–3 (w=5), `minecraft:crying_obsidian` ×1–3 (w=5); roll 1: `everterra_next:divine_ichor` ×1–2 (w=3), `minecraft:wither_skeleton_skull` ×1–2 (w=3), empty |
| `everterra_next:chests/c9/realm_1_large_gift_0_1` | roll 3–4: `minecraft:bone` ×1–3 (w=5), `minecraft:gold_ingot` ×1–3 (w=5), `minecraft:soul_sand` ×1–3 (w=5), `minecraft:crying_obsidian` ×1–3 (w=5); roll 1: `everterra_next:divine_ichor` ×1–2 (w=3), `minecraft:wither_skeleton_skull` ×1–2 (w=3), empty; roll 1: `everterra_next:hades_seal` (w=1) |
| `everterra_next:chests/c9/realm_1_medium` | roll 2–3: `minecraft:bone` ×1–2 (w=5), `minecraft:gold_ingot` ×1–2 (w=5), `minecraft:soul_sand` ×1–2 (w=5), `minecraft:crying_obsidian` ×1–2 (w=5); roll 1: `everterra_next:divine_ichor` (w=3), `minecraft:wither_skeleton_skull` (w=3), empty |
| `everterra_next:chests/c9/realm_1_medium_gift_0_1` | roll 2–3: `minecraft:bone` ×1–2 (w=5), `minecraft:gold_ingot` ×1–2 (w=5), `minecraft:soul_sand` ×1–2 (w=5), `minecraft:crying_obsidian` ×1–2 (w=5); roll 1: `everterra_next:divine_ichor` (w=3), `minecraft:wither_skeleton_skull` (w=3), empty; roll 1: `everterra_next:hades_seal` (w=1) |
| `everterra_next:chests/c9/realm_1_small` | roll 1–2: `minecraft:bone` ×1–2 (w=5), `minecraft:gold_ingot` ×1–2 (w=5), `minecraft:soul_sand` ×1–2 (w=5), `minecraft:crying_obsidian` ×1–2 (w=5) |
| `everterra_next:chests/c9/realm_2_great` | roll 4–5: `minecraft:bread` ×1–3 (w=5), `minecraft:cooked_beef` ×1–3 (w=5), `minecraft:iron_ingot` ×1–3 (w=5), `minecraft:copper_ingot` ×1–3 (w=5); roll 1: `minecraft:wheat` ×1–2 (w=3), `minecraft:gold_ingot` ×1–2 (w=3), empty |
| `everterra_next:chests/c9/realm_2_great_gift_0_1` | roll 4–5: `minecraft:bread` ×1–3 (w=5), `minecraft:cooked_beef` ×1–3 (w=5), `minecraft:iron_ingot` ×1–3 (w=5), `minecraft:copper_ingot` ×1–3 (w=5); roll 1: `minecraft:wheat` ×1–2 (w=3), `minecraft:gold_ingot` ×1–2 (w=3), empty; roll 1: `everterra_next:demeter_emblem` (w=1) |
| `everterra_next:chests/c9/realm_2_great_gift_0_2` | roll 4–5: `minecraft:bread` ×1–3 (w=5), `minecraft:cooked_beef` ×1–3 (w=5), `minecraft:iron_ingot` ×1–3 (w=5), `minecraft:copper_ingot` ×1–3 (w=5); roll 1: `minecraft:wheat` ×1–2 (w=3), `minecraft:gold_ingot` ×1–2 (w=3), empty; roll 1: `everterra_next:demeter_emblem` (w=1); roll 1: `everterra_next:hestia_emblem` (w=1) |
| `everterra_next:chests/c9/realm_2_great_gift_1_2` | roll 4–5: `minecraft:bread` ×1–3 (w=5), `minecraft:cooked_beef` ×1–3 (w=5), `minecraft:iron_ingot` ×1–3 (w=5), `minecraft:copper_ingot` ×1–3 (w=5); roll 1: `minecraft:wheat` ×1–2 (w=3), `minecraft:gold_ingot` ×1–2 (w=3), empty; roll 1: `everterra_next:hestia_emblem` (w=1) |
| `everterra_next:chests/c9/realm_2_large` | roll 3–4: `minecraft:bread` ×1–3 (w=5), `minecraft:cooked_beef` ×1–3 (w=5), `minecraft:iron_ingot` ×1–3 (w=5), `minecraft:copper_ingot` ×1–3 (w=5); roll 1: `minecraft:wheat` ×1–2 (w=3), `minecraft:gold_ingot` ×1–2 (w=3), empty |
| `everterra_next:chests/c9/realm_2_large_gift_0_1` | roll 3–4: `minecraft:bread` ×1–3 (w=5), `minecraft:cooked_beef` ×1–3 (w=5), `minecraft:iron_ingot` ×1–3 (w=5), `minecraft:copper_ingot` ×1–3 (w=5); roll 1: `minecraft:wheat` ×1–2 (w=3), `minecraft:gold_ingot` ×1–2 (w=3), empty; roll 1: `everterra_next:demeter_emblem` (w=1) |
| `everterra_next:chests/c9/realm_2_large_gift_0_2` | roll 3–4: `minecraft:bread` ×1–3 (w=5), `minecraft:cooked_beef` ×1–3 (w=5), `minecraft:iron_ingot` ×1–3 (w=5), `minecraft:copper_ingot` ×1–3 (w=5); roll 1: `minecraft:wheat` ×1–2 (w=3), `minecraft:gold_ingot` ×1–2 (w=3), empty; roll 1: `everterra_next:demeter_emblem` (w=1); roll 1: `everterra_next:hestia_emblem` (w=1) |
| `everterra_next:chests/c9/realm_2_large_gift_1_2` | roll 3–4: `minecraft:bread` ×1–3 (w=5), `minecraft:cooked_beef` ×1–3 (w=5), `minecraft:iron_ingot` ×1–3 (w=5), `minecraft:copper_ingot` ×1–3 (w=5); roll 1: `minecraft:wheat` ×1–2 (w=3), `minecraft:gold_ingot` ×1–2 (w=3), empty; roll 1: `everterra_next:hestia_emblem` (w=1) |
| `everterra_next:chests/c9/realm_2_medium` | roll 2–3: `minecraft:bread` ×1–2 (w=5), `minecraft:cooked_beef` ×1–2 (w=5), `minecraft:iron_ingot` ×1–2 (w=5), `minecraft:copper_ingot` ×1–2 (w=5); roll 1: `minecraft:wheat` (w=3), `minecraft:gold_ingot` (w=3), empty |
| `everterra_next:chests/c9/realm_2_medium_gift_0_1` | roll 2–3: `minecraft:bread` ×1–2 (w=5), `minecraft:cooked_beef` ×1–2 (w=5), `minecraft:iron_ingot` ×1–2 (w=5), `minecraft:copper_ingot` ×1–2 (w=5); roll 1: `minecraft:wheat` (w=3), `minecraft:gold_ingot` (w=3), empty; roll 1: `everterra_next:demeter_emblem` (w=1) |
| `everterra_next:chests/c9/realm_2_medium_gift_0_2` | roll 2–3: `minecraft:bread` ×1–2 (w=5), `minecraft:cooked_beef` ×1–2 (w=5), `minecraft:iron_ingot` ×1–2 (w=5), `minecraft:copper_ingot` ×1–2 (w=5); roll 1: `minecraft:wheat` (w=3), `minecraft:gold_ingot` (w=3), empty; roll 1: `everterra_next:demeter_emblem` (w=1); roll 1: `everterra_next:hestia_emblem` (w=1) |
| `everterra_next:chests/c9/realm_2_medium_gift_1_2` | roll 2–3: `minecraft:bread` ×1–2 (w=5), `minecraft:cooked_beef` ×1–2 (w=5), `minecraft:iron_ingot` ×1–2 (w=5), `minecraft:copper_ingot` ×1–2 (w=5); roll 1: `minecraft:wheat` (w=3), `minecraft:gold_ingot` (w=3), empty; roll 1: `everterra_next:hestia_emblem` (w=1) |
| `everterra_next:chests/c9/realm_2_small` | roll 1–2: `minecraft:bread` ×1–2 (w=5), `minecraft:cooked_beef` ×1–2 (w=5), `minecraft:iron_ingot` ×1–2 (w=5), `minecraft:copper_ingot` ×1–2 (w=5) |
| `everterra_next:chests/c9/realm_3_great` | roll 4–5: `minecraft:chorus_fruit` ×1–3 (w=5), `minecraft:ender_pearl` ×1–3 (w=5), `minecraft:amethyst_shard` ×1–3 (w=5), `minecraft:lapis_lazuli` ×1–3 (w=5); roll 1: `minecraft:echo_shard` ×1–2 (w=3), `minecraft:phantom_membrane` ×1–2 (w=3), empty |
| `everterra_next:chests/c9/realm_3_great_gift_0_1` | roll 4–5: `minecraft:chorus_fruit` ×1–3 (w=5), `minecraft:ender_pearl` ×1–3 (w=5), `minecraft:amethyst_shard` ×1–3 (w=5), `minecraft:lapis_lazuli` ×1–3 (w=5); roll 1: `minecraft:echo_shard` ×1–2 (w=3), `minecraft:phantom_membrane` ×1–2 (w=3), empty; roll 1: `everterra_next:pandora_emblem` (w=1) |
| `everterra_next:chests/c9/realm_3_large` | roll 3–4: `minecraft:chorus_fruit` ×1–3 (w=5), `minecraft:ender_pearl` ×1–3 (w=5), `minecraft:amethyst_shard` ×1–3 (w=5), `minecraft:lapis_lazuli` ×1–3 (w=5); roll 1: `minecraft:echo_shard` ×1–2 (w=3), `minecraft:phantom_membrane` ×1–2 (w=3), empty |
| `everterra_next:chests/c9/realm_3_large_gift_0_1` | roll 3–4: `minecraft:chorus_fruit` ×1–3 (w=5), `minecraft:ender_pearl` ×1–3 (w=5), `minecraft:amethyst_shard` ×1–3 (w=5), `minecraft:lapis_lazuli` ×1–3 (w=5); roll 1: `minecraft:echo_shard` ×1–2 (w=3), `minecraft:phantom_membrane` ×1–2 (w=3), empty; roll 1: `everterra_next:pandora_emblem` (w=1) |
| `everterra_next:chests/c9/realm_3_medium` | roll 2–3: `minecraft:chorus_fruit` ×1–2 (w=5), `minecraft:ender_pearl` ×1–2 (w=5), `minecraft:amethyst_shard` ×1–2 (w=5), `minecraft:lapis_lazuli` ×1–2 (w=5); roll 1: `minecraft:echo_shard` (w=3), `minecraft:phantom_membrane` (w=3), empty |
| `everterra_next:chests/c9/realm_3_medium_gift_0_1` | roll 2–3: `minecraft:chorus_fruit` ×1–2 (w=5), `minecraft:ender_pearl` ×1–2 (w=5), `minecraft:amethyst_shard` ×1–2 (w=5), `minecraft:lapis_lazuli` ×1–2 (w=5); roll 1: `minecraft:echo_shard` (w=3), `minecraft:phantom_membrane` (w=3), empty; roll 1: `everterra_next:pandora_emblem` (w=1) |
| `everterra_next:chests/c9/realm_3_small` | roll 1–2: `minecraft:chorus_fruit` ×1–2 (w=5), `minecraft:ender_pearl` ×1–2 (w=5), `minecraft:amethyst_shard` ×1–2 (w=5), `minecraft:lapis_lazuli` ×1–2 (w=5) |
| `everterra_next:chests/c9/realm_4_great` | roll 4–5: `everterra_next:raw_nephrite` ×1–3 (w=5), `everterra_next:stormshard` ×1–3 (w=5), `minecraft:iron_ingot` ×1–3 (w=5), `minecraft:amethyst_shard` ×1–3 (w=5); roll 1: `everterra_next:polished_nephrite` ×1–2 (w=3), `everterra_next:stormshard` ×1–2 (w=3), empty |
| `everterra_next:chests/c9/realm_4_great_gift_0_1` | roll 4–5: `everterra_next:raw_nephrite` ×1–3 (w=5), `everterra_next:stormshard` ×1–3 (w=5), `minecraft:iron_ingot` ×1–3 (w=5), `minecraft:amethyst_shard` ×1–3 (w=5); roll 1: `everterra_next:polished_nephrite` ×1–2 (w=3), `everterra_next:stormshard` ×1–2 (w=3), empty; roll 1: `everterra_next:hermes_emblem` (w=1) |
| `everterra_next:chests/c9/realm_4_large` | roll 3–4: `everterra_next:raw_nephrite` ×1–3 (w=5), `everterra_next:stormshard` ×1–3 (w=5), `minecraft:iron_ingot` ×1–3 (w=5), `minecraft:amethyst_shard` ×1–3 (w=5); roll 1: `everterra_next:polished_nephrite` ×1–2 (w=3), `everterra_next:stormshard` ×1–2 (w=3), empty |
| `everterra_next:chests/c9/realm_4_large_gift_0_1` | roll 3–4: `everterra_next:raw_nephrite` ×1–3 (w=5), `everterra_next:stormshard` ×1–3 (w=5), `minecraft:iron_ingot` ×1–3 (w=5), `minecraft:amethyst_shard` ×1–3 (w=5); roll 1: `everterra_next:polished_nephrite` ×1–2 (w=3), `everterra_next:stormshard` ×1–2 (w=3), empty; roll 1: `everterra_next:hermes_emblem` (w=1) |
| `everterra_next:chests/c9/realm_4_medium` | roll 2–3: `everterra_next:raw_nephrite` ×1–2 (w=5), `everterra_next:stormshard` ×1–2 (w=5), `minecraft:iron_ingot` ×1–2 (w=5), `minecraft:amethyst_shard` ×1–2 (w=5); roll 1: `everterra_next:polished_nephrite` (w=3), `everterra_next:stormshard` (w=3), empty |
| `everterra_next:chests/c9/realm_4_medium_gift_0_1` | roll 2–3: `everterra_next:raw_nephrite` ×1–2 (w=5), `everterra_next:stormshard` ×1–2 (w=5), `minecraft:iron_ingot` ×1–2 (w=5), `minecraft:amethyst_shard` ×1–2 (w=5); roll 1: `everterra_next:polished_nephrite` (w=3), `everterra_next:stormshard` (w=3), empty; roll 1: `everterra_next:hermes_emblem` (w=1) |
| `everterra_next:chests/c9/realm_4_small` | roll 1–2: `everterra_next:raw_nephrite` ×1–2 (w=5), `everterra_next:stormshard` ×1–2 (w=5), `minecraft:iron_ingot` ×1–2 (w=5), `minecraft:amethyst_shard` ×1–2 (w=5) |
| `everterra_next:chests/c9/realm_5_great` | roll 4–5: `everterra_next:cloudjade_shard` ×1–3 (w=5), `minecraft:prismarine_crystals` ×1–3 (w=5), `minecraft:cod` ×1–3 (w=5), `minecraft:kelp` ×1–3 (w=5); roll 1: `everterra_next:cloudjade_shard` ×1–2 (w=3), `minecraft:nautilus_shell` ×1–2 (w=3), empty |
| `everterra_next:chests/c9/realm_5_great_gift_0_1` | roll 4–5: `everterra_next:cloudjade_shard` ×1–3 (w=5), `minecraft:prismarine_crystals` ×1–3 (w=5), `minecraft:cod` ×1–3 (w=5), `minecraft:kelp` ×1–3 (w=5); roll 1: `everterra_next:cloudjade_shard` ×1–2 (w=3), `minecraft:nautilus_shell` ×1–2 (w=3), empty; roll 1: `everterra_next:poseidon_seal` (w=1) |
| `everterra_next:chests/c9/realm_5_great_gift_0_3` | roll 4–5: `everterra_next:cloudjade_shard` ×1–3 (w=5), `minecraft:prismarine_crystals` ×1–3 (w=5), `minecraft:cod` ×1–3 (w=5), `minecraft:kelp` ×1–3 (w=5); roll 1: `everterra_next:cloudjade_shard` ×1–2 (w=3), `minecraft:nautilus_shell` ×1–2 (w=3), empty; roll 1: `everterra_next:poseidon_seal` (w=1); roll 1: `everterra_next:tide_seal` (w=1); roll 1: `everterra_next:aphrodite_emblem` (w=1) |
| `everterra_next:chests/c9/realm_5_great_gift_1_2` | roll 4–5: `everterra_next:cloudjade_shard` ×1–3 (w=5), `minecraft:prismarine_crystals` ×1–3 (w=5), `minecraft:cod` ×1–3 (w=5), `minecraft:kelp` ×1–3 (w=5); roll 1: `everterra_next:cloudjade_shard` ×1–2 (w=3), `minecraft:nautilus_shell` ×1–2 (w=3), empty; roll 1: `everterra_next:tide_seal` (w=1) |
| `everterra_next:chests/c9/realm_5_great_gift_1_3` | roll 4–5: `everterra_next:cloudjade_shard` ×1–3 (w=5), `minecraft:prismarine_crystals` ×1–3 (w=5), `minecraft:cod` ×1–3 (w=5), `minecraft:kelp` ×1–3 (w=5); roll 1: `everterra_next:cloudjade_shard` ×1–2 (w=3), `minecraft:nautilus_shell` ×1–2 (w=3), empty; roll 1: `everterra_next:tide_seal` (w=1); roll 1: `everterra_next:aphrodite_emblem` (w=1) |
| `everterra_next:chests/c9/realm_5_great_gift_2_3` | roll 4–5: `everterra_next:cloudjade_shard` ×1–3 (w=5), `minecraft:prismarine_crystals` ×1–3 (w=5), `minecraft:cod` ×1–3 (w=5), `minecraft:kelp` ×1–3 (w=5); roll 1: `everterra_next:cloudjade_shard` ×1–2 (w=3), `minecraft:nautilus_shell` ×1–2 (w=3), empty; roll 1: `everterra_next:aphrodite_emblem` (w=1) |
| `everterra_next:chests/c9/realm_5_large` | roll 3–4: `everterra_next:cloudjade_shard` ×1–3 (w=5), `minecraft:prismarine_crystals` ×1–3 (w=5), `minecraft:cod` ×1–3 (w=5), `minecraft:kelp` ×1–3 (w=5); roll 1: `everterra_next:cloudjade_shard` ×1–2 (w=3), `minecraft:nautilus_shell` ×1–2 (w=3), empty |
| `everterra_next:chests/c9/realm_5_large_gift_0_1` | roll 3–4: `everterra_next:cloudjade_shard` ×1–3 (w=5), `minecraft:prismarine_crystals` ×1–3 (w=5), `minecraft:cod` ×1–3 (w=5), `minecraft:kelp` ×1–3 (w=5); roll 1: `everterra_next:cloudjade_shard` ×1–2 (w=3), `minecraft:nautilus_shell` ×1–2 (w=3), empty; roll 1: `everterra_next:poseidon_seal` (w=1) |
| `everterra_next:chests/c9/realm_5_large_gift_0_3` | roll 3–4: `everterra_next:cloudjade_shard` ×1–3 (w=5), `minecraft:prismarine_crystals` ×1–3 (w=5), `minecraft:cod` ×1–3 (w=5), `minecraft:kelp` ×1–3 (w=5); roll 1: `everterra_next:cloudjade_shard` ×1–2 (w=3), `minecraft:nautilus_shell` ×1–2 (w=3), empty; roll 1: `everterra_next:poseidon_seal` (w=1); roll 1: `everterra_next:tide_seal` (w=1); roll 1: `everterra_next:aphrodite_emblem` (w=1) |
| `everterra_next:chests/c9/realm_5_large_gift_1_2` | roll 3–4: `everterra_next:cloudjade_shard` ×1–3 (w=5), `minecraft:prismarine_crystals` ×1–3 (w=5), `minecraft:cod` ×1–3 (w=5), `minecraft:kelp` ×1–3 (w=5); roll 1: `everterra_next:cloudjade_shard` ×1–2 (w=3), `minecraft:nautilus_shell` ×1–2 (w=3), empty; roll 1: `everterra_next:tide_seal` (w=1) |
| `everterra_next:chests/c9/realm_5_large_gift_1_3` | roll 3–4: `everterra_next:cloudjade_shard` ×1–3 (w=5), `minecraft:prismarine_crystals` ×1–3 (w=5), `minecraft:cod` ×1–3 (w=5), `minecraft:kelp` ×1–3 (w=5); roll 1: `everterra_next:cloudjade_shard` ×1–2 (w=3), `minecraft:nautilus_shell` ×1–2 (w=3), empty; roll 1: `everterra_next:tide_seal` (w=1); roll 1: `everterra_next:aphrodite_emblem` (w=1) |
| `everterra_next:chests/c9/realm_5_large_gift_2_3` | roll 3–4: `everterra_next:cloudjade_shard` ×1–3 (w=5), `minecraft:prismarine_crystals` ×1–3 (w=5), `minecraft:cod` ×1–3 (w=5), `minecraft:kelp` ×1–3 (w=5); roll 1: `everterra_next:cloudjade_shard` ×1–2 (w=3), `minecraft:nautilus_shell` ×1–2 (w=3), empty; roll 1: `everterra_next:aphrodite_emblem` (w=1) |
| `everterra_next:chests/c9/realm_5_medium` | roll 2–3: `everterra_next:cloudjade_shard` ×1–2 (w=5), `minecraft:prismarine_crystals` ×1–2 (w=5), `minecraft:cod` ×1–2 (w=5), `minecraft:kelp` ×1–2 (w=5); roll 1: `everterra_next:cloudjade_shard` (w=3), `minecraft:nautilus_shell` (w=3), empty |
| `everterra_next:chests/c9/realm_5_medium_gift_0_1` | roll 2–3: `everterra_next:cloudjade_shard` ×1–2 (w=5), `minecraft:prismarine_crystals` ×1–2 (w=5), `minecraft:cod` ×1–2 (w=5), `minecraft:kelp` ×1–2 (w=5); roll 1: `everterra_next:cloudjade_shard` (w=3), `minecraft:nautilus_shell` (w=3), empty; roll 1: `everterra_next:poseidon_seal` (w=1) |
| `everterra_next:chests/c9/realm_5_medium_gift_0_3` | roll 2–3: `everterra_next:cloudjade_shard` ×1–2 (w=5), `minecraft:prismarine_crystals` ×1–2 (w=5), `minecraft:cod` ×1–2 (w=5), `minecraft:kelp` ×1–2 (w=5); roll 1: `everterra_next:cloudjade_shard` (w=3), `minecraft:nautilus_shell` (w=3), empty; roll 1: `everterra_next:poseidon_seal` (w=1); roll 1: `everterra_next:tide_seal` (w=1); roll 1: `everterra_next:aphrodite_emblem` (w=1) |
| `everterra_next:chests/c9/realm_5_medium_gift_1_2` | roll 2–3: `everterra_next:cloudjade_shard` ×1–2 (w=5), `minecraft:prismarine_crystals` ×1–2 (w=5), `minecraft:cod` ×1–2 (w=5), `minecraft:kelp` ×1–2 (w=5); roll 1: `everterra_next:cloudjade_shard` (w=3), `minecraft:nautilus_shell` (w=3), empty; roll 1: `everterra_next:tide_seal` (w=1) |
| `everterra_next:chests/c9/realm_5_medium_gift_1_3` | roll 2–3: `everterra_next:cloudjade_shard` ×1–2 (w=5), `minecraft:prismarine_crystals` ×1–2 (w=5), `minecraft:cod` ×1–2 (w=5), `minecraft:kelp` ×1–2 (w=5); roll 1: `everterra_next:cloudjade_shard` (w=3), `minecraft:nautilus_shell` (w=3), empty; roll 1: `everterra_next:tide_seal` (w=1); roll 1: `everterra_next:aphrodite_emblem` (w=1) |
| `everterra_next:chests/c9/realm_5_medium_gift_2_3` | roll 2–3: `everterra_next:cloudjade_shard` ×1–2 (w=5), `minecraft:prismarine_crystals` ×1–2 (w=5), `minecraft:cod` ×1–2 (w=5), `minecraft:kelp` ×1–2 (w=5); roll 1: `everterra_next:cloudjade_shard` (w=3), `minecraft:nautilus_shell` (w=3), empty; roll 1: `everterra_next:aphrodite_emblem` (w=1) |
| `everterra_next:chests/c9/realm_5_small` | roll 1–2: `everterra_next:cloudjade_shard` ×1–2 (w=5), `minecraft:prismarine_crystals` ×1–2 (w=5), `minecraft:cod` ×1–2 (w=5), `minecraft:kelp` ×1–2 (w=5) |
| `everterra_next:chests/c9/realm_6_great` | roll 4–5: `everterra_next:aether_crystal` ×1–3 (w=5), `minecraft:gold_ingot` ×1–3 (w=5), `minecraft:quartz` ×1–3 (w=5), `minecraft:iron_ingot` ×1–3 (w=5); roll 1: `everterra_next:divine_ichor` ×1–2 (w=3), `everterra_next:adamant_ingot` ×1–2 (w=3), empty |
| `everterra_next:chests/c9/realm_6_great_gift_0_1` | roll 4–5: `everterra_next:aether_crystal` ×1–3 (w=5), `minecraft:gold_ingot` ×1–3 (w=5), `minecraft:quartz` ×1–3 (w=5), `minecraft:iron_ingot` ×1–3 (w=5); roll 1: `everterra_next:divine_ichor` ×1–2 (w=3), `everterra_next:adamant_ingot` ×1–2 (w=3), empty; roll 1: `everterra_next:zeus_seal` (w=1) |
| `everterra_next:chests/c9/realm_6_great_gift_0_6` | roll 4–5: `everterra_next:aether_crystal` ×1–3 (w=5), `minecraft:gold_ingot` ×1–3 (w=5), `minecraft:quartz` ×1–3 (w=5), `minecraft:iron_ingot` ×1–3 (w=5); roll 1: `everterra_next:divine_ichor` ×1–2 (w=3), `everterra_next:adamant_ingot` ×1–2 (w=3), empty; roll 1: `everterra_next:zeus_seal` (w=1); roll 1: `everterra_next:oath_seal` (w=1); roll 1: `everterra_next:dawn_seal` (w=1); roll 1: `everterra_next:athena_emblem` (w=1); roll 1: `everterra_next:hera_emblem` (w=1); roll 1: `everterra_next:apollo_emblem` (w=1) |
| `everterra_next:chests/c9/realm_6_great_gift_1_2` | roll 4–5: `everterra_next:aether_crystal` ×1–3 (w=5), `minecraft:gold_ingot` ×1–3 (w=5), `minecraft:quartz` ×1–3 (w=5), `minecraft:iron_ingot` ×1–3 (w=5); roll 1: `everterra_next:divine_ichor` ×1–2 (w=3), `everterra_next:adamant_ingot` ×1–2 (w=3), empty; roll 1: `everterra_next:oath_seal` (w=1) |
| `everterra_next:chests/c9/realm_6_great_gift_1_6` | roll 4–5: `everterra_next:aether_crystal` ×1–3 (w=5), `minecraft:gold_ingot` ×1–3 (w=5), `minecraft:quartz` ×1–3 (w=5), `minecraft:iron_ingot` ×1–3 (w=5); roll 1: `everterra_next:divine_ichor` ×1–2 (w=3), `everterra_next:adamant_ingot` ×1–2 (w=3), empty; roll 1: `everterra_next:oath_seal` (w=1); roll 1: `everterra_next:dawn_seal` (w=1); roll 1: `everterra_next:athena_emblem` (w=1); roll 1: `everterra_next:hera_emblem` (w=1); roll 1: `everterra_next:apollo_emblem` (w=1) |
| `everterra_next:chests/c9/realm_6_great_gift_2_3` | roll 4–5: `everterra_next:aether_crystal` ×1–3 (w=5), `minecraft:gold_ingot` ×1–3 (w=5), `minecraft:quartz` ×1–3 (w=5), `minecraft:iron_ingot` ×1–3 (w=5); roll 1: `everterra_next:divine_ichor` ×1–2 (w=3), `everterra_next:adamant_ingot` ×1–2 (w=3), empty; roll 1: `everterra_next:dawn_seal` (w=1) |
| `everterra_next:chests/c9/realm_6_great_gift_2_6` | roll 4–5: `everterra_next:aether_crystal` ×1–3 (w=5), `minecraft:gold_ingot` ×1–3 (w=5), `minecraft:quartz` ×1–3 (w=5), `minecraft:iron_ingot` ×1–3 (w=5); roll 1: `everterra_next:divine_ichor` ×1–2 (w=3), `everterra_next:adamant_ingot` ×1–2 (w=3), empty; roll 1: `everterra_next:dawn_seal` (w=1); roll 1: `everterra_next:athena_emblem` (w=1); roll 1: `everterra_next:hera_emblem` (w=1); roll 1: `everterra_next:apollo_emblem` (w=1) |
| `everterra_next:chests/c9/realm_6_great_gift_3_4` | roll 4–5: `everterra_next:aether_crystal` ×1–3 (w=5), `minecraft:gold_ingot` ×1–3 (w=5), `minecraft:quartz` ×1–3 (w=5), `minecraft:iron_ingot` ×1–3 (w=5); roll 1: `everterra_next:divine_ichor` ×1–2 (w=3), `everterra_next:adamant_ingot` ×1–2 (w=3), empty; roll 1: `everterra_next:athena_emblem` (w=1) |
| `everterra_next:chests/c9/realm_6_great_gift_3_6` | roll 4–5: `everterra_next:aether_crystal` ×1–3 (w=5), `minecraft:gold_ingot` ×1–3 (w=5), `minecraft:quartz` ×1–3 (w=5), `minecraft:iron_ingot` ×1–3 (w=5); roll 1: `everterra_next:divine_ichor` ×1–2 (w=3), `everterra_next:adamant_ingot` ×1–2 (w=3), empty; roll 1: `everterra_next:athena_emblem` (w=1); roll 1: `everterra_next:hera_emblem` (w=1); roll 1: `everterra_next:apollo_emblem` (w=1) |
| `everterra_next:chests/c9/realm_6_great_gift_4_5` | roll 4–5: `everterra_next:aether_crystal` ×1–3 (w=5), `minecraft:gold_ingot` ×1–3 (w=5), `minecraft:quartz` ×1–3 (w=5), `minecraft:iron_ingot` ×1–3 (w=5); roll 1: `everterra_next:divine_ichor` ×1–2 (w=3), `everterra_next:adamant_ingot` ×1–2 (w=3), empty; roll 1: `everterra_next:hera_emblem` (w=1) |
| `everterra_next:chests/c9/realm_6_great_gift_4_6` | roll 4–5: `everterra_next:aether_crystal` ×1–3 (w=5), `minecraft:gold_ingot` ×1–3 (w=5), `minecraft:quartz` ×1–3 (w=5), `minecraft:iron_ingot` ×1–3 (w=5); roll 1: `everterra_next:divine_ichor` ×1–2 (w=3), `everterra_next:adamant_ingot` ×1–2 (w=3), empty; roll 1: `everterra_next:hera_emblem` (w=1); roll 1: `everterra_next:apollo_emblem` (w=1) |
| `everterra_next:chests/c9/realm_6_great_gift_5_6` | roll 4–5: `everterra_next:aether_crystal` ×1–3 (w=5), `minecraft:gold_ingot` ×1–3 (w=5), `minecraft:quartz` ×1–3 (w=5), `minecraft:iron_ingot` ×1–3 (w=5); roll 1: `everterra_next:divine_ichor` ×1–2 (w=3), `everterra_next:adamant_ingot` ×1–2 (w=3), empty; roll 1: `everterra_next:apollo_emblem` (w=1) |
| `everterra_next:chests/c9/realm_6_large` | roll 3–4: `everterra_next:aether_crystal` ×1–3 (w=5), `minecraft:gold_ingot` ×1–3 (w=5), `minecraft:quartz` ×1–3 (w=5), `minecraft:iron_ingot` ×1–3 (w=5); roll 1: `everterra_next:divine_ichor` ×1–2 (w=3), `everterra_next:adamant_ingot` ×1–2 (w=3), empty |
| `everterra_next:chests/c9/realm_6_large_gift_0_1` | roll 3–4: `everterra_next:aether_crystal` ×1–3 (w=5), `minecraft:gold_ingot` ×1–3 (w=5), `minecraft:quartz` ×1–3 (w=5), `minecraft:iron_ingot` ×1–3 (w=5); roll 1: `everterra_next:divine_ichor` ×1–2 (w=3), `everterra_next:adamant_ingot` ×1–2 (w=3), empty; roll 1: `everterra_next:zeus_seal` (w=1) |
| `everterra_next:chests/c9/realm_6_large_gift_0_6` | roll 3–4: `everterra_next:aether_crystal` ×1–3 (w=5), `minecraft:gold_ingot` ×1–3 (w=5), `minecraft:quartz` ×1–3 (w=5), `minecraft:iron_ingot` ×1–3 (w=5); roll 1: `everterra_next:divine_ichor` ×1–2 (w=3), `everterra_next:adamant_ingot` ×1–2 (w=3), empty; roll 1: `everterra_next:zeus_seal` (w=1); roll 1: `everterra_next:oath_seal` (w=1); roll 1: `everterra_next:dawn_seal` (w=1); roll 1: `everterra_next:athena_emblem` (w=1); roll 1: `everterra_next:hera_emblem` (w=1); roll 1: `everterra_next:apollo_emblem` (w=1) |
| `everterra_next:chests/c9/realm_6_large_gift_1_2` | roll 3–4: `everterra_next:aether_crystal` ×1–3 (w=5), `minecraft:gold_ingot` ×1–3 (w=5), `minecraft:quartz` ×1–3 (w=5), `minecraft:iron_ingot` ×1–3 (w=5); roll 1: `everterra_next:divine_ichor` ×1–2 (w=3), `everterra_next:adamant_ingot` ×1–2 (w=3), empty; roll 1: `everterra_next:oath_seal` (w=1) |
| `everterra_next:chests/c9/realm_6_large_gift_1_6` | roll 3–4: `everterra_next:aether_crystal` ×1–3 (w=5), `minecraft:gold_ingot` ×1–3 (w=5), `minecraft:quartz` ×1–3 (w=5), `minecraft:iron_ingot` ×1–3 (w=5); roll 1: `everterra_next:divine_ichor` ×1–2 (w=3), `everterra_next:adamant_ingot` ×1–2 (w=3), empty; roll 1: `everterra_next:oath_seal` (w=1); roll 1: `everterra_next:dawn_seal` (w=1); roll 1: `everterra_next:athena_emblem` (w=1); roll 1: `everterra_next:hera_emblem` (w=1); roll 1: `everterra_next:apollo_emblem` (w=1) |
| `everterra_next:chests/c9/realm_6_large_gift_2_3` | roll 3–4: `everterra_next:aether_crystal` ×1–3 (w=5), `minecraft:gold_ingot` ×1–3 (w=5), `minecraft:quartz` ×1–3 (w=5), `minecraft:iron_ingot` ×1–3 (w=5); roll 1: `everterra_next:divine_ichor` ×1–2 (w=3), `everterra_next:adamant_ingot` ×1–2 (w=3), empty; roll 1: `everterra_next:dawn_seal` (w=1) |
| `everterra_next:chests/c9/realm_6_large_gift_2_6` | roll 3–4: `everterra_next:aether_crystal` ×1–3 (w=5), `minecraft:gold_ingot` ×1–3 (w=5), `minecraft:quartz` ×1–3 (w=5), `minecraft:iron_ingot` ×1–3 (w=5); roll 1: `everterra_next:divine_ichor` ×1–2 (w=3), `everterra_next:adamant_ingot` ×1–2 (w=3), empty; roll 1: `everterra_next:dawn_seal` (w=1); roll 1: `everterra_next:athena_emblem` (w=1); roll 1: `everterra_next:hera_emblem` (w=1); roll 1: `everterra_next:apollo_emblem` (w=1) |
| `everterra_next:chests/c9/realm_6_large_gift_3_4` | roll 3–4: `everterra_next:aether_crystal` ×1–3 (w=5), `minecraft:gold_ingot` ×1–3 (w=5), `minecraft:quartz` ×1–3 (w=5), `minecraft:iron_ingot` ×1–3 (w=5); roll 1: `everterra_next:divine_ichor` ×1–2 (w=3), `everterra_next:adamant_ingot` ×1–2 (w=3), empty; roll 1: `everterra_next:athena_emblem` (w=1) |
| `everterra_next:chests/c9/realm_6_large_gift_3_6` | roll 3–4: `everterra_next:aether_crystal` ×1–3 (w=5), `minecraft:gold_ingot` ×1–3 (w=5), `minecraft:quartz` ×1–3 (w=5), `minecraft:iron_ingot` ×1–3 (w=5); roll 1: `everterra_next:divine_ichor` ×1–2 (w=3), `everterra_next:adamant_ingot` ×1–2 (w=3), empty; roll 1: `everterra_next:athena_emblem` (w=1); roll 1: `everterra_next:hera_emblem` (w=1); roll 1: `everterra_next:apollo_emblem` (w=1) |
| `everterra_next:chests/c9/realm_6_large_gift_4_5` | roll 3–4: `everterra_next:aether_crystal` ×1–3 (w=5), `minecraft:gold_ingot` ×1–3 (w=5), `minecraft:quartz` ×1–3 (w=5), `minecraft:iron_ingot` ×1–3 (w=5); roll 1: `everterra_next:divine_ichor` ×1–2 (w=3), `everterra_next:adamant_ingot` ×1–2 (w=3), empty; roll 1: `everterra_next:hera_emblem` (w=1) |
| `everterra_next:chests/c9/realm_6_large_gift_4_6` | roll 3–4: `everterra_next:aether_crystal` ×1–3 (w=5), `minecraft:gold_ingot` ×1–3 (w=5), `minecraft:quartz` ×1–3 (w=5), `minecraft:iron_ingot` ×1–3 (w=5); roll 1: `everterra_next:divine_ichor` ×1–2 (w=3), `everterra_next:adamant_ingot` ×1–2 (w=3), empty; roll 1: `everterra_next:hera_emblem` (w=1); roll 1: `everterra_next:apollo_emblem` (w=1) |
| `everterra_next:chests/c9/realm_6_large_gift_5_6` | roll 3–4: `everterra_next:aether_crystal` ×1–3 (w=5), `minecraft:gold_ingot` ×1–3 (w=5), `minecraft:quartz` ×1–3 (w=5), `minecraft:iron_ingot` ×1–3 (w=5); roll 1: `everterra_next:divine_ichor` ×1–2 (w=3), `everterra_next:adamant_ingot` ×1–2 (w=3), empty; roll 1: `everterra_next:apollo_emblem` (w=1) |
| `everterra_next:chests/c9/realm_6_medium` | roll 2–3: `everterra_next:aether_crystal` ×1–2 (w=5), `minecraft:gold_ingot` ×1–2 (w=5), `minecraft:quartz` ×1–2 (w=5), `minecraft:iron_ingot` ×1–2 (w=5); roll 1: `everterra_next:divine_ichor` (w=3), `everterra_next:adamant_ingot` (w=3), empty |
| `everterra_next:chests/c9/realm_6_medium_gift_0_1` | roll 2–3: `everterra_next:aether_crystal` ×1–2 (w=5), `minecraft:gold_ingot` ×1–2 (w=5), `minecraft:quartz` ×1–2 (w=5), `minecraft:iron_ingot` ×1–2 (w=5); roll 1: `everterra_next:divine_ichor` (w=3), `everterra_next:adamant_ingot` (w=3), empty; roll 1: `everterra_next:zeus_seal` (w=1) |
| `everterra_next:chests/c9/realm_6_medium_gift_0_6` | roll 2–3: `everterra_next:aether_crystal` ×1–2 (w=5), `minecraft:gold_ingot` ×1–2 (w=5), `minecraft:quartz` ×1–2 (w=5), `minecraft:iron_ingot` ×1–2 (w=5); roll 1: `everterra_next:divine_ichor` (w=3), `everterra_next:adamant_ingot` (w=3), empty; roll 1: `everterra_next:zeus_seal` (w=1); roll 1: `everterra_next:oath_seal` (w=1); roll 1: `everterra_next:dawn_seal` (w=1); roll 1: `everterra_next:athena_emblem` (w=1); roll 1: `everterra_next:hera_emblem` (w=1); roll 1: `everterra_next:apollo_emblem` (w=1) |
| `everterra_next:chests/c9/realm_6_medium_gift_1_2` | roll 2–3: `everterra_next:aether_crystal` ×1–2 (w=5), `minecraft:gold_ingot` ×1–2 (w=5), `minecraft:quartz` ×1–2 (w=5), `minecraft:iron_ingot` ×1–2 (w=5); roll 1: `everterra_next:divine_ichor` (w=3), `everterra_next:adamant_ingot` (w=3), empty; roll 1: `everterra_next:oath_seal` (w=1) |
| `everterra_next:chests/c9/realm_6_medium_gift_1_6` | roll 2–3: `everterra_next:aether_crystal` ×1–2 (w=5), `minecraft:gold_ingot` ×1–2 (w=5), `minecraft:quartz` ×1–2 (w=5), `minecraft:iron_ingot` ×1–2 (w=5); roll 1: `everterra_next:divine_ichor` (w=3), `everterra_next:adamant_ingot` (w=3), empty; roll 1: `everterra_next:oath_seal` (w=1); roll 1: `everterra_next:dawn_seal` (w=1); roll 1: `everterra_next:athena_emblem` (w=1); roll 1: `everterra_next:hera_emblem` (w=1); roll 1: `everterra_next:apollo_emblem` (w=1) |
| `everterra_next:chests/c9/realm_6_medium_gift_2_3` | roll 2–3: `everterra_next:aether_crystal` ×1–2 (w=5), `minecraft:gold_ingot` ×1–2 (w=5), `minecraft:quartz` ×1–2 (w=5), `minecraft:iron_ingot` ×1–2 (w=5); roll 1: `everterra_next:divine_ichor` (w=3), `everterra_next:adamant_ingot` (w=3), empty; roll 1: `everterra_next:dawn_seal` (w=1) |
| `everterra_next:chests/c9/realm_6_medium_gift_2_6` | roll 2–3: `everterra_next:aether_crystal` ×1–2 (w=5), `minecraft:gold_ingot` ×1–2 (w=5), `minecraft:quartz` ×1–2 (w=5), `minecraft:iron_ingot` ×1–2 (w=5); roll 1: `everterra_next:divine_ichor` (w=3), `everterra_next:adamant_ingot` (w=3), empty; roll 1: `everterra_next:dawn_seal` (w=1); roll 1: `everterra_next:athena_emblem` (w=1); roll 1: `everterra_next:hera_emblem` (w=1); roll 1: `everterra_next:apollo_emblem` (w=1) |
| `everterra_next:chests/c9/realm_6_medium_gift_3_4` | roll 2–3: `everterra_next:aether_crystal` ×1–2 (w=5), `minecraft:gold_ingot` ×1–2 (w=5), `minecraft:quartz` ×1–2 (w=5), `minecraft:iron_ingot` ×1–2 (w=5); roll 1: `everterra_next:divine_ichor` (w=3), `everterra_next:adamant_ingot` (w=3), empty; roll 1: `everterra_next:athena_emblem` (w=1) |
| `everterra_next:chests/c9/realm_6_medium_gift_3_6` | roll 2–3: `everterra_next:aether_crystal` ×1–2 (w=5), `minecraft:gold_ingot` ×1–2 (w=5), `minecraft:quartz` ×1–2 (w=5), `minecraft:iron_ingot` ×1–2 (w=5); roll 1: `everterra_next:divine_ichor` (w=3), `everterra_next:adamant_ingot` (w=3), empty; roll 1: `everterra_next:athena_emblem` (w=1); roll 1: `everterra_next:hera_emblem` (w=1); roll 1: `everterra_next:apollo_emblem` (w=1) |
| `everterra_next:chests/c9/realm_6_medium_gift_4_5` | roll 2–3: `everterra_next:aether_crystal` ×1–2 (w=5), `minecraft:gold_ingot` ×1–2 (w=5), `minecraft:quartz` ×1–2 (w=5), `minecraft:iron_ingot` ×1–2 (w=5); roll 1: `everterra_next:divine_ichor` (w=3), `everterra_next:adamant_ingot` (w=3), empty; roll 1: `everterra_next:hera_emblem` (w=1) |
| `everterra_next:chests/c9/realm_6_medium_gift_4_6` | roll 2–3: `everterra_next:aether_crystal` ×1–2 (w=5), `minecraft:gold_ingot` ×1–2 (w=5), `minecraft:quartz` ×1–2 (w=5), `minecraft:iron_ingot` ×1–2 (w=5); roll 1: `everterra_next:divine_ichor` (w=3), `everterra_next:adamant_ingot` (w=3), empty; roll 1: `everterra_next:hera_emblem` (w=1); roll 1: `everterra_next:apollo_emblem` (w=1) |
| `everterra_next:chests/c9/realm_6_medium_gift_5_6` | roll 2–3: `everterra_next:aether_crystal` ×1–2 (w=5), `minecraft:gold_ingot` ×1–2 (w=5), `minecraft:quartz` ×1–2 (w=5), `minecraft:iron_ingot` ×1–2 (w=5); roll 1: `everterra_next:divine_ichor` (w=3), `everterra_next:adamant_ingot` (w=3), empty; roll 1: `everterra_next:apollo_emblem` (w=1) |
| `everterra_next:chests/c9/realm_6_small` | roll 1–2: `everterra_next:aether_crystal` ×1–2 (w=5), `minecraft:gold_ingot` ×1–2 (w=5), `minecraft:quartz` ×1–2 (w=5), `minecraft:iron_ingot` ×1–2 (w=5) |
| `everterra_next:chests/c9/realm_7_great` | roll 4–5: `minecraft:bone` ×1–3 (w=5), `minecraft:leather` ×1–3 (w=5), `minecraft:iron_ingot` ×1–3 (w=5), `minecraft:gold_ingot` ×1–3 (w=5); roll 1: `minecraft:diamond` ×1–2 (w=3), `everterra_next:divine_ichor` ×1–2 (w=3), empty |
| `everterra_next:chests/c9/realm_7_great_gift_0_1` | roll 4–5: `minecraft:bone` ×1–3 (w=5), `minecraft:leather` ×1–3 (w=5), `minecraft:iron_ingot` ×1–3 (w=5), `minecraft:gold_ingot` ×1–3 (w=5); roll 1: `minecraft:diamond` ×1–2 (w=3), `everterra_next:divine_ichor` ×1–2 (w=3), empty; roll 1: `everterra_next:ares_emblem` (w=1) |
| `everterra_next:chests/c9/realm_7_large` | roll 3–4: `minecraft:bone` ×1–3 (w=5), `minecraft:leather` ×1–3 (w=5), `minecraft:iron_ingot` ×1–3 (w=5), `minecraft:gold_ingot` ×1–3 (w=5); roll 1: `minecraft:diamond` ×1–2 (w=3), `everterra_next:divine_ichor` ×1–2 (w=3), empty |
| `everterra_next:chests/c9/realm_7_large_gift_0_1` | roll 3–4: `minecraft:bone` ×1–3 (w=5), `minecraft:leather` ×1–3 (w=5), `minecraft:iron_ingot` ×1–3 (w=5), `minecraft:gold_ingot` ×1–3 (w=5); roll 1: `minecraft:diamond` ×1–2 (w=3), `everterra_next:divine_ichor` ×1–2 (w=3), empty; roll 1: `everterra_next:ares_emblem` (w=1) |
| `everterra_next:chests/c9/realm_7_medium` | roll 2–3: `minecraft:bone` ×1–2 (w=5), `minecraft:leather` ×1–2 (w=5), `minecraft:iron_ingot` ×1–2 (w=5), `minecraft:gold_ingot` ×1–2 (w=5); roll 1: `minecraft:diamond` (w=3), `everterra_next:divine_ichor` (w=3), empty |
| `everterra_next:chests/c9/realm_7_medium_gift_0_1` | roll 2–3: `minecraft:bone` ×1–2 (w=5), `minecraft:leather` ×1–2 (w=5), `minecraft:iron_ingot` ×1–2 (w=5), `minecraft:gold_ingot` ×1–2 (w=5); roll 1: `minecraft:diamond` (w=3), `everterra_next:divine_ichor` (w=3), empty; roll 1: `everterra_next:ares_emblem` (w=1) |
| `everterra_next:chests/c9/realm_7_small` | roll 1–2: `minecraft:bone` ×1–2 (w=5), `minecraft:leather` ×1–2 (w=5), `minecraft:iron_ingot` ×1–2 (w=5), `minecraft:gold_ingot` ×1–2 (w=5) |
| `everterra_next:chests/c9/realm_8_great` | roll 4–5: `minecraft:emerald` ×1–3 (w=5), `minecraft:glow_berries` ×1–3 (w=5), `minecraft:amethyst_shard` ×1–3 (w=5), `minecraft:honey_bottle` ×1–3 (w=5); roll 1: `everterra_next:aether_crystal` ×1–2 (w=3), `minecraft:glistering_melon_slice` ×1–2 (w=3), empty |
| `everterra_next:chests/c9/realm_8_great_gift_0_1` | roll 4–5: `minecraft:emerald` ×1–3 (w=5), `minecraft:glow_berries` ×1–3 (w=5), `minecraft:amethyst_shard` ×1–3 (w=5), `minecraft:honey_bottle` ×1–3 (w=5); roll 1: `everterra_next:aether_crystal` ×1–2 (w=3), `minecraft:glistering_melon_slice` ×1–2 (w=3), empty; roll 1: `everterra_next:artemis_emblem` (w=1) |
| `everterra_next:chests/c9/realm_8_great_gift_0_2` | roll 4–5: `minecraft:emerald` ×1–3 (w=5), `minecraft:glow_berries` ×1–3 (w=5), `minecraft:amethyst_shard` ×1–3 (w=5), `minecraft:honey_bottle` ×1–3 (w=5); roll 1: `everterra_next:aether_crystal` ×1–2 (w=3), `minecraft:glistering_melon_slice` ×1–2 (w=3), empty; roll 1: `everterra_next:artemis_emblem` (w=1); roll 1: `everterra_next:dionysus_emblem` (w=1) |
| `everterra_next:chests/c9/realm_8_great_gift_1_2` | roll 4–5: `minecraft:emerald` ×1–3 (w=5), `minecraft:glow_berries` ×1–3 (w=5), `minecraft:amethyst_shard` ×1–3 (w=5), `minecraft:honey_bottle` ×1–3 (w=5); roll 1: `everterra_next:aether_crystal` ×1–2 (w=3), `minecraft:glistering_melon_slice` ×1–2 (w=3), empty; roll 1: `everterra_next:dionysus_emblem` (w=1) |
| `everterra_next:chests/c9/realm_8_large` | roll 3–4: `minecraft:emerald` ×1–3 (w=5), `minecraft:glow_berries` ×1–3 (w=5), `minecraft:amethyst_shard` ×1–3 (w=5), `minecraft:honey_bottle` ×1–3 (w=5); roll 1: `everterra_next:aether_crystal` ×1–2 (w=3), `minecraft:glistering_melon_slice` ×1–2 (w=3), empty |
| `everterra_next:chests/c9/realm_8_large_gift_0_1` | roll 3–4: `minecraft:emerald` ×1–3 (w=5), `minecraft:glow_berries` ×1–3 (w=5), `minecraft:amethyst_shard` ×1–3 (w=5), `minecraft:honey_bottle` ×1–3 (w=5); roll 1: `everterra_next:aether_crystal` ×1–2 (w=3), `minecraft:glistering_melon_slice` ×1–2 (w=3), empty; roll 1: `everterra_next:artemis_emblem` (w=1) |
| `everterra_next:chests/c9/realm_8_large_gift_0_2` | roll 3–4: `minecraft:emerald` ×1–3 (w=5), `minecraft:glow_berries` ×1–3 (w=5), `minecraft:amethyst_shard` ×1–3 (w=5), `minecraft:honey_bottle` ×1–3 (w=5); roll 1: `everterra_next:aether_crystal` ×1–2 (w=3), `minecraft:glistering_melon_slice` ×1–2 (w=3), empty; roll 1: `everterra_next:artemis_emblem` (w=1); roll 1: `everterra_next:dionysus_emblem` (w=1) |
| `everterra_next:chests/c9/realm_8_large_gift_1_2` | roll 3–4: `minecraft:emerald` ×1–3 (w=5), `minecraft:glow_berries` ×1–3 (w=5), `minecraft:amethyst_shard` ×1–3 (w=5), `minecraft:honey_bottle` ×1–3 (w=5); roll 1: `everterra_next:aether_crystal` ×1–2 (w=3), `minecraft:glistering_melon_slice` ×1–2 (w=3), empty; roll 1: `everterra_next:dionysus_emblem` (w=1) |
| `everterra_next:chests/c9/realm_8_medium` | roll 2–3: `minecraft:emerald` ×1–2 (w=5), `minecraft:glow_berries` ×1–2 (w=5), `minecraft:amethyst_shard` ×1–2 (w=5), `minecraft:honey_bottle` ×1–2 (w=5); roll 1: `everterra_next:aether_crystal` (w=3), `minecraft:glistering_melon_slice` (w=3), empty |
| `everterra_next:chests/c9/realm_8_medium_gift_0_1` | roll 2–3: `minecraft:emerald` ×1–2 (w=5), `minecraft:glow_berries` ×1–2 (w=5), `minecraft:amethyst_shard` ×1–2 (w=5), `minecraft:honey_bottle` ×1–2 (w=5); roll 1: `everterra_next:aether_crystal` (w=3), `minecraft:glistering_melon_slice` (w=3), empty; roll 1: `everterra_next:artemis_emblem` (w=1) |
| `everterra_next:chests/c9/realm_8_medium_gift_0_2` | roll 2–3: `minecraft:emerald` ×1–2 (w=5), `minecraft:glow_berries` ×1–2 (w=5), `minecraft:amethyst_shard` ×1–2 (w=5), `minecraft:honey_bottle` ×1–2 (w=5); roll 1: `everterra_next:aether_crystal` (w=3), `minecraft:glistering_melon_slice` (w=3), empty; roll 1: `everterra_next:artemis_emblem` (w=1); roll 1: `everterra_next:dionysus_emblem` (w=1) |
| `everterra_next:chests/c9/realm_8_medium_gift_1_2` | roll 2–3: `minecraft:emerald` ×1–2 (w=5), `minecraft:glow_berries` ×1–2 (w=5), `minecraft:amethyst_shard` ×1–2 (w=5), `minecraft:honey_bottle` ×1–2 (w=5); roll 1: `everterra_next:aether_crystal` (w=3), `minecraft:glistering_melon_slice` (w=3), empty; roll 1: `everterra_next:dionysus_emblem` (w=1) |
| `everterra_next:chests/c9/realm_8_small` | roll 1–2: `minecraft:emerald` ×1–2 (w=5), `minecraft:glow_berries` ×1–2 (w=5), `minecraft:amethyst_shard` ×1–2 (w=5), `minecraft:honey_bottle` ×1–2 (w=5) |
| `everterra_next:chests/c9/realm_9_great` | roll 4–5: `minecraft:amethyst_shard` ×1–3 (w=5), `minecraft:gold_ingot` ×1–3 (w=5), `everterra_next:aether_crystal` ×1–3 (w=5), `minecraft:echo_shard` ×1–3 (w=5); roll 1: `everterra_next:adamant_ingot` ×1–2 (w=3), `minecraft:diamond` ×1–2 (w=3), empty |
| `everterra_next:chests/c9/realm_9_great_gift_0_1` | roll 4–5: `minecraft:amethyst_shard` ×1–3 (w=5), `minecraft:gold_ingot` ×1–3 (w=5), `everterra_next:aether_crystal` ×1–3 (w=5), `minecraft:echo_shard` ×1–3 (w=5); roll 1: `everterra_next:adamant_ingot` ×1–2 (w=3), `minecraft:diamond` ×1–2 (w=3), empty; roll 1: `everterra_next:ananke_emblem` (w=1) |
| `everterra_next:chests/c9/realm_9_large` | roll 3–4: `minecraft:amethyst_shard` ×1–3 (w=5), `minecraft:gold_ingot` ×1–3 (w=5), `everterra_next:aether_crystal` ×1–3 (w=5), `minecraft:echo_shard` ×1–3 (w=5); roll 1: `everterra_next:adamant_ingot` ×1–2 (w=3), `minecraft:diamond` ×1–2 (w=3), empty |
| `everterra_next:chests/c9/realm_9_large_gift_0_1` | roll 3–4: `minecraft:amethyst_shard` ×1–3 (w=5), `minecraft:gold_ingot` ×1–3 (w=5), `everterra_next:aether_crystal` ×1–3 (w=5), `minecraft:echo_shard` ×1–3 (w=5); roll 1: `everterra_next:adamant_ingot` ×1–2 (w=3), `minecraft:diamond` ×1–2 (w=3), empty; roll 1: `everterra_next:ananke_emblem` (w=1) |
| `everterra_next:chests/c9/realm_9_medium` | roll 2–3: `minecraft:amethyst_shard` ×1–2 (w=5), `minecraft:gold_ingot` ×1–2 (w=5), `everterra_next:aether_crystal` ×1–2 (w=5), `minecraft:echo_shard` ×1–2 (w=5); roll 1: `everterra_next:adamant_ingot` (w=3), `minecraft:diamond` (w=3), empty |
| `everterra_next:chests/c9/realm_9_medium_gift_0_1` | roll 2–3: `minecraft:amethyst_shard` ×1–2 (w=5), `minecraft:gold_ingot` ×1–2 (w=5), `everterra_next:aether_crystal` ×1–2 (w=5), `minecraft:echo_shard` ×1–2 (w=5); roll 1: `everterra_next:adamant_ingot` (w=3), `minecraft:diamond` (w=3), empty; roll 1: `everterra_next:ananke_emblem` (w=1) |
| `everterra_next:chests/c9/realm_9_small` | roll 1–2: `minecraft:amethyst_shard` ×1–2 (w=5), `minecraft:gold_ingot` ×1–2 (w=5), `everterra_next:aether_crystal` ×1–2 (w=5), `minecraft:echo_shard` ×1–2 (w=5) |
| `everterra_next:chests/elysium_hero_temple` | roll 2–4: `minecraft:gold_nugget` (w=12), `minecraft:wheat` (w=12), `minecraft:bread` (w=12), `minecraft:honey_bottle` (w=12), `minecraft:golden_apple` (w=2) |
| `everterra_next:chests/elysium_memorial` | roll 2–4: `minecraft:gold_nugget` (w=12), `minecraft:wheat` (w=12), `minecraft:bread` (w=12), `minecraft:honey_bottle` (w=12), `minecraft:golden_apple` (w=2) |
| `everterra_next:chests/elysium_wind_colonnade` | roll 2–4: `minecraft:gold_nugget` (w=12), `minecraft:wheat` (w=12), `minecraft:bread` (w=12), `minecraft:honey_bottle` (w=12), `minecraft:golden_apple` (w=2) |
| `everterra_next:chests/fangzhang_skywatch` | roll 4–5: `minecraft:gold_nugget` ×2–10 (w=10), `minecraft:amethyst_shard` ×1–4 (w=8), `minecraft:bread` ×1–4 (w=10), `minecraft:paper` ×2–6 (w=8), `everterra_next:cloudjade_shard` ×1–3 (w=7), `minecraft:iron_ingot` ×1–4 (w=6), `minecraft:spyglass` (w=2), `minecraft:iron_ingot` ×2–5 (w=8); roll 1: empty, `minecraft:golden_apple` (w=3), `minecraft:diamond` (w=2), `minecraft:nautilus_shell` (w=3), `everterra_next:cloudjade_shard` ×2–4 (w=5) |
| `everterra_next:chests/olympus_apollo` | roll 2–4: `minecraft:gold_ingot` ×1–3 (w=8), `minecraft:iron_ingot` ×2–5 (w=12), `minecraft:amethyst_shard` ×2–4 (w=9), `minecraft:quartz` ×2–6 (w=9); roll 1: `minecraft:golden_apple` ×1–1 (w=1); roll 1: `everterra_next:dawn_seal`; roll 1: `everterra_next:apollo_emblem`; roll 1: `everterra_next:hermes_emblem` |
| `everterra_next:chests/olympus_athena` | roll 2–4: `minecraft:gold_ingot` ×1–3 (w=8), `minecraft:iron_ingot` ×2–5 (w=12), `minecraft:amethyst_shard` ×2–4 (w=9), `minecraft:quartz` ×2–6 (w=9); roll 1: `minecraft:golden_apple` ×1–1 (w=1); roll 1: `everterra_next:oath_seal`; roll 1: `everterra_next:athena_emblem`; roll 1: `everterra_next:athena_emblem` |
| `everterra_next:chests/olympus_chaos` | roll 2–4: `minecraft:gold_ingot` ×1–3 (w=8), `minecraft:iron_ingot` ×2–5 (w=12), `minecraft:amethyst_shard` ×2–4 (w=9), `minecraft:quartz` ×2–6 (w=9); roll 1: `minecraft:diamond` ×1–2 (w=1); roll 1: `everterra_next:ananke_emblem` |
| `everterra_next:chests/olympus_chronos` | roll 2–4: `minecraft:gold_ingot` ×1–3 (w=8), `minecraft:iron_ingot` ×2–5 (w=12), `minecraft:amethyst_shard` ×2–4 (w=9), `minecraft:quartz` ×2–6 (w=9); roll 1: `minecraft:gold_ingot` ×3–6 (w=1) |
| `everterra_next:chests/olympus_cronus` | roll 2–4: `minecraft:gold_ingot` ×1–3 (w=8), `minecraft:iron_ingot` ×2–5 (w=12), `minecraft:amethyst_shard` ×2–4 (w=9), `minecraft:quartz` ×2–6 (w=9); roll 1: `minecraft:gold_ingot` ×3–6 (w=1) |
| `everterra_next:chests/olympus_hera` | roll 2–4: `minecraft:gold_ingot` ×1–3 (w=8), `minecraft:iron_ingot` ×2–5 (w=12), `minecraft:amethyst_shard` ×2–4 (w=9), `minecraft:quartz` ×2–6 (w=9); roll 1: `minecraft:golden_apple` ×1–1 (w=1); roll 1: `everterra_next:hera_emblem`; roll 1: `everterra_next:hestia_emblem` |
| `everterra_next:chests/olympus_materials` | roll 2–4: `minecraft:gold_ingot` ×1–3 (w=8), `minecraft:iron_ingot` ×2–5 (w=12), `minecraft:amethyst_shard` ×2–4 (w=9), `minecraft:quartz` ×2–6 (w=9); roll 1: `everterra_next:divine_ichor` ×2–3 |
| `everterra_next:chests/olympus_pantheon` | roll 2–4: `minecraft:gold_ingot` ×1–3 (w=8), `minecraft:iron_ingot` ×2–5 (w=12), `minecraft:amethyst_shard` ×2–4 (w=9), `minecraft:quartz` ×2–6 (w=9); roll 1: `minecraft:golden_apple` ×1–1 (w=1); roll 1: `everterra_next:zeus_seal` ×2; roll 1: `everterra_next:hades_seal` ×2; roll 1: `everterra_next:ares_emblem`; roll 1: `everterra_next:artemis_emblem`; roll 1: `everterra_next:aphrodite_emblem`; roll 1: `everterra_next:demeter_emblem`; roll 1: `everterra_next:dionysus_emblem`; roll 1: `everterra_next:pandora_emblem`; roll 1: `everterra_next:hephaestus_emblem`; roll 1: `everterra_next:hephaestus_emblem` |
| `everterra_next:chests/olympus_poseidon` | roll 2–4: `minecraft:gold_ingot` ×1–3 (w=8), `minecraft:iron_ingot` ×2–5 (w=12), `minecraft:amethyst_shard` ×2–4 (w=9), `minecraft:quartz` ×2–6 (w=9); roll 1: `minecraft:golden_apple` ×1–1 (w=1); roll 1: `everterra_next:poseidon_seal` ×2; roll 1: `everterra_next:tide_seal` |
| `everterra_next:chests/penglai_hermitage` | roll 2–4: `minecraft:gold_nugget` ×2–10 (w=10), `minecraft:amethyst_shard` ×1–4 (w=8), `minecraft:bread` ×1–4 (w=10), `minecraft:paper` ×2–6 (w=8), `everterra_next:cloudjade_shard` ×1–3 (w=7), `minecraft:iron_ingot` ×1–4 (w=6), `minecraft:gold_ingot` ×1–2 (w=4), `minecraft:copper_ingot` ×2–5 (w=7); roll 1: empty, `minecraft:golden_apple` (w=1), `minecraft:diamond` (w=1), `minecraft:nautilus_shell` (w=2) |
| `everterra_next:chests/penglai_palace` | roll 4–6: `minecraft:gold_nugget` ×2–10 (w=10), `minecraft:amethyst_shard` ×1–4 (w=8), `minecraft:bread` ×1–4 (w=10), `minecraft:paper` ×2–6 (w=8), `everterra_next:cloudjade_shard` ×1–3 (w=7), `minecraft:iron_ingot` ×1–4 (w=6), `minecraft:gold_ingot` ×1–3 (w=7), `minecraft:lapis_lazuli` ×2–6 (w=6); roll 1: empty, `minecraft:golden_apple` (w=3), `minecraft:diamond` (w=2), `minecraft:nautilus_shell` (w=3), `everterra_next:cloudjade_shard` ×2–4 (w=5) |
| `everterra_next:chests/penglai_sunken_reliquary` | roll 3–5: `minecraft:prismarine_shard` ×1–5 (w=10), `minecraft:prismarine_crystals` ×1–4 (w=8), `minecraft:gold_nugget` ×3–10 (w=8), `minecraft:nautilus_shell` (w=3), `everterra_next:cloudjade_shard` ×1–3 (w=6), `minecraft:iron_ingot` ×1–3 (w=5); roll 1: empty, `minecraft:heart_of_the_sea` (w=1), `minecraft:diamond` (w=2), `minecraft:golden_apple` (w=2) |
| `everterra_next:chests/penglai_watchtower` | roll 2–4: `minecraft:gold_nugget` ×2–10 (w=10), `minecraft:amethyst_shard` ×1–4 (w=8), `minecraft:bread` ×1–4 (w=10), `minecraft:paper` ×2–6 (w=8), `everterra_next:cloudjade_shard` ×1–3 (w=7), `minecraft:iron_ingot` ×1–4 (w=6), `minecraft:spyglass` (w=2), `minecraft:arrow` ×4–12 (w=8); roll 1: empty, `minecraft:iron_ingot` ×1–3 (w=3), `minecraft:gold_ingot` (w=2) |
| `everterra_next:chests/penglai_way_shrine` | roll 2–4: `minecraft:amethyst_shard` ×1–3 (w=8), `minecraft:gold_nugget` ×2–7 (w=7), `minecraft:glass_bottle` ×1–3 (w=5), `everterra_next:cloudjade_shard` ×1–2 (w=7), `minecraft:sweet_berries` ×2–5 (w=6); roll 1: empty, `minecraft:golden_apple` (w=1), `minecraft:gold_ingot` (w=3) |
| `everterra_next:chests/penglai_waygate` | roll 2–4: `minecraft:bread` ×1–4 (w=12), `minecraft:torch` ×2–8 (w=12), `minecraft:gold_nugget` ×2–6 (w=7), `minecraft:paper` ×1–5 (w=10), `everterra_next:cloudjade_shard` (w=3) |
| `everterra_next:chests/tartarus_ash_obelisk` | roll 2–4: `minecraft:copper_ingot` (w=12), `minecraft:iron_ingot` (w=12), `minecraft:obsidian` (w=12), `minecraft:gold_ingot` (w=12), `minecraft:diamond` (w=2) |
| `everterra_next:chests/tartarus_bronze_gate` | roll 2–4: `minecraft:copper_ingot` (w=12), `minecraft:iron_ingot` (w=12), `minecraft:obsidian` (w=12), `minecraft:gold_ingot` (w=12), `minecraft:diamond` (w=2) |
| `everterra_next:chests/tartarus_titan_vault` | roll 2–4: `minecraft:copper_ingot` (w=12), `minecraft:iron_ingot` (w=12), `minecraft:obsidian` (w=12), `minecraft:gold_ingot` (w=12), `minecraft:diamond` (w=2) |
| `everterra_next:chests/yggdrasil_hvergelmir_hall` | roll 2–4: `minecraft:iron_ingot` (w=10), `minecraft:amethyst_shard` (w=10), `minecraft:honey_bottle` (w=10), `minecraft:gold_ingot` (w=10), `minecraft:enchanted_book` (w=2) |
| `everterra_next:chests/yggdrasil_mimir_well` | roll 2–4: `minecraft:iron_ingot` (w=10), `minecraft:amethyst_shard` (w=10), `minecraft:honey_bottle` (w=10), `minecraft:gold_ingot` (w=10), `minecraft:enchanted_book` (w=2) |
| `everterra_next:chests/yggdrasil_urd_shrine` | roll 2–4: `minecraft:iron_ingot` (w=10), `minecraft:amethyst_shard` (w=10), `minecraft:honey_bottle` (w=10), `minecraft:gold_ingot` (w=10), `minecraft:enchanted_book` (w=2) |
| `everterra_next:chests/yingzhou_moon_pavilion` | roll 3–5: `minecraft:gold_nugget` ×2–10 (w=10), `minecraft:amethyst_shard` ×1–4 (w=8), `minecraft:bread` ×1–4 (w=10), `minecraft:paper` ×2–6 (w=8), `everterra_next:cloudjade_shard` ×1–3 (w=7), `minecraft:iron_ingot` ×1–4 (w=6), `minecraft:glow_ink_sac` ×1–3 (w=5), `minecraft:prismarine_crystals` ×1–3 (w=4); roll 1: empty, `minecraft:golden_apple` (w=3), `minecraft:diamond` (w=2), `minecraft:nautilus_shell` (w=3), `everterra_next:cloudjade_shard` ×2–4 (w=5) |

## Mob

| Bảng loot (namespace/path) | Pools — số roll và vật phẩm có thể nhận |
|---|---|
| `everterra_c9:entities/briar_mantis` | roll 1: `minecraft:string` |
| `everterra_c9:entities/cinder_newt` | roll 1: `minecraft:magma_cream` |
| `everterra_c9:entities/ferry_warden` | roll 1: `minecraft:bone` |
| `everterra_c9:entities/rift_mite` | roll 1: `minecraft:amethyst_shard` |
| `everterra_c9:entities/rime_ram` | roll 1: `minecraft:white_wool` |
| `everterra_c9:entities/star_jackal` | roll 1: `minecraft:glowstone_dust` |
| `everterra_c9:entities/sun_hoplite` | roll 1: `minecraft:copper_ingot` |
| `everterra_c9:entities/thorn_hound` | roll 1: `minecraft:leather` |
| `everterra_c9:entities/tide_skate` | roll 1: `minecraft:prismarine_shard` |
| `everterra_c9:entities/tusk_boar` | roll 1: `minecraft:porkchop` |

## Block

| Bảng loot (namespace/path) | Pools — số roll và vật phẩm có thể nhận |
|---|---|
| `everterra_c9:blocks/astral_earth` | roll 1: `everterra_c9:astral_earth` |
| `everterra_c9:blocks/astral_frieze` | roll 1: `everterra_c9:astral_frieze` |
| `everterra_c9:blocks/astral_lantern` | roll 1: `everterra_c9:astral_lantern` |
| `everterra_c9:blocks/astral_masonry` | roll 1: `everterra_c9:astral_masonry` |
| `everterra_c9:blocks/astral_skystone` | roll 1: `everterra_c9:astral_skystone` |
| `everterra_c9:blocks/astral_strata` | roll 1: `everterra_c9:astral_strata` |
| `everterra_c9:blocks/cinder_earth` | roll 1: `everterra_c9:cinder_earth` |
| `everterra_c9:blocks/cinder_frieze` | roll 1: `everterra_c9:cinder_frieze` |
| `everterra_c9:blocks/cinder_lantern` | roll 1: `everterra_c9:cinder_lantern` |
| `everterra_c9:blocks/cinder_masonry` | roll 1: `everterra_c9:cinder_masonry` |
| `everterra_c9:blocks/cinder_skystone` | roll 1: `everterra_c9:cinder_skystone` |
| `everterra_c9:blocks/cinder_strata` | roll 1: `everterra_c9:cinder_strata` |
| `everterra_c9:blocks/kunlun_earth` | roll 1: `everterra_c9:kunlun_earth` |
| `everterra_c9:blocks/kunlun_frieze` | roll 1: `everterra_c9:kunlun_frieze` |
| `everterra_c9:blocks/kunlun_lantern` | roll 1: `everterra_c9:kunlun_lantern` |
| `everterra_c9:blocks/kunlun_masonry` | roll 1: `everterra_c9:kunlun_masonry` |
| `everterra_c9:blocks/kunlun_skystone` | roll 1: `everterra_c9:kunlun_skystone` |
| `everterra_c9:blocks/kunlun_strata` | roll 1: `everterra_c9:kunlun_strata` |
| `everterra_c9:blocks/lagoon_earth` | roll 1: `everterra_c9:lagoon_earth` |
| `everterra_c9:blocks/lagoon_frieze` | roll 1: `everterra_c9:lagoon_frieze` |
| `everterra_c9:blocks/lagoon_lantern` | roll 1: `everterra_c9:lagoon_lantern` |
| `everterra_c9:blocks/lagoon_masonry` | roll 1: `everterra_c9:lagoon_masonry` |
| `everterra_c9:blocks/lagoon_skystone` | roll 1: `everterra_c9:lagoon_skystone` |
| `everterra_c9:blocks/lagoon_strata` | roll 1: `everterra_c9:lagoon_strata` |
| `everterra_c9:blocks/meadow_earth` | roll 1: `everterra_c9:meadow_earth` |
| `everterra_c9:blocks/meadow_frieze` | roll 1: `everterra_c9:meadow_frieze` |
| `everterra_c9:blocks/meadow_lantern` | roll 1: `everterra_c9:meadow_lantern` |
| `everterra_c9:blocks/meadow_masonry` | roll 1: `everterra_c9:meadow_masonry` |
| `everterra_c9:blocks/meadow_skystone` | roll 1: `everterra_c9:meadow_skystone` |
| `everterra_c9:blocks/meadow_strata` | roll 1: `everterra_c9:meadow_strata` |
| `everterra_c9:blocks/olympian_earth` | roll 1: `everterra_c9:olympian_earth` |
| `everterra_c9:blocks/olympian_frieze` | roll 1: `everterra_c9:olympian_frieze` |
| `everterra_c9:blocks/olympian_lantern` | roll 1: `everterra_c9:olympian_lantern` |
| `everterra_c9:blocks/olympian_masonry` | roll 1: `everterra_c9:olympian_masonry` |
| `everterra_c9:blocks/olympian_skystone` | roll 1: `everterra_c9:olympian_skystone` |
| `everterra_c9:blocks/olympian_strata` | roll 1: `everterra_c9:olympian_strata` |
| `everterra_c9:blocks/rift_earth` | roll 1: `everterra_c9:rift_earth` |
| `everterra_c9:blocks/rift_frieze` | roll 1: `everterra_c9:rift_frieze` |
| `everterra_c9:blocks/rift_lantern` | roll 1: `everterra_c9:rift_lantern` |
| `everterra_c9:blocks/rift_masonry` | roll 1: `everterra_c9:rift_masonry` |
| `everterra_c9:blocks/rift_skystone` | roll 1: `everterra_c9:rift_skystone` |
| `everterra_c9:blocks/rift_strata` | roll 1: `everterra_c9:rift_strata` |
| `everterra_c9:blocks/sakura_earth` | roll 1: `everterra_c9:sakura_earth` |
| `everterra_c9:blocks/sakura_frieze` | roll 1: `everterra_c9:sakura_frieze` |
| `everterra_c9:blocks/sakura_lantern` | roll 1: `everterra_c9:sakura_lantern` |
| `everterra_c9:blocks/sakura_masonry` | roll 1: `everterra_c9:sakura_masonry` |
| `everterra_c9:blocks/sakura_skystone` | roll 1: `everterra_c9:sakura_skystone` |
| `everterra_c9:blocks/sakura_strata` | roll 1: `everterra_c9:sakura_strata` |
| `everterra_c9:blocks/shanhai_earth` | roll 1: `everterra_c9:shanhai_earth` |
| `everterra_c9:blocks/shanhai_frieze` | roll 1: `everterra_c9:shanhai_frieze` |
| `everterra_c9:blocks/shanhai_lantern` | roll 1: `everterra_c9:shanhai_lantern` |
| `everterra_c9:blocks/shanhai_masonry` | roll 1: `everterra_c9:shanhai_masonry` |
| `everterra_c9:blocks/shanhai_skystone` | roll 1: `everterra_c9:shanhai_skystone` |
| `everterra_c9:blocks/shanhai_strata` | roll 1: `everterra_c9:shanhai_strata` |
| `everterra_c9:blocks/umbra_earth` | roll 1: `everterra_c9:umbra_earth` |
| `everterra_c9:blocks/umbra_frieze` | roll 1: `everterra_c9:umbra_frieze` |
| `everterra_c9:blocks/umbra_lantern` | roll 1: `everterra_c9:umbra_lantern` |
| `everterra_c9:blocks/umbra_masonry` | roll 1: `everterra_c9:umbra_masonry` |
| `everterra_c9:blocks/umbra_skystone` | roll 1: `everterra_c9:umbra_skystone` |
| `everterra_c9:blocks/umbra_strata` | roll 1: `everterra_c9:umbra_strata` |
| `everterra_next:blocks/aether_crystal_ore` | roll 1: alternatives(`everterra_next:aether_crystal_ore` [điều kiện], `everterra_next:aether_crystal`) |
| `everterra_next:blocks/altar_of_succession` | roll 1: `everterra_next:altar_of_succession` |
| `everterra_next:blocks/altar_of_the_first_gap` | roll 1: `everterra_next:altar_of_the_first_gap` |
| `everterra_next:blocks/cloudjade_block` | roll 1: `everterra_next:cloudjade_block` |
| `everterra_next:blocks/cloudjade_ore` | roll 1: alternatives(`everterra_next:cloudjade_ore` [điều kiện], `everterra_next:cloudjade_shard`) |
| `everterra_next:blocks/deepslate_nephrite_ore` | roll 1: alternatives(`everterra_next:deepslate_nephrite_ore` [điều kiện], `everterra_next:raw_nephrite`) |
| `everterra_next:blocks/engineered_span` | roll 1: `everterra_next:engineered_span` |
| `everterra_next:blocks/nephrite_block` | roll 1: `everterra_next:nephrite_block` |
| `everterra_next:blocks/nephrite_ore` | roll 1: alternatives(`everterra_next:nephrite_ore` [điều kiện], `everterra_next:raw_nephrite`) |
| `everterra_next:blocks/sanctuary_altar` | roll 1: `everterra_next:sanctuary_altar` |
| `everterra_next:blocks/stormvein_ore` | roll 1: alternatives(`everterra_next:stormvein_ore` [điều kiện], `everterra_next:stormshard`) |

## Tên và ID item/block từ language và model

| ID | Tên tiếng Anh |
|---|---|
| `everterra_c9:astral_earth` | Astral Earth |
| `everterra_c9:astral_frieze` | Astral Star Frieze |
| `everterra_c9:astral_lantern` | Astral Lantern |
| `everterra_c9:astral_masonry` | Astral Masonry |
| `everterra_c9:astral_skystone` | Astral Skystone |
| `everterra_c9:astral_strata` | Astral Strata |
| `everterra_c9:cinder_earth` | Cinder Earth |
| `everterra_c9:cinder_frieze` | Cinder Kiln Frieze |
| `everterra_c9:cinder_lantern` | Cinder Lantern |
| `everterra_c9:cinder_masonry` | Cinder Masonry |
| `everterra_c9:cinder_skystone` | Cinder Skystone |
| `everterra_c9:cinder_strata` | Cinder Strata |
| `everterra_c9:kunlun_earth` | Kunlun Earth |
| `everterra_c9:kunlun_frieze` | Kunlun Cloud Frieze |
| `everterra_c9:kunlun_lantern` | Kunlun Lantern |
| `everterra_c9:kunlun_masonry` | Kunlun Masonry |
| `everterra_c9:kunlun_skystone` | Kunlun Skystone |
| `everterra_c9:kunlun_strata` | Kunlun Strata |
| `everterra_c9:lagoon_earth` | Lagoon Earth |
| `everterra_c9:lagoon_frieze` | Penglai Tide Frieze |
| `everterra_c9:lagoon_lantern` | Lagoon Lantern |
| `everterra_c9:lagoon_masonry` | Lagoon Masonry |
| `everterra_c9:lagoon_skystone` | Lagoon Skystone |
| `everterra_c9:lagoon_strata` | Lagoon Strata |
| `everterra_c9:meadow_earth` | Meadow Earth |
| `everterra_c9:meadow_frieze` | Midgard Timber Frieze |
| `everterra_c9:meadow_lantern` | Meadow Lantern |
| `everterra_c9:meadow_masonry` | Meadow Masonry |
| `everterra_c9:meadow_skystone` | Meadow Skystone |
| `everterra_c9:meadow_strata` | Meadow Strata |
| `everterra_c9:olympian_earth` | Olympian Earth |
| `everterra_c9:olympian_frieze` | Olympian Key Frieze |
| `everterra_c9:olympian_lantern` | Olympian Lantern |
| `everterra_c9:olympian_masonry` | Olympian Masonry |
| `everterra_c9:olympian_skystone` | Olympian Skystone |
| `everterra_c9:olympian_strata` | Olympian Strata |
| `everterra_c9:rift_earth` | Rift Earth |
| `everterra_c9:rift_frieze` | Taixu Rift Frieze |
| `everterra_c9:rift_lantern` | Rift Lantern |
| `everterra_c9:rift_masonry` | Rift Masonry |
| `everterra_c9:rift_skystone` | Rift Skystone |
| `everterra_c9:rift_strata` | Rift Strata |
| `everterra_c9:sakura_earth` | Sakura Earth |
| `everterra_c9:sakura_frieze` | Sakura Crest Frieze |
| `everterra_c9:sakura_lantern` | Sakura Lantern |
| `everterra_c9:sakura_masonry` | Sakura Masonry |
| `everterra_c9:sakura_skystone` | Sakura Skystone |
| `everterra_c9:sakura_strata` | Sakura Strata |
| `everterra_c9:shanhai_earth` | Shanhai Earth |
| `everterra_c9:shanhai_frieze` | Shanhai Fang Frieze |
| `everterra_c9:shanhai_lantern` | Shanhai Lantern |
| `everterra_c9:shanhai_masonry` | Shanhai Masonry |
| `everterra_c9:shanhai_skystone` | Shanhai Skystone |
| `everterra_c9:shanhai_strata` | Shanhai Strata |
| `everterra_c9:umbra_earth` | Umbra Earth |
| `everterra_c9:umbra_frieze` | Umbra Sepulchre Frieze |
| `everterra_c9:umbra_lantern` | Umbra Lantern |
| `everterra_c9:umbra_masonry` | Umbra Masonry |
| `everterra_c9:umbra_skystone` | Umbra Skystone |
| `everterra_c9:umbra_strata` | Umbra Strata |
| `everterra_next:abyssal_pearl` | Abyssal Pearl |
| `everterra_next:adamant_ingot` | Adamant Ingot |
| `everterra_next:aegis_mantle` | Aegis Mantle |
| `everterra_next:aether_crystal` | Aether Crystal |
| `everterra_next:aether_crystal_ore` | Aether Crystal Ore |
| `everterra_next:altar_of_succession` | Altar of Eternity |
| `everterra_next:altar_of_the_first_gap` | Altar of the First Gap |
| `everterra_next:ananke_emblem` | Ananke Emblem |
| `everterra_next:aphrodite_emblem` | Aphrodite Emblem |
| `everterra_next:apollo_emblem` | Apollo Emblem |
| `everterra_next:ares_emblem` | Ares Emblem |
| `everterra_next:artemis_emblem` | Artemis Emblem |
| `everterra_next:athena_emblem` | Athena Emblem |
| `everterra_next:cestus_of_desire` | Cestus of Desire |
| `everterra_next:chaos_core` | Chaos Core |
| `everterra_next:chaos_orb` | Apeiron, Heart of the Uncreated |
| `everterra_next:chronos_scythe` | Aion, Reaper of Eternity |
| `everterra_next:clockwork_shard` | Clockwork Shard |
| `everterra_next:cloudjade_block` | Cloudjade Block |
| `everterra_next:cloudjade_ore` | Cloudjade Ore |
| `everterra_next:cloudjade_shard` | Cloudjade Shard |
| `everterra_next:collapsed_star` | Collapsed Star |
| `everterra_next:copper_concentrate` | Copper Concentrate |
| `everterra_next:cronus_scythe` | Riftreaver of Chronos |
| `everterra_next:crown_of_eternity` | Crown of Eternity |
| `everterra_next:dawn_seal` | Dawn Seal |
| `everterra_next:deepslate_nephrite_ore` | Deepslate Nephrite Ore |
| `everterra_next:demeter_emblem` | Demeter Emblem |
| `everterra_next:dionysus_emblem` | Dionysus Emblem |
| `everterra_next:divine_forged_greaves` | Greaves of the Eternal Forge |
| `everterra_next:divine_ichor` | Divine Ichor |
| `everterra_next:engineered_span` | Engineered Span |
| `everterra_next:fangzhang_seal` | Seal of Fangzhang |
| `everterra_next:fatebound_spindle` | Fatebound Spindle |
| `everterra_next:forgeheart_gauntlet` | Forgeheart Gauntlet |
| `everterra_next:frostcore_ring` | Frost Sovereign's Ring |
| `everterra_next:hades_bident` | Stygian Bident |
| `everterra_next:hades_seal` | Stygian Seal |
| `everterra_next:harvest_ring` | Harvest Ring |
| `everterra_next:hearthbound_charm` | Hearthbound Charm |
| `everterra_next:hephaestus_emblem` | Hephaestus Emblem |
| `everterra_next:hera_emblem` | Hera Emblem |
| `everterra_next:hermes_emblem` | Hermes Emblem |
| `everterra_next:hestia_emblem` | Hestia Emblem |
| `everterra_next:jade_bowl` | Celadon Offering Bowl |
| `everterra_next:jade_bracelet` | Twinwyrm Bangle |
| `everterra_next:jade_pendant` | Wyrmheart Pendant |
| `everterra_next:jade_ring` | Jade Archer's Ring |
| `everterra_next:jade_seal` | Imperial Jade Seal |
| `everterra_next:longevity_elixir` | Elixir of Longevity |
| `everterra_next:lyre_of_the_sun` | Lyre of the Sun |
| `everterra_next:moonhunter` | Eternal Moonhunt |
| `everterra_next:nephrite_block` | Nephrite Block |
| `everterra_next:nephrite_ore` | Nephrite Ore |
| `everterra_next:norn_compass` | Norn Compass |
| `everterra_next:oath_seal` | Oath Seal |
| `everterra_next:origin_glass` | Origin Glass |
| `everterra_next:origin_sigil` | Origin Sigil |
| `everterra_next:owlcrest_helm` | Crown of Divine Wisdom |
| `everterra_next:pandora_emblem` | Pandora Emblem |
| `everterra_next:pandoras_pithos` | Pandora's Pithos |
| `everterra_next:penglai_seal` | Seal of Penglai |
| `everterra_next:polished_nephrite` | Polished Nephrite |
| `everterra_next:poseidon_seal` | Thalassic Seal |
| `everterra_next:poseidon_trident` | Tidesovereign |
| `everterra_next:raw_nephrite` | Raw Nephrite |
| `everterra_next:sanctuary_altar` | Sanctuary Altar |
| `everterra_next:sovereign_signet` | Sovereign Signet |
| `everterra_next:statue_ananke` | Statue of Ananke |
| `everterra_next:statue_aphrodite` | Statue of Aphrodite |
| `everterra_next:statue_apollo` | Statue of Apollo |
| `everterra_next:statue_ares` | Statue of Ares |
| `everterra_next:statue_artemis` | Statue of Artemis |
| `everterra_next:statue_athena` | Statue of Athena |
| `everterra_next:statue_chaos` | Statue of Chaos |
| `everterra_next:statue_chronos` | Statue of Chronos |
| `everterra_next:statue_cronus` | Statue of Chronos |
| `everterra_next:statue_demeter` | Statue of Demeter |
| `everterra_next:statue_dionysus` | Statue of Dionysus |
| `everterra_next:statue_hades` | Statue of Hades |
| `everterra_next:statue_hephaestus` | Statue of Hephaestus |
| `everterra_next:statue_hera` | Statue of Hera |
| `everterra_next:statue_hermes` | Statue of Hermes |
| `everterra_next:statue_hestia` | Statue of Hestia |
| `everterra_next:statue_poseidon` | Statue of Poseidon |
| `everterra_next:statue_zeus` | Statue of Zeus |
| `everterra_next:stormshard` | Stormshard |
| `everterra_next:stormvein_ore` | Stormvein Ore |
| `everterra_next:stygian_soul` | Stygian Soul |
| `everterra_next:talaria` | Talaria of the Boundless Sky |
| `everterra_next:thunder_decree` | Skybreaker Orb |
| `everterra_next:thunder_pendant` | Heavenstorm Talisman |
| `everterra_next:thunderheart` | Thunderheart |
| `everterra_next:thyrsian_chalice` | Thyrsian Chalice |
| `everterra_next:tide_seal` | Tide Seal |
| `everterra_next:tideward_pearl` | Tideward Pearl |
| `everterra_next:titan_alloy` | Chronal Alloy |
| `everterra_next:titan_heart` | Chronal Heart |
| `everterra_next:titan_writ` | Chronal Writ |
| `everterra_next:titans_witness` | Chronos Witness |
| `everterra_next:void_germ` | Void Germ |
| `everterra_next:warborn_plate` | Heart of Eternal War |
| `everterra_next:world_root_fragment` | World Root Fragment |
| `everterra_next:yingzhou_seal` | Seal of Yingzhou |
| `everterra_next:zeus_seal` | Keraunic Seal |
| `everterra_next:zeus_thunderbolt` | Keraunos |
