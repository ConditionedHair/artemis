# Shared Hook Points, Stage 2 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** On 1.21.10, two hooks replace nine injectors, taking patched classes from 41 to 34, with no change the player can see.

**Architecture:** One hook wraps the `renderWidget` call in `AbstractWidget.render`. It draws four kinds of widget itself and records which widget is being drawn. The other sits at the start of `GuiGraphics.blitSprite` and replaces sprites by name. `core` owns the table from sprite name to drawing.

**Tech Stack:** Kotlin, ASM 9.11.1, Gradle. Java 21 or later runs 1.21.10.

**Spec:** [2026-12-24-shared-hook-points-design.md](../specs/2026-12-24-shared-hook-points-design.md), section "Shared hook points on 1.21.10". Stage 1 is [pull request 8](https://github.com/ConditionedHair/artemis/pull/8).

`CORE` and `V12110` stand for `core/src/main/kotlin/com/github/conditioner/artemis` and `versions/1.21.10/src/main/kotlin/com/github/conditioner/artemis/platform/minecraft12110`. `SRG` is `versions/1.21.10/src/main/resources/mappings/12110-hooks.srg`.

## Global Constraints

- Work on a new branch in its own worktree, from `main` once pull request 8 merges, or stacked on its branch until then.
- No code comments. No unit tests. No commits unless the user asks. Never touch the user's `ModRegistry.kt` or `AGENTS.md` edits.
- 1.8.9 does not change: its patched bytecode stays identical.
- Injector callbacks use only `Any`, primitives and JDK types. `core` compiles without Minecraft or LWJGL.
- `AbstractButton` and `AbstractSliderButton` keep their injectors. Some subclasses do more work after `super.renderWidget`.
- Any styling failure falls back to Minecraft's own drawing, through `ControlStyle.attempt`.
- Median frame time rises by at most 0.5 ms.
- `versions/1.21.10` ends with fewer lines than the 3,839 it has now.
- Run the game only in copied game folders, never in `.minecraft`.
- **Checkpoint**, for every task: `sh .cache/hooks/tool/checkpoint.sh <name> before2`. It runs `formatKotlin`, `build` and `patchedClient`, makes a JVM link every patched class, writes the disassembly to `.cache/hooks/<name>/` and compares it with `before2`.

## Review Focus

1. **A widget draws other widgets inside itself:** lists do this. After a child is drawn, the scrollbar must still see the list as the current widget. (Task 3)
2. **A sprite Artemis does not style:** hotbar, hearts, container screens and multi-line text fields share this call, so they must look the same and cost almost nothing. (Tasks 2 and 4)
3. **An item brings its own tooltip frame:** both its background and its frame stay. (Tasks 2 and 4)
4. **Drawing fails halfway:** if the tooltip background fails, Minecraft must draw the background and the frame, not one of them. (Task 4)
5. **Dragging Render Distance:** the option applies 600 ms after the last change, inside `renderWidget`, so that call must still run. (Task 5)

## What was checked in Minecraft 1.21.10

These come from the named client's bytecode. Do not derive them again.

- `AbstractWidget.render` is final. It sets `isHovered`, calls `renderWidget` once, then refreshes the tooltip.
- Only `Checkbox` (for its text) and the Realms invites screen (for plain text) call another widget's `renderWidget` without `render`. Neither draws a styled sprite there.
- `PageButton`, `LockIconButton`, `TabButton` and `Checkbox` have no subclasses. `CenteredIcon` has one, the Realms `NotificationButton`, which draws a badge after `super.renderWidget`. It never uses the language or accessibility icon, so the hook leaves it alone.
- `renderScrollbar` is only called from the scroll area's own `renderWidget`.
- `blitSprite(RenderPipeline, ResourceLocation, IIII)` and the version with a float alpha both call the `IIIII` version, so one hook sees every sprite styled today.
- Each styled sprite name is used by one class, except `widget/text_field` and `widget/text_field_highlighted`, which `AbstractTextAreaWidget` also draws.
- `renderTooltipBackground` draws background then frame, both at `x - 12, y - 12` and 24 larger than the tooltip. Today's panel is at `x - 4, y - 4` and 8 larger, so it is the sprite's area inset by 8 on each side.

## Files

| File | Change |
| --- | --- |
| `CORE/ui/control/MenuSprite.kt` (new) | The table from sprite name to what replaces it |
| `V12110/Minecraft12110Widgets.kt` (new) | The widgets being drawn, and what each hook does |
| `V12110/injector/AbstractWidgetInjector.kt` (new) | The widget hook |
| `V12110/injector/GuiGraphicsInjector.kt` (new) | The sprite hook |
| `V12110/Minecraft12110Controls.kt`, `V12110/Minecraft12110Lists.kt` | Drawing functions report success and lose their fallback copies |
| `V12110/injector/` | Delete the `LockIconButton`, `PageButton`, `TabButton`, `CenteredIcon`, `Checkbox`, `EditBox`, `AbstractScrollArea`, `PackEntry` and `TooltipRenderUtil` injectors |
| `V12110/injector/OnlineServerEntryInjector.kt`, `StyledControlPatches.kt` | Lose the sprite patch and its helpers |
| `V12110/injector/GameRendererInjector.kt` | Clears the widget stack each frame |
| `.cache/hooks/`, `.cache/game/` | Throwaway tools from stage 1. Never committed |

---

### Task 1: Baseline

The tools live in `.cache/hooks/` and `.cache/game/` of the stage 1 worktree. The main checkout's `.cache/hook-points/` has a copy without the game folders (`game/fix`) and JARs. Copy `hooks/` and `game/`, including `game/fix`, into the new worktree, with `.cache/minecraft/` and `.cache/vanilla12110/`, which the build and `check.sh` read. Then update the paths at the top of `game/run.sh`.

**Interfaces:**
- Produces: `.cache/hooks/before2/`, `.cache/game/before2/` (screenshots) and `.cache/game/before2.csv` (frame times).

- [x] **Step 1:** Run `sh .cache/hooks/tool/checkpoint.sh before2`. Expected: `45 checked, 0 failed` and `41 checked, 0 failed`.
- [x] **Step 2:** In the 1.21.10 game folders, set `panoramaScrollSpeed:0.0` in `options.txt`, so that title backgrounds hold still. Write `scripts/12110stage2.script` to take one screenshot of each: options, video, controls, key binds, language, packs with a row hovered, servers with a row selected, create world, social interactions, a page of a book, a create-world field with focus, the command block screen, creative inventory, anvil, beacon, a plain item tooltip in the inventory, and a tooltip of an item with the `tooltip_style` component.
- [x] **Step 3:** Run the script twice on the unchanged build and compare the two sets pixel by pixel. Expected: they differ only in things that move, such as a blinking caret or the title's splash text. List those areas in `.cache/game/before2/moving.txt`. Later comparisons ignore only those.
- [x] **Step 4:** Measure frame times with the probe's `measure` command, three alternating runs of 600 frames with Styled menus off and on, in a world with no screen and on Video Settings.

---

### Task 2: The sprite table

**Files:**
- Create: `CORE/ui/control/MenuSprite.kt`
- Check: `.cache/hooks/probe/SpriteProbe.java`, run by `.cache/hooks/probe/run.sh`

**Interfaces:**
- Consumes: `RowArrow` from `ListPainter.kt`.
- Produces:

```kotlin
sealed interface MenuSprite {
	data object Checkbox : MenuSprite
	data object Field : MenuSprite
	data object ScrollTrack : MenuSprite
	data object ScrollThumb : MenuSprite
	data object TooltipPanel : MenuSprite
	data object TooltipFrame : MenuSprite
	data class Arrow(val arrow: RowArrow, val hovered: Boolean) : MenuSprite
	data class Ping(val lit: Int, val failed: Boolean) : MenuSprite

	companion object {
		operator fun get(path: String): MenuSprite?
	}
}
```

- [x] **Step 1:** Write `SpriteProbe.java`. It checks that these 36 names, and no others from the client, have an entry:

| Names | Entry |
| --- | --- |
| `widget/checkbox`, `_selected`, `_highlighted`, `_selected_highlighted` | `Checkbox` |
| `widget/text_field`, `widget/text_field_highlighted` | `Field` |
| `widget/scroller_background` | `ScrollTrack` |
| `widget/scroller` | `ScrollThumb` |
| `tooltip/background` | `TooltipPanel` |
| `tooltip/frame` | `TooltipFrame` |
| `server_list/join`, `move_up`, `move_down`, each with and without `_highlighted` | `Arrow(JOIN_SERVER, SERVER_UP, SERVER_DOWN)` |
| `transferable_list/select`, `unselect`, `move_up`, `move_down`, each with and without `_highlighted` | `Arrow(PACK_ON, PACK_OFF, PACK_UP, PACK_DOWN)` |
| `server_list/ping_1` to `ping_5`, `server_list/pinging_1` to `pinging_5` | `Ping(1 to 5, failed = false)` |
| `server_list/unreachable`, `server_list/incompatible` | `Ping(0, failed = true)` |

  To cover "no others", read every distinct name under `assets/minecraft/textures/gui/sprites/` in `.cache/vanilla12110/client.jar`, and expect exactly 36 matches. Also expect `null` for `tooltip/custom_background`, `tooltip/custom_frame` and the empty string.
- [x] **Step 2:** Run it. Expected: it does not compile, because `MenuSprite` does not exist.
- [x] **Step 3:** Implement `MenuSprite` with one `HashMap<String, MenuSprite>` built once. A lookup allocates nothing.
- [x] **Step 4:** Run it again. Expected: every check passes with 36 matches.
- [x] **Step 5:** Checkpoint `sprites`. Expected: both versions identical to `before2`.

---

### Task 3: The widget hook

**Files:**
- Create: `V12110/Minecraft12110Widgets.kt`, `V12110/injector/AbstractWidgetInjector.kt`
- Modify: `V12110/Minecraft12110Controls.kt`, `V12110/injector/Injectors.kt`, `V12110/injector/GameRendererInjector.kt`, `SRG`
- Delete: the `LockIconButton`, `PageButton`, `TabButton` and `CenteredIcon` injectors

**Interfaces:**
- Consumes: `Minecraft12110Controls.drawLock`, `drawPage`, `drawTab` and `drawButton`, all `(widget: Any, graphics: Any): Boolean`.
- Produces, in `internal object Minecraft12110Widgets`:

```kotlin
val current: AbstractWidget?
fun begin(widget: Any, graphics: Any): Boolean
fun end()
fun startFrame()
```

- [x] **Step 1:** Add to `SRG`: `MD: gdn/b (Lgdd;IIF)V net/minecraft/client/gui/components/AbstractWidget/renderWidget (Lnet/minecraft/client/gui/GuiGraphics;IIF)V`.
- [x] **Step 2:** Implement `Minecraft12110Widgets` over an `ArrayDeque<AbstractWidget>`.
  - `begin` always pushes, then returns whether Artemis drew the widget: `LockIconButton` with `drawLock`, `PageButton` with `drawPage`, `TabButton` with `drawTab`, and a `SpriteIconButton.CenteredIcon` with a replaced icon with `drawButton`. Anything else returns `false`.
  - `end` pops, and accepts an empty stack. `startFrame` clears.
  - Replace `Minecraft12110Controls.replacesIcon` with `fun drawIcon(widget: Any, graphics: Any): Boolean`, which returns `false` when `iconShape` is `null` and otherwise calls `drawButton`. This keeps the mouse cursor request.
- [x] **Step 3:** Write `AbstractWidgetInjector` with `@Modify("render", RENDER_WIDGET_DESC)`. Find the one `renderWidget` call with `callsTo(..., expected = 1)`, and check that the five instructions before it load `this`, the graphics, both mouse positions and the partial tick. The result must be:

```text
aload_0, aload_1, invokestatic beginWidget(Object, Object)Z, ifne done
aload_0, aload_1, iload_2, iload_3, fload 4, invokevirtual renderWidget
done: F_SAME frame
invokestatic endWidget()V
```

- [x] **Step 4:** Call `Minecraft12110Widgets.startFrame()` first in `GameRendererInjector.render`. That runs once a frame, after every widget and before the flush.
- [x] **Step 5:** Delete the four injectors, their entries in `Injectors.kt`, and the names in `SRG` that nothing uses any more: classes `LockIconButton`, `SpriteIconButton$CenteredIcon` and `TabButton`, and `renderWidget` of those three and `PageButton`. Keep the `PageButton` class, which `isForward` needs.
- [x] **Step 6:** Checkpoint `widgets`. Expected: 1.8.9 identical. 1.21.10 says `38 checked, 0 failed`, and `diff.py` shows only the four classes gone and `AbstractWidget` added.
- [x] **Step 7:** Build the probe client and run `12110stage2.script`. Expected: pixel-identical to `before2` outside the moving areas.
- [x] **Step 8:** Prove nesting. In the probe build only, print `current` whenever `renderScrollbar` runs on the key binds screen, whose rows contain buttons. Expected: always the `KeyBindsList`.

---

### Task 4: The sprite hook

**Files:**
- Create: `V12110/injector/GuiGraphicsInjector.kt`
- Modify: `V12110/Minecraft12110Widgets.kt`, `V12110/Minecraft12110Controls.kt`, `V12110/Minecraft12110Lists.kt`, `V12110/injector/OnlineServerEntryInjector.kt`, `V12110/injector/StyledControlPatches.kt`, `V12110/injector/Injectors.kt`, `SRG`
- Delete: the `Checkbox`, `EditBox`, `AbstractScrollArea`, `PackEntry` and `TooltipRenderUtil` injectors

**Interfaces:**
- Consumes: `MenuSprite[path]` from Task 2 and `Minecraft12110Widgets.current` from Task 3.
- Produces:

```kotlin
@Inject("blitSprite", "(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/resources/ResourceLocation;IIIII)V", At("HEAD"), Effect.SKIP)
fun drawSprite(graphics: Any, pipeline: Any, sprite: Any, x: Int, y: Int, width: Int, height: Int): Boolean
```

  It calls `Minecraft12110Widgets.drawSprite(graphics: Any, sprite: Any, x: Int, y: Int, width: Int, height: Int): Boolean`.

- [x] **Step 1:** Implement `Minecraft12110Widgets.drawSprite`. Look the path up first, and return `false` at once when there is no entry or the namespace is not `minecraft`. Only then check `styled()`.

| Entry | Condition | Draws |
| --- | --- | --- |
| `Checkbox` | `current` is a `Checkbox` | `Control.Check`, in the sprite's area |
| `Field` | `current` is an `EditBox` | The well, as `drawFieldWell` does now |
| `ScrollTrack`, `ScrollThumb` | `current` is an `AbstractScrollArea` | `ListPainter.scrollTrack`, `scrollThumb` |
| `Arrow`, `Ping` | None | `ListPainter.arrow`, `ping`, at the sprite's corner |
| `TooltipPanel` | None | `ListPainter.panel`, in the sprite's area inset by 8. Remembers whether it was drawn |
| `TooltipFrame` | The last panel was drawn | Nothing, and returns `true`. Forgets the panel |

- [x] **Step 2:** Make the drawing functions in `Minecraft12110Controls` and `Minecraft12110Lists` return whether they drew, and remove their `blitSprite` fallbacks, the private `blit`, the name matching in `Minecraft12110Lists.drawSprite`, and constants nothing uses. Minecraft's own method body is the fallback now.
- [x] **Step 3:** Delete the five injectors and their entries in `Injectors.kt`. Remove `redirectSprites`, `SPRITE_DESC` and `SPRITE_CALLBACK_DESC`, and the sprite patch in `OnlineServerEntryInjector`, which keeps `beforePlay` and `playClicked`.
- [x] **Step 4:** Remove from `SRG` what nothing uses any more: classes `Checkbox`, `EditBox`, `TooltipRenderUtil` and `TransferableSelectionList$PackEntry`; the methods `renderWidget` of the first two, `isBordered`, `renderScrollbar`, `renderTooltipBackground` and `PackEntry.renderContent`; and the `IIII` `blitSprite`. Keep `AbstractScrollArea`, which `scrolling` needs.
- [x] **Step 5:** Checkpoint `sprite-hook`. Expected: 1.8.9 identical. 1.21.10 says `34 checked, 0 failed`. Against `before2`, nine classes are gone, `AbstractWidget` and `GuiGraphics` are new, and `OnlineServerEntry` differs only in its seven sprite calls.
- [x] **Step 6:** Run `12110stage2.script`. Expected: pixel-identical to `before2` outside the moving areas. Look at the multi-line field, the item with its own tooltip frame, and the container screens yourself as well.
- [x] **Step 7:** Force a failure in each hook, one run each. In the probe build only, throw inside the `attempt` block of `drawTab`, of the checkbox, and of the tooltip panel. Expected each time: one `[Artemis] Styled menus turned off` line, Minecraft's own drawing from that widget or sprite on, and, for the tooltip, both background and frame.

---

### Task 5: Behaviour, speed and docs

**Files:**
- Modify: `docs/MULTIVERSION.md`, `docs/ARCHITECTURE.md`, `docs/VALIDATION.md`, the spec's status line

- [x] **Step 1:** Rerun the stage 1 scripts `12110menus`, `12110play` and `12110world`. Expected: the same results as in `docs/VALIDATION.md`, including one connection per play click and deletion only after a full hold.
- [x] **Step 2:** On Video Settings, drag Render Distance and release. Expected: the shown value changes at once, and the option itself about 600 ms later. GUI scale is a click-through button in 1.21.10 and applies at once: click it too.
- [x] **Step 3:** Click and drag what the hooks now draw: a checkbox, a scrollbar thumb, both page arrows, each create-world tab, the difficulty lock, the language and accessibility buttons, a pack's arrows and a server's arrows. Expected: each does what it did before, and the thumb shows its dragging look.
- [x] **Step 4:** Repeat the frame times from Task 1. Expected: each median is at most 0.5 ms above `before2`, with Styled menus on and off. If the world run is over, replace the name lookup with a map keyed by the `ResourceLocation` instances and measure again.
- [x] **Step 5:** Count injectors and lines. Expected: 34 patched classes, and fewer than 3,839 lines of Kotlin in `versions/1.21.10/src`. If there are more lines, stop and tell the user: the design counts that as a failure.
- [x] **Step 6:** Update the docs.
  - `docs/MULTIVERSION.md`: replace the rows of the nine removed targets with the two hooks, why the two button classes keep their own, and that a new version should first check `AbstractWidget.render` and `blitSprite`.
  - `docs/ARCHITECTURE.md`: say that `MenuSprite` in `core` decides which sprite becomes which drawing.
  - `docs/VALIDATION.md`: add a row with what was and was not checked. Realms buttons need an account, so list them as not checked unless one was used.
  - The spec's status line: link this plan.
- [x] **Step 7:** Confirm that no probe is left in the sources, run the checkpoint once more as `stage2`, and run `graphify update .`.
