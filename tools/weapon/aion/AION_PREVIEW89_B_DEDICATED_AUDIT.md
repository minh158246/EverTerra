# Aion Preview89-B dedicated test result

Exact immutable JAR `build/everterra-next-preview89-ascendant-b.jar`, SHA-256 `9B8A238EEC4B7E334D132462BA1828538BF02820B313B793068BDE38812DEBC4`.
Minecraft 26.3, Fabric, Java 25; actual dedicated server, isolated flat arena, survival embedded connection, 80 TPS accelerated test. The test player is held on valid ground to exercise the real shared server history sampler, because it is an embedded player without a movement client. No game-client render or audio playback claim from this audit.

All ten server spells passed:
- AION89 PASS Moment of Decay actual target HP 2400.0 -> 1758.0, position (0.5, 110.0, -9.5), cooldown denied
- AION89 PASS Temporal Lock actual target HP 2400.0 -> 2201.1000366210938, position (0.5, 110.0, -9.5), cooldown denied
- AION89 PASS Temporal Paradox actual target HP 2400.0 -> 1775.5499877929688, position (0.5, 110.0, -9.5), cooldown denied
- AION89 PASS Epoch Acceleration actual target HP 2400.0 -> 2165.8248901367188, position (2.431315553098555, 110.0, -2.4), cooldown denied
- AION89 PASS End of Ages actual target HP 2400.0 -> 1387.5, position (0.5, 110.0, -9.5), cooldown denied
- AION89 PASS Temporal Reversal actual target HP 2400.0 -> 2400.0, position (0.5, 110.0, -9.5), cooldown denied
- AION89 PASS Chrono Step actual target HP 2400.0 -> 2400.0, position (0.5, 110.0, -9.5), cooldown denied
- AION89 PASS Future Severance actual target HP 2400.0 -> 2016.0, position (0.5, 110.0, -9.5), cooldown denied
- AION89 PASS Eternal Recurrence actual target HP 2399.7919921875 -> 2139.7919921875, position (0.5, 110.0, -9.5), cooldown denied
- AION89 PASS Absolute Time Zero actual target HP 2400.0 -> 1470.0, position (0.5, 110.0, -4.5), cooldown denied
- AION89 PASS unsafe Chrono Step destination denied
- AION89 PASS swap interruption canceled active cast and restored attribute
- ALPHA PASS aion-dedicated-weapon 10 real server spells, armor, projectile freeze, cooldown, history, no early damage, cancellation

Additional enforced assertions: real five-stack armor debuff and clean removal for Decay, hostile arrow zero velocity/no-gravity and restored gravity after Lock, actual Epoch movement and attack attribute modifiers and restored values, Reversal restored past HP 40 and historical position, Step restored historical position, Future Severance dealt no early damage before delayed hit, Recurrence used eligible melee/damage history and consumed it, duplicate active cast and persistent per-slot cooldown denied for each mode, occupied destination rejected, swapping weapon interrupted Epoch and restored movement speed. Full exact log kept local under `build/alpha-server-aion-preview89-b/audit-stdout.txt`. Tests exited cleanly.

Actual client native model/render, each of ten key-triggered three-camera timelines, sound playback and Sodium compatibility must be reported separately. This is provisional mechanics evidence, not a visual completion claim.
