# EverTerra Next

Fabric world generation and mythology mod for Minecraft 26.3. Build with Temurin Java 25 and the included Gradle wrapper.

## Latest playable preview: 114 - Lunar Lotus

Download the version-matched JARs from [Preview114 Releases](https://github.com/minh158246/EverTerra/releases/tag/v1.0.0-preview.114). Install Core and the optional World, Ocean & Weather, and Mythology modules (all four for the complete experience). Do not combine with old EverTerra versions or the monolithic JAR. Back up existing saves before migrating.

Artemis Eternal Moonhunt includes guided normal arrows, five active skills, and the Final Eclipse: three-moon charge, a detailed translucent lunar lotus at actual impact, real attraction, and layered radial shockwaves. The installed modular build has been tested in the native Minecraft client with Sodium; LowSpec 0.4.0 is optional.

Rebuild the source with `.gradlew.bat -Pmod_version=1.0.0-preview.114 build`, then package it with `python tools/modules/package_modules.py build/libs/everterra-next-1.0.0-preview.114.jar playable/Preview114-modular`. See [modular distribution](tools/modules/README.md) for details. The release contains the exact tested binaries and SHA-256 manifest.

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
