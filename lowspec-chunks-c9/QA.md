# LowSpec Chunks Alpha 2 – QA

Artifact: `lowspec-chunks-0.1.0-alpha.2+mc26.3.jar`; SHA-256 `9992564b75488882fb341d5daa735ebb487f0cebaa5cdce397afd79b87f806da`. Exact lab JAR `03bf5653c323f3d822ffc2dfdce943a0bd8aaa1151160e6bed2fbad33dcadd09`; compared every archive entry, only `fabric.mod.json` version differs. No EverTerra module or world format changes. Minecraft 26.3, Java 25, Fabric API; seed 42 and -91234567, isolated QA only. C9 companion set: P144.25 G / Height Engine storagefix.2.

## Native realm generation and storage

Each of the two seeds tests a physical outer-route chunk in Penglai (realm 5, Y=7488–7871, 384×16×16=98,304 positions). Command `realm 5 … 0` completes one target, zero failures, one transient ticket at peak. Pause before the job leaves it idle, resume works; repeated command leaves all blocks unchanged; reopened save has `frontierGenerated=0` and the saved realm mask (bit 5 only). The preloader does not regenerate other realms.

| Seed | Nonair cells | Canonical full block state SHA-256 (live = stored = reload) |
|---|---:|---|
| 42 | 11,738 | `2b76c8933ee31c02c376dd98f0c7652d338a31d9e5263a786fb6754e2b17bd5b` |
| -91234567 | 9,821 | `7adb61fdcb1db67c8705d5bcfc288d5be0933297e937f684c0509f40ab316a33` |

196,608 distinct positions across two seeds, all full state names and properties match runtime, Anvil region save and reopen. Stored heightmaps and target-band biomes match after reopening both worlds. Earlier runtime-ID hashes differed across a restart; a first canonical compare also differed on 4,221 stored default-state notations (water level 0 and kelp age 0 omitted by the codec). No block names differed. Correct comparison resolves actual registered default properties and compares expanded canonical states; no tolerance for changed state values. The verified final binary's classes are byte-identical to the realm-tested lab JAR. Large radius and every realm not exhaustively tested; C9's original Frontier logic is reused, not replaced.

## Standalone Fabric, exact release JAR

- Create and reopen both PASS. C9-only command refuses correctly when C9 absent; normal 3×3 pregen completes 9/9, 0 errors, peak 2/2. Pause, resume, cancel, refusal of concurrent jobs and coordinate handling tested.
- 7,680 synthetic heightmap checks per run, 13,824 same-input values per run on 9 actual chunks. All 43,008 checks across the two runs match. The unmodified heightmap implementation and optimized version see the same native section states.
- Isolated 72 calculations: create 55.97 ms vanilla / 11.01 ms add-on; reload 54.65 ms vanilla / 35.25 ms add-on. This measures only heightmap calculations, not overall chunk generation or FPS.
- Preparation complete in 4,779 ms create and 1,597 ms reload; revisiting the prepared 9 chunks took 13.0 ms and 4.8 ms in these dedicated server tests. Preparation time is separate from later visits.

## Native client

Exact released JAR native integrated C9 client: **PASS** (seed 42, sodium-fabric-0.9.3-beta.5+mc26.3.jar, OpenGL, 10/10 district views, native normal exit, exact six companion checksums). Built-in preparation command 9/9 chunks, zero failures, peak 1/1. At the pre-prepared location client center became visible in 6318 ms after teleport (preparation excluded). Reported cold district center arrivals: 10 samples, median 365.5 ms, max 9104 ms. This is a functional smoke and illustrative timing, not an A/B FPS benchmark. The native renderer was not given an artificially reduced visual quality to claim an FPS gain.

## Limits

Earlier alpha.1 C9 same-input heightmap results were positive, but a naturally cold 12-point route was slower than the baseline. Alpha.2 adds an explicit realm-aware preparation operation, not a promise of faster cold chunk generation. Do not assume it fixes a 41-second hitch or increases FPS. Cache Core experiments are independent and not included. Test a copy of the world before using with extra renderer/optimization mods. No player saves or installed files touched.
