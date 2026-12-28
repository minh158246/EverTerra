# Preview117 — Olympian trials and Fourfold Rite

Minecraft 26.3 / Fabric / Java 25. Requires matching Core, World, Ocean & Weather and Mythology for full progression. Use a newly generated world or previously ungenerated temple chunks; old generated temples do not automatically gain new court fixtures. Keep Preview116 as rollback and back up worlds.

## Encounters
| Boss | HP | Armor | Toughness | Height | Skills |
|---|---:|---:|---:|---:|---|
| Zeus | 920 | 22 | 10 | 3.0 | Sky Verdict, Thunderstep, Storm Crown, Heavenfall, Olympian Judgment |
| Poseidon | 850 | 23 | 11 | 3.2 | Tidal Spear, Whirlpool Command, Earth-Shaker, Abyssal Wall, World Flood |
| Hades | 980 | 24 | 12 | 3.0 | Stygian Cleave, Soul Chain, Underworld Gate, Styx Eruption, King's Sentence |

Open-air Zeus court attached to Pantheon; Poseidon court at Oracle with contained water reservoirs; Hades Sanctum is independently placed in Tartarus-adjacent terrain, discoverable using `/locate structure everterra_next:hades_sanctum`. Each mini-boss wakes when a Survival/Adventure challenger comes within 20 blocks of its arena center, with 3 phases and no manual summoning item. Bounded arena leash and damage, local storm/water/gates. Distinct original 3D rig and material atlas (1024x1024) and 39 new encounter cues. 4 deity votive cues plus convergence = 44 new non-musical original sound clips.

## Chronos
Inspect the central altar or sneak-use a dial for a clue. Three neutral numbered dials, each independently selected from Reverse, Freeze or Accelerate based on world seed and temple coordinates (27 distinct possible combinations; different seeds can coincide). Right-click to cycle a dial; its glow confirms attunement. All three correct triggers the hourglass flip and normal Chronos awakening. No Chronal Writ required in generated temples. The puzzle resets after a successful summon, preserves settings if the arena is unavailable. Existing legacy items are retained.

## Chaos
Defeat Zeus, Poseidon, Hades and Chronos. Obtain a guaranteed respective physical victory trophy (Thunderheart, Abyssal Pearl, Stygian Soul and Crown of Eternity) as an eligible contributor. The four compact indestructible pedestals stand before Zeus, Poseidon, Hades and Chronos statues; Ananke's statue replaced by Chronos. Offer the appropriate item (the server validates personal victory and item type) at each pedestal; each is consumed and visibly lights. An initiation locks to one challenger; sneak-use with empty hand reclaims deposited offerings. Four columns rise with distinct golden lightning, teal water, spectral green/violet souls and amber/icy-blue temporal accents, then converge in the sky and awaken Chaos. A blocked or unloaded arena preserves offerings, and abandonment of the summoned challenge restores escrowed trophies. No Void Germ random farming or old central-altar token bypass.

## Test boundary
Build: javac against exact Preview116 Minecraft/Fabric dependencies, integrated Java 25 server/client compilation, JAR integrity and module asset routing. Separate geometry audit: 6,003 Zeus, 6,745 Poseidon and 6,177 Hades floor columns; 2,156 contained Poseidon and 590 Hades water-source blocks. Actual native progression test is in `tools/alpha/olympian117/AlphaClientTest.java`. Preview117 QA must distinguish functional accelerated health/phase test from ordinary gear balance playtest. The isolated client may use the pre-existing test-only lightweight statue collision property; no statue collision optimization was made to the shipping modules.

## Results (2026-12-28)

PREVIEW117 QA — 2026-12-28
Minecraft 26.3/Fabric/Java25, exact four module JARs in manifest.
PASS Java 25 integrated server/client compilation; JAR integrity; all asset JSON/PNG validation; 44 original sound registrations, OGG and module routing.
Geometry audit PASS: 6003 Zeus floor columns, 6745 Poseidon, 6177 Hades; 2156 Poseidon and 590 Hades contained source blocks.
Integrated native client + Sodium/BetterCombat/PlayerAnimationLibrary/Trinkets, isolated seed42 world (test-only lightweight statue collision; normal launch spent >6 min in old statue collision merge, stopped). Native results:
Zeus real arena (-54684,261,-5418), natural awakening, 5/5 natural attacks, real victory + physical trophy PASS.
Poseidon real arena (-7289,193,8594), natural awakening, 5/5 natural attacks, real victory + physical trophy PASS.
Hades real new temple, awakens and renders phase1 Soul Chain. Client then exited with native JVM access violation 0xc0000005 (Windows Application event jvm.dll, not a Java exception). No claim all Hades visual effects reviewed.
Dedicated server, exact same four JARs, isolated copy of QA world (same test-only lightweight statue collision):
PASS 3 actual mini-boss victories and actual item pickups, Hades 5/5 natural attacks.
PASS Chronos 26 of 27 combinations observed in 100 test seeds at same position; actual 3 dials and real Chronos summon + defeat + physical trophy.
PASS Chaos Ananke replacement with real Chronos statue, 4 genuine victory offerings, wrong item rejected, original Void Germ cannot bypass, no early boss, exactly one real Chaos awakens, abandonment returns all four trophies.
Functional test uses raised QA player HP and accelerated boss HP thresholds/finishing blows; NOT a regular gear solo balance test.
No change to Mythology performance optimization, per owner request. No change to existing weapons.
Fresh worlds/new temple chunks required. Old generated temples are not automatically converted. Verify mod version matches all 4 JARs.
