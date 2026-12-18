# Shared core and version runtimes

Artemis separates reusable behaviour from native game integration with Gradle modules:

```text
core/src/main/                  shared runtime, UI, events, settings, HUD/state policy
versions/1.8.9/src/main/        LaunchWrapper adapters, hooks and optimisations
versions/1.21.10/src/main/      vanilla adapters, hooks and local patch assembly
```

Both version modules depend on `core`. Core has no Minecraft or LWJGL compile dependency and
cannot import a version implementation. ASM transformation infrastructure and generic mapping
resolution remain shared. Concrete hooks and mapping resources do not. **1.21.10 is experimental**,
with the shared menu, the Frame Rate, Armor, Inventory, Coordinates, CPS, Keystrokes, Mouse
Strokes, Resource Pack, Potions, Latency and Reach HUDs, and the Toggle Sprint/Sneak, Chat
Optimizations and Nametags mods ported so far. Legacy Animations, FOV, Item Physics and Borderless
Window are deliberately not ported. Other mods declare only `1.8.9` and are not registered on 1.21.10.

## Assembly

`GameVersion` contains version metadata and an adapter implementation name. Reading/parsing
metadata does not load or construct native classes. Only selecting `platform` constructs and
caches that version's adapter in the runtime's classloader. Unknown versions fail explicitly.

`ModRegistry.registerMods` lists mods in historical display order. Every mod has a companion
`ModDescriptor`, and its instance delegates metadata to that same descriptor. The registry checks
`supportedVersions` before construction and stores the resulting `Mod` instances directly. There is no
separate version-owned eligibility list to keep in sync. Unsupported mods are not constructed or registered.

The 1.8.9 `ArtemisTweaker` registers a LaunchWrapper adapter that feeds class bytes to the
shared `InjectionEngine`. Each version's injector list lives in `platform.<version>.injector.Injectors.kt`
and groups native patches by target class, independently of `GamePlatform` and mod enablement.
`Minecraft.run` HEAD initializes the client on the game thread. There is no Java agent or shared
class loader in either version. Shared mod definitions, mod IDs and settings filenames are unchanged.

## Version module layout

Both version modules use the same layout. Keep a new file in the slot its counterpart uses.

| Path | Contents |
| --- | --- |
| `launch/` | How Artemis enters the game: `ArtemisTweaker` and `ArtemisClassTransformer` (1.8.9), `PatchClient` (1.21.10). |
| `platform/<version>/injector/Injectors.kt` | The ordered `injectors` list, `hookSymbols`, and the `callback`/`hasCallback` helpers. |
| `platform/<version>/injector/<Target>Injector.kt` | One `object` per hooked class: its `@Modify`/`@Inject` edits and the callbacks they insert. |
| `platform/<version>/Minecraft<version>*.kt` | Flat platform adapters (`Platform`, `Renderer`, `Input`, `Items`, `StatusPing`, ...). |
| `platform/<version>/nametag/`, `ui/` | Native nametag behaviour and the native client screen. |

Rules:

- `injector/` holds only injectors and `Injectors.kt`. Loader adapters go in `launch/`; feature logic goes in the platform adapters.
- An injector inserts calls only to its own `@JvmStatic` callbacks (or to core code). Callback signatures use `Any`
  and primitives so that reflecting on an injector never loads a game class; the body casts and delegates.
- 1.21.10's `PatchClient` derives the expected callbacks from each injector's public static non-`@Modify`
  methods and fails the build if a patched class does not call all of them.

For 1.21.10, Gradle downloads the verified vanilla client and Mojang mappings, compiles against a
named copy, and remaps Artemis back to the game's runtime names. `patchedClient` applies the
shared `InjectionEngine` offline to the original class bytes and copies the result into a separate
local JAR. The custom launcher version uses Mojang's normal main class. Do not distribute the
patched JAR. See [installation](../README.md#vanilla-12110-experimental).

The 1.21.10 hooks are:

- `Minecraft.run` HEAD (startup) and `Minecraft.tick` RETURN (Ender Chest observation, then `TickEvent`).
- `KeyboardHandler.keyPress` HEAD: every key press on the game window feeds `KeystrokesInput`.
  With a player and no screen or overlay, presses and repeats raise `KeyPressEvent` and releases
  raise `KeyReleaseEvent`, like 1.8.9's `dispatchKeypresses`. Open screens get keys from vanilla.
- `KeyboardInput.tick`, after `keyShift.isDown()` and `keySprint.isDown()`: the values that build
  this tick's `Input` record pass through the live `MovementPolicy` (Toggle Sprint/Sneak). As on
  1.8.9, the policy is read when movement consumes input, so a release earlier in the tick applies.
  Vanilla's own Sneak/Sprint "Toggle" option owns its key: while it is on, the mod adds nothing.
- `ChatComponent`, every method: implicit-shadow `GuiGraphics.drawString` calls (chat lines in the
  render lambda, and the queued-message indicator) become the explicit-shadow overload, with the
  flag from Chat Optimizations. Chat Background is not patched: vanilla's Accessibility > Text
  Background Opacity already controls it, so that setting is hidden on 1.21.10.
- Nametags: `LivingEntityRenderer.shouldShowName` (only the `Minecraft.renderNames()` operand and
  the camera-entity comparison change, as in 1.8.9's `canRenderName`); `EntityRenderer.extractRenderState`
  after `shouldShowName` (Hide All and F1 for every renderer, including armour stands and non-living
  entities that bypass the living check); `InventoryScreen.renderEntityInInventory`, which brackets
  `createRenderState` for Show in Inventory; `NameTagFeatureRenderer$Storage.add` HEAD, which takes
  every label while the mod is enabled by returning a null attachment to vanilla's own early exit;
  `Storage.clear` HEAD; and `NameTagFeatureRenderer.render` HEAD, which paints the taken labels.
  HEAD, because vanilla's frame at the final return declares all locals dead.
- `MouseHandler.onButton` HEAD (button presses) and `MouseHandler.turnPlayer` HEAD, which reads the
  accumulated cursor deltas vanilla is about to consume for Mouse Strokes' raw mode.
- `LivingEntity.jumpFromGround` HEAD (Keystrokes' jump tile; only the local player counts).
- `MultiPlayerGameMode.attack` HEAD (`PlayerAttackEvent` for Reach). Unlike 1.8.9's
  `Entity.hitByEntity`, this catches every local attack, including targets that override
  `skipAttackInteraction`.
- `GameRenderer.render` before the GUI flush (`RenderGuiEvent`) and `AbstractContainerScreen.removed`
  HEAD (final Ender Chest observation).
- Entity Culling ([OPTIMIZATIONS.md](OPTIMIZATIONS.md#12110)): `LevelRenderer.extractVisibleEntities` HEAD
  opens a snapshot and `extractVisibleBlockEntities` RETURN submits it; `EntityRenderer.shouldRender`
  records each candidate with its own `getBoundingBoxForCulling` box; `EntityRenderDispatcher.shouldRender`
  ANDs the gate into every return; `BlockEntityRenderDispatcher.tryExtractRenderState` HEAD records
  block entities and returns `null` when culled.
- Fast Translucent Sorting ([OPTIMIZATIONS.md](OPTIMIZATIONS.md#fast-translucent-sorting)): in
  `VertexSorting.lambda$byDistance$2`, the lambda behind every distance sorter, the
  `IntArrays.mergeSort` call becomes a callback that also receives vanilla's key array.

Each target's obfuscated names live in `12110-hooks.srg`. Raw field reads inside a patch (the
`turnPlayer` deltas) use runtime names directly, as `GameRendererInjector` does for its owners.
`patchedClient` fails if any expected callback is missing. The input adapter converts GLFW codes to
the LWJGL2 numbering shared code uses, so binding labels and click histories match 1.8.9. Effect icons
are atlas sprites on 1.21.10: the adapter returns a `sprite:` path from `effectIcon`, resolves it to a
sprite handle in `resourceLocation`, and its renderer draws that handle with `blitSprite`. No
`CloseGameEvent` is raised yet, so Keystrokes history resets on player change rather than shutdown.

Native callbacks look up the relevant mod in the live registry and use its current enabled
state and settings when the game invokes the hook. If the mod is missing or disabled, preserve
vanilla behaviour unless the option deliberately specifies otherwise. For example, Nametags'
explicit F1 visibility options can override vanilla hiding while the mod is enabled. Unconditional
version fixes, such as the mouse-delay, hit-delay and memory corrections, do not consult mod state.

`GamePlatform`, player/inventory/items, window and drawing interfaces retain the existing seams.
Game observations and input adapters carry native state into shared feature policy. Native
objects that still cross a seam are opaque handles: shared code must not cast or inspect them.
Live state must be read on the game thread and not cached across world changes.
`MovementPolicy` is evaluated when native movement consumes input, not copied into booleans
at the end-of-tick event. This preserves same-tick key release and settings behaviour.

## Feature placement

- All 18 built-in mod definitions, metadata, settings and shared behaviour belong in core.
- Shared HUD layout, history/statistics, input timing and presentation also belong in core.
  This includes nametag visibility and Ender Chest snapshot correlation. Native input polling,
  entity classification and inventory reads supply observations.
- Each version's native client screen delivers mouse press, release and drag straight to
  `ScreenController.inputScreen`, with the cursor position carried by the native event. On 1.21.10
  that is `ArtemisScreen`'s GLFW callbacks. On 1.8.9, `ClientGuiScreen.handleMouseInput` reads the
  LWJGL event queue. The former end-of-tick `Mouse.isButtonDown` poll added up to 50 ms of click
  latency and dropped a press and release that fell inside one tick, so it was removed.
- Vanilla 1.8.9 calls `currentScreen.handleInput()` only from `runTick` (20 Hz), so every screen,
  vanilla menus included, answered clicks and keys up to a tick late. `MinecraftInjector` also
  calls it once per frame in `runGameLoop`, after the tick loop and before
  `checkGLError("Pre render")`. That point is outside the frame's matrix push and framebuffer
  bind, so a button that starts a world load runs its loading screens exactly as it would from
  `runTick`. Failures use vanilla's `Updating screen events` crash report. The `runTick` call
  stays and finds an empty queue.
- `core.ui.chrome` owns the bundled font metrics for Artemis menus; the version adapter draws
  the font atlas. Artemis does not replace Minecraft's startup screens, menus or controls.
- Position/FPS, potion metadata/icons, latency transport, target measurement and input polling
  belong to the version implementation, not a version conditional inside the shared HUD.
- FOV calculation/smoothing belongs to the shared mod; the native hook supplies primitive sprint
  observations. Item Physics renders through `ModelTransform`; legacy first-person effects use
  `FirstPersonItemRenderer`. These interfaces carry no Minecraft handles or classes.
- Only the native rendering implementations and bytecode patches for these mods are version-local.
- The Optimizations mod definition and its settings/policy are shared. Its actual chat patches and
  native performance enhancements stay version-local. See [OPTIMIZATIONS.md](OPTIMIZATIONS.md).
- The permanent mouse-delay, hit-delay, world-load GC and pack-icon fixes stay unconditional 1.8.9
  injectors, outside the Optimizations mod.
- Shared frame/draw-call measurement is instrumentation, not a version-specific optimisation.

Some version-local classes retain their historical package names for JVM linkage. Their Gradle source module, not their package spelling, establishes
ownership. Built-in compatibility declarations advertise only the versions with native support for that feature.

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

`./gradlew build` builds all modules and packages the 1.8.9 client JAR. The local 1.21.10 game JAR
is only built by `:versions:1.21.10:patchedClient` or the profile installation task. Use
`./gradlew :core:build` to build core independently without game downloads. Neither command
launches Minecraft. See [VALIDATION.md](VALIDATION.md) for manual verification and limitations.
