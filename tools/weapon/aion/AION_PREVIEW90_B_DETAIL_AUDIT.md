# Preview90-B Aion detail audit

Exact immutable build SHA256: BEB7648DB441396EF1A1C646779AB5E0CBC230E99D5A2A49BF8DB851AAF85AF1. Minecraft 26.3 Fabric, Java25. Same compatibility mods as Preview89-C: Better Combat, PAL, Cloth Config, Trinkets.

The material atlas was increased from 256 to 1024 pixels, with continuous arc mapping, original high-resolution brushed/engraved materials, bright cyan/blue/violet cores and distinct raised 3D glyph geometry. Existing gameplay, keys, hitboxes, item identity and boss visuals unchanged. The static CPU audit samples 19 ages for each of ten cast and ten impact styles, real transformed vertices and finite UV/normal values; per event peaks: 44384 / 38680 / 27576 / 20872 / 30768 / 31784 / 13552 / 14448 / 22992 / 52840 vertices.

Actual C-to-B visual review: less noisy repeated diagonal texture and more consistent material, Roman numerals/optical rails and cleaner energy contrast. This remains Minecraft geometry/texture rendering, not shader bloom. All ten skills in one integrated actual game run, three perspectives, six-tick sampling and no synthetic motion. First-person / rear third-person / overhead; compact skills cropped for presentation only. Videos silent. FPS during early resource-generator contention was approximately 4–8 on frozen screenshot test; after CPU load eased 14.5–21. This is not a standard normal gameplay FPS benchmark.

## Actual client audit
```text
[13:05:54] [Render thread/INFO] (everterra_next/olympian_pal_cast) Installed optional PAL divine cast layer everterra_next:divine_cast_native at priority 2100
[13:08:55] [Test thread/INFO] (Minecraft) [STDOUT]: AION FILM 01-Moment-of-Decay 21 frame-triples, step=6
[13:08:55] [Test thread/INFO] (Minecraft) [STDOUT]: AION FROZEN CAPTURE FPS 01-Moment-of-Decay min=0 avg=4.052631578947368 cap=45; not unfrozen gameplay
[13:08:55] [Test thread/INFO] (Minecraft) [STDOUT]: AION NATIVE RENDER PASS 01-Moment-of-Decay 732 geometry frames
[13:08:55] [Test thread/INFO] (Minecraft) [STDOUT]: AION SKILL PASS 01-Moment-of-Decay HP 2400.0 -> 1758.0 pos (0.5, 280.0, -9.5) health 20.0 cooldown denied
[13:10:00] [Test thread/INFO] (Minecraft) [STDOUT]: AION FILM 02-Temporal-Lock 23 frame-triples, step=6
[13:10:00] [Test thread/INFO] (Minecraft) [STDOUT]: AION FROZEN CAPTURE FPS 02-Temporal-Lock min=0 avg=3.9047619047619047 cap=45; not unfrozen gameplay
[13:10:01] [Test thread/INFO] (Minecraft) [STDOUT]: AION NATIVE RENDER PASS 02-Temporal-Lock 1030 geometry frames
[13:10:01] [Test thread/INFO] (Minecraft) [STDOUT]: AION SKILL PASS 02-Temporal-Lock HP 2400.0 -> 2201.1000366210938 pos (0.5, 280.0, -9.5) health 20.0 cooldown denied
[13:10:56] [Test thread/INFO] (Minecraft) [STDOUT]: AION FILM 03-Temporal-Paradox 24 frame-triples, step=6
[13:10:56] [Test thread/INFO] (Minecraft) [STDOUT]: AION FROZEN CAPTURE FPS 03-Temporal-Paradox min=1 avg=6.409090909090909 cap=45; not unfrozen gameplay
[13:10:57] [Test thread/INFO] (Minecraft) [STDOUT]: AION NATIVE RENDER PASS 03-Temporal-Paradox 1098 geometry frames
[13:10:57] [Test thread/INFO] (Minecraft) [STDOUT]: AION SKILL PASS 03-Temporal-Paradox HP 2400.0 -> 1775.5499877929688 pos (0.5, 280.0, -9.5) health 20.0 cooldown denied
[13:12:16] [Test thread/INFO] (Minecraft) [STDOUT]: AION FILM 04-Epoch-Acceleration 30 frame-triples, step=6
[13:12:16] [Test thread/INFO] (Minecraft) [STDOUT]: AION FROZEN CAPTURE FPS 04-Epoch-Acceleration min=0 avg=5.5 cap=45; not unfrozen gameplay
[13:12:16] [Test thread/INFO] (Minecraft) [STDOUT]: AION NATIVE RENDER PASS 04-Epoch-Acceleration 1328 geometry frames
[13:12:16] [Test thread/INFO] (Minecraft) [STDOUT]: AION EPOCH CLIENT ATTR PASS baseline=0.10000000149011612/1.4500000476837158 peaks=[0.1550000014901161, 2.850000047683716] final=0.10000000149011612/1.4500000476837158; dedicated C independently verifies attributes
[13:12:16] [Test thread/INFO] (Minecraft) [STDOUT]: AION SKILL PASS 04-Epoch-Acceleration HP 2400.0 -> 2142.4073791503906 pos (0.7664640828398879, 280.0, -2.4) health 20.0 cooldown denied
[13:13:35] [Test thread/INFO] (Minecraft) [STDOUT]: AION FILM 05-End-of-Ages 36 frame-triples, step=6
[13:13:35] [Test thread/INFO] (Minecraft) [STDOUT]: AION FROZEN CAPTURE FPS 05-End-of-Ages min=3 avg=7.852941176470588 cap=45; not unfrozen gameplay
[13:13:35] [Test thread/INFO] (Minecraft) [STDOUT]: AION NATIVE RENDER PASS 05-End-of-Ages 1566 geometry frames
[13:13:36] [Test thread/INFO] (Minecraft) [STDOUT]: AION SKILL PASS 05-End-of-Ages HP 2400.0 -> 1387.5 pos (0.5, 280.0, -9.5) health 20.0 cooldown denied
[13:14:10] [Test thread/INFO] (Minecraft) [STDOUT]: AION FILM 06-Temporal-Reversal 18 frame-triples, step=6
[13:14:10] [Test thread/INFO] (Minecraft) [STDOUT]: AION FROZEN CAPTURE FPS 06-Temporal-Reversal min=3 avg=16.0625 cap=45; not unfrozen gameplay
[13:14:10] [Test thread/INFO] (Minecraft) [STDOUT]: AION NATIVE RENDER PASS 06-Temporal-Reversal 826 geometry frames
[13:14:11] [Test thread/INFO] (Minecraft) [STDOUT]: AION SKILL PASS 06-Temporal-Reversal HP 2400.0 -> 2400.0 pos (0.5, 280.0, -9.5) health 20.0 cooldown denied
[13:14:37] [Test thread/INFO] (Minecraft) [STDOUT]: AION FILM 07-Chrono-Step 13 frame-triples, step=6
[13:14:37] [Test thread/INFO] (Minecraft) [STDOUT]: AION FROZEN CAPTURE FPS 07-Chrono-Step min=3 avg=14.545454545454545 cap=45; not unfrozen gameplay
[13:14:37] [Test thread/INFO] (Minecraft) [STDOUT]: AION NATIVE RENDER PASS 07-Chrono-Step 592 geometry frames
[13:14:38] [Test thread/INFO] (Minecraft) [STDOUT]: AION SKILL PASS 07-Chrono-Step HP 2400.0 -> 2400.0 pos (0.5, 280.0, -9.5) health 20.0 cooldown denied
[13:15:09] [Test thread/INFO] (Minecraft) [STDOUT]: AION FILM 08-Future-Severance 20 frame-triples, step=6
[13:15:09] [Test thread/INFO] (Minecraft) [STDOUT]: AION FROZEN CAPTURE FPS 08-Future-Severance min=6 avg=18.055555555555557 cap=45; not unfrozen gameplay
[13:15:09] [Test thread/INFO] (Minecraft) [STDOUT]: AION NATIVE RENDER PASS 08-Future-Severance 898 geometry frames
[13:15:10] [Test thread/INFO] (Minecraft) [STDOUT]: AION SKILL PASS 08-Future-Severance HP 2400.0 -> 2016.0 pos (0.5, 280.0, -9.5) health 20.0 cooldown denied
[13:15:57] [Test thread/INFO] (Minecraft) [STDOUT]: AION FILM 09-Eternal-Recurrence 26 frame-triples, step=6
[13:15:57] [Test thread/INFO] (Minecraft) [STDOUT]: AION FROZEN CAPTURE FPS 09-Eternal-Recurrence min=0 avg=14.916666666666666 cap=45; not unfrozen gameplay
[13:15:57] [Test thread/INFO] (Minecraft) [STDOUT]: AION NATIVE RENDER PASS 09-Eternal-Recurrence 1182 geometry frames
[13:15:58] [Test thread/INFO] (Minecraft) [STDOUT]: AION SKILL PASS 09-Eternal-Recurrence HP 2372.0 -> 2079.5 pos (0.5, 280.0, -9.5) health 20.0 cooldown denied
[13:16:56] [Test thread/INFO] (Minecraft) [STDOUT]: AION FILM 10-Absolute-Time-Zero 43 frame-triples, step=6
[13:16:56] [Test thread/INFO] (Minecraft) [STDOUT]: AION FROZEN CAPTURE FPS 10-Absolute-Time-Zero min=6 avg=21.0 cap=45; not unfrozen gameplay
[13:16:56] [Test thread/INFO] (Minecraft) [STDOUT]: AION NATIVE RENDER PASS 10-Absolute-Time-Zero 1962 geometry frames
[13:16:56] [Test thread/INFO] (Minecraft) [STDOUT]: AION SKILL PASS 10-Absolute-Time-Zero HP 2400.0 -> 1017.0 pos (0.5, 280.0, -4.5) health 20.0 cooldown denied
[13:17:03] [Test thread/INFO] (Minecraft) [STDOUT]: AION SAFE STEP PASS blocked destination rejected
[13:17:08] [Test thread/INFO] (Minecraft) [STDOUT]: AION INTERRUPT PASS slot switch restored transient attribute
[13:17:08] [Test thread/INFO] (Minecraft) [STDOUT]: ALPHA PASS Aion all ten actual real key skill casts, three perspectives, damage, cooldown rejection, aging armor, projectile freeze/restore, rewind safety, interruption cleanup
[13:17:10] [Render thread/INFO] (Minecraft) Stopping!
```

Actual footage saved under Output/alpha/Preview90-Aion; encoded at 1280x720, 30 fps duplicate-frame presentation of six-tick actual gameplay samples.
