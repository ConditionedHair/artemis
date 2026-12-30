# Artemis

A source-built **Kotlin/JVM Minecraft client mod**.

![Minecraft 1.8.9 with the Artemis FPS, CPS, coordinates, keystrokes, potion and armour HUDs](docs/images/hud-1.8.9.webp)

| Target | Loader | Java (game) | Status |
| --- | --- | --- | --- |
| **Minecraft 1.8.9** | Java agent, on vanilla or OptiFine | Java 8 (x64, or arm64 on macOS) | Supported |
| **Minecraft 1.21.10** | Java agent, on vanilla or Fabric | Java 21+ | Experimental |

Original client credit: **Danterus** ([upstream publisher](https://github.com/LynithDev)).

## Screenshots

| Modules | Module settings |
| --- | --- |
| ![Modules menu with a toggle and settings link on each module card](docs/images/modules.webp) | ![Keystrokes settings beside a live preview](docs/images/module-settings.webp) |

| HUD editor | Minecraft 1.21.10 |
| --- | --- |
| ![HUD editor with its grid, outlined HUDs and toolbar](docs/images/hud-editor.webp) | ![Artemis HUDs above a lake in Minecraft 1.21.10](docs/images/hud-1.21.10.webp) |

The first three show 1.8.9. HUD positions, colours and backgrounds are all configurable.

## Requirements

Install a **JDK 21 or newer**. Everything else is automatic: the checked-in wrapper brings Gradle, and the first build or launch downloads checksum-verified game files into `.cache/minecraft/`. The first 1.8.9 launch also downloads Azul Zulu 8 into Gradle's own folder. Minecraft is never bundled into Artemis.

## Build

```bash
./gradlew build
```

This compiles every module, checks formatting and writes **`build/libs/Artemis.jar`**, one Java agent for both versions. On Windows use `gradlew.bat`. See [BUILDING.md](docs/BUILDING.md) for tasks, inputs and Java selection.

A build does not launch Minecraft. [VALIDATION.md](docs/VALIDATION.md) lists what has and has not been checked in-game.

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

OptiFine needs [its JAR](docs/BUILDING.md#loaders). The first signed-in launch opens a Microsoft sign-in page. See [Microsoft login](docs/BUILDING.md#microsoft-login), including its warning about saved tokens.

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

| Mods | 1.8.9 | 1.21.10 |
| --- | --- | --- |
| [3D Skin Layers](docs/SKIN_LAYERS.md), Armor, Chat, Coordinates, CPS, FPS, [Freelook](docs/FREELOOK.md), Inventory, Keystrokes, Latency, Mouse Strokes, Nametags, Potions, Reach, Resource Pack, Toggle Sprint/Sneak, [Waypoints](docs/WAYPOINTS.md) | Yes | Yes (some options differ) |
| Borderless Window, FOV, Item Physics, [Old Animations](docs/LEGACY_ANIMATIONS.md) | Yes | No |

Four 1.8.9 fixes are always on and have no settings:

- **Mouse delay:** targeting uses the camera's yaw instead of the tick-updated head yaw.
- **Hit delay:** a missed left click no longer blocks attacks for 10 ticks.
- **World-load stall:** loading or leaving a world no longer forces a full `System.gc()`.
- **Pack icons:** resource pack icons larger than 64×64 are scaled down when read.

Upgrading from `GPSDisplay`? Rename `GPSDisplay.config` to `Coordinates.config` to keep that profile.

## Develop

Open the project in IntelliJ with a JDK 21+ Gradle JVM. The launches are in the Gradle tool window under **versions > 1.8.9** or **1.21.10 > Tasks > minecraft**. Start one with Debug to attach the debugger, or add `--debug-jvm` in a terminal and attach to port 5005.

## Documentation

- [AGENT.md](docs/AGENT.md): startup, mixins and mappings
- [ARCHITECTURE.md](docs/ARCHITECTURE.md): modules, seams, mods, settings, events and hooks
- [MULTIVERSION.md](docs/MULTIVERSION.md): version layout, hooks and adding a version
- [BUILDING.md](docs/BUILDING.md): tasks, inputs, runtimes and login
- [UI.md](docs/UI.md): the menu engine, motion and the HUD editor
- [HUDS.md](docs/HUDS.md), [NAMETAGS.md](docs/NAMETAGS.md), [SKIN_LAYERS.md](docs/SKIN_LAYERS.md), [LEGACY_ANIMATIONS.md](docs/LEGACY_ANIMATIONS.md), [FREELOOK.md](docs/FREELOOK.md): what each mod does
- [OPTIMIZATIONS.md](docs/OPTIMIZATIONS.md), [RENDERER.md](docs/RENDERER.md): what replaced the performance features, the Chat mod, and the order vanilla 1.8.9 draws a frame in
- [VALIDATION.md](docs/VALIDATION.md): manual checks and known limitations

## Licence

No redistribution licence was identified for the original client. Attribution does not imply permission to redistribute its code or Minecraft binaries.
