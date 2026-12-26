# Olympus statue sculpture revision

Native assembled Minecraft voxel block models, one placeable item, 5 x 5 x 10 blocks. Original 1/8-block geometry; no downloaded meshes or schematics incorporated. All 16 gods are present. Reference images for interpretation (not copied):

* Eeryn, seated Zeus with throne and large knees: https://www.planetminecraft.com/project/zues-god-of-thunder/
* Direct reference: https://static.planetminecraft.com/files/resource_media/screenshot/1308/2013-02-18_075446_4872612.jpg
* Additional classical standing sculpture build: https://www.planetminecraft.com/project/minecraft-zeus-mythology-statue-v02/

Zeus, Hades: seated monumental figures with throne. Standing figures: offset hips/shoulder and sculpted musculature, bent limbs, rear skull/neck and back drapery. Chaos is an abstract spiral void monolith. Materials predominantly grayscale marble and stone with modest metallic iconographic accents.

Part IDs 0-149 retain prior geometry coordinate mapping (5x3x10). IDs 150-249 are new outer z=-2,+2 columns; center anchor remains part 7. The native model and collision geometry are baked from the same merged voxel boxes and per-god volume reconstruction is checked. For older placed statues or generated structures, use fresh placement/new chunks to populate outer cells; previous JAR remains unchanged.

Regenerate: `python tools/olympian/generate-statues.py`. Exact-model preview: `python tools/olympian/render-organic-preview.py`. Preview PNGs are stored under `Output/alpha/OlympianStatueOrganic` and are source-geometry renders, not live screenshots. Java 25 direct source check passed; integrated game tests are separate. Old source and assets backup is stored alongside the preview as `previous-statues-42.1-source-and-assets.zip`.
