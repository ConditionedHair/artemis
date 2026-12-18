# Architecture and developer guide

## Entry points

Minecraft 1.8.9 starts through `net.minecraft.launchwrapper.Launch`. `launch.ArtemisTweaker` is the only tweaker: Artemis targets vanilla 1.8.9 and does not support OptiFine. It registers `launch.ArtemisClassTransformer` in the game loader to apply the shared `InjectionEngine` before class definition. There is no Java agent or retransformation path.

**`ArtemisClient.registerClientFeatures` is the client registration location.** `MinecraftInjector.initializeClient` calls `ArtemisClient.initialize` at `Minecraft.run` HEAD on the game thread. Registration installs the renderer before constructing features, registers mods, restores settings, loads images and registers listeners. `ModRegistry.registerMods` checks each mod companion's `ModDescriptor` before construction and stores instances in display order. Injector registration is independent of `GamePlatform` and mod enablement. Mod constructors do not install native hooks.

`ArtemisClient` is a Kotlin object. Consumers read its `version`, `platform` and `mappings` properties, with runtime configuration setters restricted to the client. `event.EventManager` owns typed event registrations independently of client initialisation.

The permanent 1.8.9 mouse-delay correction is registered as `EntityLivingBaseInjector` in the 1.8.9 `injectors` list, independent of mod construction/settings. Its local-player-only `getLook` branch delegates to `Entity.getLook`, which uses camera yaw rather than tick-updated head yaw. Partial-tick interpolation and non-local entities remain vanilla. There is no MouseDelayFix mod entry.

The other permanent 1.8.9 fixes are injectors in the same list, and they do not depend on any mod, including Optimizations. `MinecraftInjector` replaces the `bipush 10` miss penalty stored into `leftClickCounter` in `clickMouse` with `0` (HitDelayFix), keeping the 10000-tick focus guard. It replaces the `bipush 30` that `getLimitFramerate` returns when no world is loaded and a screen is open with your frame limit capped at 60, as 1.21.10 does. Vanilla's 30 FPS menu cap applied even with Unlimited, made each menu frame last about 33 ms and was the main reason menu clicks felt slower than on 1.21.10. It also removes `System.gc()` from `loadWorld(WorldClient, String)` and `launchIntegratedServer`, while `run`, `freeMemory` and shutdown keep theirs (MemoryFix). `AbstractResourcePackInjector` passes each `getPackImage` result through a callback that scales icons larger than 64×64 down to 64×64 (MemoryFix). MemoryFix's `CapeUtils` patch is not ported, because it targets OptiFine's cape loader, which vanilla does not have.

## Modules and seams

Shared production source is under `core/src/main/kotlin/com/github/conditioner/artemis`; native source is under `versions/1.8.9/src/main/kotlin/com/github/conditioner/artemis`. The version project depends on core, never the reverse. Core compiles without Minecraft or LWJGL. Packages follow the directory structure, types and files use PascalCase and member names use lowerCamelCase. See [MULTIVERSION.md](MULTIVERSION.md) for assembly and adding versions.

| Module | Interface and ownership |
| --- | --- |
| `launch` (1.8.9) | LaunchWrapper entry point |
| `client.ArtemisClient` | Initialisation and client registration |
| `event.EventManager` | Typed registration, subscription lifetime and synchronous exact-type dispatch |
| `mod.ModRegistry` | Ordered registry of mod instances |
| `mod.ConfigurableMod` | `settings` plus a read-only sequence of settings sections |
| `mod.HudMod` | Draggable/scalable HUD layout and independent default positions |
| `mod.settings` | `Settings` (declarations, factories, live `SettingValues`), `Setting<T>`, `ChoiceSetting<T>`, `ColorStyle`, `Labeled` |
| `mod.settings.ModSettingsStore` | Settings validation, legacy serialization and safe replacement |
| `perf` | `FramePhases` phase means, `GuiDrawCalls` seam submissions and the optional CSV capture |
| `ui.screen.ScreenController` | Screen lifecycle, active-screen snapshots and input routing |
| `ui.screen.RetainedScreen` | Build-once menu lifecycle and platform input bridge |
| `ui.retained.Scene` | Layout, nested clips, hit-testing, focus and pointer capture |
| `ui.retained` | Retained elements, typed controls (`Toggle`, `Segmented`, `Swatches`, `Slider`), `Theme` tokens and Kotlin layout builders |
| `ui.motion` | `Animated` values, `MotionToken` durations and easings, stagger and the reduced-motion switch |
| `ui.render.FadedRenderer` | Opacity decorator `Scene` uses to fade retained subtrees |
| `ui.render.MoonshotMark` | Vector Moonshot logo and wordmark, with their intro animation |
| `client.ClientPreferences` | Client-wide interface settings (reduce motion, HUD editor snap/grid), persisted as `Interface` but not a registered mod |
| `ui.screen.Screen` | Legacy per-frame HUD content and widget-state restoration |
| `ui.element.ElementGroup` | Drawable hierarchy, inherited geometry/colour and named descendants |
| `ui.control.InputControl<T>` | Typed widget values and input handling |
| `ui.render.GuiRenderer` | Typed shape, triangle, text, image (with alpha), item and scissor operations, plus an optional `layerCache` |
| `ui.render.cache` | `LayerCache` seam, `HudCachePolicy` (live, refresh or reuse per `HudLayer`), `HudCaching.policy`, and the GL-free `TextMeshCacheIndex` bookkeeping |
| `input.InputGeneration` | Counter bumped on every key or mouse-button press and release, read by the HUD cache policy |
| `platform.GamePlatform` | Version-selected game adapters and native screens |
| `platform.GameWindow` | Requested fullscreen state and native borderless/window restoration |
| `platform.GamePlayer` / `PlayerInventory` | Current-player access and equipped non-empty armour stacks |
| `platform.GameItems` / `GameItemStack` | Named item creation, durability and opaque rendering handles |
| `injection` | Shared injector API and class-byte transformation |
| `mod.impl.optimizations.terrain` | `SectionVisibilitySearch` over plain arrays and its `SectionGraph` seam (frustum and per-section visibility bits) |
| `launch` (per version) | Game-loader adapter: LaunchWrapper tweaker and transformer (1.8.9), offline `PatchClient` (1.21.10) |
| `platform.<version>.injector` | One injector object per target class, and `Injectors.kt` with the ordered list and hook symbols |
| `mapping` | Explicit runtime namespace mapping |
| `reflection` | Reflected constructors, fields and methods |
| `resource.ImageResources` | Stream ownership, image decoding and queued GPU uploads |

`Minecraft189Renderer` implements the rendering seam for 1.8.9. Elements do not dispatch magic class-name strings or cast drawing `Any` varargs. The player/inventory/item and window adapters keep native game types in `platform.minecraft189`. Game observations and input polling now cross shared `GameObservations` and `GameInput` interfaces. Native transports, hooks and rendering remain version-local. Opaque game items/textures cross the shared drawing seam as objects.

`mod.impl.optimizations.terrain.SectionVisibilitySearch` is 1.8.9's per-frame chunk-section visibility search (`RenderGlobal.setupTerrain`) rewritten over integer grid slots, reused buffers and a `SectionGraph` the version supplies: a frustum predicate and 36 visibility bits per section. It returns vanilla's exact `renderInfos` order. `Minecraft189VisibilitySearch` is the adapter: `RenderGlobalInjector.visibilitySearch` offers it vanilla's seeded queue before both forward jumps into the queue loop, and it either drains the queue and fills `renderInfos` (vanilla's loop then runs zero times) or leaves both untouched so vanilla searches that frame. Details are in [OPTIMIZATIONS.md](OPTIMIZATIONS.md#fast-visibility-search-189).

The 1.8.9 region terrain renderer (regions of sections in shared buffers, multi-draw, a compact vertex format and face culling, behind one setting, default off) is designed in [RENDERER.md](RENDERER.md). Milestones 1 and 2 are built: `mod.impl.optimizations.terrain.render.RegionStore` allocates section meshes in region pages through the `PageBuffers` port, `RegionVertices` makes their positions region-relative on upload, and `DrawListBuilder` turns each layer's sections into ordered per-page `DrawRuns`. `Minecraft189RegionRenderer` (with `RenderGlobalTerrainInjector`, `RenderChunkInjector` and `ChunkRenderDispatcherInjector.uploadChunk`) uploads them and draws each run with one translate and one `glMultiDrawArrays`, in vanilla's order. That document also records vanilla's terrain draw and upload path, the seams a replacement cuts, and the OpenGL context Pylon gives on macOS.

HUD caching crosses one seam. `GuiRenderer.layerCache` is `null` unless the version can cache a layer offscreen; 1.8.9 returns `Minecraft189LayerCache` (framebuffers). Core decides when to redraw (`HudCaching.policy`, a pure `HudCachePolicy`) and what to draw: `ScreenController` renders `HudOverlayScreen` as a `CACHED` pass through `layerCache.draw` and a `LIVE` pass on top, split by `HudMod.drawsLive` (Mouse Strokes is live). The version owns how: framebuffer capture, premultiplied alpha through `GlStateManagerInjector`, compositing, and the vanilla overlay split in `GuiIngameInjector`. The text mesh cache has no shared seam beyond `TextMeshCacheIndex`: `FontRendererInjector` and `Minecraft189TextMeshCache` are version-local. Details and the GL-state rules are in [OPTIMIZATIONS.md](OPTIMIZATIONS.md#hud--text).

`perf.FramePhases` records how a frame splits between world render, the vanilla overlay and this client's GUI. Three marks feed it: `GuiIngameInjector` at the head and every return of `GuiIngame.renderGameOverlay`, and `EntityRendererInjector.callRenderGuiEvent` after `RenderGuiEvent` listeners. The marks are observational, unconditional and cost three `System.nanoTime` calls per frame. They are measurement only, so no mod setting can alter what is sampled.

`platform.minecraft189.ui.ClientGuiScreen` is the native screen that captures input for client screens. `ClientScreenBridge` identifies client-owned native screens without class-name substring checks. Opening that native screen belongs to `GamePlatform`, not shared UI code.

## Access game state

Use the selected adapters rather than branching on `ArtemisClient.version` inside features:

```kotlin
val platform = ArtemisClient.platform
val fullscreen = platform.window.isFullscreen
val armor = platform.player?.inventory?.armor.orEmpty()
val preview = platform.items.createStack("minecraft:diamond_boots", damage = 30)
```

Adapters model reusable game concepts, not individual mods. `Minecraft189Platform` supplies the current implementations. New versions implement the same interfaces and are selected through `GameVersion`; unsupported versions fail during startup rather than returning invented game values.

Read these live views on the game thread. Re-read `platform.player` after player/world changes; it is null outside a world. Inventory `armor` reads omit empty stacks and preserve boots-to-helmet order; `equippedArmor` retains four nullable slot identities. `mainHand` exposes the selected stack and `items` enumerates main plus armour inventory once, without duplicating the selected stack. `GameItemStack` exposes remaining/max durability and a finite, clamped fraction (1 for non-damageable items). Only pass `renderHandle` to the existing opaque rendering seam, never cast it in feature code. Item creation accepts registry names rather than version-specific numeric IDs and rejects unknown IDs, non-positive counts and negative damage.

`GameWindow.isFullscreen` means Minecraft's requested fullscreen state, not the native window state. The window adapter owns LWJGL operations; Borderless Window owns transition tracking and the saved windowed bounds. On 1.8.9, [Pylon](https://github.com/notdevcody/pylon) (LWJGL 3 + SDL 3 behind the LWJGL 2 API) replaces the game's LWJGL 2.9.3 and makes Minecraft's own fullscreen borderless through `-Dpylon.fullscreen=borderless`, so `enterBorderless` does nothing and `restoreWindow` only restores the saved bounds. Armour preview selection, ordering, count identity and colours remain in `ArmorHud`; pure geometry lives in `ArmorLayout`. The renderer owns vanilla item decorations and resource-pack hotbar strips. See [ARMOR_HUD.md](ARMOR_HUD.md) for controls and the one-time settings reset. The typed adapters replace the old `ArmorInventoryAccess` object.

Read viewport dimensions and native screen state directly from `ArtemisClient.platform`. Coordinates, potions, latency, reach and frame rate use `platform.observations`; mouse motion uses `PlatformInput.current`. `KeyBindingAccess` still owns binding labels and per-tick snapshots. Native status ping and attack hooks live in the version project, which also supplies potion icon atlas regions.

`platform.displayWidth` and `platform.displayHeight` are `Int` pixel counts, while scaled dimensions remain `Double`.

## Add a screen

```kotlin
import com.github.conditioner.artemis.ui.retained.*
import com.github.conditioner.artemis.ui.screen.RetainedScreen
import com.github.conditioner.artemis.ui.screen.ScreenController

class ExampleScreen : RetainedScreen() {
    override fun buildContent() {
        root.column {
            x = 20.0
            y = 20.0
            padding = 8.0
            background = Theme.surface
            text("Example")
            button("Close") { ScreenController.close(this@ExampleScreen) }
        }
    }
}

// On the game thread:
// ScreenController.show(ExampleScreen())
```

Build once and keep typed references to elements. Callbacks live beside controls, programmatic assignments do not fire user callbacks, and containers own parenting and layout. Coordinates are local, while world geometry composes ancestor transforms for drawing and hit-testing. Only the frontmost input-capturing screen receives input. See [UI.md](UI.md) for layout, composition, focus, clipping, typed settings and external migration examples.

Legacy `Screen`, `DrawableElement`, `InputControl<T>` and `StatefulElement` remain available for existing HUD drawing code. Only that compatibility path rebuilds content and restores snapshots by name. New menu controls do not use magic child names, string action routing or per-frame state arrays.

## Add a configurable mod

Extend `ConfigurableMod` or `HudMod` and delegate `ModDescriptor` to the companion (`ModDescriptor by Companion`). Supply a stable `id` for persisted settings, a `displayName` and `supportedVersions`. Optionally supply a one-line `description` and a `ModCategory` `category` for the module browser; without one, a `HudMod` is listed under HUD and any other mod under Gameplay. Keep IDs stable when changing display text or source names.

Declare each setting once, as a typed property, then build the layout from those properties:

```kotlin
class ExampleMod : ConfigurableMod(), ModDescriptor by Companion {
    enum class Style(override val label: String) : Labeled { DOT("Dot"), SNAKE("Snake") }

    val style = settings.choice("style", Style.DOT)               // ChoiceSetting<Style>, stored as 0/1
    val customFov = settings.booleanAsInt("customFov", false)     // Setting<Boolean>, stored as 0/1
    val sprintFov = settings.double("sprintFov", 1.1)             // Setting<Double>
    val text = settings.colorStyle("text", Color.WHITE)           // textColor, textAlpha, textChroma

    override val settingsSections = listOf(
        SettingsGroup(
            8.0,
            ChoiceSettingControl("Style", 20.0, style),
            BooleanSettingControl("Custom FOV", customFov),
            ConditionalSettingControl(SliderSettingControl("Sprint FOV", sprintFov, 0.5, 1.5)) {
                customFov.value
            },
            ColorSettingControl("Text Color", text),
        ),
    )

    val usesCustomFov get() = customFov.value && enabled.value
}
```

`ConfigurableMod` declares `enabled`. `HudMod` declares `position`, `scale`, `background` (a `ColorStyle`) and `backgroundRadius`, and accepts a default position. Every setting is declared through the mod's `settings` (a `mod.settings.Settings`). Its factories are `boolean`, `booleanAsInt`, `int`, `double`, `string`, `color`, `colorStyle`, `choice` (an enum implementing `Labeled`, an enum with per-mod labels, an option list, or numbered labels), `custom` for other types the settings file can hold (such as `ScreenPosition`) and `mapped` for a value persisted in another form, such as `rowOrder` stored as comma-separated text. Declare settings before `settingsSections`, which refers to them. Declaring a key twice fails at construction. `Settings.migrate` registers a rewrite that runs whenever loaded values are assigned; `ArmorHud` uses it to reset files from before its `armorSchema` 1.

The key passed to a factory is only the setting's name in the settings file, so released keys must never change. Each factory fixes the persisted representation: settings files written before typed settings store many toggles as 0/1 (`booleanAsInt`) and choices as indices, and `ModSettingsStore` resets values whose stored type differs from the declared default, so a converted setting must keep its old representation. Built-in setting keys use lower camelCase, including acronym words (`smoothFps`, `cpsMode`, `sprintFov`) and style suffixes (`backgroundColor`, `backgroundAlpha`, `backgroundChroma`).

Built-in declarations implement `createView(mod, width)` and bind typed callbacks directly to `Setting` objects. Conditional views take a predicate, retain their child and update visibility. The old `settingKeys`/`values` array interface, and the `SettingControl` constructor that takes string keys, are isolated to legacy compatibility adapters. Legacy overrides of built-in declarations are detected when opening settings, rather than silently bypassed.

To register a mod, add `register(ExampleMod, ::ExampleMod)` to `ModRegistry.registerMods` in display order. Add native hooks to the appropriate target-class injector in each supported version and read the live registry and mod settings in callbacks. Use `registerClientFeatures` for other client-owned listeners/resources. Mod code reads and writes typed `Setting` properties. `settings.values` (a `SettingValues`) is only the raw persisted map behind them, for persistence and legacy declarations: `asMap` is read-only, and `get`/`set` operate on declared keys. `ModRegistry.restoreSettings` assigns `ModSettingsStore.load(mod)` to it, and screens call `ModSettingsStore.save(mod)`. Layout collections are structurally read-only, while controls retain their own UI state.

## Events

Register typed lambdas or method references, then dispatch through `Event.call()`:

```kotlin
import com.github.conditioner.artemis.event.EventManager
import com.github.conditioner.artemis.event.call
import com.github.conditioner.artemis.event.game.TickEvent

val subscription = EventManager.register<TickEvent> { event -> update() }
TickEvent().call()
subscription.close()
```

`register(this, this::onTick)` groups registrations by owner identity. `EventManager.unregister(this)` removes all of that owner's registrations across event types. Each registration is independent, including repeated registrations of the same callback. Close the returned subscription to remove just that registration, or use an owner for grouped removal. Client-owned singleton listeners register once through `registerClientFeatures`.

Dispatch is synchronous on the calling thread, in registration order, and matches only the exact runtime event class. It does not propagate to superclass listeners or interpret cancellation fields. Immutable snapshots make registration/removal safe during dispatch, without holding the mutation lock while invoking callbacks. Changes affect the next call, including nested dispatch, not the current snapshot. Registry mutation is thread-safe, but callbacks are not serialised: callers remain responsible for game-thread access. Ordinary listener failures are printed and delivery continues, while `VirtualMachineError` and `ThreadDeath` escape.

The explicit `register(Class<T>, owner, consumer)` overload is available when reified Kotlin registration is unsuitable.

## Settings and resources

`ModSettingsStore` merges defaults, repairs invalid known types/non-finite numbers/positions, preserves unknown keys and logs corrupt input without rewriting it. Saving serializes first, writes a temporary sibling and replaces the destination, preferring an atomic move. Filenames are lexically confined to the settings directory. Values are shallowly copied.

json-io uses explicit read/write options and streaming custom writers. An AWT colour adapter preserves packed ARGB and overrides headless colour coercion. Packaged serializer registries are relocated with bytecode. No JDK module-opening flags are required.

`ImageResources` owns incoming streams, decoding, naming and queued uploads. Registration may occur off-thread, while uploads and GPU replacement belong to the game/render thread. Failed uploads retry without starving later entries. The 1.8.9 adapter releases superseded textures after successful replacement. Native correctness still needs in-game verification.

## Transformation and namespaces

Source uses readable MCP stable 22 names. `clientJar` reverse-remaps typed references after shading and packages the generated mapping data in `build/libs/Artemis.jar`. Minecraft is compile-only and never packaged.

The shared `injection.InjectionEngine` implements the Sorus-style API: `@Hook` declares the target class, `@Inject` with `@At` calls a no-argument `Unit` callback at a selected site, and `@Modify` edits a `MethodNode` directly. `MinecraftInjector.initializeClient` is a concrete example of `@Inject(name = "run", at = At("HEAD"))`. `@Modify(owner = …)` can resolve a member against its vanilla declaring class when the hook targets an external override.

Use readable owners, member names and JVM descriptors in game hook annotations. `RuntimeMappings` resolves them to obfuscated production names by default. The optional JVM property `-Dartemis.mappings=name` loads `Artemis/mappings/name.txt` relative to the working directory, using readable names for omitted classes and obfuscated member names when an explicitly mapped class omits a member. Use `descriptor`, `method` and `field` for symbolic references inside injected instructions and supply the member's declaring owner. Do not load game classes during transformation.

`ArtemisClassTransformer` applies the `injectors` list from `platform.minecraft189.injector.Injectors.kt`. Add new target-class injectors to that version list, not `GamePlatform`. The callbacks an injector inserts are `@JvmStatic` members of that injector with `Any`/primitive signatures, because `InjectionEngine` reflects on injector methods during transformation. Typed behaviour lives in the platform adapter the callback delegates to. Callbacks consult the live registry and preserve vanilla behaviour for missing or disabled mods. Unconditional version fixes do not consult mod state.

`InjectionEngine` parses only registered targets and reports injector failures with target context. Check JVM descriptors, stack effects and frame validity when editing ASM. `COMPUTE_MAXS` does not repair arbitrary control-flow frames.

## Conventions and verification

The Gradle Kotlin DSL build targets Java 8 and includes `formatKotlin`/`checkKotlinFormat` using ktlint's whitespace rules with real tabs and four-column tab stops. Kotlin compilation also restricts JDK API usage to Java 8. See [BUILDING.md](BUILDING.md) for build inputs and generated game sources.

See [VALIDATION.md](VALIDATION.md) for manual checks of native hooks, live settings and vanilla fallback.

