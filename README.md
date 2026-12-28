# EverTerra Next

Fabric world generation and mythology mod for Minecraft 26.3. Build with Temurin Java 25 and the included Gradle wrapper.

## Latest playable preview: 115 - Mythic Regions Expanded

[Download Preview115 (four modules)](https://github.com/minh158246/EverTerra/releases/tag/v1.0.0-preview.115). Minecraft 26.3 / Fabric / Java 25. Install all four matching modules for the full experience (Core, World, Ocean & Weather, Mythology). Do not mix versions or use the monolithic JAR at the same time.

**Use a new world for the new geography.** Back up existing saves; already generated chunks are not rebuilt and newly generated chunks use different region positions. [Preview114 rollback](https://github.com/minh158246/EverTerra/releases/tag/v1.0.0-preview.114) preserves the previous layout.

- Separate, larger Kunlun, Penglai, Olympus, Elysium, Tartarus, Avalon and Yggdrasil terrain. Tested on five seeds: all 33 named biome zones and spaced structures.
- Olympus temple minimum center distance increased from 303 to 666 blocks; Frontier landmarks at least 512 blocks; Penglai minor landmarks at least 160 blocks and at least 240 away from sanctuaries.
- Native Minecraft: 33 biome and 30 structure locate commands, all 30 types verified in generated terrain. Existing Artemis Lunar Lotus and other relics unchanged.
- [World generation QA and numbers](tools/worldgen/REGIONAL_SCALE_PREVIEW115.md), [Nine Heavens and Yggdrasil research](tools/worldgen/NINE_HEAVENS_YGGDRASIL_RESEARCH.md).
- Compile source via Gradle with `-Pmod_version=1.0.0-preview.115`; package using `tools/modules/package_modules.py`. Exact tested release binaries and manifest are attached to the release. See [modular distribution](tools/modules/README.md).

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
