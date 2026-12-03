# Gradle build

The repository contains BLC Profile Importer v1.4.4 for Minecraft 1.8.9 / Ornithe. The Java source, resources and standalone tests match the v1.4.4 source archive.

Build with JDK 17 and Gradle 8.10.2:

```sh
gradle --no-daemon clean jar verifyJar standaloneRegression
```

The resulting JAR is in `build/libs`. The GitHub Actions workflow runs the same command and uploads the JAR and a source ZIP as artifacts. Fabric and Mixin signature stubs are compile-only and excluded from the JAR.

The fixture-independent tests run in CI. Additional tests requiring private profile ZIPs are documented in TEST-RESULTS.txt and are not run in CI. Compilation and offline regression tests do not establish in-game rendering correctness.
