# Artemis animation reference review (2026-12-28)

Source: user-provided Screen Recording 2026-12-28 101554.mp4, 30.77 s, 1918x988, 30 fps. Inspected frames at 0.5 s and compared Preview102's actual native 900p bow replay. Visual review, not audio analysis.

## Observed reference
- 00:01–00:05: Wrath of the Desert changes from a relaxed oblique right-hand idle to upright draw. Cyan string and luminous held energy originate at the grip/nock; energy builds with draw, then exits at release. Bow rebounds to idle. Large detailed shape occupies right third, not the center during the hold. Its large summoned figure can obscure the sight briefly; do not copy it or use animal summons.
- 00:05.5–00:09: Cursed Bow uses a slimmer luminous straight held projectile, visible string tension; then snaps back after release. The silhouette and charge differ substantially from the first bow.
- 00:09.5–00:13: Rainfall Serenity turns the bow to a distinct low, almost horizontal cast pose; brighter white/cyan arrow-like shapes stay visibly attached as it charges, then the effect travels away and the bow recovers upright.
- 00:13.5–00:30: third-person examples show stable hands/body, visible bow held at the side when idle and raised during charge, a visible release and return. No need to replace the native camera or make floating disconnected arms.

## Preview102 comparison
P102 preserves true vanilla bow use and already has separate Z/X/R animation timelines. However the sampled normal idle appears edge-on, narrow and too low compared with the reference. Full draw shows the bow but the visible cyan aura reads as detached loops more than an energy arrow nocked to its string. The source model uses 0.54 first-person scale, idle/draw rotations -145 degrees Y and 12 degrees Z (right-hand draw98_01); native camera transform plus these display transforms must be calibrated together. The model already has staged draw geometry, so reuse rather than introduce an incompatible custom hand renderer.

## Next visual refinement targets (not implemented by this review)
1. Make the face/limbs of the bow readable in idle and draw, maintaining clear central crosshair and avoiding lower-edge clipping. Calibrate item display rotation/translation and the first-person use pose for both hands. Do not change size blindly.
2. Anchor energy arrow to the actual grip and moving string/nock in model coordinates. Build a thin bright core during pull; only at full draw add richer silver/lunar detail, not a giant sprite in front of the camera. The luminous string tension, bent limbs and arrow must agree at each stage.
3. Snap the string forward on release; brief restrained recoil, then continuous return to idle. Flight trail starts at the actual muzzle and follows projectile; draw vs airborne auras remain distinct. Do not change normal homing, ammunition or shield behavior.
4. Retain distinct animations: Z focused vertical heavy draw, X short repeated draw/release with slight alternating roll, R upward moon invocation with different gesture, not a recolored Z. Use the source's contrasting horizontal pose as inspiration for an X variation if clear sight and actual launch timing remain intact. Keep Artemis original moon palette and skill effects, no animals.
5. Check all three skills in actual native first-person and third-person, including draw/hold/impact/recovery, both moon variants, left/right hand, aim up/down, uninterrupted hand grip and central crosshair. Compare against the supplied video, not just PASS counters.
