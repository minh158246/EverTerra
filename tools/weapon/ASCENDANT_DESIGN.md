# Ascendant divine weapons — Preview 89

Original in-game implementation for Minecraft 26.3 / Fabric / Java 25. Existing registry identities `chronos_scythe` and `chaos_orb` are preserved for old saves. English display names: **Aion, Reaper of Eternity** and **Apeiron, Heart of the Uncreated**. Mythic text remains red; no kill or expendable-resource gate is imposed on any ability. Temporal Charge and Primordial Instability improve spell power (up to 25%) and reward varied casts; cooldowns are server-authoritative per player, per skill, persisted via attachments. Switching weapons, disconnecting, dying or changing dimensions cancels active scheduled events and transient state; no global tick changes, permanent block destruction or inventory rewind.

## Controls (rebindable)
- V/B/R/Z/X activate slots on the selected page. G cycles pages. Right click / sneak right click remain first/second skill.
- Aion has two pages; Apeiron has three. HUD displays current page, each cooldown, active cast and meter. 
- Aion is melee; Apeiron keeps existing ranged basic magic. One active major cast at a time, independent cooldowns.

| Slot | Aion | Cooldown (s) | Apeiron | Cooldown (s) |
|---|---|---:|---|---:|
| Page 1 V | Moment of Decay | 12 | Astral Rupture | 15 |
| Page 1 B | Temporal Lock | 25 | Primordial Disorder | 20 |
| Page 1 R | Temporal Paradox | 18 | Event Horizon | 25 |
| Page 1 Z | Epoch Acceleration | 35 | Cosmic Unmaking | 35 |
| Page 1 X | End of Ages | 90 | World Seam | 45 |
| Page 2 V | Temporal Reversal | 35 | Primordial Genesis | 20 |
| Page 2 B | Chrono Step | 8 | Chaos Sea | 35 |
| Page 2 R | Future Severance | 20 | Law Dissolution | 30 |
| Page 2 Z | Eternal Recurrence | 40 | Causality Break | 25 |
| Page 2 X | Absolute Time Zero | 120 | Probability Collapse | 25 |
| Page 3 V | — | — | Primordial Convergence | 50 |
| Page 3 B | — | — | Before Existence | 120 |

## Architecture
- `DivineAscendantSystem`: shared authoritative cast state, validation, bounded history, cooldown/charge HUD, visual packet ownership and interruption cleanup.
- `AionAbilities`: independently authored time control, recorded safe player position/health rewind, stasis/temporary properties, actual previous melee/impact replay, delayed hit geometry. Aion retains a scythe; its six blade fragments, independent rings and four transformation forms render native closed 3D geometry, texture atlas and emissive material layers.
- `ApeironAbilities`: independent player-scale 12 primordial effects. Actual initial/locked positions are server selected; individually timed celestial locks, gravitational attraction, reversible local combat laws, seeded probability patterns and localized converging masses. Default orb remains an unborn miniature cosmos; its 18 fragments reconstruct into six manifestations. 
- Distinct 22 avatar charge/release gestures shared with native humanoid and optional Player Animation Library; original author-created models, texture atlases and audio, no copied external assets. Baked 3D inventory/item frame/drop fallback for Aion; native held model. Apeiron native held/fixed/drop, baked GUI. Aion20 original OGG cues, Apeiron distinct validated vanilla stage sounds.
- Better Combat remains optional; regular attack compatibility is preserved. No shader dependence. Actual compatibility and video tests documented separately; do not infer from compilation.
- Optional proposed cooperative resonances and dozens of hand-authored animation files are future extensions, not claimed implemented. Native algorithmic forms/gestures are editable Java rather than GeckoLib clips.

## Audits
20 TPS gameplay timelines, client render limit 45 FPS in the test fixture, and separately accelerated dedicated server audit. Native client test must verify actual model frame counter (not merely baked fallback), per-mode main/lock/impact and controls. First/third/overhead recordings are sampled real Minecraft frames preserving server-time playback, without interpolation or added music; not live FPS benchmark. Dedicated tests verify actual damage, safe locations/cooldowns, control effects and interruption without destroying terrain. C rebalanced both ultimates after B comparison. Exact test logs and artifacts in Output/alpha and HANDOFF after completion.
