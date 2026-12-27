# Building and running

## Modules

| Project | Contents |
| --- | --- |
| `core` | Shared library for Java 8 with no Minecraft or LWJGL dependency. `verifyCoreDependencies` rejects game JARs and version projects on its classpath. |
| `versions:1.8.9` | 1.8.9 adapters, hooks, remapping and runtime. Produces `build/libs/Artemis.jar`. |
| `versions:1.21.10` | 1.21.10 adapters, hooks, offline patching and runtime. |

The root `build.gradle.kts` holds what every module shares: group, version, Java release, repositories, reproducible archives and formatting. Each version's `build.gradle.kts` covers its inputs, mapping and packaging, and its `gradle/client.gradle.kts` covers launching and installing. `gradle/client-login.gradle.kts` is applied by both.

## Tasks

| Task | Purpose |
| --- | --- |
| `build` | Compile everything, check formatting and package `Artemis.jar`. |
| `:launcher:run` | Open the [launcher](LAUNCHER.md). |
| `formatKotlin`, `checkKotlinFormat` | ktlint whitespace rules with tabs. `build` runs the check. |
| `:core:build` | Build core alone, with no game downloads. |
| `:versions:1.8.9:clientJar` | Package only `build/libs/Artemis.jar`. |
| `:versions:1.21.10:patchedClient` | Patch the 1.21.10 client. Fails if a hook no longer matches. |
| `:versions:<version>:prepareClientRuntime` | Download and verify the game's libraries, assets and natives. |
| `:versions:<version>:runClient` | Build and launch. Add `--debug-jvm` to wait for a debugger on port 5005. |
| `:versions:1.8.9:validateClientRuntime` | Check the Java 8 installation and its architecture. |
| `:versions:1.21.10:installClientProfile` | Install the launcher version. Needs `-PminecraftDir`. |
| `minecraftSources` | Decompile 1.8.9 into `.cache/minecraft/sources/` for local reading. Never compiled or packaged. |

Both versions name their input tasks `downloadMinecraft` and `prepareMinecraft`, and 1.8.9 adds `prepareMappings`. `build` runs them. The 1.21.10 download uses Python, so the full build needs it. `:versions:1.8.9:clientJar` does not.

Useful properties:

| Property | Effect |
| --- | --- |
| `clientJavaHome` | Java 8 home for 1.8.9. |
| `clientLogin`, `clientProfile` | [Microsoft login](#microsoft-login). |
| `clientUsername` | Offline user name (default `ArtemisDev`). |
| `clientHighDpi=false` | Turn off Retina rendering in 1.8.9's `runClient`. |
| `pythonExecutable` | Python used for 1.21.10 downloads and runtime preparation. |

## Inputs

Official client URLs and checksums are pinned in the build and in `gradle.properties`. 1.8.9 uses MCP stable 22: SpecialSource creates a named client to compile against, then remaps the shaded client JAR back for production. 1.21.10 uses Mojang's mappings the same way. The build does not depend on earlier binaries, decompiled sources or caches from other tools.

## Runtimes

1.8.9 runs in `.cache/client/` and 1.21.10 in `.cache/vanilla12110/dev-game`, apart from your normal game.

`runClient` starts 1.8.9 through LaunchWrapper 1.12 with `ArtemisTweaker` as its only tweaker and Pylon as a Java agent. Do not add `-XstartOnFirstThread`, LWJGL 2 high-DPI flags or a `java.library.path` to the old natives: Pylon handles the macOS main thread and LWJGL 3 extracts its own natives. Restart the game after changing an injector. Never expose the Java 8 debug port to an untrusted network.

### Java for 1.8.9

The lookup order is `clientJavaHome`, the `JAVA8_HOME` environment variable, then the `java8Home` property. Without any of them:

- macOS uses `.cache/jdk8-arm64/Contents/Home` when Gradle runs on an arm64 JVM and that Java exists, otherwise `.cache/jdk8-x64/Contents/Home`.
- Linux and Windows use `.cache/jdk8`.

Java is never installed automatically. x86_64 is accepted everywhere and arm64 on macOS only, because arm64 Java 8 on Windows and Linux has not been tried. Mojang publishes only Intel natives for 1.8.9, so `prepareClientRuntime` extracts those on either Mac, and `runClient` does not use them.

1.21.10 runs on the Gradle JVM and picks natives that match its architecture.

### Microsoft login

`-PclientLogin=microsoft` wraps `runClient` with [DevLogin](https://github.com/covers1624/DevLogin), whose version and SHA-256 are pinned in `gradle.properties`. The [launcher](LAUNCHER.md) uses the same copy. Any value other than `offline` or `microsoft` fails the build. The IntelliJ configurations sign in by default. Their **(Offline)** variants pass `offline`, which is also the command-line default.

The first launch prints a code and opens `https://www.microsoft.com/link`. Sign in there with an account that owns Minecraft. Later launches reuse the login, and `-PclientProfile=<name>` keeps a second account. A failed login fails the task and never falls back to offline.

> [!WARNING]
> DevLogin stores tokens unencrypted in `~/.devlogin/accounts.json`. Never share that file. Delete it to forget every saved account.

DevLogin replaces the identity arguments inside the game's JVM, so the token never appears on a command line. It is only on the development classpath, not in `Artemis.jar` or the patched client. The launch restricts its folder to you on macOS and Linux. Vanilla 1.8.9 logs its session token at startup, so `runClient` derives a Log4j configuration that drops that line. The Minecraft Launcher is unaffected.

## Repository

Track `core/`, `launcher/`, `versions/`, `gradle/` (with the wrapper JAR), `tools/`, `.run/`, `.github/`, `docs/`, `design/` and the root build files. `.gitignore` excludes caches, game files, worlds, logs and IDE state. Keep personal Java paths in `~/.gradle/gradle.properties`.

The GitHub workflow builds every module, runs `patchedClient` and uploads only the 1.8.9 `Artemis.jar`. It never uploads the patched 1.21.10 client and does not launch Minecraft. No redistribution licence was identified for the original client-derived code, so do not add a permissive licence without establishing the rights.
