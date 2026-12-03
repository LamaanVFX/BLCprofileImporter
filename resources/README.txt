BLC Profile Importer 1.4.2 for OneClient / Ornithe 1.8.9

Install alongside OneConfig 1.10.1 or 1.10.4, EvergreenHUD 3.10.2 and VanillaHUD 3.5.21 or newer.
Remove any older importer before installation. Other mods remain unchanged.
Open OneConfig > Profiles > the profile menu (the menu containing Import profile).
Choose Import Badlion profile... and select a ZIP. The existing Import profile...
entry also recognizes Badlion archives. Native OneConfig ZIPs still use the native
importer. The import button is added through a version-specific Mixin.
Fallback: /blcimport or blc-import/inbox/.

Profiles containing data.json + info.json at the ZIP root or separate folders are
recognized; multi-profile ZIPs create separate clones. Nested ZIP files are not
expanded. The active profile is cloned, converted and the first imported profile
is selected via OneConfig. If the switch fails, select BLC - <name> manually.
The source profile and existing mod JARs are not edited. Conversion report:
blc-import/last-import.txt.

HUD positions, styles and many options are translated. Hotbar uses fixed GUI
scale and fractional bonus (including related HUDs). BetterScreens supports only
an integer container scale; distinct/fractional inventory/chest/crafting GUI
scales cannot be matched exactly. HitColor maps to DamageTint.colorV2, not BLC's
low-health overlay. Motion blur is an approximation via PolyBlur; shader pack
interaction and appearance are not guaranteed. Unsupported BLC-specific features
and sub-options are not reproduced. No network or external code downloading.

Tested offline against supplied archives; native UI hook inspected against the
installed OneConfig bytecode, not tested in a running Minecraft client.

1.2.0: Hotbar group import explicitly rebuilds all seven native VanillaHUD
members with equal fixed GUI scale and bonus, canonical bottom-center anchors,
vanilla relative spacing, and the current Minecraft GUI scale for anchor gaps.
It replaces the cloned hotbar group's independent positions and rotations;
all unrelated HUD settings are preserved by this hotbar-specific change.
To apply to a previously imported profile, re-import the original Badlion ZIP.
The native group editor can resize the members together; individual HUD controls
remain available. The import does not install a permanent scale-lock hook.

1.2.0: Improved HUD style and normalized position conversion, explicit native
anchors and one-time native HUD property replay after loading a new profile.
Remove older importer JARs and re-import the Badlion ZIP. Check
blc-import/last-import.txt and blc-import/last-live-hud-import.txt for conversion
and live reload status. Existing imported profiles are not silently modified.

1.3.0: measured HUD placement, mod-specific keystroke, Nametag and BlockHighlight
conversion, changed-config replay and native placement diagnostics. Re-import
the original BLC ZIP. After entering a world, check blc-import/last-live-hud-import.txt
for target/actual HUD positions and any native reload failures. BLC independent
key positions cannot be represented exactly by EvergreenHUD's grouped renderer.

1.3.2: fixes nested keystroke bounds, disabled Nametag color, hotbar live reapplication, BetterScreens container scale and native placement reference dimensions. Re-import the original ZIP to apply. See blc-import/last-live-hud-import.txt for hotbar scale, Container Scale and position diagnostics.

1.3.2: native editor group resize, viewport-based hotbar customScale, clear stale
merge links, native width sizing, solid BlockHighlight colors and readback log.
Live application waits until the HUD editor is closed. Reimport to calibrate
physical sizing after changing GUI scale. No in-game verification performed.

1.3.3: source rectangle placement, subsequent-frame placement verification, keystroke foreground synchronization and geometry-based spacebar sizing. The optional arbitrary override file from this historical release is no longer read in 1.4.0. Overlapping source rectangles are reported rather than silently rearranged.


## 1.3.5 — universal HUD geometry and mandatory animation settings

The importer no longer substitutes any profile name, fingerprint or screenshot-specific coordinate. Source anchors and normalized bounds are preserved. At runtime the importer measures the destination HUDs together, then computes placement for all of them. Nearby, aligned, non-overlapping source boxes preserve their original inter-widget gap with the destination's measured dimensions; a box genuinely adjacent to the source hotbar retains that gap to the actual native hotbar. Unrelated widgets remain at their saved anchors. It clears snapping with OneConfig's public `setSnapEdgesKeepingPosition` API before `setAbsolutePosition` (the individual snap setters are private). It verifies positions after render and saves them through the native HUD API.

Source overlaps or positions inconsistent with a screenshot cannot be resolved from the ZIP alone. The original Banjee export includes overlapping FPS/TPS coordinates and a low CPS position. The separately supplied screenshot-layout ZIP encodes corrected source positions; the converter applies the same algorithm to either ZIP. The original ZIP is never edited. Missing positions retain existing anchors. This update does not guarantee perfect rendering of unsupported HUDs or stale export coordinates.

Reach's no-hit message is always `0.00`, with a separate ` blocks` suffix and two decimal places. Badlion `betterframesConfig.modelBobbingOnly` maps to ShakeTweaks `disableScreenBobbing`; when true, hand and horizontal hand bobbing are enabled. Both true and false values are imported. The existing OverflowAnimations mandatory sneak animation (1.8) and un-sneak animation (match sneak) overrides remain. The working hotbar group scaling, BetterScreens, BlockHighlight, nametag and keystroke mappings are retained.

Run `javac --release 8 -cp build/classes -d build/tests tests/*.java` and `java -cp build/classes:build/tests blcimport.UniversalLayoutTest /path/to/profile1.zip /path/to/profile2.zip` (Windows classpath separator `;`). The test uses synthetic viewports, a native API mock with private snap setters, hotbar proximity and real ZIP fixtures if provided. No private profile data is included. Actual Minecraft rendering is not tested.

## 1.3.8 — adaptive layout and potion colors

Default runtime layout mode is `repair`, which applies geometry-based compact-layout rules to exported overlaps, detached key/CPS stacks, paired bottom-centre counters and isolated Y-only counters. No profile name or fingerprint is used. This is a heuristic and may change intentionally unusual layouts. To retain the saved layout with measured adjacent spacing, set the first line of `blc-import/layout-mode.txt` to `exact` before re-importing. Each inferred correction is recorded in `last-import.txt`. The full-screen HUD editor is now eligible for the one-time live apply.

PotionEffectsHud now writes global name and duration RGBA colors and explicitly applies its nested OneConfig property trees after profile activation. Enabled per-effect name/timer overrides are independent, stale inherited scopes are cleared, and new potion HUDs receive a global scope. Static colors are supported; animated BLC color modes and custom effect ordering are not reproduced. Live readback of the two global colors is recorded in `last-live-hud-import.txt`.

Regression tests: `RepairLayoutTest` (requires Banjee, main shader and Cloned Profile fixtures), `PotionColorTest` (optional ZIP fixtures). Minecraft runtime not tested.

1.3.8: Profile visibility is synchronized for supported mapped mods and HUDs.
Potion HUD uses a stable leading edge; other enabled HUD placements unchanged.
Boss Bar and text visibility, Always Sharpness, critical visibility and combat
particle multipliers are imported, including reset values. Supported particle
appearance settings are approximated; proprietary effects are not replicated.

1.3.8: ColorSaturation stored slider and grayscale import, live shader refresh;
BetterHurtCam TOML and live setters, ShakeTweaks damage tilt, and Old Animations
hurt camera synchronized with BLC Animations noShake and shakeIntensity.

1.3.9: Dependency compatibility for the older OneConfig/VanillaHUD pair. No conversion or live layout changes. Other installed mods may independently require newer dependencies.

1.4.0: imports only mapped features, never sender keybinds; preserves local controls and zoom input preferences. Re-import once to enable resolution-aware layout updates.

1.4.1: detects high-resolution BLC exports with logical-grid anchor offsets and stale per-box screen metadata. Normalizes the geometry before the existing converter, reconstructs enabled standalone keystrokes and preserves hotbar-relative counter gaps. Legacy 1080p layouts are not reinterpreted on the basis of lastDisplay alone. Re-import the original ZIP; previously imported profiles are not retroactively decoded. No control import or unrelated config changes added.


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
