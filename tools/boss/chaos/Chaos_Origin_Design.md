# Chaos — The Uncreated Origin (EverTerra Next)

Original implementation based on Minh's Dec 27 design conversation, *Tìm hiểu Chaos*. This is a primordial manifestation, not a darkness-only god or a recolored Chronos. Design references include Greek Khaos, Hundun/Hongmeng, creation mythology, cosmic horror and Eastern cultivation fiction; no copied character assets or audio.

## Manifestations

| Phase | HP | Silhouette and material |
|---|---|---|
| 1 The First Manifestation | >75% | 12-block ivory/silver celestial body, exposed cosmic core, two articulated arms, floating crown and separate legs. |
| 2 The Fractured Reality | 75–50% | Four arms, widening armor gaps, independent exposed fragments, silver/cobalt and cyan. |
| 3 The Formless Sovereign | 50–25% | Six arms; lower body dissolves into irregular moving cosmic streams; orbiting shards and unstable chest. |
| 4 Before Creation | ≤25% | Six detached arms and cosmic tendrils, reduced fragmented breastplate, wider independent orbit formations and core. |

Entity body hitbox 4.2 × 11.8 blocks, actual mesh built by the repo-native hierarchical renderer `OlympusBossModels.drawChaosOrigin`, with correct joint pivots and fingers. The model is editable Java geometry and original 1024px material atlas generator. No new GeckoLib dependency or fake exported geometry was introduced. Phase changes supply real geometry, 40-tick transition movement / protection, distinct materials and core glow. 24 separate gesture parameter sets plus layered continuous hovering, arm/crown/orbit, phase, hit reaction, reconstruction/shift movement; the design goal of 80 separate authored GeckoLib animation files is not represented as completed. The existing Chronos renderer and time law path stay separate.

## Complete current ability roster

All durations, warnings, exact impact ticks, caps and reachable geometry live in `ChaosOriginLaw`. Cast indices are zero-based; commands `everterra boss cast 0..23` on a debug Chaos, `phase 1..4`, `status`, spawn and reset. The six new skills per phase unlock cumulatively; Before Existence is once per real encounter. All targeted drops use independent server position snapshots and no tracking after lock.

| # | Skill | Damage mechanic | Visual signature |
|---:|---|---|---|
| 01 | Primordial Genesis | Four target disks | Newborn celestial bodies, mint/gold and white cores |
| 02 | Celestial Ruin | Ten individually locked meteor strikes | Crimson molten descending matter, cracks, debris |
| 03 | Unstable Creation | Four transforming target constructs | Iridescent seed growth, branches and crystal morphs |
| 04 | Primordial Pulse | Three annular waves with gaps | Body compression and layered spherical energy |
| 05 | Eightfold Chaos | Alternating eight radial sectors, final convergence | Eight curved structures, differentiated colors |
| 06 | Genesis Cataclysm | Five recorded impacts followed by dome burst | A newborn rotating cosmos collapses |
| 07 | Reality Fracture | Six locked circular ruptures | Volumetric blue/cyan spatial fractures |
| 08 | Abyssal Singularity | Local pull then collapse | Black center, electric accretion layers, debris |
| 09 | Dimensional Inversion | Three locked gravity pockets, local lift/slow falling | Cyan volume, rotating floating matter |
| 10 | Spatial Cataclysm | Three paired colliding disk regions | Thick intersecting dimensional surfaces |
| 11 | Mirror of Possibilities | Seeded stable manifestation impacts | Translucent mirror fragments and spectral bodies |
| 12 | World Devourer | Pull, enlarging waves and final convergence | Living dimensional wound and accretion wells |
| 13 | Chaos Sea | Local currents and five bounded waves | Three-dimensional flowing cosmic surface |
| 14 | Law Dissolution | Local three announced rules, three sector impacts | Rotating 3D law structures and collapse |
| 15 | Causality Break | Five separately locked delayed impact locations | Connected seals and curved cosmic chains |
| 16 | Probability Collapse | Seeded stable sector pattern with safe sectors | Fading candidate patterns, readable final pattern |
| 17 | Entropy Storm | Five sector waves, armor-reducing Entropy stacks | Ash-green decaying matter and orbital storm |
| 18 | Formless Incarnation | Six recorded giant hand strikes | Large independent animated spectral palms |
| 19 | Return to Origin | Two circular waves with safe gaps | Floating fragments withdraw toward a primordial core |
| 20 | Void Bloom | Six individually locked growth/impact zones | Three-dimensional curved cosmic petals |
| 21 | Primordial Convergence | Three localized opposing-force collisions | Orbiting black-crimson / ivory-gold spheres |
| 22 | Annihilation of Laws | Three sector impacts and final disk | Layered rotating geometry fractures |
| 23 | Rebirth of Cosmos | Four expanding damage waves | Expanding original cosmic bodies and layered shells |
| 24 | Before Existence | Six recorded impacts, final broad safe-gap explosion | 22-second increasingly formless multi-layered manifestation, sea, abyss and cosmos |

Exact authoritative damage shape and the client warning share geometry. Damage limited to the loaded, reachable local arena; no global game rule changes, forced chunks, permanent terrain destruction or rewind of Chronos. Final ultimate visual radius up to 60 blocks; actual damaging radius is bounded to 38 for the existing temple space. The eightfold / probability / sector warnings retain escape wedges. The configurable camera shake respects the client's own damage tilt/screen effect controls.

## Director and audio

Phase gating, recent-use avoidance, least-used repertoire, position snapshots; stationary-target weighting, limited decaying damage-category resistance, instability (0–100) with visual intensity and priority for major spells, local safe spatial reposition and bounded post-shift recovery. The boss does not read inputs. Entropy is a capped original status and subtracts 1.5 armor per stack, expires/cleans up; other short-lived status/physics effects use local bounded server logic. No permanent shield bubble.

16 original category-specific charge/impact SFX from `tools/ore/chaos_origin_audio.py`; four synchronized original additive ambient score stems from `tools/ore/chaos_origin_music.py`. Client activates layers as phases advance, uses MUSIC volume category and stops its own tracks when the player leaves the encounter. No extracted film music or copied source assets. Visual atlas is original generated material compatible with the native vanilla renderer; no custom shader required. Sodium must be tested separately (not assumed). Player weapon skills and Temporal Collapse assets remain unmodified.

## Tests

- `tools/alpha/run-boss-server.ps1 -ChaosOriginOnly` exact JAR dedicated world: 24 real hits/24 safe exterior checks, ten independent moving player snapshots for Celestial Ruin, natural AI full repertoire and Chronos skill-1 regression.
- `tools/alpha/run-client.ps1 -Profile olympus-bosses -BossTimeAudit -BossChaosOriginReview -BossVenueFilm -BossFilmOnly chaos -BossArenaReplay ...`: actual render in existing isolated Chaos temple, 24 skill timelines, four real-tick scenes per cast and four phases.
- Runtime scripts and original generated assets are kept in Git; logs, videos and test worlds remain local. Actual results must be recorded in HANDOFF/evidence for the exact final jar.

Verified Preview88-F: see HANDOFF and Output/alpha/Preview88-Chaos-Origin/VERIFIED-PREVIEW88.txt. Added -ChaosRitualOnly real altar/damage-driven transition audit and -BossVisualQuick four-form review. Exact F server gameplay byte-identical to E; Chronos locked assets/classes unchanged.
