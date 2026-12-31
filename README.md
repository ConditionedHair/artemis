# Artemis

A source-built **Kotlin/JVM Minecraft client mod**.

![Minecraft 1.8.9 with the Artemis FPS, CPS, coordinates, keystrokes, potion, armour and waypoint HUDs](docs/images/hud-1.8.9.webp)

| Target | Loader | Java (game) | Status |
| --- | --- | --- | --- |
| **Minecraft 1.8.9** | Java agent, on vanilla or OptiFine | Java 8 (x64, or arm64 on macOS) | Supported |
| **Minecraft 1.21.10** | Java agent, on vanilla or Fabric | Java 21+ | Experimental |

Original client credit: **Danterus** ([upstream publisher](https://github.com/LynithDev)).

## Screenshots

| Modules | Module settings |
| --- | --- |
| ![Modules menu with categories, a module list and the Keystrokes settings](docs/images/modules.webp) | ![Keystrokes settings beside a live preview](docs/images/module-settings.webp) |

| HUD editor | Minecraft 1.21.10 |
| --- | --- |
| ![HUD editor with outlined HUDs and its toolbar](docs/images/hud-editor.webp) | ![Artemis HUDs above a river valley in Minecraft 1.21.10](docs/images/hud-1.21.10.webp) |

The first three show 1.8.9. HUD positions, colours and backgrounds are all configurable.

## Requirements

Install a **JDK 21 or newer**. Everything else is automatic: the checked-in wrapper brings Gradle, and the first build or launch downloads checksum-verified game files into `.cache/minecraft/`. Each launch runs on the Java version its Minecraft was made for: the first 1.8.9 launch downloads Azul Zulu 8 into Gradle's own folder, and the first 1.21.10 launch downloads a JDK 21 there if none is installed. Minecraft is never bundled into Artemis.

## Build

```bash
./gradlew build
```

This compiles every module, checks formatting and writes **`build/libs/Artemis.jar`**, one Java agent for both versions. On Windows use `gradlew.bat`.

A build does not launch Minecraft.

## Launch

```bash
./gradlew run1.8.9
```

```bash
./gradlew run1.21.10
```

Each builds Artemis, prepares the game and starts it, signed in to your Microsoft account.

| Setup | Signed in | Offline |
| --- | --- | --- |
| 1.8.9 | `run1.8.9` | `run1.8.9Offline` |
| 1.8.9 with OptiFine | `run1.8.9OptiFine` | `run1.8.9OptiFineOffline` |
| 1.21.10 | `run1.21.10` | `run1.21.10Offline` |
| 1.21.10 with Fabric | `run1.21.10Fabric` | `run1.21.10FabricOffline` |

- **OptiFine:** download OptiFine 1.8.9 HD U M5 from [optifine.net](https://optifine.net/downloads) and save it unchanged as `.cache/OptiFine_1.8.9_HD_U_M5.jar`, or set `optifineJar`.
- **Fabric:** put mods for 1.21.10 in `.cache/run/1.21.10/mods/`.
- **Microsoft login:** the first signed-in launch prints a code and opens a Microsoft sign-in page. Use an account that owns Minecraft. `-PclientProfile=<name>` keeps a second account.

> [!WARNING]
> Signed-in launches use [DevLogin](https://github.com/covers1624/DevLogin), which stores tokens unencrypted in `~/.devlogin/accounts.json`. Never share that file. Delete it to forget every saved account.

## Install

Add `Artemis.jar` to the JVM arguments of a Minecraft Launcher installation. Artemis runs on an unmodified game, so no other file or version has to be installed. A Launcher install has not been checked natively yet.

**Minecraft 1.8.9**, vanilla or OptiFine, with **Java 8**:

```text
-javaagent:/path/to/Artemis.jar=1.8.9 -javaagent:/path/to/pylon-0.3.3.jar
```

[Pylon](https://github.com/notdevcody/pylon) 0.3.3 replaces LWJGL 2 and must come after Artemis. On a Retina display, add `-Dpylon.highDpi=true` to render at full pixel density.

**Minecraft 1.21.10** (experimental), vanilla or Fabric:

```text
-javaagent:/path/to/Artemis.jar=1.21.10
```

Give each version its own Game Directory. When updating from an earlier build, remove the `ArtemisTweaker` argument and the old `Artemis.jar` from the 1.8.9 classpath, and delete the `artemis-1.21.10` version.

## Use

- Press **Right Shift** in a world to open the HUD editor. Mods start disabled.
- Settings are saved under `Artemis/settings/` in the game directory.
- Artemis has only its built-in mods. For better performance add OptiFine on 1.8.9 or Fabric mods on 1.21.10.
- Artemis does not draw OptiFine capes itself. On 1.8.9, play with OptiFine to see them.
- Wavey Capes animates any cape the game draws, including OptiFine's. The idea comes from tr7zw's [WaveyCapes](https://github.com/tr7zw/WaveyCapes); the code is Artemis's own.
- Volumetric Clouds replaces the flat clouds with soft, see-through ones that have depth, and works on macOS with nothing extra to install. It is off by default, and the game's own clouds return while a shader pack is on. The idea comes from Qendolin's [Better Clouds](https://github.com/Qendolin/better-clouds); the code is Artemis's own.
- Shulker Preview shows a shulker box's contents while you hold **Left Shift** over it, and every slot with **Left Alt** as well. It also previews your Ender Chest once you have opened it in that session. The idea comes from MisterPeModder's [ShulkerBoxTooltip](https://github.com/MisterPeModder/ShulkerBoxTooltip); the code is Artemis's own.

| Mods | 1.8.9 | 1.21.10 |
| --- | --- | --- |
| 3D Skin Layers, Armor, Chat, Coordinates, CPS, FPS, Freelook, Inventory, Keystrokes, Mouse Strokes, Nametags, Ping, Potions, Reach, Resource Pack, Toggle Sprint/Sneak, Volumetric Clouds, Wavey Capes, Waypoints | Yes | Yes (some options differ) |
| FOV Modifier, Item Physics, Old Animations, Windowed Fullscreen | Yes | No |
| Shulker Preview | No | Yes |

Four 1.8.9 fixes are always on and have no settings:

- **Mouse delay:** targeting uses the camera's yaw instead of the tick-updated head yaw.
- **Hit delay:** a missed left click no longer blocks attacks for 10 ticks.
- **World-load stall:** loading or leaving a world no longer forces a full `System.gc()`.
- **Pack icons:** resource pack icons larger than 64×64 are scaled down when read.

Settings files with a former name, such as `GPSDisplay.config` or `Optimizations.config`, are renamed when the game starts.

## Develop

Open the project in IntelliJ with a JDK 21+ Gradle JVM. The launches are in the Gradle tool window under **versions > 1.8.9** or **1.21.10 > Tasks > minecraft**. Start one with Debug to attach the debugger, or add `--debug-jvm` in a terminal and attach to port 5005.

## Licence

No redistribution licence was identified for the original client. Attribution does not imply permission to redistribute its code or Minecraft binaries.

The menus use [Commissioner](https://github.com/kosbarts/Commissioner) and the HUDs use [Jersey 10](https://github.com/scfried/soft-type-jersey). Both are under the SIL Open Font License 1.1, included in the JAR as `font-licences.txt`.
