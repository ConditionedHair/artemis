# Shared core and version runtimes

Artemis separates reusable behaviour from native game integration with Gradle modules:

```text
core/src/main/                  shared runtime, UI, events, settings, HUD/state policy
core/src/test/                  game-free mod, policy and rendering-adapter contracts
versions/1.8.9/src/main/        native adapters, hooks, mappings, startup and optimisations
versions/1.8.9/src/test/        shared + native integration regression suite
versions/1.8.9/src/smoke/       packaged javaagent startup fixture
```

The dependency direction is `versions:1.8.9 -> core`. Core has no Minecraft or LWJGL
compile dependency and cannot import a version implementation. ASM transformation infrastructure
and generic mapping resolution remain shared; concrete game hooks and mapping resources do not.
Only **Minecraft 1.8.9** is implemented. This extraction is not a claim that another version runs.

## Assembly

`GameVersion` contains version metadata and an adapter implementation name. Reading/parsing
metadata does not load or construct native classes. Only selecting `platform` constructs and
caches that version's adapter in the runtime's classloader. Unknown versions fail explicitly.

`core.mod.BuiltInMods` owns the one shared catalogue in historical display order. Every mod
has a companion `ModDescriptor`, and its instance delegates metadata to that same descriptor.
`ModFactory` reads the descriptor's `supportedVersions` before construction. There is no separate
version-owned eligibility list to keep in sync. Unsupported mods are not constructed or registered.

After registration and settings restoration, client bootstrap asks the selected platform for
`modTransformers(mod)` for each registered mod, then applies the complete transformer set.
This installs native rendering integration without making shared constructors depend on game
patches or adapters. The shared registry does not select a native implementation. Existing class
names, mod IDs, settings filenames and the javaagent entry point remain stable.

`GamePlatform`, player/inventory/items, window and drawing interfaces retain the existing seams.
Game observations and input adapters carry native state into shared feature policy. Native
objects that still cross a seam are opaque handles: shared code must not cast or inspect them.
Live state must be read on the game thread and not cached across world changes.
`MovementPolicy` is evaluated when native movement consumes input, not copied into booleans
at the end-of-tick event. This preserves same-tick key release and settings behaviour.

## Feature placement

- All 18 built-in mod definitions, metadata, settings and shared behaviour belong in core.
- Shared HUD layout, history/statistics, input timing and presentation also belong in core.
- Position/FPS, potion metadata/icons, latency transport, target measurement and input polling
  belong to the version implementation, not a version conditional inside the shared HUD.
- FOV calculation/smoothing belongs to the shared mod; the native hook supplies primitive sprint
  observations. Item Physics renders through `ModelTransform`; legacy first-person effects use
  `FirstPersonItemRenderer`. These interfaces carry no Minecraft handles or classes.
- Only the native rendering implementations and bytecode patches for these mods are version-local.
- The Optimizations mod definition and its settings/policy are shared. Its actual chat patches and
  native performance enhancements stay version-local.
- The permanent mouse-delay correction stays an unconditional 1.8.9 transformer.
- Shared frame/draw-call measurement is instrumentation, not a version-specific optimisation.

Some version-local classes retain their historical package names for JVM linkage and external
source compatibility. Their Gradle source module, not their package spelling, establishes
ownership. Built-in compatibility declarations still advertise only the implemented version.

## Adding another version

1. Add a `versions/<version>` Gradle project and its compile-only game/libraries/mapping inputs.
2. Implement the shared platform interfaces and native event/render/input integration. Do not
   copy shared HUD policy or provide invented game values to make missing behaviour look supported.
3. Add explicit version metadata/adapter selection and native rendering integrations for the
   shared mods it supports. Extend each shared mod's `supportedVersions` only after that version's
   required adapter contracts are satisfied. Do not copy definitions or maintain a version-local
   mod catalogue.
4. Keep native optimisations, bytecode patterns, protocol constants and startup hooks in that
   version. Do not reuse 1.8.9 bytecode patches merely because a feature name matches.
5. Provide a version-specific remap/package/runtime preparation pipeline. The existing pipeline
   intentionally still produces the supported 1.8.9 `build/libs/Artemis.jar`.
6. Run adapter contracts, official-bytecode/idempotence/linkage tests, Java-version smoke tests
   and native graphical checks for that version before claiming support.

This design follows Sorus's shared-interface/version-implementation pattern, inspected at
[`84c9dfee`](https://github.com/sorusclient/client/tree/84c9dfee897e016de511c6ac3abe11ee4a065f4c).
Sorus uses its root as core and singular `version/`; Artemis names the modules explicitly.
No Sorus source or Kiln launcher/build implementation is copied.

## Verification

`./gradlew formatKotlin build` checks both modules and packages the 1.8.9 agent. The integration
suite lives with the version runtime and intentionally has Kotlin friend access to shared
internals, without expanding production visibility solely for tests. Core compiles and tests all
mod definitions independently with `./gradlew :core:build`, without game downloads. Its build
rejects game/client JARs and version projects on the compile classpath. Bytecode tests additionally
reject native references, and core policy tests use recording render adapters.

Use `./gradlew :core:test --tests '<Class>'` for shared tests or
`./gradlew :versions:1.8.9:test --tests '<Class>'` for native/packaged integration tests.
See [VALIDATION.md](VALIDATION.md) for observed results and native verification limitations.
