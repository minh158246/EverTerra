# Preview116 — Lone Summit / Scattered Sacred Complexes

## Requested change
Preview115 contained seven temple complexes on a single Olympus massif, with the minimum center spacing 666 blocks. Preview116 changes the seed distribution: **the main Grand Olympian Pantheon is the only temple on its summit**, and Athena, Poseidon, Apollo, Hera, Chaos and Chronos occupy their own separate seed-owned mountain regions. Original temple layouts, loot tables, deity models, and the two boss altars are retained. No other biome-region algorithm changed; mini-bosses are a separate upcoming content phase.

## Geometry
- One sacred site per eligible 16,384-block cell, seed-owned identity from a separate random stream. The mountain and structure are sampled together, not one structure placed arbitrarily every N chunks.
- Summit Pantheon floor raised from Y232 to Y260, with exact terrain platform Y261; compression inverse accounts for the existing height soft-cap above Y240. Natural horns on the Pantheon massif remain below its summit plateau. The existing 115 × 71 block temple compound remains one complex; no independent satellite temples on the peak.
- The other temples occupy separate massifs; temple kind controls local landscape (Chaos caldera and Chronos fault plateau are present only on their own site).
- Conservative lower bound >8,500 blocks center-to-center from region geometry. Audit of the nearest available seven different temples found closest pairs 11,501.0, 12,774.6, 13,330.4, 15,412.3 and 12,940.8 blocks across five seeds.
- /locate filters unique temple climates by the seed-owned temple kind before expensive sampling, with a 131,072-block limit for Olympus biomes. Structure nearest and catalog query each kind separately; no chunk tickets or generation for locate.
- Existing saved chunks are retained. For changed locations make a new world (existing worlds can show seams and old altar coordinates may not match new layout). Retain Preview115 for old terrain/temples. This version does not regenerate or alter real saves.

## Model audit
Five seeds PASS, all 33 biome zones found; one temple per sampled massif and all seven distinct kinds found; six Olympus zones, flat terrace corners, minimum spacing, and no second temple within 4,000 blocks of Pantheon. The other mythic regions/landmarks and Penglai springs + twin cascades retain Preview115 behavior.

Native QA PASS. The new native test verified 6 Olympus locate commands, 7 structure locate commands, actual seven temple loot layouts, the main summit biome and roof, and both relocated boss altar blocks. Uses the 4 modular JARs, Sodium and test-only lightweight statue collision to shorten startup.
