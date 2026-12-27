# Preview 95 — Golden Thunder & Infernal Gates

Zeus: white-hot yellow/gold palette across the weapon, aura, ordinary ranged shot and all five active spells. Removed clock-like circles, orb/crystal satellites and expanding common shockwave meshes. Storm Crown final revision has five animated electrical eagles, with individually moving wings/feathers, inspired by the eagle of Zeus. Heavenfall and Judgment have dense thundercloud volume and actual golden bolts/branching ground scars.

Hades: Z is now Styx Procession (validated connected winding channels, directional current, limited drain pulses and wither, no block changes; four replaced original sounds retain old IDs). R has infernal basalt arch/stone steps, chains, opening doors and dark red lava-lit interior. Original voluntary realm travel uses the same architecture with continuous opening across refresh packets. User approved Hades and requested no further changes to it.

## Exact tested build
- Java25 direct compile of all six modified source files against verified Preview94; CRC and byte-level delta check (16 changed entries, no unexplained changes).
- Separate CPU mesh audits for Zeus and Hades, 240 samples each; final eagle geometry re-audited across all twenty Zeus styles.
- Initial native Vulkan startup stopped before world loading; retry with OpenGL/Sodium 0.9.3-beta.5+26.3, Better Combat, PAL, Trinkets succeeded. Actual keypresses for all ten active skills, damage, VFX renderer counts, sound events, cooldown and overlap lock; standard Zeus LMB caused 20 damage; the original Hades travel portal opened with an actual sneak-use input and drew its infernal material. Native process exit 0.
- Following user feedback about Storm Crown's rigid bolts, only the Zeus VFX class was changed. Byte-level comparison against full native-tested previous candidate shows precisely one changed class: ZeusReforged94Visual.class. Second native Sodium test verified the final eagle R cast, multiple views, damage to 12 witnesses, sound and actual draw calls, exit 0. No other source/asset changes after that test.
- Capture-heavy isolated fixture produced server catch-up warnings. This is not an FPS/TPS benchmark. No-AI golems demonstrate damage, not entity displacement; travel gate opening verified, not re-tested cross-dimension traversal in this revision.
- Other items/worldgen untouched.

## Real results
- LEGENDARY94 LIVE 2/0 Sky Verdict damage=438.0 hurt=7 targetMove=0.0 casterMove=0.0 uses=1 styles=4 draws=206
- LEGENDARY94 LIVE 2/1 Thunderstep damage=136.0 hurt=4 targetMove=0.0 casterMove=12.0 uses=2 styles=4 draws=54
- LEGENDARY94 LIVE 2/2 Storm Crown damage=350.0 hurt=12 targetMove=0.0 casterMove=0.0 uses=1 styles=4 draws=689
- LEGENDARY94 LIVE 2/3 Heavenfall damage=667.0 hurt=12 targetMove=0.0 casterMove=0.0 uses=4 styles=5 draws=743
- LEGENDARY94 LIVE 2/4 Olympian Judgment damage=938.0 hurt=13 targetMove=0.0 casterMove=0.0 uses=5 styles=6 draws=766
- LEGENDARY94 LIVE 4/0 Stygian Cleave damage=330.0 hurt=9 targetMove=0.0 casterMove=0.0 uses=1 styles=4 draws=149
- LEGENDARY94 LIVE 4/1 Soul Chain damage=208.0 hurt=4 targetMove=0.0 casterMove=0.0 uses=2 styles=4 draws=945
- LEGENDARY94 LIVE 4/2 Underworld Gate damage=600.0 hurt=10 targetMove=0.0 casterMove=0.0 uses=3 styles=4 draws=316
- LEGENDARY94 LIVE 4/3 Styx Procession damage=325.0 hurt=5 targetMove=0.0 casterMove=0.0 uses=4 styles=4 draws=1393
- LEGENDARY94 LIVE 4/4 King's Sentence damage=1195.0 hurt=13 targetMove=0.0 casterMove=0.0 uses=5 styles=4 draws=418

SHA-256: 82434d427d0f18daff0c7e35e9be873be10ba048f8d9e80dfa5a4ca629551933
