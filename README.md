# EverTerra Next

Fabric world generation and mythology mod for Minecraft 26.3. Build with Temurin Java 25 and the included Gradle wrapper.

## Latest downloadable playtest: C9 P144.25 — Living Streets

[Download P144.25 Living Streets](https://github.com/minh158246/EverTerra/releases/tag/v1.0.0-c9-preview.144.25) for Minecraft 26.3 / Fabric Loader 0.20.1 / Java 25 / compatible Fabric API. Six matching modules; existing P144.24 users replace only C9. Create a new Nine Heavens world for updated generation; back up your saves. Native realm districts, improved routes, bazaar merchants/visitors, scoped lighting and save optimization. Still a playtest: cold chunk loading can hitch.

**Vietnamese player documentation:** [Full guide](EVERTERRA_GUIDE_VI.md) · [All recipe JSON references](EVERTERRA_RECIPES_VI.md) · [Loot and ID reference](EVERTERRA_LOOT_VI.md) · [Exact native QA and limitations](C9_P144_25_RELEASE_QA.md).

## Earlier public preview: Perf419 - Nine Heavens + Performance

[Download Perf419 (six matching modules)](https://github.com/minh158246/EverTerra/releases/tag/v1.0.0-perf419). Minecraft 26.3 / Fabric Loader 0.20.1 / Java 25 / Fabric API 0.166.0+26.3. Install all six JARs from this release; never install duplicate modules or the older monolithic height mod. For existing Art418 six-module installations, replace Core and Mythology only. No Art416–418 resource pack is required.

- Nine Heavens: native Overworld Y=-2032..14399, nine realms connected by Yggdrasil; standalone Height Engine 1.0.0 and C9 P144.14 are separate modules. Use a backed-up instance and the correct world preset; never load extended-height saves without the Engine.
- P144.14 progression: regional resources, loot, recipes, temples and trophies. Art418 includes 11 native 32px and 54 premium 64px item icons, integrated into the mods.
- Perf419: exact statue voxel collisions, 252 retired assets removed, equivalent Chaos CPU geometry optimizations. No changes to gameplay, skills, active sounds or texture resolution. [Native checks and benchmark limitations](tools/art/PERF419_RELEASE_QA.md).
- [Architecture and third-party credits](C9_ARCHITECTURE_SOURCES.md). Current C9 source is in `src/c9`; height engine sources and build tools are in `tools/height14400`. The standard Gradle build does not by itself package the six-module height/C9 distribution. Use the Release's tested binaries for gameplay.

## Previous public preview: 131 – Olympian Combat & Layered Sound

[Download Preview131 (four matching modules)](https://github.com/minh158246/EverTerra/releases/tag/v1.0.0-preview.131). Minecraft 26.3 / Fabric / Java 25. Install all four matching JARs; never mix versions or install the monolith alongside Core.

- P129 combat is the stable baseline. P130 refines 63 positional sound effects in mono 48 kHz without changing any game logic. P131 is client-only visual/animation polish for Zeus, Poseidon and Hades, with all server gameplay and verified P128 water physics preserved.
- Three native 78–79-second Survival fights, 15/15 natural skills, 337/337 client audio cues matched, 20,287 integrated animation checks. [Native verification and changes](tools/worldgen/OLYMPIAN_COMBAT_PREVIEW131.md).
- Previous public release: [Preview119](https://github.com/minh158246/EverTerra/releases/tag/v1.0.0-preview.119).

## Previous public preview: 119 - Artemis Conjured Moonlight

[Download Preview119 (four modules)](https://github.com/minh158246/EverTerra/releases/tag/v1.0.0-preview.119). Minecraft 26.3 / Fabric / Java 25. Install all four matching modules; never mix versions or use the monolith alongside Core. [Preview118 rollback](https://github.com/minh158246/EverTerra/releases/tag/v1.0.0-preview.118).

- Artemis: ammo-free conjured lunar arrows, passive and hostile mob acquisition, corrected X real collision and live R homing, stronger damage. Dedicated actual Survival and native client input tests passed, including Sodium/Better Combat/PAL/Trinkets. [Artemis mechanics and QA](tools/worldgen/ARTEMIS_AMMO_FREE_PREVIEW119.md).
- Zeus, Poseidon and Hades: five distinct skills each, immediately available in a single phase; smoother collision-aware pursuit and articulated cast poses. Three completely redesigned original classical Greek deity silhouettes with flowing robes, distinct held implements, and independently designed lightning, water, and underworld VFX.
- Six EverTerra Creative tabs: Weapons, Armor, Accessories & Relics, Materials & Ores, Blocks, Bosses & Rituals (102 distinct items).
- The Preview117 temples and progression are retained. Chronos: three seed-dependent clock dials; Chaos: four physical trophies at the four deity pedestals. New worlds/fresh temple chunks still needed when upgrading from pre-117 generated temples.
- [Mechanics and QA](tools/worldgen/OLYMPIAN_MOTION_PREVIEW118.md), [modular distribution](tools/modules/README.md). [Previous progression details](tools/worldgen/OLYMPIAN_RITES_PREVIEW117.md).

## Development workflow
- Keep changes in the local project; commit each meaningful, verified build/test milestone.
- Push verified checkpoints to the owner's public GitHub repository.
- Keep game saves, test worlds, cache, build binaries, downloaded reference material, local logs and credential files out of source control.
- See HANDOFF.md for the latest tested checkpoint, test commands, boss progression and rollback.
- Respect third-party asset and dependency rights. See bundled credits; public visibility does not grant a blanket redistribution license.

## Work on another computer

Clone the public repository once:

```powershell
git clone https://github.com/minh158246/EverTerra.git
cd EverTerra
java -version
.\gradlew.bat build
```

Use Java 25; set JAVA_HOME to that JDK if Gradle uses another version. The first build needs internet access to resolve Gradle, Loom, Minecraft, Fabric Loader and Fabric API. Afterward, `.\gradlew.bat --offline build` can use the local cache. The compiled JAR is in `build/libs`; use Minecraft 26.3 with the correct Fabric Loader/Fabric API. A development client can be launched via `.\gradlew.bat runClient`. On an already cloned machine, `git pull --ff-only` before starting changes.

The source, original Chronos authored model, reproducible converters and Gradle wrapper are versioned. Large caches, archived builds, local screenshots/videos, and Minecraft worlds are deliberately excluded. Back up a particular world separately if you need its player inventory, seed edits and generated chunks on another machine. Test-only optional mod JARs and launch files under build are machine-local; do not copy credentials or caches to GitHub.
