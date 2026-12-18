# Mist 1.12.0 · Fabric 26.3

Install a single Mist JAR in the instance's mods directory alongside Fabric API 0.166.2+26.3 or later for 26.3. Use Fabric Loader 0.20.1 or later and Java 25. No server mod is required.

![Polar title screen](images/polar.png)

## Controls

Press **Right Shift** in a world to open Mist. Change it under Misc → Menu keybind or in Minecraft controls. New installations start with all gameplay modules off. The polar title is part of the interface. The landscape is 3840 × 2160 with independently animated snow and aurora layers. Switch it off under Misc to restore the panorama and vanilla branding.

The menu remembers the selected tab. Style includes the full module list. World groups sky, terrain, weather and ambience. Combat includes weapon animations and projectiles. Player groups cosmetics, camera motion and inventory tools. HUD includes desktop music. Misc contains menu and HUD layout keybinds, interface sounds, title settings, city weather and Unload Mist. Configs manages local profiles.

- Use global search, click switches to toggle features and right-click modules for their options and shortcuts. Star frequently used modules. Drag the header to move the window and the corner to resize it.
- Edit HUD lets you move widgets. Right-click a widget to adjust its settings. To pick a color, drag the hue strip, then drag inside the square to set saturation and brightness. You can also enter a six-digit HEX value. Reset restores the default.
- Save, switch and delete local profiles under Configs. Back up the instance's config directory before migrating a profile.
- **Misc → Unload Mist** saves settings, clears effects and suspends the client until the menu key is pressed again. Fabric keeps the code loaded. To remove it completely, close Minecraft and remove the JAR.

![Mist controls in the test world](images/menu.png)

## Survival and HUD

The vanilla health, armor and hunger bars remain visible.

Player information groups the name, face, FPS, server and clock. Select a 12-hour or 24-hour clock and optional seconds. At full transparency the entire card disappears. Item icons, character models and faces hide at the endpoint without intermediate opacity blending. Disable a replacement hotbar, effect list or item name to restore vanilla rendering.

Other widgets include coordinates, keystrokes, CPS, equipped armor, potion timers and a target model with health for visible mobs. Player health requires a server-provided health score. Playtime shows the active session and the accumulated time recorded while enabled. Pausing a local world stops counting. Totals are stored in config/mist/playtime.json under hashes of world folder names or server addresses. Renaming a world folder changes its identifier.

Inventory tools consolidates matching stacks before sorting tools, weapons, equipment, food, potions, containers, blocks and miscellaneous items. It preserves the hotbar and uses item type, damage and stack size to order similar items. Start with an empty cursor. Stop interrupts the operation. Chest collection, wheel transfer, drag shortcuts and furnace estimates are optional.

## World and camera

- Rain and puddles creates cosmetic showers only during clear weather in rain-capable Overworld areas. Natural precipitation clears the custom layer and uses Minecraft weather. Density and puddle lifetime are adjustable. Puddles form on exposed solid ground with different contours, positions and highlights.
- Fog strength controls coverage and distance. Zero restores the original fog. Use the color picker to tint the fog.
- Player → Movement trail offers Double, Sparks, Helix, Dashes, Stardust and Wave. Older Ribbon profiles fall back to Double.
- Player → Hand FOV changes the size of held items independently of world FOV. Increase the default 70° for smaller tools. With Zoom enabled in private singleplayer, hold C by default to magnify the world. The view eases in, mouse sensitivity decreases with magnification and the hand projection widens. Release to return to your chosen settings.
- XP trails follow moving nearby orbs and fade after pickup. There is no XP banner. Other effects include sky presets, ambient particles, fog, color grading, bloom, impact lighting, vignette, jump and landing pulses, item physics and projectile trails.
- Combat options include hit particles, impact rings, slashes, critical effects, markers, sparks, shockwaves, hit counters, attacker pulses and finishing effects. Enable First-person animations in Combat to choose Classic, 360° Horizontal, Backhand, Thrust or Cleave. Swing travel scales hand movement. The Player tab includes sway, blur and hurt camera controls.
- Personal cosmetics include China Hat, player outline, aura and movement trails. Low fire, zoom and launch previews have separate switches.
- **Freecam** works on foot in private singleplayer. Use movement keys, mouse look, jump, sneak and sprint. The camera stays within 48 blocks, with interaction disabled. Toggle again to return. Publishing to LAN, death or disconnect ends the camera. Zoom and launch previews also require private play.

## Optional services

**City weather (IP)** starts disabled. Opening Mist with it enabled sends an HTTPS request to [ipwho.is](https://ipwhois.io/documentation) to estimate the city from the public IP. Mist sends approximate coordinates to [Open-Meteo](https://open-meteo.com/en/docs) for current conditions in Celsius. Both services see the connection IP. Mist keeps the result in memory for 20 minutes and stores no IP or coordinates on disk. A VPN may show a different city. Failure leaves an unavailable label and delays retries.

**Now playing** reads the current desktop media session. Open chat to use the on-screen previous, play/pause, next and seek controls. Available controls depend on the player. Linux uses MPRIS through /usr/bin/busctl. Windows uses a bundled helper in Windows PowerShell to access [Windows media sessions](https://learn.microsoft.com/en-us/uwp/api/windows.media.control.globalsystemmediatransportcontrolssession?view=winrt-26100). Blocking PowerShell prevents this integration. The polar title plays locally from the JAR and needs no external video player.

## Build and verification

Run `./gradlew build` on Linux or `gradlew.bat build` on Windows. The Gradle build targets Fabric API 0.169.4+26.3. The title artwork can be regenerated from the project root using `java -Djava.awt.headless=true tools/Polar.java`.

Keep Windows and Linux paths portable and isolate platform integrations. For each release test startup, profile migration, title playback, resizing, full transparency, inventory sorting, suspension and resumption, world changes and media control on both platforms.

The 1.11 Linux smoke test used Java 25, Fabric API 0.166.2+26.3 and an isolated test world. It exercised first launch, settings migration, title playback, HUD visibility, sorting, camera movement, rain, playtime and suspension. Windows metadata parsing was tested with sample data. Native Windows playback, live city lookup and multiplayer behavior remain unverified.

The 1.11.1 Linux test reopened Combat after closing the menu, compared custom and vanilla rainfall, and captured all five swing styles with a diamond sword.

The 1.12 Linux test checked the title, color picker, Misc tab, fog controls, clear weather and vanilla rain, all six trail styles, 2.5× zoom and 110° hand FOV. The test used an offscreen display. Physical mouse feel still needs hands-on testing.
