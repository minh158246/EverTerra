# Native schematic miniature import (local private build)

The two direct imports preserve the actual authored block shape and material palette, not a pose approximation. Public distribution permission has not been established. The author explicitly states that the following free schematics may be used on servers/maps/videos; credit MazaVili is retained here and in the generator manifest.

- Poseidon: MazaVili, https://www.planetminecraft.com/project/minecraft-poseidon-greek-god-of-the-sea-statue-free/ (original free source archive `PoseidonSt_Schem.rar`; structure `PoseidonSt127.schem`)
- Athena: MazaVili, https://www.planetminecraft.com/project/minecraft-athena-greek-goddess-statue-free-schematic/ (official free Patreon https://www.patreon.com/MazaVili/posts/minecraft-athena-158926699, archive `AthenaSt_Schem.rar`; structure `AthenaSt126.schem`)

Both archives were downloaded by the user's authorized assistant; listed with UnRAR and extracted only data files. The `.schem` files are in `Output/alpha/OlympianSchematicImports/<God>/`; never put raw source archive/files into the mod JAR. Exact source SHA256, dimensions, native bounds, counts and attribution are in `tools/olympian/statue-manifest.json`. No locked/paid schematics were copied.

## Geometry and performance

`schematic_import.py` reads native Sponge schematic and Java structure NBT without external libraries. Deterministic volume-weighted resampling selects exact overlap/material contribution into the 1/16 block lattice; uniform scale preserves aspect ratio. Poseidon = 5×8.8125×4.75 blocks; Athena = 5×7.5×4.0625 blocks. Poseidon's front is posed to north (source 180-degree rotation); Athena retains the broad side-profile front of the reference view. Center anchor 7 physically occupied in source plinth. All existing 250 part IDs, facing and prayer remain unchanged.

`schematic_bake.py` bakes both via material-aware greedy merging and omits completely occluded cube faces globally, while collision uses material-independent disjoint exact occupancy. 1/8 source-derived inventory icons lower item rendering cost. Actual block model geometry uses exact integer native 0..16 coordinates; no external model-renderer dependency. Newly designed original Ananke is also baked from 1/16 `ananke_color_prototype.py`, with distinct colored textures. Remaining 14 models are unchanged; SHA256 comparison of 2,328 older block model JSONs found zero differences.

Validation commands:
- `python tools/olympian/generate-statues.py`
- `python tools/olympian/validate-schematic-bake.py`
- Separate Java 25 direct javac check passed; root handles actual in-game tests and build.

All actual exposed voxel surfaces are represented in generated JSON. Source-only original/model preview comparison: `Output/alpha/OlympianSchematicImports/Schematic-Source-vs-Miniature.png`. Existing archive copies, previous playable JAR and references remain untouched.
