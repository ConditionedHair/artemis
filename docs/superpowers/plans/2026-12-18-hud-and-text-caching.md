# HUD Caching and Text Mesh Caching (1.8.9) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Cache vanilla text as display lists and cache the vanilla and Artemis HUD layers in offscreen framebuffers on 1.8.9, behind two Optimizations settings.

**Architecture:** Pure bookkeeping (text-cache admission/eviction, HUD refresh policy, input generation) lives in `core` with unit tests. A new `LayerCache` capability on `GuiRenderer` lets core ask the platform to draw a HUD layer live or from cache. All GL work (display lists, framebuffers, `GlStateManager` resync, ASM on `FontRenderer`, `GuiIngame`, `GlStateManager`) lives in `versions/1.8.9`.

**Tech Stack:** Kotlin/JVM, LWJGL 2 fixed-function GL, ASM via Artemis `@Hook`/`@Inject`/`@Modify`, JUnit 5 through `kotlin("test")`.

**Spec:** `docs/superpowers/specs/2026-12-18-hud-and-text-caching-design.md`

## Global Constraints

- 1.8.9 only. Neither setting is shown or active on 1.21.10.
- `core` compiles without Minecraft, LWJGL or the client JAR.
- No code comments of any kind (`CLAUDE.md`); rationale goes in `docs/OPTIMIZATIONS.md`, `docs/RENDERER.md`, `docs/ARCHITECTURE.md`, `docs/VALIDATION.md`.
- Game thread only. ASM patches idempotent, with asserted instruction ordering.
- Settings: `textMeshCache` (default `false`), `hudCaching` (default `false`), `hudCacheRate` (Double, 20.0–120.0, default 60.0, shown only when `hudCaching` is on).
- Text cache: admit on second use, evict entries idle 10 s, eviction check at most once per second, hard cap 4096 entries (LRU), clear on resource reload and when disabled. Never cache text containing `§k`.
- HUD composite blend `glBlendFunc(GL_ONE, GL_ONE_MINUS_SRC_ALPHA)`; while capturing, alpha factors forced to `GL_ONE, GL_ONE_MINUS_SRC_ALPHA`.
- Live every frame: vignette, pumpkin, portal, crosshair, and every `HudMod` with `drawsLive = true` (Mouse Strokes).
- Finished means `./gradlew formatKotlin build` passes; no commits unless the user asks in that message (`AGENTS.md` §3).

## Review Focus

1. Text drawn right after a replayed string keeps the right colour and texture (the `GlStateManager` cache must not skip a needed bind or colour). Test: `Minecraft189TextMeshCache` native check in Task 8; unit-testable part pinned by `TextMeshCacheIndexTest.colourIsPartOfTheKey`.
2. A string first seen with a unicode page not yet uploaded must not record a texture upload into a list. Test: Task 3 step pins `canRecord` returning false when any page texture is missing.
3. Window resize or GUI-scale change mid-frame must not show a stretched stale image. Test: `HudCachePolicyTest.resizeForcesRefresh`, `guiScaleChangeForcesRefresh`.
4. Releasing a key must update Keystrokes as promptly as pressing it. Test: `HudCachePolicyTest.inputGenerationChangeForcesRefresh` plus Task 6 bumping on press and release.
5. Framebuffers unavailable or creation failing must fall back to live drawing, not a black or missing HUD. Test: Task 6 step pins the fallback path; native check in Task 8.

---

### Task 1: Settings and gates

**Files:**
- Modify: `core/src/main/kotlin/com/github/conditioner/artemis/mod/impl/optimizations/OptimizationsMod.kt`

**Interfaces:**
- Produces: `OptimizationsMod.textMeshCacheActive: Boolean`, `OptimizationsMod.hudCachingActive: Boolean`, `OptimizationsMod.hudCacheRatePerSecond: Double`, `OptimizationsMod.TEXT_MESH_CACHE_VERSIONS`, `OptimizationsMod.HUD_CACHE_VERSIONS` (both `listOf(GameVersion.ONE_EIGHT_NINE)`).

- [ ] **Step 1:** Add settings `textMeshCache = settings.boolean("textMeshCache", false)`, `hudCaching = settings.boolean("hudCaching", false)`, `hudCacheRate = settings.double("hudCacheRate", 60.0)`.
- [ ] **Step 2:** Add a "HUD & Text" `SettingsHeading` and `SettingsGroup` before "Translucency", shown only when `ArtemisClient.version in HUD_CACHE_VERSIONS`: `BooleanSettingControl("Text Mesh Cache", textMeshCache)`, `BooleanSettingControl("HUD Caching", hudCaching)`, and `ConditionalSettingControl(SliderSettingControl("Refresh Rate", hudCacheRate, 20.0, 120.0)) { hudCaching.value }`, each with `supportedVersions` overridden like the existing controls.
- [ ] **Step 3:** Add the three accessors following the `cachedCloudsActive` pattern (`enabled.value && setting.value && version in …`); `hudCacheRatePerSecond` returns `hudCacheRate.value.coerceIn(20.0, 120.0)`.
- [ ] **Step 4:** Run `./gradlew :core:build > .cache/hud-text-cache/task1.log 2>&1; grep -E 'BUILD|^e: ' .cache/hud-text-cache/task1.log`. Expected: `BUILD SUCCESSFUL`.

### Task 2: Text cache bookkeeping (core)

**Files:**
- Create: `core/src/main/kotlin/com/github/conditioner/artemis/ui/render/cache/TextMeshKey.kt`
- Create: `core/src/main/kotlin/com/github/conditioner/artemis/ui/render/cache/TextMeshCacheIndex.kt`
- Test: `core/src/test/kotlin/com/github/conditioner/artemis/ui/render/cache/TextMeshCacheIndexTest.kt`

**Interfaces:**
- Produces:
  - `data class TextMeshKey(val text: String, val shadow: Boolean, val colour: Int, val unicode: Boolean, val bidi: Boolean)` with `val cacheable: Boolean` (false when `text` contains `"§k"` or `"§K"`).
  - `class TextMeshCacheIndex<H : Any>(idleNanos: Long = 10_000_000_000, checkIntervalNanos: Long = 1_000_000_000, capacity: Int = 4096)`
    - `sealed interface Lookup<out H> { data class Hit<H>(val handle: H, val advance: Float) : Lookup<H>; object Record : Lookup<Nothing>; object Bypass : Lookup<Nothing> }`
    - `fun lookup(key: TextMeshKey, now: Long): Lookup<H>` — `Bypass` for uncacheable keys and first sighting; `Record` on second sighting within the idle window; `Hit` once stored.
    - `fun store(key: TextMeshKey, handle: H, advance: Float, now: Long): List<H>` — returns handles evicted to make room.
    - `fun evictIdle(now: Long): List<H>` — no-op (empty list) if called again within `checkIntervalNanos`.
    - `fun clear(): List<H>`; `val size: Int`.

- [ ] **Step 1: Write the failing tests** in `TextMeshCacheIndexTest`:
  - `firstSightingBypasses` — `lookup(k, 0)` is `Bypass`.
  - `secondSightingRecords` — `lookup(k,0)`, `lookup(k,1)` is `Record`.
  - `storedKeyHits` — after `store(k, 7, 12f, 2)`, `lookup(k, 3)` equals `Hit(7, 12f)`.
  - `obfuscatedTextNeverCaches` — key with text `"a§kb"`: every lookup is `Bypass`.
  - `colourIsPartOfTheKey` — stored for colour `0xFFFFFFFF.toInt()`, lookup with `0xFFFF0000.toInt()` is not `Hit`.
  - `idleEntriesEvicted` — store at `0`, `evictIdle(10_000_000_001)` returns `[handle]`, size 0.
  - `evictionThrottled` — `evictIdle(t)` then `evictIdle(t + 999_999_999)` returns empty even with idle entries.
  - `capacityEvictsLeastRecentlyUsed` — capacity 2: store a, b; hit a; store c returns `[handleB]`.
  - `clearReturnsAllHandles` — returns every stored handle, size 0.
- [ ] **Step 2:** Run `./gradlew :core:test --tests '*TextMeshCacheIndexTest*'`. Expected: FAIL (unresolved references).
- [ ] **Step 3:** Implement with a `LinkedHashMap(accessOrder = true)` for stored entries and a separate seen-once map (`TextMeshKey -> Long`) pruned by `evictIdle`.
- [ ] **Step 4:** Re-run. Expected: PASS.

### Task 3: Text mesh cache on vanilla `FontRenderer` (1.8.9)

**Files:**
- Create: `versions/1.8.9/src/main/kotlin/com/github/conditioner/artemis/platform/minecraft189/text/Minecraft189TextMeshCache.kt`
- Create: `versions/1.8.9/src/main/kotlin/com/github/conditioner/artemis/platform/minecraft189/text/GlStateSync.kt`
- Create: `versions/1.8.9/src/main/kotlin/com/github/conditioner/artemis/platform/minecraft189/injector/FontRendererInjector.kt`
- Modify: `versions/1.8.9/src/main/kotlin/com/github/conditioner/artemis/platform/minecraft189/injector/Injectors.kt`

**Interfaces:**
- Consumes: `TextMeshCacheIndex<Int>`, `TextMeshKey`, `OptimizationsMod.textMeshCacheActive`.
- Produces:
  - `object GlStateSync { fun forgetTexture(); fun forgetColour() }` — `forgetColour` calls `GlStateManager.resetColor()`; `forgetTexture` sets `GlStateManager.textureState[activeTextureUnit].textureName = -1` through cached reflective handles (`ClassAccess` or `java.lang.reflect.Field`, resolved once). Used by Task 6 too.
  - `object Minecraft189TextMeshCache` with `@JvmStatic fun begin(renderer: FontRenderer, text: String, shadow: Boolean, x: Float, y: Float, red: Float, green: Float, blue: Float, alpha: Float): Float` and `@JvmStatic fun end(renderer: FontRenderer, advance: Float)`, `fun clear()`.

- [ ] **Step 1:** `FontRendererInjector` (`@Hook("net/minecraft/client/gui/FontRenderer")`) with one `@Modify(name = "renderStringAtPos", desc = "(Ljava/lang/String;Z)V")` producing this contract:
  - At HEAD: call `begin(this, text, shadow, posX, posY, red, green, blue, alpha)`. A result `>= 0` (`Hit`): add it to `posX` and return. Result `-1f` (`Bypass` or inactive): run the vanilla body unchanged. Result `-2f` (`Record`): save `posX`/`posY` into new locals, set both fields to `0f`, run the vanilla body.
  - Before every `RETURN` on the record path: call `end(this, posX)`, then restore `posX = savedX + advance` and `posY = savedY`.
  - Assert exactly one `HEAD` and at least one `RETURN`; mark the patch so a second pass is a no-op.
- [ ] **Step 2:** Implement `begin`:
  - Build the key from `text`, `shadow`, colour packed from the four floats, `unicodeFlag` and `bidiFlag`.
  - Call `evictIdle` and delete the returned lists with `GLAllocation.deleteDisplayLists`.
  - On `Hit`: `glPushMatrix`, `glTranslatef(x, y, 0f)`, `glCallList`, `glPopMatrix`, `GlStateSync.forgetTexture()`, `GlStateSync.forgetColour()`, then return the advance.
  - On `Record`: only when `canRecord(renderer, text)`. Every unicode page the text needs (chars outside the default ASCII set when unicode is used) must have `TextureManager.getTexture(location) != null`, and no list may be open. Then `glGenLists(1)`, `GlStateSync.forgetTexture()`, `GlStateSync.forgetColour()`, `glNewList(list, GL_COMPILE)`, and `GlStateManager.color(red, green, blue, alpha)` so the base colour is recorded. Return `-2f`. Otherwise return `-1f`.
- [ ] **Step 3:** Implement `end`: `glEndList`, `store(...)` (delete returned handles), then immediately replay the new list at the saved position, as on a hit.
- [ ] **Step 4:** Clear on `onResourceManagerReload` (add an `@Inject(name = "onResourceManagerReload", desc = "(Lnet/minecraft/client/resources/IResourceManager;)V", at = At("RETURN"))`) and when `textMeshCacheActive` turns false (checked in `begin`).
- [ ] **Step 5:** Register `FontRendererInjector` in `Injectors.kt`.
- [ ] **Step 6:** Run `./gradlew formatKotlin build > .cache/hud-text-cache/task3.log 2>&1; grep -E 'BUILD|^e: |FAIL' .cache/hud-text-cache/task3.log`. Expected: `BUILD SUCCESSFUL`.

### Task 4: HUD refresh policy and input generation (core)

**Files:**
- Create: `core/src/main/kotlin/com/github/conditioner/artemis/ui/render/cache/HudLayer.kt`
- Create: `core/src/main/kotlin/com/github/conditioner/artemis/ui/render/cache/HudFrame.kt`
- Create: `core/src/main/kotlin/com/github/conditioner/artemis/ui/render/cache/HudCachePolicy.kt`
- Create: `core/src/main/kotlin/com/github/conditioner/artemis/input/InputGeneration.kt`
- Test: `core/src/test/kotlin/com/github/conditioner/artemis/ui/render/cache/HudCachePolicyTest.kt`

**Interfaces:**
- Produces:
  - `enum class HudLayer { VANILLA, ARTEMIS }`
  - `data class HudFrame(val now: Long, val width: Int, val height: Int, val guiScale: Int, val inputGeneration: Long, val screenKey: Int, val forceLive: Boolean, val ratePerSecond: Double)`
  - `class HudCachePolicy { fun decide(layer: HudLayer, frame: HudFrame): Decision; fun invalidate(layer: HudLayer); fun invalidateAll() }` with `enum class Decision { LIVE, REFRESH, REUSE }`
  - `object InputGeneration { @JvmStatic fun bump(); val current: Long }`

- [ ] **Step 1: Write the failing tests** in `HudCachePolicyTest` (base frame: `now = 0`, 1920×1080, scale 2, input 0, screenKey 0, `forceLive = false`, rate 60.0):
  - `firstFrameRefreshes` — `REFRESH`.
  - `withinIntervalReuses` — refresh at 0, then `now = 10_000_000` gives `REUSE`.
  - `intervalElapsedRefreshes` — `now = 16_666_667` gives `REFRESH`.
  - `resizeForcesRefresh` — width 1280 at `now = 1` gives `REFRESH`.
  - `guiScaleChangeForcesRefresh` — scale 3 gives `REFRESH`.
  - `inputGenerationChangeForcesRefresh` — input 1 gives `REFRESH`.
  - `screenChangeForcesRefresh` — screenKey 5 gives `REFRESH`.
  - `forceLiveDrawsLive` — `forceLive = true` gives `LIVE`; the next frame without it gives `REFRESH`.
  - `layersAreIndependent` — refreshing `VANILLA` does not make `ARTEMIS` `REUSE` on its first frame.
  - `invalidateForcesRefresh` — after `invalidate(ARTEMIS)`, `REFRESH`.
- [ ] **Step 2:** Run `./gradlew :core:test --tests '*HudCachePolicyTest*'`. Expected: FAIL.
- [ ] **Step 3:** Implement. Keep per-layer last-refresh time and last `HudFrame` fields; interval is `(1e9 / ratePerSecond).toLong()`.
- [ ] **Step 4:** Re-run. Expected: PASS.

### Task 5: Layer seam, live HUD mods and the Artemis layer split (core)

**Files:**
- Create: `core/src/main/kotlin/com/github/conditioner/artemis/ui/render/cache/LayerCache.kt`
- Modify: `core/src/main/kotlin/com/github/conditioner/artemis/ui/render/GuiRenderer.kt`
- Modify: `core/src/main/kotlin/com/github/conditioner/artemis/mod/HudMod.kt`
- Modify: `core/src/main/kotlin/com/github/conditioner/artemis/mod/impl/mousestrokes/MouseStrokesHud.kt`
- Modify: `core/src/main/kotlin/com/github/conditioner/artemis/ui/hud/HudOverlayScreen.kt`
- Modify: `core/src/main/kotlin/com/github/conditioner/artemis/ui/screen/ScreenController.kt` (has uncommitted user changes: edit only with the user's go-ahead)
- Test: `core/src/test/kotlin/com/github/conditioner/artemis/ui/hud/HudPassesTest.kt`

**Interfaces:**
- Consumes: `HudLayer`, `HudCachePolicy.Decision`.
- Produces:
  - `interface LayerCache { fun frame(layer: HudLayer): HudFrame; fun draw(layer: HudLayer, decision: HudCachePolicy.Decision, render: () -> Unit); fun release() }`
  - `GuiRenderer.layerCache: LayerCache?` (`open val`, default `null`).
  - `HudMod.drawsLive: Boolean` (`open val`, default `false`); `MouseStrokesHud` overrides `true`.
  - `enum class HudPass { ALL, CACHED, LIVE }` and `fun HudMod.inPass(pass: HudPass): Boolean` in `HudOverlayScreen.kt`. `HudOverlayScreen.pass: HudPass` (var, default `ALL`) limits which enabled mods `renderScreen` adds.

- [ ] **Step 1: Write the failing tests** `HudPassesTest`:
  - `cachedPassExcludesLiveMods` — live mod `inPass(CACHED)` is false; non-live is true.
  - `livePassOnlyLiveMods` — the reverse for `LIVE`.
  - `allPassIncludesEverything`.
  Use minimal `HudMod` test doubles (override `width`, `height`, `buildContent`, `drawsLive`).
- [ ] **Step 2:** Run `./gradlew :core:test --tests '*HudPassesTest*'`. Expected: FAIL.
- [ ] **Step 3:** Implement `inPass`, `drawsLive`, the Mouse Strokes override and `HudOverlayScreen.pass` filtering.
- [ ] **Step 4:** In `ScreenController.render`, for a `HudOverlayScreen` when `OptimizationsMod.instance?.hudCachingActive == true` and `renderer.layerCache != null`:
  - Compute the decision with a shared `HudCachePolicy`. The frame comes from `layerCache.frame(HudLayer.ARTEMIS)`, with `forceLive` true while the HUD editor is open.
  - Call `layerCache.draw(ARTEMIS, decision) { render the CACHED pass }`, then render the `LIVE` pass directly.
  - Otherwise render pass `ALL` as today. When caching turns off, call `layerCache.release()` once.
- [ ] **Step 5:** Re-run tests and `./gradlew :core:build`. Expected: PASS, `BUILD SUCCESSFUL`.

### Task 6: Framebuffer layer cache, alpha fix and input bumps (1.8.9)

**Files:**
- Create: `versions/1.8.9/src/main/kotlin/com/github/conditioner/artemis/platform/minecraft189/hud/Minecraft189LayerCache.kt`
- Create: `versions/1.8.9/src/main/kotlin/com/github/conditioner/artemis/platform/minecraft189/injector/GlStateManagerInjector.kt`
- Modify: `versions/1.8.9/src/main/kotlin/com/github/conditioner/artemis/platform/minecraft189/Minecraft189Renderer.kt` (override `layerCache`)
- Modify: `versions/1.8.9/src/main/kotlin/com/github/conditioner/artemis/platform/minecraft189/Minecraft189Input.kt`
- Modify: `versions/1.8.9/src/main/kotlin/com/github/conditioner/artemis/platform/minecraft189/injector/Injectors.kt`

**Interfaces:**
- Consumes: `LayerCache`, `HudLayer`, `HudFrame`, `HudCachePolicy.Decision`, `InputGeneration`, `GlStateSync`.
- Produces:
  - `object Minecraft189LayerCache : LayerCache` with `@JvmStatic val capturing: Boolean`.
  - `GlStateManagerInjector.adjustAlpha(srcAlpha: Int, dstAlpha: Int)` contract: while `capturing`, `tryBlendFuncSeparate` uses `GL_ONE, GL_ONE_MINUS_SRC_ALPHA` for its alpha factors, and `blendFunc(s, d)` becomes `tryBlendFuncSeparate(s, d, GL_ONE, GL_ONE_MINUS_SRC_ALPHA)`.

- [ ] **Step 0 (spec mapping):** the spec's "HUD setting changed or HUD mod toggled" trigger is covered by `screenKey`. Artemis settings menus open through `openClientScreen`, which changes `mc.currentScreen`, so closing a menu forces a refresh. Changes made without a menu show up within one refresh interval.
- [ ] **Step 1:** `frame(layer)` builds a `HudFrame` from `System.nanoTime()`, `displayWidth/Height`, `ScaledResolution.scaleFactor`, `InputGeneration.current`, `screenKey = System.identityHashCode(mc.currentScreen)`, `forceLive = false` and `OptimizationsMod.instance.hudCacheRatePerSecond`.
- [ ] **Step 2:** `draw` keeps one `net.minecraft.client.shader.Framebuffer(width, height, true)` per layer, with `setFramebufferColor(0f, 0f, 0f, 0f)`, recreated on size change.
  - `REFRESH`: remember the bound framebuffer, `framebufferClear()`, `bindFramebuffer(true)`, set `capturing = true`, run `render`, set `capturing = false`, rebind Minecraft's framebuffer (`mc.framebuffer.bindFramebuffer(true)`), then composite.
  - `REUSE`: composite only. `LIVE`: run `render`.
  - Composite: draw the colour texture as a full-screen quad in the current GUI ortho, V flipped, with `GlStateManager.tryBlendFuncSeparate(GL_ONE, GL_ONE_MINUS_SRC_ALPHA, GL_ONE, GL_ONE_MINUS_SRC_ALPHA)`. Then restore `770, 771, 1, 0`, white colour and `GlStateSync.forgetTexture()`.
  - Fallback: if `!OpenGlHelper.isFramebufferEnabled()` or creation throws, log once and treat every decision as `LIVE`.
  - `release()` deletes both framebuffers.
- [ ] **Step 3:** `GlStateManagerInjector` (`@Hook("net/minecraft/client/renderer/GlStateManager")`): `@Modify` on `tryBlendFuncSeparate (IIII)V` and `blendFunc (II)V` to implement the contract at HEAD.
- [ ] **Step 4:** In `Minecraft189Input.nextMouseEvent` and `nextKeyboardEvent`, call `InputGeneration.bump()` whenever `next` is true and the event is a button or key (press or release, not wheel-only or motion-only).
- [ ] **Step 5:** Register `GlStateManagerInjector`; run `./gradlew formatKotlin build`. Expected: `BUILD SUCCESSFUL`.

### Task 7: Vanilla overlay split (1.8.9)

**Files:**
- Create: `versions/1.8.9/src/main/kotlin/com/github/conditioner/artemis/platform/minecraft189/hud/LiveOverlayPasses.kt`
- Modify: `versions/1.8.9/src/main/kotlin/com/github/conditioner/artemis/platform/minecraft189/injector/GuiIngameInjector.kt`

**Interfaces:**
- Consumes: `Minecraft189LayerCache`, `HudCachePolicy` (shared instance from Task 5; expose it as `HudCaching.policy` in core `ui/render/cache/HudCaching.kt` if Task 5 kept it private), `OptimizationsMod.hudCachingActive`.
- Produces: `object LiveOverlayPasses { fun drawUnder(gui: GuiIngame, partialTicks: Float, resolution: ScaledResolution); fun drawCrosshair(gui: GuiIngame, resolution: ScaledResolution) }`, plus `GuiIngameInjector.beginOverlay(gui: GuiIngame, partialTicks: Float): Boolean`, `GuiIngameInjector.allowLivePass(): Boolean` and `GuiIngameInjector.endOverlay(gui: GuiIngame, partialTicks: Float)`.

- [ ] **Step 1:** `LiveOverlayPasses.drawUnder` reproduces vanilla's conditions and order from `renderGameOverlay`:
  - Vignette when fancy graphics are on, via the private `renderVignette(F, ScaledResolution)`.
  - Pumpkin overlay when in first person wearing a pumpkin, via `renderPumpkinOverlay`.
  - Portal when not confused and `timeInPortal` (interpolated) > 0, via `renderPortal`.
  - Call the private methods through `Method` handles resolved once with `setAccessible(true)`. Check names against `javap -cp .cache/minecraft/client-1.8.9-mcp.jar -c -p net.minecraft.client.gui.GuiIngame`, and resolve them through the production mapping the platform already uses for reflection.
  - `drawCrosshair` reproduces the crosshair block: the `showCrosshair()` check, the icons texture, blend `775, 769, 1, 0`, enable alpha, `drawTexturedModalRect(w/2-7, h/2-7, 0, 0, 16, 16)`, then restore `770, 771, 1, 0`.
- [ ] **Step 2:** `@Modify renderGameOverlay (F)V`:
  - HEAD: `if (beginOverlay(this, partialTicks)) return`, placed after the existing `onOverlayStart` call.
  - Wrap the vignette, pumpkin, portal and crosshair call sites in `if (allowLivePass())`. Assert each is found exactly once and in that order.
  - Every `RETURN`: `endOverlay(this, partialTicks)` before the existing `onOverlayEnd`.
- [ ] **Step 3:** Implement the hooks with the policy for `HudLayer.VANILLA`.
  - `beginOverlay`: if caching is off, return false with live passes allowed. On `REUSE`: `drawUnder`, `drawCrosshair`, composite through `Minecraft189LayerCache.draw(VANILLA, REUSE) {}`, call `FramePhaseHooks.overlayEnd()`, return true. On `REFRESH`: bind and start capture, disallow live passes, return false.
  - `endOverlay` after a refresh: stop capture, `drawUnder`, `drawCrosshair`, composite. Live passes then draw under the cached image, matching vanilla's order.
  - Restructure `Minecraft189LayerCache` if needed so begin and end can be split; keep `draw` for the Artemis layer.
- [ ] **Step 4:** Run `./gradlew formatKotlin build`. Expected: `BUILD SUCCESSFUL`.

### Task 8: Docs, graph, native verification, defaults

**Files:**
- Modify: `docs/OPTIMIZATIONS.md` (new "HUD & Text" section and table row)
- Modify: `docs/RENDERER.md`, `docs/ARCHITECTURE.md`, `docs/VALIDATION.md` (all have uncommitted user changes: edit only with the user's go-ahead)
- Modify: `core/.../OptimizationsMod.kt` (defaults to `true` only after the native run passes)

- [ ] **Step 1:** Document both features, the `LayerCache` seam, the live-pass list, the premultiplied-alpha contract and the text-cache GL-state rules.
- [ ] **Step 2:** Run `./gradlew formatKotlin build > .cache/hud-text-cache/build.log 2>&1; grep -E 'BUILD|FAIL|^e: ' .cache/hud-text-cache/build.log`. Expected: `BUILD SUCCESSFUL`. Then `graphify update .`.
- [ ] **Step 3:** Native run (`./gradlew :versions:1.8.9:clientJar`, then launch). Work through the spec's verification list with each setting off and on. Save screenshots, FPS readings and logs under `.cache/hud-text-cache/`, and restore settings afterwards.
- [ ] **Step 4:** If every check passes, flip both defaults to `true` and record the results in `docs/VALIDATION.md`. Otherwise leave them `false` and record what failed.
