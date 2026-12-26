# Replacement Screens, Stage 2 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Worlds and servers become two tabs of one `core` Play screen on 1.8.9 and 1.21.10, in the same frame as Modules.

**Architecture:** Each tab stands in for its own Minecraft screen, and changing tab opens the other Minecraft screen, which is swapped as usual. Minecraft's multiplayer screen keeps running unseen behind the Multiplayer tab, so it still owns the server list, the pings and the LAN search. A small `GameServers` adapter per version reads it.

**Tech Stack:** Kotlin, ASM, LWJGL 2 (1.8.9), GLFW and the offline patched client (1.21.10).

**Spec:** [2026-12-25-replacement-screens-design.md](../specs/2026-12-25-replacement-screens-design.md). Stage 1 is built. Options and removing the styling are later stages.

`CORE`, `V189` and `V12110` stand for `core/src/main/kotlin/com/github/conditioner/artemis`, `versions/1.8.9/src/main/kotlin/com/github/conditioner/artemis/platform/minecraft189` and `versions/1.21.10/src/main/kotlin/com/github/conditioner/artemis/platform/minecraft12110`. The approved canvas is `Play` in `.cache/screen-replacement/design/gen.py`, at 2 px per GUI unit.

## Global Constraints

- Work in a worktree seeded with the current uncommitted tree, as stage 1 did. No commits unless the user asks.
- No code comments. No unit tests.
- `core` never asks which version it is on, and has no Minecraft types.
- Labels are Minecraft's own translations. Only Artemis's own words are English everywhere.
- Only Minecraft's exact class is replaced, never a subclass.
- New version code: at most 110 lines per version. With stage 1's 182 and 201, that leaves about 100 of the spec's 400 for stage 3, so the limit needs a decision before that plan. This stage also removes 107 lines on 1.8.9 and 139 on 1.21.10 in whole files, so each version should end smaller.
- Test only in copied game folders, never the real `.minecraft`. Quit cleanly.
- **Checkpoint** for every task: `./gradlew formatKotlin`, then `./gradlew build :versions:1.21.10:patchedClient`, logged to `.cache/screen-replacement/stage2/build.log`, ends in `BUILD SUCCESSFUL`.
- **Test tools:** `.cache/screen-replacement/probe/` (`build.sh`, `run.sh`, `scripts/`) and `.cache/controls/stage2/fakeserver.py`. Both probe scripts hold absolute paths to the stage 1 worktree. Change them first. The probe must not be in the sources at the end.

## Calls made in this plan

| Call | Why |
| --- | --- |
| Rows are 36 high with a 32 picture and three lines. The canvas shows 31, 20 and two | Two-line server messages, world folder names and icons at full size would be lost |
| The LAN search text goes under the title, where Modules shows its count | Minecraft shows it as a row that cannot be selected |
| Server messages keep the 16 classic colours. Other colours become plain text | The menu font draws only those |
| Arrows are hidden while searching | The neighbour a server would swap with may not be on screen |
| Arrows move one place. The 1.8.9 Shift+click to the top or bottom is gone | 1.21.10 has no such shortcut, and the spec gives Shift to the keyboard |
| Deleting updates Minecraft's list directly instead of calling its confirmation callback | The callback reopens the screen, which would stop the LAN search and clear the search text |
| The footer has no Play or Join button. The row's play button, double-click and Enter do it | The canvas shows none |
| Refresh opens a new Minecraft screen, as Minecraft's does, and clears the search and selection | No new code |

## Review Focus

1. **Wrong server deleted or joined:** two servers with the same name and address, a search, and a list that changes during a hold. The action must hit the row the player chose. (Task 4)
2. **Threads left running:** closing the tab must stop the pings and the LAN search. 1.8.9's host does not pass `onGuiClosed` to the original yet. (Task 3)
3. **Coming back from Add, Edit, Direct connect or a cancelled connection:** the same servers, the same selection, icons still shown. (Task 4)
4. **Multiplayer not allowed, or the 1.21.10 warning not yet accepted:** the tab must not be a way around either. (Task 2)
5. **Small windows:** the frame shrinks, so rows, scrolling, clicks and the play button must shrink with it. (Task 1)

## Files

| File | Responsibility |
| --- | --- |
| Create `CORE/ui/screen/MenuRail.kt` | `RailItem` and the rail background, moved out of `ModCatalogScreen` |
| Create `CORE/platform/PlayTabs.kt`, `CORE/platform/GameServers.kt` | The two seams |
| Create `CORE/ui/screen/PlayScreen.kt` | What both tabs share: frame, rail, search, list, footer, row text, tooltip |
| Create `CORE/ui/screen/ServersScreen.kt` | The Multiplayer tab |
| Rewrite `CORE/ui/screen/WorldsScreen.kt` | The Singleplayer tab, on `PlayScreen` |
| Move `CORE/mod/impl/resourcepack/ResourcePackLayout.kt` to `CORE/ui/render/WrapText.kt` | `wrapPackDescription` becomes `wrapFormatted`, used for server messages too |
| Modify `CORE/ui/component/impl/RowList.kt`, `CORE/ui/screen/ModCatalogScreen.kt` | Scaling and cards. Uses the moved rail |
| Create `V189/Minecraft189Servers.kt`, `V12110/Minecraft12110Servers.kt` | `GameServers` and `PlayTabs` over Minecraft's screens |
| Modify both `ui/ArtemisScreen.kt`, `*Menus.kt`, `*Controls.kt`, `*Lists.kt`, `injector/Injectors.kt`, `V12110/injector/KeyboardHandlerInjector.kt`, `12110-hooks.srg` | Swap, tab wiring, removals |
| Delete `V189/Minecraft189Deletion.kt`, `V189/injector/GuiMultiplayerInjector.kt`, `ServerListEntryInjector.kt` | Replaced by the tab |
| Delete `V12110/Minecraft12110Deletion.kt`, `V12110/injector/ButtonInjector.kt`, `OnlineServerEntryInjector.kt`, `NetworkServerEntryInjector.kt` | Replaced by the tab |

---

### Task 1: Share the frame, and let lists scale

**Produces:**

```kotlin
internal class RailItem(label: String, count: (() -> Int)? = null) : Button { var selected: Boolean }
internal fun railBackground(): List<Component<*>>
internal const val RAIL_WIDTH = 120.0
internal fun wrapFormatted(text: String, maxWidth: Double, measure: (String) -> Double): List<String>

class RowList<T : Any>(rowWidth, rowHeight, key, drawRow, private val rowGap: Double = 0.0)
```

- [ ] **Step 1: Move the rail and `wrapPackDescription`.** Behaviour stays the same. `RailItem` without a count draws none.
- [ ] **Step 2: Scale `RowList`.** Multiply row width, height, gap, padding, bar and thumb sizes, wheel steps and drag distances by `worldScale`. `drawRow` receives the scaled `Area`.
- [ ] **Step 3: Draw cards.** With `rowGap > 0`, every unselected row gets a card behind it in `colorScheme.surface` and `colorScheme.border`, with the selection's radius.
- [ ] **Step 4: Checkpoint, then compare** Modules, a module's settings and the resource pack HUD with the build before, using screenshots. Expected: no difference apart from carets and animation.

### Task 2: The Singleplayer tab

**Produces:**

```kotlin
enum class PlayTab { SINGLEPLAYER, MULTIPLAYER }

interface PlayTabs {
	fun label(tab: PlayTab): String
	fun enabled(tab: PlayTab): Boolean
	fun open(tab: PlayTab)
	fun back()
}

abstract class PlayScreen<T : Any>(protected val tabs: PlayTabs, private val tab: PlayTab, key: (T) -> Any) : MenuScreen {
	protected val list: RowList<T>
	protected val search: TextField
	protected abstract fun drawRow(renderer: GuiRenderer, item: T, row: Area, selected: Boolean)
	protected abstract fun footer(): List<Component<*>>
	protected abstract fun message(): String?
	protected abstract fun activate(item: T)
	protected fun drawPicture(renderer: GuiRenderer, picture: Any?, row: Area, hint: List<String>)
	protected fun drawLine(renderer: GuiRenderer, parts: List<InfoPart>, line: Area, color: Color, hint: List<String>? = null)
}

class WorldsScreen(tabs: PlayTabs) : PlayScreen<World>
```

- [ ] **Step 1: Build `PlayScreen` on `MenuScreen`.** 520 × 330 panel. Rail: mark, wordmark, one `RailItem` per tab, and Back at the bottom. Main: title at 1.5, a muted status line under it, search top right (150 × 22), a line at y 46, the list, a line, then one row of 18-high footer buttons with 10 on each side. Rows are 352 × 36 with a gap of 4. `ownBackdrop` is true, and `MoonriseScene.renderStill` draws behind with the disconnected screen's dim of 0.62.
- [ ] **Step 2: Move the shared parts of `WorldsScreen` into it:** search and filtering, remembered selection, tooltip, message, Enter, Up and Down, and Escape. Escape and Back play the closing animation, then call `tabs.back()`. The opening animation plays only when the screen was not opened by a tab or by Refresh.
- [ ] **Step 3: Rebuild `WorldsScreen`.** Footer from the canvas: Create new world (primary), Edit, Re-create, Delete. The Play Selected World button goes, because the row has a play button. **Rows that cannot use it still need a way in:** a world whose main action is not plain play, such as one needing recovery, keeps a footer button with `playLabel`, shown only while it is selected. Everything else keeps its rules, including what `deletable()` checks.
- [ ] **Step 4: Implement `PlayTabs` on both versions.** Labels are `menu.singleplayer` and `menu.multiplayer`. The parent is the original's `parentScreen` or `lastScreen`, and `back()` opens it.

| | 1.8.9 | 1.21.10 |
| --- | --- | --- |
| Singleplayer | `GuiSelectWorld(parent)` | `SelectWorldScreen(parent)` |
| Multiplayer | `GuiMultiplayer(parent)` | `JoinMultiplayerScreen(parent)`, or `SafetyScreen(parent)` unless `options.skipMultiplayerWarning` |
| Multiplayer enabled | always | `minecraft.allowsMultiplayer()` |

- [ ] **Step 5: Checkpoint, then run** the `actions`, `delete`, `many`, `scales`, `tiny`, `wide` and `ja` scripts on both versions, with coordinates updated. Expected: the same results as before, no clipped rows at 320 × 240, and one world deleted per hold.
- [ ] **Step 6: Check the tabs on 1.21.10** with `skipMultiplayerWarning:false` in `options.txt`. Expected: Multiplayer shows Minecraft's warning, and its Back returns to the title.

### Task 3: Read Minecraft's servers

**Produces:**

```kotlin
enum class ServerAction { ADD, DIRECT, REFRESH, EDIT, DELETE }
enum class ServerState { WAITING, PINGING, ONLINE, FAILED }

interface Server {
	val id: Any
	val name: String
	val message: String
	val players: String
	val state: ServerState
	val bars: Int
	val pingHint: String
	val playersHint: List<String>
	val picture: Any?
	val saved: Boolean
	fun shown()
}

interface GameServers {
	val title: String
	val joinLabel: String
	val scanning: String
	val servers: List<Server>
	val selected: Server?
	fun label(action: ServerAction): String
	fun join(server: Server)
	fun perform(action: ServerAction, server: Server?)
	fun move(server: Server, by: Int)
}
```

- [ ] **Step 1: Close the original on 1.8.9.** `ArtemisScreen.onGuiClosed` calls `original.onGuiClosed()` when `runsOriginal`, after `host.closed()`. 1.21.10 already does.
- [ ] **Step 2: Fix the meaning of the values.** `id` is Minecraft's `ServerData` or `LanServer` object itself, so two equal servers stay apart. `servers` returns the same list object until Minecraft's rows change. LAN games follow saved servers with `saved = false`, `lanServer.title` as the name, and the message and address as two lines. The address becomes `selectServer.hiddenAddress` when the player hides addresses. `bars` is 5, 4, 3, 2 or 1 for a ping below 150, 300, 600, 1,000 or above.
- [ ] **Step 3: Start pings only for rows on screen.** Minecraft does this while drawing a row, and we never draw it, so `shown()` does it instead. `core` calls it for each row it draws. It also loads a changed icon and saves the list, as Minecraft's row does.

| | 1.8.9 | 1.21.10 |
| --- | --- | --- |
| Not pinged yet | `!field_78841_f` | `state() == INITIAL` |
| Set first | flag true, ping -2, message and population empty | state `PINGING`, `motd` and `status` empty |
| Then run on Minecraft's own thread pool | `oldServerPinger.ping(data)`. On `UnknownHostException` or another exception, ping -1 and Minecraft's dark red message | the row's `lambda$renderContent$2`, which handles failures itself |
| Icon | the row's `prepareServerIcon`, `serverIcon` | the row's `uploadServerIcon`, `icon` |
| Hints | `ms`, `(no connection)`, `Pinging...`, `playerList` | the row's `statusIconTooltip`, `onlinePlayersTooltip` |
| Wrong version | protocol is not 47: `FAILED`, the version in dark red as `players`, and Minecraft's out-of-date text | state `INCOMPATIBLE`: `FAILED`, the version in red as `players` |

- [ ] **Step 4: Run actions through Minecraft's screen.** Select Minecraft's row first. Add, Direct connect, Edit and Refresh press Minecraft's own buttons (ids 3, 4, 7 and 8, or keys `selectServer.add`, `.direct`, `.edit` and `.refresh`). Join is `connectToSelected()` or the row's `join()`. On 1.8.9, row `n` of the LAN games is index `countServers() + 1 + n`, because the search row sits between.
- [ ] **Step 5: Delete and move on the list.** Find the index by object identity, and do nothing if it is gone. Delete: remove, save, clear the selection, rebuild the rows. On 1.21.10, close the old rows before rebuilding, or their icons leak. Move: `swapServers` and rebuild, or the row's `swap`. Both already save.
- [ ] **Step 6: Reopen correctly on 1.21.10.** Closing the screen closes every row's icon, so rebuild the rows with `updateOnlineServers` when the host opens again. `selected` reads Minecraft's selection, which survives.
- [ ] **Step 7: Add the names to `12110-hooks.srg`:** `gpv` `lastScreen`; `gpy` `THREAD_POOL` (`D`), `onlineServers` (`M`), `networkServers` (`O`); `gpy$d` `icon` (`k`), `onlinePlayersTooltip` (`m`), `statusIconTooltip` (`o`), `uploadServerIcon` (`a`), `swap` (`a`), `lambda$renderContent$2` (`u`). Confirm each against `.cache/vanilla12110/client.txt`.
- [ ] **Step 8: Checkpoint.**

### Task 4: The Multiplayer tab

**Consumes:** `PlayScreen`, `GameServers`. **Produces:** `class ServersScreen(tabs: PlayTabs, servers: GameServers) : PlayScreen<Server>`.

- [ ] **Step 1: Draw the row.** Name, two muted message lines from `wrapFormatted`, then `players` and `ListPainter.ping` at the right, left of the play button. While pinging, the bars run up and down as Minecraft's do, or stand still with Reduce motion. Hover shows `pingHint` on the bars, `playersHint` on the count, and a cut-off name in full. No picture means Minecraft's unknown-server picture.
- [ ] **Step 2: Add the arrows.** On the selected or hovered saved row, `ListPainter.arrow` with `SERVER_UP` and `SERVER_DOWN` over the picture, only where a move is possible and the search is empty. They reuse `RowArrow.clickArea`, scaled. A click moves the server and does not join. Shift+Up and Shift+Down move the selected server and keep it in view.
- [ ] **Step 3: Add the footer and keys:** Add server (primary), Direct connect, Refresh, Edit, Delete. Edit and Delete need a saved server. F5 refreshes. Delete is a `HoldButton` whose target is the selected `id` while the list and search are unchanged, as in `WorldsScreen`. Search matches names only.
- [ ] **Step 4: Swap it in.** `replacing` maps exactly `GuiMultiplayer` and `JoinMultiplayerScreen` to `ArtemisScreen(ServersScreen(…), screen, runsOriginal = true)`.
- [ ] **Step 5: Checkpoint, then extend `fakeserver.py`** to serve several ports: fast, 400 ms, coloured two-line message with an icon, wrong version, and one that never answers. Seed `servers.dat` with those, a closed port, an unknown host, and two servers with the same name and address.
- [ ] **Step 6: Run these on both versions:**

| Check | Expected |
| --- | --- |
| Each fake server | Right text, bars, hints and icon. 100 servers: only rows shown so far were pinged |
| Join by play button, double-click and Enter | One connection each, to the chosen server |
| Hold to delete the second of the two equal servers | Only that one leaves `servers.dat` |
| Release at 0.9 s, slide off, Escape, or search during a hold | Nothing deleted |
| Move by arrow and by Shift+key, then restart | The order is kept |
| Add, Edit and Direct connect, confirmed and cancelled. A cancelled connection | Back on the tab, right selection, icons still there |
| LAN game hosted by a second client | Appears after saved servers, joins, cannot be edited, moved or deleted |
| Close the tab while pinging | No `LanServerDetector` thread remains |
| Styled menus off, the 1.21.10 narrator on, and a forced drawing failure | Minecraft's screen opens and works |

### Task 5: Remove what the tab replaces

- [ ] **Step 1: Delete the seven files** listed under Files and their lines in both `Injectors.kt`. Remove the `isDelete` and `holdsToDelete` cases in `*Controls.kt`, `dropsRepeat` in `KeyboardHandlerInjector`, and `HoldToConfirm`'s use from version code.
- [ ] **Step 2: Remove the server parts of `*Lists.kt`,** including the play button drawn on server rows. If only its click went, Minecraft's own list would show a button that does nothing. Then remove unused `RowArrow.JOIN_SERVER`, `MenuSprite` paths and srg names. `rg` must find no user of each before it goes.
- [ ] **Step 3: Checkpoint, then open Minecraft's own servers screen** with Styled menus on and the 1.21.10 narrator on. Expected: it lists, joins, and asks before deleting. The other styled screens look the same as before.

### Task 6: Measure and record

- [ ] **Step 1: Measure** the median frame of both tabs, uncapped, three alternating runs of 600 frames with 3 and 200 rows, against the build before. Expected: at most 0.5 ms more.
- [ ] **Step 2: Rerun the stage 1 `tour` script** on both versions. Expected: the same screens, with both tabs in place of the worlds and servers screens.
- [ ] **Step 3: Update the docs:** `UI.md` (worlds screen, hold to delete, play button), `ARCHITECTURE.md` (`GameServers`, `PlayTabs`), `MULTIVERSION.md` (names used) and `VALIDATION.md` (what was run, and what was not). Add the line counts to the spec's "After stage 1" part.
- [ ] **Step 4: Confirm the probe is not in the sources,** run a final checkpoint, and have one fresh reviewer read the whole diff with the Review Focus list.
