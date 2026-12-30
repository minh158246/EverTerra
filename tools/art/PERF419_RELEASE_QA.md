# Perf419 native verification

PERF419 - VERIFIED RELEASE (2026-12-30)
Baseline: Art418 six-module P144.14, Fabric 26.3 / Java25. Updated only Core and Mythology. Fabric metadata unchanged for dependency compatibility. Four other JARs byte-identical. No resource pack required, no gameplay, HP, skills, textures resolution or VFX densities reduced.
Collision: new exact 16^3 grid occupancy helper for generated model boxes, legacy path for out-of-grid future geometry. Offline production helper verified ALL 22,560 rotated part slots, 84 direct old-v-new BooleanOp.NOT_SAME comparisons pass. Direct full grid construction 153.08ms vs sample old 11293.55ms/new 1.64ms. Actual client normal startup no QA flags: 18 gods register 386ms and 439ms on two runs; setting user -> EverTerra initialized 1s vs baseline 169s. Full baseline crashed at 194s; both fixed native runs completed. Actual native statue placement, anchor, collision ray tests passed 428 placed parts: Zeus126, Chaos165, Chronos137.
Assets: Mythology 131260170 ->106596328 bytes (125.179 ->101.658MiB, -18.8%). Removed 232 unmapped legacy OGG, 11 retired PNG, 9 metadata; all 4900 retained JAR entries exact SHA match. Native final 129 Art418 hashes, 195 render contexts, 577 sound files, 545 sound-event mappings, 252 retired assets absent, exit0. Src paths moved out of source to verified retired-source-backup, no baseline delete. Active textures unchanged.
Chaos: no model/texture replacement. Procedural renderer skip non-matching geometry passes, reuse ring points and trig, fewer repeated normal transforms, fused native vertex writer; 486 sample streams (81 poses, all 24 casts + phases, both detail levels and 3 pass choices) bit-identical positions/UV/color/overlay/light/normals and order, logs SHA BD0F4315200A9C6EFD554D935B695341C695623E3B9105ACF19C9F079454C4D0.
Benchmark: 1600x900, Iris Xe OpenGL, render3, no shader/Sodium, AFK cap disabled, flat isolated repeatable skill fixtures. Art418 baseline used light statue diagnostic flag only, new run without flags; no statues rendered in combat. Native comparisons are not universal and do not isolate every variable, boss position changes and startup jitters affect results. Celestial Ruin 30.47→37.04 FPS (+21.6%), ultimate 20.77→21.67 (+4.3%), idle 24.04→22.50 (repeat 37.32→33.54), not a stable idle FPS gain; Chaos remains expensive. Chronos measurements not a new optimization claim. Keep quality; any deeper GPU model changes need separate equivalent visual test.
Replace Core and Mythology only, keep other four Art418 modules. Existing worlds preserved. Disable any old Art416-418 resource pack. No GitHub update.
BASELINE:
MYTHBENCH idle-empty-1 frames=966 FPS=138.18 p95=10.46ms p99=11.84ms spikes50=0 ticks=140 tickP95=3.75ms heapMiB=1178
MYTHBENCH Chaos-idle frames=178 FPS=24.04 p95=64.53ms p99=79.51ms spikes50=44 ticks=140 tickP95=6.77ms heapMiB=1257
MYTHBENCH Chaos-look-away frames=149 FPS=29.18 p95=59.44ms p99=71.82ms spikes50=16 ticks=100 tickP95=3.63ms heapMiB=1213
MYTHBENCH Chaos-idle-repeat frames=185 FPS=37.32 p95=42.05ms p99=51.44ms spikes50=4 ticks=100 tickP95=3.30ms heapMiB=1242
MYTHBENCH Chaos-Celestial-Ruin frames=290 FPS=30.47 p95=59.38ms p99=72.28ms spikes50=21 ticks=186 tickP95=3.37ms heapMiB=1402
MYTHBENCH Chaos-Before-Existence frames=497 FPS=20.77 p95=70.55ms p99=88.06ms spikes50=154 ticks=441 tickP95=3.11ms heapMiB=1205
MYTHBENCH idle-empty-2 frames=968 FPS=138.42 p95=9.14ms p99=9.74ms spikes50=0 ticks=140 tickP95=2.12ms heapMiB=910
MYTHBENCH Chronos-idle frames=438 FPS=87.81 p95=20.94ms p99=23.67ms spikes50=2 ticks=100 tickP95=3.52ms heapMiB=899
MYTHBENCH Chronos-skill-0 frames=1007 FPS=119.32 p95=11.99ms p99=15.77ms spikes50=0 ticks=169 tickP95=3.15ms heapMiB=1164

PERF419:
MYTHBENCH idle-empty-1 frames=966 FPS=138.34 p95=9.85ms p99=10.89ms spikes50=0 ticks=140 tickP95=2.87ms heapMiB=1067
MYTHBENCH Chaos-idle frames=167 FPS=22.50 p95=67.53ms p99=71.84ms spikes50=59 ticks=140 tickP95=6.68ms heapMiB=1725
MYTHBENCH Chaos-look-away frames=101 FPS=14.96 p95=89.84ms p99=93.40ms spikes50=84 ticks=100 tickP95=6.14ms heapMiB=1297
MYTHBENCH Chaos-idle-repeat frames=169 FPS=33.54 p95=40.67ms p99=58.63ms spikes50=3 ticks=100 tickP95=7.15ms heapMiB=1664
MYTHBENCH Chaos-Celestial-Ruin frames=346 FPS=37.04 p95=43.12ms p99=54.45ms spikes50=5 ticks=186 tickP95=5.42ms heapMiB=1130
MYTHBENCH Chaos-Before-Existence frames=527 FPS=21.67 p95=76.83ms p99=91.92ms spikes50=151 ticks=441 tickP95=3.54ms heapMiB=1178
MYTHBENCH idle-empty-2 frames=970 FPS=138.74 p95=8.82ms p99=9.40ms spikes50=0 ticks=140 tickP95=1.70ms heapMiB=1076
MYTHBENCH Chronos-idle frames=576 FPS=114.29 p95=12.79ms p99=16.09ms spikes50=1 ticks=100 tickP95=3.14ms heapMiB=1620
MYTHBENCH Chronos-skill-0 frames=1044 FPS=123.69 p95=12.02ms p99=18.19ms spikes50=2 ticks=169 tickP95=2.91ms heapMiB=1240


CPU geometry ABBA paired fresh JVM microbenchmark (isolated mesh, not FPS): median 7.265 -> 3.1255ms, -56.98%, all 8 measured rounds per variant. Log build/perf419-chaos/cpu-bench-alternating.txt.
