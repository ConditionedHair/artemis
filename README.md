# Artemis

A source-built **Kotlin/JVM Minecraft client mod**.

| Target | Loader | Java (game) | Status |
| --- | --- | --- | --- |
| **Minecraft 1.8.9** | LaunchWrapper (vanilla, no OptiFine) | Java 8 (x64, or arm64 on macOS) | Supported |
| **Minecraft 1.21.10** | Locally patched vanilla client (no Fabric) | Java 21+ | Experimental |

Original client credit: **Danterus** ([upstream publisher](https://github.com/LynithDev)).

## Contents

- [Quick start](#quick-start)
- [Requirements](#requirements)
- [Build](#build)
- [Install on Minecraft 1.8.9](#install-on-minecraft-189)
- [Install on Minecraft 1.21.10 (experimental)](#install-on-minecraft-12110-experimental)
- [Develop and debug](#develop-and-debug)
- [Using Artemis](#using-artemis)
- [Architecture](#architecture)
- [Documentation](#documentation)

## Quick start

Pick the path that matches what you want to do:

```mermaid
flowchart TD
    start([What do you want to do?]) --> q1{Play or develop?}
    q1 -->|Play on 1.8.9| a1["./gradlew :versions:1.8.9:clientJar<br/>then add Artemis.jar to a LaunchWrapper profile"]
    q1 -->|Play on 1.21.10| a2["./gradlew :versions:1.21.10:installClientProfile<br/>-PminecraftDir=..."]
    q1 -->|Develop| q2{Which version?}
    q2 -->|1.8.9| d1["IntelliJ: Run Minecraft 1.8.9<br/>(needs Java 8)"]
    q2 -->|1.21.10| d2["IntelliJ: Run Minecraft 1.21.10<br/>(needs JDK 21+)"]
    a1 --> see1[See Install on 1.8.9]
    a2 --> see2[See Install on 1.21.10]
    d1 --> see3[See Develop and debug]
    d2 --> see3
```

## Requirements

| Tool | Needed for | Notes |
| --- | --- | --- |
| **JDK 21+** | Full Gradle build, 1.21.10 | Gradle **9.9.4** via the bundled wrapper. The 1.8.9 module alone builds on JDK 17+. |
| **Java 8** | Running 1.8.9 | x86_64 on every OS. On Apple Silicon, prefer a native arm64 Java 8 (for example Azul Zulu 8): Pylon ships macOS arm64 natives, and it loads a world several times faster than x86_64 Java under Rosetta. arm64 Java 8 is rejected on Linux and Windows. |
| **Python 3** (3.10+ for 1.8.9 runtime prep) | Runtime preparation, 1.21.10 install | Not needed for a plain build. |
| **Pylon 0.3.3** | Running 1.8.9 | LWJGL 3 + SDL 3 behind the LWJGL 2 API. `runClient` fetches it for you; Launcher installs must add it themselves. |

The first build downloads checksum-verified official client and mapping inputs into `.cache/minecraft/`. Minecraft and its libraries are compile-only and are never bundled into Artemis. The Kotlin runtime is bundled and relocated to avoid conflicts with other mods.

## Build

```bash
./gradlew clean build
```

On Windows, use `gradlew.bat clean build`.

This compiles every module and checks Kotlin formatting. To produce the installable 1.8.9 JAR:

```bash
./gradlew :versions:1.8.9:clientJar
```

The output is **`build/libs/Artemis.jar`**. Install that JAR, not the development or named artifacts.

### Formatting

```bash
./gradlew formatKotlin
```

```bash
./gradlew checkKotlinFormat
```

The check also runs as part of `build`. ktlint enforces real tabs, no trailing whitespace and a final newline in Kotlin sources and Gradle Kotlin DSL scripts. `.editorconfig` matches this in editors. Naming and other style rules are intentionally off.

> [!NOTE]
> The build does not launch Minecraft or verify native OpenGL behaviour. See [`docs/VALIDATION.md`](docs/VALIDATION.md) for manual checks and known limitations, and [`docs/BUILDING.md`](docs/BUILDING.md) for every input, task and the GitHub setup. `./gradlew minecraftSources` optionally generates readable game sources for local browsing.

## Install on Minecraft 1.8.9

```mermaid
flowchart LR
    b["Build<br/>Artemis.jar"] --> p["Minecraft 1.8.9 profile<br/>main class:<br/>net.minecraft.launchwrapper.Launch"]
    p --> c[Add Artemis.jar<br/>to the classpath]
    c --> y[Add Pylon<br/>-javaagent]
    y --> t[Add the Artemis tweaker]
    t --> r([Launch with Java 8])
```

1. Build `Artemis.jar` (see [Build](#build)).
2. Use a Minecraft 1.8.9 profile running **Java 8**, with main class `net.minecraft.launchwrapper.Launch`.
3. Put `Artemis.jar` on the launch classpath.
4. Add Pylon 0.3.3, either as a JVM option (`-javaagent:/path/to/pylon-0.3.3.jar`) or in place of the LWJGL 2 jars. Pylon on Launcher installs has not been verified natively yet.
5. Add the Artemis tweaker to the game arguments:

   ```text
   --tweakClass com.github.conditioner.artemis.launch.ArtemisTweaker
   ```

   Artemis targets vanilla 1.8.9. OptiFine is not supported: remove its tweaker from the profile.
6. Remove any old Artemis `-javaagent` option. Pylon's agent stays.

**Optional mappings.** Production uses obfuscated mappings by default. To load `Artemis/mappings/name.txt` (relative to the game's working directory), add the JVM option `-Dartemis.mappings=name`.

## Install on Minecraft 1.21.10 (experimental)

Requires **JDK 21+** and **Python 3**.

```mermaid
flowchart LR
    g["./gradlew :versions:1.21.10:installClientProfile"] --> v["versions/artemis-1.21.10<br/>in your .minecraft"]
    v --> l[Restart the<br/>Minecraft Launcher]
    l --> i["New installation:<br/>artemis-1.21.10<br/>+ separate Game Directory"]
    i --> w([Enter a world,<br/>press Right Shift])
```

1. Install the launcher version:

   ```bash
   ./gradlew :versions:1.21.10:installClientProfile -PminecraftDir="/absolute/path/to/.minecraft"
   ```

2. Restart the official Minecraft Launcher.
3. Create an installation for `artemis-1.21.10` and give it a **separate Game Directory** for its settings and worlds.
4. Enter a world and press **Right Shift** to open the HUD editor.

The task leaves vanilla and `launcher_profiles.json` alone. To reinstall, close the launcher, delete only `versions/artemis-1.21.10`, then rerun the task.

> [!WARNING]
> Do not distribute the patched client JAR. It contains local Minecraft game code.

**Ported so far:** Frame Rate, Armor, Inventory, Coordinates, CPS, Keystrokes, Mouse Strokes, Resource Pack, Potions, Latency, Reach, Toggle Sprint/Sneak, Optimizations (chat settings) and Nametags. Chat Background is left to vanilla's Text Background Opacity. Legacy Animations, FOV, Item Physics and Borderless Window stay on 1.8.9.

## Develop and debug

The Minecraft Launcher is **not** needed for development. Shared IntelliJ run configurations live in `.run/`:

| Configuration | What it does |
| --- | --- |
| **Build Artemis** | Runs the Gradle build. |
| **Run Minecraft 1.8.9** | Builds `Artemis.jar`, prepares the runtime and launches vanilla 1.8.9 through LaunchWrapper with Pylon. Run or Debug. |
| **Attach Minecraft 1.8.9** | Optional fallback: attaches to a game started with `--debug-jvm`. |
| **Run Minecraft 1.21.10** | Launches the patched 1.21.10 client directly, offline. |

### 1.8.9 one-time setup

1. **Point Gradle at Java 8.** In `~/.gradle/gradle.properties`, set the Java *home* (not `bin/java`):

   ```properties
   clientJavaHome=/absolute/path/to/java8/Contents/Home
   ```

   Lookup order is `clientJavaHome`, then `JAVA8_HOME`, then `java8Home`. Without any of them, macOS uses `.cache/jdk8-arm64/Contents/Home` when Gradle runs on an arm64 JVM and that Java exists, otherwise `.cache/jdk8-x64/Contents/Home`. Linux and Windows use `.cache/jdk8`. Java is never installed automatically. For a single run, pass `-PclientJavaHome=/absolute/path/to/java8/Contents/Home` instead. On Apple Silicon, an arm64 Java 8 runs natively; an x86_64 one needs Rosetta.

2. **Run.** Reload the Gradle project in IntelliJ, pick **Run Minecraft 1.8.9** and click **Run** or **Debug**. Debug targets the game JVM, not the Gradle daemon, so set breakpoints before launching. Do not add JDWP arguments by hand.

```mermaid
sequenceDiagram
    participant IDE as IntelliJ / Gradle
    participant Cache as .cache/minecraft
    participant Game as Java 8 game JVM
    IDE->>IDE: validateClientRuntime (Java 8, x64 or macOS arm64)
    IDE->>Cache: prepareClientRuntime (download + verify)
    IDE->>IDE: clientJar → build/libs/Artemis.jar
    IDE->>Game: runClient (Pylon agent + LaunchWrapper + Artemis)
    Note over Game: Runs in .cache/client/,<br/>isolated from your normal game
```

The first run downloads checksum-verified game files, libraries, assets and natives. Later runs verify and reuse them. The development identity is `ArtemisDev` with an offline UUID, which is **not** valid for authenticated multiplayer. Change the name with `-PclientUsername=YourName`. No Microsoft credentials are stored.

### 1.8.9 command-line tasks

| Command | Purpose |
| --- | --- |
| `./gradlew prepareClientRuntime` | Download and verify only. Needs no Java 8. |
| `./gradlew validateClientRuntime` | Check Java 8 and its architecture. |
| `./gradlew :versions:1.8.9:runClient` | Build and launch vanilla 1.8.9 with Pylon and Artemis. |
| `./gradlew :versions:1.8.9:runClient --debug-jvm` | Suspend the game on port 5005, then attach with **Attach Minecraft 1.8.9**. |

Use `-PpythonExecutable=/path/to/python3` to override the preparation interpreter. Never expose the Java 8 debug socket to untrusted networks. Restart the game after injector changes so the built JAR and loaded classes stay in sync.

> [!IMPORTANT]
> Do not add `-XstartOnFirstThread` or LWJGL 2 high-DPI flags to the 1.8.9 launch: Pylon dispatches SDL calls to the macOS main queue itself. `runClient` passes Pylon's own `-Dpylon.highDpi=true` so 1.8.9 renders at the display's full pixel density on Retina screens (`-PclientHighDpi=false` turns it off); Launcher installs should add the same JVM option. Do not point `java.library.path` at the old LWJGL 2 natives either, because LWJGL 3 extracts Pylon's own.

### 1.21.10 development

Reload Gradle with a **JDK 21+ Gradle JVM** and choose **Run Minecraft 1.21.10**, or run:

```bash
./gradlew :versions:1.21.10:runClient
```

The first run downloads vanilla libraries and assets. Worlds and settings are isolated in `.cache/vanilla12110/dev-game`.

## Using Artemis

- Press **Right Shift** to open the HUD editor.
- Built-in mods are **disabled** until enabled.
- Settings are saved under `Artemis/settings/`. Built-in keys use lower camelCase, such as `backgroundColor` and `showInSinglePlayer`.

**Built-in mods (1.8.9):** armour, click rate, FOV, frame rate, coordinates, item physics, keystrokes, legacy animations, chat optimisations, latency, potion effects, reach distance, toggle movement and borderless fullscreen. Artemis loads only built-in mods.

HUDs use aspect-preserving sizing and [Evergreen-inspired appearance defaults](docs/HUD_APPEARANCE.md). Saved appearance settings are preserved. The Minecraft menus stay native, while Artemis's own catalogue, settings and HUD editor use a charcoal and lavender theme.

Four 1.8.9 fixes are always on. They are injectors, not mods, and have no settings:

- **Mouse delay** (MouseDelayFix): local-player targeting uses camera yaw instead of tick-updated head yaw. It does not change raw mouse polling.
- **Hit delay** (HitDelayFix): a left click that misses no longer blocks attacks for the next 10 ticks. The click that refocuses the game window still does not attack.
- **World-load stall** (MemoryFix): loading or leaving a world no longer forces a full `System.gc()`. Out-of-memory recovery keeps its collections.
- **Pack icons** (MemoryFix): resource pack icons larger than 64×64 are scaled down when read. MemoryFix's cape-leak patch targets OptiFine's `CapeUtils`, which vanilla does not have.

> [!TIP]
> **Upgrading from `GPSDisplay`?** That mod is now `Coordinates`. Rename `GPSDisplay.config` to `Coordinates.config` to keep your profile.

## Architecture

All mod definitions, settings and shared UI live in `core`, which compiles without Minecraft, LWJGL or the client JAR. Each `versions/<version>` module supplies native rendering adapters, patches and startup.

```mermaid
flowchart TB
    subgraph core["core (no Minecraft dependency)"]
        mods[Mod definitions + settings]
        ui[Shared UI + events]
        engine[InjectionEngine<br/>@Hook · @Inject/@At · @Modify]
    end
    subgraph v189["versions/1.8.9"]
        tweak[launch/ArtemisTweaker<br/>LaunchWrapper]
        inj189[platform.minecraft189.injector<br/>Injectors.kt]
        adapt189[Native rendering adapters]
    end
    subgraph v121["versions/1.21.10 (experimental)"]
        patch[launch/PatchClient<br/>offline-patched client]
        inj121[platform.minecraft12110.injector<br/>Injectors.kt]
        adapt121[Native rendering adapters]
    end
    v189 --> core
    v121 --> core
```

### 1.8.9 startup

```mermaid
sequenceDiagram
    participant LW as LaunchWrapper
    participant AT as ArtemisTweaker
    participant CT as launch.ArtemisClassTransformer
    participant MC as Minecraft.run
    participant AC as ArtemisClient
    LW->>AT: run tweaker
    AT->>CT: register transformer
    CT->>CT: InjectionEngine patches classes at load
    MC->>AC: initialize() at HEAD (game thread)
    AC->>AC: registerClientFeatures()
    Note over AC: renderer, built-in mods, settings,<br/>image resources, event listeners
```

Client registration happens in [`ArtemisClient.kt`](core/src/main/kotlin/com/github/conditioner/artemis/client/ArtemisClient.kt) (`registerClientFeatures`). Each version lists its injectors in `platform.<version>.injector.Injectors.kt`, separate from `GamePlatform`, and hook callbacks consult the live mod registry. Both version modules share one layout, described in [`docs/MULTIVERSION.md`](docs/MULTIVERSION.md).

| Responsibility | Package |
| --- | --- |
| Client startup and registration | `client` |
| HUDs and gameplay mods | `mod.impl.<purpose>` |
| Mod registration, metadata and configuration | `mod`, `mod.settings` |
| Screen lifecycle and input routing | `ui.screen` |
| HUD composition and visibility | `ui.hud` |
| Retained menu elements, controls and layout DSL | `ui.retained` |
| Legacy HUD drawables and widgets | `ui.element`, `ui.element.text`, `ui.control` |
| Settings sections and controls | `ui.settings.section`, `ui.settings.control` |
| Typed drawing and clipping | `ui.render` |
| How Artemis enters the game (per version) | `launch` |
| Version-specific game integration | `platform.minecraft189`, `platform.minecraft12110` |

Read [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md) for hook authoring and [`docs/MULTIVERSION.md`](docs/MULTIVERSION.md) for how versions plug in.

## Documentation

**Project**

- [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md): module responsibilities and developer examples
- [`docs/MULTIVERSION.md`](docs/MULTIVERSION.md): shared core and version modules
- [`docs/BUILDING.md`](docs/BUILDING.md): reproducible inputs, source generation and GitHub setup
- [`docs/UI.md`](docs/UI.md): retained elements, Kotlin builders, layout and interaction
- [`docs/VALIDATION.md`](docs/VALIDATION.md): manual verification and known limitations

**HUDs and mods**

- [Armor](docs/ARMOR_HUD.md) · [Coordinates](docs/COORDINATES_HUD.md) · [CPS](docs/CPS_HUD.md) · [FPS](docs/FPS_HUD.md) · [Inventory](docs/INVENTORY_HUD.md) · [Keystrokes](docs/KEYSTROKES_HUD.md)
- [Latency](docs/LATENCY_HUD.md) · [Mouse Strokes](docs/MOUSE_STROKES_HUD.md) · [Nametags](docs/NAMETAGS.md) · [Optimizations](docs/OPTIMIZATIONS.md) · [Potions](docs/POTIONS_HUD.md) · [Resource Pack](docs/RESOURCE_PACK_HUD.md) · [HUD appearance](docs/HUD_APPEARANCE.md)

## Scope and licence

Friends, database and backend integrations are absent. Obsolete parsing and reflection utilities, empty screens, duplicate sliders and old recovery tools have been removed.

No redistribution licence for the supplied original client was identified. Attribution does not imply permission to redistribute original code or Minecraft binaries.
