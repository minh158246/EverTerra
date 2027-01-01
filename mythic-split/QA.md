# Native QA — Mythic Split dev4

Exact local artifacts:
- Bosses: 109,228,383 bytes, SHA-256 b30a32e91bef2db17abdecb658877ff622584835146302cbeee44afc8e865d84.
- Structures: 5,091,584 bytes, SHA-256 dba0eda896fcb2fbd1dee518247505f0153c9964f9ff91fe28a53f4a38de08ac.

Minecraft Java 26.3, Java 25, Fabric Loader 0.20.1, Fabric API 0.166.0+26.3, native OpenGL on Intel Iris Xe. Fresh normal-preset worlds, no EverTerra Core/Height/C9/Mythology modules installed. These are controlled native game tests, not manually played full Survival balance trials.

| Test | Evidence |
|---|---|
| Structures alone, seed 42 | 25/25 actual generated chest blocks, correct namespaced loot tables, every chest unpacked nonempty. Entered Athena, returned to recorded Overworld position. Clean exit. |
| Both mods, seed -91234567 | 25/25 actual generated chest positions with original EverTerra loot table namespace, native structures and boss dimensions distinct. Entered Athena, returned, entered Zeus, returned. Clean exit. |
| Bosses alone, seed 42 | Original Zeus, Poseidon, Hades arenas, real automatic awakening/attack, victory and physical ritual trophies. Three randomized Chronos dials (26 combinations across 64 sampled seeds), actual Chronos defeat and trophy. Fourfold Chaos ritual and defeat. Níðhöggr awakening. Supply chests unpacked, three natural sanctuary altars present with correct island states. Clean exit. |
| Níðhöggr alone, seed 42 | Urd interrupted Blood, then real Survival slam damage with fire resistance. Three phases, arena pit opened/closed, descent, interrupted Last Root, death, four physical standard drops, victory flag, no boss/part entities, return to Overworld. Clean exit. |
| Níðhöggr native save inspection | After shutdown, Overworld boss_ledger.dat contains nidhoggDefeatedV1=1; arena entity-region records contain four standard dropped items and no dragon or joint/plate entities. |
| Asset comparison | 4,695 original Mythology assets (including skill textures, model, animation assets, sounds), all 48 original Níðhöggr assets, all 29 original chest loot tables, and 14 original main-combat class entries byte-identical. Structures contains no boss combat classes, effect textures or boss sounds. |
| Loader independence | Both JAR metadata require only Minecraft/Fabric Loader/Java/Fabric API. Original six-module C9 set excluded. Two standalone dimensions and namespaces coexist. |

Native game test log directories under build/mythic-split/dev4:
- client-explore2, client-both1, client-solo2, client-dragon1.
- DUEL CLIENT PASS / EXPLORE count=25 both=false / EXPLORE count=25 both=true / NIDHOGG.
- The earlier dev2 attempt crashed on Mixin package overlap; fixed in dev3/dev4 (dedicated mixin subpackage). No such failure in final tests.

Limits: independent combat grounds use a flat substrate, so surrounding scenery differs from the original realm terrain. Structures uses an isolated normal-noise dimension and a fixed catalog of 25 types, not the original infinite terrain distribution or C9's hundreds of structures. The underwater ruin is adapted to a shallow terraced pool. This is a split, not a redesign of model/animation/skill. The original P144.25 SaveFix1 install is unchanged and must not be mixed with these editions. Scripted tests do not establish balanced manual full-Survival combat, multiplayer, shader/Vulkan/Sodium compatibility, or improved FPS. Cold terrain generation still causes short native server lag. The native tests use exact Fabric API 0.166.0+26.3; other compatible versions are not asserted tested here.
