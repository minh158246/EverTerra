# Reference-pose Olympus miniatures

All 17 are original posed voxel sculpts matching the reference silhouettes within the existing 5 x 5 x 10 block space (40 x 80 x 40 voxels). The generator preserves all old part IDs, center anchor 7, item/block IDs, facing, collision and prayer interfaces. The extra deity is Ananke, not Gaia.

## References

User selected the following builds. The figures are original sculpted reconstructions, not extracted schematics or exact replicas. Athena and Poseidon authors explicitly allow use of their free schematics on servers/maps/videos; the direct download endpoint returned 403, so no download was used. The other MazaVili examples were viewed only as pose references. No paid resources or credits were used.

- Zeus / MazaVili: https://www.planetminecraft.com/project/minecraft-zeus-mythology-statue-v02/
- Athena / MazaVili: https://www.planetminecraft.com/project/minecraft-athena-greek-goddess-statue-free-schematic/
- Poseidon / MazaVili: https://www.planetminecraft.com/project/minecraft-poseidon-greek-god-of-the-sea-statue-free/
- Hades / MazaVili: https://www.planetminecraft.com/project/minecraft-hades-greek-god-of-the-underworld-statue/
- Hera / MazaVili: https://www.planetminecraft.com/project/minecraft-angel-hera-statue-v24/
- Ares / MazaVili: https://www.planetminecraft.com/project/minecraft-ares-wonder-woman-statue/
- Hephaestus / zcottizh: https://www.reddit.com/r/Minecraft/comments/pjp8vq/i_built_a_statue_of_the_greek_god_of_fire/
- Mercury (Hermes) / Volc: https://www.planetminecraft.com/project/mercury-hermes-about-to-kill-argus/
- Apollo / PandaFuz: https://www.planetminecraft.com/project/statue-of-apollo/
- Artemis and deer / bjbrown84: https://www.planetminecraft.com/project/goddness-diana-amp-deer-statue-roman-diety-statue/
- Greek Pantheon / Leoloz100: https://www.planetminecraft.com/project/greek-pantheon-temple-by-leoloz100-all-greek-gods-in-one-temple/
- User-provided images of Ananke, Chaos, Kronos; names and pose details matched to the user requests. The Chaos orb restoration is deliberate per latest correction.

Views of Zeus, Athena, Poseidon, Hera and Ares were verified directly. Other unavailable thumbnails were not represented as inspected. Chaos and Kronos attached artwork was directly inspected. Schematic import not used.

## Validation

`python tools/olympian/generate-statues.py` invokes `reference_shapes.py`, producing exact model/collision geometry for 17 gods. All 17 pass volume and center anchor tests. Floodfill confirms largest 6-connected occupied component is >= 99.84%; tiny disconnected ornament voxels remain for Zeus, Artemis, Chaos, Ananke. Their blocks belong to the same assembly. All model views in `Output/alpha/OlympianReferenceStatues` are exact geometry renders rather than Minecraft screenshots. Full game/build tests are the root integration tests.

Preserved previous generation source under `Output/alpha/OlympianStatueOrganic` (`generate-statues-43.1.py`, `organic_shapes-43.1.py`). Previous playable JAR untouched.
