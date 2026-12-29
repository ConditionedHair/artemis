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

Adapters both versions have: `Platform`, `Input`, `GameObservations`, `Window`, `Renderer`, `FontRenderer`, `Items`, `Effects`, `ResourcePacks`, `StatusConnection`, `EnderChest`, `EntityCulling`, `TranslucentSorting`, `Nametags` and `Splash`.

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

## 1.21.10 hooks

Gradle compiles against a named copy of the client and remaps Artemis to runtime names. `patchedClient` applies the injectors to the original class bytes and writes a separate JAR. It fails if a patched class does not call every public static callback of its injector. Targets' obfuscated names are in `12110-hooks.srg`.

| Target | Purpose |
| --- | --- |
| `Minecraft.run` HEAD, `tick` RETURN, `destroy` HEAD | Startup, `TickEvent`, and `CloseGameEvent` before the world disconnects |
| `KeyboardHandler.keyPress` HEAD | `InputEvent`. `KeyPressEvent` and `KeyReleaseEvent` are raised only with a player and no screen or overlay. |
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
| `CubeDefinition.bake`, `ModelFeatureRenderer.renderModel`, `AvatarRenderer.renderHand`, `PlayerSkinRenderCache.playerSkinRenderType`, `SkinTextureDownloader.registerTextureInManager`, `ReloadableTexture.apply` | [3D Skin Layers](SKIN_LAYERS.md) |

`NameTagFeatureRenderer.render` is patched at HEAD because vanilla's frame at the final return declares every local dead.

`Minecraft12110Splash` starts a new animation for each `LoadingOverlay`, so F3+T and pack changes show it too. Vanilla keeps its own overlay timing.

The input adapter converts GLFW codes to the LWJGL 2 numbers that shared code and settings use. Effect icons are atlas sprites: `effectIcon` returns a `sprite:` path, which `resourceLocation` turns into a handle the renderer draws with `blitSprite`.

## Add a version

1. Add `versions/<version>` with its verified game, library and mapping inputs, and its Java release in the root `javaReleases` map.
2. Implement the platform interfaces and a loader. Do not copy core policy or return invented values. For the Ender Chest HUD and pings, supply only an `EnderChestSource` and a `StatusConnection`.
3. For a hook that replaces one vanilla value, such as chat text shadow or a cape texture, call `VanillaOverrides`. The [table of shared rules](ARCHITECTURE.md#platform-seam) lists what else is ready to call.
4. Add it to `GameVersion`, then to each mod's `supportedVersions` as that mod's hooks and adapters work.
5. Write its own bytecode patches. A 1.8.9 patch does not carry over because a feature has the same name. Raise `InputEvent`, `PlayerJumpEvent`, `PlayerAttackEvent` and `ContainerCloseEvent` from it. Shared features need nothing else to see input, jumps, attacks and closing containers.
6. Work through [VALIDATION.md](VALIDATION.md) before claiming support.

The shared-interface pattern follows [Sorus](https://github.com/sorusclient/client/tree/84c9dfee897e016de511c6ac3abe11ee4a065f4c). None of its source is copied.
