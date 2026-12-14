# Artemis

A source-built **Kotlin/JVM startup agent for OptiFine Minecraft 1.8.9**, targeting Java 8. Original client credit: **Danterus** ([upstream publisher](https://github.com/LynithDev)). Install the source-built `build/libs/Artemis.jar`.

## Start here

**Modules:** `core` contains all mod definitions, shared behaviour and UI, without Minecraft dependencies. `versions/1.8.9` supplies native rendering adapters, patches and optimizations. Only 1.8.9 is implemented. See [multi-version architecture](docs/MULTIVERSION.md).

**Client registration:** [`client/ArtemisClient.kt`](core/src/main/kotlin/com/github/conditioner/artemis/client/ArtemisClient.kt), method **`registerClientFeatures`**.

```text
ArtemisAgent.premain
  → Minecraft class-loader discovery
  → ArtemisClient.initialize
  → registerClientFeatures
  → Transformer.applyTransformers
```

`registerClientFeatures` installs the renderer, built-in/trusted external mods, persisted settings, image resources and event listeners. There is no `ArtemisStartRunnable`, second bootstrap wrapper or dummy GUI package.

| Responsibility | Production package |
| --- | --- |
| Client startup and registration | `client` |
| HUDs and gameplay mods | `mod.impl.<purpose>` |
| Mod registration, metadata and configuration | `mod`, `mod.settings` |
| Screen lifecycle and input routing | `ui.screen` |
| HUD composition and visibility | `ui.hud` |
| Retained menu elements, controls and layout DSL | `ui.retained` |
| Legacy HUD/external drawables and widgets | `ui.element`, `ui.element.text`, `ui.control` |
| Settings sections and controls | `ui.settings.section`, `ui.settings.control` |
| Typed drawing and clipping | `ui.render` |
| Version-specific game integration | `platform.minecraft189` |

The Minecraft main menu, standard native buttons, built-in menus and HUD editor chrome share the splash's drawn-bow branding, charcoal/lavender theme and bundled sans-serif typography, without changing actual HUD styling. Localised native button captions fall back to Minecraft's font when needed, and unknown custom controls retain their original rendering and behaviour. See [`docs/UI.md`](docs/UI.md) for the retained UI interface and [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md) for module registration. New menus use build-once elements, local callbacks, typed values, layout containers and centralised focus/drag/clipping.

## Build and validation

Run Gradle **9.9.0** with **JDK 17+**. Kotlin **2.4.21** compiles to Java 8 bytecode and APIs. The Kotlin runtime is bundled and relocated to avoid conflicts with other mods. Build configuration uses `build.gradle.kts` and `settings.gradle.kts`.

```sh
./gradlew clean build
```

Windows: `gradlew.bat clean build`. Install **`build/libs/Artemis.jar`**, not the development/named artifacts.

To run tests and the native-agent smoke check on the locally cached Java 8 installation:

```sh
./gradlew clean build -Pjava8Home="$PWD/.cache/jdk8/Contents/Home"
```

The build runs JUnit tests, a real `-javaagent` smoke JVM and formatting checks. Validation covers behaviour, packaged serialization, game linkage, hooks and compiled Java-extension interoperability. No JVM module-opening flags are needed. These checks do **not** launch Minecraft or validate native OpenGL interaction. See [`docs/VALIDATION.md`](docs/VALIDATION.md) for limitations.

All active sources and tests use `src/*/kotlin`. Kotlin interfaces use native `val`/`var` properties, including abstract declarations, and singleton helpers use `object` rather than Java-style static wrappers. To format or check Kotlin and Gradle Kotlin DSL whitespace:

```sh
./gradlew formatKotlin
./gradlew checkKotlinFormat
```

The formatting check is also part of `build`. ktlint enforces real tabs (displayed as four spaces), trailing-whitespace removal and a final newline in active Kotlin sources and Gradle Kotlin DSL scripts. `.editorconfig` configures matching editor indentation, with spaces retained for Python, YAML, JSON and Markdown. Naming and other style rules are intentionally disabled.

The first build downloads checksum-verified official client/mapping inputs into `.cache/minecraft/`. Minecraft and its platform libraries are compile-only and never bundled into the agent. Python and OptiFine are not required to build. `./gradlew minecraftSources` optionally generates readable game sources for local browsing.

See [`docs/BUILDING.md`](docs/BUILDING.md) for every input/task, OptiFine import, repository contents and GitHub setup. The included GitHub Actions workflow builds from a fresh checkout.

## Install

In an existing OptiFine 1.8.9 launcher installation, use Java 8 and add:

```text
-javaagent:/absolute/path/to/Artemis.jar=1.8.9,null
```

The `null` argument selects the production obfuscated namespace. Other game versions, arbitrary runtime namespaces and dynamic attachment are not supported.

Optional trusted external JARs retain the launcher argument format:

```text
-javaagent:/absolute/path/to/Artemis.jar=1.8.9,null,/path/to/mod.jar
```

External mods execute with game permissions. Their metadata retains `Name`, `Main-Class` and slash-separated `Versions`. Paths containing commas are unsupported. External mods using the previous package namespace **must be rebuilt against the `com.github.conditioner.artemis` interfaces**.

HUDs use aspect-preserving sizing and [Evergreen-inspired appearance defaults](docs/HUD_APPEARANCE.md), including rounded backgrounds, content-sized text boxes and tighter keystroke/potion spacing. Saved appearance settings are preserved. The [Coordinates HUD](docs/COORDINATES_HUD.md) supports vertical/horizontal layouts, dimension conversion, optional angles and direction indicators, and per-axis label colours.

The [Resource Pack HUD](docs/RESOURCE_PACK_HUD.md) shows the active texture pack's icon, title and wrapped description, with an Ignore Overlay option.

[Nametags](docs/NAMETAGS.md) independently implements PolyNametag-style customisation, including third-person self labels, text and background styling, and category-specific F1 visibility, without Fabric or OneConfig.

Settings are stored under `Artemis/settings/`, with legacy typed settings loading. The former `GPSDisplay` ID is now `Coordinates`; rename `GPSDisplay.config` to `Coordinates.config` to retain an existing profile. Built-in keys use lower camelCase, such as `backgroundColor`, `updateRate` and `showInSinglePlayer`; the key-casing migration does not change mod IDs, filenames or format tokens. Right Shift opens the HUD editor. Built-in mods are disabled unless enabled in saved settings. The [Potions HUD](docs/POTIONS_HUD.md) supports configurable layouts, sorting, text, blinking and filters, with dummy effects in the editor when none are active. The [Inventory HUD](docs/INVENTORY_HUD.md) displays player storage or remembered Ender Chest contents, with custom and resource-pack backgrounds. [Mouse Strokes](docs/MOUSE_STROKES_HUD.md) visualises camera or raw mouse movement as a dot or fading trail, with its own catalogue icon.

The Minecraft 1.8.9 mouse-delay correction is permanently installed by the platform, not listed as a mod. Local-player targeting uses camera yaw instead of tick-updated head yaw, while preserving partial-tick interpolation and other entities' behaviour. It does not remove attack/miss cooldowns or change raw mouse polling.

## IntelliJ: standalone Run/Debug

**Minecraft Launcher is not required.** The shared **Run Minecraft with Artemis** configuration builds the agent, prepares official Minecraft 1.8.9 dependencies and launches the game directly. Gradle uses JDK 17+, while the game uses a separate **x64 Java 8** runtime. Python 3.10+ is required for runtime preparation.

### One-time setup

1. Download **OptiFine 1.8.9** from [the official site](https://optifine.net/downloads), then run `./gradlew importOptiFine -PoptifineJar="/absolute/path/to/OptiFine.jar"`. Alternatively supply it at `.cache/optifine/OptiFine-1.8.9.jar` or set `optifineJar` in `~/.gradle/gradle.properties`. Use a trusted JAR containing `optifine.OptiFineTweaker`. OptiFine is not automatically downloaded or redistributed.
2. Set `clientJavaHome` in `~/.gradle/gradle.properties` to an **Intel/x64 Java 8** JDK/JRE home (not its `bin/java` executable). `JAVA8_HOME` and the existing `java8Home` Gradle property are also supported, in that precedence order after `clientJavaHome`.

   ```properties
   clientJavaHome=/absolute/path/to/x64-java8/Contents/Home
   optifineJar=/absolute/path/to/OptiFine_1.8.9_HD_U_M5.jar
   ```

   On macOS, the default Java home is `.cache/jdk8-x64/Contents/Home`. On Linux/Windows it is `.cache/jdk8`. **Apple Silicon requires Rosetta and x64 Java 8**, because Mojang's LWJGL 2 natives are Intel binaries. ARM Java 8 is rejected before launch. Java is not automatically installed by the tasks.
3. Reload the Gradle project in IntelliJ, select **Run Minecraft with Artemis**, then click **Run** or **Debug**. The configuration enables debugging forked Gradle JVM tasks, so Debug targets the game `JavaExec`, not the Gradle daemon. Set breakpoints in Artemis source before launch. Do not add JDWP arguments manually to this configuration.

The first run downloads checksum-verified game files, libraries, assets, logging configuration and OS-specific natives into `.cache/minecraft/`. Subsequent runs verify and reuse them. The game runs in **`.cache/client/`**, isolated from normal Minecraft settings, worlds and Artemis settings. Only trusted local OptiFine code and the newly built `build/libs/Artemis.jar` are injected. Historical reference binaries are never used.

On macOS, the agent installs an early OptiFine window compatibility patch. Minecraft handles display-mode transitions instead of OptiFine's extra mode/vsync/update routine, and post-creation resize toggles are skipped. OptiFine-specific fullscreen resolution overrides are unavailable on macOS. Do not add `-XstartOnFirstThread` or force high-DPI JVM flags to this LWJGL 2 launch.

The development identity defaults to `ArtemisDev`, with an offline UUID and placeholder token. This is for local development, **not authenticated multiplayer**. Change the name with `-PclientUsername=YourName` or `clientUsername` in Gradle properties. No Microsoft credentials or tokens are stored.

### Command-line tasks

```sh
./gradlew prepareClientRuntime       # Download/verify only; no Java 8 or OptiFine needed
./gradlew validateClientRuntime      # Check Java 8, architecture and local OptiFine
./gradlew runClient                  # Build and launch with OptiFine + Artemis
./gradlew runClient --debug-jvm      # Suspend game JVM on port 5005 for remote attachment
```

For the last command, click Debug on **Attach Minecraft 1.8.9** after the console prints `Listening for transport dt_socket at address: 5005`. Java 8's debug socket must not be exposed to untrusted networks. The attach configuration remains an optional fallback, not the primary launch workflow.

`-PvanillaClient=true` skips OptiFine for diagnostics only. It still loads Artemis, but does not establish OptiFine compatibility. `-PpythonExecutable=/path/to/python3` overrides the preparation interpreter. Runtime preparation tests can be run with `python3 -m unittest discover -s tools -p 'test_prepare_client.py'`.

Restart after agent changes so the built JAR and loaded classes stay in sync. Do not add `-XstartOnFirstThread`, which is an LWJGL 3 convention, to this LWJGL 2 launch.

## Scope

All 15 built-ins remain: armour, click rate, FOV, frame rate, coordinates, item physics, keystrokes, attack-delay fix, legacy animations, chat optimisations, latency, potion effects, reach distance, toggle movement and borderless fullscreen.

Friends/database/backend integrations and other game-version implementations are absent. Obsolete parsing/reflection utilities, empty screens, duplicate sliders, unused session access, deprecated aliases and old recovery tools have been removed.

## Documentation

- [`docs/LOADING_SCREEN.md`](docs/LOADING_SCREEN.md): native drawn-bow startup splash, loading milestones and theme options.

- [`docs/UI.md`](docs/UI.md): retained elements, Kotlin builders, layout, interaction and settings migration.
- [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md): module responsibilities and developer examples.
- [`docs/BUILDING.md`](docs/BUILDING.md): reproducible inputs, source generation and GitHub setup.
- [`docs/ARMOR_HUD.md`](docs/ARMOR_HUD.md): armour HUD behaviour and settings.
- [`docs/INVENTORY_HUD.md`](docs/INVENTORY_HUD.md): player inventory, Ender Chest tracking and appearance.
- [`docs/FPS_HUD.md`](docs/FPS_HUD.md): FPS statistics and presentation.
- [`docs/CPS_HUD.md`](docs/CPS_HUD.md): attack/use CPS, custom divider, and inactivity hiding.
- [`docs/LATENCY_HUD.md`](docs/LATENCY_HUD.md): measured status ping, refresh rate, format tokens and session statistics.
- [`docs/KEYSTROKES_HUD.md`](docs/KEYSTROKES_HUD.md): keystrokes layout, input and animation options.
- [`docs/VALIDATION.md`](docs/VALIDATION.md): verification commands and known limitations.

No redistribution licence for the supplied original client was identified. Attribution does not imply permission to redistribute original code or Minecraft binaries.
