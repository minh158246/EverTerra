# Preview90-F Aion volumetric and gloss audit

Exact immutable build SHA256: 3DC5790802A0D7F0A55376DD5E7EA4BCFB2D27D14F6D076AA8297D81DF9DA055. Minecraft 26.3 Fabric, Java25, OpenGL Intel Iris Xe. Better Combat, Cloth Config, PAL, Trinkets as used in C/B.

Aion-only changes after B: deterministic cast-age/normal/view-dependent polished material highlights, saturated cyan/blue/violet/amber palette, 1024 original atlas; no external shader/bloom claim. True connected curved hourglasses with glass bulb/internal volume and thick caps; six-sided/asymmetric tumbling shards; octagonal cage-like time cores with dark casing, bright inset panels, metallic crown and beveled tips; End of Ages core descends toward the existing tick170 pulse, then shatters. Lock/Zero suspended constructs break into descending fragments. No gameplay, keys, item IDs, damage, timing, affected radii or boss edits. Other non-falling visual modes preserve their distinct behavior.

Static mesh numerical audit all 10 modes, cast+impact, 19 age samples each: maximum emitted vertices per mode 46944 / 42256 / 27576 / 20872 / 31856 / 32296 / 13552 / 14448 / 22992 / 59064; finite coordinates, normals and UV. Seven material classes change with cast age and mesh normals in AionGlossAudit.

Actual photo review: Decay first-person frame0007 shows curved cyan glass, visible sand volume, dark thick endcaps, bronze feet. Lock third-person frame0007 shows real suspended beveled pendulums with inset windows. End of Ages third-person frame0024 shows high suspended machine, frame0028 descends with full dimensional body/energy panels, frame0031 solid shattering volumes. Overhead cap opacity is physical construction; eye-level captures better show depth. All ten actual input casts complete in one real game run, including actual movement/rewind/cooldown/damage, three views. Frozen screenshot FPS is not ordinary gameplay benchmark.

## Actual client evidence
```text
[13:51:42] [Render thread/INFO] (everterra_next/olympian_pal_cast) Installed optional PAL divine cast layer everterra_next:divine_cast_native at priority 2100
[13:52:42] [Test thread/INFO] (Minecraft) [STDOUT]: AION FILM 01-Moment-of-Decay 21 frame-triples, step=6
[13:52:42] [Test thread/INFO] (Minecraft) [STDOUT]: AION FROZEN CAPTURE FPS 01-Moment-of-Decay min=11 avg=19.842105263157894 cap=45; not unfrozen gameplay
[13:52:43] [Test thread/INFO] (Minecraft) [STDOUT]: AION NATIVE RENDER PASS 01-Moment-of-Decay 964 geometry frames
[13:52:43] [Test thread/INFO] (Minecraft) [STDOUT]: AION SKILL PASS 01-Moment-of-Decay HP 2400.0 -> 1758.0 pos (0.5, 280.0, -9.5) health 20.0 cooldown denied
[13:53:17] [Test thread/INFO] (Minecraft) [STDOUT]: AION FILM 02-Temporal-Lock 23 frame-triples, step=6
[13:53:17] [Test thread/INFO] (Minecraft) [STDOUT]: AION FROZEN CAPTURE FPS 02-Temporal-Lock min=4 avg=18.0 cap=45; not unfrozen gameplay
[13:53:18] [Test thread/INFO] (Minecraft) [STDOUT]: AION NATIVE RENDER PASS 02-Temporal-Lock 1052 geometry frames
[13:53:18] [Test thread/INFO] (Minecraft) [STDOUT]: AION SKILL PASS 02-Temporal-Lock HP 2400.0 -> 2201.1000366210938 pos (0.5, 280.0, -9.5) health 20.0 cooldown denied
[13:53:50] [Test thread/INFO] (Minecraft) [STDOUT]: AION FILM 03-Temporal-Paradox 24 frame-triples, step=6
[13:53:50] [Test thread/INFO] (Minecraft) [STDOUT]: AION FROZEN CAPTURE FPS 03-Temporal-Paradox min=11 avg=21.09090909090909 cap=45; not unfrozen gameplay
[13:53:50] [Test thread/INFO] (Minecraft) [STDOUT]: AION NATIVE RENDER PASS 03-Temporal-Paradox 1098 geometry frames
[13:53:51] [Test thread/INFO] (Minecraft) [STDOUT]: AION SKILL PASS 03-Temporal-Paradox HP 2400.0 -> 1775.5499877929688 pos (0.5, 280.0, -9.5) health 20.0 cooldown denied
[13:54:32] [Test thread/INFO] (Minecraft) [STDOUT]: AION FILM 04-Epoch-Acceleration 30 frame-triples, step=6
[13:54:32] [Test thread/INFO] (Minecraft) [STDOUT]: AION FROZEN CAPTURE FPS 04-Epoch-Acceleration min=8 avg=19.75 cap=45; not unfrozen gameplay
[13:54:32] [Test thread/INFO] (Minecraft) [STDOUT]: AION NATIVE RENDER PASS 04-Epoch-Acceleration 1358 geometry frames
[13:54:32] [Test thread/INFO] (Minecraft) [STDOUT]: AION EPOCH CLIENT ATTR PASS baseline=0.10000000149011612/1.4500000476837158 peaks=[0.1550000014901161, 2.850000047683716] final=0.10000000149011612/1.4500000476837158; dedicated C independently verifies attributes
[13:54:32] [Test thread/INFO] (Minecraft) [STDOUT]: AION SKILL PASS 04-Epoch-Acceleration HP 2400.0 -> 2142.4073791503906 pos (0.7664640828398879, 280.0, -2.4) health 20.0 cooldown denied
[13:55:18] [Test thread/INFO] (Minecraft) [STDOUT]: AION FILM 05-End-of-Ages 36 frame-triples, step=6
[13:55:18] [Test thread/INFO] (Minecraft) [STDOUT]: AION FROZEN CAPTURE FPS 05-End-of-Ages min=17 avg=21.735294117647058 cap=45; not unfrozen gameplay
[13:55:18] [Test thread/INFO] (Minecraft) [STDOUT]: AION NATIVE RENDER PASS 05-End-of-Ages 1630 geometry frames
[13:55:19] [Test thread/INFO] (Minecraft) [STDOUT]: AION SKILL PASS 05-End-of-Ages HP 2400.0 -> 1387.5 pos (0.5, 280.0, -9.5) health 20.0 cooldown denied
[13:55:51] [Test thread/INFO] (Minecraft) [STDOUT]: AION FILM 06-Temporal-Reversal 18 frame-triples, step=6
[13:55:51] [Test thread/INFO] (Minecraft) [STDOUT]: AION FROZEN CAPTURE FPS 06-Temporal-Reversal min=8 avg=18.6875 cap=45; not unfrozen gameplay
[13:55:51] [Test thread/INFO] (Minecraft) [STDOUT]: AION NATIVE RENDER PASS 06-Temporal-Reversal 810 geometry frames
[13:55:51] [Test thread/INFO] (Minecraft) [STDOUT]: AION SKILL PASS 06-Temporal-Reversal HP 2400.0 -> 2400.0 pos (0.5, 280.0, -9.5) health 20.0 cooldown denied
[13:56:12] [Test thread/INFO] (Minecraft) [STDOUT]: AION FILM 07-Chrono-Step 13 frame-triples, step=6
[13:56:12] [Test thread/INFO] (Minecraft) [STDOUT]: AION FROZEN CAPTURE FPS 07-Chrono-Step min=14 avg=20.727272727272727 cap=45; not unfrozen gameplay
[13:56:12] [Test thread/INFO] (Minecraft) [STDOUT]: AION NATIVE RENDER PASS 07-Chrono-Step 582 geometry frames
[13:56:12] [Test thread/INFO] (Minecraft) [STDOUT]: AION SKILL PASS 07-Chrono-Step HP 2400.0 -> 2400.0 pos (0.5, 280.0, -9.5) health 20.0 cooldown denied
[13:56:40] [Test thread/INFO] (Minecraft) [STDOUT]: AION FILM 08-Future-Severance 20 frame-triples, step=6
[13:56:40] [Test thread/INFO] (Minecraft) [STDOUT]: AION FROZEN CAPTURE FPS 08-Future-Severance min=11 avg=20.555555555555557 cap=45; not unfrozen gameplay
[13:56:40] [Test thread/INFO] (Minecraft) [STDOUT]: AION NATIVE RENDER PASS 08-Future-Severance 898 geometry frames
[13:56:40] [Test thread/INFO] (Minecraft) [STDOUT]: AION SKILL PASS 08-Future-Severance HP 2400.0 -> 2016.0 pos (0.5, 280.0, -9.5) health 20.0 cooldown denied
[13:57:18] [Test thread/INFO] (Minecraft) [STDOUT]: AION FILM 09-Eternal-Recurrence 26 frame-triples, step=6
[13:57:18] [Test thread/INFO] (Minecraft) [STDOUT]: AION FROZEN CAPTURE FPS 09-Eternal-Recurrence min=7 avg=19.041666666666668 cap=45; not unfrozen gameplay
[13:57:18] [Test thread/INFO] (Minecraft) [STDOUT]: AION NATIVE RENDER PASS 09-Eternal-Recurrence 1184 geometry frames
[13:57:19] [Test thread/INFO] (Minecraft) [STDOUT]: AION SKILL PASS 09-Eternal-Recurrence HP 2372.0 -> 2079.5 pos (0.5, 280.0, -9.5) health 20.0 cooldown denied
[13:58:16] [Test thread/INFO] (Minecraft) [STDOUT]: AION FILM 10-Absolute-Time-Zero 43 frame-triples, step=6
[13:58:16] [Test thread/INFO] (Minecraft) [STDOUT]: AION FROZEN CAPTURE FPS 10-Absolute-Time-Zero min=7 avg=20.24390243902439 cap=45; not unfrozen gameplay
[13:58:17] [Test thread/INFO] (Minecraft) [STDOUT]: AION NATIVE RENDER PASS 10-Absolute-Time-Zero 1946 geometry frames
[13:58:17] [Test thread/INFO] (Minecraft) [STDOUT]: AION SKILL PASS 10-Absolute-Time-Zero HP 2400.0 -> 1017.0 pos (0.5, 280.0, -4.5) health 20.0 cooldown denied
[13:58:24] [Test thread/INFO] (Minecraft) [STDOUT]: AION SAFE STEP PASS blocked destination rejected
[13:58:29] [Test thread/INFO] (Minecraft) [STDOUT]: AION INTERRUPT PASS slot switch restored transient attribute
[13:58:29] [Test thread/INFO] (Minecraft) [STDOUT]: ALPHA PASS Aion all ten actual real key skill casts, three perspectives, damage, cooldown rejection, aging armor, projectile freeze/restore, rewind safety, interruption cleanup
[13:58:30] [Render thread/INFO] (Minecraft) Stopping!
```

Actual 6-tick sample footage with no synthetic interpolation, silent, 1280x720 30fps duplicate-frame presentation. Output/alpha/Preview90-Aion-Volumetric.
