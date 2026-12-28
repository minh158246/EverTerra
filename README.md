# EverTerra Next

Fabric world generation and mythology mod for Minecraft 26.3. Build with Temurin Java 25 and the included Gradle wrapper.

## Latest playable preview: 117 - Olympian Trials / Fourfold Rite

[Download Preview117 (four modules)](https://github.com/minh158246/EverTerra/releases/tag/v1.0.0-preview.117). Minecraft 26.3 / Fabric / Java 25. Install all four matching modules; never mix versions or use the monolith alongside Core.

**Use a new world or fresh temple chunks.** Back up existing saves; old generated temples are not automatically converted. [Preview116 rollback](https://github.com/minh158246/EverTerra/releases/tag/v1.0.0-preview.116).

- Zeus, Poseidon and Hades mini-bosses with 5 distinct abilities and 3 phases each, separate courts and guaranteed victory trophies. Hades Sanctum: `/locate structure everterra_next:hades_sanctum`.
- Chronos: three seed- and site-dependent clock dials (27 possibilities), clues, hourglass ritual. Chaos: four physical trophies attune four deity pedestals; Ananke replaced by Chronos. Rift convergence summons Chaos; abandon refunds offerings.
- Native client verified Zeus and Poseidon 5/5 natural attacks and rendered Hades awakening/phase1 before native JVM crash. Dedicated-server test using same matching modules verified all four actual victories, Hades 5/5, randomized clock puzzle, Chaos actual four-offering summon and refund. Accelerated functional QA, not normal survival balancing. Used existing test-only lightweight statue collision.
- [Mechanics and QA](tools/worldgen/OLYMPIAN_RITES_PREVIEW117.md), [modular distribution](tools/modules/README.md), [Nine Heavens and Yggdrasil research](tools/worldgen/NINE_HEAVENS_YGGDRASIL_RESEARCH.md). High-sky terrain research is not implemented here.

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
