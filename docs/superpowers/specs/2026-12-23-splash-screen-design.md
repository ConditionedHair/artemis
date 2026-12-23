# Animated splash screen

Status: approved and implemented 2026-12-23. Results and differences: [VALIDATION.md](../../VALIDATION.md#splash-screen), [UI.md](../../UI.md). Plan: [2026-12-23-splash-screen.md](../plans/2026-12-23-splash-screen.md).

Visual reference: [Waxing moon](https://claude.ai/artifact/1W9AtWTzDLSytn7KLoixcj#artboard-WaxingMoon) (private canvas).

## Intent

Replace Minecraft's loading screen with an animated Artemis one on every supported version. The animation is written once, in `core`. A version only reports progress and says when to draw.

**Goals**

- One look and one timeline on 1.8.9 and 1.21.10.
- The moon's phase is the progress indicator. There is no separate bar.
- On 1.8.9 the moon keeps moving during the long texture and model load.
- Loading does not become noticeably slower.

**Non-goals**

- Replacing the title screen, the world-loading screen or the 1.8.9 in-game resource reload, which has no loading screen today.
- Settings for the splash. It follows the existing Reduce motion preference.

**It has failed if** it can stop the game from starting, leaves graphics state that corrupts textures or menus, or holds a loaded game back.

## What you see

The scene is designed at 1280 × 720 and scaled uniformly to fit, centred. The background fills the window and stars are placed by window fraction.

| Phase | Time | Content |
| --- | --- | --- |
| Entrance | first 320 ms | Dark moon and thin ring fade in on Ink, with faint stars |
| Loading | as long as it takes | The moon waxes from new to full with progress. Craters show on the lit side |
| Settle | 0 to 660 ms after loading | The full moon pulses, shrinks and moves to its place on the mark. The two facets assemble and the ring and craters fade |
| Lockup | 340 to 1,370 ms | The orbit line draws, "artemis" rises letter by letter, and the pink dot drops onto the "i" |
| Reveal | 1,600 to 1,900 ms | Everything fades to the title screen |

Colours come from `Theme`: Ink, Raised (dark side), Line (ring), Moon (lit side), Moonlight and Violet (facets), Text (wordmark). The crater tint `#EA68B3` is the only new colour.

Displayed progress never goes backwards and eases towards the reported value, so an uneven loader does not make the moon jump. It reaches full only when loading has finished.

With **Reduce motion** on, the phase still follows progress, because it carries information. The finished lockup then appears without movement and fades out.

## Approaches considered for 1.8.9

1.8.9 draws its splash once and then loads everything on the drawing thread. In 18 saved runs, the time from the first resource reload to the finished block atlas was about 1.0 to 3.3 s.

| Approach | Trade-off |
| --- | --- |
| **Redraw inside the loading loops (chosen)** | Mostly smooth with short hitches, on one thread and one context. Needs several hooks and careful state restoration |
| Redraw between loading steps | Fewest hooks, but the moon freezes for up to about 2.4 s in the model and texture call |
| Second drawing thread | Smoothest, but needs a shared graphics context, the riskiest option on Apple Silicon |

1.21.10 has one sensible approach. `LoadingOverlay` already draws every frame and exposes `ReloadInstance.getActualProgress`, so its drawing is replaced.

## Core

New package `ui.splash`:

- **`SplashAnimation`** owns the timeline. It takes reported progress, is told when loading has finished, draws one frame to a `GuiRenderer` for a given size, and says when it is over. It reads time through `Motion.now()`. Each loading screen gets a new instance.
- **`WaxingMoon`** draws the moon for a phase, position, radius and crater opacity.

It draws a full lit disc, then craters, then the dark side over the top, so craters need no clipping.

Changes to existing core types:

- **`GuiRenderer.drawTriangleStrip(points, color)`**, a new open method that defaults to repeated `drawTriangle`. The dark side needs about 96 triangles. The 1.8.9 `drawTriangle` saves and restores graphics state for each one, so 1.8.9 overrides the strip to do it once.
- **`MoonshotMark.draw`** gains a way to leave out its own moon, since the splash supplies a travelling one. The facets, orbit and wordmark are reused with their existing movement, so the facets travel slightly less than on the canvas.

The large moon uses `drawArc`. The 1.8.9 `drawDiscs` has 16 sides, which would show at that size.

## 1.8.9

A new adapter, `Minecraft189Splash`, owns the `SplashAnimation` during startup.

| Hook | Purpose |
| --- | --- |
| `Minecraft.drawSplashScreen` | Starts the splash and replaces Mojang's image |
| `Minecraft.startGame`, between major steps | Reports progress |
| `SoundHandler.loadSoundResource`, called once per sound | Reports progress |
| `ModelBakery.getModelBlockDefinition`, `loadModel`, `makeItemModel` and `bakeModel`, which every loading loop calls per item | Reports progress |
| `TextureMap.loadTextureAtlas` loops: sprite reading, mipmaps, upload | Reports progress |
| `Minecraft.startGame` RETURN | Marks loading as finished |
| `Minecraft.runGameLoop`, before `updateDisplay` | Draws the ending over the title screen |

- **Progress:** each stage has a fixed share of 0 to 1, weighted by measured time. The weights belong to this version. Within a stage, progress is items done over vanilla's measured count, capped at the stage's end. Hooks take no arguments, so they cannot read the real total.
- **Pacing:** each report checks the clock and draws only if 16 ms have passed. Vsync is off until vanilla applies the user's setting at the end of `startGame`, because waiting for the display would slow loading.
- **Graphics state:** a frame saves and restores the matrices, viewport, bound framebuffer, bound texture and everything `Minecraft189RenderState` covers. This matters most in the upload loop, where the atlas is bound.
- **After startup** the loop hooks do nothing, so changing resource packs behaves as it does now.
- **Ending:** the title screen is already usable underneath. Any click or key reaches it and cuts the ending to a 160 ms fade.

Single long calls such as parsing `sounds.json` and `Stitcher.doStitch` have no loop to hook. The moon pauses briefly there.

## 1.21.10

- A new `LoadingOverlayInjector` removes Mojang's logo and progress bar from `LoadingOverlay.render`, makes its background Ink, and passes on its progress.
- The existing `GameRenderer.render` hook draws the splash when the overlay is a `LoadingOverlay`. The renderer already gets its `GuiRenderState` there.
- Vanilla keeps the overlay for 2 s after loading. The 1.9 s ending fits inside that, so startup is no longer than today. The ending cannot be skipped here, because vanilla blocks input while an overlay is up.
- `LoadingOverlay` also appears when resource packs reload in game. The splash shows there too and keeps vanilla's 500 ms fade in.

## Failure handling

If the splash throws, it logs once with the `[Artemis]` prefix, turns itself off for the session and lets loading continue. Graphics state is restored in a `finally` block. Failures in Minecraft's own loading are never caught.

## Verification

The repository has no unit tests and this adds none.

- `./gradlew formatKotlin build` and `patchedClient` pass.
- Both versions run natively, with screenshots of a crescent, a full moon, the lockup and the title screen in `.cache/splash/`.
- **Speed on 1.8.9:** over five launches each with and without the splash, median time to the title screen grows by no more than 10%.
- **Smoothness on 1.8.9:** frame gaps are logged. The target is that none exceeds 250 ms. Any that does is reported with the call that caused it.
- **State:** after startup, block textures, items, fonts and menus look the same as without the splash.
- Also checked: Reduce motion, a small window, an ultrawide window, resizing while loading, skipping the ending, and a resource pack reload on both versions.

`docs/UI.md`, `docs/MULTIVERSION.md`, `docs/ARCHITECTURE.md` and `docs/VALIDATION.md` are updated with the change.

## Left to the builder

Exact injection points, stage weights (measured first), the smoothing constant and file-level structure.
