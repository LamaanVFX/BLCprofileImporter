# BLC Profile Importer 1.4.2

Minecraft 1.8.9, Ornithe/Fabric, OneConfig 1.10.1 or 1.10.4, VanillaHUD 3.5.21 or newer.
See `resources/README.txt` for installation, import behavior and known limits.

## Build
Use JDK 17 or 21. Run `./build.sh` on Linux/macOS, or `powershell -ExecutionPolicy Bypass -File build.ps1` on Windows. The output JAR is under `build/`.

The code references Fabric's ClientModInitializer and Sponge Mixin annotations/callback APIs. The small `build-stubs/` sources are compile-only signatures for offline compilation. They are NOT included in the built mod. To build against real API libraries instead, set `FABRIC_CLASSPATH` to a classpath containing Fabric Loader and Sponge Mixin JARs (and any required transitive compile-time dependencies). OneConfig is accessed at runtime via its profile API and the native ProfilesKt mixin. The mixin targets and relevant public APIs were compared in OneConfig 1.10.1 and 1.10.4; other OneConfig versions are not declared compatible.

## Offline converter
After building, use `java -cp build/classes blcimport.Converter profile.zip path/to/COPIED-profile-directory` to test conversion independently of Minecraft. Use a disposable copy. Runtime import clones through OneConfig instead of editing the active profile directly.

## Tests
The included `tests/ArchiveTest.java` checks a multi-profile ZIP with folders First and Second (each with a valid BLC data.json and info.json). Compile with `javac --release 8 -cp build/classes -d build/tests tests/ArchiveTest.java`, then run `java -cp build/classes:build/tests blcimport.ArchiveTest multi.zip` (use `;` on Windows). No private profile data is bundled. `TEST-RESULTS.txt` summarizes the actual offline checks performed. The native UI and renderer behavior require in-game testing.

## Hotbar group regression (1.2.0)
After building, run `javac --release 8 -cp build/classes -d build/tests tests/HotbarGroupTest.java` and `java -cp build/classes:build/tests blcimport.HotbarGroupTest` (use `;` on Windows). This checks matching group membership, scale, anchor graph, proportional gaps, missing-element restoration, preservation of unrelated data and idempotence at four different scale combinations. The CLI assumes a host GUI scale of 2; the client importer reads the live OneConfig GUI scale when possible.

## 1.2.0 HUD layout and style rewrite
Imports source quadrant and normalized coordinates into explicit native OneConfig section/anchor offsets using live logical screen dimensions when available. Replaces inherited appearance (including text order, colon, brackets, visibility, background/border colors and toggles, font, shadow, padding and scale), resets supported meter format strings, and detaches independent HUDs from unrelated old groups. The imported hotbar group remains intact. A pending per-profile HUD replay is applied once through OneConfig's native config properties after its HUD reload; subsequent ordinary edits are not overridden. The runtime verification report is `blc-import/last-live-hud-import.txt`.

Regression test: `javac --release 8 -cp build/classes -d build/tests tests/HudImportTest.java` then `java -cp build/classes:build/tests blcimport.HudImportTest` (Windows: use `;`). Tests conflicting destination settings, both label orders, explicit false and inherited options, text mode and all nine quadrants. The actual source archives are not bundled. Native rendering still requires an in-game check. BLC proprietary fonts, custom widgets, multi-color text segments, and mods without installed equivalents are not guaranteed pixel identical.

## 1.3.0: measured placement and mod-specific conversion

The importer retains the BLC normalized anchor and source geometry in a transient profile-specific replay manifest. After OneConfig loads the profile, the render-tail hook applies supported style/configuration values, waits for layout passes, measures native HUD dimensions, and calls `Hud.setAbsolutePosition` with the computed top-left position. It clears the manifest after completion. No permanent enforcement of imported positions. For troubleshooting, `blc-import/last-live-hud-import.txt` records the target/actual coordinates, viewport, HUD size, unmatched HUDs, and config/property replay failures. `last-import.txt` records the offline mappings and unsupported features. If no live report appears after a completed game HUD render, the native hook did not complete.

Keystrokes imports four independent colors, visible rows, CPS mode, and fade/spacebar options. BLC independently positioned keys are approximated as EvergreenHUD's grouped widget. Nametag imports background and override enable/color, text shadow, rounded corners, and F1/F5 visibility. BlockHighlight imports outline/fill toggles, colors, alpha, thickness, shape and selected-face mode, and reloads the installed custom profile-aware renderer; stale extra highlight layers are disabled in the imported clone. Existing custom JARs are not edited. Other mapped settings replay changed native properties where available.

Run the new regression with `javac --release 8 -cp build/classes -d build/tests tests/RefinementTest.java` and `java -cp build/classes:build/tests blcimport.RefinementTest` (Windows: use `;` instead of `:`). Synthetic profiles contain no private user data. This is an offline conversion test; actual rendering and native hooks require Minecraft verification.

## 1.3.2 corrections
- Resolve BLC grouped keystrokes using nested percentage boxes for enabled keys only; calibrate the native width after measurement.
- Reset inactive Nametag custom color to opaque white; enabled overrides retain the supplied color.
- Stage every hotbar element for native reapplication even when the stored profile already matches, using OneConfig's fixed GUI scale and custom scale setters. Reset to normal GUI scale if GUIMod is disabled.
- Apply BetterScreens' integer Container Scale to both the profile and live static config. Nearest integer approximation for BLC fractional scale, or -1 (default) if GUIMod is disabled.
- Refresh native viewport reference dimensions before absolute placement. No source positions are silently replaced.
- Run `LiveScaleRegressionTest` alongside the previous regression tests. Live Minecraft integration still requires verification.

## 1.3.2 — native HUD editor geometry and scaling

The editor and renderer use the same logical coordinate system. The importer now
reads the active HudViewport scale and defers live application while the editor
is open. It clears both persisted anchor IDs and transient merge links before
placing independent HUDs, uses the native editor width operation for fixed-width
HUDs, and uses `HudGroups.matchScale(Collection, float)` for the seven hotbar
members. The native custom scale is physical BLC scale / current viewport scale;
this is deliberately stored in the regular GUI-relative editor scale rather than
using a separate fixed-GUI factor. Changing Minecraft GUI scale later therefore
also changes the imported physical size. Import again to recalibrate. The hotbar
scale, native rendered widths, BlockHighlight actual colors and source overlaps
are recorded in the import diagnostics. BlockHighlight solid colors use identical
endpoint colors instead of an unintended gradient. Previous BetterScreens integer
Container Scale mapping is retained. Runtime behavior is not verified in Minecraft.

## 1.3.3 — source bounds and keystrokes

The live placement pass now derives the source rectangle from BLC's saved anchor and source dimensions before accounting for the destination renderer's measured dimensions. It verifies placement on subsequent rendered frames, with bounded retries. Saved overlapping source rectangles are reported; the importer does not invent replacement positions. For the screenshot-based Banjee layout use the separately supplied corrected profile ZIP, not the original export.

Keystrokes now synchronize the base HUD designer foreground with the unpressed key foreground, explicitly apply native key setters, derive key gaps and spacebar height from enabled child geometry, and approximate the spacebar line width from the source proportions. The hotbar and BlockHighlight code paths are retained from 1.3.2.

### Old Animations compatibility defaults

Only the two requested sneak/un-sneak overrides are forced; arbitrary local override files are no longer read.

## 1.3.5 — universal HUD geometry and mandatory animation settings

The importer no longer substitutes any profile name, fingerprint or screenshot-specific coordinate. Source anchors and normalized bounds are preserved. At runtime the importer measures the destination HUDs together, then computes placement for all of them. Nearby, aligned, non-overlapping source boxes preserve their original inter-widget gap with the destination's measured dimensions; a box genuinely adjacent to the source hotbar retains that gap to the actual native hotbar. Unrelated widgets remain at their saved anchors. It clears snapping with OneConfig's public `setSnapEdgesKeepingPosition` API before `setAbsolutePosition` (the individual snap setters are private). It verifies positions after render and saves them through the native HUD API.

Source overlaps or positions inconsistent with a screenshot cannot be resolved from the ZIP alone. The original Banjee export includes overlapping FPS/TPS coordinates and a low CPS position. The separately supplied screenshot-layout ZIP encodes corrected source positions; the converter applies the same algorithm to either ZIP. The original ZIP is never edited. Missing positions retain existing anchors. This update does not guarantee perfect rendering of unsupported HUDs or stale export coordinates.

Reach's no-hit message is always `0.00`, with a separate ` blocks` suffix and two decimal places. Badlion `betterframesConfig.modelBobbingOnly` maps to ShakeTweaks `disableScreenBobbing`; when true, hand and horizontal hand bobbing are enabled. Both true and false values are imported. The existing OverflowAnimations mandatory sneak animation (1.8) and un-sneak animation (match sneak) overrides remain. The working hotbar group scaling, BetterScreens, BlockHighlight, nametag and keystroke mappings are retained.

Run `javac --release 8 -cp build/classes -d build/tests tests/*.java` and `java -cp build/classes:build/tests blcimport.UniversalLayoutTest /path/to/profile1.zip /path/to/profile2.zip` (Windows classpath separator `;`). The test uses synthetic viewports, a native API mock with private snap setters, hotbar proximity and real ZIP fixtures if provided. No private profile data is included. Actual Minecraft rendering is not tested.

## 1.3.8 — adaptive layout and potion colors

Default runtime layout mode is `repair`, which applies geometry-based compact-layout rules to exported overlaps, detached key/CPS stacks, paired bottom-centre counters and isolated Y-only counters. No profile name or fingerprint is used. This is a heuristic and may change intentionally unusual layouts. To retain the saved layout with measured adjacent spacing, set the first line of `blc-import/layout-mode.txt` to `exact` before re-importing. Each inferred correction is recorded in `last-import.txt`. The full-screen HUD editor is now eligible for the one-time live apply.

PotionEffectsHud now writes global name and duration RGBA colors and explicitly applies its nested OneConfig property trees after profile activation. Enabled per-effect name/timer overrides are independent, stale inherited scopes are cleared, and new potion HUDs receive a global scope. Static colors are supported; animated BLC color modes and custom effect ordering are not reproduced. Live readback of the two global colors is recorded in `last-live-hud-import.txt`.

Regression tests: `RepairLayoutTest` (requires Banjee, main shader and Cloned Profile fixtures), `PotionColorTest` (optional ZIP fixtures). Minecraft runtime not tested.

## v1.3.8
- Reset visibility for mapped HUDs absent or disabled in the imported profile, including stale live instances with changed IDs. Sync independent mapped mod switches without disabling shared HUD providers or unrelated custom mods.
- Import Boss Bar visibility and independent text/bar switches. Potion HUD retains the source leading edge when the list height changes; no other placement algorithm was changed.
- Replay OverflowParticles combat settings (Always Sharpness, critical visibility, both combat multipliers), including false/default values. Map compatible appearance colors (multiply mode) and approximate relative sizes; unsupported glow/blood/filter effects remain unmapped.
- Run `blcimport.ProfileIsolationTest` with Banjee and Main Shader ZIP paths after compiling tests. It verifies sequential imports and synthetic particle and Boss Bar overrides.

## 1.3.8: ColorSaturation and hurt camera
ColorSaturation imports the enable flag and saturation strength even when disabled, translates grayscale to strength 0, and resets native-only contrast, brightness and hue to neutral. Legacy BLC saturation is approximated by the standard shader. BLC Animations noShake (when enabled) disables BetterHurtCam, ShakeTweaks screen/hand damage tilt and OverflowAnimations hurt camera. Shake intensity is transferred as a percentage multiplier; an inactive Animations mod restores normal hurt camera. These settings are staged for live native replay, including unchanged values. HUD geometry is unchanged.

## 1.3.9: compatibility
Supports the supplied OneConfig 1.10.1 and VanillaHUD 3.5.21, retaining 1.10.4 and 3.5.22 support. The converter and runtime code are unchanged from 1.3.8. The older pair exposes the same importer-facing APIs and mixin signatures. Other mods must independently support the selected OneConfig version (e.g. Chatting 3.2.8 requires 1.10.2 or newer).

## 1.4.0: resolution-aware layout and local controls
- Controls are not part of BLC conversion. No imported physical key bindings, HUD toggle/show key resets, zoom key behavior or sensitivity changes. The new profile's OneConfig Minecraft control snapshot is seeded using the current recipient's live native mappings, before profile activation. Source profile and shared controls are not modified by the importer. Native OneConfig archive import remains separate.
- Wait for a stable viewport; ignore the small config preview. Fit imported HUD dimensions at the actual live logical GUI size, and retain a geometry-only record of a completed import. After changing resolution or GUI scale, reflow unedited imported HUDs, using measured native sizes. Preserve the working hotbar group scale behavior. Manual position/scale edits exclude a HUD (or its hotbar group) from reflow. No repeated mod configuration/style or keybind replay on resolution changes.
- Re-import BLC ZIPs once with this version to enable the new layout record. Existing OneConfig profiles are not retroactively rewritten.
- Compatible with OneConfig 1.10.1 / 1.10.4 and VanillaHUD >=3.5.21.

## 1.4.1: high-resolution export coordinate decoding
Some BLC exports use normalized offsets measured from the selected screen anchor on a logical GUI grid while serializing widget dimensions in physical pixels. Older `screenWidth` / `screenHeight` metadata can remain on individual boxes. In a supplied 2560x1440 export, 39 of 42 nontrivial coordinate samples align to the 854x480 (GUI scale 3) grid, independently corroborated by the spacing of individually positioned key boxes. The new `SourceViewport` decoder requires corroborating high-resolution box metadata and a strong coordinate-grid match, rejects contradictory physical sibling spacing, and converts anchors to a common physical reference before existing layout logic runs. A 1440p `lastDisplay` field alone does not trigger the decoder. Enabled standalone keystrokes are reconstructed into a group when the export lacks a grouped entry. The hotbar-neighbour tolerance for these decoded layouts accounts for larger source gaps, while all legacy layout rules remain unchanged. The inference is conservative, not an assertion that every possible BLC export format is supported. No profile names or fingerprints are used. Re-import the source ZIP to regenerate the geometry record. The recipient's keybind protection and v1.3.9 compatibility declarations remain unchanged.

Run `blcimport.HighResolutionProfileTest` with the 1440p mixed-coordinate export followed by the legacy profile ZIPs. The test checks decoded rectangles, measured native layout geometry at four resolutions and four GUI scales, legacy exclusion, and a negative physical-grid case. Personal profile data is not distributed. Actual Minecraft rendering requires in-game verification.


## 1.4.2 — resolution-independent source decoding
Decode both 1080p and 1440p using candidate source canvases, coordinate lattices, quadrant consistency and independent key spacing; check differing per-box metadata and physical-axis evidence. Reconstruct standalone key groups at all resolutions. Default repair only resolves demonstrably aligned mixed-axis overlaps; exact mode retains decoded overlaps. Uncertain formats are inferred, not guaranteed. Re-import to regenerate source rectangles and responsive state.


## v1.4.4
The importer recovers the source GUI lattice using dimensioned enabled HUD
geometry rather than trusting lastDisplayWidth/Height, including when these
are zero. No profile-specific positions are used. Default layout policy
is conservative mixed-axis repair; set blc-import/layout-mode-v3.txt to exact
to preserve decoded overlaps. Existing controls and mod mappings are retained.
Original ZIPs need to be re-imported. Some ambiguous or incomplete exports
cannot be reconstructed exactly. See TEST-RESULTS.txt for offline results.

## v1.4.5: missing-position safety
Only usable dimensioned source rectangles can move existing HUDs. Missing, placeholder, invalid or off-screen coordinates leave recipient layout and scale unchanged. New HUDs without saved positions use a non-corner fallback. Style-only replay cannot clear anchors or enter resolution reflow. Valid explicit top-left placements remain supported. Native placement rejects unsafe origin targets and attempts rollback on failure. Logs identify skipped geometry. This does not infer an intended layout from an export with missing information.
