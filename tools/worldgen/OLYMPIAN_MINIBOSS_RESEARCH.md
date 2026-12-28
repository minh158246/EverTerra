# Three Olympian mini-bosses — encounter design and implementation research

Status: **research and implementation specification**, not a claim that these entities have already been implemented. The encounter plan takes the latest requested mini-boss brief: three distinct characters about 2.5–3.2 blocks tall, each with five named skills, three phases, unique rigged model, original effects and sound, and **automatic awakening at its own temple without commands, Creative mode, or a manually invoked summoning item**. Retain established EverTerra weapon artwork and effects.

## 1. Mythological and design foundation

- [Homer, Iliad 15.184–193 (Perseus)](https://beta.perseus.tufts.edu/urn%3Acts%3AgreekLit%3Atlg0012.tlg001.butlernagy2020-eng2%3A15.184/): the three brothers receive sky, sea and underground respectively; Olympus and the earth are shared. Zeus should be an imperial ruler, Poseidon a physical natural disaster, Hades a sovereign of the dead rather than a generic demon.
- [Homeric Hymn XXII to Poseidon](https://www.theoi.com/Text/HomericHymns3.html): sea, earthquakes, horses and sailors. Skills express water movement and earth-shaking, not a blue version of lightning.
- [Homeric Hymn to Demeter (Center for Hellenic Studies)](https://chs.harvard.edu/primary-source/homeric-hymn-to-demeter-sb/): the earth opens into Hades' realm, and passage to or from the underworld carries rules and obligations. Hades must feel precise, grave, royal and authoritative.
- Existing modern influences (Percy Jackson, Hades, Saint Seiya, Record of Ragnarok; East Asian sky/sea/underworld ruler archetypes) motivate personality, speed, environmental powers and hierarchy, not copied designs, characters, animations, music, or move geometry.
- Reference engineering: [Cataclysm Ignis source](https://github.com/lender544/new1.20.1/blob/master/src/main/java/com/github/L_Ender/cataclysm/entity/AnimationMonster/BossMonsters/Ignis_Entity.java), actual animation-phase/range/cooldown selection and impact windows. [Better Combat animation timing](https://github.com/ZsoltMolnarrr/BetterCombat/blob/26.2/animations/README.md) aligns tipping point with weapon cooldown; adapt the principle to server-authoritative boss keyframes, not Better Combat's player system. Target is Minecraft Fabric 26.3 / Java25. Older Forge source is reference only; do not blindly add GeckoLib/Forge dependencies.

## 2. Location / arena / progression

| Boss | Temple | Arena concept | Role |
|---|---|---|---|
| Zeus, Lord of the Storm | Grand Olympian Pantheon, sole temple on the summit | Open attached summit court with four tall lightning conductors, broken colonnade and sky view. Remain one architectural complex; no second temple atop Olympus. | Fast ranged pressure, storm phases, lightning movement. |
| Poseidon, Earth-Shaker of the Deep | Oracle of the Earthshaker, now on its own isolated massif | Expand its reflecting pools into connected, finite water reserves and a dry central court with rock platforms and shallow channels. Safe corners remain traversable even during a flood. | Dynamic environmental water, displacement, earthquakes. |
| Hades, King of the Underworld | **New dedicated Hades Sanctum** (existing Hades statues at Pantheon/Chaos are NOT his own temple) | Separate underworld gateway in a Tartarus-adjacent realm, at least 512 blocks plus footprint exclusion from existing monuments. Enter a vaulted dark courtyard with black stone gates, soul lanterns and an enclosed Styx channel. Do not place a third god temple atop Olympus or conflate Hades with Tartarus' prison of Titans. | Controlled space, souls, gates, judgment. |

Maintain current Chronos and Chaos altars, skills and loot: their temples are separate scattered complexes and their boss class is unchanged. Hades' own sanctuary is a content addition for the next phase. Current weapon recipes use Zeus/Poseidon/Hades seals (Zeus and Hades from Pantheon chest, Poseidon from Oracle). Do not silently remove existing progression or force existing players to obtain new fragments: recommended first-victory reward is the corresponding seal **and** a unique material/fragment, with chest access changes considered separately. No kill-charge prerequisite before using a relic.

### Initial balance (proposed, must be tuned by real survival fights)
All values are HP, not hearts; no fabricated test results. Existing Chronos effective HP 1,650, armor 26/toughness 14; Chaos effective HP 2,500, armor 30/toughness 18, detection 160/192. Mini-bosses should be clearly below those but stronger than ordinary mobs.

| Boss | Solo HP | Armor/Toughness | Melee raw HP | Acquisition / arena leash | Movement |
|---|---:|---:|---:|---|---|
| Zeus | 920 | 22/10 | 18 | 112 / 52 blocks | Glide, rapid steps, short lightning relocations; no stationary spam |
| Poseidon | 850 | 23/11 | 20 | 112 / 55 blocks | Firm steps on land, stronger acceleration on water, tactical trident lunges |
| Hades | 980 | 24/12 | 22 | 128 / 50 blocks | Deliberate grounded motion, short gate relocations, heavy momentum |

Three phases: P1 100–60% HP, P2 <60%, P3 <25%. Phase changes are 20–40 tick authored movements, not shields. Control raw damage per attack (typically 18–38 HP, ultimate capped 48–54 before ordinary defense, subject to playtest), avoid stacking every pulse on the same tick, cap attack-specific hit count. Ordinary movement/cover is the counterplay, no charge farming, no complete arena unavoidable damage. A duo/trio increases difficulty conservatively (max four participants); cap actual body HP at 1,024 unless a tested local reserve system is adopted. Apply damage through the normal server damage pipeline; prefer honest high damage and recovery windows over invulnerability spam.

## 3. Boss-specific skill matrices

Use exactly these five requested skill names per boss. They reuse themes but **not the player weapon casts**: attack sequencing, arena interaction, behavior, and models differ. Windup times in ticks (20 ticks/s); impacts/events commit on authoritative server ticks. Dangerous windups read from actual articulated pose, natural electricity/water/gate movement and sound, rather than generic red/yellow painted circles. Heavy attacks preserve ~0.8–1.8s evasion; normal attacks may be quicker but never unfair unavoidable instant lethal hits. Numeric radii provisional for arena calibration.

### Zeus — Lord of the Storm
3-block divine warrior, pale bronze/gold armour, white beard and windswept hair, mantle like dark storm clouds; crackling **golden white-yellow** lightning, dark navy/bronze contrast (actual weapon remains the golden thunderbolt, not watery blue ball). Regal stern stance, independent cloak/crown joints.

| Skill | Phase | Timeline / range | Original encounter action / counterplay |
|---|---|---|---|
| Sky Verdict | 1 | windup 18, active 46, rec 15, CD 95; 40 range | Points the bolt toward a target, 3 descending braided bolts lock the player's successive snapshots, with gaps between each. Ground scorch is only post-impact. Move between strike points; metallic thunder cues and raised hand reveal cadence. |
| Thunderstep | 1 | 10/14/15, CD 85; displacement 8–12 | Body dissolves into a narrow branching gold strike; reappears at a tested safe open location. Impact at departure and arrival, no hit through walls, never teleport onto player. Side-step to flank during recovery. |
| Storm Crown | 2 | 22/100/16, CD 190; arena radius 26 | Five different-height floating lightning conductors form a broken crown above him. Independent arc links fire one at a time; break line-of-sight behind stone conductors; gaps in orbit, no giant magic disc. |
| Heavenfall | 2 | 30/84/20, CD 210; radius 26–32 | Dark moving storm shelf forms; 6–10 staggered gold branches fall across sectors near player movement, with untouched safe sectors. Massive clouds and long-range thunder, not random terrain fires. |
| Olympian Judgment | 3 | 42/72/32, CD 440; radius 30–36 | Zeus flies to center/above arena, pulls surrounding cloud bands together; a huge vertical spear of lightning lands, followed by branching radial crests with timed escape gaps. Natural cast animation, strongest audio, capped pulses. Can retreat to safe arcs or evade between crests. |

Phase2 gains hover and faster chase but can land; phase3 adds large localized sky effects and one ultimate, not a real world-wide thunderstorm.

### Poseidon — Earth-Shaker of the Deep
3.2 blocks, deep ocean-blue with gold, coral and dark bronze, broad shell shoulders, muscular silhouette, wavy hair and beard, water cloak separate geometry, actual curved three-pronged trident. Avoid generic aquatic mob or giant fish summons. Blue-green/aqua with white foam, sea depth color, real motion; natural heavy footsteps. **Water must visibly rise from nearby real sources** into 3D mass, not just generic particles.

| Skill | Phase | Timeline / range | Original encounter action / counterplay |
|---|---|---|---|
| Tidal Spear | 1 | 18/30/16, CD 100; radius 14 | Trident draws water from the arena reservoir as a curved rising moving crest, and slams it forward; strike is a broad arc with off-axis escape. Smaller force dry, strongest near source. |
| Whirlpool Command | 2 | 24/110/18, CD 210; radius 9–14 | Selects a loaded basin/channel, pulls water into deep layered vortex with visible vertical profile. Bounded collision-safe pulling of players, mobs, items, boats where present; center dangerous but escape path along rim; repeated damage cap. |
| Earth-Shaker | 1 | 26/34/20, CD 135; radius 18–24 | Plants trident, three irregular concentric ground crests, lifted rocks and water geysers from actual pools, staggered. Lateral movement and gaps; no permanent block destruction or arbitrary debris collision. |
| Abyssal Wall | 2 | 24/70/18, CD 180; width 24–34 | Windup raises an actual-looking thick wave from water, travels across court; in phase2 two offset waves with gap. Finite physical force on hit, not an infinitely placed water wall. Move through low notch or flank. |
| World Flood | 3 | 44/130/30, CD 480; radius 32–38 | Raise separate masses of source water into layered rotating tide, several high waves and geyser impacts in succession. Platforms and shifting gaps remain above water; no real permanent flood. Real gameplay push/lift; never leave a square water artifact after skill. |

Use loaded water sample and existing bounded wave/pull math from `OlympianWaterLift`, `OlympianOceanDominion` and `OlympianPoseidonReborn`, but implement a separate boss timeline. Virtual 3D water geometry reacts physically to entities without placing permanent source blocks; do not edit the real ocean or drains. Design performance budget before raising vertex count.

### Hades — King of the Underworld
3-block calm imposing immortal king, dark obsidian armour, silver and restrained crimson fracture lines, cold violet and emerald soul accents, semi-hidden face under crown/mask, long segmented independent cloak. Use current black-gold/crimson Bident, exactly two heads. No generic skeleton or devil face. Emphasize underworld law and spatial gates.

| Skill | Phase | Timeline / range | Original encounter action / counterplay |
|---|---|---|---|
| Stygian Cleave | 1 | 18/30/20, CD 105; radius 15 | Bident rises, two diagonal dark fractures meet at a heavy semicircular impact. Ghostly stone claws and a following rupture emerge, not straight projectile beams. Side-step around the twin sweep; release timing from arms. |
| Soul Chain | 1/2 | 16/65/18, CD 140; range 16 | Two spectral chains launch from raised hands then anchor to virtual pillars, pull and slow but do not hard-lock indefinitely. Break via distance or line-of-sight; hit cap and bounded heal (e.g. <=25 HP per cast). Ends cleanly when target leaves. |
| Underworld Gate | 2 | 26/65/22, CD 180; radius 14 | Three-dimensional stone-black gateway cracks open from the court walls/floor, draws loose soul shards, then reverses into a surge. Temporary shadow split/short 1–2s relocation with visible outline; no external dimension teleport of unwilling players or persistent portal. Flank before reverse wave. |
| Styx Eruption | 2 | 24/70/20, CD 175; radius 22 | Several black-green spectral river channels rise abruptly as uneven moving columns. Use narrow safe banks between wave pulses, not spam straight beams or generic magic rings. |
| King's Sentence | 3 | 44/108/30, CD 460; radius 30–34 | Court locally becomes an Underworld domain, dark mist and vertical gateways around, souls spiral toward a judgment seat. Chains threaten separate sectors rather than cage everyone; final two-pronged energy impact with open escape arcs. Strong sound, bounded local fog, no permanent global darkness. |

Hades can disappear only briefly with a readable shadow/footprints and distinct arrival cue; not invisible one-shot. Recovery gives real melee openings. Soul effects on mobs and player status use the server, no per-tick irreversible theft.

## 4. Models, animation, VFX, sound and HUD

Rig original character models with root/pelvis/torso/spine/neck/head/jaw; articulated shoulder–elbow–wrist–hand/finger and hip–knee–ankle/foot on both sides. Model geometry overlaps joints, no exposed spherical bearings or loose chunks. Idle breathing, weight shift, planted foot cycles, dash and turn interruption, attack, cast, hurt, phase-transition, death (3–5 seconds), optional first awakening materialization from divine light. Separate armour/cloth/hair/beard bones; weapon follows appropriate hand, independent emitter sockets for lightning/trident/water/portal. Emissive textures and high-detail mesh silhouettes; test at gameplay size, improve material depth without excessive bloom. Native renderer matches existing EverTerra code; do not blindly import player attack animation or Forge-only GeckoLib API. VFX layered 3D meshes with textured cores, trails, sparse sparks, impact debris, shape and transparency; adjustable LOD and caps. Original separate non-musical sound cues for each attack's start/impact/end, steps, transitions, death and awakening, registration paths `everterra_next:boss.zeus.*`, `...poseidon.*`, `...hades.*` consistent with real current mod ID (not the old generic `everterra:` placeholder). Boss bar names, current skill text compact in a corner without a table panel; reduced camera shake option, localized sound, accessible warning and natural visual counterplay.

## 5. Implementation plan

- Existing `OlympusBossEntity` is final and specialized for the two major deities. New `OlympianMiniBossEntity extends PathfinderMob` with a shared `MiniBossType` enum, immutable skill records, typed timelines and per-type state adapters. Do not add mini cases to Chaos/Chronos's large switches or change their progression. Reuse proven patterns from `BossSkill`, `OlympusBossEntity`, `BossLedger`, native `BossEncounterSounds`, `OlympusBossRenderer`, and the current elemental weapon implementation, not their concrete abilities.
- Register 3 entity types, attributes, sound identifiers, native renderer; enable via actual Mythology module. A dedicated `MiniBossSite` seed-owned arena record (dimension, kind, center, bounds, temple ID) with temple placement and discovery marker; no global scan or entity per block. For Zeus/Poseidon use their existing named sites; Hades requires a new site and structure locator. Persist marker state in SavedData keyed by dimension/kind/site center.
- Every 10–20 server ticks check **loaded** eligible player near valid temple inner entry (~14–20 blocks), no spawner entity constantly ticking at distant locations. Trigger an authored awakening (40–60 ticks) only on first valid entry, boss becomes attackable after materialization. No commands required; Creative/Spectator don't trigger normal encounter. Mark engaged immediately to prevent duplicates; shared boss per arena.
- State machine: dormant -> awaken -> combat idle/chase -> windup -> active -> recovery -> phase transition -> combat -> died/settled or reset. Skill selector filters phase/range/cooldowns and loaded targets, weighted shuffle bag avoids two-skill spam. Track aim snapshot/tick and hit positions server-side; damage only at timed windows and line-of-sight, no client hit decisions. Client synchronizes attack ID, phase, start tick, positions, seed, transition, cue events, body and cast pose. Never force load chunks, pursue across dimensions, or use raw every-tick scans hundreds of blocks. Complete attack cleanup before phase changes.
- If all eligible players leave, grace ~120–200 ticks then reset encounter, end all temporary fields, clear temporary mob effects defined by the boss. If chunk unload/server restart, durable state prevents clone/duplicate loot, preserve completed boss marks; resume/reset by explicit safe behavior. Successful first victory grants guaranteed relevant seal/fragment once with contribution check, replay cooldown/cosmetic drop policy; no infinite seal farming from creative or duplicates.
- Physical arenas and terrain validation: safe spawn at center, paths between dry and wet parts, no solid-block teleport, no forced geometry changes to existing worlds. Detailed temples require native test and revision before boss integration. Existing compatible world saves backed up; new Hades site must appear only in new chunks/preset distribution.
- Performance test: actual MSI/Sodium on/off current mod environment (or comparable low-spec baseline), no shader requirement, bounded particle/mesh work and entity count. Gate/water/mist remove fully on death/reload; never mutate persistent oceans, weather globally or other temples. Budget each attack; prefer mesh batching, shader-independent glow, depth and transparent edges, not particle spam.

## 6. Acceptance and staged development

A. Layout/asset: Zeus open arena attached to sole summit Pantheon, Poseidon water court, Hades separate new Underworld sanctuary. Validate locate, chunk boundary, existing chest loot, body dimensions and movement. Preview116 is spacing only; no mini boss yet.
B. Native encounter framework and three registered models with full articulated rigs, first awakening by walking into each temple, phase bar, natural animations, no commands. Each boss reaches all five skills (including ultimate at P3), no repetitive two-skill loop.
C. Gameplay VFX loops and collision: move from source water, layered golden lightning, deep gate openings; test hit/safe gap and camera views. Verify actual player survival combat using normal netherite equipment and legendary weapons, each boss solo and with 2 players, near/far acquisition, parry/dash timing, loss/reset, save/reopen, real reward and no duplication.
D. Iterate on recorded native gameplay, separate short video per boss or one combined full showcase; include animations, distinct phases, test locations, effects and sounds. Avoid claiming implementation complete before genuine native gameplay and balancing.
