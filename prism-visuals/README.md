# Prism Visuals (Fabric, Minecraft Java 26.3)

Visual-only client mod. Open the menu with **Right Shift** (rebind in Options > Controls).

**Status: this source has not been compiled or run yet.** Build it with one of the options below.
If the build fails, send the full error output so it can be fixed.

## Build on your computer
1. Install JDK 25.
2. In this folder run `./gradlew build` (Windows: `gradlew.bat build`). The first run downloads Gradle and Minecraft.
3. The mod is `build/libs/prism-visuals-1.0.0.jar`.

## Build on GitHub (nothing to install)
1. Create a repository and upload the contents of this folder, including the hidden `.github` folder.
2. Open **Actions > build > Run workflow** (a push also starts it).
3. Download the `prism-visuals-jar` artifact and unzip it.

## Install
1. Run the Fabric installer for Minecraft 26.3, Loader 0.19.5 or newer.
2. Put Fabric API for 26.3 and `prism-visuals-1.0.0.jar` in `.minecraft/mods`.
3. Start the Fabric 26.3 profile.

Settings are saved to `.minecraft/config/prismvisuals.json` when the menu closes.

## In-game checklist
Menu opens and closes; each switch works; hit a mob (particles, number, hitmarker, combo); jump-hit for a
critical; kill it; take damage; try the color picker; restart and confirm settings stayed.

## Limits
- Motion blur and camera shake are not included (both need fragile renderer hooks). "HUD shake" moves only the HUD.
- Entity outline glow is left out on purpose: outlines show through walls.
- Damage numbers need the server to send enemy health. Positions can drift slightly during FOV changes or in third person.
- Critical hits and hit attribution are estimated on the client.
- Some servers restrict HUD mods such as damage numbers or armor HUD. Check their rules.
