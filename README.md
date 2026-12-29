# Artemis

A source-built **Kotlin/JVM Minecraft client mod**.

![Minecraft 1.8.9 with the Artemis FPS, CPS, coordinates, keystrokes, potion and armour HUDs](docs/images/hud-1.8.9.webp)

| Target | Loader | Java (game) | Status |
| --- | --- | --- | --- |
| **Minecraft 1.8.9** | LaunchWrapper (vanilla, no OptiFine) | Java 8 (x64, or arm64 on macOS) | Supported |
| **Minecraft 1.21.10** | Locally patched vanilla client (no Fabric) | Java 21+ | Experimental |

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

| Tool | Needed for |
| --- | --- |
| **JDK 21+** | The full Gradle build and 1.21.10. The 1.8.9 module alone builds on JDK 17+. |
| **Java 8** | Running 1.8.9. On Apple Silicon use a native arm64 Java 8, such as Azul Zulu 8: it loads worlds several times faster than x86_64 Java under Rosetta. |
| **Python 3.10+** | Downloading the 1.21.10 inputs, so also the full build, and preparing a runtime. |

Gradle comes from the checked-in wrapper. The first build downloads checksum-verified official game files into `.cache/minecraft/`. Minecraft is compile-only and is never bundled into Artemis.

## Build

```bash
./gradlew build
```

This compiles every module, checks formatting and writes the installable 1.8.9 JAR to **`build/libs/Artemis.jar`**. Do not install the development or named JARs. On Windows use `gradlew.bat`. See [BUILDING.md](docs/BUILDING.md) for tasks, inputs and Java selection.

A build does not launch Minecraft. [VALIDATION.md](docs/VALIDATION.md) lists what has and has not been checked in-game.

## Launch

```bash
./gradlew :launcher:run
```

This opens a 3D launcher that signs in with Microsoft, switches mods and starts either version from this checkout. See [LAUNCHER.md](docs/LAUNCHER.md).

## Install on Minecraft 1.8.9

1. Create a Minecraft 1.8.9 profile that runs **Java 8** with main class `net.minecraft.launchwrapper.Launch`.
2. Put `Artemis.jar` on its classpath.
3. Add [Pylon](https://github.com/notdevcody/pylon) 0.3.3, either as `-javaagent:/path/to/pylon-0.3.3.jar` or in place of the LWJGL 2 jars. Pylon in a Launcher install has not been verified natively yet.
4. Add the tweaker to the game arguments, and remove OptiFine's if the profile has it:

   ```text
   --tweakClass com.github.conditioner.artemis.launch.ArtemisTweaker
   ```

5. Remove any old Artemis `-javaagent` option. Pylon's stays.

On a Retina display, add `-Dpylon.highDpi=true` to render at full pixel density.

## Install on Minecraft 1.21.10 (experimental)

1. Install the launcher version:

   ```bash
   ./gradlew :versions:1.21.10:installClientProfile -PminecraftDir="/absolute/path/to/.minecraft"
   ```

2. Restart the Minecraft Launcher and create an installation for `artemis-1.21.10` with a **separate Game Directory**.

To update, close the launcher and run the task again. It leaves vanilla and `launcher_profiles.json` alone, and refuses to touch a `versions/artemis-1.21.10` folder it does not recognise.

> [!WARNING]
> Do not distribute the patched client JAR. It contains Minecraft game code.

## Use

- Press **Right Shift** in a world to open the HUD editor. Mods start disabled.
- Settings are saved under `Artemis/settings/` in the game directory.
- Artemis loads only its built-in mods.

| Mods | 1.8.9 | 1.21.10 |
| --- | --- | --- |
| [3D Skin Layers](docs/SKIN_LAYERS.md), Armor, Capes, Coordinates, CPS, FPS, Inventory, Keystrokes, Latency, Mouse Strokes, Nametags, Optimizations, Potions, Reach, Resource Pack, Toggle Sprint/Sneak, [Waypoints](docs/WAYPOINTS.md) | Yes | Yes (some options differ) |
| Borderless Window, FOV, Item Physics, [Old Animations](docs/LEGACY_ANIMATIONS.md) | Yes | No |

Four 1.8.9 fixes are always on and have no settings:

- **Mouse delay:** targeting uses the camera's yaw instead of the tick-updated head yaw.
- **Hit delay:** a missed left click no longer blocks attacks for 10 ticks.
- **World-load stall:** loading or leaving a world no longer forces a full `System.gc()`.
- **Pack icons:** resource pack icons larger than 64×64 are scaled down when read.

Upgrading from `GPSDisplay`? Rename `GPSDisplay.config` to `Coordinates.config` to keep that profile.

## Develop

Open the project in IntelliJ with a JDK 21+ Gradle JVM and use the shared run configurations:

| Configuration | What it does |
| --- | --- |
| **Build Artemis** | Runs the Gradle build. |
| **Run Minecraft 1.8.9**, **Run Minecraft 1.21.10** | Builds and launches the client, signed in to your Microsoft account. |
| **Run Minecraft … (Offline)** | The same, as the offline user `ArtemisDev`. |
| **Attach Minecraft 1.8.9** | Attaches to a game started with `--debug-jvm`. |

For 1.8.9, first point Gradle at Java 8 in `~/.gradle/gradle.properties`. Give the Java home, not `bin/java`:

```properties
clientJavaHome=/absolute/path/to/java8/Contents/Home
```

The same launches from a terminal:

```bash
./gradlew :versions:1.8.9:runClient
```

```bash
./gradlew :versions:1.21.10:runClient
```

These start offline. Add `-PclientLogin=microsoft` to sign in, which online-mode servers need. See [Microsoft login](docs/BUILDING.md#microsoft-login), including its warning about saved tokens.

## Documentation

- [ARCHITECTURE.md](docs/ARCHITECTURE.md): modules, seams, mods, settings, events and hooks
- [MULTIVERSION.md](docs/MULTIVERSION.md): version layout, hooks and adding a version
- [BUILDING.md](docs/BUILDING.md): tasks, inputs, runtimes and login
- [UI.md](docs/UI.md): the menu engine, motion and the HUD editor
- [HUDS.md](docs/HUDS.md), [NAMETAGS.md](docs/NAMETAGS.md), [CAPES.md](docs/CAPES.md), [SKIN_LAYERS.md](docs/SKIN_LAYERS.md), [LEGACY_ANIMATIONS.md](docs/LEGACY_ANIMATIONS.md): what each mod does
- [OPTIMIZATIONS.md](docs/OPTIMIZATIONS.md), [RENDERER.md](docs/RENDERER.md): performance features and the 1.8.9 terrain renderer
- [VALIDATION.md](docs/VALIDATION.md): manual checks and known limitations

## Licence

No redistribution licence was identified for the original client. Attribution does not imply permission to redistribute its code or Minecraft binaries.
