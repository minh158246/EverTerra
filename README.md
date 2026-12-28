# EverTerra Next

Fabric world generation and mythology mod for Minecraft 26.3. Build with Temurin Java 25 and the included Gradle wrapper.

## Latest playable preview: 119 - Artemis Conjured Moonlight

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
