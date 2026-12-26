# Replacement screens

Status: approach chosen and design approved 2026-12-25. It reverses the decision in the [worlds screen design](2026-12-24-core-worlds-screen-design.md#outcome) to stop at one screen, and retires the [Artemis controls](2026-12-23-artemis-controls-design.md) hooks.

Visual reference: [Artemis replacement screens](https://claude.ai/artifact/BRtoDjPCiUvFQRZ27reFEW) (private canvas, 2 px per GUI unit).

## Intent

Replace whole Minecraft screens with `core` screens built on the new component UI, and delete the injectors that restyle Minecraft's buttons, sliders, lists and fields one by one. The reason is to have as little version code as possible.

**Goals**

- One `core` version each of the title, pause, options, worlds and servers, death and disconnected screens, used by 1.8.9 and 1.21.10.
- No injector that draws or measures a Minecraft widget.
- An animated main menu instead of the panorama.

**Non-goals**

- Replacing any other screen. World creation, world editing, adding a server, direct connect, statistics, achievements, LAN, Realms, confirmations and containers go back to Minecraft's own look.
- Narration in `core` screens.

**It has failed if** `versions/` does not shrink, the player can be stuck on a screen, the wrong world or server can be deleted, or an option Minecraft offers can no longer be reached.

## Approaches

| Approach | Trade-off |
| --- | --- |
| **Replace the main screens and drop the styling (chosen)** | Removes the most code. The screens left over look like plain Minecraft |
| Replace the main screens and keep the styling | Everything matches, but little or no code is saved, because the shared hooks must stay |
| Replace every screen | Everything matches with no styling hooks, but about 90 to 100 screen classes per version |

## Screens

| Screen | Replaces on 1.8.9 | Replaces on 1.21.10 |
| --- | --- | --- |
| `TitleScreen` | `GuiMainMenu` | `TitleScreen` |
| `PauseScreen` | `GuiIngameMenu` | `PauseScreen`, only when it shows the menu |
| `OptionsScreen` | `GuiOptions`, reached from the title and pause menus | `OptionsScreen` |
| `PlayScreen`, with a Singleplayer and a Multiplayer tab | `GuiSelectWorld`, `GuiMultiplayer` | `SelectWorldScreen`, `JoinMultiplayerScreen` |
| `MessageScreen` | `GuiGameOver`, `GuiDisconnected` | `DeathScreen`, `DisconnectedScreen` |

Minecraft's exact class is replaced, never a subclass. The canvas is the reference for the look. What it does not show:

- **Labels** are Minecraft's own translations. Only Artemis's own words are English everywhere.
- **Title:** the version line names the running version. Accessibility appears on 1.21.10 only. In demo mode Minecraft's title screen opens instead. When 1.21.10 disables multiplayer, such as for a banned account, the button is disabled and shows Minecraft's reason on hover.
- **Title, Artemis modules:** opens the Modules screen in a host, because `ScreenController` draws only once a player exists. "Edit HUD layout" is hidden there.
- **Pause:** Open to LAN is replaced by Player Reporting, and disabled buttons stay disabled, by Minecraft's own rules. On 1.21.10, Feedback, Report Bugs and server links go in one row under Options when Minecraft offers them. The last button says Disconnect on a server.
- **Options:** the 1.21.10 rail adds Accessibility, Online, Telemetry and Credits. These four, and any setting that is not a switch, choice, slider or key, are rows that open Minecraft's own screen. Difficulty and its lock are the first rows of a World category, shown only in a world.
- **Servers:** LAN games appear after saved servers. Delete keeps the one-second hold through `HoldButton`. Reordering uses the two arrows on the row, and Shift with Up or Down.
- **Resource packs:** the same two arrows set the order. Changes apply when leaving the category or the screen, as one reload.
- **Death:** in hardcore, Respawn becomes Spectate World, Delete World or Leave Server, as Minecraft offers. Minecraft's confirmation for leaving stays. Buttons stay disabled for the first second, as Minecraft's do.

## Main menu animation

Direction A, "the mark as a landscape". `MoonriseScene` in `core` draws it from elapsed time only, with triangles and discs, as `SplashAnimation` does.

- A two-sided peak stands for the Moonshot mark. The moon circles it every 48 seconds on the mark's dotted orbit, passing behind and in front.
- The two sides change brightness with the moon's position. An arrow of light crosses the sky every 13 seconds.
- Three ridges, the peak and the stars shift by different amounts with the pointer, at most 11 GUI units.
- The scene covers the window at any shape. The peak keeps its proportions and sits right of the menu. In a window too narrow for both, the menu is drawn over it.
- **Reduce motion** shows one still frame and no pointer movement.
- Options and Play use the same scene, still and dimmed, when opened outside a world. In a world, the world shows behind.
- Time keeps running while another screen is open, so returning does not restart the scene.

## Parts

| Part | Where | Does |
| --- | --- | --- |
| The five screens | `core`, `ui.screen` | Layout, input, search, selection |
| `MenuScreen` | `core`, exists | The 520 × 330 frame. Modules, Options and Play share it. Its rail moves out of `ModCatalogScreen` |
| `MoonriseScene` | `core`, new | The animated background |
| `GameMenu` | `core`, `platform` | The text and buttons of the title, pause, death and disconnected screens, read from Minecraft's original screen |
| `GameOptions` | `core`, `platform` | Option categories and rows |
| `GameServers` | `core`, `platform` | Servers, status and actions. Shaped like `GameWorlds` |
| `ScreenHost`, `ArtemisScreen` | exist | Host one `core` screen inside a Minecraft screen |

- Behind these four screens, Minecraft's original is set up and ticks, but is never drawn. `GameMenu` lists its buttons as entries: an action, label, enabled flag and press. Minecraft's own rules then decide what is shown and what a press does. A screen places the actions it knows and still shows the rest, so `core` never asks which version it is on.
- `GameOptions` gives categories of rows. A row is `Toggle`, `Choice`, `Range`, `Key`, `Pick` or `Link`, with a label, a formatted value and a setter. 1.8.9 builds rows from `GameSettings.Options`, and 1.21.10 from the `OptionInstance` lists that Minecraft's own option screens use.
- Setters call Minecraft's setters, so their side effects stay. Options are saved when the screen closes.

## Opening a screen

**The swap moves.** Today it runs at the start of `displayGuiScreen` and `setScreen`. Minecraft calls both with no screen to return to the title or to show death, and picks the screen inside, so the current hook never sees those two. The new hook runs once, just before the method stores the screen. By then Minecraft has chosen, and on 1.8.9 has cleared the chat for the title.

Minecraft also checks some screens by class. The host must cover each case found in both clients:

| Minecraft's check | Without a fix | Rule |
| --- | --- | --- |
| Respawning closes the death screen only if it is Minecraft's | The player respawns behind a stuck death screen | A death host closes itself on the first tick the player is alive |
| 1.8.9 ignores screenshot and fullscreen keys while a key is being bound | Binding F11 also toggles fullscreen | The host does not pass on key presses while a `Key` row is listening |
| 1.8.9 title and death screens do not pause the game | Death would pause singleplayer | The host asks the original whether to pause, as 1.21.10 already does |
| 1.21.10 debug and music toast code looks for the pause and video screens | Small: a toast or shortcut behaves differently | Accepted, and recorded in `VALIDATION.md` |

**Escape** goes back, except on the title, where it does nothing, and on death, where Minecraft ignores it.

**Minecraft's own screen opens instead** when the preference is off, the 1.21.10 narrator is on, or a `core` screen has failed. The host keeps the original for this, as now. `ControlStyle` goes away, so `ReplacedScreens` reads the preference itself. The preference keeps its saved key, `styledMenus`, and its label becomes **Artemis screens**. Right Shift still opens the HUD editor and Modules, so it can always be turned back on in a world.

## What is removed

| Version | Removed | Lines |
| --- | --- | --- |
| 1.8.9 | `Minecraft189Controls`, `Lists` and `Deletion`, `StyledControlPatches`, and 15 injectors: button, option slider, slider, sound slider, language, lock, key entry, controls, text field, pause menu, slot, extended list, server entry, pack entry and next page. The multiplayer injector goes too | About 1,090 |
| 1.21.10 | `Minecraft12110Controls`, `Lists`, `Deletion` and `Widgets`, `StyledControlPatches`, and 13 injectors: widget, button, slider button, `Button`, key entry, pause, selection list, both server entries, tab bar, suggestions list, command suggestions and `GuiGraphics` | About 975 |
| `core` | `ControlStyle`, `MenuSprite`, `ModulesButton`, and every `Control` kind, painter and `RowArrow` that no `core` component uses | Counted when done |

- `GuiScreenInjector` keeps its input polling and loses only its tooltip hook. `KeyboardHandlerInjector` and `GameRendererInjector` lose only their calls into the removed files.
- `StyledButton`, `HoldButton`, `RowList` and the worlds tooltip keep the drawing they use.
- Tooltips, command completion and text fields in Minecraft's screens return to Minecraft's look.

**Expected size.** New version code is estimated at 300 to 400 lines per version, so each version should shrink by about 600 lines or more. `core` grows.

**After stage 1:** 1.8.9 has 182 new lines and 67 removed, 1.21.10 has 201 new and 70 removed, and `core` has about 810 new and 33 removed. The version code only shrinks once stage 4 removes the styling.

**After stage 2:** the stage added 219 lines and removed 259 on 1.8.9, and added 228 and removed 248 on 1.21.10. The plan allowed 110 new lines. Reading Minecraft's server rows, pings, icons and LAN games needed about twice that. Both stages together have 402 new lines on 1.8.9 and 430 on 1.21.10, which passes the limit below, so stage 3 needs a new decision.

**Limit:** at most 400 new lines per version. If `GameOptions` alone passes 200, Language and Resource packs become `Link` rows to Minecraft's screens.

## Stages

Each stage gets its own plan, builds, and can be used by itself. The styling goes last, so there is never a build where the main screens look like plain Minecraft.

1. **Frame and simple screens:** the moved swap, host rules, `GameMenu`, the main menu scene, title, pause, death and disconnected.
2. **Play:** `GameServers` and the two tabs. `WorldsScreen` becomes the Singleplayer tab, with its rules unchanged.
3. **Options.**
4. **Remove the styling,** and update `UI.md`, `ARCHITECTURE.md`, `MULTIVERSION.md` and `VALIDATION.md`.

The new component UI is uncommitted. It must be committed before stage 1.

## Checks

There are no unit tests. After each stage, `./gradlew formatKotlin build` and the patched client build must pass. Then in game, on both versions, with a copied game folder:

- **Reaching screens:** start, quit to title, being kicked, a refused connection, dying, dying in hardcore, and dying with a screen open. Every button on every screen, and Escape.
- **Respawn** closes the death screen in singleplayer and on a server, and the game keeps running behind it.
- **Options:** change each row, restart, and compare `options.txt` with the same change made in Minecraft's screen. Bind F2, F11, Escape and a mouse button.
- **Servers:** the deletion checks from the controls work, plus two servers with the same name, reordering, LAN games and an unreachable server.
- **Fallback:** the preference off, the narrator on, each also switched while open, and a forced failure on each screen.
- **Layout:** GUI scales 1 to 4, a very narrow window, resizing while open, Japanese, and Reduce motion.
- **Title frame time:** median at most 0.5 ms above Minecraft's title screen.

## Calls left to the builder

- Reuse Minecraft's own actions wherever one exists, with the host as the screen to return to.
- Server status: keep Minecraft's pinger on each version and stop it when the screen closes.
- The 1.8.9 title warns about very old OpenGL versions. Show that warning above the version line.
