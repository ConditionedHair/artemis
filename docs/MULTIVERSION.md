# Version modules

```text
core/               mods, settings, UI, events, the injection engine and the platform interfaces
versions/1.8.9/     LaunchWrapper startup, adapters, hooks and native optimisations
versions/1.21.10/   offline patching, adapters and hooks (experimental)
```

`GameVersion` names each version's adapter class. The adapter is constructed only when `platform` is first read, so it is public with a no-argument constructor. Unknown versions fail at startup.

## Shared layout

Both modules use the same layout and names. Put a new file where its counterpart is.

| Path | Contents |
| --- | --- |
| `build.gradle.kts` | Inputs, mapping and packaging |
| `gradle/client.gradle.kts` | `prepareClientRuntime`, `runClient` and other launch tasks |
| `launch/` | How Artemis enters the game |
| `platform/<version>/Minecraft<version>*.kt` | Adapters |
| `platform/<version>/injector/Injectors.kt` | The ordered `injectors` list and `hookSymbols` |
| `platform/<version>/injector/<Target>Injector.kt` | One object per hooked class |
| `platform/<version>/nametag/`, `ui/` | Native nametags and `ArtemisScreen`, the native screen that hosts client screens |

Adapters both versions have: `Platform`, `Input`, `GameObservations`, `Window`, `Renderer`, `FontRenderer`, `Items`, `Effects`, `ResourcePacks`, `StatusConnection`, `EnderChest`, `EntityCulling`, `TranslucentSorting`, `Nametags`, `Splash`, `Controls`, `Lists` and `Deletion`.

- Adapters are `internal`, and an `object` unless they wrap a game object or hold per-instance state. Only the platform class is public.
- `injector/` holds only injectors. Loader code goes in `launch/`, and feature logic goes in adapters.
- `MinecraftInjector` calls `start`, `tick` and `close` in both versions.
- See [ARCHITECTURE.md](ARCHITECTURE.md#hooks) for how to write an injector.

## What belongs where

- **Core:** mod definitions, metadata, settings, HUD layout, statistics, input timing and any policy that can be written without a game class. This includes nametag visibility, Ender Chest tracking, server pings, culling decisions and what `VanillaOverrides` returns.
- **Version:** reading game state, drawing, bytecode patches, protocol classes and native optimisations.
- `supportedVersions` lives in each mod's own descriptor. There is no version-owned catalogue.
- `MovementPolicy` is evaluated when the game consumes movement, not at the end of the tick, so a key released earlier in the tick still counts.

## 1.8.9 input

- `ArtemisScreen.handleMouseInput` reads presses, releases and drags from the LWJGL event queue with the event's own cursor position.
- Vanilla calls `currentScreen.handleInput()` only from `runTick`, 20 times a second. `MinecraftInjector` also calls it once per frame in `runGameLoop`, before `checkGLError("Pre render")`. That point is outside the frame's matrix push and framebuffer bind, so a button that starts a world load behaves as it would from `runTick`. Failures use vanilla's `Updating screen events` crash report.
- `Mouse.next` and `Keyboard.next` in `runTick` and `GuiScreen.handleInput` go through `MinecraftInjector`, so `InputEvent` is raised for every key and button without consuming any.

## 1.8.9 splash

1.8.9 loads on the render thread, so nothing is drawn unless loading itself draws. `Minecraft189Splash` turns load calls into progress and draws a frame at most every 16 ms.

| Target | Purpose |
| --- | --- |
| `Minecraft.drawSplashScreen` | Its body is replaced with the first splash frame. VSync is off until vanilla applies the user's setting at the end of `startGame` |
| `SoundHandler.loadSoundResource`, `ModelBakery` (`getModelBlockDefinition`, `loadModel`, `makeItemModel`, `bakeModel`), `TextureMap.loadTextureAtlas`, two constructors in `startGame` | One `LoadingStage` step each |
| `Minecraft.startGame` RETURN | `complete()` |
| `Minecraft.runGameLoop`, before `updateDisplay` | The ending, drawn over the title screen |

- `LoadingStage` holds each stage's share of a vanilla start and its expected call count. More calls than expected, as with a large resource pack, hold the moon at the end of that stage.
- The engine skips a missing `INVOKE` site silently on 1.8.9. After changing a hook, check that every stage is still counted.
- Loading frames call `Minecraft.updateDisplay()`, not `Display.update()`. LWJGL reports a resize only once, so a bare update would lose it.
- `complete()` uploads queued images first. The menu font would otherwise be missing from the first frame of the wordmark, because uploads normally wait for a tick.
- A key or mouse press during the ending dismisses it, through `InputEvent`, and still reaches the screen underneath.
- Reloading resources later shows vanilla's behaviour, with no splash.

On both versions a splash failure is logged once with `[Artemis]`, turns the splash off for the session and never stops loading. 1.8.9 then keeps the last frame drawn, and 1.21.10 shows a plain dark screen, until the title appears.

## 1.8.9 controls

`Minecraft189Controls` describes Minecraft's widgets to [`ControlPainter`](UI.md#controls). Each hook returns or skips only when the style drew, so vanilla draws otherwise.

| Target | Purpose |
| --- | --- |
| `GuiButton.drawButton` | Draws the button. The patch sits after vanilla's hover update and still calls `mouseDragged` |
| `GuiOptionSlider`, `GuiSlider`, `GuiScreenOptionsSounds$Button`: `mouseDragged` | Skips the knob |
| `GuiButtonLanguage`, `GuiLockIconButton`: `drawButton` | Icons |
| `GuiKeyBindingList$KeyEntry.drawEntry` | Keycaps, with the conflict passed in |
| `GuiControls.drawScreen` | The conflict tooltip, drawn over the finished list |
| `GuiTextField.drawTextBox` | The well only |
| `GuiIngameMenu.initGui`, `actionPerformed` | The Artemis modules button |
| `GuiSlot`, `GuiListExtended`, `ServerListEntryNormal`, `ResourcePackListEntry` | [Lists](UI.md#lists): scrollbar, selection, play button, arrows, ping bars and row text |
| `GuiMultiplayer.handleMouseInput` HEAD | A click on the play button, taken before the list sees it |
| `Minecraft.displayGuiScreen` HEAD | Swaps in a [replaced screen](ARCHITECTURE.md#replaced-screens) |
| `GuiMultiplayer.actionPerformed` HEAD | Starts [hold to delete](UI.md#hold-to-delete) |
| `GuiScreenBook$NextPageButton.drawButton` | Page arrows |
| `GuiScreen.drawHoveringText` | The tooltip panel, outside container screens |

A world is deleted by `func_146621_a`, its folder. `func_146614_d` is the display name, which two worlds can share.

`mouseDragged` must run on every draw. 1.8.9 has no drag event, so a slider reads the mouse and changes its value there.

## 1.21.10 hooks

Gradle compiles against a named copy of the client and remaps Artemis to runtime names. `patchedClient` applies the injectors to the original class bytes and writes a separate JAR. It fails if a patched class does not call every public static callback of its injector. Targets' obfuscated names are in `12110-hooks.srg`.

| Target | Purpose |
| --- | --- |
| `Minecraft.run` HEAD, `tick` RETURN, `destroy` HEAD | Startup, `TickEvent`, and `CloseGameEvent` before the world disconnects |
| `Minecraft.setScreen` HEAD | Swaps in a [replaced screen](ARCHITECTURE.md#replaced-screens) |
| `KeyboardHandler.keyPress` HEAD | `InputEvent`. `KeyPressEvent` and `KeyReleaseEvent` are raised only with a player and no screen or overlay. Drops repeats of a key that started a hold |
| `KeyboardInput.tick` | Toggle Sprint/Sneak. It adds nothing while vanilla's own Toggle option is on |
| `MouseHandler.onButton`, `turnPlayer` HEAD | `InputEvent` for buttons, and raw mouse motion |
| `LivingEntity.jumpFromGround` HEAD | `PlayerJumpEvent` |
| `MultiPlayerGameMode.attack` HEAD | `PlayerAttackEvent`. Unlike 1.8.9's `Entity.hitByEntity`, it sees every local attack |
| `GameRenderer.render`, before the GUI flush | HUD drawing, then the splash while a `LoadingOverlay` is open. Also passes the `GuiRenderState` that `ShapeBatchRenderState` needs |
| `LoadingOverlay.render` | Reports the reload's progress, makes the background Ink and hides the Mojang logo |
| `LoadingOverlay.drawProgressBar` | Emptied |
| `LoadingOverlay.tick`, before `Util.getMillis` | `complete()`, reached once the reload is done |
| `AbstractContainerScreen.removed` HEAD | `ContainerCloseEvent`, for the last Ender Chest observation |
| `ChatComponent`, every method | Chat text shadow. The background stays with vanilla's Text Background Opacity |
| `LivingEntityRenderer.shouldShowName`, `EntityRenderer.extractRenderState`, `InventoryScreen.renderEntityInInventory`, `NameTagFeatureRenderer` and its `Storage` | [Nametags](NAMETAGS.md) |
| `LevelRenderer`, `EntityRenderer`, `EntityRenderDispatcher`, `BlockEntityRenderDispatcher` | [Entity culling](OPTIMIZATIONS.md#entity-culling) |
| `VertexSorting.lambda$byDistance$2` | [Translucent sorting](OPTIMIZATIONS.md#fast-translucent-sorting) |
| `AbstractClientPlayer.getSkin`, `CapeLayer.submit` | [Capes](CAPES.md) |
| `AbstractWidget.render`, around its `renderWidget` call | Draws lock, page, tab, language and accessibility buttons, and records which widget is being drawn |
| `GuiGraphics.blitSprite(RenderPipeline, ResourceLocation, IIIII)` HEAD | Replaces the sprites in `core`'s `MenuSprite`: checkboxes, text fields, scrollbars, pack and server arrows, ping bars and the tooltip panel |
| `AbstractButton`, `AbstractSliderButton`: `renderWidget` HEAD | [Controls](UI.md#controls). The adapter also requests the mouse cursor, because returning early skips vanilla's request |
| `KeyBindsList$KeyEntry.renderContent` | Keycaps, and no red conflict bar |
| `PauseScreen.createPauseMenu` RETURN | The Artemis modules button, left out when it does not fit |
| `AbstractSelectionList`: `renderSelection`, `renderItem` | [Lists](UI.md#lists): selection and play button |
| `OnlineServerEntry.renderContent` | Text kept clear of the play button |
| `OnlineServerEntry`, `NetworkServerEntry`: `mouseClicked` HEAD | A click on the play button becomes a double click |
| `TabNavigationBar.render` | The dark bar behind tabs and the line below |
| `CommandSuggestions.renderUsage`, `CommandSuggestions$SuggestionsList.render` | Command completion |
| `Button.onPress` HEAD | Starts [hold to delete](UI.md#hold-to-delete) |

`NameTagFeatureRenderer.render` is patched at HEAD because vanilla's frame at the final return declares every local dead.

`Minecraft12110Widgets` holds what the widget and sprite hooks share:

- Widgets nest, so the ones being drawn are a stack: a list is current again after each of its rows' buttons. The stack is cleared each frame in case a draw threw.
- Multi-line fields use the same sprite as `EditBox`, so a field's well also depends on the current widget. Multi-line fields stay vanilla.
- An item with its own tooltip frame uses other sprite names and keeps both. The frame of a normal tooltip is left out only if Artemis drew the panel.
- `AbstractButton` and `AbstractSliderButton` need their own hooks, because some subclasses do more after `super.renderWidget`. `OptionInstanceSliderButton` applies render distance, simulation distance and biome blend there, 600 ms after the last change, and `TextAndIcon` draws its icon.

`Minecraft12110Splash` starts a new animation for each `LoadingOverlay`, so F3+T and pack changes show it too. Vanilla keeps its own overlay timing.

`Minecraft12110Controls` draws inside a widget's own render call, so the platform's `render(graphics)` reads the `GuiRenderState` and the current scissor from `GuiGraphics` by reflection. Without that scissor, corners would spill out of scrolled lists. A focus ring shows only after keyboard input, because Minecraft keeps focus on a clicked button.

Some names mislead here. `MouseHandler.isLeftPressed` changes only while no screen is open, and `Screen.isDragging` stays set on a screen that a click left, so a pressed control reads `Minecraft12110Input.isLeftHeld`, which every button event updates. `GameNarrator.isActive` says that a narrator library exists, not that it is on, so `Minecraft12110Platform.narrating` reads the option.

The input adapter converts GLFW codes to the LWJGL 2 numbers that shared code and settings use. Effect icons are atlas sprites: `effectIcon` returns a `sprite:` path, which `resourceLocation` turns into a handle the renderer draws with `blitSprite`.

## Replace a screen

1. Describe what the screen needs from the game as an interface in `core/platform`, and add it to `GamePlatform`.
2. Write the screen in `core` as a `RetainedScreen`. Load in `opened()`, which also runs when Minecraft returns to it, and release in `exit()`.
3. Implement the interface in each version. Pass Minecraft's follow-up screens the host, which is the current screen, as the one to return to.
4. Add Minecraft's class to `ArtemisScreen.replacing` in each version. Read the screen to go back to from its field: Minecraft's screen has not been opened, so its own close method fails on 1.21.10.
5. Remove the hooks inside the old screen. It stays reachable as the fallback, with Minecraft's behaviour.

`Minecraft12110Worlds` lets Minecraft's own `WorldListEntry` join, edit, recreate and delete. Building its list with no worlds would open world creation, so it is built only once worlds are known.

## Add a version

1. Add `versions/<version>` with its verified game, library and mapping inputs, and its Java release in the root `javaReleases` map.
2. Implement the platform interfaces and a loader. Do not copy core policy or return invented values. For the Ender Chest HUD and pings, supply only an `EnderChestSource` and a `StatusConnection`.
3. For a hook that replaces one vanilla value, such as chat text shadow or a cape texture, call `VanillaOverrides`. The [table of shared rules](ARCHITECTURE.md#platform-seam) lists what else is ready to call.
4. Add it to `GameVersion`, then to each mod's `supportedVersions` as that mod's hooks and adapters work.
5. Write its own bytecode patches. A 1.8.9 patch does not carry over because a feature has the same name. For a modern version, start with `AbstractWidget.render` and `GuiGraphics.blitSprite`, and compare the game's sprite names with `MenuSprite`. Raise `InputEvent`, `PlayerJumpEvent`, `PlayerAttackEvent` and `ContainerCloseEvent` from it. Shared features need nothing else to see input, jumps, attacks and closing containers.
6. Work through [VALIDATION.md](VALIDATION.md) before claiming support.

The shared-interface pattern follows [Sorus](https://github.com/sorusclient/client/tree/84c9dfee897e016de511c6ac3abe11ee4a065f4c). None of its source is copied.
