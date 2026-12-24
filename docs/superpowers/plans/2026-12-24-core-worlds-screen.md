# Worlds Screen in Core Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** One worlds screen, written in `core`, opens in place of Minecraft's on 1.8.9 and 1.21.10.

**Architecture:** A hook where Minecraft opens a screen swaps its worlds screen for `ArtemisScreen`, which hosts one `core` screen and keeps Minecraft's original. `WorldsScreen` owns layout, selection, search and hold to delete. Each version implements `GameWorlds` for data and actions.

**Tech Stack:** Kotlin, ASM, LWJGL 2 (1.8.9), GLFW and the offline patched client (1.21.10).

**Spec:** [2026-12-24-core-worlds-screen-design.md](../specs/2026-12-24-core-worlds-screen-design.md)

`CORE`, `V189` and `V12110` stand for `core/src/main/kotlin/com/github/conditioner/artemis`, `versions/1.8.9/src/main/kotlin/com/github/conditioner/artemis/platform/minecraft189` and `versions/1.21.10/src/main/kotlin/com/github/conditioner/artemis/platform/minecraft12110`.

## Global Constraints

- No code comments. No unit tests. No commits unless the user asks. Never touch `ModRegistry.kt`.
- `core` never asks which version it is on.
- A world is identified by its folder, never its name or position.
- Without a full one-second hold nothing is deleted. A failed delete is never retried.
- At most 0.5 ms more on the median frame than Minecraft's own worlds screen.
- Test only in copied game folders under `.cache/worlds/`, never the real `.minecraft`.
- Checkpoint for every task: `./gradlew formatKotlin build :versions:1.21.10:patchedClient` passes.

## Review Focus

1. **The list reloads or is filtered while Delete is held:** the hold is tied to the folder. If that world is no longer selected and visible, it cancels. (Tasks 2 and 5)
2. **Enter is still down when a keyboard hold finishes:** repeats are ignored, so the next world does not start. (Tasks 2 and 5)
3. **Minecraft reopens the original screen:** returning from create, edit, a failed start or a warning lands on the host with a fresh list, never on a second copy. (Tasks 3 and 4)
4. **There are no worlds on 1.21.10:** building Minecraft's own list would open world creation, so it is not built. (Task 4)
5. **Styled menus or the narrator changes while the screen is open:** Minecraft's screen takes over, and Back still leads to the title. (Tasks 3 and 5)

## Files

| File | Responsibility |
| --- | --- |
| Create `CORE/platform/GameWorlds.kt` | `GameWorlds`, `World`, `WorldAction`, `WorldList`, `InfoPart` |
| Modify `CORE/platform/GamePlatform.kt`, `GameWindow.kt` | `worlds`, `clipboard`, `narrating`, `playClick()`, `GameWindow.isActive` |
| Create `CORE/ui/screen/ReplacedScreens.kt` | Whether to replace, which screen, and turning off after a failure |
| Create `CORE/ui/screen/WorldsScreen.kt` | The screen |
| Create `CORE/ui/retained/RowList.kt` | A scrolling, selectable list that draws only visible rows |
| Create `CORE/ui/retained/StyledButton.kt` | `StyledButton` and `HoldButton`, drawn by `ControlPainter` |
| Modify `CORE/ui/retained/Controls.kt`, `CORE/input/InputCodes.kt` | `TextField` editing. `KEY_HOME(199, 268)`, `KEY_END(207, 269)`, `KEY_DELETE(211, 261)` |
| Modify `CORE/ui/screen/Screen.kt`, `RetainedScreen.kt`, `ScreenController.kt` | Key release, held keys, hosted input |
| Modify `CORE/ui/control/ControlPainter.kt` | `tooltip` takes a list of lines |
| Modify both `ui/ArtemisScreen.kt` | Hosts one `core` screen as well as `ScreenController`'s |
| Modify both `injector/MinecraftInjector.kt` | The swap hook |
| Create `V189/Minecraft189Worlds.kt`, `V12110/Minecraft12110Worlds.kt` | `GameWorlds` |
| Modify both platforms and windows, `12110-hooks.srg` | New members and names |
| Delete `V189/injector/GuiSelectWorldInjector.kt`, `WorldListInjector.kt`, `V12110/injector/WorldListEntryInjector.kt` | Replaced |
| Modify both `*Deletion.kt`, `*Lists.kt`, `Injectors.kt` | Drop the worlds half |

---

### Task 1: Platform interface and screen input

**Interfaces — produces:**

```kotlin
enum class WorldAction { PLAY, CREATE, EDIT, DELETE, RECREATE }

data class InfoPart(val text: String, val emphasized: Boolean = false)

class World(
	val id: String,
	val name: String,
	val played: String,
	val info: List<InfoPart>,
	val picture: Any?,
	val warning: List<String>,
	val playLabel: String,
	val quickPlay: Boolean,
	val actions: Set<WorldAction>,
)

sealed interface WorldList {
	object Loading : WorldList
	class Ready(val worlds: List<World>) : WorldList
	class Failed(val message: String) : WorldList
}

interface GameWorlds {
	val title: String
	val searchLabel: String
	val backLabel: String
	val list: WorldList

	fun reload()

	fun label(action: WorldAction): String

	fun perform(action: WorldAction, world: World?)

	fun release()
}
```

- `GamePlatform`: `abstract val worlds: GameWorlds`, `abstract var clipboard: String`, `abstract val narrating: Boolean`, `abstract fun playClick()`. `GameWindow`: `val isActive: Boolean`.
- `Screen`: `open fun keyReleased(key: InputCodes.KeyMapping?)`.
- `RetainedScreen`: `var hosted: Boolean`, `fun isHeld(key: KeyMapping): Boolean`, `open fun opened()`.

- [ ] **Step 1: Add the types and members above.**
  - `list` is polled every frame and must be cheap. `Ready` keeps the same instance until the list changes.
  - `quickPlay` is whether the row gets a play button. `actions` decides which buttons work.
  - Every `perform` ends with Minecraft opening some screen. The worlds screen reloads whenever it is opened, so it never reloads by itself after an action.
- [ ] **Step 2: Track held keys in `RetainedScreen`.** Add on `keyTyped`, remove on `keyReleased`, clear on `cancelInteraction`. `ScreenController` forwards `KeyReleaseEvent` to `inputScreen`.
- [ ] **Step 3: Allow a hosted screen.** `renderScreen` handles the pointer and wheel when `hosted || ScreenController.inputScreen === this`.
- [ ] **Step 4: Implement the small platform members.**

| Member | 1.8.9 | 1.21.10 |
| --- | --- | --- |
| `clipboard` | `GuiScreen.getClipboardString`, `setClipboardString` | `keyboardHandler.clipboard` |
| `narrating` | `false` | `options.narrator().get() != NarratorStatus.OFF` |
| `playClick` | `gui.button.press`, as in `Minecraft189Lists` | `SimpleSoundInstance.forUI(UI_BUTTON_CLICK, 1f)` |
| `isActive` | `Display.isActive()` | `isWindowActive` |

- [ ] **Step 5: Checkpoint.** Stub `worlds` with `TODO()` in both versions for this task only.

### Task 2: Core elements and the screen

**Interfaces — consumes** Task 1. **Produces:**

```kotlin
class RowList<T : Any>(
	val rowWidth: Double,
	val rowHeight: Double,
	val key: (T) -> Any,
	val drawRow: (GuiRenderer, T, Area, Boolean) -> Unit,
) : Element() {
	var rows: List<T>
	val selected: T?
	var hasPlay: (T) -> Boolean
	var onSelect: (T?) -> Unit
	var onPlay: (T) -> Unit
}

open class StyledButton(var control: () -> Control, onClick: () -> Unit) : Button("", onClick)

class HoldButton(
	var label: String,
	val isKeyHeld: (KeyMapping) -> Boolean,
	val target: () -> Any?,
	val confirm: () -> Unit,
) : StyledButton

class WorldsScreen(val back: () -> Unit) : RetainedScreen()
```

- [ ] **Step 1: `RowList`.**
  - Draws only rows that overlap the list, with `ListPainter.selection`, `play`, `scrollTrack` and `scrollThumb`.
  - Changing `rows` keeps the selection by `key`, or clears it if that row is gone.
  - A click selects. Only a row that was already selected can be played by its button, through `RowLayout.playClicked`. Two clicks on one row within 250 ms play it.
  - The scrollbar drags. Up and Down move the selection and scroll it into view. Enter plays, ignoring repeats.
- [ ] **Step 2: `StyledButton` and `HoldButton`.**
  - Both draw with `ControlPainter.draw` and play the click sound when used.
  - `HoldButton` starts `HoldToConfirm.begin` on pointer down, or on a first Enter or Space.
  - It is held while the window is active, the button is enabled, and either the left button is down with the pointer on it, or the key is held and it has focus.
  - `target` is the selected world's `id`, and only if that world is in the filtered list.
- [ ] **Step 3: `TextField` editing.** Caret, Left, Right, Home, End, Backspace, Delete, Shift selection, and Control or Command with A, C, X and V. Clicking places the caret. Typing and paste replace the selection and respect `maxLength`. The Modules search and text settings gain this too.
- [ ] **Step 4: `WorldsScreen`,** in GUI units, centred:

| Part | Place |
| --- | --- |
| Title | y 8 |
| Search | 200 by 20 at y 22, focused on opening |
| List | y 49 to height - 60, over a dark band with `Theme.line` edges. Rows are 270 by 36 |
| Play, Create | 150 by 20 at height - 52, 8 apart |
| Edit, Delete, Re-Create, Back | 71 by 20 at height - 28, 8 apart |

  - Row text uses the renderer passed in, which is Minecraft's font, with its shadow. The picture is 32 by 32, and rows without one start their text at the left.
  - Name, `played` and `info` are fitted to the space left of the play button. Hovering a shortened line shows it in full, and hovering the picture shows `warning`. On 1.8.9 there are no warnings.
  - The play button at the bottom uses `playLabel`, or `label(PLAY)` with nothing selected.
  - Search ignores case and matches name or folder. A focused search field leaves Up, Down and Enter to the list.
  - The list area shows "Loading worlds", "No worlds yet", "No matches" or the failure message when there are no rows. These are English in every language.
  - Escape and Back call `back`.
- [ ] **Step 5: Checkpoint,** then draw the screen in the preview harness with fake worlds: selected, long names, empty, failed, and widths of 320 and 854. Expected: nothing overlaps, and it matches the design sketch.

### Task 3: Opening it in place of Minecraft's screen

**Interfaces — produces:**

```kotlin
object ReplacedScreens {
	val allowed: Boolean

	fun attempt(action: () -> Unit): Boolean
}
```

Both `ArtemisScreen` classes gain the constructor parameters `content: RetainedScreen? = null, original: <native screen>? = null`.

- [ ] **Step 1: `ReplacedScreens`.** `allowed` is Styled menus on, not narrating, and no earlier failure. `attempt` catches `Exception` and `LinkageError`, logs the first as `[Artemis] Worlds screen turned off: …`, and returns whether it worked.
- [ ] **Step 2: Host a screen in `ArtemisScreen`.**
  - Input goes to `content` when there is one, otherwise to `ScreenController.inputScreen` as today. Key releases are forwarded.
  - Drawing runs `renderer.beginScreenLayer()` then `content.renderScreen()` inside the screen's own draw: `drawScreen` within `Minecraft189RenderState.shared` over `drawDefaultBackground`, and `render` within `platform.render(graphics)`.
  - `content.opened()` runs each time Minecraft opens the host, not on a resize. On 1.21.10 that is `added`. On 1.8.9 it is the first `initGui`, and the first after `onGuiClosed`.
  - Leaving the host calls `cancelInteraction`.
  - Before each draw, if `allowed` is false, open `original` instead. A failed `attempt` leads to the same place.
  - 1.8.9: override `handleKeyboardInput` when hosting, keep its call to `dispatchKeypresses` so F11 and screenshots work, and turn key repeats on while open.
- [ ] **Step 3: The swap hook.** In `MinecraftInjector`, a `@Modify` at the start of `displayGuiScreen(GuiScreen)` and `setScreen(Screen)` replaces argument 1 with `replaceScreen(argument)`, cast back to the screen type. Add `setScreen` to `12110-hooks.srg`.
  - `replaceScreen` returns the argument unless its class is exactly `GuiSelectWorld` or `SelectWorldScreen` and `allowed` is true. Subclasses are left alone.
- [ ] **Step 4: Back.** 1.21.10 calls `original.onClose()`. 1.8.9 opens the original's `parentScreen`.
- [ ] **Step 5: Checkpoint,** and patching either class twice changes nothing.

### Task 4: World data and actions

**Interfaces — consumes** `GameWorlds`. The current screen is always the host when `perform` runs, so it is the screen to return to.

- [ ] **Step 1: `Minecraft189Worlds`.** Follow `GuiSelectWorld`:
  - **Load:** `saveLoader.saveList`, sorted. An empty name becomes `selectWorld.world` and its number. `AnvilConverterException` becomes `Failed`.
  - **Info:** the conversion text, or the game mode, hardcore (emphasized) and cheats.
  - **Play:** `displayGuiScreen(null)`, then `launchIntegratedServer` if `canLoadWorld`.
  - **Create, edit, recreate:** `GuiCreateWorld(host)`, `GuiRenameWorld(host, id)`, and `recreateFromExistingWorld`.
  - **Delete:** `flushCache`, `deleteWorldDirectory(id)`, then reopen the host.
- [ ] **Step 2: `Minecraft12110Worlds`.**
  - **Load:** `levelSource.findLevelCandidates()` and `loadLevelSummaries`, polled with `getNow`. An exception becomes `Failed`.
  - **Rows:** only when there is at least one world, build one `WorldSelectionList` with `Builder(minecraft, host)`, reusing the last through `oldList`. Then make a `WorldListEntry` per summary, which validates and loads the picture. Read `icon` by reflection and pass `textureLocation()`.
  - **Allowed actions:** `primaryActionActive`, `canEdit`, `canDelete`, `canRecreate`. `quickPlay` also needs `primaryActionMessage() === LevelSummary.PLAY_WORLD`.
  - **Warning:** the first that applies of `selectWorld.locked`, `selectWorld.conversion.tooltip`, `selectWorld.incompatible.tooltip`, `fromNewerVersion1` and `2`, and `snapshot1` and `2`, in the order of `WorldListEntry.renderContent`.
  - **Act:** `joinWorld`, `editWorld` and `recreateWorld` on the entry. Create with `CreateWorldScreen.openFresh(minecraft) { setScreen(host) }`. Delete with `ProgressScreen(true)`, `doDeleteWorld()`, then `setScreen(host)` in a `finally`.
  - **Release:** close every entry when a new list replaces it and when the host is left.
- [ ] **Step 3: Checkpoint.**

### Task 5: Remove the old worlds code and check in game

- [ ] **Step 1: Remove** the three injectors listed above, the worlds half of both `*Deletion.kt`, and from `*Lists.kt` everything only worlds used (`drawRowText`, `shortened`, `fitWorldText`, `RowArrow.JOIN_WORLD` if unused). Drop their registrations and unused `12110-hooks.srg` lines. Expected: the fallback worlds screen has no play button and asks before deleting.
- [ ] **Step 2: Extend the stage 2 probes** into `.cache/worlds/`: screen names for the host, and commands for held modifiers. Prepare folders with 0, 3 and 200 worlds, two with the same name, one locked, one damaged, one from a newer version, and one old-format world for 1.8.9.
- [ ] **Step 3: Run on both versions.** After each deletion row, list the `saves` folder.

| Check | Expected |
| --- | --- |
| Play by row button, bottom button, double click, Enter | One world start each |
| Click where play would be on an unselected row | Selects only |
| Create, edit or rename, recreate; cancel each | Back to the host, with a fresh list and one host only |
| The stage 2 deletion table | Same results |
| Hold Delete on one of two worlds with the same name | Only that folder goes |
| Hold Delete, then change the search so the world is hidden | Nothing deleted |
| Hold Enter on Delete with repeats | One world deleted, none started |
| Search, editing keys, copy and paste | As in Minecraft's field |
| 0 worlds, 200 worlds, long names, Japanese, GUI scales 1 to 4, resize while open | Readable, nothing overlaps, selection kept on resize |
| Locked, damaged and newer worlds (1.21.10); old format (1.8.9) | Minecraft's buttons, warning on hover |
| Styled menus off, narrator on; before and while open | Minecraft's screen, and Back reaches the title |
| Forced failure while drawing and in a click | One `[Artemis]` line, Minecraft's screen, nothing deleted |
| Servers, packs, languages, statistics | As before |

- [ ] **Step 4: Measure** 3 alternating runs of 600 frames against Minecraft's own worlds screen, with 3 and 200 worlds. Expected: at most 0.5 ms more.

### Task 6: Verdict and docs

- [ ] **Step 1: Count** added and removed lines per version, with the host and swap hook listed separately. Compare them with the limits in the design: at most 120 lines for worlds alone, and no version rule in `WorldsScreen`.
- [ ] **Step 2: Update** `UI.md` (worlds screen, `RowList`, text editing), `ARCHITECTURE.md` (replaced screens, new platform members), `MULTIVERSION.md` (hook tables, how to replace a screen) and `VALIDATION.md` (only what was run).
- [ ] **Step 3: Confirm** no probe code or comments are left, run the checkpoint and `graphify update .`, then have one fresh reviewer check the diff against this plan.
- [ ] **Step 4: Report** the count and recommend whether to go on to servers.
