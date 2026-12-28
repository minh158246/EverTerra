# Preview115 — Mythic regions and landmark separation

## World generation
The named regions use larger horizontal dimensions, retaining all their biomes, existing architecture, deity statues, loot and rituals.
- Kunlun: half-length 2,370–3,110 blocks (was 1,750–2,300); half-width 1,030–1,355 (was 760–1,000). Thermal spring basin widened with re-surveyed banks.
- Penglai/Bồng Lai: island scale 1.22–1.55 (was .85–1.09), approximately double island footprint area. Archipelago, turtle support, sea blending, wind and locate bounds expanded together. Discovery center separation 160 blocks; discovery-to-sanctuary 240 blocks; existing monuments remain intact.
- Elysium, Tartarus, Avalon and Yggdrasil: radius ranges expanded ~44% on both axes, approximately twice the area. Seed-cell size 10,240. Candidate sites selected jointly per cell, terrain validated; minimum center distance 512 blocks between monuments.
- Olympus: half-width 1,800–2,320; half-depth 1,620–2,070; seven temples positioned over a wider mountain with 666.1-block nearest center distance, versus 302.7 previously. Chaos and Chronos calderas broadened, temple footprints and floors retained.

Spacing is deterministic and bounded to the owning seed cell. No structure gets moved or rebuilt in an already generated chunk. Existing worlds may have discontinuities or old monuments where new chunks use the new algorithm; back up saves and use a new world for the new layout. Preview114 remains the compatible rollback.

## Model QA
RegionalScaleDiagnostics passed seeds 42, 12345, -4248324556238751128, 987654321 and -6340309361014843595. All 33 named biome zones were found on all five seeds. Actual minimum landmark center distances in each sampled cluster:
- Olympus 666.1 across all 5.
- Frontier 527.4–1477.5; all 12 monuments present per seed.
- Penglai sanctuaries 951.0–1266.6; discoveries 161.8–207.1; 13–15 discoveries per sampled archipelago, all 5 kinds; expanded spring's pool rim passed.

Native test profile: region115, uses real Minecraft 26.3, the four modular JARs and optional Sodium. PASS: all 33 biome /locate commands, all 30 structure /locate commands. Native generation verified seven Olympus temples (25 loot chests), three Penglai sanctuaries, twelve Frontier buildings, five small Penglai discoveries (including submerged waterlogged chest), three Great Ao heads and mineral eyes. The test-only lightweight statue collision mode was used to speed up startup; production code is unchanged. Two Penglai cascades reached the sea on all five model seeds.
