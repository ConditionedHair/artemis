# Shared core and version runtimes

Artemis separates reusable behaviour from native game integration with Gradle modules:

```text
core/src/main/                  shared runtime, UI, events, settings, HUD/state policy
versions/1.8.9/src/main/        native adapters, hooks, mappings, startup and optimisations
```

The dependency direction is `versions:1.8.9 -> core`. Core has no Minecraft or LWJGL
compile dependency and cannot import a version implementation. ASM transformation infrastructure
and generic mapping resolution remain shared; concrete game hooks and mapping resources do not.
Only **Minecraft 1.8.9** is implemented. This extraction is not a claim that another version runs.

## Assembly

`GameVersion` contains version metadata and an adapter implementation name. Reading/parsing
metadata does not load or construct native classes. Only selecting `platform` constructs and
caches that version's adapter in the runtime's classloader. Unknown versions fail explicitly.

`ModRegistry.registerMods` lists mods in historical display order. Every mod has a companion
`ModDescriptor`, and its instance delegates metadata to that same descriptor. The registry checks
`supportedVersions` before construction and stores the resulting `Mod` instances directly. There is no
separate version-owned eligibility list to keep in sync. Unsupported mods are not constructed or registered.

The 1.8.9 `ArtemisTweaker` registers a LaunchWrapper adapter that feeds class bytes to the
shared `InjectionEngine`. The 1.8.9 injector list lives in `platform.minecraft189.injector`
and groups native patches by target class, independently of `GamePlatform` and mod enablement.
`Minecraft.run` HEAD initializes the client on the game thread. There is no Java agent or shared
class loader. Shared mod definitions, mod IDs and settings filenames are unchanged.

Native callbacks look up the relevant mod in the live registry and use its current enabled
state and settings when the game invokes the hook. If the mod is missing or disabled, preserve
vanilla behaviour unless the option deliberately specifies otherwise. For example, Nametags'
explicit F1 visibility options can override vanilla hiding while the mod is enabled. Unconditional
version fixes, such as the mouse-delay correction, do not consult mod state.

`GamePlatform`, player/inventory/items, window and drawing interfaces retain the existing seams.
Game observations and input adapters carry native state into shared feature policy. Native
objects that still cross a seam are opaque handles: shared code must not cast or inspect them.
Live state must be read on the game thread and not cached across world changes.
`MovementPolicy` is evaluated when native movement consumes input, not copied into booleans
at the end-of-tick event. This preserves same-tick key release and settings behaviour.

## Feature placement

- All 18 built-in mod definitions, metadata, settings and shared behaviour belong in core.
- Shared HUD layout, history/statistics, input timing and presentation also belong in core.
  This includes mouse click/drag event dispatch, nametag visibility, and Ender Chest snapshot
  correlation. Native input polling, entity classification and inventory reads supply observations.
- `core.ui.chrome` owns menu layout, button/slider painting, background art and menu font metrics.
  The version adapter supplies native button order, slider travel, warning space and version text,
  and still owns navigation, hit tests and texture drawing. `core.loading.StartupSplash` owns
  the startup splash lifecycle, layout, progress and asset decoding without LWJGL or the regular
  UI renderer. Version-local hooks supply milestones and version text, and the startup renderer
  presents the shared frames on the native render thread.
- Position/FPS, potion metadata/icons, latency transport, target measurement and input polling
  belong to the version implementation, not a version conditional inside the shared HUD.
- FOV calculation/smoothing belongs to the shared mod; the native hook supplies primitive sprint
  observations. Item Physics renders through `ModelTransform`; legacy first-person effects use
  `FirstPersonItemRenderer`. These interfaces carry no Minecraft handles or classes.
- Only the native rendering implementations and bytecode patches for these mods are version-local.
- The Optimizations mod definition and its settings/policy are shared. Its actual chat patches and
  native performance enhancements stay version-local.
- The permanent mouse-delay correction stays an unconditional 1.8.9 injector.
- Shared frame/draw-call measurement is instrumentation, not a version-specific optimisation.

Some version-local classes retain their historical package names for JVM linkage. Their Gradle source module, not their package spelling, establishes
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
5. Provide a version-specific loader integration and remap/package/runtime preparation pipeline.
   LaunchWrapper is specific to 1.8.9, whose `clientJar` task produces `build/libs/Artemis.jar`.
6. Review the mappings and injected calls, then verify the packaged client and native behaviour
   in that version before claiming support. Use [VALIDATION.md](VALIDATION.md) as a checklist.

This design follows Sorus's shared-interface/version-implementation pattern, inspected at
[`84c9dfee`](https://github.com/sorusclient/client/tree/84c9dfee897e016de511c6ac3abe11ee4a065f4c).
Sorus uses its root as core and singular `version/`; Artemis names the modules explicitly.
No Sorus source or Kiln launcher/build implementation is copied.

## Verification

`./gradlew clean build` builds both modules and packages the 1.8.9 client JAR. Use
`./gradlew :core:build` to build core independently without game downloads. Neither command
launches Minecraft. See [VALIDATION.md](VALIDATION.md) for manual verification and limitations.
