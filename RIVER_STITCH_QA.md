# RiverStitch alpha3 — Native QA
- Graph: canonical 2048-block basin owner, downhill spill gates, priority flood, cost-based flat routing, upstream accumulation; overlapping 512-block windows no longer solve independently. Closed depressions have explicit local retention. Primary surface terrain sampler and all C9 realms, bosses, wind/current physics assets unchanged.
- Synthetic 3 seeded terrain cases: 10 actual cross-2048 seams, 381 marine entries; order stable, no cycles, uphill grades or area/discharge decrease in measured interior links. Additional closed bowl: one terminal, 21 retained cells.
- Minecraft 26.3 actual seed 42 region 1536×1536 around (-4119,-11): old 976 active routes, 104 cross-512 connections, 33 directions inconsistent, 17 uphill, 18 catchment drops, 15 inactive inland continuations, 327 starts into 7 cycles. Alpha3 786 active routes, 49 cross-512, zero all defects above.
- Seed 42 coastal region (-2320,-5232): 184 land cells, 37 active routes, 7 sea outlets, zero seams/cycles faults. Eight confirmed block-water probes at 2 bifurcating estuaries; not proof of navigation along every entire river.
- Actual dedicated seed 12345: 952 selected nodes, 55 seam links, zero direction mismatch/reciprocal/uphill/drop/missing continuation/cycle. Both native sessions completed and saved cleanly.
- Existing HydrologyDiagnostics and FreshwaterEcologyDiagnostics both passed on exact alpha3 binaries, including existing cascade, current, ecology and bank behavior. Alpha3 synthetic and native verification passed.
- Width hierarchy now half-width 1.20 + 0.53 sqrt(catchment), bounded 1.8–16; minor stream cutoff 5 cells, main join 24, restrained node displacement, lowland bends, fewer speculative side branches. Ocean, aquatic ecology and gear preserved.
- No global coverage or FPS promise, no existing-save migration. New worlds recommended; old generated chunks do not regenerate. Surface routing is deterministic and still uses bounded watersheds; potential retention basins marked, not infinite planet-scale exact hydrology.

[Full installation](https://github.com/minh158246/EverTerra/releases/download/v1.0.0-c9-preview.144.25-mythic-realms.dev4-riverstitch.alpha3/EverTerra-C9-P144.25-MythicRealms-dev4-RiverStitch-alpha3-FULL-INSTALL.zip)
SHA-256: `76c2f3531f40518ccf22288a5f26823a5d5a683574f4856ad55d807d96a74995`.
