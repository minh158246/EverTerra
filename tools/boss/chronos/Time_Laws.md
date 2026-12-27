# Chronos: ten time laws (Preview 86)

The December 27 user-supplied design replaces all nine previous Chronos skills. Slot 0 is Temporal Collapse from the separate Chronos 3D Model Creation conversation. Its dedicated timeline, model pose, mesh, texture, sound files and camera behavior are preserved. Chaos remains unchanged.

| Slot | Skill | Core mechanic | Timing |
|---:|---|---|---|
| 0 | Temporal Collapse | Exact three-clock contracted blast, implosion and slow field | 168 ticks; impacts 80/96 |
| 1 | Clockwork Judgment | Four independently descending, extruded bronze gears; each locks the player current position 29 ticks before impact and remains stationary thereafter | 104 ticks, impacts 36/52/68/84 |
| 2 | Hourglass Cataclysm | Flip animated spectral hourglass; three circular expanding damage bands, final blue-sand slow field | 128 ticks; 44/64/86 |
| 3 | Reversal Domain | Clock-ring dome, past-position attraction and bounded actual previous-position rewind, no inventory rollback | 82 ticks; 58 |
| 4 | Broken Timeline | Five rotating thick dimensional rifts with alternate ghost silhouettes, synchronized circular burst zones | 86 ticks; 58 |
| 5 | Cosmic Time Rift | Cosmic portal, three gravity wells, broad radial explosion with escape wedge | 92 ticks; 60 |
| 6 | Absolute Time Zero | Ultimate multi-layer domain, local player/mob/projectile stasis, final three radial impacts, outside radius 36 safe | 174 ticks; 82/102/122 |
| 7 | Age Erasure | Three decay zones, independently tracked stacks and named status, additional burst damage per stack, cleared at impact | 91 ticks; 60 |
| 8 | Infinite Loop | Three progressively wider circles, rotating escape wedge, bounded boundary pressure and past-position echo | 96 ticks; 32/52/72 |
| 9 | Chrono Eclipse | Raised dark sun, rotating golden/violet rings, gravity pulses, crescent impacts and final disk | 116 ticks; 26/46/66/90 |

The `ChronosLaw` geometry/timeline is used by both server and rendering; no global `/tick freeze`, forced chunk loads, terrain destruction, inventory manipulation, or new world requirement. Actual geometry is authored in 3D mesh with independent color palettes and a neutral 2048px atlas. Skill 0 and Chaos retain their own original textures. Camera impacts respect screen-effect preferences. Local temporal movement rewinds are guarded against collisions, unloaded chunks, obstructions, and large distances.

Preview86-H: four per-object server locks are synced to the client and drive the independent hitboxes. The earlier fixed scattered targets were replaced. The original Temporal Collapse binaries/assets remain byte-identical to Preview86-B. Dedicated and client test logs are recorded separately.
