# Preview89-C Aion actual game audit

Exact immutable JAR SHA256: BF40B2E3D9CC22C788535435B2945F1EB50E7757FA7AF2CD854B0105607DDF60.

Minecraft 26.3, Fabric, Java25; OpenGL Intel Iris Xe; Better Combat Fabric 3.2.2+26.3, Cloth Config 26.3.172, PAL 1.2.10, Trinkets 4.2.1. Dedicated server actual C all ten verified; client first three from original C run, remaining seven from tail3 after refining only the fixture. There was one native startup access violation before world creation (retry succeeded), and earlier Epoch fixture incorrectly moved away from targets and sampled attack speed before equipment synchronization. Corrected actual client proves damage and exact attribute restoration. All 10 skill casts, native model, cooldown, real server effects, three views; actual six-tick samples, no interpolation, silent footage. Third person rear. Overhead first three center-cropped for readability; later camera height adjusted by skill radius. Frozen screenshot/camera swap FPS values are NOT ordinary gameplay benchmarks.

## Dedicated audit
```text
[12:05:20] [Server thread/INFO] (Minecraft) [STDOUT]: AION89 PASS Moment of Decay actual target HP 2400.0 -> 1758.0, position (0.5, 110.0, -9.5), cooldown denied
[12:05:21] [Server thread/INFO] (Minecraft) [STDOUT]: AION89 PASS Temporal Lock actual target HP 2400.0 -> 2201.1000366210938, position (0.5, 110.0, -9.5), cooldown denied
[12:05:23] [Server thread/INFO] (Minecraft) [STDOUT]: AION89 PASS Temporal Paradox actual target HP 2400.0 -> 1775.5499877929688, position (0.5, 110.0, -9.5), cooldown denied
[12:05:25] [Server thread/INFO] (Minecraft) [STDOUT]: AION89 PASS Epoch Acceleration actual target HP 2400.0 -> 2165.8248901367188, position (2.431315553098555, 110.0, -2.4), cooldown denied
[12:05:27] [Server thread/INFO] (Minecraft) [STDOUT]: AION89 PASS End of Ages actual target HP 2400.0 -> 1387.5, position (0.5, 110.0, -9.5), cooldown denied
[12:05:30] [Server thread/INFO] (Minecraft) [STDOUT]: AION89 PASS Temporal Reversal actual target HP 2400.0 -> 2400.0, position (0.5, 110.0, -9.5), cooldown denied
[12:05:32] [Server thread/INFO] (Minecraft) [STDOUT]: AION89 PASS Chrono Step actual target HP 2400.0 -> 2400.0, position (0.5, 110.0, -9.5), cooldown denied
[12:05:33] [Server thread/INFO] (Minecraft) [STDOUT]: AION89 PASS Future Severance actual target HP 2400.0 -> 2016.0, position (0.5, 110.0, -9.5), cooldown denied
[12:05:35] [Server thread/INFO] (Minecraft) [STDOUT]: AION89 PASS Eternal Recurrence actual target HP 2399.7919921875 -> 2139.7919921875, position (0.5, 110.0, -9.5), cooldown denied
[12:05:38] [Server thread/INFO] (Minecraft) [STDOUT]: AION89 PASS Ultimate authority balance 1383.0 versus 1012.5
[12:05:38] [Server thread/INFO] (Minecraft) [STDOUT]: AION89 PASS Absolute Time Zero actual target HP 2400.0 -> 1017.0, position (0.5, 110.0, -4.5), cooldown denied
[12:05:39] [Server thread/INFO] (Minecraft) [STDOUT]: AION89 PASS unsafe Chrono Step destination denied
[12:05:41] [Server thread/INFO] (Minecraft) [STDOUT]: AION89 PASS swap interruption canceled active cast and restored attribute
[12:05:41] [Server thread/INFO] (Minecraft) [STDOUT]: ALPHA PASS aion-dedicated-weapon 10 real server spells, armor, projectile freeze, cooldown, history, no early damage, cancellation
```

## Client skills 1–3
```text
[12:20:56] [Render thread/INFO] (everterra_next/olympian_pal_cast) Installed optional PAL divine cast layer everterra_next:divine_cast_native at priority 2100
[12:22:06] [Test thread/INFO] (Minecraft) [STDOUT]: AION FILM 01-Moment-of-Decay 21 frame-triples, step=6
[12:22:06] [Test thread/INFO] (Minecraft) [STDOUT]: AION FROZEN CAPTURE FPS 01-Moment-of-Decay min=3 avg=15.736842105263158 cap=45; not unfrozen gameplay
[12:22:06] [Test thread/INFO] (Minecraft) [STDOUT]: AION NATIVE RENDER PASS 01-Moment-of-Decay 960 geometry frames
[12:22:06] [Test thread/INFO] (Minecraft) [STDOUT]: AION SKILL PASS 01-Moment-of-Decay HP 2400.0 -> 1758.0 pos (0.5, 280.0, -9.5) health 20.0 cooldown denied
[12:22:43] [Test thread/INFO] (Minecraft) [STDOUT]: AION FILM 02-Temporal-Lock 23 frame-triples, step=6
[12:22:43] [Test thread/INFO] (Minecraft) [STDOUT]: AION FROZEN CAPTURE FPS 02-Temporal-Lock min=6 avg=15.476190476190476 cap=45; not unfrozen gameplay
[12:22:44] [Test thread/INFO] (Minecraft) [STDOUT]: AION NATIVE RENDER PASS 02-Temporal-Lock 1054 geometry frames
[12:22:44] [Test thread/INFO] (Minecraft) [STDOUT]: AION SKILL PASS 02-Temporal-Lock HP 2400.0 -> 2201.1000366210938 pos (0.5, 280.0, -9.5) health 20.0 cooldown denied
[12:23:20] [Test thread/INFO] (Minecraft) [STDOUT]: AION FILM 03-Temporal-Paradox 24 frame-triples, step=6
[12:23:20] [Test thread/INFO] (Minecraft) [STDOUT]: AION FROZEN CAPTURE FPS 03-Temporal-Paradox min=8 avg=19.40909090909091 cap=45; not unfrozen gameplay
[12:23:20] [Test thread/INFO] (Minecraft) [STDOUT]: AION NATIVE RENDER PASS 03-Temporal-Paradox 1094 geometry frames
[12:23:21] [Test thread/INFO] (Minecraft) [STDOUT]: AION SKILL PASS 03-Temporal-Paradox HP 2400.0 -> 1775.5499877929688 pos (0.5, 280.0, -9.5) health 20.0 cooldown denied
```

## Client skills 4–10
```text
[12:28:43] [Render thread/INFO] (everterra_next/olympian_pal_cast) Installed optional PAL divine cast layer everterra_next:divine_cast_native at priority 2100
[12:30:08] [Test thread/INFO] (Minecraft) [STDOUT]: AION FILM 04-Epoch-Acceleration 30 frame-triples, step=6
[12:30:08] [Test thread/INFO] (Minecraft) [STDOUT]: AION FROZEN CAPTURE FPS 04-Epoch-Acceleration min=4 avg=13.964285714285714 cap=45; not unfrozen gameplay
[12:30:08] [Test thread/INFO] (Minecraft) [STDOUT]: AION NATIVE RENDER PASS 04-Epoch-Acceleration 1344 geometry frames
[12:30:08] [Test thread/INFO] (Minecraft) [STDOUT]: AION EPOCH CLIENT ATTR PASS baseline=0.10000000149011612/1.4500000476837158 peaks=[0.1550000014901161, 2.850000047683716] final=0.10000000149011612/1.4500000476837158; dedicated C independently verifies attributes
[12:30:09] [Test thread/INFO] (Minecraft) [STDOUT]: AION SKILL PASS 04-Epoch-Acceleration HP 2400.0 -> 2191.0 pos (0.7664640828398879, 280.0, -2.4) health 20.0 cooldown denied
[12:31:08] [Test thread/INFO] (Minecraft) [STDOUT]: AION FILM 05-End-of-Ages 36 frame-triples, step=6
[12:31:08] [Test thread/INFO] (Minecraft) [STDOUT]: AION FROZEN CAPTURE FPS 05-End-of-Ages min=6 avg=16.352941176470587 cap=45; not unfrozen gameplay
[12:31:08] [Test thread/INFO] (Minecraft) [STDOUT]: AION NATIVE RENDER PASS 05-End-of-Ages 1658 geometry frames
[12:31:08] [Test thread/INFO] (Minecraft) [STDOUT]: AION SKILL PASS 05-End-of-Ages HP 2400.0 -> 1543.4249267578125 pos (0.5, 280.0, -9.5) health 20.0 cooldown denied
[12:31:42] [Test thread/INFO] (Minecraft) [STDOUT]: AION FILM 06-Temporal-Reversal 18 frame-triples, step=6
[12:31:42] [Test thread/INFO] (Minecraft) [STDOUT]: AION FROZEN CAPTURE FPS 06-Temporal-Reversal min=8 avg=16.4375 cap=45; not unfrozen gameplay
[12:31:42] [Test thread/INFO] (Minecraft) [STDOUT]: AION NATIVE RENDER PASS 06-Temporal-Reversal 822 geometry frames
[12:31:42] [Test thread/INFO] (Minecraft) [STDOUT]: AION SKILL PASS 06-Temporal-Reversal HP 2400.0 -> 2400.0 pos (0.5, 280.0, -9.5) health 20.0 cooldown denied
[12:32:07] [Test thread/INFO] (Minecraft) [STDOUT]: AION FILM 07-Chrono-Step 13 frame-triples, step=6
[12:32:07] [Test thread/INFO] (Minecraft) [STDOUT]: AION FROZEN CAPTURE FPS 07-Chrono-Step min=4 avg=18.0 cap=45; not unfrozen gameplay
[12:32:08] [Test thread/INFO] (Minecraft) [STDOUT]: AION NATIVE RENDER PASS 07-Chrono-Step 592 geometry frames
[12:32:08] [Test thread/INFO] (Minecraft) [STDOUT]: AION SKILL PASS 07-Chrono-Step HP 2400.0 -> 2400.0 pos (0.5, 280.0, -9.5) health 20.0 cooldown denied
[12:32:37] [Test thread/INFO] (Minecraft) [STDOUT]: AION FILM 08-Future-Severance 20 frame-triples, step=6
[12:32:37] [Test thread/INFO] (Minecraft) [STDOUT]: AION FROZEN CAPTURE FPS 08-Future-Severance min=11 avg=18.72222222222222 cap=45; not unfrozen gameplay
[12:32:38] [Test thread/INFO] (Minecraft) [STDOUT]: AION NATIVE RENDER PASS 08-Future-Severance 894 geometry frames
[12:32:38] [Test thread/INFO] (Minecraft) [STDOUT]: AION SKILL PASS 08-Future-Severance HP 2400.0 -> 2016.0 pos (0.5, 280.0, -9.5) health 20.0 cooldown denied
[12:33:19] [Test thread/INFO] (Minecraft) [STDOUT]: AION FILM 09-Eternal-Recurrence 26 frame-triples, step=6
[12:33:19] [Test thread/INFO] (Minecraft) [STDOUT]: AION FROZEN CAPTURE FPS 09-Eternal-Recurrence min=8 avg=17.916666666666668 cap=45; not unfrozen gameplay
[12:33:19] [Test thread/INFO] (Minecraft) [STDOUT]: AION NATIVE RENDER PASS 09-Eternal-Recurrence 1174 geometry frames
[12:33:19] [Test thread/INFO] (Minecraft) [STDOUT]: AION SKILL PASS 09-Eternal-Recurrence HP 2372.0 -> 2079.5 pos (0.5, 280.0, -9.5) health 20.0 cooldown denied
[12:34:24] [Test thread/INFO] (Minecraft) [STDOUT]: AION FILM 10-Absolute-Time-Zero 43 frame-triples, step=6
[12:34:24] [Test thread/INFO] (Minecraft) [STDOUT]: AION FROZEN CAPTURE FPS 10-Absolute-Time-Zero min=3 avg=17.463414634146343 cap=45; not unfrozen gameplay
[12:34:25] [Test thread/INFO] (Minecraft) [STDOUT]: AION NATIVE RENDER PASS 10-Absolute-Time-Zero 1926 geometry frames
[12:34:25] [Test thread/INFO] (Minecraft) [STDOUT]: AION SKILL PASS 10-Absolute-Time-Zero HP 2400.0 -> 1017.0 pos (0.5, 280.0, -4.5) health 20.0 cooldown denied
[12:34:32] [Test thread/INFO] (Minecraft) [STDOUT]: AION SAFE STEP PASS blocked destination rejected
[12:34:37] [Test thread/INFO] (Minecraft) [STDOUT]: AION INTERRUPT PASS slot switch restored transient attribute
[12:34:37] [Test thread/INFO] (Minecraft) [STDOUT]: ALPHA PASS Aion all ten actual real key skill casts, three perspectives, damage, cooldown rejection, aging armor, projectile freeze/restore, rewind safety, interruption cleanup
[12:34:39] [Render thread/INFO] (Minecraft) Stopping!
```

## Reproduce
Run the test harness from repository root; pass explicit exact built JAR, -Profile olympian-weapons, -Backend opengl, -LimitStartup, -HeadOnly, -OlympianCosmicAudit, unique -Run, -Java25, and optional -ExtraMod array. -AionStart 3 resumes from fourth skill. Encoder `-Run <first> -TailRun <tail> -TailStart 3 -Step 6` combines actual frames only. Default start0 records all ten. Dedicated runner `-Run <unique> -EverTerraJar <exact jar> -Java25 <JDK path>`. Reproducible launch JSON files are generated by the existing project test setup; no player saves touched.
