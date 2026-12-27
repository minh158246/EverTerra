# Apeiron Preview89-C actual client audit

Immutable SHA256: BF40B2E3D9CC22C788535435B2945F1EB50E7757FA7AF2CD854B0105607DDF60. Minecraft 26.3 Fabric Java25 with Better Combat 3.2.2, PAL 1.2.10, Cloth Config 26.3.172 and Trinkets 4.2.1.

All 12 actual keyboard casts, native model and VFX draws, actual damage to stationary and moving witnesses, cast cleanup and swap cancellation passed. First native startup exited -1073741819; retry same immutable artifact succeeded, code 0.

936 actual frame captures (312 samples x 3 cameras), six-tick sampling presented at 30fps with repeated frames, no interpolation or captured audio. Both exported 720p H.264 clips decoded correctly. Local Output/alpha/Preview89-C-Apeiron-Weapon-Showcase: part 1 skills 01-06, 133.2s; part 2 skills 07-12, 147.6s. Not cinematic shader lensing, no normal FPS or remote multiplayer benchmark.

```text
[12:38:46] [Test thread/INFO] (Minecraft) [STDOUT]: APEIRON AUDIT Astral Rupture actual uses 0 -> 1 stationary HP [30.0, 26.0, 61.0, 65.0, 30.0, 22.0, 69.0, 100.0, 100.0, 100.0, 69.0, 65.0] moving HP 0.0 displacement 1.431223253025188 model/main/impact/lock 493/568/1094/925 stillActive=false
[12:39:24] [Test thread/INFO] (Minecraft) [STDOUT]: APEIRON AUDIT Primordial Disorder actual uses 1 -> 2 stationary HP [30.449997, 30.449997, 30.449997, 30.449997, 30.449997, 30.449997, 57.199997, 57.199997, 100.0, 100.0, 30.449997, 100.0] moving HP 30.449997 displacement 1.4400000000000004 model/main/impact/lock 539/620/1287/852 stillActive=false
[12:39:59] [Test thread/INFO] (Minecraft) [STDOUT]: APEIRON AUDIT Event Horizon actual uses 2 -> 3 stationary HP [36.0, 0.0, 0.0, 0.0, 0.0, 36.0, 36.0, 36.0, 36.0, 36.0, 36.0, 36.0] moving HP 0.0 displacement 1.431223253025188 model/main/impact/lock 492/567/83/0 stillActive=false
[12:40:45] [Test thread/INFO] (Minecraft) [STDOUT]: APEIRON AUDIT Cosmic Unmaking actual uses 3 -> 4 stationary HP [0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0] moving HP 0.0 displacement 1.4400000000000004 model/main/impact/lock 649/743/923/0 stillActive=false
[12:41:34] [Test thread/INFO] (Minecraft) [STDOUT]: APEIRON AUDIT World Seam actual uses 4 -> 5 stationary HP [0.0, 0.0, 0.0, 0.0, 36.0, 0.0, 0.0, 36.0, 0.0, 0.0, 36.0, 36.0] moving HP 0.0 displacement 1.0615083607772484 model/main/impact/lock 697/806/675/508 stillActive=false
[12:42:06] [Test thread/INFO] (Minecraft) [STDOUT]: APEIRON AUDIT Primordial Genesis actual uses 5 -> 6 stationary HP [0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 50.0, 50.0, 0.0, 50.0] moving HP 0.0 displacement 1.0615083607772484 model/main/impact/lock 436/498/859/1222 stillActive=false
[12:42:47] [Test thread/INFO] (Minecraft) [STDOUT]: APEIRON AUDIT Chaos Sea actual uses 6 -> 7 stationary HP [0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0] moving HP 0.0 displacement 1.0615083607772484 model/main/impact/lock 578/663/313/0 stillActive=false
[12:43:20] [Test thread/INFO] (Minecraft) [STDOUT]: APEIRON AUDIT Law Dissolution actual uses 7 -> 8 stationary HP [0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0] moving HP 0.0 displacement 1.431223253025188 model/main/impact/lock 458/527/447/0 stillActive=false
[12:43:52] [Test thread/INFO] (Minecraft) [STDOUT]: APEIRON AUDIT Causality Break actual uses 8 -> 9 stationary HP [0.0, 0.0, 0.0, 100.0, 0.0, 0.0, 0.0, 100.0, 100.0, 100.0, 100.0, 100.0] moving HP 0.0 displacement 1.0615083607772484 model/main/impact/lock 439/504/987/1296 stillActive=false
[12:44:24] [Test thread/INFO] (Minecraft) [STDOUT]: APEIRON AUDIT Probability Collapse actual uses 9 -> 10 stationary HP [38.75, 38.75, 38.75, 38.75, 38.75, 38.75, 38.75, 38.75, 100.0, 100.0, 38.75, 100.0] moving HP 38.75 displacement 1.4400000000000004 model/main/impact/lock 483/557/675/1108 stillActive=false
[12:45:01] [Test thread/INFO] (Minecraft) [STDOUT]: APEIRON AUDIT Primordial Convergence actual uses 10 -> 11 stationary HP [0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0] moving HP 0.0 displacement 1.4400000000000004 model/main/impact/lock 699/800/192/0 stillActive=false
[12:45:53] [Test thread/INFO] (Minecraft) [STDOUT]: APEIRON AUDIT Before Existence actual uses 11 -> 12 stationary HP [0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0] moving HP 0.0 displacement 1.9200000000000004 model/main/impact/lock 997/1142/1086/603 stillActive=false
[12:45:56] [Test thread/INFO] (Minecraft) [STDOUT]: APEIRON CANCELLATION PASS no stale cast or rendering
[12:45:56] [Test thread/INFO] (Minecraft) [STDOUT]: ALPHA PASS Apeiron 12 real keyboard casts with three views and server damage audits
```

## Sodium representative smoke
Exact C, Sodium 0.9.3-beta.5+mc26.3, same BC/PAL/Trinkets and isolated lightweight-statue fixture: Astral Rupture pass, 12 samples x 3 views, real moving and stationary damage, model/main/impact/lock 369/408/767/644, clean shutdown. First test inadvertently omitted HeadOnly and was manually stopped during expensive vanilla statue VoxelShape construction before reaching world; not a Sodium incompatibility. This is not a full Sodium 22-skill or normal startup benchmark.
[12:51:08] [Test thread/INFO] (Minecraft) [STDOUT]: APEIRON AUDIT Astral Rupture actual uses 0 -> 1 stationary HP [30.0, 26.0, 61.0, 65.0, 30.0, 22.0, 69.0, 100.0, 100.0, 100.0, 69.0, 65.0] moving HP 0.0 displacement 1.431223253025188 model/main/impact/lock 369/408/767/644 stillActive=false
[12:51:08] [Test thread/INFO] (Minecraft) [STDOUT]: ALPHA PASS Apeiron 1 real keyboard casts with three views and server damage audits
