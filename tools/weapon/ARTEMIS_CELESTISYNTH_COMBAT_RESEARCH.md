# Artemis ranged combat and animation compatibility (Preview105)

Reviewed 2026-12-28 for Minecraft 26.3 Fabric. This is a source/bytecode analysis and design contract, not a port of someone else's model, animations, effects, or source code.

## Decision

Keep Artemis Moonhunter a native ranged BowItem. Make its draw/hold/shoot/recover motion resemble the animation architecture (not the copyrighted visual assets) of Celestisynth Rainfall Serenity. Retain Better Combat compatibility on existing melee relics, but do not register Artemis as a Better Combat melee weapon or as a permanently two-handed item. No additional mandatory dependency.

Item identifier: real registered ID is everterra_next:moonhunter (Moonhunter96.register). It is **not** named two_handed_bow. Existing EverTerra data/everterra_next/weapon_attributes entries are chronos_scythe, cronus_scythe (legacy ID), hades_bident, and poseidon_trident. Leave those intact.

## Better Combat: exact installed release evidence

Inspected build/better-combat-test-deps/bettercombat-fabric-3.2.2+26.3.jar, manifest version 3.2.2, and PlayerAnimationLibMerged-1.2.10+mc.26.3.jar (mod ID player_animation_library). Used archive resource inspection and Java 25 javap -p -c of these shipped classes, not just README.

- Better Combat README describes melee combat and says two-handed weapons ignore the offhand (including ranged weapons). https://github.com/ZsoltMolnarrr/BetterCombat
- data/bettercombat/weapon_attributes/bow_two_handed_heavy.json: attack_range 0, two_handed true, pose bettercombat:pose_two_handed_bow. The light preset has attack_range 0 and two_handed true, **no pose**. Neither defines a ranged draw/shoot moveset.
- assets/bettercombat/player_animations/pose_two_handed_bow.json: looping idle posture, not an animation timed to a real bow shot.
- net.bettercombat.mixin.player.LivingEntityMixin#getEquippedStack_Pre: returns ItemStack.EMPTY for EquipmentSlot.OFFHAND if either held stack's WeaponAttributes.isTwoHanded() is true. A shield or other offhand tool can become hidden/unusable.
- net.bettercombat.mixin.RangedWeaponItemMixin#getHeldProjectile_Wrapped_BetterCombat: specifically retrieves an inventory offhand stack for ranged ammunition through InventoryUtil.getOffHandSlotStack. This is why an arrow could still work while the shield cannot. It is not a general preservation of offhand use.
- net.bettercombat.mixin.client.AbstractClientPlayerEntityMixin: idle body and item pose layers are cleared when the player is using an item, swinging, swimming, on a climbable, fall flying, casting a spell, or using a charged crossbow. Therefore the heavy bow posture is explicitly disabled during normal BowItem use.
- net.bettercombat.config.FallbackConfig: default ranged_weapons regexes are two_handed_crossbow and two_handed_bow. The EverTerra item ID moonhunter does not match either; no default fallback should assign the heavy preset.
- net.bettercombat.logic.PlayerAttackHelper#poseForPlayer: obtains main/offhand pose references from weapon attribute registry; the non-two-handed pathway also considers dual wielding. Making a custom pose-only registration with two_handed false would still introduce a weapon attribute and potential combat/dual-wield behavior; the pose itself can animate both arms and visually conflict with a shield.
- net.bettercombat.logic.WeaponRegistry#getAttributes(ItemStack) is public for an optional runtime audit through reflection. Do not alter its mappings, other mods' global configs, or register fake zero-range melee attacks.

Result: Better Combat heavy bow preset is inappropriate for this requirement. It does not animate a real shot or EverTerra's skill timeline; it also changes gameplay. Simply adding parent bettercombat:bow_two_handed_heavy is NOT a correct solution.

## Celestisynth actual source

The original supplied repo redirects to AquPalooza/Celestisynth. Default inspected source branch is forge-1.20.1, not a ready-made Fabric 26.3 dependency:
https://github.com/AquPalooza/Celestisynth/tree/forge-1.20.1

Source paths relative to src/main/java/org/thecelestialworkshop/celestisynth/:
- common/item/weapons/RainfallSerenityItem.java: extends BowItem and implements CSWeapon/CSGeoItem; registers synchronized SingletonGeoAnimatable. Real normal use calls startUsingItem and chooses a handed animation (ANIM_RAINFALL_AIM_RIGHT / LEFT). Its onUseTick aligns body yaw to player yaw. It does not make the bow a Better Combat melee weapon.
- api/animation/player/AnimationManager.java: invokes a keyframe animation in an independently managed PlayerAnimator layer and uses FirstPersonMode.THIRD_PERSON_MODEL with explicit arms/items visibility. This is the real player avatar model being animated, rather than separately rendering giant disconnected arms.
- api/animation/player/CSAnimator.java: registers modifier layers through PlayerAnimationAccess. Uses AdjustmentModifier to adapt individual arm/head axes to current player pitch and distinguish first-person pass. This is critical to maintain the held weapon and aim line while looking up/down.
- api/animation/player/LayerManager.java: tracks separate main/lower-priority/mirrored layers.
- common/registry/CSPlayerAnimations.java: separate right-hand and left-hand Rainfall aim animations.
- common/network/s2c/SetAnimationPacket.java and common/network/c2s/UpdateAnimationToAllPacket.java: sync animation selection to nearby players.
- mixin/BowItemMixin.java: hooks actual releaseUsing after Level.addFreshEntity, rather than inventing a detached cosmetic shot on a timer.

Source assets (observed structure only; do not copy them):
- assets/celestisynth/player_animation/cs_rainfall_aim_right.json, cs_rainfall_aim_left.json
- assets/celestisynth/geo/item/rainfall_serenity.geo.json
- assets/celestisynth/animations/weapon.animation.json

Direct links:
https://github.com/AquPalooza/Celestisynth/blob/forge-1.20.1/src/main/java/org/thecelestialworkshop/celestisynth/common/item/weapons/RainfallSerenityItem.java
https://github.com/AquPalooza/Celestisynth/tree/forge-1.20.1/src/main/java/org/thecelestialworkshop/celestisynth/api/animation/player
https://github.com/AquPalooza/Celestisynth/blob/forge-1.20.1/src/main/java/org/thecelestialworkshop/celestisynth/mixin/BowItemMixin.java

## Player Animation Library (PAL) optional mode

The locally installed 1.2.10 PAL is a modern port/API, not direct source-compatible with legacy dev.kosmx.playerAnim:
- com.zigythebird.playeranim.api.PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(Identifier,int,PlayerAnimationFactory) can register IAnimation layers on Avatar.
- com.zigythebird.playeranimcore.animation.layered.IAnimation: isActive(), setupAnim(AnimationData), get3DTransform(PlayerAnimBone), getFirstPersonMode() and getFirstPersonConfiguration().
- PlayerAnimBone has mutable position/rotation/scale fields and bend; AnimationData provides partial tick and first-person pass.
- FirstPersonMode supports NONE, VANILLA, THIRD_PERSON_MODEL, DISABLED.
- THIRD_PERSON_MODEL replaces native first-person hand/item renderer through PAL mixins; do not simultaneously apply EverTerra's own native first-person transforms or synthetic hands. Doing so risks duplicate/missing items, wrong grips, and inconsistent perspective.

If an optional PAL-specific native-avatar renderer is pursued later, put it behind a deliberate single-render-owner client setting, detect player_animation_library at runtime, register only if installed and compatible, and never transmit client pose choices as damage/cast authority. It must first pass all normal/skill/camera/shield/offhand tests against 1.2.10 and newer version separately. For now existing standalone original animation is preferable because it already has server-authenticated skill timelines and can preserve native view without requiring PAL.

## Reference footage observations

User-selected source: Screen Recording 2026-12-28 101554.mp4 (30.77 s). Reviewed existing native local frames from the exact file at 10, 12, 18, 22 s. See ARTEMIS_REFERENCE_REVIEW_20261228.md for whole-video details.

- Rainfall at 10 s: distinctive low diagonal/almost horizontal held shape, luminous cyan-white energy travels away from the lower grip. Keep that sense of attached nock and clear centre of view when adapting a variation for Artemis.
- At 12 s: release splash is large and pixelated at the camera. Do not copy the near-eye occlusion; retain detail, short lifetime, and safe angular size.
- At 18 s and 22 s: avatar torso and hands remain recognizably connected; shoulder rotation and nocking gesture guide where weapon points. Do not use separate disconnected arm meshes.
- Preserve Artemis's original moon-silver colour, lunar model and separate skills; use principles of the motion/visual attachment only.

## Implementation contract for Preview105 and later

1. Bow geometry, moving string and glowing arrow share a local nock/grip coordinate. Idle is relaxed; normal right-button draw follows actual continuous use progress. Do not show the arrow before it is nocked; on real release remove it from model and show a trail from true projectile path.
2. Use existing server-synchronized skill timelines for visual transitions. Z deliberate upright focused draw and release; X repeated shorter draw/release with a distinct lower diagonal orientation; R lift toward the actual moon, full tension held until t24, release and natural lowering. No animation packet can deal damage.
3. Head/avatar aim, dominant-hand mirroring, both hand anchors, pulse timing and model transforms must agree in first/third-person. Render only real native arms/items, with no duplicate oversized arms, body overlay or near-camera invocation occlusion.
4. Do not change bow's actual ammo selection, native draw/release, real homing arrow, attack damage, shield handling, range or skill outcomes. No Better Combat weapon_attributes/moonhunter.json and no custom melee attack definitions.
5. Test real native client with and without BetterCombat 3.2.2 + PAL 1.2.10, not solely screenshot or custom counters. Existing tools/alpha/artemis100-homing native test proves real release, off-axis turning/hit, one offhand ammo consumed, wall/passive exclusion, and vanilla bow unchanged. Extend the check for this candidate: when Better Combat is installed, WeaponRegistry.getAttributes(new ItemStack(Moonhunter96.BOW)) should be null; holding Artemis main hand must preserve visible/retrievable shield in offhand on client and server (vanilla input priority remains unchanged). Test both main-hand orientations, offhand ammunition, looking up/down, moving normally, R invocation and recovery, X multishot timing and Z release. Verify native camera framing and clips. No claim of new runtime test until executed.

No upstream animation asset, Java implementation, or external model was copied; no changes to the player's Better Combat/PAL configuration were made by this research.

