# Build inputs and GitHub setup

## Fresh checkout

Install JDK 17+ (JDK 21 is used in CI), then run:

```sh
./gradlew clean build
```

On Windows use `gradlew.bat`. No Minecraft launcher, local game JAR, OptiFine,
Python, or Java 8 installation is needed to build and test the agent. Gradle
itself is installed by the checked-in wrapper. The output to install is
`build/libs/Artemis.jar`. Development/named JARs are not installation artifacts.

## Modules

`core` is a Java-8-compatible shared library with no Minecraft or LWJGL dependency.
`./gradlew :core:build` compiles and tests all mod definitions independently without downloading
game inputs. `verifyCoreDependencies` rejects game/client JARs and version projects on its
compile classpath; bytecode tests reject native type references. Core's HTML test report is
`core/build/reports/tests/test/index.html`.
`versions:1.8.9` depends on core and owns native rendering adapters, hooks, remapping,
agent startup, runtime preparation and the integration/smoke suites. Root `build`
aggregates both modules and retains `build/libs/Artemis.jar` as the installation artifact.
The native/packaged tests' HTML report is `versions/1.8.9/build/reports/tests/test/index.html`.
For filtered tests, qualify the task with `:core:test` or `:versions:1.8.9:test` so the filter
does not also run against the other module's separate test suite.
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
agent for production. Game classes/libraries are never bundled. The build does
not depend on historical binaries, decompiled Artemis references or agent caches.

`versions/1.8.9/gradle/client.gradle.kts` and `tools/prepare_client.py` supply the optional
standalone runtime. `./gradlew prepareClientRuntime` downloads verified game
libraries, assets, logging configuration and natives. It needs Python 3.10+,
but does not require Java 8 or OptiFine. See the README for launching.

## OptiFine

OptiFine is needed to run the supported client, not to compile the agent.
Download **OptiFine 1.8.9** yourself from <https://optifine.net/downloads>
(select older versions), then either:

```sh
./gradlew importOptiFine -PoptifineJar="/absolute/path/to/OptiFine_1.8.9_HD_U_M5.jar"
```

or point `optifineJar` in your **user-level** `~/.gradle/gradle.properties` at
that file. Import validates the tweaker entry and copies the JAR into
`.cache/optifine/OptiFine-1.8.9.jar`. This check is not a signature or version
authentication check, so use a trusted 1.8.9 download. No task scrapes download
pages, bypasses ads, or redistributes OptiFine.

## What belongs on GitHub

Commit `core/`, `versions/`, `gradle/` (including the wrapper JAR), `tools/`, `.run/`,
`.github/`, `docs/`, `design/`, the Gradle build/settings/properties files,
`gradlew`, `gradlew.bat`, `.editorconfig`, `.gitignore` and `README.md`.

Do not commit `.cache/`, build output, IDE workspace state, analysis/reference
trees, generated graphs, game/OptiFine JARs, downloaded runtimes, worlds,
settings, credentials, or logs. `.gitignore` excludes these, with an exception
for `gradle/wrapper/gradle-wrapper.jar`. Keep personal Java/OptiFine paths in
user-level Gradle properties, not repository files.

The GitHub workflow builds from these checked-in sources and uploads only
`Artemis.jar`. It does not launch Minecraft or establish native compatibility.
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
