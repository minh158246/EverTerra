# Preview118 â€” Olympian motion, single-phase combat, and Creative tabs

Minecraft 26.3 / Fabric / Java 25; matching four modules. Preview117 remains the rollback. World generation, weapon mechanics, and the two primordial summoning rites are unchanged.

## Single-phase mini-bosses
Zeus/Poseidon/Hades retain 920/850/980 HP and 22/23/24 armor. Every one of their five abilities is available from full health, with range, recovery and cooldown rules intact; no HP threshold phase changes, and no Phase label in the boss bar. Ultimates retain long cooldowns and meaningful recovery. Actual movement has bounded acceleration/braking, turn smoothing and collision-aware route fallback. Zeus has brief low hover pursuit and lands before casts, Poseidon uses heavier movement with water acceleration, Hades moves deliberately. Existing server damage, impact timing, safe wedges, loot and site triggers preserved.

## Native visual changes
All 3 client rigs: distance-driven feet, planted stride/swing IK, smooth pose crossfade, weight/body carry and articulated hands, shoulders and cloth; cast poses track individual impact beats, with anticipation, impact and recovery. Zeus has brighter multi-branch golden core with storm canopy and impact crowns; Poseidon thick water sheets, layered crests, funnels, foam and geyser fissures; Hades deep extruded gateways, spectral chains, soul claws and layered bursts. No direct reuse of Chronos/Chaos attack geometry. One-phase client no longer waits for later phase effects.

## Second visual iteration — original deity silhouettes
The initial native film showed repeated full-plate silhouettes, gold electricity that read as solid metal, water ramps that read as glass, and dense circular underworld gates. Redesigned after examining actual gameplay contact sheets and classical sources. Zeus: mature silver hair and beard, ivory asymmetric drapery, laurel and athletic silhouette. Poseidon: broader sea sovereign, teal hair and beard, branching coral crown, shell/scales and true three-pronged trident. Hades: mature dark-bearded ruler, long ceremonial dark robes and cloak, a restrained diadem and distinctly two-pronged bident. All retain the original articulated rig, palm offsets and IK. No third-party game models copied.

References for iconography: [Getty Jupiter](https://www.getty.edu/art/collection/object/10406X), [Getty Neptune](https://www.getty.edu/art/collection/object/10405X), [Getty Hades](https://www.getty.edu/art/collection/object/1HC2N9) and [Pluto](https://www.getty.edu/art/collection/object/103STP). Design remains original and suited to Minecraft's native renderer.

Distinct materials: Zeus native Lightning render type with prismatic forks and alpha billowing clouds; Poseidon flowing textured water ribbons, grounded spiral waterspout, crest foam; Hades irregular tall obsidian gates with interior haze, tapered dark spectral cleave, dark iron chains with soul-lit rims. Two original transparent texture atlases are included. This iteration is client-only; server mechanics unchanged.


## Third visual iteration - classical sovereigns
The initial muscular model was explicitly rejected. Updated using the owner's three sculpture references (raised thunderbolt Jupiter, upright trident Neptune, draped Pluto with long staff). Smooth mature proportions, Greek curled hair and beard, asymmetric long layered fabric, restrained silhouettes, distinctly held ceremonial implements. Zeus uses ivory/gold with luminous storm ornaments; Poseidon uses sea-green drapes and natural water motifs; Hades is full and dark draped cloth with the dignified underworld crown and soul accents. The native portrait test exposed split trousers rather than an actual long garment; a further connected flowing robe mesh corrects the silhouette. Existing IK and animation pose contract retained.

Further real-client VFX review: a dense frame analysis found Sky Verdict struck visibly for only 4 frames and Heavenfall for 2 ticks before retarget; tracked synchronized strike snapshots now give 12-tick return strokes and 15-16-tick visual residuals at the correct prior lock, without extending the damage window. Golden amber contours make Zeus readable against the pale court. Poseidon gains broken foam/spray crests, turbulent fluid ribbons and pressure geysers, not crystalline spikes. Hades retains dark iron links and fractured gates with a narrow native luminous spectral pass for visibility in the dark arena, thick spectral cleave edge and a flowing dark Styx lane instead of corrugated turquoise fences. No damage or hitbox changes.

## Creative inventory
Six separate Fabric tabs, English titles, stable icon choice, ordered items. No duplicate item membership within custom tabs. Vanilla tabs retained for compatibility; legacy Cronus aliases and seven generation-only dials/pedestals not shown as inventory items.
- Weapons: 7
- Armor: 4
- Accessories & Relics: 17
- Materials & Ores: 30
- Blocks: 20
- Bosses & Rituals: 24

## Test record
Server-only interim QA compiled with real Minecraft/Fabric dependencies. Compare all six server-related compiled classes byte-for-byte with final integrated artifacts before release.
Actual generated temples, copied seed42 isolated world, dedicated server test with player health raised for tooling (bosses remain at full health until real finishing blow). Natural selector used all 15 skills with no phase gating, physical motion sampled tick by tick, real victory trophies:
- Zeus: 4.900 block chase, max tick displacement 0.521; all 5 at full HP; 9 successful hits.
- Poseidon: 24.922 block chase, max tick displacement 0.401; all 5 at full HP; 6 successful hits.
- Hades: 5.771 block chase, max tick displacement 0.367; all 5 at full HP.
- All three physical trophy pickups passed; six groups total 102 items, no duplicates.
Functional test does not claim ordinary solo balance with normal player gear. Capture test uses an isolated test-only lightweight statue collision property, not a shipping code change. Actual client recording is generated by tools/alpha/olympian117-film/AlphaClientTest.java, streaming actual framebuffer to MP4 with no synthetic imagery.

## Final verified artifacts
The exact final four-module package was native-tested in an isolated generated seed42 world. All six server class files match the successful dedicated QA byte-for-byte. The final native client passed 6 tabs/102 distinct items and all 15 of 15 real controlled skill casts at the Zeus/Poseidon/Hades courts. All three models, robe movement and attack VFX were visually reviewed using multiple native capture passes. Real 20 fps sample footage, 1280x720, 106.75 seconds, 2135 frames; complete H.264 decode passed. The camera replay uses a boosted test player and debug cast triggers to display each real server ability, not a full natural solo fight. OpenGL with Better Combat/PAL/Trinkets, no Sodium due earlier native crash; no LowSpec/performance claim.
