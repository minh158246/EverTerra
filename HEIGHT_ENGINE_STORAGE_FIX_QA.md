# Height Engine storage hotfix 2 — Minecraft 26.3

## Root cause
A 2026-12-30 user log showed the exception during `CreateWorldScreen.createNewWorldDirectory`: the launcher's LevelStorageSource used a saves directory outside Fabric's game directory. The former unchecked IllegalStateException escaped vanilla's IOException handler, leaving Preparing for world creation visible. This was not a five-minute terrain-generation job.

## Fix
- Resolve the storage directory of the actual LevelStorageSource, including when the launcher selects a separate drive or profile.
- Only allow direct child world directories, rejecting traversal and redirected individual world folders. Canonicalize the configured storage directory itself.
- Keep the existing game profile marker and per-save encoding marker. Unmarked nonempty worlds and wrong-format worlds remain blocked; no old data is migrated.
- Use checked SaveRejected IOException and client toast details for create/open failures so the vanilla flow can recover.
- Height, packing, networking, C9 progression, biome/site distribution and all five other P144.18 JARs are unchanged.

## Install
For an existing P144.18 installation remove the old `everterra-height-engine-1.0.0-mc26.3.jar` and replace it with `everterra-height-engine-1.0.0+storagefix.2-mc26.3.jar`. Keep C9 P144.18, Core, World, Ocean & Weather and Mythology unchanged. Use Fabric 26.3, Java 25 and Fabric API. Create a new Nine Heavens world for first-time C9 use. Never open an unmarked old save, or edit a marker to force a conversion.

## Native checks
Exact candidate SHA-256: `d18542f0dd6703cbc6d46a0b83abd7b94576acbf9e7070de170130d6fb39da80`.
On the MSI i5-1235U / Iris Xe, OpenGL driver 32.0.101.7095, Fabric Loader 0.20.1, Java 25, development Fabric API 0.166.0+26.3, actual native game ran sequentially with six production modules (C9) and independently (standalone). Both exited 0 on 2026-12-30.
- Real external saves directory supplied to Minecraft's LevelStorageSource (outside the isolated gameDir), not a mocked content response.
- Direct create and validate/reopen succeeded. Unmarked old save fixture remained byte-identical; wrong-mode marker untouched; parent traversal and Windows junction escape rejected. A nested traversal via junction was additionally rejected.
- Actual vanilla CreateWorldScreen.createNewWorldDirectory returned empty rather than throwing for rejected old and wrong-mode saves, and returned an access object for a new external save.
- Both full native worlds created, reached the controllable client state, saved, reopened, and preserved a placed block at Y=9999. Bounds remained -2032..14399.
- C9 startup accepted the 1.0.0+storagefix.2 build metadata with P144.18's unchanged exact 1.0.0 dependency.
- All five remaining module JARs match the original P144.18 SHA256 list. Only guard classes, client rejection toasts and engine metadata changed; overworld dimension JSON unchanged.
- C9 first create at approximately 18:47:01 to controllable state at 18:47:31; this is an observed create/load interval on the test hardware, not a claim of universal FPS or launch speed. Cold generation can still be slow.
- Tested against an emulated external-storage launcher configuration, not the user's remote RTX 3050/TLauncher machine or all third-party mods. Existing full P144.18 QA remains separate; do not claim all mods or every launcher were tested.

Build: `python tools/height14400/split/storage_fix.py` against the verified P144.18 artifact set; subsequent native tests use `run_storage_fix_native.py c9 a` and `run_storage_fix_native.py standalone a` in a fresh candidate.
