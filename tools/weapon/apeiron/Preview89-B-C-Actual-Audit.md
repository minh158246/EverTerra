# Apeiron — actual Preview89 B/C server audit

## Verified artifact and evidence

- **Preview89 B**: `build/everterra-next-preview89-ascendant-b.jar`
  - SHA-256: `9B8A238EEC4B7E334D132462BA1828538BF02820B313B793068BDE38812DEBC4`
  - 12 real server casts, `build/alpha-server-apeiron-preview89-b2/audit-stdout.txt`.
  - Controlled Horizon item attraction, `build/alpha-server-apeiron-preview89-b-horizon/audit-stdout.txt`.
- **Preview89 C**: `build/everterra-next-preview89-ascendant-c.jar`
  - SHA-256: `BF40B2E3D9CC22C788535435B2945F1EB50E7757FA7AF2CD854B0105607DDF60`
  - Dedicated all-12 test, `build/alpha-server-apeiron-preview89-c/audit-stdout.txt`.
  - Exact server audit completed at 12:07:20 local, 27 Dec 2026, process saved/stopped.
  - `ALPHA PASS apeiron-dedicated all twelve real casts, lock centers/timing, stationary+moving targets, allies/safe exterior, item pull, cooldown, durability, cleanup`.

## C result matrix

Fixture: actual Minecraft survival server player with Apeiron; 12 stationary 400-HP test golems and one 400-HP moving golem; collision-resolved witness motion. One allied/protected and one safe-exterior golem separately checked. Instability naturally increased across casts (no artificial charge gate). Damage totals below are across the 13 hostile witnesses, not an individual damage stat.

| Page / key | Skill | Total inflicted HP | Moving witness final HP | Main / impact / lock / cleanup requests |
|---|---|---:|---:|---|
| 1 / V | Astral Rupture | 541.0 | 322.0 | 1 / 10 / 10 / 1 |
| 1 / B | Primordial Disorder | 640.5 | 330.6125 | 1 / 12 / 6 / 1 |
| 1 / R | Event Horizon | 1197.6 | 262.88 | 1 / 1 / 0 / 1 |
| 1 / Z | Cosmic Unmaking | 1855.75 | 257.25 | 1 / 10 / 0 / 1 |
| 1 / X | World Seam | 1672.0 | 231.0 | 1 / 6 / 5 / 1 |
| 2 / V | Primordial Genesis | 1175.0 | 297.5 | 1 / 8 / 7 / 1 |
| 2 / B | Chaos Sea | 2775.0 | 175.0 | 1 / 3 / 0 / 1 |
| 2 / R | Law Dissolution | 1495.0 | 285.0 | 1 / 5 / 0 / 1 |
| 2 / Z | Causality Break | 1102.5 | 242.5 | 1 / 9 / 9 / 1 |
| 2 / X | Probability Collapse | 735.0 | 338.75 | 1 / 6 / 6 / 1 |
| 3 / V | Primordial Convergence | 2834.0 | 182.0 | 1 / 2 / 0 / 1 |
| 3 / B | Before Existence | 3328.0 | 144.0 | 1 / 10 / 7 / 1 |

- **Actual target locks:** Astral Rupture 10 independently sampled live hostile positions, Primordial Disorder 6, Primordial Genesis 7 and Causality Break 9. Each lock was verified against an actual eligible target position where the skill uses target-based locks.
- **Immutable lock and exact delay:** Astral Rupture, World Seam, Primordial Genesis, Causality Break, Probability Collapse and Before Existence matched every lock to a later impact at identical coordinates and its exact specified delay. No continuing homing after an immutable lock.
- **Ultimate balance:** B center witness received only 64 HP from Before Existence versus 218 from Convergence. C adds four separate central impulses at t156, 178, 204, 232. Exact C center witness damage **256 > 218** (+17.43%). All 13 hostile witnesses reached 144/400 HP; safe exterior and ally untouched. No terrain damage.
- **Horizon physical control:** B initially motionless item stack had 0.0 blocks displacement across a 30-tick control. Actual cast drew it from 7.082824 to 0.032080 blocks from the well center; three items preserved; rebound/displacement 12.159779 blocks. Exact C reproduced those radial measurements. Other casts' zero-initial-velocity item stack stayed still.
- All modes rejected duplicate activation during active cast and post-cast cooldown; successful casts consumed exactly one survival durability point and one item-use stat; no kill requirement.
- Every mode terminated, emitted exactly one cleanup request, left protected ally and exterior witness untouched, and preserved arena floor. Real swap during Astral windup prevented subsequent impact and emitted exactly one caster cleanup request.
- No global tick freezing by gameplay, permanent block mutations or item deletion were introduced; accelerated test tick rate is test harness-only.

## Test implementation and limitations

- Test source: `tools/alpha/apeiron-weapon/ApeironServerAudit.java`; test-only observer `ApeironVisualAuditMixin.java`; isolated launcher `run-dedicated.ps1`.
- Visual-stage counts are actual server send requests observed at the authoritative method, not claimed network delivery to a remote client or rendered frames. All damage and movement assertions used real Minecraft entities.
- Preview89 A actual client Astral run rendered 406 main, 778 impact, 656 lock frames and dealt real damage, but native weapon geometry counter was 0 (baked fallback shown). Root cause: missing `RelicModelResolverMixin` and `RelicRenderStateMixin` in client Mixin registration. Registration and textured native/world rendering added in B/C, pending actual client review as of this report.
- C full three-camera capture will be run only on the exact artifact after boss GPU recording. Planned: real keyboard G pages/V/B/R/Z/X, stationary/moving targets, item transformation frame counters, daylight/dusk, cleanup, first/third/overhead; optional Better Combat, PAL, Cloth Config and Trinkets from previously tested installation.
- Dedicated tests do not verify audio by listening, shader appearance, full real multiplayer packet delivery, client FPS/Sodium compatibility or native C rendering. Do not claim those as verified until the client/multiplayer tests run.
