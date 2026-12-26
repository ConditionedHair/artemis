# Replacement Screens, Stage 1 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** `core` title, pause, death and disconnected screens open in place of Minecraft's on 1.8.9 and 1.21.10, with an animated main menu.

**Architecture:** The swap moves to where Minecraft stores the screen. `ArtemisScreen` keeps Minecraft's original screen set up and ticking but never draws it. A small `GameMenu` adapter per version exposes the original's buttons, and `core` draws them and presses them. `ScreenHost` gains a stack, so Modules can open on top of the title.

**Tech Stack:** Kotlin, ASM, LWJGL 2 (1.8.9), GLFW and the offline patched client (1.21.10).

**Spec:** [2026-12-25-replacement-screens-design.md](../specs/2026-12-25-replacement-screens-design.md). Worlds, servers, options and removing the styling are later stages.

`CORE`, `V189` and `V12110` stand for `core/src/main/kotlin/com/github/conditioner/artemis`, `versions/1.8.9/src/main/kotlin/com/github/conditioner/artemis/platform/minecraft189` and `versions/1.21.10/src/main/kotlin/com/github/conditioner/artemis/platform/minecraft12110`. `DESIGN` is `.cache/screen-replacement/design/gen.py`, the source of the approved canvas. It uses 2 px per GUI unit, so halve its sizes.

## Global Constraints

- Before Task 1, the user's component UI work must be committed. Do not start on the uncommitted tree.
- No code comments. No unit tests. No commits unless the user asks.
- `core` never asks which version it is on.
- Labels are Minecraft's own translations. Only Artemis's own words are English everywhere.
- Only Minecraft's exact class is replaced, never a subclass.
- At most 400 new lines per version across all stages. Aim for 150 in this one.
- Title frame time: median at most 0.5 ms above Minecraft's title screen.
- Test only in copied game folders under `.cache/screen-replacement/runs/`, never the real `.minecraft`.
- **Checkpoint** for every task: `./gradlew formatKotlin build :versions:1.21.10:patchedClient`, logged to `.cache/screen-replacement/build.log`, ends in `BUILD SUCCESSFUL`.

## Review Focus

1. **Respawning:** the server revives the player while our death screen is open. It must close by itself. (Task 6)
2. **Coming back from a child screen:** Options or the quit confirmation returns to Minecraft's original. One new host must open, never a second copy or Minecraft's own look. (Task 2)
3. **Closing Modules over the title:** Escape and the close button must return to the title, not to an empty screen. (Task 4)
4. **Edit HUD layout from the pause menu:** the editor needs the live HUD, so it must leave the host. Closing it returns to the game. (Task 5)
5. **Resizing with a menu open:** buttons must keep working, although the original is set up only once. (Task 2)

## Files

| File | Responsibility |
| --- | --- |
| Create `CORE/platform/GameMenu.kt` | `GameMenu`, `MenuEntry`, `MenuAction` |
| Create `CORE/ui/screen/TitleScreen.kt`, `PauseScreen.kt`, `MessageScreen.kt` | The screens |
| Create `CORE/ui/screen/MenuButtons.kt` | Turns entries into buttons, shared by the three |
| Create `CORE/ui/scene/MoonriseScene.kt` | The animated background |
| Modify `CORE/ui/screen/Screen.kt`, `ScreenHost.kt`, `ScreenController.kt`, `ReplacedScreens.kt`, `HudEditorScreen.kt` | The host stack |
| Create `V189/Minecraft189Menus.kt`, `V12110/Minecraft12110Menus.kt` | `GameMenu` over Minecraft's original screen |
| Modify both `ui/ArtemisScreen.kt` and `injector/MinecraftInjector.kt`, `V12110/Minecraft12110Platform.kt`, `12110-hooks.srg` | Swap point, host rules, names |
| Delete `V189/injector/GuiIngameMenuInjector.kt`, `V12110/injector/PauseScreenInjector.kt`, `CORE/ui/screen/ModulesButton.kt` | The pause screen has its own Modules button |

---

### Task 1: Move the swap and give the host a stack

**Produces:**

```kotlin
class ScreenHost(content: Screen?) {
	val hasContent: Boolean
	val top: Screen?
	fun push(screen: Screen)
	fun pop(screen: Screen): Boolean
}
abstract class Screen { open val needsHud: Boolean; open val ownBackdrop: Boolean }
```

- [ ] **Step 1: Swap where the screen is stored.** In both `MinecraftInjector`s, replace the HEAD `@Inject` with one `@Modify` on `displayGuiScreen` and `setScreen`. Require exactly one `PUTFIELD` of `Minecraft.currentScreen` (1.21.10: `Minecraft.screen`). Skip if `hasCallback(method, "replaceScreen")`. Insert directly before it, with the new screen on top of the stack:

```
INVOKESTATIC replaceScreen (Ljava/lang/Object;)Ljava/lang/Object;
CHECKCAST GuiScreen | Screen
DUP
ASTORE 1
```

The local must change too, because the rest of the method sets up local 1. No branch is added, so no frame is needed. Add `Minecraft.screen` to `12110-hooks.srg`.

- [ ] **Step 2: Check the bytecode.** Run `javap -c` on both patched methods. Expected: one `replaceScreen` call directly before the `PUTFIELD`, after the `GuiMainMenu` test on 1.8.9.
- [ ] **Step 3: Give `ScreenHost` a stack.** The constructor's content is the base and is never popped. Every screen in the stack is drawn, bottom first, and only `top` gets input. `push` calls `cancelInteraction()` on the old top, sets `hosted = true` and calls `opened()`. `pop` calls `closed()` and clears `hosted`. `closed()` pops everything above the base first, so Modules still saves its settings. Draw each screen with `menuRenderer` when `usesMenuFont` is set, as `ScreenController.render` does. Share that code instead of copying it.
- [ ] **Step 4: Route `ScreenController`.** Add `internal var host: ScreenHost?`, set by a host with content in `opened()` and cleared in `closed()`. `show(screen)` pushes onto `host` when there is one and `!screen.needsHud`. `close(screen)` tries `host.pop(screen)` first. `Screen.receivesInput` becomes: when hosted, `ScreenController.host?.top === this`.
- [ ] **Step 5: Set the flags.** `needsHud` is `true` in `HudEditorScreen` and `false` elsewhere. `ownBackdrop` defaults to `false`. When the base has it, both `ArtemisScreen`s draw no Minecraft background: 1.8.9 skips `drawDefaultBackground()`, and 1.21.10 overrides `renderBackground` to do nothing.
- [ ] **Step 6: Fix `openClientScreen` on 1.21.10.** It does nothing when any `ArtemisScreen` is open. Make it do nothing only when that screen hosts no content.
- [ ] **Step 7: Reword the failure message** in `ReplacedScreens` to `[Artemis] Replaced screens turned off: `.
- [ ] **Step 8: Checkpoint, then run** the existing `actions` and `delete` scripts with `.cache/worlds/run.sh` on both versions. Expected: the worlds screen behaves as before.

### Task 2: Read Minecraft's own menus

**Produces:**

```kotlin
enum class MenuAction {
	SINGLEPLAYER, MULTIPLAYER, REALMS, OPTIONS, LANGUAGE, ACCESSIBILITY, QUIT, CREDITS,
	RESUME, ADVANCEMENTS, STATISTICS, LAN, REPORTING, LEAVE,
	RESPAWN, TITLE, BACK, OTHER,
}

interface MenuEntry {
	val action: MenuAction
	val label: String
	val enabled: Boolean
	val reason: String?
	fun press()
}

interface GameMenu {
	val title: String
	val lines: List<String>
	val footer: List<String>
	val entries: List<MenuEntry>
}
```

- [ ] **Step 1: Run the original behind the host.** On the first `initGui` / `init` of an `ArtemisScreen` that shows a `GameMenu`, set up the original once: `original.setWorldAndResolution(mc, width, height)` or `original.init(minecraft, width, height)`. Never repeat it on resize, because that replaces the buttons `core` holds. Each tick, call the original's `updateScreen()` or `tick()`. On 1.21.10, also pass on `added()` and `removed()`. The worlds host does none of this. This keeps Minecraft's Realms notices, the one-second delay on death and its own checks.
- [ ] **Step 2: Implement `Minecraft189Menus`.** Entries come from the original's visible `buttonList`. `press()` calls the original's `actionPerformed(button)`. `reason` is always null. Map by class and button id:

| Class | Ids |
| --- | --- |
| `GuiMainMenu` | 0 OPTIONS, 1 SINGLEPLAYER, 2 MULTIPLAYER, 4 QUIT, 5 LANGUAGE, 14 REALMS |
| `GuiIngameMenu` | 0 OPTIONS, 1 LEAVE, 4 RESUME, 5 ADVANCEMENTS, 6 STATISTICS, 7 LAN |
| `GuiGameOver` | 0 RESPAWN, 1 TITLE |
| `GuiDisconnected` | 0 BACK |

- [ ] **Step 3: Implement `Minecraft12110Menus`.** Entries come from the original's `children()` that are visible `AbstractButton`s. `press()` calls `onPress` with a left-click `MouseButtonEvent` at 0, 0. `reason` is the text of the widget's tooltip, only while it is disabled. Map by the message's translation key:

| Keys | Action |
| --- | --- |
| `menu.singleplayer`, `menu.multiplayer`, `menu.online` | SINGLEPLAYER, MULTIPLAYER, REALMS |
| `menu.options`, `options.language`, `options.accessibility`, `accessibility.onboarding.accessibility.button` | OPTIONS, LANGUAGE, ACCESSIBILITY, ACCESSIBILITY |
| `menu.quit`, `title.credits` | QUIT, CREDITS |
| `menu.returnToGame`, `gui.advancements`, `gui.stats` | RESUME, ADVANCEMENTS, STATISTICS |
| `menu.shareToLan`, `menu.playerReporting` | LAN, REPORTING |
| `menu.disconnect`, `menu.returnToMenu` | LEAVE |
| `deathScreen.respawn`, `deathScreen.spectate` | RESPAWN |
| `deathScreen.titleScreen` | TITLE |
| `gui.toMenu`, `gui.toTitle` | BACK |

Anything else is OTHER, on both versions. It is still shown, so a new Minecraft button cannot vanish.

- [ ] **Step 4: Fill in the text.**

| Screen | `title` | `lines` | `footer` |
| --- | --- | --- | --- |
| Title | `artemis` | none | `Minecraft <version>`, and on 1.8.9 its copyright line and any OpenGL warning |
| Pause | 1.8.9 `menu.game`, 1.21.10 the screen's title | none | none |
| Death | `deathScreen.title`, or `.title.hardcore` | cause of death (1.21.10 only), then the score | none |
| Disconnected | the `reason` field, or the screen's title | `message`, or `details.reason()` | none |

On the disconnected screen, add a TITLE entry after BACK unless BACK is `gui.toTitle`. Its label is Minecraft's `deathScreen.titleScreen`, and it opens no screen, which leads to the title.

- [ ] **Step 5: Choose the content in `ArtemisScreen.replacing`** by exact class. Return Minecraft's screen when `ReplacedScreens.allowed` is false, for the title when `isDemo` is true, and for the 1.21.10 pause screen when `showsPauseMenu()` is false. Until Tasks 4 to 6 add the screens, leave their classes out.
- [ ] **Step 6: Delegate pausing on 1.8.9.** `doesGuiPauseGame()` returns the original's answer, or `super` with no original.
- [ ] **Step 7: Checkpoint.**

### Task 3: The main menu animation

**Produces:**

```kotlin
internal object MoonriseScene {
	fun render(renderer: GuiRenderer, width: Double, height: Double, pointerX: Double, pointerY: Double, clear: Rect?)
	fun renderStill(renderer: GuiRenderer, width: Double, height: Double, dim: Double)
}
```

- [ ] **Step 1: Lay out the scene.** It is 480 × 270 GUI units. Scale is `max(width / 480, height / 270)`, left edge `(width - 480 * scale) * 2 / 3`, top edge `height - 270 * scale`. The peak then always stands at two thirds of the width, and the ridges always meet the bottom.
- [ ] **Step 2: Copy the shapes from `DESIGN`** (`stars`, `ridge2`, `dots`, `moon`, `peak`). Generate the ridges once from the same seeds 3, 11 and 5 with `kotlin.random.Random`. The outlines will differ slightly from the canvas, which is fine. Draw ridges as triangle strips and caps as fans from the apex. Skip stars inside `clear`, so none shows through the menu.
- [ ] **Step 3: Copy the motion from `SCRIPT_A` in `DESIGN`.** With `t` in seconds and all lengths in canvas pixels:

```
angle  = -0.75 + t * 2π / 48
moon   = (640, 262) + rotate(-17°, (262 cos angle, 74 sin angle)), scale 0.95 + 0.2 sin angle
lit    = 0.5 + 0.5 cos angle
moon is behind the peak while sin angle <= 0, in front otherwise
arrow  = p in 0..1 over 0.9 s, starting 5 s into every 13 s, from (380, 150) to (900, 60), opacity sin(pπ)
layers = sky 4, far 8, peak 12, near 16, ridges 20 / 30 / 42, times the eased pointer, 0.3 of that vertically
```

Ease the pointer by elapsed time, `1 - exp(-dt / 0.32)`, not per frame as the canvas does, so it feels the same at any frame rate.

- [ ] **Step 4: Reduce motion.** When `Motion.reduced` is true, draw `t = 0` with no pointer movement and no arrow. `renderStill` does the same and adds a `(8, 8, 12)` overlay at `dim`.
- [ ] **Step 5: Checkpoint.** It is first seen in Task 4.

### Task 4: Title

**Produces:** `class TitleScreen(menu: GameMenu) : Screen()` and, in `MenuButtons.kt`, `fun entryButton(entry: MenuEntry): StyledButton`, which presses inside `ReplacedScreens.attempt` and updates its label and enabled state on `Updated`.

- [ ] **Step 1: Build the column.** Left 28, width 136, centred vertically, buttons 20 high with gaps of 4: mark and wordmark, SINGLEPLAYER (primary), MULTIPLAYER, REALMS, Artemis modules, a row of OPTIONS with square LANGUAGE and ACCESSIBILITY buttons, any OTHER entries, QUIT. Missing actions take no space. If the column is taller than the window less 16, scale it down to fit.
- [ ] **Step 2: Name the icon buttons.** Use `GlyphShape.GLOBE` for language and add `GlyphShape.ACCESSIBILITY`, drawn as `ACCESS` in `DESIGN`. Show the entry's label as a tooltip on hover and keyboard focus. Show `reason` the same way on a disabled button.
- [ ] **Step 3: Add the footer** at the bottom right in the muted colour at 0.75 size. CREDITS, when present, is a link there.
- [ ] **Step 4: Open Modules** with `ScreenController.show(ModCatalogScreen(ModRegistry.findMods<ConfigurableMod>(), false))`. In `ModCatalogScreen`, hide "Edit HUD layout" while `platform.player` is null.
- [ ] **Step 5: Ignore Escape** on the title. Set `ownBackdrop`.
- [ ] **Step 6: Checkpoint, then check in game** on both versions, with screenshots:
  - The splash fades into the title without a flash of Minecraft's.
  - Every button opens its screen. Leaving that screen returns to our title, with the animation continuing.
  - Modules opens over the title, saves a change, and both Escape and the close button return to the title.
  - Quit game closes the game normally.
  - GUI scales 1 to 4, 320 × 240 units, a very wide window, and resizing with a button then pressed.
  - Japanese labels and Reduce motion.
- [ ] **Step 7: Measure.** Use the frame timing in `.cache/worlds/measure.sh` on both versions, against Minecraft's title. Expected: median at most 0.5 ms higher.

### Task 5: Pause

**Produces:** `class PauseScreen(menu: GameMenu) : Screen()`.

- [ ] **Step 1: Build the panel.** Full height at the left edge, 180 wide with 22 padding, `colorScheme.background`, a border on its right and a dark overlay at 0.35 over the world. In order: title and mark, RESUME (primary), Artemis modules, Edit HUD layout, ADVANCEMENTS with STATISTICS, OPTIONS with LAN or REPORTING, OTHER entries sharing one row, LEAVE. Fit it as in Task 4.
- [ ] **Step 2: Wire the two Artemis buttons.** Modules opens as in Task 4. Edit HUD layout calls `ScreenController.show(HudEditorScreen(ModRegistry.findMods<HudMod>()))`.
- [ ] **Step 3: Make Escape press RESUME.** Set `ownBackdrop`.
- [ ] **Step 4: Delete** the two pause injectors, their `Injectors.kt` entries, `ModulesButton`, and what only they used in both `*Controls.kt`.
- [ ] **Step 5: Checkpoint, then check in game** on both versions:
  - Escape opens and closes it. The game is paused in singleplayer and not after opening to LAN.
  - Every button works. Advancements and statistics return to our pause menu.
  - Edit HUD layout shows the live HUD. Done returns to the game, with the mouse captured.
  - Save and quit reaches our title. On a server the last button says Disconnect and leaves it.
  - F3+Escape on 1.21.10 still pauses without a menu.

### Task 6: Death and disconnected

**Produces:** `class MessageScreen(menu: GameMenu, kind: MessageScreen.Kind) : Screen()` with `enum class Kind { DEATH, DISCONNECTED }`.

- [ ] **Step 1: Build DEATH.** Centred: the waning moon glyph, title at double size, lines, then buttons 140 wide. Behind it, the world under `(8, 8, 12)` at 0.55 and `(70, 14, 26)` at 0.45. RESPAWN is primary.
- [ ] **Step 2: Build DISCONNECTED.** Left 28, width 136, over `MoonriseScene.renderStill` at dim 0.62. BACK is primary. Wrap the reason to the window width less 56, and scroll it when it is taller than half the window, because server messages can be long.
- [ ] **Step 3: Close after respawning.** On each tick, a host whose original is `GuiGameOver` or `DeathScreen` opens no screen once a player exists and is alive.
- [ ] **Step 4: Ignore Escape** on both kinds, as Minecraft does. Set `ownBackdrop`.
- [ ] **Step 5: Checkpoint, then check in game** on both versions:
  - Die by `/kill`, with the inventory open, and in hardcore. The buttons wait one second.
  - Respawn in singleplayer and on a local server. The screen closes and the player can move.
  - Title screen asks for Minecraft's confirmation. Both answers work.
  - Be kicked with a long, coloured, many-line message, and join a server that is not running. Back leads to the server list, and Title screen to our title.

### Task 7: Fallback, documents and handoff

- [ ] **Step 1: Check the fallback** on each of the four screens and both versions: "Styled menus" off, the narrator on (1.21.10), each also changed while the screen is open, and an exception thrown on purpose while drawing. Expected: Minecraft's screen, fully working, within one tick, and one log line for the exception. Remove the exception afterwards.
- [ ] **Step 2: Check demo mode** opens Minecraft's title.
- [ ] **Step 3: Count** new and removed lines per version and record them in the spec under "Expected size".
- [ ] **Step 4: Update the documents.** `ARCHITECTURE.md` "Replaced screens": the new swap point, the host stack, and the original running unseen. `UI.md`: the four screens and the scene. `VALIDATION.md`: what was and was not checked, and the accepted 1.21.10 toast difference. The "Styled menus" label changes in stage 4, because until then it also controls the styling.
- [ ] **Step 5: Run** `graphify update .`, then `/code-review` on the diff.
- [ ] **Step 6: Hand over** with screenshots and the results. Leave the work uncommitted.
