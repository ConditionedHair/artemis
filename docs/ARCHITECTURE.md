# Architecture

Artemis has three game modules. `core` holds every mod, setting, event and menu, and compiles without Minecraft or LWJGL. `versions/1.8.9` and `versions/1.21.10` supply native adapters, hooks and startup, and depend on `core`, never the reverse. [MULTIVERSION.md](MULTIVERSION.md) covers the version side.

## Startup

1. The [Java agent](AGENT.md) runs before the game, unpacks the JARs its setup needs and prepares Mixin. On Fabric it hands them to Fabric instead.
2. `MinecraftMixin` calls `ArtemisClient.initialize` at `Minecraft.run` HEAD, on the game thread.
3. `ArtemisClient.registerClientFeatures` installs the renderer, registers mods, restores settings, loads images and registers listeners. Register other client-owned listeners and resources there too.

4. While the game loads, the version's splash adapter reports progress to a `SplashAnimation`, calls `complete` once loading ends, and keeps drawing the ending over the title screen until it finishes.

Which mixins are applied does not depend on `GamePlatform` or on which mods are enabled.

## Packages

| Package | Owns |
| --- | --- |
| `client` | `ArtemisClient` startup, and `ClientPreferences` (reduce motion, HUD editor snap and grid), saved as `Interface` |
| `event` | `EventManager` and event types |
| `mod` | `ModRegistry`, `ModDescriptor`, `ConfigurableMod`, `HudMod` |
| `mod.settings` | Typed settings and `ModSettingsStore` |
| `mod.impl.<purpose>` | One package per mod |
| `platform` | The interfaces and value types each version implements |
| `input` | Key codes, and `InputGeneration`, a counter of presses and releases, fed by `InputEvent` |
| `ui.component`, `ui.layout`, `ui.style`, `ui.theme`, `ui.callback` | The menu engine: components, layouts, styles, themes and events. See [UI.md](UI.md) |
| `ui.screen`, `ui.motion` | Screens, their lifecycle, and animation |
| `ui.settings` | Settings rows and sections built from components |
| `ui.splash` | The loading screen animation. See [UI.md](UI.md#splash) |
| `ui.hud` | HUD composition and visibility |
| `ui.render` | `GuiRenderer`, `Canvas`, `FontRenderer`, `ShapeMesh` and icons |
| `resource` | `ImageResources`: decoding and queued texture uploads |

## Platform seam

Features read the game through `ArtemisClient.platform`, never by checking the version or casting a native object.

| Member | Provides |
| --- | --- |
| `input: GameInput` | Mouse position and wheel, held keys, bindings, mouse motion and movement policy |
| `observations: GameObservations` | FPS, position, effects, connection, local player, target distance, status pings, the last world camera, world identity, F1 state and death |
| `camera: GameCamera` | The local player's rotation, null while viewing through another entity, and the perspective |
| `window: GameWindow` | Fullscreen state, borderless and window restoration |
| `player`, `enderChest: EnderChestSource`, `items` | Inventory views, the open Ender Chest window and item creation |
| `renderer`, `font` | Typed drawing |
| `clipboard` | The system clipboard |
| Screen, resource pack and texture members | Native screens, display size, packs and dynamic textures |

```kotlin
val platform = ArtemisClient.platform
val sneaking = platform.input.isDown(platform.input.bindingCode(Keybind.SNEAK))
val armor = platform.player?.inventory?.armor.orEmpty()
val preview = platform.items.createStack("minecraft:diamond_boots", damage = 30)
```

Rules:

- Every member is abstract, so a new version cannot compile until it answers each one. Do not return invented values for something a version lacks: leave that version out of the mod's `supportedVersions`.
- Types that cross the seam live in `platform` (`Keybind`, `CameraSample`, `PositionSample`, `PotionEntry`, `LatencyConnection`, `PingRequest`, `ResourcePackInfo`, `MouseMotionSample`), so a version never imports a mod package for its data.
- Read live views on the game thread and re-read them after a world change. `player` is null outside a world.
- `armor` omits empty slots, while `equippedArmor` keeps four, boots first. `items` lists the main inventory and armour once.
- `renderHandle` and textures are opaque. Pass them to the renderer and never cast them.
- `createStack` takes registry names and rejects unknown names, non-positive counts and negative damage.
- `isFullscreen` is the state Minecraft requested, not the native window state. On 1.8.9 Pylon makes fullscreen borderless itself, so `enterBorderless` does nothing there.
- `displayWidth` and `displayHeight` are pixels. Scaled sizes are `Double`.

Where both versions need the same rule, `core` decides and the version supplies the facts:

| `core` type | Decides | Each version supplies |
| --- | --- | --- |
| `platform.StatusPing` | The thread, timing and completion of a server ping. Every way it can end closes the connection once | A `StatusConnection`: connect, send, tick and close |
| `EnderChestTracker` | When to look, keep and forget Ender Chest contents | An `EnderChestSource`, and on 1.8.9 the targeted block |
| `NametagVisibility` | Which labels show, including your own and in the inventory | The entity's category and the current view |
| `VanillaOverrides` | What the remaining single-value hooks return while a mod is off, on or missing | The vanilla values |

- A mixin never names a mod. It calls an event, an adapter or one of these.
- `StatusPing` takes its connector as a function because it starts its thread while it is being constructed. A subclass would not be ready yet.
- `StatusPing` is not cancelled while it is still connecting. If it is closed then, the connection is closed as soon as it exists.

`GuiRenderer.drawTriangleStrip` draws one filled strip in a single colour. It falls back to `drawTriangle`, and both versions override it.

`ShapeMesh` turns rounded rectangles, discs and strips into triangles for both versions, with more corner steps at larger radii. Shapes that can be drawn together are:

- **1.8.9:** `Minecraft189Shapes` fills one vertex buffer. `Minecraft189RenderState.shared` saves GL state once for a batch of discs. Outside it, each call saves and draws on its own.
- **1.21.10:** `ShapeBatchRenderState` is one GUI element. Minecraft compares every new element with the earlier ones, so hundreds of small ones cost milliseconds. The renderer submits it before text, images, scissor and layer changes, and at the end of the frame.

## Native host screen

Artemis screens draw with the HUD, from `RenderGuiEvent`, so they need a world. While one takes input, `ScreenController` opens the version's `ArtemisScreen`, an empty Minecraft screen that frees the mouse and forwards input to `ScreenController.inputScreen`. It implements `ClientScreenBridge`, which keeps the HUD visible behind it.

## Add a mod

Extend `ConfigurableMod`, or `HudMod` for something drawn on the HUD, and delegate `ModDescriptor` to the companion:

```kotlin
class ExampleMod : ConfigurableMod(), ModDescriptor by Companion {
    enum class Style(override val label: String) : Labeled { DOT("Dot"), SNAKE("Snake") }

    val style = settings.choice("style", Style.DOT, "Style")
    val customFov = settings.booleanAsInt("customFov", false, "Custom FOV")
    val sprintFov = settings.double("sprintFov", 1.1, "Sprint FOV", 0.5..1.5) { customFov.value }

    init {
        settings.group("Colors")
    }

    val text = settings.colorStyle("text", Color.WHITE, "Text Color")

    companion object : ModDescriptor {
        override val id = "Example"
        override val displayName = "Example"
        override val supportedVersions = GameVersion.supported
        override val description = "Shows how a mod is declared."
        override val category = ModCategory.GAMEPLAY
    }
}
```

A `HudMod` gives its `width` and `height` and draws itself on a [`Canvas`](UI.md#canvas), where (0, 0) is its top left corner:

```kotlin
override fun Canvas.render() {
    drawBackground()
    val end = text("FPS: ", 4.0, 4.0, tag)
    text(fps.toString(), end, 4.0, value)
}
```

When the size depends on the content, extend `MeasuredHud` instead and return the size and the drawing together:

```kotlin
override fun measure(): HudLayout {
    val lines = lines()
    if (lines.isEmpty()) return HudLayout.EMPTY
    return HudLayout(lines.maxOf(HudElements::textWidth), HudElements.textHeight(lines.size)) {
        drawBackground()
        lines.forEachIndexed { index, line -> text(line, 4.0, 4.0 + index * (textHeight + 2.0), value) }
    }
}
```

`withLayout` holds one measured layout for a whole draw, so positioning, the background and the content share it. Anything that draws a HUD must call `draw` inside `withLayout`. Outside it, `width` and `height` measure again each time.

`HudOverlayScreen` calls it every frame and the settings preview calls it with `showPreview` set. `drawTagged` centres a value with a `HudTag` before or after it, and `HudTag.join` gives the same text for measuring.

Then add `register(ExampleMod, ::ExampleMod)` to `ModRegistry.registerMods`, in display order. A mod is only constructed on a version its descriptor lists. Constructors do not install hooks: native hooks go in each supported version's mixins, which look the mod up when the game calls them.

- **One declaration.** A setting with a title gets a row in the mod's settings, in declaration order. Without a title it is only stored. Declaring a key twice fails at construction.
- `double` and `int` take a range after the title. A trailing lambda hides the row while it returns false, and `versions` limits the row to some game versions.
- `settings.group("Heading")` starts a new group, with or without a heading. A group with no rows on the running version is left out with its heading. `hint` adds a line of text, `show` places an inherited setting such as `background`, and `add` takes a custom `SettingsContent`. `group` also accepts a custom `SettingsSection`.
- **Keys and IDs are permanent.** `id` names the settings file and each key is stored in it, so released ones must never change. Keys use lower camelCase.
- **Stored types are permanent.** `booleanAsInt` stores 0/1 and `choice` stores an index. `ModSettingsStore` resets a value whose stored type differs from its default, so a converted setting must keep its old representation.
- `colorStyle("text", …)` declares `textColor`, `textAlpha` and `textChroma`. `custom` covers other storable types, and `mapped` covers a value stored in another form, such as `rowOrder`. `key` stores a `KeyMapping` by name.
- `Settings.migrate` registers a rewrite that runs whenever loaded values are assigned.
- `ConfigurableMod` declares `enabled`. `HudMod` adds `position`, `scale`, `locked`, `background` and `backgroundRadius`.
- Reset in a mod's settings calls `resetOptions()`, which restores everything outside `keptOnReset`: `enabled`, and for a HUD its position, scale and lock. The HUD editor's Reset calls `resetLayout()`, which restores only position and scale.
- `util/Colors.kt` has `withAlpha`, `opaque`, `faded` and `rainbow`. Use them instead of rebuilding a `Color` from its channels.
- A control only some versions support takes `supportedVersions`.

## Events

```kotlin
val subscription = EventManager.register<TickEvent> { update() }
TickEvent().call()
subscription.close()
```

Dispatch runs on the calling thread, in registration order, and matches only the exact event class. Registering or closing during dispatch is safe and affects the next call. An ordinary listener failure is printed and delivery continues, while a `VirtualMachineError` escapes.

A hook that reports something raises an event. A hook that asks something calls one `core` function and uses its answer, so events need no way to cancel. Work that runs very often keeps direct calls.

| Event | Raised for | Listeners |
| --- | --- | --- |
| `InputEvent` | Every key and mouse button Minecraft handles, with the LWJGL 2 number settings use. Code 0 is a key without one | Keystrokes and CPS, `InputGeneration`, the 1.8.9 splash |
| `PlayerJumpEvent` | Any living entity's jump, except slimes, which override the method | Keystrokes |
| `PlayerAttackEvent` | An attack | Reach |
| `ContainerCloseEvent` | A container screen closing | `EnderChestTracker` |
| `KeyPressEvent`, `KeyReleaseEvent` | Keys only, for screens and shortcuts | `ScreenController`, `ArtemisClient`, Toggle Sprint/Sneak |

- Jumps, and on 1.8.9 attacks, also come from other entities. In single player some arrive on the server thread. Compare the entity with `observations.clientPlayer` by identity (`===`). On 1.8.9 the server's copy of the player has the same entity id, so `==` accepts it too.
- `KeyPressEvent` is separate from `InputEvent` because the versions raise it at different times. 1.8.9 raises it while a screen is open, and `ScreenController` relies on that. 1.21.10 does not, because `ArtemisScreen` forwards keys itself.

## Settings files and images

`ModSettingsStore` merges defaults, repairs invalid values, keeps unknown keys and logs corrupt files without rewriting them. Legacy spellings of a key are migrated to the declared one, which wins when both exist. Saving writes a temporary file and then replaces the old one. File names cannot leave the settings directory.

`SettingsFormat` reads and writes the files, which are JSON in the layout json-io used before it. `Integer`, `Color` and `ScreenPosition` are objects with an `@type`; other values are plain. Older files may use former package names, or `@id` and `@ref` for a shared color, so it still reads both. A setting with a new stored type needs a case in `SettingsFormat`.

`ImageResources.load(name)` decodes a packaged image and queues it. The upload happens on the next tick, and a failed upload is retried without blocking later ones. `uploadPending` uploads at once, for code that draws before the first tick.

## Hooks

Each version has one Java mixin per hooked class. [AGENT.md](AGENT.md#mixins) has the rules for writing one and the check that all of them apply.

- A mixin raises an event, or passes the game's values to an adapter or `VanillaOverrides`. The logic stays in Kotlin.
- Prefer one hook that many classes pass through over one hook for each class.
- A hook for a missing or disabled mod must leave vanilla's behaviour unchanged.

## Permanent 1.8.9 fixes

These mixins do not consult any mod:

| Mixin | Change |
| --- | --- |
| `EntityLivingBaseMixin` | For the local player only, `getLook` calls `Entity.getLook`, which uses the camera's yaw. |
| `MinecraftMixin`, `clickMouse` | The miss penalty stored in `leftClickCounter` becomes 0. The 10000-tick refocus guard stays. |
| `MinecraftMixin`, `getLimitFramerate` | Menus outside a world run at your frame limit, up to 60 FPS, instead of 30. |
| `MinecraftMixin`, `runGameLoop` | Screens handle input every frame instead of every tick. See [MULTIVERSION.md](MULTIVERSION.md#189-input). |
| `MinecraftMixin`, `loadWorld`, `launchIntegratedServer` | Removes `System.gc()`. Out-of-memory recovery and shutdown keep theirs. |
| `AbstractResourcePackMixin` | Pack icons larger than 64×64 are scaled down. |

MemoryFix's cape patch is not ported, because it targets an OptiFine class.
