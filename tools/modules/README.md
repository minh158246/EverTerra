# EverTerra modular distribution

Install **one** of these:
- The full EverTerra Next JAR (all features, legacy distribution).
- EverTerra Core plus any combination of World, Ocean & Weather and Mythology.

Use matching versions for all four files, with Minecraft 26.3, Fabric Loader 0.20.1+
and Fabric API. Do not install the full JAR alongside Core (same mod ID).

| JAR | Includes |
| --- | --- |
| Core | Shared code, common IDs, pack definitions, integration and scheduler |
| World | Terrain, custom biomes, Nine Heavens, land simulations and world generation |
| Ocean & Weather | Dynamic water, waves, currents, whirlpools, storms, aquatic simulation |
| Mythology | Relics, armor/accessories, skills, bosses, models, audio and items |

Core contains cross-feature implementation classes for compatibility, but only installed
modules register their feature systems and load their assets and mixins. A standalone
Mythology installation can load items and skills on a vanilla world; natural mythic
temples and regional progression are intended to be used with World. Physical Poseidon
sea-manipulation visuals and abilities are part of Mythology; full natural marine
simulation needs Ocean & Weather.

Ocean & Weather works by itself on the vanilla Overworld, using exposed real
ocean water and loaded depth for currents, local storm/wave fields, and bounded
local eddy validation. It does not activate freshwater terrain carving without
World. Large planetary circulation surveys depend on the World preset; standalone
ocean commands use the loaded local coast/water domain instead. A native audit
checks current at the surface and depth, nonzero oscillating waves, absence of
false land/isolated-cave current, default marine pack, and no freshwater carving.


### Saves

The registry namespace stays `everterra_next`. For migration from the full mod,
**back up the save, install all four matching JARs, then open the copied save first**.
Never remove World or Mythology from an existing world containing their custom
dimension/biome/block/item/entity IDs. Omitting a module is intended for a new world.
Don't install only part of the suite to test a save that has already used all features.

### Build

`python tools/modules/package_modules.py path/to/full.jar path/to/output`

This creates four version-matched JARs and a manifest of sizes and SHA-256 hashes.
`tools/modules/test-server-matrix.ps1` is an isolated native-server smoke test;
it creates fresh test worlds under build and optionally migrates an explicitly
selected copy of an earlier test world.
