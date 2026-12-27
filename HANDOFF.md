# EverTerra Next — local handoff

This is the actual Windows project: C:\New folder\Projects\EverTerra Next. Do not mix it with TectonicResearch. As of 2026-12-26 the verified shipped checkpoint is Preview83; Preview84 is under active iteration. This checkout is not currently a Git repository. Preserve known playable jars and source backups; never replace the user's world saves.

## Runtime
Minecraft 26.3 / Fabric Loader 0.20.1 / Fabric API 0.166.0+26.3, Java Temurin 25.0.5.8.
PowerShell:
```powershell
$env:JAVA_HOME='C:\Program Files\Eclipse Adoptium\jdk-25.0.5.8-hotspot'
$env:PATH="$env:JAVA_HOME\bin;$env:PATH"
.\gradlew.bat --offline build
```
Keep English names. Test with Sodium 0.9.3-beta.5, Better Combat 3.2.2, Player Animation Library 1.2.10, Cloth Config 26.3.172, Trinkets Updated 4.2.1 (existing jars under build). See tools/alpha/run-client.ps1 and tools/alpha/run-boss-server.ps1. All test worlds are isolated under build; not the user's Prism world.

## Verified checkpoint
- playable/everterra-next-1.0.0-preview-83-causality-and-void-local.jar
- SHA256 3FCB15237407B72AE5901B14DE9D12B1A56DA5A1F9F25EF1DEF52FBF2AE798F5
- Rollback: playable/everterra-next-1.0.0-preview-82-ascendant-bosses-local.jar
- Evidence: Output/alpha/Preview83-OlympusBosses/ (implementation, dedicated and client PASS, ritual PASS, actual game-frame video).
- Two bosses, seven skills each; Cronus 900 HP / Armor20 Toughness8, Chaos 1024 HP / Armor24 Toughness12. Source mechanics, real client hits, 14 skills, actual natural temple progression, 5% Void Germ drop with guarantee at 12 eligible Cronus wins, persistence/refund/rematch all passed.
- User dislikes generic particle grains and circular indicators, pre-hit warning overlays, shields around bosses, slow/jerky motion and identical skill effects. Keep 3D models, distinct world-space VFX, readable hit/escape gaps and smooth movement.
- New request: improve motion/pace, skill presentation, and 100–200 block threat detection/anti-cheese. Real Survival gear fight and iterative self-review requested. Preview84 not yet verified.

## Playtest
```powershell
$b='build/better-combat-test-deps'
$mods=@("$b/bettercombat-fabric-3.2.2+26.3.jar","$b/cloth-config-fabric-26.3.172.jar","$b/PlayerAnimationLibMerged-1.2.10+mc.26.3.jar",'build/preview28-test-deps/trinkets-4.2.1+26.3.jar','build/alpha-client-relic-models-preview30-3d-sodium/mods/sodium-fabric-0.9.3-beta.5+mc26.3.jar')
.\tools\alpha\run-client.ps1 -Profile olympus-bosses -Run handoff-unique-id -HeadOnly -BossMotionFilm -Backend opengl -LimitStartup -Java25 $env:JAVA_HOME -EverTerraJar 'playable/everterra-next-1.0.0-preview-83-causality-and-void-local.jar' -ExtraMod $mods
```
Use a fresh Run ID every time. Replacing -BossMotionFilm with -BossPlaytest runs normal Survival equipment + real input (no post-start health changes). Check actual logs; do not equate a completed script with a boss victory.
- Debug boss: /everterra boss test cronus or /everterra boss test chaos (operator, no legitimate loot); /everterra boss cast 0..6 for visual inspection only; /everterra boss status; /everterra boss reset.
- Real Cronus: Oath/Tide/Dawn Seal from Athena/Poseidon/Apollo temples respectively; craft Titan Writ with 2 Adamant Ingots, Paper and Echo Shard; use at natural Altar of Succession in Survival. Real Chaos: Void Germ awarded from eligible Cronus fight, use Altar of the First Gap; Origin Sigil rematch.
- /everterra olympus locate cronus, chaos, athena, poseidon, apollo; locate each structure/biome using registered IDs.

## Scope
Cuu Thien / vertical world, Nether and End without portals and World Tree concept remain design discussion, not authorized for implementation now. Do not roll back other completed mythological biomes, ores, trinkets or weapons while tuning bosses.

## 2026-12-26 Preview84 G checkpoint (supersedes Preview83)
- playable/everterra-next-1.0.0-preview-84-celestial-bosses-3d-local.jar
- SHA256 16868AB88AF83ADC619DDFE0D9043EDFDED231D3F52120D9FA6AF855BE615755
- Cronus 1650 effective HP, armor26, toughness14, detection160; Chaos 2500 HP, armor30, toughness18, detection192. Nine skills each; hitboxes radial/sector with safe gaps; max ultimate diameter 72/76 blocks. Ritual arena 93x69 and 105x75, indestructible center altar. Existing structures retain legacy altar; new world/chunks required for arena layout.
- E full 18 server and client timelines with Sodium + Better Combat, 18/18 radial safety signatures, rotation and actual temple ritual survival: Cronus 1122.6/1650 after 90.2s; Chaos defeated player after 62.2s, 1679.4/2500 left. F/G change only client VFX bytes. G actual 12 focused visual timelines with vanilla renderer + Better Combat/Trinkets PASS; sodium G native startup crash before boss spawned, not verified. G adds volumetric rifts, tilted floating cavities, accretion torus and bevelled temporal waves; no combat changes.
- Evidence: Output/alpha/Preview84-OlympusBosses/ (E detailed mechanics, actual temple survival, F and G visual pass). Rollback F and Preview83 retained. Debug skill cast now 0..8. No user world modified.

## 2026-12-27 Preview85 Chronos (model/identity checkpoint)
- playable/everterra-next-1.0.0-preview-85-chronos-local.jar; SHA256 881C4363AFEBC421EFB327C8CB6B724836DB0E80D72F765DD8ABAC5703B9D8DB
- Chronos, Primordial Time replaces the Titan identity. Original user model: tools/boss/chronos/Chronos_Game.glb, 760 cubes, 64 joints, 4560 native quads, authored 22-channel clockwork animation, original texture/emission, arm IK, gait, existing 9 timed combat moves. 8-block model, 2.8x7.9 hitbox. No change to Chaos.
- Canonical entity chronos, weapon chronos_scythe, statue_chronos, biome olympus_chronos_citadel, structure olympus_chronos. Commands /everterra boss test chronos, /everterra olympus locate chronos, /locate structure everterra_next:olympus_chronos, /locate biome everterra_next:olympus_chronos_citadel. Legacy entity/item/statue/biome ids remain readable for old worlds and ledger keys, not a separate generated boss or temple. Old chunks need fresh generation for the statue shrine.
- Riftreaver of Chronos is derived from the original scythe mesh. Chronal Writ/Heart/Alloy, Altar of Eternity use prior progression. 137-part 10-high statue in recessed rear shrine with 110 open front cells; main chest actually contains Chronal Heart. Altar, actual Chronos wins and Chaos rite/refund/rematch verified on C; all 9 Chronos skill timelines + actual movement, conditions and damage passed C; D fresh shrine/loot and targeted combat passed. D and C combat/renderer binaries are identical; D shrine worldgen and item-display/resource corrections only.
- Evidence Output/alpha/Preview85-Chronos/VERIFIED-PREVIEW85.txt. Better Combat/Trinkets on vanilla renderer verified; exact D Sodium not tested. Preview84 retained as rollback. User asked next to redesign all Chronos skills with stronger time-themed mechanics (clock, hourglass, freeze, rewind, acceleration, timeskip); that is separate upcoming checkpoint.
- Git repository private owner minh158246/EverTerra, main. Commit and push each verified milestone; README has instructions for cloned machine. Do not upload game saves/cache or raw third-party reference downloads.

### 2026-12-27 — Preview 86: Chronos ten time laws
- Playable: `playable/everterra-next-1.0.0-preview-86-chronos-time-local.jar` (exact H SHA256 `7DCBCACD7AF24AF13AF1210077587E2CE8C0E078AE7661E0C1FD65F6CC7E9F76`). Preview 85 remains a rollback.
- Skill 1 Temporal Collapse is the user-approved 8.4-second design from Chronos 3D Model Creation. Exact dedicated kit classes, animation file, texture and 5 OGGs match baseline B byte-for-byte. Imported the actual assets and animation/pose logic, not the second chat's whole mod JAR. Debug slot 0.
- Skill slots 1..9: Clockwork Judgment, Hourglass Cataclysm, Reversal Domain, Broken Timeline, Cosmic Time Rift, Absolute Time Zero (phase 3 ultimate), Age Erasure, Infinite Loop, Chrono Eclipse. See `tools/boss/chronos/Time_Laws.md` for mechanics and exact timelines. Distinct palettes, extruded meshes, shared server geometry, impact sounds and camera effects, safe wedges, bounded local rewind/stasis, actual Age Erasure status. No global tick freeze or terrain damage during normal combat.
- H improvement: each of four falling gears locks the currently targeted player's actual position at ticks 7/23/39/55; hits at 36/52/68/84. The four independently synced target centers never follow a player after they lock; audit actually moved the player four times, verified each snapshot and all four damaging impacts, and verified safe exterior. Chaos unchanged. Exact H dedicated audit passed all ten Chronos damage/escape checks and natural ten-skill repertoire. G Minecraft client passed all ten rendered timelines, phases, real temple, real pursuit and actual survival damage; H targeted client film tested separately. Sodium was not separately tested for this preview.
- Evidence: isolated tests under `build/alpha-server-boss-preview86-chronos-law-h-targeted` and `build/alpha-client-olympus-bosses-preview86-chronos-law-g-venue` and `Output/alpha/Preview86-Chronos-Time`. Skill 1 video is actual in-game frames, without captured audio. Only files from `src`, `tools`, `HANDOFF.md` belong in private GitHub; generated jars/worlds/logs stay local.

### 2026-12-27 — Preview 87: Prismatic Chronos VFX
- Playable `playable/everterra-next-1.0.0-preview-87-chronos-prismatic-local.jar` SHA256 `207D3BB695922078DEE306E586E86B184D4E7305541CCF38B4F5F94399555CCC`. Exact Preview86-H retained as rollback.
- Minh's supplied Zi-O/Ohma Zi-O visual clip inspired original transparent silver analog clock geometry, luminous gold/red release, dark alloy, blue/cyan/violet/silver energy and independent satellite gears. Replaced antique brown/sandy tint across all nine other attacks; new 2048px neutral material atlas, raised marks/Roman numerals, three-dimensional hands, silver-to-gold Clockwork transition, vertical Imperial Dial on Reversal and Absolute Time Zero. All active AOEs flash the exact outer boundary before layered afterwaves while preserving safe gaps. No copied character, logo, soundtrack, footage or external asset.
- **No mechanics changed:** compared 27 server and immutable Temporal Collapse class/asset entries in exact JARs 86-H and 87-C; all byte-identical. Skill 1 remains locked. The 86-H full server and dynamic targeted Clockwork audit remain applicable. Chaos unchanged.
- Exact 87-C Minecraft 26.3 client test passed all nine non-Collapse skills (36 screenshots at exact server ticks, real temple, original renderer with optional Better Combat/PAL/Trinkets), game reset PASS. Intermediate B also passed all nine. One earlier driver startup failed before world rendering, repeat B and C completed. Evidence `Output/alpha/Preview87-Chronos-Prismatic/VERIFIED-PREVIEW87.txt`, actual labeled `Chronos-Preview87-Nine-Attacks.jpg` and key close frames. Sodium not separately tested.

### 2026-12-27 - Preview 88: Chaos, The Uncreated Origin
- Playable $final; SHA256 FA528722154D74B9D53B0DFB7DAEDEBE5108A86CFF42D53049880F8AE6BFCF8C. Preview87 retained. Model is an original 12-block native articulated faceted humanoid, four HP-driven forms, optional spectral limbs and flowing lower body. Four-phase 24-skill repertoire, shared exact server/client zones, target snapshots per falling object, capped Instability/Entropy, local movement/gravity/cause effects, original 16 SFX and four phase score stems.
- Full source spec: tools/boss/chaos/Chaos_Origin_Design.md. E exact server audit passed 24 real hits and 24 escapes, ten immutable target snapshots, natural all-24 rotation, Chronos Collapse two-hit regression. E actual client captured 96 frames across 24 skills and four forms. F only changed model lighting/armor ornament (server byte-identical, sounds JSON semantically identical); exact F client 4 forms and 4 representative timelines pass. Compared 17 locked Chronos model/Collapse/weapon entries to Preview87, all byte-identical.
- F actual Survival altar audit in isolated copy of real generated temple: qualifying entitlement seeded for test only, Void Germ consumed, registered non-debug boss, ordinary controlled damage triggered all three phases at 1840.5542, 1234.6228, 616.1809 of 2500 HP; no stale cast/target; AI selected legal new-phase move every phase. Logs and 5 actual screenshot sheets in Output/alpha/Preview88-Chaos-Origin. Not a complete normal Survival fight, no separately verified Sodium/audio listening. Native gesture rig, not 80 hand-authored GeckoLib clips.

### 2026-12-27 — Preview 89-C server-verified candidate, client capture IN PROGRESS
- Immutable build/everterra-next-preview89-ascendant-c.jar SHA256 BF40B2E3D9CC22C788535435B2945F1EB50E7757FA7AF2CD854B0105607DDF60, full Java25 Gradle build successful. Not yet marked playable release; native rendered model / three-view videos still need exact client audit.
- Chaos boss model now continuous primordial tissue (no exposed mechanical hinges), asymmetrical natural bends and gait/hover gestures; dark cracked orbs, 2048px model atlas and 4096px Chaos effect atlas, adaptive near/far detail. Separate I footage candidate A2D42DAB533ABE1D911C5560A3F1E154D0516FB419582B440DF900536F6961C3 shares updated boss model/VFX source; normalized javap disassembly I vs B was equal, C keeps those classes unchanged. Boss server law unchanged since verified 88-F; 12 locked Chronos boss entries byte-identical. Phase1–3 real dual-angle films captured so far.
- Aion and Apeiron keep old registry identities, 10 and 12 independent player spells. Shared cast state, G pages, HUD, optional PAL/Better Combat, original material/model atlas, genuine native transforms, Aion 20 original audio cues. Current C has stronger ultimate pulses. Dedicated C Aion all10 passed, Absolute total damage 1383 versus End Ages 1012.5 fixture; rewind/step, stasis, cooldown, cancellation all pass. Dedicated C Apeiron all12 passed, ultimate central 256 > 218 Convergence; ten Astral positional locks, real moving targets, safe/ally, item pull and cleanup. B controlled item pull baseline drift 0, radial 7.0828→0.0321 blocks. Logs: build/alpha-server-aion-preview89-c and build/alpha-server-apeiron-preview89-c, B item pull build/alpha-server-apeiron-preview89-b-horizon.
- Client A detected missing native renderer mixin registration (baked fallback only); B/C register the three native renderer/avatar mixins and include true texture pass. Exact C client testing remains outstanding; no claim of visual compatibility yet. See tools/weapon/ASCENDANT_DESIGN.md, tools/weapon/aion, tools/weapon/apeiron. Original Preview88-F remains verified rollback. Do not load unfinished 89-C into the user's real save until visual tests pass.
