# BLC Profile Importer 1.1.1

Minecraft 1.8.9, Ornithe/Fabric, OneConfig 1.10.4.
See `resources/README.txt` for installation, import behavior and known limits.

## Build
Use JDK 17 or 21. Run `./build.sh` on Linux/macOS, or `powershell -ExecutionPolicy Bypass -File build.ps1` on Windows. The output JAR is under `build/`.

The code references Fabric's ClientModInitializer and Sponge Mixin annotations/callback APIs. The small `build-stubs/` sources are compile-only signatures for offline compilation. They are NOT included in the built mod. To build against real API libraries instead, set `FABRIC_CLASSPATH` to a classpath containing Fabric Loader and Sponge Mixin JARs (and any required transitive compile-time dependencies). OneConfig is accessed at runtime via its profile API and the native ProfilesKt mixin. The mixin target was inspected in OneConfig 1.10.4; other versions are intentionally not declared compatible.

## Offline converter
After building, use `java -cp build/classes blcimport.Converter profile.zip path/to/COPIED-profile-directory` to test conversion independently of Minecraft. Use a disposable copy. Runtime import clones through OneConfig instead of editing the active profile directly.

## Tests
The included `tests/ArchiveTest.java` checks a multi-profile ZIP with folders First and Second (each with a valid BLC data.json and info.json). Compile with `javac --release 8 -cp build/classes -d build/tests tests/ArchiveTest.java`, then run `java -cp build/classes:build/tests blcimport.ArchiveTest multi.zip` (use `;` on Windows). No private profile data is bundled. `TEST-RESULTS.txt` summarizes the actual offline checks performed. The native UI and renderer behavior require in-game testing.

## Hotbar group regression (1.1.1)
After building, run `javac --release 8 -cp build/classes -d build/tests tests/HotbarGroupTest.java` and `java -cp build/classes:build/tests blcimport.HotbarGroupTest` (use `;` on Windows). This checks matching group membership, scale, anchor graph, proportional gaps, missing-element restoration, preservation of unrelated data and idempotence at four different scale combinations. The CLI assumes a host GUI scale of 2; the client importer reads the live OneConfig GUI scale when possible.
