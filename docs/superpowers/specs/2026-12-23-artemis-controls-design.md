# Artemis controls

Status: look approved 2026-12-23. Build approach awaiting review. Stage 1 plan: [2026-12-23-artemis-controls.md](../plans/2026-12-23-artemis-controls.md).

Visual reference: [Artemis controls](https://claude.ai/artifact/T8d2ng6bbvifkCP5Mfa4p2) (private canvas, 2 px per GUI unit).

## Intent

Replace the look of Minecraft's own controls on 1.8.9 and 1.21.10 with one Nocturne set: buttons, switches, cycles, sliders, keybinds, text fields, lists, tabs and the small controls inside containers. This reverses the rule in [UI.md](../../UI.md) that Minecraft's screens stay native.

**Goals**

- One look, drawn once in `core`.
- Minecraft keeps its layout, clicks, keyboard focus, sounds, tooltips and narration.
- Every control fills the box of the one it replaces.

**Non-goals**

- Rebuilding Minecraft's screens, or restyling Realms and other mods' custom widgets.
- Changing title screen or world backgrounds.

**It has failed if** a control cannot be used, a translated label becomes unreadable, or a drawing error stops a menu from opening.

## Look

The canvas is the reference. The rules behind it:

- Colours and radii come from `Theme`. One new token: danger `#FF8B85`, with fill `#1F161B` and border `#5A2E36`.
- A switch waxes from crescent to full moon. The bottom edge of a cycle or slider shows where the value sits.
- Pink (`Theme.moon`) means something is live: a key being listened for, a slider being dragged, or loading.
- Shapes are flat. The renderer has no gradients or blur.

## Approaches

| Approach | Trade-off |
| --- | --- |
| **Replace each widget's drawing (recommended)** | Minecraft's input, layout and accessibility survive, and most screens change at once. Needs one hook per widget class |
| Rebuild each screen with Artemis elements | Full control of layout, but about 60 screens per version to write and keep correct |
| Ship a resource pack | Simplest, but cannot draw switches, value marks, keycaps or animation, and other packs override it |

## Stages

Each stage ships by itself and gets its own plan.

1. **Menu controls:** buttons, language, accessibility and lock icons, switches, cycles, sliders, checkboxes, keycaps, text field wells, and the Artemis modules button. This covers the three in-game screens on the canvas.
2. **Lists and tabs:** tabs, world, server and pack rows, scrollbars, page buttons, tooltips, command completion, and hold to delete.
3. **Containers:** enchanting, trades, beacon, creative tabs, stonecutter, crafter, recipe book and the game mode switcher. These sit on light grey panels, so this stage also restyles the panels.

Stage 1 leaves container screens as they are, so dark controls never land on grey panels.

## Where stage 1 differs from the canvas

- **Text inside fields keeps Minecraft's font.** Clicking to place the caret and selecting text use that font's widths.
- **Reset on the keybind screen keeps its word** instead of the round arrow. The button is 50 units wide and its label is translated.
- **A conflict names the other action in a tooltip.** The row has no free space beside the key.
- **Labels the menu font cannot draw use Minecraft's font.** The menu font holds only plain English characters.
- **Hold to delete moves to stage 2,** with the lists it belongs to. Until then the confirmation screen stays, with Delete in red.

## Safety

- A preference, **Styled menus**, is on by default and turns everything back to Minecraft's own drawing at once.
- A drawing failure is logged once with `[Artemis]`, turns the style off for the session, and Minecraft draws that control itself.
- Reduce motion makes the switch and slider grip jump to their targets. Hover fades still run.
