# EverTerra C9 P144.25 — Living Streets (G)

Playtest for Minecraft 26.3, Fabric Loader 0.20.1, Java 25. Exact C9 SHA-256: `3a0affa6c1a5999f385a07e4fc883a1c97d3177342fe3b45ef3d6141c1f7dd2c`. All other five JARs are byte-identical to P144.24 K. No weapon/boss combat, water physics, or texture changes in those five modules. Fresh-world `livingStreetsV1` stamp avoids retrofitting existing worlds. New Nine Heavens world recommended; back up saves.

## Scope

- Original realm-specific dwellings and new local street architecture complement existing specialist plots. Native Midgard bazaar merchants and shoppers, normal professions/trades, one-time saved claims. Branch exit passages and supported geometry improved. Corrected stray surface decoration over Nether Root branch roads. Original P144.24 physical tree and realm route retained; distant tree silhouettes adjusted.
- High C9 light maps use page-level copy-on-write publication; scoped empty-section save snapshot reuse and constrained save backpressure. Native save/light equality checked at selected Midgard and Crown samples (not a blanket guarantee). No asset/particle/graphics downgrade. Coast rotation optimization was evaluated but **not shipped**: standalone lab confirmed bit-exact math, not a native speedup. One trial exited with native access violation, another stalled in the Fabric client test synchronization before world creation; G remains the verified baseline.

## Exact G functional QA

All listed runs used the exact six matching G module hashes; isolated test environments, not player saves.

| Test | Result |
|---|---|
| Seed 42 dedicated server create/reload | PASS; 10 outposts, 10 field sites, actual road walkability, root/safety, all four vendor and two visitor claims; no new market duplicates on reload. Light pages 4,096 section entries and two snapshots; sample native save NBT equality in realms 2,9. |
| Shape survey | PASS, 6 seeds, 129,654 core samples, 232 limbs, 240 leaf lobes. Geometry model audit, not a survival run. |
| Dungeon & ecology plans | 1,200 connected dungeon plans, 1,600 challenge variants, 12,800 ecology decisions; 200 native blockstate annex plans/3,157,629 cells without orphan blocks in audit. |
| Seed 20261231 expedition create/reload | PASS 10 routes, 4,414 cells, 40 signs, 10 loot caches, 10 claims; no repeated claim. |
| Negative seed −91234567 wildlife create/reload | PASS all 10 areas, 146 sample creatures per run, 10 hostile types pursue/hit actual test player; real Penglai boat displacement 2.015 blocks/30 ticks vs outside control 0.000; submerged sample downward component verified. |
| P144.21 and P144.22 cloned fixture reopen | PASS both stamps retained, no automatic expedition retrofit for P21, existing P22 quest state retained. Exact old P144.24 migration not independently replayed in this round; use a fresh world for new structures. |
| Native OpenGL and Prism/Sodium district clients | Both 10 areas with 22 actual captures each (10 street + 10 aerial + one central market + tree). Six exact persistent NPC UUIDs matched in each client. Both normal exits. First edge-camera G probe had only five at render 3; revised central viewport confirmed identities, not just arbitrary entity counts. One transient Prism native crash was rerun successfully. |
| Native renderer isolation | PASS actual vanilla foreign pixels 0 / same-band 94,080; Sodium foreign pixels 0 / same-band 93,050. Sodium first native crash at world join; retry reached the actual marker. |

## Performance (observed, not controlled FPS benchmark)

Seed 42 same district tour at render 3. A OpenGL: first vista to final view 181s inclusive of waits, max reported server clock drift 41.265s. G OpenGL: 132s including slightly changed NPC check and viewpoints, max drift 28.605s; command to visible center median 2.623s / maximum 6.859s. G Prism/Sodium with JFR profiling and additional installed addons: 224s incl. waits, max drift 42.889s; arrival median 6.122s / max 11.180s. Server clock drift is not the latency of one chunk. Not a matched hardware or FPS benchmark; cold teleports still present significant hitching. JFR G top execution sample method remains coastal distance (6.84%). Do not claim G universally faster or a confirmed FPS increase.

## Visual review and limitations

Reviewed both actual 10-area street and aerial screenshot sets: Midgard bazaars and dwellings distinguish from Penglai's coastal-style architecture, Olympus colonnades, Kunlun watch sites, Taixu crystalline ruins, and Spirit/Crown foliage. Streets still often share an axial plan; far branch geometry is simplified at low render distance, not an immaculate visual finish. A full Survival playthrough, every third-party mod, shader/LOD renderer, and all seeds were not certified. This is an incremental, verified **playtest**, not a claim of universal 8.5/10 on all dimensions. See [Vietnamese player guide](EVERTERRA_GUIDE_VI.md) and [recipes](EVERTERRA_RECIPES_VI.md), [loot appendix](EVERTERRA_LOOT_VI.md).