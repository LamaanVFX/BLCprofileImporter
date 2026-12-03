# Gradle build branch

This branch adds build infrastructure only; it starts from the repository's v1.1.1 source. It is not the latest importer and does not contain the universal layout fix.

To build the latest importer, overlay the exact v1.4.2 (or newer) source files into this branch, retaining settings.gradle, build.gradle and .github/workflows/gradle.yml. Do not rename the old source to a newer version.

Run `gradle --no-daemon clean jar verifyJar` with JDK 17 and Gradle 8.10.2, or push the source to trigger GitHub Actions. Artifacts are named from fabric.mod.json. The compile-only Fabric/Mixin signature stubs are excluded from the produced JAR. A successful compile and archive validation is not an in-game compatibility test. Existing standalone regression tests require their own fixture inputs and are not run by this workflow.
