# Animated Splash Screen Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Replace Minecraft's loading screen on 1.8.9 and 1.21.10 with the Waxing moon animation, written once in `core`.

**Architecture:** `core` owns the timeline and all drawing in `ui.splash`. Each version reports progress, says when loading is done, and calls `draw`. On 1.8.9, hooks inside the sound, model and texture loaders redraw on the game thread. On 1.21.10, `LoadingOverlay`'s own drawing is blanked and the existing `GameRenderer.render` hook draws over it.

**Tech Stack:** Kotlin, ASM through Artemis's `InjectionEngine`, LWJGL 2 on 1.8.9, blaze3d on 1.21.10.

**Spec:** [2026-12-23-splash-screen-design.md](../specs/2026-12-23-splash-screen-design.md). Visual reference: the Waxing moon artboard linked there.

## Global Constraints

- No comments in code of any kind. Rationale goes in `docs/`.
- No commits, pushes or tags unless Bryan asks in that message. Tasks end at a checkpoint, not a commit.
- No unit tests. Verify with the build, `patchedClient` and native runs.
- `core` compiles without Minecraft or LWJGL and never branches on the version.
- Injector callbacks are `@JvmStatic` and use only `Any` and primitives. Edits are named `patch<Method>`, are idempotent and assert the shape they expect.
- Colours come from `Theme`. The only new colour is `#EA68B3`.
- A splash failure logs once with `[Artemis]`, turns the splash off for the session and never stops loading. Minecraft's own failures are never caught.
- Evidence goes in `.cache/splash/`. Long build output goes to a log there.

Paths below shorten `core/src/main/kotlin/com/github/conditioner/artemis` to `CORE`, and each version's `src/main/kotlin/com/github/conditioner/artemis/platform/minecraft189` or `minecraft12110` to `V189` and `V12110`.

## Review Focus

1. **A resource pack with far more sprites or models than vanilla:** counts pass the expected total. The moon holds at the stage's end and never goes backwards. (Task 3)
2. **The window is resized or minimised while loading:** no crash from a zero size, and the next frame fits the new size. (Tasks 1 and 3)
3. **Resource packs are changed in game on 1.8.9:** the hooks do nothing and no splash frame appears over the world. (Task 3)
4. **A second reload starts on 1.21.10 before the first ending finishes:** the moon starts again from new. (Task 4)
5. **Reduce motion is on:** the moon still fills, and the lockup never appears before loading has finished. `Motion.segment` returns 1.0 for every non-essential call in that mode, even for a negative time. (Task 1)

## Files

| File | Responsibility |
| --- | --- |
| Create `CORE/ui/splash/SplashAnimation.kt` | Timeline, progress smoothing, layout, stars, lockup |
| Create `CORE/ui/splash/WaxingMoon.kt` | The moon at a given phase |
| Modify `CORE/ui/render/GuiRenderer.kt`, `FadedRenderer.kt` | `drawTriangleStrip` |
| Modify `CORE/ui/render/MoonshotMark.kt` | Optional moon |
| Modify `V189/Minecraft189Renderer.kt` | Batched `drawTriangleStrip` |
| Create `V189/Minecraft189Splash.kt` | Startup splash: frames, pacing, graphics state, failure |
| Create `V189/LoadingStage.kt` | 1.8.9 stage weights and expected counts |
| Create `V189/injector/SoundHandlerInjector.kt`, `ModelBakeryInjector.kt`, `TextureMapInjector.kt` | Progress hooks |
| Modify `V189/injector/MinecraftInjector.kt`, `Injectors.kt`, `V189/Minecraft189Input.kt` | Start, finish, ending, dismissal |
| Create `V12110/Minecraft12110Splash.kt`, `V12110/injector/LoadingOverlayInjector.kt` | 1.21.10 splash |
| Modify `V12110/injector/GameRendererInjector.kt`, `Injectors.kt`, `versions/1.21.10/src/main/resources/mappings/12110-hooks.srg` | Drawing hook and names |
| Modify `docs/UI.md`, `MULTIVERSION.md`, `ARCHITECTURE.md`, `VALIDATION.md` | Documentation |

---

### Task 1: The animation in core

**Files:** the six `CORE` files above.

**Interfaces, produced:**

```kotlin
open fun GuiRenderer.drawTriangleStrip(points: List<Pair<Double, Double>>, color: Color)

fun MoonshotMark.draw(renderer, x, y, size, elapsedMillis, timeScale, moon: Color, drawMoon: Boolean = true)

internal object WaxingMoon {
	fun draw(renderer: GuiRenderer, x: Double, y: Double, radius: Double, phase: Double, craters: Double)
}

class SplashAnimation(private val fadeInMillis: Double = 0.0) {
	val finished: Boolean
	fun report(progress: Double)
	fun complete()
	fun dismiss()
	fun draw(renderer: GuiRenderer, width: Double, height: Double)
}
```

`drawTriangleStrip` is a member of `GuiRenderer`, shown above as an extension only for brevity. Callers pass a menu renderer, because the wordmark needs the menu font.

- [ ] **Step 1: Add `drawTriangleStrip`.** The default calls `drawTriangle` for each consecutive three points and skips a fully transparent colour. `FadedRenderer` overrides it to forward to `base` with `fade(color)`.

- [ ] **Step 2: Add `drawMoon` to `MoonshotMark.draw`.** When false, skip only the moon disc, in both the small and full variants.

- [ ] **Step 3: Write `WaxingMoon.draw`.** `phase` is 0 for new and 1 for full. Draw in this order:
  1. The lit disc with `drawArc(x, y, radius, 0, 360, Theme.moon)`.
  2. When `craters > 0`, craters in `#EA68B3` at that opacity with `drawArc`, as (dx, dy, r) multiples of `radius`: (-0.40, -0.30, 0.20), (0.32, -0.44, 0.12), (0.20, 0.20, 0.26), (-0.40, 0.42, 0.13), (0.64, 0.02, 0.08), (-0.06, -0.66, 0.08).
  3. When `phase < 1`, the dark side in `Theme.raised` as one strip of 49 rows. For row angle `a` from -90° to 90° and `edge = cos(a) * (radius + 0.6)`, add the points `(x - edge, y + sin(a) * (radius + 0.6))` and `(x + (1 - 2 * phase) * edge, same y)`.

- [ ] **Step 4: Write `SplashAnimation`.** The rules the signature does not settle:
  - **Clock:** `Motion.now()`. The timeline starts at the first `draw`.
  - **Scale:** `s = min(width / 1280, height / 720)`, with the 1280 × 720 scene centred. Return without drawing if either side is not positive.
  - **Progress:** `report` keeps the highest value, clamped to 0..1. Each frame moves the shown value towards it by `1 - exp(-dt / 120)`, with `dt` capped at 100 ms so a stall is not followed by a jump. After `complete`, it eases to 1 over 120 ms. Smoothing also runs with Reduce motion on.
  - **Order:** Ink background, stars, ring, orbit and facets, moon, wordmark, all through one `FadedRenderer` over the renderer passed in.
  - **Background and stars:** cover the whole window. Stars use the 24 positions on the artboard as fractions of 1280 × 720, in `Theme.text` at 0.32 ± 0.16 opacity, drawn with `drawDiscs`. With Reduce motion on, they hold at 0.32.
  - **Moon:** centre (640, 330), radius 132, growing from 92% over the first 320 ms. The ring has radius 156, is 2 wide and `Theme.line`, and is drawn as a closed `drawTriangleStrip` of 96 segments.
  - **After `complete`, at `tau` ms:**

| What | Start | Length | Easing |
| --- | --- | --- | --- |
| Moon pulses by 4.5% (half sine) | 0 | 220 | linear |
| Ring fades and grows by 40 | 0 | 340 and 420 | linear, standard |
| Moon moves to (697.75, 243.25) at radius 17.5 | 140 | 520 | standard |
| Craters fade | 140 | 240 | linear |
| `MoonshotMark.draw` at (556, 210), size 168, `drawMoon = false`, elapsed `tau - 200` | 200 | | its own |
| `MoonshotMark.drawWordmark`, scaled so the word is 276 wide, centred on 640 with its baseline (`y + 10 * scale`) at 488, elapsed `tau + 300` | 340 | | its own |
| Whole scene fades out | 1,600 | 300 | exit, essential |

  - **`dismiss`:** ignored before `complete`. After it, replaces the remaining timeline with a 160 ms `Easings.exit` fade from the current opacity.
  - **`finished`:** true once the closing fade has ended.
  - **Reduce motion:** draw the mark and wordmark only when `tau >= 0`, and the loading moon only when `tau < 0`. Fades are essential.
  - **`fadeInMillis`:** above 0, the whole scene also fades in linearly over that time.

- [ ] **Step 5: Verify.** Run `./gradlew formatKotlin build > .cache/splash/core.log 2>&1`, then `grep -E 'BUILD|^e: ' .cache/splash/core.log`. Expected: `BUILD SUCCESSFUL`.

- [ ] **Step 6: Compare with the artboard.** From a throwaway main class in `.cache/splash/`, never in the source tree, draw frames through a Java2D `GuiRenderer` with `Motion.clock` replaced. Render phases 0, 0.25, 0.5, 0.75 and 1, `tau` at 60, 300, 600, 1,000 and 1,500, the same with Reduce motion on, and sizes 640 × 360, 2560 × 720 and 0 × 0. Expected: they match the artboard, nothing is drawn or thrown at 0 × 0, and no lockup shows before `complete`.

### Task 2: Baseline measurements on 1.8.9

This runs before any 1.8.9 change, because the stage weights and the 10% limit both depend on it.

**Files:** temporary edits only. The task ends with the tree as it began.

**Produces:** `.cache/splash/baseline.md`, with median time to the title screen, and time and call count per stage.

- [ ] **Step 1: Add temporary probes** that print `[Artemis] probe <name> <nanoTime>` at `Minecraft.startGame` HEAD and RETURN, and count calls to each method that Task 3 hooks.
- [ ] **Step 2: Launch five times** with `./gradlew :versions:1.8.9:runClient`, quitting from the title screen each time. Save each log as `.cache/splash/baseline-<n>.log`.
- [ ] **Step 3: Record** the medians and per-stage counts in `baseline.md`.
- [ ] **Step 4: Keep the probe edit** as `.cache/splash/probes.patch`, then remove it from the tree. `git diff --stat -- versions` must show nothing.

### Task 3: The 1.8.9 splash

**Files:** the `V189` files above.

**Interfaces, consumed:** Task 1's `SplashAnimation` and `drawTriangleStrip`, and Task 2's `baseline.md`.

**Interfaces, produced:**

```kotlin
internal enum class LoadingStage(val end: Double, val expected: Int) {
	SOUNDS, BLOCK_STATES, MODELS, SPRITES, MIPMAPS, UPLOAD, ITEM_MODELS, BAKING, RENDERERS
}

internal object Minecraft189Splash {
	fun begin()
	fun advance(stage: LoadingStage)
	fun complete()
	fun drawEnding()
	fun dismiss()
}
```

- [ ] **Step 1: Override `drawTriangleStrip` in `Minecraft189Renderer`** with one `Minecraft189RenderState`, `arcState`, culling off, and a single `begin(5, DefaultVertexFormats.POSITION)` draw.

- [ ] **Step 2: Fill in `LoadingStage`** from `baseline.md`. `end` is the running share of measured time, and the last stage ends at 1.0. `expected` is the measured count.

- [ ] **Step 3: Write `Minecraft189Splash`.**
  - `begin` calls `Display.setVSyncEnabled(false)`, creates the animation and draws the first frame.
  - `advance` returns at once unless loading is active. Otherwise it adds one to the stage's count, reports `start + (end - start) * min(1, count / expected)`, and draws if 16 ms have passed since the last frame.
  - `complete` ends loading, so every later `advance` does nothing. `dismiss` does nothing until then.
  - A loading frame binds framebuffer 0 through `OpenGlHelper`, sets the viewport to the display size, sets an orthographic projection from `ScaledResolution`, draws with `menuRenderer`, then calls `Display.update()`. Skip the frame if the display size is not positive.
  - `drawEnding` draws over the finished frame without calling `Display.update()`, and drops the animation once `finished`.
  - Both save and restore the projection and model-view matrices, matrix mode, viewport, framebuffer binding and `Minecraft189RenderState` in `finally`.
  - Any `Throwable` from the splash is logged once and turns it off for the session.

- [ ] **Step 4: Add the hooks,** and add the three new injectors to `Injectors.kt`.

| Target | Site | Call |
| --- | --- | --- |
| `Minecraft.drawSplashScreen` | `@Modify patchDrawSplashScreen`: replace the body, clearing its try/catch blocks and local variables, with the callback and `RETURN` | `begin()` |
| `Minecraft.startGame` | INVOKE `RenderItem.<init>`, `RenderGlobal.<init>`, BEFORE | `advance(RENDERERS)` |
| `Minecraft.startGame` | RETURN | `complete()` |
| `Minecraft.runGameLoop` | INVOKE `Minecraft.updateDisplay()V`, BEFORE | `drawEnding()` |
| `SoundHandler.loadSoundResource` | HEAD | `advance(SOUNDS)` |
| `ModelBakery.getModelBlockDefinition` | HEAD | `advance(BLOCK_STATES)` |
| `ModelBakery.loadModel` | HEAD | `advance(MODELS)` |
| `ModelBakery.makeItemModel` | HEAD | `advance(ITEM_MODELS)` |
| `ModelBakery.bakeModel` | HEAD | `advance(BAKING)` |
| `TextureMap.loadTextureAtlas` | INVOKE `TextureAtlasSprite.loadSprite`, BEFORE | `advance(SPRITES)` |
| `TextureMap.loadTextureAtlas` | INVOKE `TextureAtlasSprite.generateMipmaps`, BEFORE, ordinal 0 | `advance(MIPMAPS)` |
| `TextureMap.loadTextureAtlas` | INVOKE `TextureUtil.uploadTextureMipmap`, BEFORE | `advance(UPLOAD)` |

- [ ] **Step 5: Dismiss on input.** In `Minecraft189Input`, call `Minecraft189Splash.dismiss()` from `nextMouseEvent` and `nextKeyboardEvent` when the event is a press. The event still reaches the title screen.

- [ ] **Step 6: Build.** `./gradlew formatKotlin build` ends in `BUILD SUCCESSFUL`.

- [ ] **Step 7: Run natively with the probes from Task 2** plus temporary frame-gap logging. The 1.8.9 engine skips a missing INVOKE site silently, so first confirm every stage's count is above zero. Then check:
  - Screenshots of a crescent, a full moon, the lockup and the title screen.
  - The moon never goes backwards, and block textures, items, fonts and menus look normal.
  - Median time to the title screen over five launches is within 10% of the baseline.
  - No frame gap exceeds 250 ms. List any that does, with its stage.
  - Review Focus 1, 2 and 3: start with a large resource pack, resize and minimise while loading, and change packs from inside a world.
  - A click during the ending presses the button under it and shortens the fade.
  - With a temporary `throw` in the draw call, one `[Artemis]` line is logged and the title screen still appears.

- [ ] **Step 8: Remove the probes, logging and throw.** `rg 'probe' versions core` finds none of them. Build again.

### Task 4: The 1.21.10 splash

**Files:** the `V12110` files and `12110-hooks.srg`.

**Interfaces, consumed:** Task 1's `SplashAnimation`.

**Interfaces, produced:**

```kotlin
internal object Minecraft12110Splash {
	fun report(progress: Float)
	fun complete()
	fun draw(graphics: GuiGraphics, elements: GuiRenderState)
}
```

- [ ] **Step 1: Add names to `12110-hooks.srg`,** in its existing format:

| Readable | Runtime |
| --- | --- |
| `net/minecraft/client/gui/screens/LoadingOverlay` | `glz` |
| `LoadingOverlay.render(GuiGraphics, int, int, float)` | `a (Lgdd;IIF)V` |
| `LoadingOverlay.tick()` | `a ()V` |
| `LoadingOverlay.drawProgressBar(GuiGraphics, int, int, int, int, float)` | `a (Lgdd;IIIIF)V` |
| `net/minecraft/server/packs/resources/ReloadInstance`, `getActualProgress()F` | `bal`, `b` |
| `net/minecraft/Util`, `getMillis()J` | `ag`, `c` |
| `net/minecraft/util/ARGB`, `white(F)I` | `bdo`, `a` |

- [ ] **Step 2: Write `LoadingOverlayInjector`** and add it to `Injectors.kt`. Each edit requires the exact number of sites shown.
  - `patchRender`, after the one `ReloadInstance.getActualProgress`: `DUP`, then callback `progress(F)V`, which calls `report`.
  - `patchRender`, after the one `ARGB.white`: `POP`, `ICONST_0`, which makes both logo halves transparent.
  - `patchRender`, after each of the three `IntSupplier.getAsInt`: `POP`, then `LDC` of opaque Ink, `0xFF0E0E12`.
  - `patchDrawProgressBar`: replace the body with `RETURN`.
  - `tick`, INVOKE `Util.getMillis`, BEFORE: `complete()`. Vanilla reaches it once, when it starts its fade out.

- [ ] **Step 3: Write `Minecraft12110Splash`.** `draw` creates a new `SplashAnimation` whenever `Minecraft.overlay` is a `LoadingOverlay` it has not seen, with `fadeInMillis` 500 if `isGameLoadFinished` and 0 otherwise, and forgets it when the overlay goes. `report` and `complete` apply to the current animation. If they arrive before its first `draw`, they are kept for it. Failures behave as in Task 3.

- [ ] **Step 4: Draw it.** `GameRendererInjector.render` calls `Minecraft12110Splash.draw` when the overlay is a `LoadingOverlay`. The HUD condition is unchanged.

- [ ] **Step 5: Build and patch.** `./gradlew formatKotlin build :versions:1.21.10:patchedClient` ends in `BUILD SUCCESSFUL`. `patchedClient` fails if any callback is not called.

- [ ] **Step 6: Run natively** with `./gradlew :versions:1.21.10:runClient`. Check the four screenshots, that no Mojang logo, red or bar appears, that startup is no longer than before, F3+T in a world with the 500 ms fade in, and Review Focus 4 by pressing F3+T again during the ending.

### Task 5: Final checks and documentation

- [ ] **Step 1: Check both versions** with Reduce motion on, at 854 × 480, in an ultrawide window and at GUI scales 1 to 4. Expected: the scene stays centred and uncropped, and Review Focus 5 holds.
- [ ] **Step 2: Update the docs.**
  - `UI.md`: a Splash section with the timeline and how Reduce motion applies.
  - `MULTIVERSION.md`: the new hooks for both versions and the two splash adapters.
  - `ARCHITECTURE.md`: `ui.splash`, `drawTriangleStrip`, and the order loading, `complete`, ending.
  - `VALIDATION.md`: what was seen, what was not checked, the measured times and gaps, and smoke-test steps.
- [ ] **Step 3: Restore** any settings, resource packs and worlds changed for testing.
- [ ] **Step 4: Final build.** `./gradlew formatKotlin build` ends in `BUILD SUCCESSFUL`. Run `graphify update .`.
- [ ] **Step 5: Stop.** Report the results and leave everything uncommitted for Bryan to review.
