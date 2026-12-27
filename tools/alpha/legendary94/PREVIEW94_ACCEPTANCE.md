# Preview 94 â€” Zeus & Hades Legendary Reforged

Minecraft 26.3 / Fabric / Java 25. Existing item IDs and crafting are kept; Poseidon, Chronos, Chaos, dimensions and world generation are unchanged. The two revamped weapons use five original independent persistent cooldowns and server-owned cast lifetimes; the old Hades realm-travel gesture remains sneak + use looking down. No charge prerequisite. Standard keys V/B/R/Z/X, plain text HUD.

## Verified
- Gradle compileJava + compileClientJava passed; then compiled all 19 exact final changed Java sources against the prior verified Preview93 artifact and current Minecraft classpath. Repacked only changed classes/assets (94 changed ZIP entries), no unrelated entries changed, ZIP CRC pass.
- Zeus 115 model elements, animated 256 px Ã— 10 atlas; Hades 159 model elements, 128 px Ã— 16 atlas and a 2048 px textured world material. CPU mesh audits: 240 per weapon, all 40 styles combined.
- 39 original mono Vorbis sound events and asset paths verified.
- Native Vulkan client with Better Combat, PAL and Trinkets, actual keypresses for all ten new skills; real server damage, rejected overlapping and same-slot repeated casts, native sound events and effect draws. Zeus Thunderstep moved the player exactly 12 blocks.
- Native Minecraft process exited 0. Initial test wrapper rejected the custom marker after the successful run; acceptance source now also prints the standard ALPHA PASS marker. No product changes following the native run.
- Capture was a screenshot-heavy isolated creative fixture on the user's PC while another game process existed; server catch-up warnings occurred. This is not a claim of a sustained FPS/TPS benchmark or multiplayer stress test. Iron golem witnesses had no AI, so their displacement was not established by this fixture.

## Real native test results
- LEGENDARY94 LIVE 2/0 Sky Verdict damage=438.0 hurt=7 targetMove=0.0 casterMove=0.0 uses=1 styles=4 draws=204
- LEGENDARY94 LIVE 2/1 Thunderstep damage=136.0 hurt=4 targetMove=0.0 casterMove=12.0 uses=2 styles=4 draws=54
- LEGENDARY94 LIVE 2/2 Storm Crown damage=350.0 hurt=12 targetMove=0.0 casterMove=0.0 uses=3 styles=4 draws=678
- LEGENDARY94 LIVE 2/3 Heavenfall damage=593.0 hurt=13 targetMove=0.0 casterMove=0.0 uses=4 styles=5 draws=692
- LEGENDARY94 LIVE 2/4 Olympian Judgment damage=950.0 hurt=13 targetMove=0.0 casterMove=0.0 uses=5 styles=6 draws=761
- LEGENDARY94 LIVE 4/0 Stygian Cleave damage=352.0 hurt=11 targetMove=0.0 casterMove=0.0 uses=1 styles=4 draws=149
- LEGENDARY94 LIVE 4/1 Soul Chain damage=271.0 hurt=7 targetMove=0.0 casterMove=0.0 uses=2 styles=4 draws=1009
- LEGENDARY94 LIVE 4/2 Underworld Gate damage=675.0 hurt=13 targetMove=0.0 casterMove=0.0 uses=3 styles=4 draws=311
- LEGENDARY94 LIVE 4/3 Styx Eruption damage=522.0 hurt=12 targetMove=0.0 casterMove=0.0 uses=4 styles=4 draws=393
- LEGENDARY94 LIVE 4/4 King's Sentence damage=1223.0 hurt=13 targetMove=0.0 casterMove=0.0 uses=5 styles=4 draws=378

## Artifact
SHA-256 1b38ab43e96209aac76911ca16abbd0cbb81395940e18d36fa9ad84db72213a2
