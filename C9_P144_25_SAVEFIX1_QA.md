# C9 P144.25 SaveFix1 — native verification

Targeted fix for the routine `ChunkMap.saveAllChunks(false)` blocking on C9's bounded write queue. Earlier player-session server warnings were 88.912 s, 64.533 s and 40.027 s behind; thread sampling found the server waiting at `C9SaveBackpressureMixin.c9$boundQueue`, then `ChunkMap.save` and `saveChunkIfNeeded`. Those observations motivate the patch; they are not controlled before/after gameplay benchmarks.

## Implementation
- Normal periodic save checks budget, active writes and count **before** native `saveChunkIfNeeded` can mark a chunk saved. Dirty work is added to the existing native eager-save set (no premature clean flag, no detached write loss). Cap 16 active writes per high world; optional autosave starts at most four writes, checks 8 ms deadline between saves. A single snapshot can exceed that budget, so it is not a hard wall-clock cap. Native unload and explicit flush paths are unchanged.
- Only `com/everterra/next/c9/mixin/C9SaveBackpressureMixin.class` changed; all five other EverTerra modules, C9 terrain/art/audio/registry IDs, and format are unchanged. Fabric metadata retains P144.25 to preserve the exact LowSpec Alpha2 realm bridge; the distinct download filename and release tag disambiguate the hotfix. Do not install original and hotfix C9 together.

## Isolated dedicated native test (Minecraft 26.3, Java 25, same seed42 route, 25 chunks)
| Measurement | Original P144.25 | SaveFix1 seed42 | SaveFix1 seed -91234567 |
|---|---:|---:|---:|
| Synchronous non-flush autosave | 4454.430 ms | 10.023 ms | 2.314 ms |
| Dirty target markers immediately afterwards | 0 | 22 | 25 |
| Post-call elapsed to all 25 markers persisted | 1502.938 ms | 5481.593 ms | 3663.664 ms |
| Max post-call tick interval | 53.004 ms | 91.340 ms | 62.121 ms |
| Max active writes after autosave | 9 | 16 | 16 |

All three runs verified 25 exact gold markers from native stored chunk NBT with zero active writes before explicit flush, then clean shutdown and all 25 markers present on reopen. Normal ticks can re-mark chunks dirty; the test verifies actual serialized local block state, not merely dirty counts. v1 test harness was abandoned because empty dedicated server paused; v2 initially used CompoundTag-only palette oracle, independently decoded 25 exact markers after shutdown and corrected StringTag handling in v3.

## Integrated Sodium + LowSpec Alpha2
Exact candidate client passed 10 district views, 9/9 background pregen chunks with 0 failures, and clean exit 0. Prepared arrival was 395 ms on this run. Cold Yggdrasil exploration still showed server backlog (max warning 41.829s, cold first arrival 12623ms). The client test ran while packaging old releases, not a matched cold-load benchmark. Do not claim universal FPS or new-chunk speedup: the fix removes a proven blocking autosave step, work still needs to be serialized and written.

Rollback: replace only the hotfix C9 JAR with original P144.25, keep matching five companions and Height Engine storagefix.2. Backup and use a test copy before upgrade. No mandatory Java args or resource pack.
