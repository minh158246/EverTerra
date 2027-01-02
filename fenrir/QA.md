# Fenrir alpha25 - visual and combat review candidate (2027-01-02)

## Scope and rollback
- Approved alpha20 wolf appearance: unchanged geometry and skin. The alpha20, alpha23 and alpha25 model/skin SHA-256 values match byte-for-byte.
- No summoned wolves, spectral wolf bodies, or detached wolf heads in the attack renderer. The actual Fenrir model remains.
- Three existing skills replaced in their original enum slots (10/11/12): Fetterstorm, Ravenous Trench, Eclipse Hunger. This avoids changing the 15-slot cooldown array or later ordinals, but does not constitute verification of migration of an in-progress old save.
- Devour and Ragnarok rewritten. Skill-specific material palette is separate from the wolf skin; no shader or new dependency required.
- Previous candidate JARs kept in fenrir/build/alpha20 through alpha24. Backups of changed source are in build/fenrir/alpha21-skill-backup, alpha22-vfx-polish-backup, alpha23-palette-backup, alpha24-melee-backup, and alpha25-finale-backup.
- No changes to unrelated bosses/realms.

## Combat / visual identities
All damage is server-authoritative. The path renderer calls the same analytical helpers used to decide hits. Damage numbers below are before phase, rage, player defense and Predation multipliers.

| Move | Main action and new visual identity |
| --- | --- |
| Godbreaker Fang | Swept real jaw contact; curved pressure wakes from the physical fangs. |
| Rending Claws | Alternating physical paw swipes, triple red-gold forward crescent, heavy third slam. |
| Calamity Pounce | Anticipatory crouch, launch, tuck, reach, fore/hind landing; radial rupture and debris at touchdown. |
| Gleipnirs Wrath | Five stone anchor points and actual hollow metal chain links, tightening target cage; escape before closure. |
| Howl of Fimbulwinter | Expanding layered white-blue frost wall and mouth pressure pulses; ground wave can be jumped, shield blocks howl. |
| Vanargandrs Hunt | Physical chase and repeated jaw lunges; not a summoned animal. |
| River of Van | Black-gold poisoned saliva in three turbulent 3D streams; slows and briefly weakens prey. |
| Divine Flesh Rend | Real jaw grab, drag and release; crouch breaks grip. |
| Earthshatter Rampage | Three physical rushes and escalating cracked ground blasts. |
| Fetterstorm | Three sweeping forged chains; 38 damage on live sweep, slowed on hit; jump or move out of the marked sweep. |
| Ravenous Trench | Three separate animated foreclaw excavations; 42 damage on advancing gouge, upward knockback. |
| Eclipse Hunger | Three pairs of opposite dark-red fissures and rising shadow curtains under the eclipse; 54 damage, brief darkness; use angular gaps. |
| Odins Demise | Heavy aimed physical jaw lunge and bite wakes. |
| Devour the Nine Realms | 3 groups of 3 inward-traveling fractured paths, persistent spent fissures and converging slabs. 60 damage on live paths; 75 in final radius 13. |
| Ragnarok End of the Gods | Three charge and slam stages, eight collapsing fetters and radial floor ruptures, final upheaval and expanding aftershock. 67 path / 105 central / 52 aftershock damage. |

Palette: obsidian, saturated blood crimson, hot amber-gold core, restrained ivory frost. Texture atlas for VFX uses 16 authored material cells (512x512). Hollow 3D chains, multi-section fractured rocks, tapering curved slash ribbons, separate soft halo layer and graded luminous edges. The base model texture is unchanged. Visual marks and damaging paths use different timing/opacity; lingering cracks are not damaging.

## Verified checkpoint before alpha25 native run
- alpha20 full native standalone (Bosses dev4), 15 skills, 3 phases, ritual, victory, C9 MythicRealms dev1 seed 42 and solo seed 20270102 create/reload all passed.
- alpha21 build; native initial 3 new pattern hits passed, Devour target at perimeter failed (player not damaged). Test moved target to unobstructed central court. No pass claimed for that failed full attempt.
- alpha23 full actual Minecraft standalone film: all 15 skills and three phases passed, five replacement/reworked pattern tests dealt actual damage; ritual and victory passed. Logged pattern losses: 56.05786 Fetterstorm, 61.95868 Ravenous Trench, 78.16516 Eclipse Hunger, 95.53516 Devour, 121.22833 Ragnarök, with fixture player's high health/other multipliers. Captured 1103 frames, 10 fps encoded (not gameplay FPS).
- alpha25 both JARs built, package verified: 44 bones, 459 cubes, 50 exported anim clips, 92 distinct Ogg payloads, 5 recipes. PatternProbe: 29 live paths, 24,500 geometry/escape/timing checks. PounceProbe: 7,104 pose tests, no terrestrial gait leak; fore contact y 0.480, rear settles y 0.480. LegProbe: 2,120,640 new solves, fixed length error below 1e-6. GaitProbe: 25,200 transition frames, 100,800 leg solves; zero start/end snap, exact segment length.
- Initial alpha25 client process exited with native Windows code -1073741819 before world entry after network TLS error. No gameplay conclusion. Fresh standalone retry passed.

## Native test status (alpha25)
Standalone alpha25 native retry passed: ritual, all 15 skills, three phases, all five active pattern hits, Predation stack cap, resistance, and victory. 1093 video frames, 152.13 seconds of the controlled skill loop. Five pattern damage checks: 56.05786, 61.95868, 78.16516, 95.53516, 121.22833. Initial C9 client exited with native -1073741819 during resource loading, before world entry. Fresh C9 retry PASS on seed 42 with actual MythicRealms-dev1 stack: ritual at (-13352,3072,8712), 0 obstructions in 6534 inner court cells, return to Midgard, saved and exited cleanly. Dedicated solo seed 20270102 create and reload PASS; 6627 pose checks, 7 sites, persisted boss state verified. The test fixture forces the skill selection and has a high-health survival player so every ability can be inspected. It is not a default balance survival victory or multiplayer test. Capture is silent and can report server tick overload under recording; no FPS or playback-audio-quality claim.

## Repeat
From repository root, use Python 3 / JDK 25 / Fabric loader 0.20.1 / MC 26.3 / FFmpeg. Select exactly one Fenrir JAR (solo or C9); test fresh worlds.
- python -u fenrir/build_wolf.py <fresh-tag>
- python -u fenrir/verify.py alpha25
- python -u fenrir/patternprobe.py alpha25
- python -u fenrir/legprobe.py alpha25
- python -u fenrir/pounceprobe.py alpha25
- python -u fenrir/gaitprobe.py alpha25
- .\fenrir\client.ps1 -Tag alpha25 -Trial splitvfxretryfilm
- .\fenrir\client-realms.ps1 -Tag alpha25 -Trial c9mythic
- python -u fenrir/audit.py alpha25 solo 20270102

Do not reuse a prior run name (fixtures create isolated new directories).
