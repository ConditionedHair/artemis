# Architecture and developer guide

## Entry points

`agent.ArtemisAgent.premain` is the JVM entry point. Its static bridge discovers Minecraft's loader, sets the bootstrap thread's context loader and invokes `client.ArtemisClient.initialize` reflectively in that loader. The watcher is removed on success or failure. Bootstrap has no game dependencies, but does use the agent's bundled, relocated Kotlin runtime.

**`ArtemisClient.registerClientFeatures` is the client registration location.** It installs the renderer before constructing features, registers built-ins/trusted external mods, restores settings, loads images and registers listeners. `core.mod.BuiltInMods` is the shared declarative catalogue. Each mod's companion owns its `ModDescriptor`, including `supportedVersions`, and the mod delegates its metadata to that descriptor. `ModRegistry.registerBuiltIns` filters factories before construction. After settings restoration, bootstrap installs the platform's `modTransformers` only for registered mods, before applying transformers. Built-in constructors do not install native hooks.

`ArtemisClient` is a Kotlin object. Consumers read its `version`, `platform` and `mappings` properties, with runtime configuration setters restricted to the client. `event.EventManager` owns typed event registrations independently of client initialisation.

The permanent 1.8.9 mouse-delay correction is registered in `Minecraft189Platform.transformers` as `EntityLivingBaseTransformer`, independent of mod construction/settings. Its local-player-only `getLook` branch delegates to `Entity.getLook`, which uses camera yaw rather than tick-updated head yaw. Partial-tick interpolation and non-local entities remain vanilla. There is no MouseDelayFix mod entry.

## Modules and seams

Shared production source is under `core/src/main/kotlin/com/github/conditioner/artemis`; native source is under `versions/1.8.9/src/main/kotlin/com/github/conditioner/artemis`. The version project depends on core, never the reverse. Core compiles without Minecraft or LWJGL. Packages follow the directory structure, types and files use PascalCase and member names use lowerCamelCase. See [MULTIVERSION.md](MULTIVERSION.md) for assembly and adding versions.

| Module | Interface and ownership |
| --- | --- |
| `agent` | JVM startup, loader discovery and launcher argument validation |
| `client.ArtemisClient` | Initialisation and client registration |
| `event.EventManager` | Typed registration, subscription lifetime and synchronous exact-type dispatch |
| `mod.ModRegistry` | Ordered registry and trusted external JAR loading |
| `mod.ConfigurableMod` | Settings plus a read-only sequence of settings sections |
| `mod.HudMod` | Draggable/scalable HUD layout and independent default positions |
| `mod.settings.ModSettingsStore` | Settings validation, legacy serialization and safe replacement |
| `perf` | `FramePhases` phase means, `GuiDrawCalls` seam submissions and the optional CSV capture |
| `ui.screen.ScreenController` | Screen lifecycle, active-screen snapshots and input routing |
| `ui.screen.RetainedScreen` | Build-once menu lifecycle and platform input bridge |
| `ui.retained.Scene` | Layout, nested clips, hit-testing, focus and pointer capture |
| `ui.retained` | Retained elements, typed controls and Kotlin layout builders |
| `ui.screen.Screen` | Legacy per-frame HUD/external content and widget-state restoration |
| `ui.element.ElementGroup` | Drawable hierarchy, inherited geometry/colour and named descendants |
| `ui.control.InputControl<T>` | Typed widget values and input handling |
| `ui.render.GuiRenderer` | Typed shape, text, image, item and scissor operations |
| `platform.GamePlatform` | Version-selected game adapters, native screens and core transformers |
| `platform.GameWindow` | Requested fullscreen state and native borderless/window restoration |
| `platform.GamePlayer` / `PlayerInventory` | Current-player access and equipped non-empty armour stacks |
| `platform.GameItems` / `GameItemStack` | Named item creation, durability and opaque rendering handles |
| `instrumentation` | Hook registration, validation and ASM transformation |
| `mapping` | Explicit runtime namespace mapping |
| `reflection` | Reflected constructors, fields and methods |
| `resource.ImageResources` | Stream ownership, image decoding and queued GPU uploads |

The rendering seam has a production `Minecraft189Renderer` adapter and a recording adapter in tests. Elements do not dispatch magic class-name strings or cast drawing `Any` varargs. The player/inventory/item and window adapters keep native game types in `platform.minecraft189`. Game observations and input polling now cross shared `GameObservations` and `GameInput` interfaces. Native transports, hooks and rendering remain version-local. Opaque game items/textures cross the shared drawing seam as objects.

`perf.FramePhases` records how a frame splits between world render, the vanilla overlay and this client's GUI. Three marks feed it: `GuiIngameTransformer` at the head and every return of `GuiIngame.renderGameOverlay`, and `WorldRendererTransformer.callRenderGuiEvent` after `RenderGuiEvent` listeners. The marks are observational, unconditional and cost three `System.nanoTime` calls per frame. They are measurement only, so no mod setting can alter what is sampled.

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

`GameWindow.isFullscreen` means Minecraft's requested fullscreen state, not the native window state. The window adapter owns LWJGL operations; Borderless Window owns transition tracking and the saved windowed bounds. Armour preview selection, ordering, count identity and colours remain in `ArmorHud`; pure geometry lives in `ArmorLayout`. The renderer owns vanilla item decorations and resource-pack hotbar strips. See [ARMOR_HUD.md](ARMOR_HUD.md) for controls and the one-time settings reset. The old `ArmorInventoryAccess` object has been removed; external source callers must migrate to the typed adapters.

Coordinates, potions, latency, keybindings, reach, frame-rate and mouse-motion access objects delegate to selected observations/input adapters. Native status ping and attack hooks live in the version project. Potion icon atlas regions are supplied by the version rather than hard-coded by shared HUD code.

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

Legacy `Screen`, `DrawableElement`, `InputControl<T>` and `StatefulElement` remain available for existing HUD and external drawing code. Only that compatibility path rebuilds content and restores snapshots by name. New menu controls do not use magic child names, string action routing or per-frame state arrays.

## Add a configurable mod

Extend `ConfigurableMod` or `HudMod` and implement `ModDescriptor`. Supply a stable `id` for persisted settings, a `displayName` and `supportedVersions`. Keep built-in IDs stable when changing display text or source names.

Settings layout is composed from `SettingsSection` implementations:

```kotlin
val sections = listOf(
    SettingsHeading("Example"),
    SettingsGroup(
        4.0,
        BooleanSettingControl("Enabled", "enabled"),
        SliderSettingControl("Scale", "scale", 0.5, 2.0),
    ),
)
```

Defaults must include keys and types expected by controls. Built-in setting keys use lower camelCase, including acronym words (`smoothFps`, `cpsMode`, `sprintFov`) and style suffixes (`backgroundColor`, `backgroundAlpha`, `backgroundChroma`). Computed keys must use the same spelling, such as `style + "Color"`. Built-in declarations implement `createView(mod, width)` and bind typed callbacks directly to settings, including multi-key colour/alpha/chroma controls. Conditional views retain their child and update visibility. The old `settingKeys`/`values` array interface is isolated to external compatibility adapters. Legacy overrides of built-in declarations are detected when opening settings, rather than silently bypassed.

Register with `ModRegistry.register(InternalMod(ExampleMod()))`. Add factories to shared `BuiltInMods`, using the mod's companion descriptor rather than duplicating version metadata. Implement any required native rendering hook in each supported platform's `modTransformers` adapter. Use `registerClientFeatures` for other client-owned listeners/resources. `ModSettings.asMap` is read-only, while typed accessors and `set` operate on declared keys. Layout collections are structurally read-only, while controls retain their own UI state.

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

`register(this, this::onTick)` groups registrations by owner identity. `EventManager.unregister(this)` removes all of that owner's registrations across event types. Transformer removal unregisters its owned callbacks, but adding a transformer no longer discovers listeners: transformers register callbacks explicitly with themselves as owner. Each registration is independent, including repeated registrations of the same callback. Close the returned subscription to remove just that registration, or use an owner for grouped removal. Client-owned singleton listeners register once through `registerClientFeatures`.

Dispatch is synchronous on the calling thread, in registration order, and matches only the exact runtime event class. It does not propagate to superclass listeners or interpret cancellation fields. Immutable snapshots make registration/removal safe during dispatch, without holding the mutation lock while invoking callbacks. Changes affect the next call, including nested dispatch, not the current snapshot. Registry mutation is thread-safe, but callbacks are not serialised: callers remain responsible for game-thread access. Ordinary listener failures are printed and delivery continues, while `VirtualMachineError` and `ThreadDeath` escape.

This is a clean replacement, not an annotation compatibility adapter. External mods using `EventBus`, `@EventHook`, or `ArtemisClient.events` must migrate and rebuild. The explicit `register(Class<T>, owner, consumer)` overload is available when reified Kotlin registration is unsuitable.

## Settings and resources

`ModSettingsStore` merges defaults, repairs invalid known types/non-finite numbers/positions, preserves unknown keys and logs corrupt input without rewriting it. Saving serializes first, writes a temporary sibling and replaces the destination, preferring an atomic move. Filenames are lexically confined to the settings directory. Values are shallowly copied.

json-io uses explicit read/write options and streaming custom writers. An AWT colour adapter preserves packed ARGB and overrides headless colour coercion. Legacy typed-map/colour fixtures are covered. Packaged serializer registries are relocated with bytecode. No JDK module-opening flags are required.

`ImageResources` owns incoming streams, decoding, naming and queued uploads. Registration may occur off-thread, while uploads and GPU replacement belong to the game/render thread. Failed uploads retry without starving later entries. The 1.8.9 adapter releases superseded textures after successful replacement. Native correctness still needs in-game verification.

## Transformation and namespaces

Production uses readable MCP stable 22 names. The build reverse-remaps typed references into Minecraft 1.8.9 runtime names after shading. Minecraft is compile-only and never packaged.

Game hook annotations use readable MCP owners, member names and descriptors. `mapping.RuntimeMappings` resolves readable symbols against the build-generated obfuscated-to-MCP SRG, which is packaged into the agent rather than read from the development cache at runtime. For example, `RuntimeMappings.obfuscated["net/minecraft/client/Minecraft"]` resolves the production owner, while `RuntimeMappings.named` preserves readable names. Normal client hooks use `RuntimeMappings.configured(ArtemisClient.mappings)` to bridge through any explicitly configured class/member mappings, retaining obfuscated spellings for unmapped symbols in partial mappings. Use `descriptor`, `method` and `field` for symbolic references inside injected instructions, supplying the member's declaring readable owner because SRG does not contain inheritance information. `forClass` selects the namespace from a known runtime class name, but external OptiFine owners alone do not establish the namespace of their Minecraft references. Do not resolve actual game class literals inside transformation callbacks. Legacy obfuscated annotations and explicit custom `Mappings` remain supported. Reflection strings outside this migration may still use obfuscated names. Injected calls must match actual JVM descriptors, including static versus instance methods and exposed JVM fields. Tests apply patches to official game bytes and verify repeated transformation, data flow and JVM linking.

```kotlin
@Hook("net/minecraft/client/Minecraft")
class ClientHooks : ClassTransformer() {
    @Patch(name = "displayGuiScreen", desc = "(Lnet/minecraft/client/gui/GuiScreen;)V")
    fun patch(method: MethodNode) { /* existing ASM injection */ }
}
```

For external overrides, `@Patch(owner = "net/minecraft/client/gui/GuiButton", name = "mouseDragged", desc = "(Lnet/minecraft/client/Minecraft;II)V")` resolves the vanilla member independently of the external hook target. Mapping matchers accept both member spellings for partially remapped input without scattering aliases through transformer code. This is symbolic name resolution only, not a new injection framework or class-literal compiler rewrite.

Minecraft 1.8.9 core game transformers and bytecode helpers live in `platform.minecraft189.transform` in the version project. All mod definitions and settings are in core, including FOV, item physics, legacy animations and Optimizations. Their native patch/helper implementations remain in the version project. FOV math consumes primitive observations; Item Physics uses `ModelTransform` and legacy first-person animation uses `FirstPersonItemRenderer`. Recording adapters exercise these policies without a game or OpenGL. Native helpers keep game-object access and actual GL/reflection operations behind those interfaces. The shared Reach HUD no longer constructs a transformer; its attack hook belongs to version assembly. Early OptiFine/window/splash startup remains in the version project's `agent` and `loading` packages because it runs before normal client bootstrap. Shared transformation infrastructure and mapping resolution stay in core; generated mapping data is packaged by the selected version.

`Transformer` validates hooks once, parses only registered targets and returns original bytes if patch invocation fails. Mapping selection is an explicit constructor dependency in tests. ASM and the Kotlin runtime are relocated to avoid loader conflicts. `COMPUTE_MAXS` does not repair arbitrary control-flow frames.

## Conventions and verification

The Gradle Kotlin DSL build targets Java 8 and includes `formatKotlin`/`checkKotlinFormat` using ktlint's whitespace rules with real tabs and four-column tab stops. Kotlin compilation also restricts JDK API usage to Java 8. See [BUILDING.md](BUILDING.md) for build inputs and generated game sources.

Behaviour, temporary-file settings, typed rendering, isolated packaged classloaders, Java external mods, member linkage and transformations are checked by tests. Native `premain` smoke tests install the agent without launching Minecraft. See [VALIDATION.md](VALIDATION.md) for observed build evidence and remaining gaps.

