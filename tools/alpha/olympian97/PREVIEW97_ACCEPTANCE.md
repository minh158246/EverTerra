# Preview97 — Relic Remaster

- 17 regional inventory/held 3D models, each with unique 512px atlas (Kunlun jade, Stormvein, Penglai and copper concentrate).
- 32 Olympus artifact/material remasters, including 13 deity emblems, seals, ritual items and cosmic resources; 17 animated materials.
- 11 visually wearable accessories, each fitted to actual native Trinkets slots: necklaces, both ring hands, bracelet, cape/clasps, glove, belt and charm. Eight different slots can coexist; geometry follows native avatar body and arm transforms. Uses the optional Trinkets Updated 4.2.1+26.3 runtime, not a new mandatory dependency.
- Native third-person screenshots reviewed: distinct necklaces, rings and hand aliases, visible cape, belt, cuff, glove and chest charm, all eight slots with/without four Olympian armor pieces. Unequip removes meshes. Actual inventory synchronization and representative held model renders succeeded in OpenGL native session D.
- SHA256 f54e9b17948d0c7494ef416905f26b570a8d2ac1a27489204e2ed30d80301226. Binary compared against published Preview96: 198 resource entries changed; no gameplay code, weapon/boss geometry, mechanics, stats, recipes, registries, or world generation changed.
- On this Intel driver, Sodium 0.9.3-beta.5 OpenGL exited during startup in session E; no complete Sodium acceptance established. Standard Minecraft OpenGL native acceptance verified.

## Optional first-person rendering
Trinkets Updated uses the same equipment models in its native first-person hand render, disabled by default. Enable the Trinkets client option, or close Minecraft and set "render_trinkers_in_first_person": true in the existing profile's config/trinkets.json (preserve other keys). Third-person equipment needs no extra configuration. The mod does not force a global Trinkets setting.

Native session F: first-person option enabled, screenshot shows ring/gauntlet/jade bracelet in the actual empty hand. Full 17-item regional + 32-item Olympus Survival inventory screenshots reviewed; all visible, no missing texture. All 11 native synced slots, alternate ring hands, eight simultaneous slots, armor overlay, unequip, and representative held render PASS. Exact same JAR as session D.
