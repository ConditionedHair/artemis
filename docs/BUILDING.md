# Build inputs and GitHub setup

## Fresh checkout

Install JDK 17+ (JDK 21 is used in CI), then run:

```sh
./gradlew clean build
```

On Windows use `gradlew.bat`. No Minecraft launcher, local game JAR,
Python, or Java 8 installation is needed to build Artemis. Gradle
itself is installed by the checked-in wrapper. `:versions:1.8.9:clientJar`
produces `build/libs/Artemis.jar`. Development/named JARs are not installation artifacts.

## Modules

`core` is a Java-8-compatible shared library with no Minecraft or LWJGL dependency.
`./gradlew :core:build` compiles all mod definitions independently without downloading
game inputs. `verifyCoreDependencies` rejects game/client JARs and version projects on its
compile classpath.
`versions:1.8.9` depends on core and owns native rendering adapters, hooks, remapping,
LaunchWrapper startup and runtime preparation. Root `build` aggregates both modules and retains
`build/libs/Artemis.jar` as the installation artifact.
See [MULTIVERSION.md](MULTIVERSION.md).

## Minecraft 1.8.9 inputs

These tasks are owned by `versions/1.8.9/build.gradle.kts` (unqualified commands still resolve from the root):

| Task | Generated local input |
| --- | --- |
| `downloadMinecraft` | `.cache/minecraft/client-1.8.9.jar`, official obfuscated client |
| `prepareMappings` | `.cache/minecraft/obf-to-mcp.srg`, obfuscated to MCP stable 22 |
| `prepareMinecraft` | `.cache/minecraft/client-1.8.9-mcp.jar`, compile-only named client |
| `minecraftSources` | `.cache/minecraft/sources/`, optional Vineflower source tree for browsing |

`build` automatically runs the first three. Run `./gradlew minecraftSources`
only if you want readable game sources for local reference. They are not
original Mojang sources, may contain decompiler errors, and are not compiled or
packaged into Artemis. Attach the generated `sources/` directory to the named client library
in your IDE if desired.

The official client URL and SHA-1 are pinned in the build. MCP SRG and stable 22
archives come from Forge Maven, with SHA-256 values in `gradle.properties`.
SpecialSource creates the named compile input, then reverse-remaps the shaded
client JAR for production. Game classes/libraries are never bundled. The build does
not depend on historical binaries, decompiled Artemis references or agent caches.

`versions/1.8.9/gradle/client.gradle.kts` and `tools/prepare_client.py` supply the optional
standalone runtime. `./gradlew prepareClientRuntime` downloads verified game
libraries, assets, logging configuration and natives. It needs Python 3.10+,
but does not require Java 8. `runClient` launches vanilla 1.8.9 through LaunchWrapper 1.12
with `ArtemisTweaker` as its only tweaker. OptiFine is not supported.
See the [README](../README.md#intellij-standalone-rundebug) for launching.

### Choosing the client Java

`runClient` launches the game with the Java 8 that `clientJavaHome` names, looked up in this
order: the `clientJavaHome` Gradle property, the `JAVA8_HOME` environment variable, then the
`java8Home` Gradle property. Without any of them, macOS uses `.cache/jdk8-arm64/Contents/Home`
when the Gradle JVM is arm64 and that Java exists, otherwise `.cache/jdk8-x64/Contents/Home`.
A Gradle JVM running under Rosetta reports x86_64 and so keeps the x64 default. Linux and
Windows use `.cache/jdk8`. An explicit setting always wins. Give the Java *home*, not `bin/java`, either in
`~/.gradle/gradle.properties` or for one run:

```sh
./gradlew :versions:1.8.9:runClient -PclientJavaHome=/absolute/path/to/zulu8/Contents/Home
```

`validateClientRuntime` requires Java 8 and checks its `os.arch`. It accepts x86_64 (`amd64`)
on every OS, and arm64 (`aarch64`) on macOS. On Apple Silicon a native arm64 Java 8, such as
Azul Zulu 8, avoids Rosetta and loads worlds several times faster than an x86_64 Java under
translation. Pylon 0.3.3 bundles LWJGL 3, OpenGL, OpenAL and SDL 3 natives for macOS arm64
and x64, and LWJGL extracts the set matching the running JVM. Mojang publishes only Intel
natives for 1.8.9, so `prepareClientRuntime` extracts those for either macOS architecture. It
passes the client Java's architecture to `tools/prepare_client.py` (x86_64 when no Java 8 is
found), and `runClient` never puts that natives directory on `java.library.path`. Pylon also
ships Windows arm64 natives, but arm64 Java 8 on Windows and Linux stays rejected because it
has not been tried.

The 1.21.10 client runs on the Gradle JVM, so an arm64 JDK 21+ launches it natively on Apple
Silicon. `prepare_12110_runtime.py` picks Mojang's `natives-macos-arm64` libraries for an
`aarch64` JVM, and `natives-macos` plus `natives-macos-patch` (FreeType) for x86_64.

## What belongs on GitHub

Commit `core/`, `versions/`, `gradle/` (including the wrapper JAR), `tools/`, `.run/`,
`.github/`, `docs/`, `design/`, the Gradle build/settings/properties files,
`gradlew`, `gradlew.bat`, `.editorconfig`, `.gitignore` and `README.md`.

Do not commit `.cache/`, build output, IDE workspace state, analysis/reference
trees, generated graphs, game JARs, downloaded runtimes, worlds,
settings, credentials, or logs. `.gitignore` excludes these, with an exception
for `gradle/wrapper/gradle-wrapper.jar`. Keep personal Java paths in
user-level Gradle properties, not repository files.

The GitHub workflow builds from these checked-in sources, compiles the
experimental 1.21.10 module, and uploads only the 1.8.9 `Artemis.jar`. It never
builds or uploads the patched 1.21.10 client, does not launch Minecraft, and
does not establish native compatibility.
Review licensing before publishing publicly: no redistribution licence was
identified for the original client-derived code. Do not add a permissive
licence without establishing that you have the necessary rights.

After creating an empty GitHub repository and checking the files:

```sh
git init -b main
git add .
git diff --cached --stat
git status --short
# Inspect the staged files before continuing.
git commit -m "chore: initialise Artemis source build"
git remote add origin https://github.com/YOUR_USERNAME/artemis.git
git push -u origin main
```

GitHub authentication and the actual publication are separate from building.
