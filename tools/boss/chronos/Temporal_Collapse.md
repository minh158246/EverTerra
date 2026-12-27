# Temporal Collapse — native EverTerra integration

Source: Minh's authored design in the Chronos 3D Model Creation chat; supplied Temporal_Collapse_Kit geometry, animation, sound effects and test imported without using the separate replacement JAR.

Canonical skill 1 / server index 0. Phase 2, range 1–28, cooldown 600 ticks after completion. 168 tick one-shot at 20 Hz. The effect center locks once at target feet.

* Tick 0–19: raise both arms, three volumetric golden clock rings and stationary outer hour markers.
* 20–55: local Slowness I; 56–79: Slowness II and three contracting clock rings.
* 80: 18 HP raw magic damage within 14 blocks; escape beyond outer marks.
* 96: 8 HP raw magic damage within 6 blocks; escape violet core after main hit.
* 97–155: short residual Slowness I, no additional damage.
* 156–167: field ends; animation blends into combat pose.

Damage height +/-3.4 blocks; two windows, 26 raw HP total, server ray/eligibility checks. No global tick freeze, no permanent world edits. Camera shake respects accessibility settings.

Native renderer uses exact GeckoLib-format authored pose clip (without requiring GeckoLib runtime), CollapseGeometry, CollapseVisual, CollapsePose, TemporalCollapse and custom sound effects. Existing 9 other Chronos temporal signatures stay in slots 1–9; Chaos remains unchanged. Debug in an isolated world: /everterra boss test chronos, /everterra boss phase 2, /everterra boss cast 0. Structural tests in CastTest.java; running-game audits in tools/alpha/olympus-boss-server and tools/alpha/olympus-bosses.
