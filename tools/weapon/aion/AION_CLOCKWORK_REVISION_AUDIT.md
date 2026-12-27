# Aion black-gold clockwork and cage revision (post Preview90-F/H)

User requested improvement to cages and clock faces inspired by Zi-O, and explicitly approved the existing hourglass. The hourglass geometry, AionConstructs, material pass, original atlas, and its rendering calls remain unchanged. Moment of Decay's numeric geometry peak is identical to F (46944 vertices).

Official Toei visual references inspected:
- https://www.kamen-rider-official.com/zukan/forms/644 (Zi-O armor, silver dial framing and crossed hands)
- https://www.kamen-rider-official.com/zukan/items/1361 (Ohma Ridewatch, black/dark dial, ornate metallic gold frame)
- https://www.kamen-rider-official.com/zukan/items/1356 (Zi-O Ridewatch, raised bezel, distinct hands and indices)

Only general watchmaking motifs inspired the original Aion geometry. No copied character face, emblem, logo, text, textures or model.

AionClockwork.java: genuine chamfered octagonal-section gold-edged black metal ribs, locked segmented hoops, hinged rib connectors, thick locking struts and cyan seams. Temporal Lock uses simple outer prison volume; Absolute Time Zero has larger inner crown, separate suspended chronometer, thick floor clock chapter and more hoops. No opaque solid outer dome, keep open bays. Original clock chapter ring is layered with recessed dark face track, four lugs, gold raised numerals and indices, gold/steel/cyan independently rotating tapered hands and central pivot. Horizontal raised hands face up. Chrono Step remains open at center. AionSkillDetail and AionSpellVisual integrate only presentation changes. Gameplay timings, radii, keys, hitboxes and boss visuals unchanged.

Exact Minecraft 26.3 client API static javac passed. Numerical geometry audit sampled 19 times each for cast and impact modes 0–9. Peak emitted vertices per isolated event: 46944 / 60728 / 27576 / 20872 / 34392 / 26640 / 18224 / 14448 / 32904 / 75828 (all finite positions, normals and UVs; less than 100000). Compact dials use reduced subdivisions; redundant second Zero dial replaced by a thinner orbit to limit overhead. Cage modes ~30–44% higher peak than F, no normal gameplay FPS claim until tested.

CPU-only actual emitted mesh reviews at nine phases each, with flat painter-depth approximation and no material texture or real Minecraft renderer: `build/aionfilm-isolated/detail-preflight/clockwork-review.png` and `clockwork-dial-review.png`. Inspected visual shape and colors: distinct open Lock and double-crown Zero cage, three raised hands readily visible on End of Ages overhead, preserved Reversal hourglass and open transit gates. Reusable review sources copied to `tools/alpha/aion-weapon`. Actual game filming remains pending separately.
