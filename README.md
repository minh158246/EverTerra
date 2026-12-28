# EverTerra Next

Fabric world generation and mythology mod for Minecraft 26.3. Build with Temurin Java 25 and the included Gradle wrapper.

## Latest playable preview: 116 - Lone Summit / Scattered Sacred Complexes

[Download Preview116 (four modules)](https://github.com/minh158246/EverTerra/releases/tag/v1.0.0-preview.116). Minecraft 26.3 / Fabric / Java 25. Install the four matching modules for the full experience. Never mix versions or use the monolith alongside Core.

**Use a new world for the new layout.** Back up existing saves. Already generated chunks are not rebuilt; old temple positions and new generation may differ. [Preview115 rollback](https://github.com/minh158246/EverTerra/releases/tag/v1.0.0-preview.115) preserves the previous clustered Olympus layout.

- Grand Olympian Pantheon is the sole temple on its summit (floor Y260). Other six temple types occupy distinct mountain regions. Five model seeds passed, nearest temple center distances 11.5–15.4k blocks, all 33 biome zones. Native Minecraft + Sodium verified actual seven temples, chests and the two relocated Chaos/Chronos altars, six Olympus biome commands and all seven temple locate commands.
- All other Preview115 expanded regions and Preview114 Artemis/equipment remain unchanged.
- [Olympus spacing proof](tools/worldgen/OLYMPUS_SCATTER_PREVIEW116.md), [Three Olympian mini-boss research](tools/worldgen/OLYMPIAN_MINIBOSS_RESEARCH.md), [Nine Heavens and Yggdrasil research](tools/worldgen/NINE_HEAVENS_YGGDRASIL_RESEARCH.md). The mini-bosses and high-sky terrain are designs, not implemented in this build.
- See [modular distribution](tools/modules/README.md). Exact tested JARs + SHA-256 and QA are attached to the release.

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
