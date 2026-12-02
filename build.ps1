$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot
if (Test-Path build) { Remove-Item -Recurse -Force build }
New-Item -ItemType Directory -Force build/stubs,build/classes | Out-Null
if ($env:FABRIC_CLASSPATH) { $cp = $env:FABRIC_CLASSPATH } else {
    $stubs = @(Get-ChildItem build-stubs -Recurse -Filter *.java | ForEach-Object FullName)
    & javac --release 8 -d build/stubs @stubs
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
    $cp = 'build/stubs'
}
$sources = @(Get-ChildItem src -Recurse -Filter *.java | ForEach-Object FullName)
& javac --release 8 -proc:none -cp $cp -d build/classes @sources
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
Copy-Item resources/* build/classes -Recurse -Force
& jar cf 'build/blc-profile-importer-1.1.0+1.8.9-ornithe.jar' -C build/classes .
exit $LASTEXITCODE
