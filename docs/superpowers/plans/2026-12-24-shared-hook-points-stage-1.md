# Shared Hook Points, Stage 1 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Simple hooks on both versions are declared with `@Inject` instead of handwritten bytecode, with no change in behaviour.

**Architecture:** `InjectionEngine` learns to pass arguments to a callback and use its answer. Patch helpers that both versions copy move to `core`. The simple injectors are then converted, and patched classes are compared before and after.

**Tech Stack:** Kotlin, ASM 9.11.1, Gradle. Java 8 runs 1.8.9, and Java 21 or later runs 1.21.10.

**Spec:** [2026-12-24-shared-hook-points-design.md](../specs/2026-12-24-shared-hook-points-design.md). Stages 2 to 4 get their own plans once this one lands, because they use the names it settles.

`CORE`, `V189` and `V12110` stand for `core/src/main/kotlin/com/github/conditioner/artemis`, `versions/1.8.9/src/main/kotlin/com/github/conditioner/artemis/platform/minecraft189` and `versions/1.21.10/src/main/kotlin/com/github/conditioner/artemis/platform/minecraft12110`.

## Global Constraints

- Start after pull request 7 merges, on a new branch from `main`.
- No code comments. No unit tests. No commits unless the user asks. Never touch `ModRegistry.kt` or the user's `AGENTS.md` edits.
- Nothing the player can see changes. Callbacks keep calling the same adapters.
- Injector callbacks use only `Any`, primitives and JDK types, so that transforming never loads a game class.
- `core` must compile without Minecraft or LWJGL.
- Checkpoint for every task: `./gradlew formatKotlin build :versions:1.8.9:clientJar :versions:1.21.10:patchedClient` passes. `check.sh` reads the two JARs it builds. Write its output to `.cache/hooks/build.log`.

## Review Focus

1. **A callback's parameters do not match its target:** transforming fails and names both, instead of producing a class that crashes later. (Task 2)
2. **A `long` or `double` comes before another argument:** it takes two local slots, so later arguments must not shift. `KeyboardHandler.keyPress` and `MouseHandler.onButton` both start with a `long`. (Task 2)
3. **The target is static:** no receiver is passed. `TooltipRenderUtil` and `GlStateManager.blendFunc` are static. (Task 2)
4. **Two callbacks share one method's start:** `KeyboardHandler` must record a key before it drops a repeat, or releases and repeats go unseen. (Task 4)
5. **A player uses `-Dartemis.mappings`:** casts must use the target's actual descriptor, not the readable or obfuscated name. (Task 2)

## Files

| File | Responsibility |
| --- | --- |
| `CORE/injection/Inject.kt` | Gains `effect` and `argument` |
| `CORE/injection/Effect.kt` (new) | What the engine does with a callback's answer |
| `CORE/injection/CallbackSite.kt` (new) | Checks a callback against its target and builds the instructions for one site |
| `CORE/injection/InjectionEngine.kt` | Finds sites and hands them to `CallbackSite` |
| `CORE/injection/Patches.kt` (new) | Helpers for `@Modify` edits, from both `StyledControlPatches.kt` files |
| `CORE/mapping/RuntimeMappings.kt` | Gains `findField` and `findMethod` |
| `versions/1.21.10/src/main/resources/mappings/12110-hooks.srg` | Gains the names injectors spell out today |
| `.cache/hooks/tool/` | Throwaway comparison tools. Never committed |

---

### Task 1: Baseline

`.cache/hooks/tool/` already has `Dump.java` (applies a version's injectors to its client), `Verify.java` (makes the JVM link each patched class) and `check.sh <name>` (runs both, for both versions, and writes disassembly to `.cache/hooks/<name>/<version>.txt`). It takes about 10 seconds. If `.cache/` was cleared, recreate them from those descriptions.

**Interfaces:**
- Produces: `sh .cache/hooks/tool/check.sh <name>`, and the folder `.cache/hooks/before/`.

- [x] **Step 1:** Run the checkpoint on the untouched branch.
- [x] **Step 2:** Delete `.cache/hooks/before/` and run `sh .cache/hooks/tool/check.sh before`. Expected: `45 checked, 0 failed` for 1.8.9 and `41 checked, 0 failed` for 1.21.10.
- [x] **Step 3:** Prove the check can fail. In a copy of one patched class, use ASM to replace a callback's `ALOAD` with `ILOAD`, then run `Verify.java` on it. Expected: `1 failed`, with a `VerifyError`. Delete the copy.

---

### Task 2: Engine forms

**Files:**
- Create: `CORE/injection/Effect.kt`, `CORE/injection/CallbackSite.kt`
- Modify: `CORE/injection/Inject.kt`, `CORE/injection/InjectionEngine.kt`
- Check: `.cache/hooks/tool/EngineProbe.java`

**Interfaces:**
- Produces:

```kotlin
enum class Effect { NOTIFY, SKIP, REPLACE_ARGUMENT, REPLACE_RESULT }

annotation class Inject(
	val name: String,
	val desc: String = "()V",
	val at: At,
	val effect: Effect = Effect.NOTIFY,
	val argument: Int = 0,
)
```

| Effect | Allowed at | Callback returns | Result |
| --- | --- | --- | --- |
| `NOTIFY` | `HEAD`, `RETURN`, `INVOKE` | `Unit` | None |
| `SKIP` | `HEAD` of a `void` method | `Boolean` | `true` returns from the target |
| `REPLACE_ARGUMENT` | `HEAD` | The type of argument number `argument`, counted from 1 | Stored in that argument |
| `REPLACE_RESULT` | `RETURN` of a non-`void` method | The target's return type | Returned instead |

**Parameters.** A callback with no parameters works as today. Otherwise it takes, in order: the current result (`REPLACE_RESULT` only), the receiver (instance targets only), then as many of the target's arguments as it declares, from the first. `INVOKE` callbacks still take none.

**Types.** Primitives match exactly. A reference is `Object`, or the same descriptor as the target's. When a replacement is declared as `Object`, cast it to the type in the target method's own descriptor.

- [x] **Step 1: Write the probe.** It defines a plain `Target` class and Java injectors for it, applies the engine, loads the result and asserts:

```java
check(notified.equals(List.of(target, 7L, 2, "x")), "long keeps later arguments in place");
check(staticNotified.equals(List.of(3, "y")), "static target has no receiver");
check(target.skipped == 0, "SKIP true returns early");
check(target.notSkipped == 1, "SKIP false runs the body");
check(target.echo("a").equals("replaced"), "REPLACE_ARGUMENT");
check(target.pick(true).equals("early!") && target.pick(false).equals("late!"), "REPLACE_RESULT at every return");
check(Arrays.equals(engine.apply("Target", once), once), "applying twice changes nothing");
fails("wrong parameter type", "Callbacks.wrongType", "Target.take");
fails("too many parameters", "Callbacks.tooMany", "Target.take");
fails("SKIP on a non-void method", "Callbacks.skipsValue", "Target.echo");
fails("SKIP on a method that starts with a frame", "Callbacks.skipsLoop", "Target.loop");
fails("argument out of range", "Callbacks.noSuchArgument", "Target.echo");
```

`fails` asserts that `apply` throws and that the exception's cause mentions both names. `Target.loop` starts with a loop head, so its first real node is a frame. `echo` takes and returns a `String`, while its callback declares `Object`, which covers the cast.

- [x] **Step 2:** Run it against the 1.21.10 `named-all` JAR. Expected: it does not compile, because `effect` is missing.
- [x] **Step 3: Implement.** `CallbackSite` holds the callback, target method and `Inject`. Its constructor makes every check above, and `fun instructions(): InsnList` builds one site.
  - Take local slots from `Type.getArgumentsAndReturnSizes` or `Type.size`, never from the argument's position.
  - `SKIP` uses `returnIf`. Write it in `Patches.kt` now: Task 3 moves the rest there.
  - The already-applied check compares owner, name and the callback's own descriptor, not `"()V"`.
  - Only static callbacks may take parameters. Leave the existing instance injector path alone.
- [x] **Step 4:** Rebuild and rerun the probe. Expected: `12 checks passed`.
- [x] **Step 5:** Run the checkpoint and `check.sh engine`. Expected: both `.txt` files are identical to `before`.

---

### Task 3: Shared helpers and mapped names

**Files:**
- Modify: `CORE/injection/Patches.kt`, `CORE/mapping/RuntimeMappings.kt`, both `injector/StyledControlPatches.kt`, `Minecraft189Controls.kt`, `Minecraft12110Controls.kt`, `12110-hooks.srg`, and the eight injectors below

**Interfaces:**
- Produces, in `Patches.kt`:

```kotlin
fun returnIf(condition: InsnList.() -> Unit): InsnList
fun MethodNode.requireInstructionFirst(description: String = name)
fun MethodNode.callsTo(symbols: RuntimeMappings, owner: String, name: String, desc: String, expected: Int? = null): List<MethodInsnNode>
fun MethodNode.redirect(calls: List<MethodInsnNode>, replacement: MethodInsnNode, extraArguments: InsnList.() -> Unit = {})
```

- Produces, in `RuntimeMappings`: `fun findField(owner: String, name: String): Field` and `fun findMethod(owner: String, name: String, desc: String, vararg parameters: Class<*>): Method`. Both make the member accessible.

- [x] **Step 1:** Move the helpers and delete both copies. `callsTo` compares name and descriptor but not owner, as now, because calls may name a subclass.
- [x] **Step 2:** Reduce each version's `field` and `method` functions to one call to `findField` and `findMethod`, so their callers do not change. 1.8.9 keeps `RuntimeMappings.configured(ArtemisClient.mappings)`, and 1.21.10 keeps `hookSymbols`.
- [x] **Step 3:** Add these to `12110-hooks.srg`. All were read from Mojang's 1.21.10 mappings:

```text
CL: gad net/minecraft/client/Options
CL: gjx net/minecraft/client/gui/render/GuiRenderer
CL: bes net/minecraft/util/FormattedCharSequence
FD: gad/y net/minecraft/client/Options/keyShift
FD: gad/z net/minecraft/client/Options/keySprint
FD: gaa/r net/minecraft/client/MouseHandler/accumulatedDX
FD: gaa/s net/minecraft/client/MouseHandler/accumulatedDY
MD: fzx/f ()Z net/minecraft/client/KeyMapping/isDown ()Z
MD: fzz/S ()Z net/minecraft/client/Minecraft/renderNames ()Z
MD: fzz/au ()Lcdv; net/minecraft/client/Minecraft/getCameraEntity ()Lnet/minecraft/world/entity/Entity;
MD: hnx/a (Lcdv;D)Z net/minecraft/client/renderer/entity/EntityRenderer/shouldShowName (Lnet/minecraft/world/entity/Entity;D)Z
MD: hnx/b (Lcdv;F)Lhuk; net/minecraft/client/renderer/entity/EntityRenderer/createRenderState (Lnet/minecraft/world/entity/Entity;F)Lnet/minecraft/client/renderer/entity/state/EntityRenderState;
MD: gjx/a (Lcom/mojang/blaze3d/buffers/GpuBufferSlice;)V net/minecraft/client/gui/render/GuiRenderer/render (Lcom/mojang/blaze3d/buffers/GpuBufferSlice;)V
MD: gdd/a (Lgda;Ljava/lang/String;IIIZ)V net/minecraft/client/gui/GuiGraphics/drawString (Lnet/minecraft/client/gui/Font;Ljava/lang/String;IIIZ)V
MD: gdd/b (Lgda;Lbes;III)V net/minecraft/client/gui/GuiGraphics/drawString (Lnet/minecraft/client/gui/Font;Lnet/minecraft/util/FormattedCharSequence;III)V
MD: gdd/a (Lgda;Lbes;IIIZ)V net/minecraft/client/gui/GuiGraphics/drawString (Lnet/minecraft/client/gui/Font;Lnet/minecraft/util/FormattedCharSequence;IIIZ)V
MD: gdd/b (Lgda;Lxx;III)V net/minecraft/client/gui/GuiGraphics/drawString (Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;III)V
MD: gdd/a (Lgda;Lxx;IIIZ)V net/minecraft/client/gui/GuiGraphics/drawString (Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;IIIZ)V
```

- [x] **Step 4:** Replace the obfuscated literals with `hookSymbols` lookups in `KeyboardInput`, `InventoryScreen`, `NameTagStorage`, `LivingEntityRenderer`, `EntityRenderer`, `GameRenderer`, `ChatComponent` and `MouseHandler`. `ChatComponent` still patches only the `FormattedCharSequence` and `Component` overloads.
- [x] **Step 5:** Search the 1.21.10 injectors for quoted two- to four-letter lowercase names and `(L…;` descriptors without a slash. Expected: no obfuscated name is left.
- [x] **Step 6:** Run the checkpoint and `check.sh helpers`. Expected: both `.txt` files are identical to `before`.

---

### Task 4: Convert 1.21.10

**Files:**
- Modify: the injectors below, and `V12110/injector/StyledControlPatches.kt`

**Interfaces:**
- Consumes: `Inject` and `Effect` from Task 2.

Replace each `@Modify` edit with an annotated callback. Every callback on an instance method now takes the receiver first, so it can take one it ignores.

| Target | Callback | Effect, at |
| --- | --- | --- |
| `KeyboardHandler.keyPress` | `dropsRepeat(handler, window: Long, action: Int, event)` | `SKIP`, `HEAD` |
| `KeyboardHandler.keyPress` | `keyPress(handler, window: Long, action: Int, event)` | `NOTIFY`, `HEAD` |
| `MouseHandler.onButton` | `mouseButton(handler, window: Long, info, action: Int)` | `NOTIFY`, `HEAD` |
| `LivingEntity.jumpFromGround` | `jump(entity)` | `NOTIFY`, `HEAD` |
| `MultiPlayerGameMode.attack` | `attack(mode, attacker, victim)`. The order swaps: the event still gets `(victim, attacker)` | `NOTIFY`, `HEAD` |
| `AbstractContainerScreen.removed` | `containerClosed(screen)` | `NOTIFY`, `HEAD` |
| `NameTagFeatureRenderer.render` | `nametagsRender(renderer, collection, buffers, font)` | `NOTIFY`, `HEAD` |
| `NameTagFeatureRenderer$Storage.clear` | `nametagsCleared(storage)` | `NOTIFY`, `HEAD` |
| `LevelRenderer.extractVisibleEntities` | `cullingBeginFrame(renderer, camera)` | `NOTIFY`, `HEAD` |
| `LevelRenderer.extractVisibleBlockEntities` | `cullingEndFrame()` | `NOTIFY`, `RETURN` |
| `TabNavigationBar.render` | `drawBar(bar, graphics)`. The line redirect stays a `@Modify` | `NOTIFY`, `HEAD` |
| `CommandSuggestions$SuggestionsList.render` | `drawPopup(popup, graphics)`. The redirects stay a `@Modify` | `NOTIFY`, `HEAD` |
| `AbstractButton`, `AbstractSliderButton`, `LockIconButton`, `PageButton`, `TabButton`: `renderWidget` | `draw…(widget, graphics)`, as now | `SKIP`, `HEAD` |
| `Button.onPress` | `holdStarted(button, input)` | `SKIP`, `HEAD` |
| `AbstractSelectionList.renderSelection` | `drawSelection(list, graphics, entry, color: Int)` | `SKIP`, `HEAD` |
| `TooltipRenderUtil.renderTooltipBackground` (static) | `drawTooltip(graphics, x, y, width, height, style)`, as now | `SKIP`, `HEAD` |
| `Minecraft.setScreen` | `replaceScreen(game, screen): Any?` | `REPLACE_ARGUMENT` 1, `HEAD` |
| `OnlineServerEntry`, `NetworkServerEntry`: `mouseClicked` | `playClicked(entry, event, doubleClick: Boolean)`, as now | `REPLACE_ARGUMENT` 2, `HEAD` |
| `EntityRenderDispatcher.shouldRender` | `cullingEntityVisible(vanilla: Boolean, dispatcher, entity)` | `REPLACE_RESULT`, `RETURN` |

These look simple but stay `@Modify`: `BlockEntityRenderDispatcher` returns `null` early from a non-`void` method, `AbstractClientPlayer.getSkin` has no live receiver at its return, and `MouseHandler.turnPlayer` reads fields.

- [x] **Step 1:** Convert the table. Delete `drawFirst` and `playOnClick`.
- [x] **Step 2:** Run the checkpoint and `check.sh convert12110`. Expected: `41 checked, 0 failed`.
- [x] **Step 3:** Compare `before/1.21.10.txt` with `convert12110/1.21.10.txt`. Allowed differences: the callbacks above gain a receiver or change argument order, and constant pool numbers and offsets move. Anything else is a fault. The 1.8.9 file is identical.
- [x] **Step 4:** In `KeyboardHandler.keyPress`, confirm that `keyPress` is called before `dropsRepeat`. Each callback is inserted at the start in name order, so the last name runs first.

---

### Task 5: Convert 1.8.9

**Files:**
- Modify: the injectors below, and `V189/injector/StyledControlPatches.kt`

| Target | Callback | Effect, at |
| --- | --- | --- |
| `GuiContainer.onGuiClosed` | `onClose(screen)` | `NOTIFY`, `HEAD` |
| `Entity.hitByEntity` | `onHitByEntity(victim, attacker)` | `NOTIFY`, `HEAD` |
| `RenderChunk.deleteGlResources` | `deleteRegionSection(chunk)` | `NOTIFY`, `HEAD` |
| `RenderGlobal.renderEntities` | `cullingBeforeEntities(renderGlobal, viewer, camera, partialTicks: Float)` | `NOTIFY`, `HEAD` |
| `RenderGlobal.loadRenderers`, `setWorldAndLoadRenderers` | `releaseOnReload()`, `releaseOnWorldChange()`, replacing `releaseCachedClouds` | `NOTIFY`, `HEAD` |
| `EntityLivingBase.jump` | `onJump(entity)` | `NOTIFY`, `RETURN` |
| `MouseHelper.mouseXYChange` | `captureMotion(helper)` | `NOTIFY`, `RETURN` |
| `GuiControls.drawScreen` | `drawPendingTooltip(screen, mouseX: Int, mouseY: Int)` | `NOTIFY`, `RETURN` |
| `GuiScreen.drawHoveringText` | `drawTooltip(screen, lines, mouseX: Int, mouseY: Int)` | `SKIP`, `HEAD` |
| `GuiButtonLanguage`, `GuiLockIconButton`: `drawButton` | `drawIcon(button, minecraft, mouseX: Int, mouseY: Int)` | `SKIP`, `HEAD` |
| `GuiScreenBook$NextPageButton.drawButton` | `drawPage(button, minecraft, mouseX: Int, mouseY: Int)` | `SKIP`, `HEAD` |
| `GuiMultiplayer.handleMouseInput` | `playClicked(screen)` | `SKIP`, `HEAD` |
| `GuiMultiplayer.actionPerformed` | `holdStarted(screen, button)` | `SKIP`, `HEAD` |
| `GuiIngameMenu.actionPerformed` | `openModules(screen, button)` | `SKIP`, `HEAD` |
| `TileEntityRendererDispatcher.renderTileEntity` | `cullingBlockEntityCulled(dispatcher, blockEntity)` | `SKIP`, `HEAD` |
| `GlStateManager.blendFunc` (static) | `redirectBlendFunc(source: Int, destination: Int)`, as now | `SKIP`, `HEAD` |
| `Minecraft.displayGuiScreen` | `replaceScreen(game, screen): Any?` | `REPLACE_ARGUMENT` 1, `HEAD` |
| `RenderManager.shouldRender` | `cullingEntityVisible(vanilla: Boolean, manager, entity)` | `REPLACE_RESULT`, `RETURN` |
| `AbstractClientPlayer.getLocationCape` | `capeTexture(vanilla, player): Any?`, as now | `REPLACE_RESULT`, `RETURN` |
| `AbstractResourcePack.getPackImage` | `scalePackImage(image: BufferedImage?): BufferedImage?`, as now | `REPLACE_RESULT`, `RETURN` |

`EffectRenderer`'s start-of-pass call stays with its `@Modify`, which patches the same two methods. Leave every other 1.8.9 edit alone.

- [x] **Step 1:** Convert the table. Delete `drawIconFirst`.
- [x] **Step 2:** Run the checkpoint and `check.sh convert189`. Expected: `45 checked, 0 failed`.
- [x] **Step 3:** Compare with `before/1.8.9.txt` under the same rules as Task 4. The renamed cloud callbacks are also expected. The 1.21.10 file is identical to `convert12110`.

---

### Task 6: Game check and docs

**Files:**
- Modify: `docs/ARCHITECTURE.md` (Hooks), `docs/MULTIVERSION.md`, `docs/VALIDATION.md`

Use copied game folders under `.cache/hooks/`, never the real `.minecraft`. Save logs and screenshots there, restore settings and quit cleanly.

- [x] **Step 1: Both versions.** Start to the title screen and enter a world. The log has no `VerifyError`, `Could not apply` or `[Artemis]` line. Then check:
  - Buttons, sliders, icons, tooltips and the server list are styled. Styled menus off gives Minecraft's own.
  - The worlds screen opens in place of Minecraft's, and Back works.
  - Jump tile, CPS and reach respond. An Ender Chest's contents show after it closes.
  - A click on a selected server's play button joins once. Deleting a server needs the full hold.
  - Entity culling on and off, with block entities in view.
- [x] **Step 2: 1.21.10 only.** Hold a key to delete a server, and confirm the repeats do nothing after it finishes. Command completion and tabs draw.
- [x] **Step 3: 1.8.9 only.** The modules button opens the catalogue. Clouds follow a world change. A custom cape shows.
- [x] **Step 4: Docs.** In ARCHITECTURE, replace "calls a no-argument static callback at a site" with the effect table and the parameter rule, and say that callbacks at one method's start run in reverse name order. In MULTIVERSION, remove the statement that `turnPlayer` uses runtime names directly. In VALIDATION, record what was and was not checked.
- [x] **Step 5:** Run the checkpoint once more, then `graphify update .`. Report injector lines before and after for both versions.
