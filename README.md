# Mist

Mist is a client-side mod for Minecraft Java 26.3. It includes a self-only conical straw hat, depth-tested player glow, cinematic fog and color grading, bloom, local ground lighting, combat effects, and configurable first-person motion.

<img width="1920" height="1080" alt="Mist client in Minecraft" src="https://github.com/user-attachments/assets/b05272bc-9949-4b85-9fa9-11daf9a6ba38" />

## Install

Use a Minecraft 26.3 Fabric profile with Fabric Loader 0.20.1 and [Fabric API 0.169.4+26.3](https://maven.fabricmc.net/net/fabricmc/fabric-api/fabric-api/0.169.4%2B26.3/). Place `build/libs/Mist-1.10.0.jar` in the profile's `mods` folder. With JDK 25 or newer, `./gradlew build` builds the jar and `./gradlew runClient` starts the development client.

## In-game controls

Press **Right Shift** in a world to open Mist. Use the sidebar or search field to find a setting. Drag visible HUD cards directly on the game screen. Drag the Mist title to move the window or its dotted lower-right corner to resize it. Use **Edit HUD** at the bottom left for an unobstructed layout view. **Done** restores the window. Search covers every tab and preset names. Positions are saved relative to the viewport.

Right-click a feature or a HUD card to open its quick panel. Click the shortcut value and press a key or mouse button. Right-click a Hotkeys row or style selector to change that action’s shortcut. **Hotkeys** also lists actions such as cycling sky, impact, swing, terrain and projectile styles or opening the HUD editor. Escape cancels and Delete or Backspace clears a binding. Minecraft saves the key bindings, and Mist saves visual settings in `config/mist.json`.

Use Appearance for the accent HEX color and glass finish. The right-click panel also contains feature controls and color options. The menu has no backdrop blur. Motion includes Classic, 360° Pitch, Backhand, Thrust and Cleave swings. The movement trail records in both perspectives and leaves a configurable gap behind you in first person. Sky designs default to **Always** and can be restricted to **Day** or **Night**. Motion controls support trails from 2 to 72 blocks with a fade time between 0.2 and 12 seconds.

The target card shows recently hit visible mobs or players with their name and your confirmed hit count. Mobs show a model preview, current and maximum HP, and a health bar. Player health appears when a below-name scoreboard objective exposes it as health. The straw hat is visible on your avatar in third person.

## Comfort

Dropped items tumble in flight and settle on the ground. This changes their rendering only. Choose Fireflies, Petals, Autumn, Snow, Pollen, Sparks, Ash or Spores, adjust density and wind, and restrict spawns to outdoor locations. Particles use their own renderer. Ambient scale and wind control their appearance, and the style changes immediately. Outdoors only requires open sky in the Overworld. Motion blur blends recent frames, defaults to off, and is suppressed by Reduced flashes.

Hold **C** for zoom in an unpublished single-player world. Rebind **Hold to zoom** in Hotkeys. Zoom factor ranges from 1.25× to 4×. Low fire and No hurt cam are opt-in and also limited to unpublished worlds. These options leave damage and burn duration unchanged.

## Terrain and projectiles

Jump and landing effects have independent switches and colors, with shared pulse shape, radius, duration and line width. Projectile effects draw short, depth-tested trails on your own visible shots. Arrows and thrown items have separate filters. In a private single-player world, Launch preview draws a short, approximate dotted arc while drawing a bow or holding a snowball. It stops at block collision or the configured length. It does not account for projectile spread, player movement, water drag or entities.

## Extra HUD cards

Keystrokes displays your actual movement and jump bindings. CPS shows left and right mouse presses over the last second during gameplay. Armor shows your equipped items with optional durability percentages. Move each card independently. The inventory logo can be disabled or recolored from HUD.

## Combat

The impact preview loops automatically. Screen sparks, shockwave, hit counter and kill effect are independently adjustable. Ascent, Nova and Vortex play at a visible victim when a death event immediately follows damage attributed to you. Another source of damage cancels the effect. Reduced flashes dims bursts.

## Now playing

Enable **Now playing** under HUD for a Linux desktop track card. Mist queries the user session bus with `/usr/bin/busctl` in a background thread. A browser or music app must publish MPRIS metadata. The card hides if there is no title or playback stops. Paused tracks are optional. A progress bar appears when the player supplies both position and duration. No media files, credentials or cloud services are needed. Right-click the card in Edit HUD to adjust it even when the player is idle.

## Mist 1.6

The menu shows your username and your live skin leaning over the upper-right edge. Open **Configs** to save and load settings and Mist key bindings in `config/mist/profiles`. The active settings remain in `config/mist.json`.

Mist uses Open Sans Extra Bold by default. HUD options include styled survival bars, XP gain animations and a furnace countdown. The armor card hides when unequipped during play. In an open furnace, smoker or blast furnace, the countdown covers the current item. The stack estimate marked ~ assumes continued fuel and output space.

Under **Comfort**, adjust indoor particle fading or configure Mouse tweaks. Shift-drag to quick-move items or right-drag a held stack to place individual items. In supported storage containers scroll down to send one item or up to retrieve a matching item. **Combat** includes a short pulse on a visible attacking mob.

Open **Music** to go back, pause, resume, advance or drag along the timeline. Available controls depend on the desktop player's MPRIS support.

## Mist 1.7

Open chat to click **Prev**, **Play/Pause**, **Next** or a point on the Now playing timeline. Dimmed controls require support from the current desktop player.

**Appearance → Typeface** includes Adwaita Sans, Adwaita Mono Bold, Open Sans Condensed Bold, Liberation Serif Bold and Open Sans Extra Bold. The updated menu keeps your window position, HUD anchors and selected theme. The target card uses the menu animation setting for its entrance, hit pulse and delayed damage bar. Player health appears only with a public health scoreboard.

**Configs → Delete → Confirm** removes a saved profile and leaves active settings in place.

**Sort** arranges the 27 main inventory slots by item name and stack size. **Collect all** transfers chest or shulker contents into available inventory space. Start with an empty cursor. Click Stop or close the screen to interrupt. These actions use ordinary container clicks, one transfer or rearrangement per tick.

## Mist 1.8

On first launch with no saved settings, all optional modules start off. Open the menu with Right Shift or the binding saved in Minecraft Controls. Existing profiles keep their previous toggles. Inventory tools has a separate switch under Comfort.

Click a module name for settings, use its switch to toggle it, or click the star to pin it in Starred. The On filter lists active modules. Scroll over the left pane to change pages, or over the right pane to move through settings. The top tabs open group settings. Search covers all groups. The module list fits one or two columns according to window width.

Open chat to click the icon controls on Now playing. In storage screens, the arrow beside Collect all and the icon beside Sort are part of the clickable area.

## Mist 1.9

Descending ambient particles settle flat on exposed block surfaces. In Comfort or the Ambient particles settings, Ground hold sets how long they stay in place (default 3 seconds). Ground fade sets how long they take to disappear (default 1.2 seconds). The timing applies to new landings. Indoor fade still applies to the whole effect.

Survival bars use heart, shield and food icons, numeric readings and a short trailing indicator when values drop. Gold represents absorption. The strip avoids the XP level near the bottom center. Tabs measure the selected typeface and share a consistent gap. Icons appear when the full row has room for them.
