#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
rm -rf build; mkdir -p build/stubs build/classes
# Compile against API signatures only; Fabric Loader and Mixin are provided by the client.
# If FABRIC_CLASSPATH is set to real Fabric Loader and Mixin JARs, use those instead.
if [[ -n "${FABRIC_CLASSPATH:-}" ]]; then
  CP="$FABRIC_CLASSPATH"
else
  javac --release 8 -d build/stubs $(find build-stubs -name '*.java')
  CP=build/stubs
fi
javac --release 8 -proc:none -cp "$CP" -d build/classes $(find src -name '*.java')
cp -r resources/. build/classes/
jar cf build/blc-profile-importer-1.4.5+1.8.9-ornithe.jar -C build/classes .
