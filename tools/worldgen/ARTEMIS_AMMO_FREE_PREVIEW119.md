# Preview119 - Artemis, conjured moonlight arrows

Preview118 boss models, VFX and Creative tabs are byte-identical. Only Artemis gameplay and Moonfall trajectory visualization are changed; no bow model, charge moon/lotus, sound, or other god weapon edits.

## Fixes and strength
- Native normal bow draw and release generates lunar ammunition instead of querying the inventory. Ordinary arrows are not consumed, and conjured arrows are DISALLOWED for pickup. Normal damage multiplier 2.7x, existing draw/Focus/enchantment rules preserved.
- Shared Artemis target policy accepts eligible mobs including passive animals, excludes shooter/owned pets/allies, never auto-locks players; explicit eligible PvP obeys vanilla. Bounded forward acquisition, loaded-segment visibility and first obstruction. Explicit native attack geometry still controls damage.
- X Lunar Pursuit: old Enemy-only test meant chickens never hit. Swept real AABB collision, moving-target steering, 32 -> 64 block max range, 8 -> 10s duration, 6/7.5 -> 20/26 HP per projectile before modifiers, existing cast visual.
- R Moonfall: falling arrows now track live nearby eligible mobs, update client flight trajectory, respect collision and safe coverage, instead of fixed snapshots. 8/11.2 -> 20/28 HP per falling arrow; same maximum 3 rain hits/target; final 70/98 HP before mark, capped 110. Existing visual moon retained.
- Z Crescent Hunt budget 25.2/34.02 -> 64.8/87.48 HP (direct 70%, shared 30%); range 64 -> 80. V quick 10/15 -> 24/36, charged direct up to 140 HP, area 56; B total cap 240 -> 360, original B visual lotus and three moons remain unchanged. Focus and marks now accept valid passive mob targets, not kill-only.

## Native dedicated audit
Actual Survival player and mob damage in isolated Minecraft 26.3 flat world, no user world edits. Normal first shot off-axis moving passive cow: 40 HP, lock1, steer7, inventory 0, DISALLOWED pickup. With inventory16: 28 HP and 16 remain. Solid cover: damage0, locks0. X chicken killed and moving husk 80 HP across five hits. R moving cow/husk each 145.6 HP, 85 trajectory corrections, 6 direct hits. Z 45.36 HP, V quick 216 HP, V charged 140 HP, B 336 HP earned from five actual ammo-free normal hits. All five skills inventory0. These are controlled observed damage values, not a promise of damage against every armor/enchantment configuration. Exact released class entries match the successful native audit.

## Native client audit
Actual first-person RMB draw/release with empty inventory: moving off-axis cow lost 25 HP, nine steering corrections, no ammo. With existing arrows: 28 HP and all 16 remained. Vanilla bow does not draw with zero ammo, and consumes one arrow normally. Actual R key test: moving passive cow lost 145.6 HP, 133 live steering updates, three direct hits and 458 rendered flight frames, zero inventory ammo. Native client exited cleanly with Sodium, Better Combat, PAL, Cloth Config, and Trinkets (Intel OpenGL); screenshot showed conjured arrow and live tracked rain. All 855 final module class entries byte-identical with tested overlay; all 24 mini-boss classes unchanged from Preview118. See release QA.txt.
