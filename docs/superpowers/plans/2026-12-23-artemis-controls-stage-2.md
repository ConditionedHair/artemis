# Artemis Controls, Stage 2 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Draw Minecraft's lists, scrollbars, tabs, page arrows, tooltips and command completion in the Artemis style on 1.8.9 and 1.21.10, put a play button on the selected world or server, and replace the delete confirmation with a one-second hold.

**Architecture:** `core` owns every shape, the row geometry and the hold timer. Each version redirects Minecraft's own draw calls to an adapter, which reports facts and falls back to the original call. Minecraft keeps layout, input, focus, sounds and narration. Only two things add behaviour: the play button and the hold.

**Tech Stack:** Kotlin, ASM through Artemis's `InjectionEngine`, LWJGL 2 on 1.8.9, `GuiGraphics` on 1.21.10.

**Spec:** [2026-12-23-artemis-controls-design.md](../specs/2026-12-23-artemis-controls-design.md), "Where stage 2 differs from the canvas" included. Visual reference: the Lists artboard linked there.

## Global Constraints

- No comments in code of any kind. Rationale goes in `docs/`.
- No commits, pushes, tags or PRs unless the user asks in that message. Tasks end at a checkpoint.
- No unit tests. Verify with the build, `patchedClient`, the preview sheet and native runs.
- `ModRegistry.kt` has the user's uncommitted edit. Do not touch it.
- Build on a new branch from freshly fetched `origin/main`.
- `core` compiles without Minecraft or LWJGL and never branches on the version.
- Injector callbacks are `@JvmStatic` and use only `Any` and primitives. Edits are named `patch<Method>`, are idempotent, and assert the call counts listed here. A new branch target needs its own `F_SAME` frame.
- Every redirect goes through `ControlStyle.attempt`. When it returns false, or the sprite is not one listed here, the callback makes the original call.
- Container screens keep Minecraft's drawing: `styled()` already returns false there.
- At most 0.5 ms added to the median frame on any changed screen.
- Delete only throwaway worlds and servers, in copied game folders under `.cache/controls/runs/`. Never point a test run at the real `.minecraft`.
- Evidence and long logs go in `.cache/controls/stage2/`.

`CORE` is `core/src/main/kotlin/com/github/conditioner/artemis`. `V189` and `V12110` are each version's `src/main/kotlin/com/github/conditioner/artemis/platform/minecraft189` or `minecraft12110`.

## Review Focus

1. **The game freezes while Delete is held:** the freeze must not count as holding, so nothing is deleted early. (Tasks 1 and 5)
2. **Enter is still down when a keyboard hold finishes on 1.21.10:** the server screen focuses its first row again, so a key repeat would join that server. Repeats of the held key are dropped until it is released. (Task 5)
3. **A click lands where the play button would be on a row that is not selected:** it selects the row and never starts it. (Tasks 2 and 3)
4. **The selected row has a long name, a two-line server message or a 1.21.10 warning icon:** nothing runs under the play button, and an unplayable world shows no button. (Tasks 2 and 3)
5. **A list row is half scrolled out of view:** its play button, arrows and highlight are cut at the list edge, and the hidden part cannot be clicked. (Tasks 2 and 3)

## Files

| File | Responsibility |
| --- | --- |
| Create `CORE/ui/control/ListPainter.kt` | Row highlight, play button, arrows, scrollbar thumb, ping, tabs, page arrows, panels |
| Create `CORE/ui/control/RowLayout.kt` | Where the play button sits and how much space it takes |
| Create `CORE/ui/control/HoldToConfirm.kt` | The hold: timing, cancelling, labels |
| Modify `CORE/ui/control/Control.kt`, `ControlPainter.kt` | `Control.Hold`; share `surface` with `ListPainter` |
| Modify `CORE/ui/retained/Glyph.kt` | `PLAY`, `UP` and `DOWN` glyphs |
| Create `V189/Minecraft189Lists.kt`, `V12110/Minecraft12110Lists.kt` | Describe rows, bars and panels; own the play click |
| Create `V189/Minecraft189Deletion.kt`, `V12110/Minecraft12110Deletion.kt` | Start, check and finish a hold |
| Create `V189/injector/GuiSlotInjector.kt`, `GuiListExtendedInjector.kt`, `WorldListInjector.kt`, `ServerListEntryInjector.kt`, `ResourcePackListEntryInjector.kt`, `NextPageButtonInjector.kt`, `GuiSelectWorldInjector.kt`, `GuiMultiplayerInjector.kt` | 1.8.9 hooks |
| Modify `V189/injector/GuiScreenInjector.kt` | Tooltip hook |
| Create `V12110/injector/AbstractScrollAreaInjector.kt`, `AbstractSelectionListInjector.kt`, `WorldListEntryInjector.kt`, `OnlineServerEntryInjector.kt`, `NetworkServerEntryInjector.kt`, `PackEntryInjector.kt`, `TabButtonInjector.kt`, `TabNavigationBarInjector.kt`, `TooltipRenderUtilInjector.kt`, `SuggestionsListInjector.kt`, `CommandSuggestionsInjector.kt`, `PageButtonInjector.kt`, `ButtonInjector.kt` | 1.21.10 hooks |
| Modify `V12110/injector/KeyboardHandlerInjector.kt` | Drop repeats of the held key |
| Modify `Minecraft189Controls.kt`, `Minecraft12110Controls.kt` | Draw the Delete button as `Control.Hold` |
| Modify both `Injectors.kt` and `StyledControlPatches.kt`, `versions/1.21.10/src/main/resources/mappings/12110-hooks.srg` | Registration, a shared call-redirect helper, names |
| Modify `docs/UI.md`, `MULTIVERSION.md`, `ARCHITECTURE.md`, `VALIDATION.md` | Documentation |

---

### Task 1: Shapes, row layout and the hold in core

**Files:** every `CORE` file above, and `.cache/controls/preview/ControlSheet.java`.

**Interfaces, produced:**

```kotlin
data class Area(val x: Double, val y: Double, val width: Double, val height: Double) {
	fun contains(pointX: Double, pointY: Double): Boolean
}

object RowLayout {
	const val RESERVED = 29
	fun play(row: Area): Area
	fun playClicked(row: Area, list: Area, x: Double, y: Double): Boolean
}

enum class RowArrow { JOIN, SELECT, UNSELECT, UP, DOWN }

object ListPainter {
	fun selection(renderer: GuiRenderer, row: Area, focused: Boolean)
	fun play(renderer: GuiRenderer, row: Area, hovered: Boolean)
	fun arrow(renderer: GuiRenderer, picture: Area, arrow: RowArrow, hovered: Boolean)
	fun scrollTrack(renderer: GuiRenderer, bar: Area)
	fun scrollThumb(renderer: GuiRenderer, bar: Area, dragging: Boolean)
	fun ping(renderer: GuiRenderer, x: Double, y: Double, lit: Int, failed: Boolean)
	fun tab(renderer: GuiRenderer, widget: Any, box: ControlBox, label: String, selected: Boolean)
	fun tabLine(renderer: GuiRenderer, x: Double, y: Double, width: Double)
	fun page(renderer: GuiRenderer, widget: Any, box: ControlBox, forward: Boolean)
	fun panel(renderer: GuiRenderer, area: Area)
	fun completionRow(renderer: GuiRenderer, area: Area)
}

class Hold(val label: String, val progress: Double) : Control

object HoldToConfirm {
	val holding: Boolean
	fun begin(widget: Any, target: Any, held: () -> Boolean, currentTarget: () -> Any?, confirm: () -> Unit)
	fun control(widget: Any, label: String, hovered: Boolean): Control
	fun tick()
}
```

- [ ] **Step 1: Add the glyphs.** `PLAY` is a filled triangle. `UP` and `DOWN` are `CHEVRON` turned a quarter. Left and right reuse `BACK` and `CHEVRON`.

- [ ] **Step 2: Write `RowLayout`.** The play button is 20 × 20, 7 from the row's right edge and vertically centred. `playClicked` is true only when the point is inside both the button and `list`. Expected: for a 270 × 36 row at (0, 0), `play` is (243, 8, 20, 20).

- [ ] **Step 3: Write `ListPainter`.** Sizes are GUI units:

| Part | Values |
| --- | --- |
| Selection | radius 6, fill `cardOn`, border `cardOnBorder`, or `accent` when focused |
| Play | radius `Theme.CONTROL_RADIUS`, fill `accent`, `#D6CCFF` on hover, `PLAY` 10 across in `accentInk` |
| Arrow | 12-unit glyph on a `surface` disc at 80% opacity, in `text`, or `accent` on hover. `JOIN` centres `PLAY`. `SELECT` points right, centred, because the whole picture is its click area. `UNSELECT` points left, centred in the left half. `UP` is top right, `DOWN` bottom right |
| Scrollbar | track `#15151B`; thumb 3 wide, centred in Minecraft's 6, radius 1.5, `#5A5770`, `accent` while dragged |
| Ping | in Minecraft's 10 × 8: five bars 1.2 wide, 1 apart, 2.5 to 8 high; lit `accent`, unlit `disabled`. Failed: no lit bars and a `danger` cross |
| Tab | label scale 0.8, `text` when selected, else `muted`, `text` on hover; 1.5-high `accent` bar at the bottom when selected; stage 1's focus ring |
| Tab line | 0.5 high in `line` |
| Page arrow | `Control.Icon` with `BACK` or `CHEVRON` through `ControlPainter.draw` |
| Panel | radius 5, fill `ink`, border `cardOnBorder` |
| Completion row | radius 3, fill `cardOn` |

- [ ] **Step 4: Write `Control.Hold`.** It looks like a DANGER button at rest, without the hover inversion once progress is above 0. A `#8E3440` fill grows from the left, clipped to the button's rounded shape, and the label turns `#EDEBF5`.

- [ ] **Step 5: Write `HoldToConfirm`.** It runs on `Motion.now()` and allows one hold at a time.
  - `control` is called once per drawn frame. Each call adds the time since the last one, **at most 50 ms**, so a frozen frame cannot finish a hold. Full is 1000 ms.
  - It only marks the hold as complete. `tick`, driven by `TickEvent`, calls `confirm` once, so nothing is deleted in the middle of drawing.
  - `control` and `tick` both cancel when `held()` is false, when `currentTarget()` no longer equals `target`, or when `ControlStyle.active` is false. `tick` checks again right before `confirm`.
  - After a cancel, the fill drains linearly in 160 ms. With Reduce motion it empties at once, but the fill still grows, because it shows time and not decoration.
  - Label: Minecraft's own text at rest, `Keep holding` during a hold, and `Hold to delete` after a hold was released early, until the pointer leaves.

- [ ] **Step 6: Extend the preview sheet and check it.** Add every part above in every state, on dark and on book-paper backgrounds, with holds at 0, 50 and 100%. Drive the sheet's fake clock through these cases and print the results:

| Case | Expected |
| --- | --- |
| 60 frames of 16 ms, then `tick` | not confirmed |
| 63 frames of 16 ms, then `tick` twice | confirmed exactly once |
| one 5000 ms frame, then `tick` | not confirmed, progress 0.05 |
| target changes at 900 ms | cancelled |
| released on the frame it completes, before `tick` | not confirmed |

Run: `.cache/controls/preview/run.sh`. Expected: all five lines pass, and the picture matches the Lists artboard except for the listed differences.

- [ ] **Checkpoint:** `./gradlew formatKotlin :core:build` passes.

### Task 2: 1.8.9 lists, tooltips and book arrows

**Files:** the `V189` files above, except `Minecraft189Deletion.kt`.

**Interfaces:** consumes `ListPainter`, `RowLayout` and `ControlStyle`. Produces `Minecraft189Lists.drawnPlay(screen: Any, x: Int, y: Int): Int?`, the slot whose play button is under the pointer.

| Target | Expected in bytecode | Edit |
| --- | --- | --- |
| `GuiSlot.drawScreen(IIF)V` | one `func_148135_f()I`, stored next | Callback after the call draws the bar and returns 0, so Minecraft skips its own |
| `GuiSlot.drawSelectionBox(IIII)V` | one `isSelected(I)Z`, then `IFEQ`; one `drawSlot(IIIIII)V` | Callback on the boolean draws the highlight and returns false. A second callback after `drawSlot` draws the play button |
| `GuiListExtended.drawSlot(IIIIII)V` | one `getListWidth()I` | Subtract `RESERVED` for the selected row of `ServerSelectionList` only |
| `GuiSelectWorld$List.drawSlot(IIIIII)V` | three `drawString(FontRenderer, String, III)V` | Shorten the selected row's text to the space left |
| `ServerListEntryNormal.drawEntry(IIIIIIIZ)V` | seven `drawModalRectWithCustomSizedTexture(IIFFIIFF)V` | Redirect. 10 × 8 is ping (`u` 10 is the pinging animation). 32 × 32: `u` 0 join, 96 up, 64 down; `v` 32 is hovered |
| `ResourcePackListEntry.drawEntry(IIIIIIIZ)V` | nine of the same | Redirect. The first is the pack picture and passes through. `u` 0 select, 32 unselect, 96 up, 64 down |
| `GuiSelectWorld` and `GuiMultiplayer.handleMouseInput()V` | first instruction is not a frame | `returnIf` the play button took the click |
| `GuiScreen.drawHoveringText(List, II)V` | first instruction is not a frame | `returnIf` the styled tooltip was drawn |
| `GuiScreenBook$NextPageButton.drawButton` | first instruction is not a frame | `returnIf` drawn; do nothing when `visible` is false |

- [ ] **Step 1: Add the redirect helper** to `StyledControlPatches.kt`: `MethodNode.redirect(owner, name, desc, expected: Int, callback: MethodInsnNode)`. It fails when the count differs.

- [ ] **Step 2: Lists and scrollbars.** Leave out `GuiSlotRealmsProxy`, `GuiClickableScrolledSelectionListProxy` and `GuiSimpleScrolledSelectionListProxy`. Styled drawing must leave the bound texture and colour as it found them, because Minecraft binds the arrow texture once for several arrows.

- [ ] **Step 3: Play button.** `drawnPlay` uses the button **drawn in the last frame**, so a click that selects a row cannot also start it. On a left press inside it, play the button sound, then call `GuiSelectWorld.func_146615_e(index)` or `GuiMultiplayer.connectToSelected()`. Do not go through `elementClicked`, which runs twice per press. LAN servers get a button. The "scanning" row does not.

- [ ] **Step 4: Tooltip.** Copy Minecraft's size and placement exactly and draw its text with its own font. Replace only the nine gradient rectangles.

- [ ] **Step 5: Verify natively at GUI scale 2 and 3.** Screenshots go in `.cache/controls/stage2/189/`.

| Check | Expected |
| --- | --- |
| Worlds, servers, packs, language, keybinds, statistics | rows and bars styled, nothing overlaps |
| Click the play spot on an unselected row | row selected, nothing started |
| Click play on the selected world, then on a server | starts once; the log shows one start |
| Double click a row, Shift+Up and Shift+Down on servers | same as Minecraft |
| Half-scrolled selected row | button cut at the edge, hidden part does nothing |
| Drag the scrollbar, use the wheel | same as Minecraft, thumb is `accent` while dragged |
| Pack arrows on both lists; server up and down arrows | each does what its arrow shows |
| Server states: five pings, pinging, unreachable, old and new version | correct bars; Minecraft's version text is still there |
| Book with several pages; hover the ping icon | arrows turn pages; tooltip styled |
| Inventory and chest tooltips | unchanged |
| Styled menus off | every screen above matches Minecraft |

- [ ] **Checkpoint:** `./gradlew formatKotlin :versions:1.8.9:build` passes and the client starts with no `[Artemis]` error.

### Task 3: 1.21.10 lists

**Files:** `Minecraft12110Lists.kt`; the scroll area, selection list, world, online server, network server and pack injectors; the names file.

**Interfaces:** consumes `ListPainter`, `RowLayout` and `ControlStyle`. Produces the 1.21.10 `redirect` helper that Task 4 uses.

| Target | Expected in bytecode | Edit |
| --- | --- | --- |
| `AbstractScrollArea.renderScrollbar` | two `blitSprite(…IIII)V`: track, then thumb | Redirect both. Minecraft's cursor code stays |
| `AbstractSelectionList.renderSelection` | first instruction is not a frame | `returnIf` drawn. The colour is -1 when the list has focus |
| `AbstractSelectionList.renderItem` | one `renderContent` | Draw the play button after it |
| `WorldListEntry.renderContent` | nine `blitSprite(…IIII)V` | Redirect join sprites; warning and error sprites pass through. At the start, narrow the three `StringWidget`s from 231 by `RESERVED` when selected, and restore 231 when not |
| `OnlineServerEntry.renderContent` | one `getContentWidth`, one `getContentRight`, seven `blitSprite(…IIII)V` | Subtract `RESERVED` when selected; redirect ping, join, up and down |
| `PackEntry.renderContent` | eight `blitSprite(…IIII)V` | Redirect select, unselect, up and down |
| `mouseClicked(MouseButtonEvent, Z)Z` on the world, online and network entries | first instruction is not a frame | Set the double-click argument to `double \|\| playClicked(entry, event)` |

- [ ] **Step 1: Add the names** in "Names to add" below for this task, generated from Mojang's mappings with `.cache/controls/srg.py`.

- [ ] **Step 2: Write the edits and `Minecraft12110Lists`.** Match sprites by their path, with `_highlighted` meaning hovered. An unknown path makes the original call.

- [ ] **Step 3: Play button.** Show it only on the selected row, and only for a world that `canInteract()` and whose `summary.primaryActionActive()`, in the singleplayer list, or for an online or LAN server. `playClicked` needs the left button and a row that is already selected. Reusing the double click keeps Minecraft's sound and start path. The button is not a focus stop: Enter on the row already plays it.

- [ ] **Step 4: Verify natively** with Task 2's list, pack, server state and Styled menus checks, plus those below. Screenshots go in `.cache/controls/stage2/12110/`.

| Check | Expected |
| --- | --- |
| Arrow keys, Tab and Enter in all three lists | same as Minecraft; the focused row has an `accent` border |
| Selected world with a warning icon, a locked world and a corrupt world | icon still works; no play button on the last two |
| Narrator on, moving through rows | same speech as with Styled menus off |
| Social Interactions, chat report and Realms screens | open and work |

- [ ] **Checkpoint:** `./gradlew formatKotlin :versions:1.21.10:build :versions:1.21.10:patchedClient` passes.

### Task 4: 1.21.10 tabs, tooltips, command completion and book arrows

**Files:** the tab button, tab bar, tooltip, suggestions, command usage and page button injectors; `Minecraft12110Lists.kt`; the names file.

**Interfaces:** consumes `ListPainter` and Task 3's `redirect`.

| Target | Expected in bytecode | Edit |
| --- | --- | --- |
| `TabButton.renderWidget` | first instruction is not a frame | `returnIf` drawn |
| `TabNavigationBar.render` | two `blit(…IIFFIIII)V` | Redirect both to `tabLine` |
| `TooltipRenderUtil.renderTooltipBackground` | static; first instruction is not a frame | `returnIf` drawn. A tooltip with its own style id stays Minecraft's |
| `SuggestionsList.render` | five `fill(IIIII)V`, one `drawString(Font, String, III)V` | Draw one panel at the start. Redirect the fills: row fills vanish except the selected row, and the dotted "more" marks become a `muted` line. The text colour is `accent` when selected, else `text` |
| `CommandSuggestions.renderUsage` | one `fill(IIIII)V` | Redirect to a panel fill in `ink` |
| `PageButton.renderWidget` | first instruction is not a frame | `returnIf` drawn |

- [ ] **Step 1: Add this task's names, then write the edits.**

- [ ] **Step 2: Verify natively.**

| Check | Expected |
| --- | --- |
| Create World and Statistics tabs by mouse, Ctrl+Tab and Ctrl+number | same as Minecraft; the bar follows the selected tab |
| `/gamemode ` in chat, then Up, Down, Tab, wheel and a click | same choice as Minecraft; the marks show when there is more |
| Command block, where the popup opens downwards | panel lines up with the text |
| `/tp ` with an error and with usage lines | readable, colours kept |
| Button tooltips, and a long wrapped tooltip at the screen edge | panel fits the text |
| Inventory tooltips | unchanged |
| Written book and lectern | book arrows styled; the lectern is a container screen and stays Minecraft's |

- [ ] **Checkpoint:** the Task 3 command passes again.

### Task 5: Hold to delete

**Files:** both `Deletion.kt` files, `GuiSelectWorldInjector.kt`, `GuiMultiplayerInjector.kt`, `ButtonInjector.kt`, `KeyboardHandlerInjector.kt`, both `Controls.kt` files, the names file.

**Interfaces:** consumes `HoldToConfirm` and `Control.Hold`.

- [ ] **Step 1: 1.8.9.** Patch the start of `actionPerformed(GuiButton)` on both screens with `returnIf { hold started }`.
  - Start only for an enabled button with id 2. On the server screen the selected entry must be a `ServerListEntryNormal`.
  - Held: the left button is down, the button is hovered, the same screen is open and the window is active.
  - Target: the save folder from `func_146621_a(index)` (`func_146614_d` is the display name), or the `ServerData` instance.
  - Finish: set `confirmingDelete` or `deletingServer` to true, then call Minecraft's own `confirmClicked(true, index)`.

- [ ] **Step 2: 1.21.10.** Patch the start of `Button.onPress(InputWithModifiers)` with `returnIf { hold started }`.
  - Start only when the button is the `deleteButton` of the open `SelectWorldScreen` or `JoinMultiplayerScreen`.
  - A `MouseButtonEvent` is held like 1.8.9. A `KeyEvent` is held while `InputConstants.isKeyDown` reports its key and the button has focus.
  - Target: the world's `LevelSummary`, or the `ServerData` instance.
  - Finish a world exactly as Minecraft's confirmation does: `setScreen(ProgressScreen(true))`, `doDeleteWorld()`, `returnToScreen()`. Finish a server with `deleteCallback(true)`.
  - Return false, which keeps the confirmation screen, when the narrator option is not `OFF` (`narrator.isActive` only means a library exists).

- [ ] **Step 3: Drop key repeats.** In `KeyboardHandler.keyPress`, after the existing callback, `returnIf` the action is 2 and the key started the current or last hold. The key's release clears this. Presses, releases and every other key pass through.

- [ ] **Step 4: Verify natively, on both versions unless marked.** Make three throwaway worlds and three fake servers in the copied game folder. After each row, list the `saves` folder and read `servers.dat`.

| Check | Expected |
| --- | --- |
| Click Delete and release | nothing deleted; label reads `Hold to delete` |
| Release at 0.9 s; slide off the button at 0.9 s; switch window at 0.9 s; press Escape at 0.5 s | nothing deleted |
| Hold for 1 s | only the selected item is gone, and the list is up to date |
| Keep holding for 3 s more | nothing else is deleted |
| Pause the process for 5 s at 0.2 s into a hold | not deleted before 1 s of drawn time |
| 1.21.10: hold Enter, then Space, for 4 s | one server deleted, no server joined, one click sound |
| 1.21.10: hold with the narrator on | confirmation screen appears |
| Styled menus off | confirmation screen appears and works |
| Drawing forced to fail during a hold | nothing deleted; Minecraft's button returns |

- [ ] **Checkpoint:** both version builds and `patchedClient` pass, and the table is recorded in `.cache/controls/stage2/delete.md`.

### Task 6: Speed, failure, docs and final checks

- [ ] **Step 1: Measure.** Use stage 1's `measure` probe on worlds, servers and packs in both versions, and on the 1.21.10 completion popup, with Styled menus on and off. Expected: at most 0.5 ms more on the median frame. If not, batch more shapes before going on.

- [ ] **Step 2: Force a failure** in `ListPainter` on both versions. Expected: one `[Artemis]` line, then Minecraft's drawing for the rest of the session.

- [ ] **Step 3: Check Reduce motion, a non-English language and a high-contrast resource pack.** Expected: no `?` in labels, and no missing arrows or bars.

- [ ] **Step 4: Remove all probe code,** then confirm that `git status` lists only the files above and `ModRegistry.kt`.

- [ ] **Step 5: Update the docs.** `UI.md`: rows, play button and hold. `MULTIVERSION.md`: hook tables. `ARCHITECTURE.md`: `ListPainter`, `HoldToConfirm`, and why a hold finishes on a tick. `VALIDATION.md`: only what was run.

- [ ] **Step 6: Final checks.** Run `./gradlew formatKotlin build`, then `./gradlew :versions:1.21.10:patchedClient`, then `graphify update .`. Expected: all pass. Report what was verified and what was not.

Call counts, method heads and names in this plan were checked against both game JARs on 2026-12-23. Run `python3 .cache/controls/stage2/checkplan.py` from the repository root to check them again.

## Names to add on 1.21.10

`12110-hooks.srg` needs these. Skip any that are already there.

| Owner, under `net/minecraft/client/gui/` | Members | Task |
| --- | --- | --- |
| `components/AbstractScrollArea` | `renderScrollbar`, `scrolling` | 3 |
| `components/AbstractSelectionList` | `renderSelection`, `renderItem` | 3 |
| `components/AbstractSelectionList$Entry` | `renderContent`, `getContentWidth`, `getContentRight` | 3 |
| `screens/worldselection/WorldSelectionList$WorldListEntry` | `renderContent`, `mouseClicked`, `summary`, `worldNameText`, `idAndLastPlayedText`, `infoText` | 3 |
| `screens/worldselection/WorldSelectionList` | `entryType` | 3 |
| `screens/multiplayer/ServerSelectionList$OnlineServerEntry` | `renderContent`, `mouseClicked` | 3 |
| `screens/multiplayer/ServerSelectionList$NetworkServerEntry` | `mouseClicked` | 3 |
| `screens/packs/TransferableSelectionList$PackEntry` | `renderContent` | 3 |
| `GuiGraphics` | `blitSprite`, `blit`, `fill`, `drawString` | 3, 4 |
| `components/TabButton` | `renderWidget` | 4 |
| `components/tabs/TabNavigationBar` | `render` | 4 |
| `screens/inventory/tooltip/TooltipRenderUtil` | `renderTooltipBackground` | 4 |
| `components/CommandSuggestions$SuggestionsList` | `render`, `rect`, `offset`, `current`, `suggestionList` | 4 |
| `components/CommandSuggestions` | `renderUsage` | 4 |
| `screens/inventory/PageButton` | `renderWidget`, `isForward` | 4 |
| `components/Button` | `onPress` | 5 |
| `screens/worldselection/SelectWorldScreen` | `deleteButton`, `list` | 5 |
| `screens/multiplayer/JoinMultiplayerScreen` | `deleteButton`, `serverSelectionList`, `deleteCallback` | 5 |
