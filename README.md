<p align="center">
  <img src="docs/images/banner.svg" width="100%" alt="Mist Client">
</p>

<p align="center">
  <strong>Cinematic skies, custom weather and a HUD you can rearrange.</strong><br>
  A client-side Fabric mod for Minecraft Java Edition 26.3.
</p>

<p align="center">
  <a href="https://github.com/illiteratedude/Mist-Client/releases/tag/Pre-release"><strong>Download Mist 1.12.0 (pre-release)</strong></a>
  &nbsp; · &nbsp; <a href="#installation">Installation</a>
  &nbsp; · &nbsp; <a href="#gallery">Gallery</a>
  &nbsp; · &nbsp; <a href="docs/FEATURES.md">Feature guide</a>
</p>

## Installation

1. Set up a **Minecraft 26.3** profile with **Java 25+** and [Fabric Loader](https://fabricmc.net/use/installer/) **0.20.1+**.
2. Place [`Mist-1.12.0.jar`](https://github.com/illiteratedude/Mist-Client/releases/download/Pre-release/Mist-1.12.0.jar) and [Fabric API](https://modrinth.com/mod/fabric-api/versions?g=26.3) **0.166.2+** for 26.3 in the profile’s `mods` folder. No server setup is required.
3. Launch the Fabric profile, enter a world and press <kbd>Right Shift</kbd> to open Mist.

> [!TIP]
> Gameplay modules start turned off. Try **World → Fog** to tint the horizon, then right-click **Fog** to adjust its strength. Star it to find it quickly next time.

## Make it yours

| Menu | What you can do |
| :--- | :--- |
| **World** | Pick a sky preset, add bloom or make rain leave puddles on exposed ground. |
| **Player** | Choose a movement trail and adjust the size of held items without changing your field of view. |
| **Combat** | Switch between five first-person swing animations and add sparks or rings to hits. |
| **Edit HUD** | Drag coordinates, armor and potion timers into place. Right-click a widget to fine-tune it. |
| **Configs** | Save separate profiles for everyday play and screenshots, then switch between them in the menu. |

## Gallery

[![Mist’s polar title screen with northern lights over a snowy forest](docs/images/polar.png)](docs/images/polar.png)

<details>
<summary><strong>See the settings menu and five more screenshots</strong></summary>

[![Mist settings with the fog color picker open](docs/images/menu.png)](docs/images/menu.png)

[![Mist in Minecraft — screenshot 1](https://github.com/user-attachments/assets/768b795e-9505-4372-b45e-00e8f9dde651)](https://github.com/user-attachments/assets/768b795e-9505-4372-b45e-00e8f9dde651)

[![Mist in Minecraft — screenshot 2](https://github.com/user-attachments/assets/2b4f3d94-eff5-47a5-a3a1-4cb5bff57deb)](https://github.com/user-attachments/assets/2b4f3d94-eff5-47a5-a3a1-4cb5bff57deb)

[![Mist in Minecraft — screenshot 3](https://github.com/user-attachments/assets/e085df43-3c0f-498e-8858-bdd76f94502a)](https://github.com/user-attachments/assets/e085df43-3c0f-498e-8858-bdd76f94502a)

[![Mist in Minecraft — screenshot 4](https://github.com/user-attachments/assets/6eef3750-fa14-4679-8e56-da16a9c4dd60)](https://github.com/user-attachments/assets/6eef3750-fa14-4679-8e56-da16a9c4dd60)

[![Mist in Minecraft — screenshot 5](https://github.com/user-attachments/assets/1c477ba8-501b-4b37-9af4-0a493e28c481)](https://github.com/user-attachments/assets/1c477ba8-501b-4b37-9af4-0a493e28c481)

</details>

## Build from source

With JDK 25 installed, run the Gradle wrapper from the project root.

| Platform | Command |
| :--- | :--- |
| Linux / macOS | `./gradlew build` |
| Windows (PowerShell) | `.\gradlew.bat build` |

Gradle writes the JAR to `build/libs/`.

---

[Controls](docs/FEATURES.md#controls) · [Optional services](docs/FEATURES.md#optional-services) · [MIT license](LICENSE)
