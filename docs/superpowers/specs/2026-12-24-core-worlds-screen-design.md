# Worlds screen in core

Status: approach chosen 2026-12-24. Design approved 2026-12-24: [plan](../plans/2026-12-24-core-worlds-screen.md). The worlds screen is built. Servers will not follow: see [the outcome](#outcome).

## Intent

Write a Minecraft screen once in `core` and have each version open it in place of its own. The aim is to keep screen behaviour out of `versions/`, so a new Minecraft version is cheaper to add. The worlds screen is the trial. Its result decides whether servers, pause and title follow.

**Goals**

- One worlds screen in `core`, used by 1.8.9 and 1.21.10.
- Each version supplies only world data and actions, through one adapter.
- The parts that open a `core` screen in place of Minecraft's are reusable for the next screen.

**Non-goals**

- Rewriting world creation, renaming, editing, recreating, backups or loading. Those stay Minecraft's screens, styled by the existing hooks.
- The Realms upload list, servers, pause and title.
- A new look. The approved Artemis look and arrangement stay.

**It has failed if** the wrong world can be opened or deleted, a world Minecraft can open becomes unreachable, or a fault leaves the player without a worlds screen.

## Approaches

| Approach | Trade-off |
| --- | --- |
| Rewrite every screen | One UI, but about 90 to 100 screen classes per version, and options and world creation differ too much to share |
| **Mix (chosen)** | `core` owns the few screens Artemis redesigns, and hooks style the rest. Two systems to maintain |
| Keep the hooks and share more logic | Lowest risk, and a small but certain cut in lines. Layout stays Minecraft's |

## What the player sees

```
                    Select World
              [ Search...            ]

  +------------------------------------------------+
  | [pic]  Alpha                             [ > ] |   selected
  |        T0 (23/12/26, 2:53 pm)                  |
  |        Creative Mode, Commands                 |
  +------------------------------------------------+
    [pic]  Bravo
           T1 (23/12/26, 2:53 pm)
           Creative Mode, Commands

     [ Play Selected World ]  [ Create New World ]
     [ Edit ]  [ Delete ]  [ Re-Create ]  [ Back ]
```

- The arrangement is today's, at every GUI scale. The band behind the list is a plain dark one, so the 1.8.9 dirt texture and shaded edges show only above and below it. Labels are Minecraft's own, in the player's language.
- **New on 1.8.9:** search. 1.8.9 stores no world pictures, so its rows have none.
- **New on both:** with no worlds, the list says so beside Create New World. Today 1.21.10 jumps straight to world creation, and 1.8.9 shows an empty list.
- A world that is locked, damaged, from a newer version or in need of conversion keeps Minecraft's rules for which buttons work, and shows its warning on hover.
- Shortened text shows in full on hover. This fixes a known gap in stage 2.

**Input:** a first click selects. The play button, a double click or Enter plays. Up and Down move the selection, Tab moves focus, and Escape goes back. Typing goes to search when the screen opens. The search field gains a moving caret, keyboard selection, select all, copy, cut and paste, because Minecraft's has them.

**Delete** is the existing one-second hold, with the same cancelling rules, by mouse, Enter or Space.

## Parts

| Part | Where | Does |
| --- | --- | --- |
| `WorldsScreen` | `core`, `ui.screen` | Layout, search, selection, scrolling, play button, hold to delete |
| `GameWorlds` | `core`, `platform` | The interface below |
| `ReplacedScreens` | `core`, `ui.screen` | Whether a screen is replaced now, and turning replacement off after a failure |
| Screen host | each version | A real Minecraft screen that draws one `core` screen, passes it input and keeps Minecraft's original screen for Back and for the fallback |
| Swap hook | each version | One hook where Minecraft opens a screen. It swaps in the host |
| `Minecraft<version>Worlds` | each version | Implements `GameWorlds` |

`GameWorlds` gives the current list, reloads it, names each action and performs it. The plan has its exact form.

- `World` holds the folder `id`, name, detail lines, an opaque picture handle, warning text, the play label, and the set of actions allowed now.
- `WorldAction` is `PLAY`, `CREATE`, `EDIT`, `DELETE` or `RECREATE`.
- `WorldList` is loading, ready or failed. 1.21.10 loads in the background and 1.8.9 loads at once.
- **A world is always identified by its folder.** Names can repeat, and positions change after a reload.
- `core` never asks which version it is on.

## How a screen is replaced

1. Minecraft opens its worlds screen, from the title screen or, on 1.21.10, Quick Play.
2. The swap hook opens the host instead, with the same parent, when `ReplacedScreens` allows it.
3. The host draws the `core` screen inside its own render call.
4. Rename, create and edit receive the host as the screen to return to. On return, the list reloads and keeps the selection if that folder still exists.

Step 3 is new. Today `core` screens are drawn from `RenderGuiEvent`, which 1.21.10 raises only once a player exists, so they cannot appear from the title screen. The Modules screen and HUD editor keep the current route.

**Minecraft's own screen opens instead** when Styled menus is off, when the 1.21.10 narrator is on because `core` screens have no narration, or after a failure. If one of these changes while the host is open, it hands over to Minecraft's screen with the same parent.

**A failure** while drawing or handling input is logged once with `[Artemis]` and turns replacement off for the session. A failure while deleting is never retried.

## What this removes

- **1.8.9:** `GuiSelectWorldInjector`, `WorldListInjector`, and the worlds half of `Minecraft189Deletion`.
- **1.21.10:** `WorldListEntryInjector`, the world text fitting, and the worlds half of `Minecraft12110Deletion`.
- **Kept:** the shared list hooks, because servers, packs, languages and statistics still use them.

Without those hooks, the fallback worlds screen has no play button and uses Minecraft's delete confirmation.

**Expected size.** Removals are counted from the stage 2 code. Additions are estimates.

| Lines per version | Removed, 1.8.9 | Removed, 1.21.10 | Added |
| --- | --- | --- | --- |
| Worlds (this trial) | About 100 | About 70 | About 200, of which about 85 (host and swap hook) are reused |
| Servers, if it follows | About 250 | About 185 | About 120 |
| **Both** | **About 350** | **About 255** | **About 320** |

So this does not shrink `versions/` much: after both screens it is about even. What improves is the kind of code. Row drawing, click areas, selection and hold rules move to `core`. The hooks that patch the inside of Minecraft's list rows, and most of the reflection for deletion, give way to an adapter that mostly calls Minecraft's own functions. That is the part a new version has to redo.

## Decision after the trial

Continue to servers if all of these hold:

- The version code added for worlds alone, without the host and swap hook, is at most 120 lines per version.
- `WorldsScreen` needed no version-specific rule.
- Every check below passes.

Otherwise keep the stage 2 hooks and drop the replacement.

### Outcome

Decided 2026-12-24: keep the worlds screen and stop there. The worlds code is about 102 lines on 1.8.9 and about 180 on 1.21.10, so 1.21.10 misses the limit, and the limit was waived for worlds only. The other conditions were met. Results are in [VALIDATION.md](../../VALIDATION.md#worlds-screen).

## Checks

There are no unit tests. In game, on both versions, with throwaway worlds in a copied game folder:

- Play by button, double click and Enter, with one world start each. Create, rename or edit, recreate, and return to the list each time.
- The whole stage 2 deletion table, plus two worlds with the same name and a filtered list.
- Search, an empty list, 200 worlds, long names, Japanese, GUI scales 1 to 4, and resizing while open.
- A locked, a damaged and a newer world on 1.21.10. An old-format world on 1.8.9.
- Styled menus off, narrator on, each also switched while open, and a forced failure.
- Median frame time at most 0.5 ms above Minecraft's own screen.

## Calls left to the builder

- **1.21.10 actions:** Minecraft's `WorldListEntry` already joins, edits, recreates and deletes, with its error handling. Reuse it with the host as its screen. Creating its list with no worlds opens world creation, so create it only when acting on a world.
- **Pictures:** release them when the screen closes.

## Before building

Stage 2 is uncommitted. Commit it first, so the trial has a working version to compare with and return to.
