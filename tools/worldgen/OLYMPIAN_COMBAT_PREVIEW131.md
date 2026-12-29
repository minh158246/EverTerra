# Preview131 – Olympian combat polish and layered sound
Minecraft 26.3 / Fabric / Java 25. Preview129 remains the combat baseline; Preview130 was sound-only; Preview131 is client-only visual polish. No boss-server, collision, damage, or timing rewrite. Verified P128 Poseidon physics is retained. All 4,882 asset and boss-server paths are byte-identical with P130.
- Zeus: distinct cast silhouettes, full-body hip/leg weight transfer, stronger readable dash, strafe, aerial lightning linkage and pressure/recoil.
- Poseidon: coherent welded per-vertex water surfaces; crest foam, breakup, spray, trident-to-water synchronization; shared collision shapes unchanged.
- Hades: visible shadow-step, recessed portals, bending chain tracked to the authoritative moving target, stronger King's Sentence final.
- Preview130 sound: 63 new 48 kHz mono positional OGGs; 87 same events and exact animation clocks; P131 retains every byte of them.

## Native test
Installed four matching P131 modules, Sodium, Better Combat, PlayerAnimationLibrary and Trinkets. Isolated generated temple fixture, Survival 20 HP, natural moving player and boss combat with multiple ordinary hostile mobs. All 15 skills observed, three independent fights, no claimed boss victories (all test time limits).
|Boss|Combat ticks|Native frames captured|Boss movement (blocks)|Distinct mobs affected|Player min HP|
|---|---:|---:|---:|---:|---:|
|Zeus|1586|984|424.09|11|9.5|
|Poseidon|1566|969|63.58|10|7.3|
|Hades|1562|927|96.50|12|9.1|
All sampled views third-person. 20,287 integrated animation samples passed. Recording intended 20 frames per simulation second, with native sample drops under simultaneous capture load. Video time follows logged actual game ticks, missing-frame holds only; no generated/interpolated action.
Native keyframe audit: 338 server dispatches, 337 independently received client cues, all 337 matched, max delta one tick; 32 completed casts, zero keyframe errors and zero coverage warnings. P130 standalone 15 controlled native audio casts also passed.
Verified P128 Whirlpool normal-gravity boat movement 9.619 blocks and outside control 0.000; engine/shape classes retained byte-identically, not replaced with visual-only effect.

## Installation
Download all four matching module JARs from https://github.com/minh158246/EverTerra/releases/tag/v1.0.0-preview.131. Do not load the monolith with Core. The manifest lists exact artifact SHA256 checksums. Previous public Preview119 remains a rollback. This is a tested preview, not a final cosmetic or universal balance certification.

