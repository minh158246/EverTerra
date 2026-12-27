# Aion – Reaper of Eternity

## Source model

* Native articulated held mesh: `src/client/java/com/everterra/next/client/AionWeaponModel.java`.
* Shared geometry primitives, bevelled blade, independent orbital rings, faceted crystals: `AionGeometry.java`.
* Baked inventory, dropped-item and fixed-frame mesh: `src/main/resources/assets/everterra_next/models/item/aion_3d.json`. Original 32×32 material textures in `textures/item/aion_*.png`. Editable generator `tools/ore/aion_weapon_assets.py`.
* No external model dependency or copied asset. Existing Chronos registry identity remains `everterra_next:chronos_scythe`. Runtime held model uses native Java geometry and original palette; no GeckoLib/shader dependency. The baked model is static in GUI/drop/frame; the physical held geometry is animated with independent six blade pivots.
* Forms: Reaper (standard blade), Clock (plates reorganize radially around core), Paradox (separate overlapping spectral blades), Eternity (larger, layered spectral geometry). Model returns to base when cast expires or server cleanup cancels it.
* Palette: #EAE6DC ivory, #D9B45F structural gold, #43D9F5 cyan, #3558CE chrono blue, #19152E dark, #9C59E8 paradox violet, #F4FBFF absolute white.

## Authoritative stages

| Slot | Skill | Pose release tick | Total cast ticks | Cooldown seconds | Core behavior |
|---|---|---:|---:|---:|---|
| V | Moment of Decay | 18 | 110 | 12 | 5 fixed-area aging pulses, transient capped armor modifiers, final radial burst |
| B | Temporal Lock | 20 | 120 | 25 | Local prison, 76 ticks bounded movement/projectile control, wave at release |
| R | Temporal Paradox | 15 | 125 | 18 | Five recorded spatial afterimage impacts, overlap cap, convergence |
| Z | Epoch Acceleration | 14 | 160 | 35 | Actual movement/attack attributes, moving snapshots and bounded nonultimate cooldown acceleration |
| X | End of Ages | 32 | 200 | 90 | Suspended clock structure, three decay pulses, local late stasis and two collapse bursts |
| Extended 5 | Temporal Reversal | 22 | 90 | 35 | Prior grounded server state, position/health/velocity only; validates safe position |
| Extended 6 | Chrono Step | 14 | 60 | 8 | Recent distinct grounded history position, no client position input |
| Extended 7 | Future Severance | 24 | 100 | 20 | Marked area, no early damage, hit at tick 72 |
| Extended 8 | Eternal Recurrence | 18 | 140 | 40 | Consumes up to four actual recorded damage events, replays reduced damage, non-recursive |
| Extended 9 | Absolute Time Zero | 34 | 240 | 120 | Fixed local time domain, slows bosses/players, suspends eligible hostile projectiles, delayed damage windows |

Damage logic lives in `AionAbilities.java`; the shared DivineAscendantSystem owns active cast lifetime, persistent per-slot cooldown, authoritative packet, sound/pose synchronization, cleanup, valid targets and ability input. Visual stages 40–49 = continuous cast timelines, 50–59 = server impact snapshots; all are drawn by `AionSpellVisual.java`. Explicit cleanup clears temporary attribute modifiers, restores captured projectile velocities/gravity after last freeze owner leaves, and invalidates scheduled work on weapon swap, death, disconnect, dimension changes. No global tick speed, block mutation, item/experience rewind or cloned damage events.

## Testing boundaries

Model authored in native Java source and static 3D JSON, not .bbmodel or GeckoLib authored animation files. Actual held pose and shader/render compatibility require the integration game's first-, third-person and elevated view tests. Audio currently uses existing Minecraft sound events, not independent authored 10-track weapon SFX. The test package must state actual PASS/FAIL evidence rather than assuming compile proves quality. Better Combat integration and Sodium must be tested separately.
