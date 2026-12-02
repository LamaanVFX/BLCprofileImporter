BLC Profile Importer 1.1.1 for OneClient / Ornithe 1.8.9

Install alongside OneConfig 1.10.4, EvergreenHUD 3.10.2 and VanillaHUD 3.5.22.
Remove the 1.0.0 importer before installation. Other mods remain unchanged.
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

1.1.1: Hotbar group import explicitly rebuilds all seven native VanillaHUD
members with equal fixed GUI scale and bonus, canonical bottom-center anchors,
vanilla relative spacing, and the current Minecraft GUI scale for anchor gaps.
It replaces the cloned hotbar group's independent positions and rotations;
all unrelated HUD settings are preserved by this hotbar-specific change.
To apply to a previously imported profile, re-import the original Badlion ZIP.
The native group editor can resize the members together; individual HUD controls
remain available. The import does not install a permanent scale-lock hook.
