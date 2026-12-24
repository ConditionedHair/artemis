# UI

Menus use retained elements: ordinary Kotlin objects, built once, that hold their own value, focus and scroll position. HUDs use the smaller frame-built `ui.element` tree instead, which is rebuilt as each frame is drawn. Use the retained elements for anything interactive.

## Create a screen

```kotlin
class ExampleScreen : RetainedScreen() {
    private var volume = 50.0

    override fun buildContent() {
        root.column {
            x = 20.0
            y = 20.0
            width = 220.0
            padding = 10.0
            gap = 8.0
            background = Theme.surface

            text("Example")
            slider(value = volume, range = 0.0..100.0) { volume = it }
            button("Close") { ScreenController.close(this@ExampleScreen) }
        }
    }
}
```

Open and close screens on the game thread with `ScreenController.show` and `close`. Only the frontmost input-capturing screen gets input. `RetainedScreen(false)` makes a non-interactive overlay.

`buildContent` runs once. Put viewport-dependent positioning in `updateContent(width, height)`. An element's `onUpdate` runs before measurement every frame, even while hidden, so conditional content can reappear. Do not rebuild the tree there.

## Layout

| Builder | Behaviour |
| --- | --- |
| `box` | Overlapping or explicitly placed content |
| `column`, `row` | Flow with `gap` and `padding`. `fillHeight` or `fillWidth` children share the space left |
| `grid(columns)` | Equal columns with measured row heights |
| `scroll` | A clipped vertical viewport. Give it a height |

- Coordinates are local to the parent. A zero `width` or `height` means "use the intrinsic size".
- `absolute = true` takes an element out of the flow. `scaleX` and `scaleY` affect drawing and input together.
- `offsetX`, `offsetY` and `opacity` are visual only, and hit-testing follows the offset.
- An element has one owner. Remove it before adding it elsewhere. Changing the tree during layout or drawing is rejected.
- Removing, hiding or disabling an element cancels focus and capture inside it.
- `clipChildren = true` clips an ordinary container. Nested clips intersect.

## Controls

| Control | Value | Callback |
| --- | --- | --- |
| `Button` | Caption or children | `onClick` |
| `Toggle` | `checked` | `onCheckedChange` |
| `Slider` | `value` in a range | `onValueChange` |
| `Choice`, `Segmented` | Selected option | `onValueChange` |
| `TextField` | `value`, `placeholder` | `onValueChange`, `onSubmit` |
| `ColorField`, `Swatches` | `Color` | `onValueChange` |

Setting a value in code never fires the callback, so refreshing a control from a model is safe. A builder's last lambda is the user's action, and appearance goes in `configure = { … }`.

`Scene` hit-tests front to back, passes unhandled input up through parents, and captures a primary drag until release. A click needs its release inside the button. Tab moves focus and scrolls it into view. Enter and Space press buttons. Text fields support typing and backspace only.

To write an element, extend `Element` and override `intrinsicSize` and `draw`. Drawing must not change the tree.

## Settings rows

`SettingsContent` is one row and `SettingsSection` is a group of them. Both implement `createView(width)`. The built-in controls bind directly to a typed `Setting` and write through it as the user changes it. Values are saved when the screen closes. See [ARCHITECTURE.md](ARCHITECTURE.md#add-a-mod).

Conditional rows keep their child and only change visibility, so hidden values are not overwritten. Editing a colour turns its chroma off.

## Design system

`Theme` holds the Nocturne palette:

| Token | Colour | | Token | Colour |
| --- | --- | --- | --- | --- |
| Ink | `#0E0E12` | | Muted | `#9A97A8` |
| Surface | `#15151B` | | Moonlight (accent) | `#B9A8FF` |
| Raised | `#1C1C24` | | Violet | `#7B61FF` |
| Line | `#2A2A34` | | Moon (centre guides) | `#FF7AC6` |
| Text | `#EDEBF5` | | Danger | `#FF8B85` |
| Danger fill | `#1F161B` | | Danger border | `#5A2E36` |

Radii are 10 for panels, 7 for cards and 5 for controls. The theme affects menus only, never saved HUD colours. Minecraft's own buttons and fields use it too, see [Controls](#controls).

The Moonshot mark is drawn from triangles and discs by `MoonshotMark`, with a solid variant below 20 units. Menus draw text from a bundled sans-serif atlas (`ui.chrome` holds its metrics). Text with unsupported characters is drawn in Minecraft's font. HUDs use Minecraft's font. `design/icons/rasterize.sh` rebuilds `module-icons.png` and `hud-editor-actions.png` from their SVGs.

## Motion

Animations read `System.nanoTime`, so frame rate does not change their timing. `Animated.animateTo` continues from the current value, `play` restarts, and `snapTo` jumps.

| Token | Duration |
| --- | --- |
| `QUICK` | 140 ms |
| `STANDARD` | 220 ms |
| `SPRING` | 240 ms, overshoots |
| `ENTER` | 260 ms |
| `EXIT` | 160 ms |

Lists stagger by 24 ms per item, up to 12 items. **Reduce motion** makes movement, scale and entrances jump to their targets. Values marked `essential`, such as hover fades, still animate.

`FadedRenderer` applies opacity down the tree. Text below 2% and items below 50% opacity are not drawn.

## Splash

`SplashAnimation` replaces Minecraft's loading screen on both versions. A version calls `report(progress)`, then `complete()`, and `draw(renderer, width, height)` each frame until `finished`. The 1280 × 720 scene scales to fit and stays centred, while the background and stars cover the whole window.

- **Loading:** a moon waxes with progress inside a thin ring. The shown value eases towards the reported one and never goes back. A stall moves it by at most one 100 ms step.
- **Ending:** it starts at the first frame drawn after `complete()`, so a stall between the two does not skip any of it.

| Time | Ending |
| --- | --- |
| 0 to 120 ms | The moon fills and pulses slightly. The ring widens and fades |
| 140 to 660 ms | The moon shrinks and travels to its place in the Moonshot mark. Its craters fade |
| From 200 ms | The mark and then the wordmark draw in |
| 1600 to 1900 ms | The whole scene fades to show the screen underneath |

- **Dismissing:** `dismiss()` fades the ending out over 160 ms, and never makes it longer. It does nothing before `complete()`.
- **Reduce motion:** the moon still waxes with progress. At `complete()` the finished mark and wordmark replace it at once and hold until the same fade. The stars do not twinkle and the ring does not widen.
- **Fade in:** a resource reload on 1.21.10 fades the scene in over 500 ms. The moon is two adjacent strips, lit and dark, so neither shows through the other while translucent. Craters overlap the dark side and appear only after that fade.

The crater colour, `#EA68B3`, is the only one that is not in `Theme`.

## Controls

`ui.control` draws Minecraft's own buttons, sliders, key bindings, text fields, lists and tabs. Minecraft keeps every widget, its layout, input, sounds, tooltips and narration. An adapter describes a widget as a `Control` in a `ControlBox`, and `ControlPainter.draw` does the rest, so the look and its rules live only in core.

| Control | Used for |
| --- | --- |
| `Push` | A button. Done and Back to Game are filled with the accent. Delete is red. `ControlRole` matches translation keys, so it works in every language |
| `Icon` | Language, accessibility and the difficulty lock |
| `Switch` | An option worded ON or OFF. The moon is new when off and full when on |
| `Cycle` | Any other option with a list of values, with one mark per value up to 8 |
| `Slider` | Up to 10 steps have tick marks. The grip turns pink while dragged |
| `Keycap` | A key binding. `KeycapState.of` puts listening first, then unbound, then conflict |
| `Tab` | A 1.21.10 screen tab. The chosen one has an accent bar |
| `Hold` | Delete on the servers and Artemis worlds screens. See [Hold to delete](#hold-to-delete) |
| `Check`, `Field` | The box of a checkbox and the well of a text field. Minecraft draws the text |

- **Labels:** `ControlText.split` separates the name from the value. A label too long for its button is shortened. One with characters outside the menu font, such as accents or Japanese, uses Minecraft's font.
- **Motion:** hover fades, and switches slide. With Reduce motion, switches jump and a listening key does not pulse.
- **Off switch:** Styled menus in the Modules screen (`ClientPreferences.styledMenus`) restores Minecraft's look at once.
- **Failure:** `ControlStyle.attempt` logs the first exception with `[Artemis]`, turns the style off for the session and lets Minecraft draw.
- **Left alone:** container screens and others on a grey panel (Achievements, the demo intro), labels with their own colour or font, 1.8.9 Realms buttons, item tooltips with their own frame, and chat.

`ModulesButton` is the Artemis modules entry in both pause menus: in the empty row on 1.8.9, and below the last button on 1.21.10. "Press a key", "Not bound", "Also …", "Hold to delete" and "Keep holding" are English in every language.

### Lists

`ListPainter` draws what is not a widget: selected rows, scrollbars, the arrows over server and pack pictures, ping bars, tooltip panels, the tab bar and command completion. Minecraft still lays out and draws the row's picture and text.

- **Play button:** a selected server, or world on the [worlds screen](#worlds-screen), has one at its right edge. `RowLayout` places it and decides whether a click hits it, and only the part of the row inside the list counts. The first click on a row only selects it. Text keeps clear of the button, except on a LAN row, where a very long name can run under it.
- **No play button** on a world that needs recovery, in the 1.21.10 Realms upload list, or on Minecraft's own worlds screen.
- **Arrows:** each `RowArrow` sits in the area Minecraft tests for that click, which differs between servers and packs.

### Hold to delete

Delete on the servers and Artemis worlds screens has no confirmation screen. `HoldToConfirm` runs it after one second of holding.

- Only drawn time counts, and at most 50 ms a frame, so a frozen game never finishes a hold.
- Releasing, sliding off, leaving the screen, switching window, changing the selection or turning the style off cancels it. An attempt is first judged once its button has been drawn, because 1.8.9 updates hover only then.
- It finishes on a `TickEvent`, not while drawing, because deleting replaces the screen being drawn.
- After a cancel the label reads "Hold to delete" until the pointer leaves.
- On the worlds screen and on 1.21.10 servers, Enter and Space work too. Repeats of the held key do nothing, so they cannot press whatever is focused next. With the narrator on, Minecraft's confirmation screen is used.

### Worlds screen

`WorldsScreen` opens in place of Minecraft's worlds screen on both versions. It owns the layout, search, selection, scrolling, play button and hold to delete. `GameWorlds` supplies the worlds and carries out the actions. [Replaced screens](ARCHITECTURE.md#replaced-screens) covers how it opens and when Minecraft's screen is used instead.

- A world is identified by its folder everywhere, because names can repeat and positions change after a reload. Reloading or resizing keeps the selection while that folder is still shown.
- Delete's target is the selected folder, and only while the list and search on screen are up to date. A search that hides the world cancels the hold.
- Search matches the name or the folder, in any case. The screen opens with search focused. Coming back to it focuses the list, so a key still held after a delete cannot type into search. Up, Down and Enter still reach the list from there.
- `RowList` draws only visible rows. It handles selection, the play button, a double click within 250 ms, the wheel and the scrollbar.
- `StyledButton` and `HoldButton` are retained buttons drawn by `ControlPainter`. Buttons use the menu font, and rows, title and search use Minecraft's.
- `TextField` has a caret, Shift selection, Home, End, Delete, select all, copy, cut and paste, with Control or Command. It has no mouse selection. Settings and the Modules search use the same field.
- "Search" on 1.8.9, "Loading worlds", "No worlds yet" and "No matches" are English in every language.

## Menus

`MenuScreen` is the shared 520 × 330 frame, scaled down to fit small viewports.

- **Modules:** a category rail with counts, search, Styled menus, Reduce motion, and Edit HUD layout. Categories come from `ModDescriptor.category`. Without one, a `HudMod` is listed under HUD and anything else under Gameplay. Going into settings and back keeps the search, category and scroll position.
- **Module settings:** Reset restores defaults except `enabled`, `position`, `scale` and `locked`. A choice with two to four options is `Segmented` when it fits, otherwise `Choice`. HUD mods show a live preview.

## HUD editor

- The bottom dock has Modules, Snap, Grid, Reset and Done. Reset restores the position and scale of every unlocked module.
- Click a module to select it. Arrow keys nudge it by one unit, or one grid cell. Escape clears the selection, then closes the editor.
- **Grid** uses cells of 4 GUI units and is then the only snap target. **Snap** uses other modules' edges within 2 units and the screen centre within 3. Hold Shift to place freely. A resize ignores an edge that would take the scale outside 0.5 to 2.
- The toolbar under the selection opens settings, disables the module or locks it. A locked module cannot be moved, resized or reset, still blocks clicks, and still provides snap edges.
- Controls take clicks before dragging does, and overlapping modules are hit-tested front to back.
