# EverTerra release-pack policy

Every new downloadable EverTerra build must provide a **complete, matching mod set** and a clear installation note. Do not make players search older releases for a required companion JAR.

- Publish a `FULL-INSTALL.zip` with all required EverTerra JARs and the verified compatible Fabric API if it can be redistributed under its license. Include the dependency's license, an `INSTALL-VI.txt`, and `SHA256.txt`. ZIP contents are `mods/*.jar`; tell players to **extract the ZIP**, not put the archive itself into `mods`.
- List each required mod with its exact filename/version in the GitHub release body, including compatible Minecraft, Fabric Loader, Java and Fabric API versions. The C9 suite has Core, World, Ocean & Weather, Mythology, Height Engine, C9, plus Fabric API. Do not imply optional LowSpec, Sodium or a shader are required.
- List optional mods separately, with tested compatibility and limitations. Never mix two JARs with the same ID or install a matching set with a different Height Engine format. Preserve original release files for rollback and explain when existing saves need a backup/new world. No manual Height Engine JVM argument for the current standalone/C9 automatic profile system.
- Prefer a direct link to the full installer in every release. Include individually downloadable required EverTerra JARs on the same release as well. Single-purpose independent mods (e.g. LowSpec or Height Engine standalone) list only their own dependencies, plus a link to any matching full C9 suite if relevant.
- Before publishing: verify all required mod IDs exactly once, file hashes, native test evidence, ZIP entry hashes, and the public download. Never label an untested candidate as final or silently replace an existing historical JAR.

- After publication, update the primary README download section for the relevant edition, keep previous releases accessible as rollback, and verify public links and checksums while signed out. Independent editions with alternative install combinations should have one full pack per supported combination, not a single forced bundle.
