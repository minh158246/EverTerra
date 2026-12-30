# Height Engine standalone and split C9 P144.6
Minecraft 26.3 / Fabric Loader 0.20.1 / Java 25.

- Engine mod id everterra_height14400, version 1.0.0+storagefix.2 (compatible with C9 P144.18). No EverTerra core dependency.
- Standalone default Overworld dimension has real inclusive Y=-2032..14399 (16432 blocks / 1027 sections). Vanilla terrain still generates in its normal noise-height band. Nether and End height unchanged.
- The engine owns the global 24/16/24 position packing, section-Y integer persistence and 8-million horizontal boundary. It creates the instance marker automatically. It refuses existing unmarked saves or saves from the other mode, BEFORE world access.
- Dedicated and remote multiplayer is intentionally blocked in standalone. C9 retains its existing C9 client/server protocol; dedicated server requires the existing -Deverterra.c9.dedicated=true. Never remove engine and open an extended-height save.
- C9 P144.6 depends on engine=1.0.0. Its P144.5 gameplay bytecode and resources remain byte-for-byte unchanged. P132 world/core/mythology/ocean modules stay pinned.
- P144.5 C9 combined jar is incompatible with this engine. Replace it; don't add both C9 jars.
- The standalone root/world format and C9 root/world format differ. Separate instances, never edit marker contents.
- Build without C9: python tools/height14400/split/split_engine.py --engine-only --out build/height-engine-source-build
- Reproduce P144.6 split against the locally validated P144.5 binary: python tools/height14400/split/split_engine.py --out build/height-engine-repro
- Existing P144.5 source/build remains untouched; future C9 changes must keep the C9-only metadata in this split pipeline, not distribute the combined c9.py jar.
- Native tests: python tools/height14400/split/run_native.py standalone RUN; python tools/height14400/split/run_native.py c9 RUN. These use the existing mapped Fabric development launcher and do not touch live saves.

- Storage hotfix: actual LevelStorageSource save roots may be outside gameDir, including other drives. Individual world directories must be direct children with no redirection, valid markers or new empty directories. See HEIGHT_ENGINE_STORAGE_FIX_QA.md. Never edit markers.
