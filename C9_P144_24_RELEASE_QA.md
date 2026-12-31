# EverTerra Nine Heavens P144.24 — Realm Bearer playtest

C9 SHA-256: `c25995dd92337d11c39fb4782e2ad3ccc4807fa7cec389c243632071b7178a24`

## Changes
- New-world World Tree has a continuous fluted hollow bole, real curved branching supports, forked roots and larger leaf crowns. Ten realm cores are arranged around the vertical axis; playable land extends through Frontier beyond the cores. The existing travel and unlock system remains.
- True Overworld height remains Y=-2032..14399; the nine realm centers are 1536, 3072, 4608, 6144, 7680, 9216, 10752, 12288, 13824. Playable bands are 384 blocks thick, separated by 1152 blocks. Nether Root is below the first realm.
- Distant rendering uses cached curved branch rings. Near the physical branches in the aerial gaps, native render-distance fog is moved past the loaded rim so it no longer creates a false bright slit. Environmental fog, clouds, existing realm weather, render distance and section isolation are preserved.
- P144.23 pixel art and the five other release modules are unchanged. Existing save stamps preserve the legacy architecture; a new Nine Heavens world is needed to see the full new tree.

## Native QA (Minecraft Java 26.3, Fabric, Java 25)
The exact K release differs from the fully tested I build (`c0313063d379f2bfe93bca0bcc5b23052d0a6e6537071d7f361ef581dc9ca4da`) in two client-only class entries, `C9Horizon.class` and `C9FogMixin.class`. Every other ZIP entry and all five other module JARs were individually checked byte-identical. Server and world-generation results below are from I; the final exact K build passed both native renderer/interaction routes.

| Check | Result |
|---|---|
| Offline geometry / multi-seed survey | PASS |
| Seed 42 dedicated create and reopen | PASS, 10 seams, 9 cores, 9,801 anchors, digest 362809191 retained |
| Seed 20261231 expedition create/reopen | PASS, 10 realms, 4414 route cells, 40 signs, 10 loot/claims |
| Negative-seed wildlife and frontier routes | PASS, native entity and world checks |
| P144.21 and P144.22 cloned saves | PASS, stamp and reopen |
| Exact public P144.23 cloned world | PASS; legacy 64 columns, no new shell at tested gap samples, identical digest -1328688189 after reopen |
| Vanilla landscape and native expedition/outer routes | PASS, 10 realms + 9 outer sites; 20 nature and 45 structure/resident/outer screenshots inspected |
| Final K actual Vanilla/OpenGL and Prism/Sodium | PASS, seven camera positions each, native physical bark, real Midgard station/altar interaction, Norn Compass and walking descent; both clean exits |
| Final K isolation | PASS: both renderers 0 foreign pixels / 94080 same-band pixels |
| Visual seam review | PASS at the sampled Midgard, Penglai and Crown camera locations on both renderers; removed bright native distance-fog rim without inflated proxy geometry |

### Frame intervals (one captured run per renderer, 4 chunks, requested cap 60)
K Prism/Sodium mean ms per camera: 33.38 / 33.42 / 33.38 / 35.74 / 34.23 / 33.61 / 35.60. p95: 42.18 / 36.93 / 39.54 / 48.02 / 39.27 / 42.00 / 37.87. K Vanilla mean: 33.87 / 33.95 / 33.61 / 45.65 / 33.37 / 33.90 / 34.03. These are local samples around 28–30 FPS, not a general FPS guarantee. Cold teleports and chunk generation can still cause substantial stalls on low-spec hardware. Distant proxies remain simplified, and foliage/architectural silhouette can be improved in later art passes. Not tested with every third-party LOD renderer, shader, or modpack.

## Installation
Use Java 25, Minecraft 26.3, Fabric Loader and compatible Fabric API. Install the six EverTerra JARs from the same set; do not keep the older C9 JAR or a combined version beside it. Existing P144.23 installs can replace just C9. Use a fresh Nine Heavens world to see Realm Bearer; back up existing saves. No separate Java height flag or resource pack needed for client. Dedicated mode requires the existing dedicated flag and world preset. Start at low render distance (2–4 chunks), increase after checking frame times. A new world can take time to prepare; do not force-close during active saving. The release is a verified playtest, not a claim of perfect art or universal mod compatibility.