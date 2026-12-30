# Building and running

## Modules

| Project | Contents |
| --- | --- |
| `core` | Shared library for Java 8 with no Minecraft or LWJGL dependency. `verifyCoreDependencies` rejects game JARs and version projects on its classpath. |
| `versions:1.8.9`, `versions:1.21.10` | Adapters, mixins, mappings and runtime for one version. |
| `agent` | The [Java agent](AGENT.md) and Mixin. Packages every module as `build/libs/Artemis.jar`. |

## How the build is organised

| File | Contents |
| --- | --- |
| `build.gradle.kts` | What every module shares: group, version, Java release, repositories, reproducible archives and formatting |
| `buildSrc/` | The `artemis.minecraft` plugin that both versions apply: download, remap, package and launch. Also the Kotlin and Shadow plugin versions |
| `versions/<version>/build.gradle.kts` | Only what differs: libraries, mapping inputs, and one `client(...)` call per loader |
| `agent/build.gradle.kts` | Packaging of `Artemis.jar` and the mixin checks |

## Tasks

Task names are unique, so they work from the root without a module path. `./gradlew tasks --group minecraft` lists the launches.

| Task | Purpose |
| --- | --- |
| `build` | Compile everything, check formatting and package `Artemis.jar`. |
| `agentJar` | Package only `build/libs/Artemis.jar`. |
| `run1.8.9`, `run1.8.9OptiFine`, `run1.21.10`, `run1.21.10Fabric` | Build and launch, signed in. Add `Offline` to the name to play as an offline user, and `--debug-jvm` to wait for a debugger on port 5005. |
| `verifyMixins` | Check that every mixin applies in each setup, without opening the game. |
| `formatKotlin`, `checkKotlinFormat` | ktlint whitespace rules with tabs. `build` runs the check. |
| `:core:build` | Build core alone, with no game downloads. |
| `prepareClientRuntime` | Download and verify the libraries and assets of both versions. Launches run it. |
| `minecraftSources` | Decompile 1.8.9 into `.cache/minecraft/1.8.9/sources/` for local reading. Never compiled or packaged. |

`build` also runs `downloadMinecraft`, `prepareMappings` and `prepareMinecraft` for each version, and `traceKotlin`, which lists the Kotlin library members the version modules use.

Optional properties, passed with `-P` or set in `~/.gradle/gradle.properties`:

| Property | Effect |
| --- | --- |
| `optifineJar` | Path of the OptiFine JAR (default `.cache/OptiFine_1.8.9_HD_U_M5.jar`). |
| `clientUsername` | Offline user name (default `ArtemisDev`). |
| `clientProfile` | Name of a second [Microsoft login](#microsoft-login). |
| `clientHighDpi=false` | Turn off Retina rendering on 1.8.9. |

## Inputs

Each version pins the SHA-1 of its Mojang metadata, which carries the checksum of the client, libraries and asset index. Mapping downloads are pinned by SHA-256 beside their URLs. Everything is cached in `.cache/minecraft/`, and libraries and assets are shared by both versions. 1.8.9 uses MCP stable 22: tiny-remapper creates a named client to compile against, then remaps Artemis back for production. 1.21.10 uses Mojang's mappings the same way, plus Fabric's intermediary names. The build does not depend on earlier binaries, decompiled sources or caches from other tools.

## Runtimes

Each version runs in its own game folder, `.cache/run/<version>/`, apart from your normal game.

A launch starts the game with `Artemis.jar` as a Java agent, and on 1.8.9 Pylon as a second one. Do not add `-XstartOnFirstThread`, LWJGL 2 high-DPI flags or a `java.library.path` to the old natives: Pylon handles the macOS main thread and LWJGL 3 extracts its own natives. Restart the game after changing a mixin. Never expose the Java 8 debug port to an untrusted network.

### Loaders

All loaders of a version share its game folder, so worlds and settings carry over.

- **OptiFine** (1.8.9): download OptiFine 1.8.9 HD U M5 from [optifine.net](https://optifine.net/downloads) and save it unchanged as `.cache/OptiFine_1.8.9_HD_U_M5.jar`, or set `optifineJar`. It is never downloaded or packaged for you.
- **Fabric** (1.21.10): Gradle downloads Fabric Loader. Put mods for 1.21.10 in `.cache/run/1.21.10/mods/`, and Fabric API too if a mod needs it.

The versions of Fabric Loader and OptiFine's LaunchWrapper are in `agent/build.gradle.kts`, so `verifyMixins` checks the same ones.

### Java

1.8.9 launches and mixin checks run on Azul Zulu 8. Gradle uses an installed copy if it finds one and otherwise downloads one that matches your machine into its own `jdks` folder. Zulu has a native arm64 build for macOS, which loads worlds several times faster than x86_64 Java under Rosetta. arm64 on Windows and Linux has not been tried.

1.21.10 runs on the Gradle JVM and picks natives that match its architecture.

### Microsoft login

A launch without `Offline` in its name wraps the game with [DevLogin](https://github.com/covers1624/DevLogin), whose version and SHA-256 are pinned in `buildSrc`.

The first launch prints a code and opens `https://www.microsoft.com/link`. Sign in there with an account that owns Minecraft. Later launches reuse the login, and `-PclientProfile=<name>` keeps a second account. A failed login fails the task and never falls back to offline.

> [!WARNING]
> DevLogin stores tokens unencrypted in `~/.devlogin/accounts.json`. Never share that file. Delete it to forget every saved account.

DevLogin replaces the identity arguments inside the game's JVM, so the token never appears on a command line. It is only on the development classpath, not in `Artemis.jar`. The launch restricts its folder to you on macOS and Linux. Vanilla 1.8.9 logs its session token at startup, so `tokenSafeLogging` derives a Log4j configuration that drops that line. The Minecraft Launcher is unaffected.

## Repository

Track `agent/`, `buildSrc/`, `core/`, `versions/`, `gradle/` (with the wrapper JAR), `.github/`, `docs/`, `design/` and the root build files. `.gitignore` excludes caches, game files, worlds, logs and IDE state.

The GitHub workflow builds every module, runs `verifyMixins` and uploads `Artemis.jar`. It has no OptiFine JAR, so it skips that setup, and it does not open the game. No redistribution licence was identified for the original client-derived code, so do not add a permissive licence without establishing the rights.
