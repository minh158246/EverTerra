# Olympian statues - code and geometry audit
Original voxel sculpture system (16 collectible statue blocks).
- Every figure occupies a maximum of five blocks across, three deep and ten high. The item places a complete multiblock with cell-local baked models and cell-local collision, no oversized render bounds, ticking block entities or display entities.
- Existing vanilla blocks are not overwritten during manual placement. All occupied cells, height, world border, loaded chunks and entity collision are checked first.
- Worldgen API: OlympianStatues.place(WorldGenRegion, BlockPos anchor, God, Direction facing). Anchor is centre of bottom pedestal, one block above floor; NORTH is default front. Call once for each intersecting owning chunk.
- Model generator reconstructs exact filled voxel volume from non-overlapping cuboids; 16/16 PASS. 14/16 fully connected; Apollo has intentionally separated sun-crown rays, Chaos has intentionally separated cosmic ring fragments. Direct javac (Java 25, Minecraft 26.3 project classpath) PASS.
- Player gold-ingot prayer works from any occupied section, one ingot in survival. 75-second global cooldown and 180-second per-deity cooldown stored by player UUID and server, surviving dimension changes, death and logout within the running server. Server restart resets timers. Individual blessings use normal server effects. No custom materials, crafting recipes or relic dependency.
- Visual research (attributes / proportion references, no copied build files):
  - https://www.metmuseum.org/art/collection/search/251078 - bearded Zeus/Poseidon; lightning vs trident.
  - https://www.namuseum.gr/en/monthly_artefact/pheidias-the-creator-of-colossal-chryselephantine-statues/ - colossal gold/ivory cult statue tradition.
  - https://www.metmuseum.org/art/collection/search/251476 - Athena helmet and aegis.
  - https://www.metmuseum.org/art/collection/search/255210?searchField=All - Hermes cloak and herald's staff.
  - https://www.metmuseum.org/-/media/files/learn/for-educators/greek.pdf#page=19 - iconographic attributes across the pantheon.
  - https://www.planetminecraft.com/project/zeus-minecraft-greek-statue/ - organic voxel sculpture as stone monument.
  - https://www.planetminecraft.com/project/minecraft-athena-greek-goddess-statue-free-schematic/ - organic Athena reference.
  - https://www.planetminecraft.com/project/minecraft-poseidon-greek-god-of-the-sea-statue-free/ - painted/pale stone figure silhouette.
  - https://www.planetminecraft.com/project/greek-pantheon-temple-by-leoloz100-all-greek-gods-in-one-temple/ - pantheon integration reference.
  - https://www.planetminecraft.com/project/the-statue-of-zeus/ - temple interior monumental scale.
- In-game Sodium/Trinkets combined test is performed by parent; this audit does not claim in-game rendering or prayer verified.
