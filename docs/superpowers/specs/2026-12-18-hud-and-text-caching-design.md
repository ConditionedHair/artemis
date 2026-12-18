# HUD caching and text mesh caching (1.8.9) — design

Date: 2026-12-18. Status: draft for approval.

## Intent

Raise and steady FPS on 1.8.9, chiefly in PvP, where the HUD and text are redrawn every
frame at full cost. Two ideas surveyed in Lunar Client's 1.8.9 build are reimplemented
from scratch in Artemis's own injector and seam style. No Lunar code is copied: it
remains Moonsworth's property whatever the reversal repository's licence says.

## Goals

- **Text mesh cache.** Vanilla `FontRenderer` draws every glyph with its own
  `glBegin`/`glEnd` (`renderDefaultChar`, confirmed with `javap`). Record each distinct
  string once into a display list and replay it. This speeds up all text: chat, tab
  list, scoreboard, nametags, menus and Artemis's own HUD text, which goes through
  `Minecraft189FontRenderer` and so through vanilla `FontRenderer`.
- **HUD caching.** Render the vanilla in-game overlay and the Artemis HUD into offscreen
  framebuffers at a capped refresh rate, then composite the cached images every frame.
- Both are offered on 1.8.9 only, as Optimizations settings.

## Non-goals

- 1.21.10. Its renderer already batches text and GUI geometry; neither setting is
  offered there.
- Lunar's Turbo engine, OptiFine compatibility, or any other item from the survey.
- Caching menus (`MenuScreen`, `HudEditorScreen`, vanilla `GuiScreen`s).

## Anti-goals (a failure even if FPS rises)

- Keystrokes or CPS visibly lagging a key or mouse press.
- Translucent HUD backgrounds turning darker, losing soft edges, or punching holes in
  what is behind them.
- Crosshair, vignette, pumpkin or portal overlays looking different from vanilla.
- Garbled or wrong-coloured text, obfuscated (`§k`) text that stops scrambling, or
  missing unicode glyphs.
- GL state left different from vanilla after either path (bound texture, blend
  function, colour, texture-2D enable, framebuffer binding, viewport).

## Constraints

- `core` must compile without Minecraft or LWJGL. Refresh policy and settings live in
  `core`; framebuffers, display lists and ASM live in `versions/1.8.9`.
- Injectors are listed in `platform.minecraft189.injector.Injectors.kt`. ASM patches
  must be idempotent and assert instruction ordering (see `AGENTS.md` §6).
- Game thread only.
- No code comments (`CLAUDE.md`); rationale goes in `docs/OPTIMIZATIONS.md`,
  `docs/RENDERER.md`, `docs/ARCHITECTURE.md` and `docs/VALIDATION.md`.

## Approaches considered

1. **Offscreen framebuffer per layer, refreshed at a capped rate (chosen).** One
   framebuffer for the vanilla overlay and one for the Artemis HUD, because a vanilla
   `GuiScreen` draws between them and must stay sandwiched correctly. Overlays that
   blend with the world are drawn live. Robust to whatever vanilla or a HUD mod draws.
2. **Record the HUD's GL commands into display lists.** Fails on vanilla's texture
   swaps, item rendering and lazily created textures; recordings go stale silently.
3. **One framebuffer per HUD element.** Finer invalidation but more memory and more
   composite draws per frame, for little gain over approach 1.

The user chose to include the vanilla HUD (not only Artemis HUD mods), and handed the
remaining how to the builder; approach 1 is the only one that fits.

## Settings (`OptimizationsMod`, new "HUD & Text" section, 1.8.9 only)

| Key | Control | Default |
| --- | --- | --- |
| `textMeshCache` | Text Mesh Cache (toggle) | off until natively verified, then on |
| `hudCaching` | HUD Caching (toggle) | off until natively verified, then on |
| `hudCacheRate` | Refresh Rate, 20–120 per second, shown only when HUD Caching is on | 60 |

Turning a setting off releases its GL resources on the next frame.

## Text mesh cache — behaviour

- **Where:** `FontRenderer.renderString` (the path behind both `drawString`
  overloads). When the cache is on and the text is cacheable, the cached path replaces
  the call to `renderStringAtPos` and returns the same advance (`posX`) vanilla would.
- **Key:** text, shadow flag, final colour int (after vanilla's alpha fix-up), unicode
  flag and bidi flag.
- **Recording:** render at origin (`posX = posY = 0`) inside `GL_COMPILE`, then
  `glTranslatef(x, y, 0)` + `glCallList` each time. Store the resulting advance with
  the entry.
- **Admission:** compile on a string's second use within the eviction window, so text
  that changes every frame (coordinates, timers) does not churn display lists.
- **Not cached:** text containing `§k`. Text that needs a unicode page not yet loaded
  is drawn normally that call: texture uploads (`glTexImage2D`) issued during
  `GL_COMPILE` would be recorded into the list instead of executed.
- **GL state:** a replayed list changes the bound texture, colour and possibly
  texture-2D enable behind `GlStateManager`'s cache. After each replay, put
  `GlStateManager`'s cached state back in step (or restore the expected values) so the
  next vanilla call is not skipped as redundant. Colour must end where vanilla's
  `renderStringAtPos` leaves it.
- **Eviction:** entries unused for 10 seconds are deleted, checked at most once per
  second; a hard cap of 4096 entries evicts the least recently used. Clear everything
  on resource reload (`onResourceManagerReload`) and when the setting turns off.

## HUD caching — behaviour

### Layers

- **Vanilla overlay:** `GuiIngame.renderGameOverlay`. These passes are cached: hotbar,
  health and food, armour, XP, held-item name, chat, scoreboard, titles and action
  bar, boss bar, debug screen, tab list, sleep fade, horse jump bar and spectator UI.
  Only the four passes in the next bullet are drawn live.
- **Live every frame, never cached:** vignette (multiplicative blend), pumpkin
  overlay, portal overlay, crosshair (inverted-colour blend 775/769). On a refresh
  frame the cached passes run into the framebuffer and the live passes run to the
  screen; on other frames only the live passes run, then the cached image is drawn.
  Draw order on screen must match vanilla's (vignette, pumpkin and portal under the
  cached image; crosshair where vanilla draws it relative to the rest).
- **Artemis HUD:** the `HudOverlayScreen` pass in `ScreenController.render`. Menu
  screens and the HUD editor draw live as today.
- **Live HUD mods (user decision).** A `HudMod` that follows the mouse or camera
  continuously declares itself live; at first only Mouse Strokes does. Live mods are
  left out of the cached Artemis image and drawn on top of it every frame, so the
  Artemis layer renders in two passes: cached mods, then live mods. Live mods always
  draw above cached ones, whatever their previous order. Enabling, disabling or
  moving a live mod does not invalidate the cache. Redrawing the cache on mouse
  movement was rejected because it would leave the HUD uncached during combat.

### Refresh policy (core)

A layer is redrawn when any of these hold, otherwise its cached image is reused:

- the refresh interval (`1 / hudCacheRate` seconds) has elapsed;
- the window size or GUI scale changed;
- a key or mouse button was pressed or released (keeps Keystrokes and CPS instant);
- a screen opened or closed, or the HUD editor is open (editor forces live drawing);
- a HUD-relevant setting changed or a HUD mod was enabled or disabled;
- the layer has no valid image yet.

### Framebuffer contract (1.8.9)

- Size matches the display; recreated on resize. Has a depth attachment (hotbar items
  use the depth test); colour and depth cleared to transparent black and 1.0 before a
  refresh.
- **Premultiplied alpha.** While capturing, alpha blend factors are forced to
  `ONE, ONE_MINUS_SRC_ALPHA` whatever `GlStateManager.tryBlendFuncSeparate` or
  `blendFunc` request (vanilla commonly asks for `770, 771, 1, 0`, which would
  overwrite alpha and punch holes). Colour factors are left as requested. Composite
  the image with `glBlendFunc(ONE, ONE_MINUS_SRC_ALPHA)`.
- Restore the previously bound framebuffer (normally Minecraft's main framebuffer),
  viewport and blend state after capture and after composite.
- If framebuffers are unsupported (`OpenGlHelper.isFramebufferEnabled()` false) or
  creation fails, fall back to live drawing and log once.

## Seams

- **Core:** a refresh-policy class (pure Kotlin, unit-tested), a live flag on `HudMod`
  (default not live, overridden by Mouse Strokes), and a small renderer-side
  capability through which `ScreenController` asks the platform to draw a layer either
  live or from cache. `HudOverlayScreen` builds the cached and live mods as separate
  passes. Record the seam in `docs/ARCHITECTURE.md`.
- **1.8.9:** framebuffer layer implementation, a `FontRenderer` injector for the text
  cache, a `GuiIngame` injector splitting live and cached passes, and a
  `GlStateManager` hook for alpha factors while capturing.

## Verification

- Unit tests in `core` for the refresh policy (interval, each invalidation trigger,
  editor forcing live) and for text-cache admission and eviction bookkeeping where it
  can be kept free of GL.
- `./gradlew formatKotlin build`.
- Native 1.8.9 run, evidence under `.cache/hud-text-cache/`: compare screenshots with
  each setting off and on (chat with translucent background, hotbar with enchanted
  items, scoreboard, tab list, F3, titles, `§k` text, unicode text, Keystrokes held,
  Mouse Strokes trail tracking the mouse smoothly at a 20/s refresh rate,
  crosshair over bright and dark blocks, pumpkin head, portal, low-health vignette,
  GUI scale changes and window resize). Record FPS off versus on in the same scene.
  Only flip defaults to on after this passes; record results in `docs/VALIDATION.md`.

## Settled by the designer (not the user)

- Crosshair is drawn live under the cached composite: nothing vanilla draws before it
  overlaps the screen centre.
- `GuiIngameInjector`'s HEAD hook and the `RenderGuiEvent` sampling in the FPS and CPS
  HUDs keep running every frame, cached or not.
- Text cache admission on second use, a 10-second idle eviction and a 4096-entry cap.
- Both settings default off until the native run passes.

## Left to the builder

- Exact ASM shape of the live/cached split in `renderGameOverlay` (guard flags at the
  call sites listed above versus invoking the private render methods directly).
- How `GlStateManager`'s texture and colour cache is resynchronised after list replay.
- Class names and the exact shape of the core capability, within the seam rules above.
